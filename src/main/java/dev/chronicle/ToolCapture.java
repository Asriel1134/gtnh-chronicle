package dev.chronicle;

import java.util.*;
import static dev.chronicle.Game.*;

/**
 * Whitelisted TiC 1.14.126-GTNH + IguanaTweaks 2.7.15 read-only local equipment snapshots.
 * GT-registered TiC materials share the TiC registry; unknown tool implementations get IDs only.
 * Never call ToolCore.getDamage (it synchronizes/mutates metadata), enumerate tags or read custom names.
 */
final class ToolCapture {
    private static final String[] PARTS={"Head","Handle","Accessory","Extra"};
    private static final String[] SLOT_NAMES={"held","boots","leggings","chestplate","helmet"};
    private static final int SAMPLE=5, STABLE=3, WEAR_PERIOD=100;
    private static final State[] stable=new State[5], pending=new State[5];
    private static final int[] samples=new int[5];
    private static final long[] lastWear=new long[5];
    private static Object owner,world,inventory,container,screen;
    private static int dimension;
    private static long after;
    private static final String[] NUM_KEYS={"TotalDurability","BaseDurability","HarvestLevel","MiningSpeed","Attack","Modifiers","Unbreaking","RepairCount","ToolLevel","Fiery","Reinforced"};
    private static final String[] NUM_OUT={"max_durability","base_durability","harvest_level","mining_speed_x100","attack_rating","modifier_slots","reinforced_level","repair_count","tool_level","fiery_level","reinforced_modifier"};
    private static final String[] PAIR_KEYS={"Lapis","Redstone","ModAttack","Blaze"};
    private static final String[] PAIR_OUT={"lapis_count","redstone_count","quartz_count","blaze_count"};
    private static final String[] BOOL_KEYS={"Broken","Silk Touch","Lava","Width++","Height++","Tier1Free","Tier1.5Free","Tier2Free","HarvestLevelModified"};
    private static final String[] BOOL_OUT={"broken","silk_touch","autosmelt","aoe_width_expanded","aoe_height_expanded","extra_slot_tier1","extra_slot_tier1_5","extra_slot_tier2","harvest_level_boosted"};

    private static boolean instance(Object o,String name) {
        Class<?> c=cls(name);return o!=null&&c!=null&&c.isInstance(o);
    }
    private static boolean typed(Object tag,String key,int type) {
        return Boolean.TRUE.equals(call(tag,n("func_150297_b","hasKey"),key,type));
    }
    private static Integer integer(Object tag,String key) {
        if(!typed(tag,key,3))return null;
        Object x=call(tag,n("func_74762_e","getInteger"),key);
        return x instanceof Number?((Number)x).intValue():null;
    }
    private static void numeric(Map<String,Object> d,Object tag,String key,String out) {
        Integer x=integer(tag,key); if(x!=null&&x>=0)d.put(out,x);
    }
    private static void bool(Map<String,Object> d,Object tag,String key,String out) {
        // getBoolean on an absent key is false in vanilla; type mismatches remain unknown.
        if(typed(tag,key,1)) { Object b=call(tag,n("func_74767_n","getBoolean"),key); if(b instanceof Boolean)d.put(out,b); }
        else if(Boolean.FALSE.equals(call(tag,n("func_74764_b","hasKey"),key)))d.put(out,false);
    }
    private static String name(Object value) {
        // Only registry-defined strings passed here; no custom ItemStack name or tag string.
        if(!(value instanceof String))return null;
        String s=((String)value).replaceAll("\\u00a7.","").replaceAll("[\\p{Cntrl}]","").trim();
        return s.isEmpty()?null:s.substring(0,Math.min(s.length(),160));
    }
    private static Map<String,Object> part(Object item,Object tag,String part) {
        Integer value=integer(tag,part); if(value==null||value<0)return null;
        Map<String,Object> d=data("component",part.toLowerCase(Locale.ROOT),"material_id",value);
        // Bowstring/fletching use their own ID namespace (e.g. 0 can be string or wood).
        Object partItem=call(item,n("get"+part+"Item"));
        String kind=null;
        Class<?> custom=null;
        if(instance(partItem,"tconstruct.tools.items.Bowstring")){
            kind="bowstring";custom=cls("tconstruct.library.tools.BowstringMaterial");
        }else if(instance(partItem,"tconstruct.tools.items.Fletching")){
            kind="fletching";custom=cls("tconstruct.library.tools.FletchingMaterial");
        }else{
            Object type=field(partItem,"customMaterialClass"); // DynamicToolPart may select either exact custom kind
            if(type instanceof Class){
                custom=(Class<?>)type;
                kind=custom==cls("tconstruct.library.tools.BowstringMaterial")?"bowstring":
                     custom==cls("tconstruct.library.tools.FletchingMaterial")?"fletching":"custom";
            }
        }
        if(kind!=null){
            d.put("material_kind",kind);
            // Source-exact getCustomMaterial(int,Class) returns null on unknown ID, not another material.
            if(custom!=null&&!"custom".equals(kind)){
                Object material=call(cls("tconstruct.library.TConstructRegistry"),n("getCustomMaterial"),value,custom);
                Object registered=field(material,"craftingItem");
                String id=itemId(registered);
                int meta=intVal(field(registered,"field_77991_e","itemDamage","metadata"),-1);
                if(id!=null){d.put("material_item",id);if(meta>=0)d.put("material_item_meta",meta);}
            }
            return d;
        }
        // getMaterial(int) falls back to wood for an unregistered ID. Avoid that API.
        Object materials=field(cls("tconstruct.library.TConstructRegistry"),"toolMaterials");
        Object mat=materials instanceof Map<?,?>?((Map<?,?>)materials).get(value):null;
        String registered=name(field(mat,"materialName"));
        if(registered!=null){d.put("material_key",registered);
            String localized=name(call(mat,n("localizedName")));if(localized!=null)d.put("material_name",localized);}
        return d;
    }
    private static Object held(Object p) {
        Object inv=field(p,"field_71071_by","inventory");
        Object hotbar=field(inv,"field_70462_a","mainInventory");
        int index=intVal(field(inv,"field_70461_c","currentItem"),-1);
        if(!(hotbar instanceof Object[])||index<0||index>8||index>=((Object[])hotbar).length)return null;
        return ((Object[])hotbar)[index];
    }
    static Map<String,Object> describeHeld(Object p) {return describeStack(held(p));}
    static Map<String,Object> describeStack(Object s) {
        if(s==null||intVal(field(s,"field_77994_a","stackSize"),0)<=0)return null;
        Object item=call(s,n("func_77973_b","getItem"));
        String id=registry(item,false);if(id==null)return null;
        // raw metadata is safe; Forge ItemStack.getItemDamage delegates to arbitrary Item#getDamage.
        Integer raw=intVal(field(s,"field_77991_e","itemDamage","metadata"),-1);
        boolean tic=instance(item,"tconstruct.library.tools.ToolCore");
        boolean vanilla=id.startsWith("minecraft:");
        Map<String,Object> d=data("item",id,"meta",raw<0?0:raw);
        if(tic) {
            d.put("tool_family","tconstruct");d.put("meta",0);
            Object root=call(s,n("func_77978_p","getTagCompound"));
            if(!typed(root,"InfiTool",10))return d;
            Object tag=call(root,n("func_74775_l","getCompoundTag"),"InfiTool");
            if(tag==null)return d;
            int count=intVal(call(item,n("getPartAmount")),-1);
            List<Map<String,Object>> parts=new ArrayList<>();
            if(count>=1&&count<=PARTS.length)for(int i=0;i<count;i++){
                Map<String,Object> part=part(item,tag,PARTS[i]);if(part!=null)parts.add(part);
            }
            if(!parts.isEmpty())d.put("parts",parts);
            for(int i=0;i<NUM_KEYS.length;i++)numeric(d,tag,NUM_KEYS[i],NUM_OUT[i]);
            numeric(d,tag,"Damage","damage");
            for(int i=0;i<PAIR_KEYS.length;i++)if(typed(tag,PAIR_KEYS[i],11)){
                Object a=call(tag,n("func_74759_k","getIntArray"),PAIR_KEYS[i]);
                // Array is known to be [counter, tooltipIndex]; never store tooltip index.
                if(a instanceof int[]&&((int[])a).length==2&&((int[])a)[0]>=0)d.put(PAIR_OUT[i],((int[])a)[0]);
            }
            for(int i=0;i<BOOL_KEYS.length;i++)bool(d,tag,BOOL_KEYS[i],BOOL_OUT[i]);
            if(instance(item,"tconstruct.library.tools.AOEHarvestTool")) {
                int r=intVal(field(item,"breakRadius"),-1),dep=intVal(field(item,"breakDepth"),-1);
                if(r>=0&&r<=8&&dep>=0&&dep<=8){d.put("aoe_radius",r);d.put("aoe_depth",dep);}
            }
        } else if(vanilla) {
            int cap=intVal(field(item,"field_77699_b","maxDamage","maxDurability"),-1);
            if(cap>0&&raw>=0){
                d.put("tool_family","vanilla_damageable");d.put("meta",0);d.put("damage",raw);d.put("max_durability",cap);
            }
            String display=name(displayName(s));if(display!=null)d.put("display_name",display);
        }
        if(!d.containsKey("tool_family")){
            if(instance(item,"gregtech.api.items.MetaGeneratedTool"))d.put("tool_family","gregtech_identity_only");
            else for(String type:new String[]{"ItemTool","ItemSword","ItemArmor","ItemBow","ItemFishingRod","ItemShears","ItemFlintAndSteel"}){
                if(instance(item,"net.minecraft.item."+type)){d.put("tool_family","equipment_identity_only");break;}
            }
        }
        return d;
    }
    private static final class State {
        final Object ref;final int index;final Map<String,Object> d,semantic;
        State(Object r,int i,boolean held){
            Map<String,Object> full=describeStack(r);
            if(held&&full!=null&&!full.containsKey("tool_family"))full=null;
            ref=full==null?null:r;index=held&&full==null?-1:i;d=full;semantic=semantic(d);
        }
        State(State reference,State baseline){ref=reference.ref;index=reference.index;d=baseline.d;semantic=baseline.semantic;}
        private static Map<String,Object> semantic(Map<String,Object> full){
            if(full==null)return null;
            Map<String,Object> copy=new LinkedHashMap<>(full);copy.remove("damage");return copy;
        }
        boolean sameVisible(State other){return other!=null&&index==other.index&&Objects.equals(semantic,other.semantic);}
    }
    static void reset() {
        Arrays.fill(stable,null);Arrays.fill(pending,null);Arrays.fill(samples,0);Arrays.fill(lastWear,0);
        owner=world=inventory=container=screen=null;after=0;dimension=0;
    }
    private static void clearPending(){Arrays.fill(pending,null);Arrays.fill(samples,0);}
    private static void emit(String type,int slot,State before,State now,long tick,Sink sink,String transition) {
        Map<String,Object> d=data("slot",SLOT_NAMES[slot],"evidence","client_equipment_snapshot","attribution","unknown_no_causal_transaction","transition",transition);
        if(slot==0)d.put("hotbar_slot",now.index);
        if(before!=null&&before.d!=null)d.put("before",before.d);
        if(now.d!=null)d.put("after",now.d);
        sink.emit(type,d);
    }
    static void tick(Object p,Object w,long tick,Sink sink) {
        Object inv=field(p,"field_71071_by","inventory");
        Object c=field(p,"field_71070_bA","openContainer");
        Object display=field(mc(),"field_71462_r","currentScreen");
        if(owner!=p||world!=w||inventory!=inv||dimension!=dim(p)){
            reset();owner=p;world=w;inventory=inv;dimension=dim(p);container=c;screen=display;after=tick+40;
        }else if(c!=container||display!=screen){container=c;screen=display;after=tick+12;clearPending();}
        if(tick%SAMPLE!=0||tick<after||p==null||w==null||sink==null||inv==null)return;
        Object armor=field(inv,"field_70460_b","armorInventory");
        Object main=field(inv,"field_70462_a","mainInventory");
        int pos=intVal(field(inv,"field_70461_c","currentItem"),-1);
        if(!(armor instanceof Object[])||((Object[])armor).length!=4||!(main instanceof Object[])||pos<0||pos>8||pos>=((Object[])main).length)return;
        for(int i=0;i<5;i++){
            State now=new State(i==0?((Object[])main)[pos]:((Object[])armor)[i-1],i==0?pos:i-1,i==0);
            State old=stable[i];
            if(now.sameVisible(old)){
                pending[i]=null;samples[i]=0;
                // Track current object identity even when server replaces it with identical contents.
                // A damage-only decrease is observed but never inferred to be repair or upgrade.
                if(now.d!=null&&!Objects.equals(now.d.get("damage"),old.d.get("damage"))&&tick-lastWear[i]>=WEAR_PERIOD){
                    emit("tool_wear_observed",i,old,now,tick,sink,"wear_snapshot_changed");lastWear[i]=tick;stable[i]=now;
                } else if(now.ref!=old.ref) {
                    // Preserve the last published durability baseline, but not arbitrary ItemStack references.
                    stable[i]=new State(now,old);
                }
                continue;
            }
            if(!now.sameVisible(pending[i])){pending[i]=now;samples[i]=1;continue;}
            if(++samples[i]<STABLE)continue;
            boolean sameRef=old!=null&&old.ref!=null&&old.ref==now.ref&&old.index==now.index&&old.d!=null&&now.d!=null&&Objects.equals(old.d.get("item"),now.d.get("item"));
            if(now.d!=null||old!=null&&old.d!=null){
                String transition=old==null?"initial_observation":sameRef?"same_local_stack_reference_state_changed":"selection_or_stack_changed_not_upgrade";
                emit(sameRef?"tool_state_observed":"equipment_observed",i,old,now,tick,sink,transition);
            }
            stable[i]=now;pending[i]=null;samples[i]=0;lastWear[i]=tick;
        }
    }
}
