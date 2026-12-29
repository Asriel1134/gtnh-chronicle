package dev.chronicle;

import java.io.File;
import java.lang.reflect.*;
import java.util.*;

/** Optional, read-only client observation adapter. Production Forge uses SRG member names. */
public final class Game {
    private Game() {}

    private static final Map<String, Class<?>> CLASSES = new HashMap<>();
    private static final Map<String, Field> FIELDS = new HashMap<>();
    private static final Map<String, Method> METHODS = new HashMap<>();
    private static final int WARMUP = 200;
    private static long tick;
    private static Object contextPlayer,contextWorld;
    private static Integer contextDimension;
    private static final Set<String> knownAchievements = new HashSet<>();
    private static boolean achievementBaseline;
    private static final LinkedHashMap<Pos, Probe> probes = new LinkedHashMap<>();
    private static final LinkedHashMap<Pos, Machine> machines = new LinkedHashMap<>();

    static Class<?> cls(String name) {
        if (!CLASSES.containsKey(name)) {
            try { CLASSES.put(name, Class.forName(name, false, Game.class.getClassLoader())); }
            catch (ClassNotFoundException | RuntimeException | LinkageError ignored) { CLASSES.put(name, null); }
        }
        return CLASSES.get(name);
    }

    static Object field(Object target, String... names) {
        if (target == null) return null;
        Class<?> c = target instanceof Class ? (Class<?>)target : target.getClass();
        String key = c.getName() + ":" + Arrays.toString(names);
        if (!FIELDS.containsKey(key)) {
            Field found = null;
            search: for (String n : names) {
                for (Class<?> t = c; t != null; t = t.getSuperclass()) {
                    try { found = t.getDeclaredField(n); found.setAccessible(true); break search; }
                    catch (ReflectiveOperationException | RuntimeException ignored) { found = null; }
                }
            }
            FIELDS.put(key, found);
        }
        try { Field f = FIELDS.get(key); return f == null ? null : f.get(target instanceof Class ? null : target); }
        catch (Exception | LinkageError ignored) { return null; }
    }

    private static boolean compatible(Class<?> param, Object arg) {
        if (arg == null) return !param.isPrimitive();
        if (!param.isPrimitive()) return param.isInstance(arg);
        if (param == int.class) return arg instanceof Integer;
        if (param == boolean.class) return arg instanceof Boolean;
        if (param == long.class) return arg instanceof Long;
        if (param == byte.class) return arg instanceof Byte;
        if (param == short.class) return arg instanceof Short;
        if (param == float.class) return arg instanceof Float;
        if (param == double.class) return arg instanceof Double;
        if (param == char.class) return arg instanceof Character;
        return false;
    }
    static Object call(Object target, String[] names, Object... args) {
        if (target == null) return null;
        Class<?> c = target instanceof Class ? (Class<?>) target : target.getClass();
        StringBuilder k = new StringBuilder(c.getName()).append(Arrays.toString(names));
        for (Object a : args) k.append(':').append(a == null ? "null" : a.getClass().getName());
        String key = k.toString();
        if (!METHODS.containsKey(key)) {
            Method found = null;
            search: for (String n : names) {
                for (Class<?> t = c; t != null; t = t.getSuperclass()) {
                    try {
                        for (Method m : t.getDeclaredMethods()) {
                            if (!m.getName().equals(n) || m.getParameterTypes().length != args.length) continue;
                            boolean isCompatible = true;
                            for (int i = 0; i < args.length; i++) isCompatible &= compatible(m.getParameterTypes()[i], args[i]);
                            if (isCompatible) { found = m; found.setAccessible(true); break search; }
                        }
                    } catch (RuntimeException | LinkageError ignored) { found = null; }
                }
            }
            // Interface default methods (e.g. IMetaTileEntity.getLocalName) do not appear in
            // getDeclaredMethods() of implementing classes. Public method lookup is the fallback.
            if (found == null) {
                fallback: for (String name : names) {
                    try {
                        for (Method m : c.getMethods()) {
                            if (!m.getName().equals(name) || m.getParameterTypes().length != args.length) continue;
                            boolean ok = true;
                            for (int i=0;i<args.length;i++) ok &= compatible(m.getParameterTypes()[i],args[i]);
                            if (ok) { found=m; found.setAccessible(true); break fallback; }
                        }
                    } catch (RuntimeException | LinkageError ignored) { found=null; }
                }
            }
            METHODS.put(key, found);
        }
        try {
            Method m = METHODS.get(key);
            return m == null ? null : m.invoke(target instanceof Class ? null : target, args);
        } catch (Exception | LinkageError ignored) { return null; }
    }
    static String[] n(String... names) { return names; }

    public static Object mc() { return call(cls("net.minecraft.client.Minecraft"), n("func_71410_x","getMinecraft")); }
    public static Object player() { return field(mc(),"field_71439_g","thePlayer"); }
    public static Object world() { return field(mc(),"field_71441_e","theWorld"); }
    public static File gameDir() {
        Object dir = field(mc(),"field_71412_D","mcDataDir");
        return dir instanceof File ? (File)dir : null;
    }
    public static UUID uuid(Object p) {
        Object u = call(p,n("func_110124_au","getUniqueID"));
        return u instanceof UUID ? (UUID)u : null;
    }
    static int intVal(Object o, int fallback) { return o instanceof Number ? ((Number)o).intValue() : fallback; }
    static double dVal(Object o) { return o instanceof Number ? ((Number)o).doubleValue() : 0; }
    static int dim(Object p) { return intVal(field(p,"field_71093_bK","dimension"),0); }

    static Map<String,Object> data(Object... kv) {
        Map<String,Object> m = new LinkedHashMap<>();
        for (int i=0;i<kv.length;i+=2) m.put((String)kv[i],kv[i+1]);
        return m;
    }
    static double rounded(double x) { return Double.isFinite(x) ? Math.rint(x*100.0)/100.0 : 0; }
    public static Map<String,Object> pose(Object p) {
        Map<String,Object> m=new LinkedHashMap<>();
        Object x=field(p,"field_70165_t","posX"), y=field(p,"field_70163_u","posY"),
               z=field(p,"field_70161_v","posZ"), dimension=field(p,"field_71093_bK","dimension");
        if(x instanceof Number && Double.isFinite(dVal(x)))m.put("x",rounded(dVal(x)));
        if(y instanceof Number && Double.isFinite(dVal(y)))m.put("y",rounded(dVal(y)));
        if(z instanceof Number && Double.isFinite(dVal(z)))m.put("z",rounded(dVal(z)));
        if(dimension instanceof Number)m.put("dim",intVal(dimension,0));
        Object yaw=field(p,"field_70177_z","rotationYaw"),pit=field(p,"field_70125_A","rotationPitch");
        if(yaw instanceof Number && Double.isFinite(dVal(yaw)))m.put("yaw",rounded(dVal(yaw)));
        if(pit instanceof Number && Double.isFinite(dVal(pit)))m.put("pitch",rounded(dVal(pit)));
        return m;
    }
    public static void finish(Sink sink){CraftingCapture.finish(sink);RangeMiningCapture.reset();InventoryCapture.finish();StorageCapture.finish(sink);Production.finish(sink);}
    public static void reset() {
        tick = 0;contextPlayer=null;contextWorld=null;contextDimension=null;
        InventoryCapture.reset(); StorageCapture.reset(); RangeMiningCapture.reset(); CraftingCapture.reset(); ToolCapture.reset(); knownAchievements.clear(); achievementBaseline=false; probes.clear(); machines.clear(); Production.reset(); Travel.reset();
    }

    static String registry(Object itemOrBlock, boolean isBlock) {
        if (itemOrBlock == null) return null;
        Object reg = isBlock
            ? field(cls("net.minecraft.block.Block"),"field_149771_c","blockRegistry")
            : field(cls("net.minecraft.item.Item"),"field_150901_e","itemRegistry");
        Object key = call(reg,n("func_148750_c","getNameForObject"),itemOrBlock);
        return key instanceof String && !((String)key).isEmpty() ? (String)key : null;
    }
    static boolean mundane(String id) {
        return id.equals("minecraft:air") || id.equals("minecraft:dirt") || id.equals("minecraft:cobblestone")
            || id.equals("minecraft:sand") || id.equals("minecraft:gravel") || id.equals("minecraft:netherrack")
            || id.equals("minecraft:stone") || id.equals("minecraft:grass") || id.equals("minecraft:snow_layer");
    }
    static String itemId(Object stack) { return registry(call(stack,n("func_77973_b","getItem")),false); }
    static int itemMeta(Object stack) {
        Object item = call(stack,n("func_77973_b","getItem"));
        String id=registry(item,false);
        // TiC ToolCore#getDamage mutates display metadata; never invoke through
        // ItemStack. Tool variants are separately observed via whitelisted tags.
        Class<?> ticTool=cls("tconstruct.library.tools.ToolCore");
        if(ticTool!=null&&ticTool.isInstance(item))return 0;
        boolean damageable = Boolean.TRUE.equals(call(stack,n("func_77984_f","isItemStackDamageable")));
        boolean subtype= Boolean.TRUE.equals(call(item,n("func_77614_k","getHasSubtypes")));
        // Do not treat tool wear as different materials; GT item meta IDs encode machine/material variants.
        if (damageable && !subtype && (id==null || !id.toLowerCase(Locale.ROOT).startsWith("gregtech:"))) return 0;
        // The actual raw ItemStack field avoids arbitrary mod getter side effects.
        Object raw=field(stack,"field_77991_e","itemDamage","metadata");
        if(raw instanceof Number)return ((Number)raw).intValue();
        return intVal(call(stack,n("func_77960_j","getItemDamage","getMetadata")),0);
    }
    static String displayName(Object stack) {
        // Item defaults only, never ItemStack.getDisplayName() (which can return user-entered NBT names).
        Object item=call(stack,n("func_77973_b","getItem"));
        if(!Boolean.FALSE.equals(call(stack,n("func_77942_o","hasTagCompound")))) return null;
        Object name=call(item,n("func_77653_i","getItemStackDisplayName"),stack);
        if (!(name instanceof String)) return null;
        String result=((String)name).replaceAll("\u00a7.", "").replaceAll("[\\p{Cntrl}]", "").trim();
        if (result.length()>160) result=result.substring(0,160);
        return result.isEmpty()?null:result;
    }
    static Map<String,Object> stackDetails(Object s,String evidence) {
        String id=itemId(s);
        if(id==null) return null;
        Map<String,Object> details=data("item",id,"meta",itemMeta(s),
            "count",intVal(field(s,"field_77994_a","stackSize"),0),"evidence",evidence);
        String name=displayName(s);
        if(name!=null) details.put("display_name",name);
        return details;
    }
    /** Genuine local callback, grouped by CraftingCapture (reported stack size is not quantity). */
    public static void crafted(Object event,Object localPlayer,Sink sink){
        CraftingCapture.callback(event,localPlayer,tick,sink);
    }
    private static void achievements(Object p, Sink sink) {
        Object stats=call(p,n("func_146107_m","getStatFileWriter"));
        Object list=field(cls("net.minecraft.stats.AchievementList"),"field_76007_e","achievementList");
        if(stats==null || !(list instanceof Iterable)) return;
        // Existing statistics arrive from the server asynchronously; let the first 10 seconds settle.
        boolean ready=tick>=WARMUP;
        boolean seenAny=false;
        for(Object a : (Iterable<?>)list) {
            Object unlocked=call(stats,n("func_77443_a","hasAchievementUnlocked"),a);
            if (!(unlocked instanceof Boolean)) continue;
            seenAny=true;
            if (!Boolean.TRUE.equals(unlocked)) continue;
            Object id=field(a,"field_75975_e","statId");
            if (!(id instanceof String)) continue;
            if (knownAchievements.add((String)id) && ready && achievementBaseline)
                sink.emit("achievement_observed",data("achievement",id,"evidence","client_stats","attribution","may_be_late_sync"));
        }
        if (ready && seenAny) achievementBaseline=true;
    }

    static final class Pos {
        final int x,y,z,d;
        Pos(int x,int y,int z,int d){this.x=x;this.y=y;this.z=z;this.d=d;}
        Pos side(int f) {
            switch(f) {
                case 0:return new Pos(x,y-1,z,d); case 1:return new Pos(x,y+1,z,d);
                case 2:return new Pos(x,y,z-1,d); case 3:return new Pos(x,y,z+1,d);
                case 4:return new Pos(x-1,y,z,d); case 5:return new Pos(x+1,y,z,d);
                default:return this;
            }
        }
        @Override public boolean equals(Object p){if(!(p instanceof Pos))return false;Pos q=(Pos)p;return x==q.x&&y==q.y&&z==q.z&&d==q.d;}
        @Override public int hashCode(){return (((d*31+x)*31+y)*31+z);}
        Map<String,Object> data(){return Game.data("block_x",x,"block_y",y,"block_z",z,"block_dim",d);}
    }
    static final class BlockInfo {
        final String id;
        final int meta, machine;
        final Boolean active, works;
        final Object block,tile,mte;
        final Map<String,Object> descriptor;
        BlockInfo(String i,int m,int machine,Boolean a,Boolean works,Object block,Object tile,Object mte) {
            id=i;meta=m;this.machine=machine;active=a;this.works=works;this.block=block;this.tile=tile;this.mte=mte;
            descriptor=Production.describe(this);
        }
        boolean air(){return "minecraft:air".equals(id);}
        boolean same(BlockInfo o){return o!=null && id.equals(o.id) && meta==o.meta && (machine<0 || o.machine<0 || machine==o.machine);}
        void add(Map<String,Object> m,String prefix) {
            m.put(prefix+"block",id);m.put(prefix+"meta",meta);
            if (machine>=0) m.put(prefix+"machine_meta_id",machine);
            for(Map.Entry<String,Object> e:descriptor.entrySet())m.put(prefix+e.getKey(),e.getValue());
        }
    }
    static BlockInfo at(Object w, Pos p) {
        if(p.y<0||p.y>=256||!Travel.loadedColumn(w,p.x,p.z)||!Boolean.TRUE.equals(call(w,n("func_72899_e","blockExists"),p.x,p.y,p.z))) return null;
        Object block=call(w,n("func_147439_a","getBlock"),p.x,p.y,p.z);
        String id=registry(block,true);
        if(id==null) return null;
        int meta=intVal(call(w,n("func_72805_g","getBlockMetadata"),p.x,p.y,p.z),-1);
        int mid=-1; Boolean active=null,works=null;Object tile=null,mte=null;
        if(id.toLowerCase(Locale.ROOT).startsWith("gregtech:") && id.toLowerCase(Locale.ROOT).contains("machine")) {
            tile=call(w,n("func_147438_o","getTileEntity"),p.x,p.y,p.z);
            mid=intVal(call(tile,n("getMetaTileID")),-1);
            mte=call(tile,n("getMetaTileEntity"));
            Object a=call(tile,n("isActive")),work=call(tile,n("isAllowedToWork"));
            if(a instanceof Boolean)active=(Boolean)a;
            if(work instanceof Boolean)works=(Boolean)work;
        }
        return new BlockInfo(id,meta,mid,active,works,block,tile,mte);
    }
    private static class Probe {
        final BlockInfo before;
        final String expect;
        final boolean breaking;
        long expires,changedAt=-1;
        BlockInfo changed;
        Probe(BlockInfo b,String expected,boolean breaking){before=b;expect=expected;this.breaking=breaking;refresh();}
        void refresh(){expires=tick+(breaking?200:30);}
    }
    private static class Machine {
        final int mid;
        Boolean active,works;
        long last;boolean observed;
        Machine(BlockInfo b){mid=b.machine;active=b.active;works=b.works;last=tick;}
    }
    static void watchMachine(Pos p,BlockInfo b) {
        if(b!=null && b.machine>0 && !"pipe".equals(b.descriptor.get("category")) && !machines.containsKey(p)) {
            machines.put(p,new Machine(b));
            if(machines.size()>128) machines.remove(machines.keySet().iterator().next());
        }
    }
    private static void probe(Object w,Pos p,boolean breaking,String expected) {
        BlockInfo b=at(w,p);
        if(b==null) return;
        watchMachine(p,b);
        if(breaking && b.air()) return;
        if(!breaking && expected==null) return;
        Probe previous=probes.get(p);
        if(previous!=null && previous.breaking==breaking && previous.before.same(b) && Objects.equals(previous.expect,expected)) {previous.refresh();return;}
        // Keep a prior evidence chain; never overwrite a predicted removal/placement awaiting validation.
        if(previous!=null && previous.changedAt>=0) return;
        if(!breaking && expected.equals(b.id)) return;
        probes.put(p,new Probe(b,expected,breaking));
        if(probes.size()>96) probes.remove(probes.keySet().iterator().next());
    }
    private static String heldBlock(Object p) {
        Object stack=call(p,n("func_71045_bC","getCurrentEquippedItem","func_70694_bm","getHeldItem"));
        Object item=call(stack,n("func_77973_b","getItem"));
        Object block=field(item,"field_150939_a","blockInstance","field_150939_a");
        return registry(block,true);
    }

    /** Forge PlayerInteractEvent, called only from MinecraftForge.EVENT_BUS. */
    public static void interact(Object event,Object p,Object w) {
        if(p==null||w==null||event==null || field(event,"entityPlayer")!=p || field(event,"world")!=w) return;
        if(Boolean.TRUE.equals(call(event,n("isCanceled")))) return;
        Object act=field(event,"action");
        int x=intVal(field(event,"x"),0),y=intVal(field(event,"y"),-1),z=intVal(field(event,"z"),0);
        int face=intVal(field(event,"face"),-1);
        Pos pos=new Pos(x,y,z,dim(p));
        if ("LEFT_CLICK_BLOCK".equals(String.valueOf(act))) {
            StorageCapture.clicked(p,w,pos,at(w,pos),"LEFT_CLICK_BLOCK",tick);RangeMiningCapture.arm(p,w,pos,face,tick);probe(w,pos,true,null);
        }
        else if("RIGHT_CLICK_BLOCK".equals(String.valueOf(act))){
            BlockInfo clicked=at(w,pos);watchMachine(pos,clicked);Production.rightClicked(pos,clicked,tick);
            StorageCapture.clicked(p,w,pos,clicked,"RIGHT_CLICK_BLOCK",tick);
            String expected=heldBlock(p);
            if(expected!=null){
                probe(w,pos,false,expected);
                if(face>=0&&face<6) probe(w,pos.side(face),false,expected);
            }
        }
    }

    private static void continuousBreak(Object p,Object w) {
        Object mc=mc();
        if(field(mc,"field_71462_r","currentScreen")!=null) return;
        Object key=field(field(mc,"field_71474_y","gameSettings"),"field_74312_F","keyBindAttack");
        if(!Boolean.TRUE.equals(call(key,n("func_151470_d","getIsKeyPressed","isKeyDown")))) return;
        Object hit=field(mc,"field_71476_x","objectMouseOver");
        if(!"BLOCK".equals(String.valueOf(field(hit,"field_72313_a","typeOfHit"))))return;
        Pos pos=new Pos(intVal(field(hit,"field_72311_b","blockX"),0),intVal(field(hit,"field_72312_c","blockY"),-1),intVal(field(hit,"field_72309_d","blockZ"),0),dim(p));
        RangeMiningCapture.arm(p,w,pos,intVal(field(hit,"field_72310_e","sideHit"),-1),tick);
        probe(w,pos,true,null);
    }
    static boolean hasBreakingProbe(Pos p){Probe a=probes.get(p);return a!=null&&a.breaking;}

    private static void verify(Object p,Object w,Sink sink) {
        Iterator<Map.Entry<Pos,Probe>> it=probes.entrySet().iterator();
        while(it.hasNext()){
            Map.Entry<Pos,Probe> e=it.next();Pos pos=e.getKey();Probe a=e.getValue();
            if(pos.d!=dim(p)||tick>a.expires){it.remove();continue;}
            BlockInfo b=at(w,pos);
            if(b==null||b.same(a.before)){a.changedAt=-1;a.changed=null;continue;}
            if(a.breaking ? !b.air() : !b.id.equals(a.expect)) {a.changedAt=-1; a.changed=null; continue;}
            if(a.changedAt<0||!b.same(a.changed)) {a.changedAt=tick;a.changed=b; a.expires=Math.max(a.expires,tick+14);}
            // Wait >0.5s of game ticks after a client-predicted mutation (does not prove server acceptance).
            if(tick-a.changedAt<12) continue;
            Map<String,Object> out=pos.data();
            a.before.add(out,"before_");b.add(out,"after_");
            out.put("evidence","client_interaction_and_persistent_world_change");
            out.put("confirmation_ticks",tick-a.changedAt);
            out.put("attribution","likely_local_unverified_server");
            sink.emit(a.breaking?"block_removal_observed":"block_placement_observed",out);
            if(a.breaking){machines.remove(pos);RangeMiningCapture.primaryConfirmed(pos,a.changedAt,tick,a.before);}
            else watchMachine(pos,b);
            it.remove();
        }
    }
    private static void machineVisual(Object p,Object w,Sink sink) {
        Iterator<Map.Entry<Pos,Machine>> it=machines.entrySet().iterator();
        while(it.hasNext()){
            Map.Entry<Pos,Machine> e=it.next(); Pos pos=e.getKey();Machine m=e.getValue();
            if(pos.d!=dim(p)){it.remove();continue;}
            double dx=pos.x-dVal(field(p,"field_70165_t","posX")),dy=pos.y-dVal(field(p,"field_70163_u","posY")),dz=pos.z-dVal(field(p,"field_70161_v","posZ"));
            if(dx*dx+dy*dy+dz*dz>48*48){it.remove();continue;}
            BlockInfo b=at(w,pos);
            if(b==null||b.machine!=m.mid){it.remove();continue;}
            if(!m.observed && (b.active!=null||b.works!=null)) {
                Map<String,Object> out=pos.data();b.add(out,"");
                if(b.active!=null)out.put("active_visual",b.active);
                if(b.works!=null)out.put("allowed_to_work",b.works);
                out.put("initial_observation",true);out.put("evidence","gregtech_client_texture_flags");
                out.put("structure_formed","unknown");sink.emit("machine_baseline_observed",out);m.observed=true;
                m.active=b.active;m.works=b.works;m.last=tick;continue;
            }
            if(b.active!=null&&!Objects.equals(b.active,m.active)) {
                Map<String,Object> out=pos.data();b.add(out,"");
                out.put("active_visual",b.active);if(m.active!=null)out.put("previous_active_visual",m.active);
                out.put("elapsed_sample_ticks",tick-m.last);
                out.put("evidence","gregtech_client_active_flag");out.put("structure_formed","unknown");
                sink.emit("machine_visual_state_observed",out);m.active=b.active;m.last=tick;
            }
            if(b.works!=null&&!Objects.equals(b.works,m.works)) {
                Map<String,Object> out=pos.data();b.add(out,"");out.put("allowed_to_work",b.works);
                if(m.works!=null)out.put("previous_allowed_to_work",m.works);
                out.put("evidence","gregtech_client_texture_flag");sink.emit("machine_work_state_observed",out);m.works=b.works;
            }
        }
    }
    /** Call exactly once each client tick with current same-session player and world. */
    public static void tick(Object p,Object w,Sink sink){
        if(p==null||w==null||sink==null)return;
        tick++;
        int d=dim(p);
        boolean contextChanged=contextPlayer!=null&&(contextPlayer!=p||contextWorld!=w||!Objects.equals(contextDimension,d));
        if(contextChanged){
            probes.clear();machines.clear();RangeMiningCapture.reset();CraftingCapture.worldChanged(sink);ToolCapture.reset();
            Production.worldChanged(sink);StorageCapture.worldChanged(sink);Travel.worldChanged();
        }
        contextPlayer=p;contextWorld=w;contextDimension=d;
        if(tick%2==0) {continuousBreak(p,w);verify(p,w,sink);RangeMiningCapture.poll(p,w,tick,sink);StorageCapture.poll(p,w,tick,sink);}
        CraftingCapture.tick(p,w,tick,sink);
        ToolCapture.tick(p,w,tick,sink);
        Production.poll(p,w,tick,sink);
        InventoryCapture.tick(p,w,tick,sink);
        if(tick%100==0)achievements(p,sink);
        if(tick%10==0) {Travel.target(p,w,sink);machineVisual(p,w,sink);}
        if(tick==1 || tick%10==0)Travel.sampleBiome(p,w,tick,sink);
        if(tick==1 || tick%40==0 || contextChanged)Travel.sample(p,w,sink);
    }
}
