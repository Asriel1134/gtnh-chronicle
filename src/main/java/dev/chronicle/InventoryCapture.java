package dev.chronicle;

import java.lang.reflect.*;
import java.util.*;
import static dev.chronicle.Game.*;

/**
 * Own inventory observation, including InventoryPlayer's single carried cursor stack.
 * Do not treat a slot rearrangement or a temporary empty player slot as material use.
 * Never reads NBT or infers who caused any net change. All sampling is on the client tick.
 */
final class InventoryCapture {
    static final String SCOPE="main_armor_cursor";
    private static final int SAMPLE_PERIOD=5, STABLE_SAMPLES=3, GUI_SETTLE=12, INITIAL_SETTLE=200, REBASE_SETTLE=40;
    private static final int MAX_VARIANTS=8192;
    private static final Object UNAVAILABLE=new Object();
    private static final Map<Class<?>,CursorAccessor> CURSORS=new HashMap<>();
    private static final Set<String> known=new HashSet<>();
    private static final Map<String,Integer> peaks=new HashMap<>();
    private static Map<String,Amount> committed, initialCandidate;
    private static int initialSamples;
    private static final Map<String,Pending> pending=new TreeMap<>();
    private static Object owner, world, inventory, container, displayed;
    private static Integer dimension;
    private static boolean contextReady, unavailable;
    private static long baselineAfter, guiAfter;
    private static String reason;

    private InventoryCapture(){}
    static void reset() {
        known.clear();peaks.clear();pending.clear();committed=null;initialCandidate=null;initialSamples=0;
        owner=world=inventory=container=displayed=null;dimension=null;contextReady=false;unavailable=false;
        baselineAfter=guiAfter=0;reason="session_initial";
    }
    static void finish() {
        // Disconnect is not an inventory transaction. In particular, client cursor
        // clearing/return at logout must not be sampled as loss. Discard unsettled candidates.
        pending.clear();initialCandidate=null;initialSamples=0;
    }
    private static final class CursorAccessor {
        final Method method;final Field field;
        CursorAccessor(Class<?> type) {
            Method m=null;Field f=null;
            // MCP stable12: getItemStack=func_70445_o, itemStack=field_70457_g.
            // ModularUI1/2 use the same player's vanilla cursor, not an extra ownership stack.
            for(String name:new String[]{"func_70445_o","getItemStack"}) {
                for(Class<?> c=type;c!=null&&m==null;c=c.getSuperclass()){
                    try{Method trial=c.getDeclaredMethod(name);trial.setAccessible(true);m=trial;}
                    catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
                }if(m!=null)break;
            }
            if(m==null)for(String name:new String[]{"field_70457_g","itemStack"}) {
                for(Class<?> c=type;c!=null&&f==null;c=c.getSuperclass()){
                    try{Field trial=c.getDeclaredField(name);trial.setAccessible(true);f=trial;}
                    catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
                }if(f!=null)break;
            }
            method=m;field=f;
        }
        Object read(Object inv) {
            try {
                if(method!=null)return method.invoke(inv);
                if(field!=null)return field.get(inv);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            return UNAVAILABLE; // distinguish unknown accessor from a genuinely empty cursor
        }
    }
    private static final class Amount {
        final String id,name;final int meta,count;
        Amount(String id,int meta,int count,String name){this.id=id;this.meta=meta;this.count=count;this.name=name;}
        Map<String,Object> data(int current) {
            Map<String,Object> d=Game.data("item",id,"meta",meta,"count",current,"inventory_scope",SCOPE);
            if(name!=null)d.put("display_name",name);
            return d;
        }
        @Override public boolean equals(Object o){return o instanceof Amount&&count==((Amount)o).count&&meta==((Amount)o).meta&&id.equals(((Amount)o).id);}
        @Override public int hashCode(){return Objects.hash(id,meta,count);}
    }
    private static final class Pending {
        final Amount target;int samples;
        Pending(Amount a){target=a;samples=1;}
    }
    private static void add(Map<String,Amount> result,Object stack) {
        if(stack==null)return;
        String id=itemId(stack);if(id==null||mundane(id))return;
        int count=intVal(field(stack,"field_77994_a","stackSize"),0);
        if(count<=0)return;
        int meta=itemMeta(stack);String key=id+"@"+meta;
        Amount in=result.get(key);String name=in==null?null:in.name;
        if(in==null){
            Amount stable=committed==null?null:committed.get(key);
            if(stable==null&&initialCandidate!=null)stable=initialCandidate.get(key);
            Pending candidate=pending.get(key);
            if(stable==null&&candidate!=null)stable=candidate.target;
            name=stable!=null?stable.name:displayName(stack);
        }
        int total=(int)Math.min(Integer.MAX_VALUE,(long)count+(in==null?0L:(long)in.count));
        result.put(key,new Amount(id,meta,total,name));
    }
    private static Map<String,Amount> snapshot(Object inv) {
        if(inv==null)return null;
        Object main=field(inv,"field_70462_a","mainInventory"),armor=field(inv,"field_70460_b","armorInventory");
        if(!(main instanceof Object[])||!(armor instanceof Object[]))return null;
        CursorAccessor accessor=CURSORS.get(inv.getClass());
        if(accessor==null){accessor=new CursorAccessor(inv.getClass());CURSORS.put(inv.getClass(),accessor);}
        Object cursor=accessor.read(inv);
        // Failing closed is safer than resurrecting the original phantom -64,+63 bug.
        if(cursor==UNAVAILABLE)return null;
        Map<String,Amount> result=new TreeMap<>();boolean cursorAliased=false;
        for(Object[] contents:new Object[][]{(Object[])main,(Object[])armor}){
            int inspected=0;
            for(Object stack:contents){
                if(++inspected>256)return null; // unexpected inventory topology; never use partial counts
                if(stack==cursor&&cursor!=null)cursorAliased=true;
                add(result,stack);
            }
        }
        // ItemStack identity can temporarily be shared with a slot by GUI prediction.
        // Count the single carried cursor once; a same-object slot alias is not another stack.
        if(!cursorAliased)add(result,cursor);
        return result;
    }
    /** Local aggregate count for a specific crafting result identity (including ordinary
     * block outputs omitted from general inventory event noise). Zero is observed empty;
     * null is unavailable. Never read attached storage or recipe outputs into this count. */
    static Integer observedVariantCount(Object player,String id,int meta) {
        if(player==null||id==null)return null;
        Object inv=field(player,"field_71071_by","inventory");
        Object main=field(inv,"field_70462_a","mainInventory"),armor=field(inv,"field_70460_b","armorInventory");
        if(inv==null||!(main instanceof Object[])||!(armor instanceof Object[]))return null;
        CursorAccessor accessor=CURSORS.get(inv.getClass());
        if(accessor==null){accessor=new CursorAccessor(inv.getClass());CURSORS.put(inv.getClass(),accessor);}
        Object cursor=accessor.read(inv);if(cursor==UNAVAILABLE)return null;
        long count=0;boolean cursorAliased=false;
        for(Object[] array:new Object[][]{(Object[])main,(Object[])armor}){
            if(array.length>256)return null;
            for(Object s:array){
                if(s==cursor&&s!=null)cursorAliased=true;
                if(s!=null&&id.equals(itemId(s))&&meta==itemMeta(s))count+=Math.max(0,intVal(field(s,"field_77994_a","stackSize"),0));
            }
        }
        if(cursor!=null&&!cursorAliased&&id.equals(itemId(cursor))&&meta==itemMeta(cursor))
            count+=Math.max(0,intVal(field(cursor,"field_77994_a","stackSize"),0));
        return (int)Math.min(Integer.MAX_VALUE,count);
    }
    private static void rebase(String why,long now,int wait) {
        reason=why;baselineAfter=now+wait;committed=null;initialCandidate=null;initialSamples=0;pending.clear();
    }
    private static void observeBaseline(Map<String,Amount> now,Sink sink) {
        committed=new TreeMap<>(now);
        for(Map.Entry<String,Amount> e:now.entrySet()){
            String k=e.getKey();if(known.size()<MAX_VARIANTS)known.add(k);
            if(peaks.size()<MAX_VARIANTS||peaks.containsKey(k))peaks.put(k,Math.max(peaks.containsKey(k)?peaks.get(k):0,e.getValue().count));
        }
        // Baseline marker contains no raw inventory contents, therefore cannot make
        // login/respawn stock appear to be newly acquired progress.
        sink.emit("inventory_baseline_rebased",data("reason",reason,"inventory_scope",SCOPE,
                "known_variant_count",now.size(),"evidence","client_inventory_settled_baseline","settle_sample_count",STABLE_SAMPLES));
        initialCandidate=null;initialSamples=0;pending.clear();
    }
    private static void commit(String key,Amount current,Sink sink) {
        Amount before=committed.get(key);
        int old=before==null?0:before.count, count=current==null?0:current.count;
        if(old==count)return;
        Amount a=current==null?before:current;
        Map<String,Object> delta=a.data(count);
        delta.put("before_count",old);delta.put("delta",count-old);
        delta.put("evidence","client_inventory_snapshot_delta");
        delta.put("attribution","unknown_no_causal_transaction");
        delta.put("settle_sample_count",STABLE_SAMPLES);
        sink.emit("inventory_delta_observed",delta);
        if(current==null){committed.remove(key);return;}
        committed.put(key,current);
        boolean first=!known.contains(key)&&known.size()<MAX_VARIANTS && known.add(key);
        if(first){
            Map<String,Object> d=current.data(count);d.put("evidence","client_inventory");
            sink.emit("inventory_first_observed",d);
        }
        Integer peak=peaks.get(key);
        if(peak==null||count>peak){
            if(peaks.size()<MAX_VARIANTS||peaks.containsKey(key))peaks.put(key,count);
            int threshold=0;
            if(!first&&peak!=null)for(int t:new int[]{64,256,1024})if(peak<t&&count>=t)threshold=t;
            if(threshold>0){
                Map<String,Object> d=current.data(count);d.put("evidence","client_inventory");
                d.put("observed_threshold",threshold);sink.emit("inventory_stockpile_observed",d);
            }
        }
    }
    static void tick(Object p,Object w,long tick,Sink sink) {
        Object inv=field(p,"field_71071_by","inventory");
        int dim=dim(p);
        if(!contextReady || owner!=p||world!=w||inventory!=inv||!Objects.equals(dimension,dim)){
            boolean first=!contextReady;String why=first?"session_initial":
                    world!=w||!Objects.equals(dimension,dim)?"world_or_dimension_changed":
                    owner!=p?"player_instance_changed":"inventory_instance_changed";
            contextReady=true;owner=p;world=w;inventory=inv;dimension=dim;unavailable=false;
            rebase(why,tick,first?INITIAL_SETTLE-1:REBASE_SETTLE);
            container=field(p,"field_71070_bA","openContainer");displayed=actualDisplayed(container);
            guiAfter=tick;
        }
        Object nextContainer=field(p,"field_71070_bA","openContainer"),nextDisplayed=actualDisplayed(nextContainer);
        if(nextContainer!=container||nextDisplayed!=displayed){
            container=nextContainer;displayed=nextDisplayed;guiAfter=tick+GUI_SETTLE;
            // Keep committed totals so a real deposit followed by closing is still
            // observed after settling. Ignore temporary slot/cursor sync mismatches.
            pending.clear();initialCandidate=null;initialSamples=0;
        }
        if(tick%SAMPLE_PERIOD!=0)return;
        Map<String,Amount> now=snapshot(inv);
        if(now==null){
            if(!unavailable){unavailable=true;rebase("inventory_observation_unavailable",tick,REBASE_SETTLE);}
            return;
        }
        if(unavailable){unavailable=false;rebase("inventory_observation_resumed",tick,REBASE_SETTLE);}
        if(tick<guiAfter||tick<baselineAfter)return;
        if(committed==null){
            if(Objects.equals(initialCandidate,now))initialSamples++;
            else {initialCandidate=now;initialSamples=1;}
            if(initialSamples>=STABLE_SAMPLES)observeBaseline(now,sink);
            return;
        }
        // Per-key debounce avoids waiting for every kind to stop changing at once
        // (e.g. automated pickup of iron while a separate stack is being moved).
        Set<String> keys=new TreeSet<>(committed.keySet());keys.addAll(now.keySet());keys.addAll(pending.keySet());
        for(String key:keys){
            Amount current=now.get(key),stable=committed.get(key);
            if(Objects.equals(current,stable)){pending.remove(key);continue;}
            Pending candidate=pending.get(key);
            if(candidate==null||!Objects.equals(candidate.target,current))pending.put(key,new Pending(current));
            else if(++candidate.samples>=STABLE_SAMPLES){commit(key,current,sink);pending.remove(key);}
        }
    }
    private static Object actualDisplayed(Object c) {
        Object screen=field(mc(),"field_71462_r","currentScreen");
        return c!=null&&screen!=null&&field(screen,"field_147002_h","inventorySlots")==c?screen:null;
    }
}
