package dev.chronicle;

import java.util.*;
import static dev.chronicle.Game.*;

/**
 * Read-only GT5U 5.09.54.279 / MUI2 client observation adapter.
 * GUI coordinates must be bound by actual PosGuiData (or exact legacy slot identity).
 * No NBT, server RPC, slot mutation, click interception, or guessed processing receipt.
 */
final class Production {
    private static final String MTE="gregtech.api.metatileentity.implementations.";
    private static final String BBF="gregtech.common.tileentities.machines.multi.MTEBrickedBlastFurnace";
    private static final String COKE="gregtech.common.tileentities.machines.multi.MTECokeOven";
    private static final String MUI="com.cleanroommc.modularui.";
    private static final String MUI1="com.gtnewhorizons.modularui.";
    private static final String[] TIERS={"ULV","LV","MV","HV","EV","IV","LuV","ZPM","UV","UHV","UEV","UIV","UMV","UXV","MAX","ERROR"};
    private static final int MAX_SLOTS=192, MAX_LIST=64;
    private static final long GUI_SETTLE_TICKS=10, LEGACY_MATCH_TICKS=40;
    private static final Map<String,Map<String,Object>> descriptions=new HashMap<>();
    private static final int MAX_CONTROLLER_HISTORY=4096, MAX_STRUCTURE_ERRORS=64;
    private static final Set<String> observedOperation=new LinkedHashSet<>();
    private static final Map<Pos,Integer> controllersAt=new LinkedHashMap<>();
    private static final Map<String,Boolean> priorFormation=new LinkedHashMap<>();
    private static final String[] MAINTENANCE_TOOLS={"wrench","screwdriver","soft_mallet","hard_hammer","soldering_tool","crowbar"};
    private static final Set<String> SHUTDOWN_KEYS=new HashSet<>(Arrays.asList("power_loss","pollution_fail","fluid_output_failed","item_output_failed","structure_incomplete","no_repair","no_turbine","no_rotor","wind_low","wind_high","no_machine_part","insufficient_dynamo","overheat_fail","out_of_item","out_of_fluid","out_of_stuff","missing_condensate","computation_loss"));
    private static Candidate candidate;
    private static View view;

    private Production(){}
    static void reset(){candidate=null;view=null;descriptions.clear();observedOperation.clear();controllersAt.clear();priorFormation.clear();}
    static void finish(Sink sink){close(sink,"session_end");candidate=null;}
    static void worldChanged(Sink sink){close(sink,"client_context_changed");candidate=null;}
    static boolean is(Object o,String name){Class<?> c=cls(name);return c!=null && c.isInstance(o);}
    static String clean(Object value) {
        if(!(value instanceof String))return null;
        String s=((String)value).replaceAll("\\u00a7.","").replaceAll("[\\p{Cntrl}]","").trim();
        if(s.length()>160)s=s.substring(0,160);
        return s.isEmpty()?null:s;
    }

    static Map<String,Object> describe(BlockInfo b) {
        String category="block";
        String lower=b.id.toLowerCase(Locale.ROOT);
        boolean pipe=is(b.tile,"gregtech.api.metatileentity.BaseMetaPipeEntity") || is(b.mte,"gregtech.api.metatileentity.MetaPipeEntity");
        boolean multi=is(b.mte,MTE+"MTEMultiBlockBase")||is(b.mte,BBF);
        boolean ore=is(b.block,"gregtech.common.blocks.GTBlockOre");
        if(pipe)category="pipe";
        else if(multi)category="controller";
        else if(b.machine>=0)category="machine";
        else if(ore)category="ore";
        else if(lower.startsWith("gregtech:gt.blockcasings"))category="casing";
        else if(lower.contains("pipe")||lower.contains("conduit"))category="pipe";
        else if(lower.contains("ore"))category="ore_candidate";
        String key=b.id+"|"+b.meta+"|"+b.machine+"|"+(b.mte==null?"":b.mte.getClass().getName())+"|"+category;
        Map<String,Object> existing=descriptions.get(key);
        if(existing!=null)return existing;
        Map<String,Object> d=data("category",category);
        if((category.equals("pipe")&&!pipe)||category.equals("ore_candidate"))d.put("category_basis","registry_name_only");
        if(b.machine>=0 && !pipe){
            String name=clean(call(b.mte,n("getLocalName")));
            if(name==null)name=clean(call(b.tile,n("getLocalName")));
            if(name!=null)d.put("machine_name",name);
            String nameKey=clean(call(b.mte,n("getLocalNameKey")));
            if(nameKey!=null)d.put("machine_name_key",nameKey);
            d.put("machine_kind",multi?"multiblock_controller":(is(b.mte,MTE+"MTEBasicMachine")?"singleblock_processor":"machine"));
            if(b.mte!=null)d.put("machine_class",b.mte.getClass().getSimpleName());
            // Steam tier 1/2 does NOT mean an LV/MV electrical machine. Prefer actual steam power API.
            boolean steam=Boolean.TRUE.equals(call(b.tile,n("isSteampowered")))||
                    is(b.mte,MTE+"MTEBasicMachineBronze")||
                    is(b.mte,"gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.MTESteamMultiBlockBase");
            int tier= intVal(field(b.mte,"mTier"),-1);
            Object variant=call(b.mte,n("getTieredVariant"));
            String v=variant instanceof Enum?((Enum<?>)variant).name():null;
            if(steam) {
                d.put("machine_tier","Steam");
                if(v!=null)d.put("steam_variant",v);
                if(is(b.mte,MTE+"MTEBasicMachineBronze")&&(tier==1||tier==2))d.put("steam_pressure",tier==2?"high":"low");
            } else if(is(b.mte,BBF)||is(b.mte,COKE)) {
                d.put("machine_tier","Primitive");
            } else if(!multi && is(b.mte,MTE+"MTETieredMachineBlock") && tier>=0 && tier<TIERS.length) {
                d.put("machine_tier",TIERS[tier]);d.put("machine_tier_index",tier);
            }
            Object map=call(b.mte,n("getRecipeMap"));
            String mapKey=clean(field(map,"unlocalizedName"));
            if(mapKey!=null)d.put("recipe_map_key",mapKey);
        }
        if(ore) {
            Object mat=call(b.block,n("getMaterial"),b.meta);
            Object material=call(mat,n("name"));
            if(material instanceof String)d.put("ore_material",material);
            Object small=call(b.block,n("isSmallOre"),b.meta);
            if(small instanceof Boolean)d.put("ore_small",small);
        }
        Map<String,Object> immutable=Collections.unmodifiableMap(d);
        if(descriptions.size()<4096)descriptions.put(key,immutable);
        return immutable;
    }

    private static final class Candidate {
        final Pos pos;final Object tile,mte;final long tick;
        Candidate(Pos pos,BlockInfo b,long tick){this.pos=pos;tile=b.tile;mte=b.mte;this.tick=tick;}
    }
    static void rightClicked(Pos pos,BlockInfo b,long tick) {
        candidate=b!=null&&b.machine>=0&&b.tile!=null&&!"pipe".equals(b.descriptor.get("category"))?new Candidate(pos,b,tick):null;
    }
    private static final class Bound {
        final Pos pos;final BlockInfo b;final Object container,screen;final String kind;final int window;
        Bound(Pos p,BlockInfo b,Object c,Object screen,String kind){
            pos=p;this.b=b;container=c;this.screen=screen;this.kind=kind;window=intVal(field(c,"field_75152_c","windowId"),-1);
        }
        Map<String,Object> data(){
            Map<String,Object> d=pos.data();b.add(d,"");d.put("gui_kind",kind);
            if(window>=0)d.put("window_id",window);
            return d;
        }
    }
    private static final class View {
        final Bound bound;final long opened;
        Map<String,SlotSnapshot> slots;
        Map<String,SlotSnapshot> fluids;
        long stableSince=-1,syncReadySince=-1; boolean settled;
        Integer circuit,progressBucket;Boolean formed,progressAvailable,formedPending,lastOperationActive,lastOperationFormed;
        long formedSince=-1,diagnosticTick=-100,configurationTick=-100,topologySince=-1;boolean formedCurrentConfirmed;
        Map<String,Object> diagnostics,configuration;
        Map<String,SlotSnapshot> stableTopologyItems,stableTopologyFluids,pendingTopologyItems,pendingTopologyFluids;
        Integer lastProgressTicks,lastMaximumTicks;Double lastFraction;
        long progressTick,lastProgressSample=-1,lastSlotSample=-1,lastPollTick;
        Object widgetPanel,progressWidget;long widgetSearchTick=-100;
        Map<String,Object> pendingOutput;
        View(Bound b,long tick){bound=b;opened=tick;lastPollTick=tick;}
        void resetSync(){slots=null;fluids=null;stableSince=-1;syncReadySince=-1;settled=false;circuit=null;formed=null;formedPending=null;formedSince=-1;formedCurrentConfirmed=false;diagnosticTick=-100;configurationTick=-100;topologySince=-1;stableTopologyItems=null;stableTopologyFluids=null;pendingTopologyItems=null;pendingTopologyFluids=null;diagnostics=null;configuration=null;lastOperationActive=null;lastOperationFormed=null;progressAvailable=null;progressBucket=null;
            lastProgressTicks=null;lastMaximumTicks=null;lastFraction=null;pendingOutput=null;lastProgressSample=-1;lastSlotSample=-1;
            widgetPanel=null;progressWidget=null;widgetSearchTick=-100;}
    }
    private static Object currentContainer(Object p) {
        return field(p,"field_71070_bA","openContainer");
    }
    private static Bound bind(Object p,Object w,long tick) {
        Object screen=field(mc(),"field_71462_r","currentScreen");
        Object c=currentContainer(p);
        if(screen==null||c==null||c==field(p,"field_71069_bz","inventoryContainer"))return null;
        // The displayed GuiContainer must wrap exactly the local player's current openContainer.
        if(field(screen,"field_147002_h","inventorySlots")!=c)return null;
        if(is(c,MUI+"screen.ModularContainer") && is(screen,MUI+"screen.GuiContainerWrapper")) {
            if(call(c,n("getPlayer"))!=p||!Boolean.FALSE.equals(call(c,n("isClientOnly"))))return null;
            Object gd=call(c,n("getGuiData"));
            // Exact PosGuiData excludes SidedPosGuiData (covers) and item-only screens.
            if(gd==null||!gd.getClass().getName().equals(MUI+"factory.PosGuiData"))return null;
            if(call(gd,n("getPlayer"))!=p||call(gd,n("getWorld"))!=w)return null;
            int x=intVal(call(gd,n("getX")),Integer.MIN_VALUE),y=intVal(call(gd,n("getY")),-1),z=intVal(call(gd,n("getZ")),Integer.MIN_VALUE);
            if(x==Integer.MIN_VALUE||z==Integer.MIN_VALUE||y<0||y>255)return null;
            Pos pos=new Pos(x,y,z,dim(p));BlockInfo b=at(w,pos);
            if(b==null||b.machine<0||b.mte==null||b.tile==null||"pipe".equals(b.descriptor.get("category")))return null;
            if(call(gd,n("getTileEntity"))!=b.tile)return null;
            return new Bound(pos,b,c,screen,"gregtech_mui2_pos_gui");
        }
        // Legacy GUI1 has no PosGuiData. Never guess from the last click alone; require the
        // actual displayed machine-owned slot inventory/handler object to match the clicked TE.
        if(!is(c,MUI1+"common.internal.wrapper.ModularUIContainer")||!is(screen,MUI1+"common.internal.wrapper.ModularGui"))return null;
        if(candidate==null||tick-candidate.tick>LEGACY_MATCH_TICKS||candidate.pos.d!=dim(p))return null;
        BlockInfo b=at(w,candidate.pos);
        if(b==null||b.tile!=candidate.tile||b.mte!=candidate.mte||b.machine<0)return null;
        Object handler=field(b.mte,"inventoryHandler");
        Object raw=field(c,"field_75151_b","inventorySlots");boolean matched=false;
        if(raw instanceof List) {
            int seen=0;
            for(Object slot:(List<?>)raw) {
                if(++seen>MAX_SLOTS)break;
                if(owned(slot,b,handler)){matched=true;break;}
            }
        }
        return matched?new Bound(candidate.pos,b,c,screen,"gregtech_mui1_exact_inventory_identity"):null;
    }
    private static boolean owned(Object slot,BlockInfo b,Object handler) {
        Object slotHandler=call(slot,n("getItemHandler"));
        Object inv=field(slot,"field_75224_c","inventory");
        return (handler!=null && slotHandler==handler)||(b.tile!=null&&inv==b.tile);
    }
    private static int slotIndex(Object slot) {
        return intVal(call(slot,n("getSlotIndex")),intVal(field(slot,"field_75225_a","slotIndex","index"),-1));
    }
    private static String role(BlockInfo b,int index) {
        if(index<0)return "unknown";
        if(is(b.mte,MTE+"MTEBasicMachine")){
            int input=intVal(call(b.mte,n("getInputSlot")),-1),count=intVal(field(b.mte,"mInputSlotCount"),0);
            int output=intVal(call(b.mte,n("getOutputSlot")),-1);Object arr=field(b.mte,"mOutputItems");
            int outputs=arr instanceof Object[]?((Object[])arr).length:0;
            if(Boolean.TRUE.equals(call(b.mte,n("allowSelectCircuit")))&&index==intVal(call(b.mte,n("getCircuitSlot")),-1))return "circuit";
            if(input>=0&&count>0&&index>=input&&index-input<count)return "input";
            if(output>=0&&outputs>0&&index>=output&&index-output<outputs)return "output";
        }
        // Exact 2.9.3 UI definitions: BBF has three input slots 0..2 and
        // three output slots 3..5; coke oven controller has input 0/output 1.
        if(is(b.mte,BBF))return index<3?"input":(index<6?"output":"unknown");
        if(is(b.mte,COKE))return index==0?"input":(index==1?"output":"unknown");
        if(is(b.mte,MTE+"MTEHatchCokeOven")){
            Object mode=field(b.mte,"mode");
            if(mode instanceof Enum&&index==0){
                String n=((Enum<?>)mode).name();
                if(n.equals("Input"))return "input";
                if(n.equals("OutputItem"))return "output";
            }
            return "unknown";
        }
        if(is(b.mte,MTE+"MTEHatchInputBus")){
            if(Boolean.TRUE.equals(call(b.mte,n("allowSelectCircuit")))&&index==intVal(call(b.mte,n("getCircuitSlot")),-1))return "circuit";
            if(Boolean.TRUE.equals(call(b.mte,n("isValidSlot"),index)))return "input";
        }
        if(is(b.mte,MTE+"MTEHatchOutputBus")&&Boolean.TRUE.equals(call(b.mte,n("isValidSlot"),index)))return "output";
        return "unknown";
    }
    private static Map<String,Object> item(Object stack,Map<String,Object> previous) {
        int count=intVal(field(stack,"field_77994_a","stackSize"),0);if(count<=0)return null;
        String id=itemId(stack);if(id==null)return null;
        int meta=itemMeta(stack);
        boolean plain=Boolean.FALSE.equals(call(stack,n("func_77942_o","hasTagCompound")));
        // Cache only detached ID/meta/count/default-name maps, never mutable ItemStack or NBT.
        // A newly tagged stack must lose even the previously known default display label.
        if(previous!=null&&id.equals(previous.get("item"))&&Objects.equals(meta,previous.get("meta"))&&
                Objects.equals(count,previous.get("count"))&&plain==previous.containsKey("display_name"))return previous;
        Map<String,Object>d=data("item",id,"meta",meta,"count",count);
        if(plain){String name=displayName(stack);if(name!=null)d.put("display_name",name);}return d;
    }
    private static Map<String,Object> fluid(Object stack) {
        if(stack==null)return null;
        String id=clean(call(call(stack,n("getFluid")),n("getName")));
        int amount=intVal(field(stack,"amount"),0);
        return id==null||amount<=0?null:data("fluid",id,"amount_mb",amount);
    }
    private static final class SlotSnapshot {
        final int index;final String role;final Map<String,Object> stack;
        SlotSnapshot(int i,String r,Map<String,Object> s){index=i;role=r;stack=s;}
        @Override public boolean equals(Object o){return o instanceof SlotSnapshot&&index==((SlotSnapshot)o).index&&role.equals(((SlotSnapshot)o).role)&&Objects.equals(stack,((SlotSnapshot)o).stack);}
        @Override public int hashCode(){return Objects.hash(index,role,stack);}
    }
    private static Map<String,SlotSnapshot> snapshot(Bound b,Map<String,SlotSnapshot> previous) {
        Map<String,SlotSnapshot> slots=new LinkedHashMap<>();
        Object raw=field(b.container,"field_75151_b","inventorySlots");
        Object handler=field(b.b.mte,"inventoryHandler");
        if(!(raw instanceof List))return slots;
        int seen=0;
        for(Object slot:(List<?>)raw) {
            if(++seen>MAX_SLOTS)break;
            if(!owned(slot,b.b,handler))continue; // never record player or neighboring storage slots as machine IO
            int index=slotIndex(slot); if(index<0)continue;
            String r=role(b.b,index);
            Object stack;
            if(b.kind.equals("gregtech_mui2_pos_gui")){
                Object sh=call(slot,n("getSyncHandler"));
                if(!is(sh,MUI+"value.sync.ItemSlotSH"))continue;
                // Cached ItemStack is normally populated by server sync, but can share identity
                // with the displayed slot. Evidence is explicitly a local sync cache, not a transaction receipt.
                stack=field(sh,"lastStoredItem");
            } else {
                stack=call(slot,n("func_75211_c","getStack"));
            }
            String key="item:"+index;SlotSnapshot old=previous==null?null:previous.get(key);
            Map<String,Object> details=item(stack,old==null?null:old.stack);
            slots.putIfAbsent(key,old!=null&&r.equals(old.role)&&Objects.equals(details,old.stack)?old:new SlotSnapshot(index,r,details));
        }
        return slots;
    }

    private static Object mainPsm(Bound b) {
        if(!b.kind.equals("gregtech_mui2_pos_gui"))return null;
        Object psm=call(call(b.container,n("getSyncManager")),n("getMainPSM"));
        if(!Boolean.TRUE.equals(call(psm,n("isInitialised"))))return null;
        return psm;
    }
    private static Object cached(Object psm,String key,String type) {
        Object sh=call(psm,n("getSyncHandlerFromMapKey"),key+":0");
        return is(sh,MUI+"value.sync."+type)?call(sh,n("getValue")):null;
    }
    private static Map<String,SlotSnapshot> fluidSnapshot(Bound b,Object psm) {
        Map<String,SlotSnapshot> result=new LinkedHashMap<>();
        boolean basic=is(b.b.mte,MTE+"MTEBasicMachine");
        boolean coke=is(b.b.mte,COKE);
        boolean cokeHatch=is(b.b.mte,MTE+"MTEHatchCokeOven") &&
                Boolean.TRUE.equals(cached(psm,"fluidOutput","BooleanSyncValue"));
        if(psm==null||!(basic||coke||cokeHatch))return result;
        Object in=basic?call(b.b.mte,n("getFluidTank")):null,out=basic?call(b.b.mte,n("getFluidOutputTank")):null;
        Object values=field(psm,"syncHandlers");
        if(!(values instanceof Map))return result;
        int i=0,fluidHandlers=0;Object soleFluid=null;
        for(Object sh:((Map<?,?>)values).values()){
            if(++i>256)break;
            if(!is(sh,MUI+"value.sync.FluidSlotSyncHandler"))continue;
            fluidHandlers++;soleFluid=sh;
            Object tank=call(sh,n("getFluidTank"));String r=null;
            if(tank!=null&&tank==in&&tank!=out)r="input";
            if(tank!=null&&tank==out&&tank!=in)r="output";
            if(r!=null)result.putIfAbsent(r,new SlotSnapshot(r.equals("input")?0:1,r,fluid(call(sh,n("getValue")))));
        }
        // The coke oven and its fluid-output hatch instantiate their own sole
        // output-only GUI tank rather than exposing the same tank object.
        if((coke||cokeHatch)&&fluidHandlers==1&&i<=256)
            result.put("output",new SlotSnapshot(1,"output",fluid(call(soleFluid,n("getValue")))));
        return result;
    }
    private static List<Object> nonempty(Map<String,SlotSnapshot> slots) {
        List<Object> out=new ArrayList<>();
        for(SlotSnapshot s:slots.values())if(s.stack!=null)out.add(data("slot",s.index,"index",s.index,"role",s.role,"stack",s.stack));
        return out;
    }
    private static List<Object> changes(Map<String,SlotSnapshot> old,Map<String,SlotSnapshot> now) {
        List<Object> result=new ArrayList<>();
        // Ignore dynamic widget topology (e.g. slot hidden by config), not an extraction.
        for(Map.Entry<String,SlotSnapshot> e:now.entrySet()){
            SlotSnapshot after=e.getValue(),before=old.get(e.getKey());
            if(before==null||!before.role.equals(after.role)||Objects.equals(before.stack,after.stack))continue;
            result.add(data("slot",after.index,"index",after.index,"role",after.role,"before",before.stack,"after",after.stack));
        }
        return result;
    }
    private static boolean sameTopology(Map<String,SlotSnapshot> old,Map<String,SlotSnapshot> now){
        if(old==null||now==null||old.size()!=now.size())return false;
        for(Map.Entry<String,SlotSnapshot> e:old.entrySet()){
            SlotSnapshot a=now.get(e.getKey());if(a==null||a.index!=e.getValue().index||!a.role.equals(e.getValue().role))return false;
        }return true;
    }
    private static Map<String,Object> roleCounts(Map<String,SlotSnapshot> slots){
        Map<String,Object> result=new LinkedHashMap<>();for(SlotSnapshot slot:slots.values())result.put(slot.role,intVal(result.get(slot.role),0)+1);return result;
    }
    private static class Net {
        final String role;final Map<String,Object> stack;long before,after;
        Net(String role,Map<String,Object> stack){this.role=role;this.stack=stack;}
    }
    /** Net received-cache differences across exactly the same visible slot topology. Moving
     * an item between two slots of the same role is not itself an output or an input change.
     * These are local snapshot differences, not gross produced, consumed or transported units. */
    private static List<Object> roleNet(Map<String,SlotSnapshot> before,Map<String,SlotSnapshot> after,boolean isFluid){
        List<Object> result=new ArrayList<>();if(!sameTopology(before,after))return result;
        Map<String,Net> totals=new LinkedHashMap<>();
        for(int pass=0;pass<2;pass++)for(SlotSnapshot s:(pass==0?before:after).values()){
            Map<String,Object> item=s.stack;if(item==null)continue;
            Object id=item.get(isFluid?"fluid":"item");if(!(id instanceof String))continue;
            String key=s.role+"|"+id+(isFluid?"":"|"+item.get("meta"));
            Net n=totals.get(key);if(n==null){n=new Net(s.role,item);totals.put(key,n);}
            int count=intVal(item.get(isFluid?"amount_mb":"count"),0);if(count<0)continue;
            if(pass==0)n.before+=count;else n.after+=count;
        }
        for(Net n:totals.values()){
            long delta=n.after-n.before;if(delta==0)continue;Map<String,Object> row=data("role",n.role);
            if(isFluid){row.put("fluid",n.stack.get("fluid"));row.put("before_amount_mb",n.before);row.put("after_amount_mb",n.after);row.put("delta_mb",delta);}
            else{row.put("item",n.stack.get("item"));row.put("meta",n.stack.get("meta"));if(n.stack.containsKey("display_name"))row.put("display_name",n.stack.get("display_name"));
                row.put("before_count",n.before);row.put("after_count",n.after);row.put("delta",delta);}
            result.add(row);
        }return result;
    }
    private static void close(Sink sink,String reason) {
        if(view==null)return;
        Map<String,Object> out=view.bound.data();out.put("evidence","client_displayed_container");
        out.put("reason",reason);out.put("observation_settled",view.settled);
        out.put("observed_gui_ticks",Math.max(0,view.lastPollTick-view.opened));
        if(view.lastSlotSample>=0)out.put("last_slot_sample_client_tick",view.lastSlotSample);
        sink.emit("machine_gui_close_observed",out);view=null;
    }
    private static double fraction(View v,long tick) {
        Object screen=call(v.bound.screen,n("getScreen"));Object panel=call(screen,n("getMainPanel"));
        if(panel==null)return Double.NaN;
        if(v.widgetPanel!=panel){v.widgetPanel=panel;v.progressWidget=null;v.widgetSearchTick=-100;}
        // Widget trees of large UIs can be expensive. The actual main panel owns this
        // widget for the lifetime of the opened view; refresh bounded traversal every 20 ticks.
        if(tick-v.widgetSearchTick>=20){
            v.progressWidget=null;v.widgetSearchTick=tick;
            Deque<Object> walk=new ArrayDeque<>();walk.add(panel);int visited=0;
            while(!walk.isEmpty()&&visited++<256){
                Object widget=walk.removeFirst();
                if(is(widget,"gregtech.common.modularui2.widget.GTProgressWidget")){v.progressWidget=widget;break;}
                Object children=call(widget,n("getChildren"));
                if(children instanceof Iterable){int added=0;for(Object child:(Iterable<?>)children){
                    if(++added>256||walk.size()>=256)break;if(child!=null)walk.addLast(child);
                }}
            }
        }
        if(v.progressWidget!=null){Object value=call(call(v.progressWidget,n("getDoubleValue")),n("getDoubleValue"));
            if(value instanceof Number){double f=dVal(value);if(Double.isFinite(f)&&f>=0&&f<=1.01)return Math.min(1,f);}}
        return Double.NaN;
    }
    @SuppressWarnings("unchecked")
    private static List<Object> pendingItems(Object o,Map<String,Object> previousOutput) {
        List<Object> result=new ArrayList<>();if(!(o instanceof List))return result;
        Object prev=previousOutput==null?null:previousOutput.get("items");List<?> prior=prev instanceof List?(List<?>)prev:Collections.emptyList();
        int n=0;for(Object s:(List<?>)o){if(++n>MAX_LIST)break;Object old=result.size()<prior.size()?prior.get(result.size()):null;
            Map<String,Object>d=item(s,old instanceof Map?(Map<String,Object>)old:null);if(d!=null)result.add(d);}return result;
    }
    private static List<Object> pendingFluids(Object o) {
        List<Object> result=new ArrayList<>();if(!(o instanceof List))return result;
        int n=0;for(Object s:(List<?>)o){if(++n>MAX_LIST)break;Map<String,Object>d=fluid(s);if(d!=null)result.add(d);}return result;
    }
    private static boolean multiController(Bound b){return is(b.b.mte,MTE+"MTEMultiBlockBase")||is(b.b.mte,BBF)||is(b.b.mte,COKE);}
    private static String controllerKey(Bound b){return b.pos.d+"|"+b.pos.x+"|"+b.pos.y+"|"+b.pos.z+"|"+b.b.machine;}
    private static void observeController(Bound b,Sink sink){
        if(!multiController(b))return;
        Integer before=controllersAt.get(b.pos);Integer now=b.b.machine;
        if(before!=null&&!before.equals(now)){
            Map<String,Object>d=b.data();d.put("previous_controller_meta_id",before);d.put("controller_meta_id",now);
            d.put("configuration_transition","controller_variant_differs_since_previous_observation");d.put("upgrade_confirmed",false);
            d.put("evidence","client_loaded_controller_identity_at_same_position");d.put("configuration_scope","controller_identity_not_physical_upgrade_or_replacement_reason");
            sink.emit("multiblock_configuration_observed",d);
        }
        if(before!=null||controllersAt.size()<MAX_CONTROLLER_HISTORY)controllersAt.put(b.pos,now);
    }
    /** Require agreement of the two server-synced GUI caches plus two distinct client
     * ticks. A reopening is a fresh observation, not proof a machine formed just now. */
    private static void formation(View v,Bound b,Object psm,long tick,Sink sink){
        Object formed=cached(psm,"machine","BooleanSyncValue"),err=cached(psm,"errorID","IntSyncValue");
        v.formedCurrentConfirmed=false;
        if(!(formed instanceof Boolean)||!(err instanceof Number)||(((intVal(err,0)&64)==0)!=(Boolean)formed)){
            v.formedPending=null;v.formedSince=-1;return;
        }
        Boolean f=(Boolean)formed;
        if(!Objects.equals(v.formedPending,f)){v.formedPending=f;v.formedSince=tick;return;}
        if(tick-v.formedSince<2)return;
        v.formedCurrentConfirmed=Boolean.TRUE.equals(f);
        if(Objects.equals(v.formed,f))return;
        String key=controllerKey(b);Boolean previousSeen=priorFormation.get(key);
        Map<String,Object>d=b.data();d.put("structure_formed",f);d.put("initial_observation",v.formed==null);
        d.put("error_id",intVal(err,0));d.put("stable_sample_ticks",Math.max(0,tick-v.formedSince));
        if(v.formed!=null){d.put("previous_structure_formed",v.formed);d.put("formation_transition",f?"formed_after_observed_incomplete":"incomplete_after_observed_formed");}
        else if(previousSeen!=null&&!Objects.equals(previousSeen,f)){
            d.put("previous_structure_formed",previousSeen);d.put("formation_transition","different_state_after_observation_gap");
        }else d.put("formation_transition","initial_state_observed");
        d.put("evidence","gregtech_mui2_gui_cache_flags");d.put("timing","client_observation_not_formation_instant");
        d.put("physical_topology_verified",false);d.put("upgrade_confirmed",false);
        sink.emit("multiblock_structure_observed",d);v.formed=f;
        if(previousSeen!=null||priorFormation.size()<MAX_CONTROLLER_HISTORY)priorFormation.put(key,f);
    }
    /** Only fixed registry keys, not arbitrary user-entered GUI text, names in an
     * ItemStack tag, diagnostic display strings or raw network/NBT payloads. */
    private static String token(Object value){String text=value instanceof String?(String)value:null;return text!=null&&text.matches("[A-Za-z0-9_.:-]{1,120}")?text:null;}
    private static Boolean syncedBoolean(Object psm,String key){Object value=cached(psm,key,"BooleanSyncValue");return value instanceof Boolean?(Boolean)value:null;}
    private static Integer syncedInteger(Object psm,String key){Object value=cached(psm,key,"IntSyncValue");return value instanceof Number?((Number)value).intValue():null;}
    private static void addIf(Map<String,Object> out,String key,Object value){if(value!=null)out.put(key,value);}
    private static Map<String,Object> structureErrorDetail(Object error,String id){
        String cls=error.getClass().getName(),prefix="gregtech.api.structure.error.";
        Map<String,Object> d=data("structure_error_id",id);
        if(cls.equals(prefix+"PositionedStructureError")){
            Object x=field(error,"x"),y=field(error,"y"),z=field(error,"z");
            if(!(x instanceof Number)||!(y instanceof Number)||!(z instanceof Number))return null;
            d.put("error_x",((Number)x).intValue());d.put("error_y",((Number)y).intValue());d.put("error_z",((Number)z).intValue());
            d.put("position_scope","coordinates_from_synced_structure_error_not_scanned_world");
            Object expected=field(error,"expectedBlocks");if(expected instanceof List){List<String> keys=new ArrayList<>();int n=0;
                for(Object v:(List<?>)expected){if(n++>=8)break;String key=token(v);if(key!=null)keys.add(key);}
                d.put("expected_block_keys",keys);d.put("expected_block_entry_count",((List<?>)expected).size());d.put("expected_block_keys_truncated",((List<?>)expected).size()>8);}
            return d;
        }
        String key=null;
        if(cls.equals(prefix+"SingletonStructureError"))key=token(field(error,"langKey"));
        else if(cls.equals(prefix+"TranslatableStructureError")){
            Object message=field(error,"message");if(message!=null&&message.getClass().getName().equals(prefix+"LangText"))key=token(field(message,"key"));
        }
        // Only GT's actual localization namespace; never serialize the message arguments,
        // literal/custom text, raw NBT or call getDisplayString on a server-synced error.
        if(key!=null&&key.startsWith("GT5U.gui.text.structure_error.")){d.put("translation_key",key);return d;}
        return null;
    }
    private static Map<String,Object> structureErrors(Object psm){
        Object errors=cached(psm,"structureErrors","GenericListSyncHandler");if(!(errors instanceof List))return Collections.emptyMap();
        List<?> values=(List<?>)errors;Map<String,Integer> counts=new TreeMap<>();int seen=0,detailCount=0;
        List<Map<String,Object>> details=new ArrayList<>();
        for(Object error:values){if(seen++>=MAX_STRUCTURE_ERRORS)break;
            if(!is(error,"gregtech.api.structure.error.StructureError"))continue;
            Object id=call(error,n("getId"));if(id instanceof Enum){String name=((Enum<?>)id).name();counts.put(name,counts.getOrDefault(name,0)+1);
                Map<String,Object> detail=structureErrorDetail(error,name);if(detail!=null){detailCount++;if(details.size()<16)details.add(detail);}}
        }
        details.sort(Comparator.comparing(Json::encode));
        List<Object> rows=new ArrayList<>();for(Map.Entry<String,Integer> entry:counts.entrySet())rows.add(data("structure_error_id",entry.getKey(),"observed_entries",entry.getValue()));
        return data("structure_error_ids",rows,"structure_error_entry_count",values.size(),"structure_error_ids_truncated",values.size()>MAX_STRUCTURE_ERRORS,
                "structure_error_details",details,"structure_error_details_truncated",detailCount>details.size()||values.size()>MAX_STRUCTURE_ERRORS,
                "structure_error_scope","synced_error_list_not_physical_block_map");
    }
    private static void diagnostics(View v,Bound b,Object psm,long tick,Sink sink,boolean multi){
        if(tick-v.diagnosticTick<5)return;v.diagnosticTick=tick;
        Map<String,Object> state=new LinkedHashMap<>();
        if(multi){
            Integer error=syncedInteger(psm,"errorID");Boolean formed=syncedBoolean(psm,"machine");
            // Initial false+0 or other contradictory structure fields are unknown, not a clean bill of health.
            if(error!=null&&formed!=null&&(((error&64)==0)==formed)){
                state.put("error_id",error);List<String> missing=new ArrayList<>();for(int i=0;i<MAINTENANCE_TOOLS.length;i++)if((error&(1<<i))!=0)missing.add(MAINTENANCE_TOOLS[i]);
                state.put("maintenance_tools_missing",missing);state.put("structure_incomplete_flag",(error&64)!=0);state.put("unknown_error_bits",error&~127);
                Integer maint=syncedInteger(psm,"maintCount");if(maint!=null&&maint>=0&&maint<=6&&maint==missing.size())state.put("maintenance_issue_count",maint);
                if((error&64)!=0)state.putAll(structureErrors(psm));
            }
            Boolean active=syncedBoolean(psm,"machineActive"),allowed=syncedBoolean(psm,"powerSwitch"),wasShutdown=syncedBoolean(psm,"wasShutdown");
            addIf(state,"active_gui_flag",active);addIf(state,"allowed_to_work_gui_flag",allowed);addIf(state,"was_shutdown_gui_flag",wasShutdown);
            Integer startup=syncedInteger(psm,"startupCheck");if(startup!=null)state.put("startup_check_active",startup>0);
            // GT's actual GUI displays a shutdown reason only when inactive and work disabled.
            // The 'none' reason is used by the power switch as well as generic stops.
            if(Boolean.TRUE.equals(wasShutdown)&&Boolean.FALSE.equals(active)&&Boolean.FALSE.equals(allowed)){
                Object reason=cached(psm,"shutdownReason","GenericSyncValue");
                if(is(reason,"gregtech.api.util.shutdown.ShutDownReason")){
                    String id=token(call(reason,n("getID"))),key=token(call(reason,n("getKey")));
                    addIf(state,"shutdown_reason_id",id);addIf(state,"shutdown_reason_key",key);
                    if(key!=null){state.put("shutdown_reason_category",key.equals("none")?"none_unspecified_or_manual":SHUTDOWN_KEYS.contains(key)?key:"unmapped_registry_reason");}
                    Object critical=call(reason,n("wasCritical"));if(critical instanceof Boolean)state.put("shutdown_reason_critical",critical);
                    if(reason.getClass().getName().equals("gregtech.api.util.shutdown.ReasonOutOfItem")){
                        Map<String,Object> required=item(field(reason,"requiredItem"),null);if(required!=null)state.put("shutdown_reason_required_item",required);
                    }else if(reason.getClass().getName().equals("gregtech.api.util.shutdown.ReasonOutOfFluid")){
                        Map<String,Object> required=fluid(field(reason,"requiredFluid"));if(required!=null)state.put("shutdown_reason_required_fluid",required);
                    }
                }
            }
            // The recipe check is its own synced cache. It may be stale, and a success
            // does not identify any exact recipe nor prove processing/output delivery.
            Object result=cached(psm,"checkRecipeResult","GenericSyncValue");
            if(is(result,"gregtech.api.recipe.check.CheckRecipeResult")){
                addIf(state,"recipe_check_result_id",token(call(result,n("getID"))));
                Object success=call(result,n("wasSuccessful")),persistent=call(result,n("persistsOnShutdown"));
                if(success instanceof Boolean)state.put("recipe_check_successful",success);
                if(persistent instanceof Boolean)state.put("recipe_check_persists_on_shutdown",persistent);
                if(result.getClass().getName().equals("gregtech.api.recipe.check.SimpleCheckRecipeResult"))
                    addIf(state,"recipe_check_translation_key",token(call(result,n("getTranslationKey"))));
            }
        }else if(is(b.b.mte,MTE+"MTEBasicMachine")){
            addIf(state,"powerfail_stuttering_gui_flag",syncedBoolean(psm,"powerfail"));addIf(state,"has_error_gui_flag",syncedBoolean(psm,"hasError"));
        }
        if(state.isEmpty()||Objects.equals(v.diagnostics,state))return;
        Map<String,Object>d=b.data();d.putAll(state);d.put("initial_observation",v.diagnostics==null);
        d.put("evidence","gregtech_mui2_synced_diagnostic_cache");d.put("diagnostic_scope","displayed_cache_state_not_inferred_stop_or_recipe_cause");
        if(state.containsKey("shutdown_reason_key")){Object duration=cached(psm,"shutdownDuration","LongSyncValue");if(duration instanceof Number&&((Number)duration).longValue()>=0)d.put("shutdown_duration_sample_seconds",((Number)duration).longValue());}
        v.diagnostics=state;sink.emit("machine_diagnostic_observed",d);
    }
    private static void configuration(View v,Bound b,Object psm,long tick,Sink sink){
        if(tick-v.configurationTick<5)return;v.configurationTick=tick;
        Map<String,Object> now=new LinkedHashMap<>();
        addIf(now,"machine_mode_index",syncedInteger(psm,"machineMode"));addIf(now,"recipe_lock_enabled",syncedBoolean(psm,"recipeLock"));
        addIf(now,"batch_mode_enabled",syncedBoolean(psm,"batchMode"));addIf(now,"input_separation_enabled",syncedBoolean(psm,"inputSeparation"));
        addIf(now,"machine_muffled",syncedBoolean(psm,"mufflerSyncer"));
        Object voiding=cached(psm,"voidExcess","EnumSyncValue");if(voiding instanceof Enum)now.put("voiding_mode",((Enum<?>)voiding).name());
        // Ancillary power panel keys are read only if genuinely present in this main cache.
        Integer max=syncedInteger(psm,"maxParallel");if(max!=null&&max>0)now.put("visible_max_parallel_limit",max);
        addIf(now,"always_max_parallel",syncedBoolean(psm,"alwaysMaxParallel"));
        addIf(now,"structure_recheck_pending_gui_flag",syncedBoolean(psm,"structureUpdateButton"));
        if(now.isEmpty())return;
        if(v.configuration==null)v.configuration=new LinkedHashMap<>();
        List<Object> changes=new ArrayList<>();for(Map.Entry<String,Object> value:now.entrySet()){
            boolean initial=!v.configuration.containsKey(value.getKey());Object previous=v.configuration.get(value.getKey());
            if(initial||!Objects.equals(previous,value.getValue()))changes.add(data("field",value.getKey(),"before",previous,"after",value.getValue(),"initial_observation",initial));
        }
        if(changes.isEmpty())return;
        Map<String,Object>d=b.data();d.put("configuration",now);d.put("changes",changes);d.put("initial_observation",v.configuration.isEmpty());
        d.put("evidence","gregtech_mui2_synced_configuration_cache");d.put("configuration_scope","visible_configuration_changes_not_physical_topology_or_upgrade");
        d.put("upgrade_confirmed",false);d.put("physical_topology_verified",false);v.configuration.putAll(now);sink.emit("multiblock_configuration_observed",d);
    }
    /** Only a verified controller GUI's visible owned slot topology. Dynamic hidden
     * widgets or configuration may change these counts; not a map of structure/hatches. */
    private static void topology(View v,Bound b,Map<String,SlotSnapshot> slots,Map<String,SlotSnapshot> fluids,long tick,Sink sink){
        if(!multiController(b))return;
        if(v.stableTopologyItems==null){v.stableTopologyItems=slots;v.stableTopologyFluids=fluids;return;}
        if(sameTopology(v.stableTopologyItems,slots)&&sameTopology(v.stableTopologyFluids,fluids)){
            v.pendingTopologyItems=null;v.pendingTopologyFluids=null;v.topologySince=-1;return;
        }
        if(!sameTopology(v.pendingTopologyItems,slots)||!sameTopology(v.pendingTopologyFluids,fluids)){
            v.pendingTopologyItems=slots;v.pendingTopologyFluids=fluids;v.topologySince=tick;return;
        }
        if(tick-v.topologySince<2)return;
        Map<String,Object>d=b.data();d.put("configuration_transition","stable_visible_slot_topology_changed");
        d.put("previous_item_slots_by_role",roleCounts(v.stableTopologyItems));d.put("item_slots_by_role",roleCounts(slots));
        d.put("previous_fluid_slots_by_role",roleCounts(v.stableTopologyFluids));d.put("fluid_slots_by_role",roleCounts(fluids));
        d.put("previous_visible_item_slot_count",v.stableTopologyItems.size());d.put("visible_item_slot_count",slots.size());
        d.put("previous_visible_fluid_slot_count",v.stableTopologyFluids.size());d.put("visible_fluid_slot_count",fluids.size());
        d.put("evidence","stable_client_displayed_owned_slot_topology");d.put("configuration_scope","visible_gui_topology_not_physical_multiblock_layout");
        d.put("physical_topology_verified",false);d.put("upgrade_confirmed",false);sink.emit("multiblock_configuration_observed",d);
        v.stableTopologyItems=slots;v.stableTopologyFluids=fluids;v.pendingTopologyItems=null;v.pendingTopologyFluids=null;v.topologySince=-1;
    }
    private static void firstOperation(View v,Bound b,Object psm,Map<String,Object> progress,double f,Integer pr,Integer max,Sink sink,boolean multi){
        if(!multiController(b))return;
        Boolean active=multi?syncedBoolean(psm,"machineActive"):b.b.active;
        String key=controllerKey(b);boolean advancing=false;
        if(Boolean.TRUE.equals(active)&&Boolean.TRUE.equals(v.lastOperationActive)&&v.lastFraction!=null){
            if(multi&&v.formedCurrentConfirmed&&Boolean.TRUE.equals(v.lastOperationFormed)&&pr!=null&&max!=null&&max>0&&Objects.equals(max,v.lastMaximumTicks)&&v.lastProgressTicks!=null)
                advancing=pr>v.lastProgressTicks;
            else if(!multi&&is(b.b.mte,BBF))advancing=f>v.lastFraction;
        }
        v.lastOperationActive=active;v.lastOperationFormed=multi?v.formedCurrentConfirmed:null;
        if(!advancing||observedOperation.size()>=MAX_CONTROLLER_HISTORY||!observedOperation.add(key))return;
        Map<String,Object>d=b.data();d.put("first_operation_observed_in_session",true);d.put("active_gui_or_visual_flag",true);
        d.put("structure_formed",multi?Boolean.TRUE:"unknown");d.put("progress_fraction",progress.get("progress_fraction"));d.put("previous_sample_fraction",Math.round(v.lastFraction*1000)/1000.0);
        if(pr!=null){d.put("progress_ticks",pr);d.put("previous_sample_progress_ticks",v.lastProgressTicks);d.put("max_progress_ticks",max);}
        d.put("evidence",multi?"gregtech_synced_formed_active_and_progress_advance":"gregtech_synced_progress_widget_and_visual_active_advance");
        d.put("operation_scope","first_observed_at_controller_position_and_meta_in_session_not_first_ever_operation_or_recipe_completion");
        d.put("product_delivery_confirmed",false);d.put("upgrade_confirmed",false);sink.emit("multiblock_operation_observed",d);
    }
    private static void machineGuiState(View v,Bound b,Object psm,long tick,Sink sink) {
        if(psm==null)return;
        Object circuit=cached(psm,"ghostCircuitIndex","IntSyncValue");
        if(circuit instanceof Number){
            int cfg=intVal(circuit,Integer.MIN_VALUE);
            if(cfg>=-1&&cfg<=32767&&!Objects.equals(v.circuit,cfg)){
                // GhostCircuitSyncHandler deliberately uses zero-based index (0 = config 1)
                // and -1 for no circuit. Never display the selector index as the circuit number.
                Map<String,Object> d=b.data();d.put("configuration_index",cfg);
                d.put("circuit_number",cfg==-1?null:cfg+1);
                if(v.circuit!=null){d.put("previous_configuration_index",v.circuit);d.put("previous_circuit_number",v.circuit==-1?null:v.circuit+1);}
                d.put("initial_observation",v.circuit==null);d.put("evidence","gregtech_mui2_ghost_circuit_index_cache");
                sink.emit("machine_circuit_observed",d);v.circuit=cfg;
            }
        }
        boolean multi=is(b.b.mte,MTE+"MTEMultiBlockBase");
        double f=Double.NaN;
        Map<String,Object> state=b.data();
        if(multi){
            formation(v,b,psm,tick,sink);configuration(v,b,psm,tick,sink);
            Object pr=cached(psm,"progressTime","IntSyncValue"),max=cached(psm,"maxProgressTime","IntSyncValue");
            if(pr instanceof Number && max instanceof Number){
                int progress=intVal(pr,-1),maximum=intVal(max,-1);
                if(progress>=0&&maximum>0&&progress<=maximum){
                    f=(double)progress/maximum;
                    state.put("progress_ticks",progress);state.put("max_progress_ticks",maximum);
                    Object items=cached(psm,"itemOutput","GenericListSyncHandler"),fluids=cached(psm,"fluidOutput","GenericListSyncHandler");
                    if(items instanceof List){state.put("pending_item_outputs",pendingItems(items,v.pendingOutput));state.put("pending_item_output_entries",((List<?>)items).size());state.put("pending_item_outputs_truncated",((List<?>)items).size()>MAX_LIST);}
                    if(fluids instanceof List){state.put("pending_fluid_outputs",pendingFluids(fluids));state.put("pending_fluid_output_entries",((List<?>)fluids).size());state.put("pending_fluid_outputs_truncated",((List<?>)fluids).size()>MAX_LIST);}
                    state.put("pending_outputs_not_delivered",true);
                } else if(progress==0&&maximum==0) {f=0;state.put("progress_ticks",0);state.put("max_progress_ticks",0);}
            }
        } else if(is(b.b.mte,MTE+"MTEBasicMachine")||is(b.b.mte,BBF)) {
            // BBF exposes the progress widget but not MTEMultiBlockBase's structure flags.
            f=fraction(v,tick);
        }
        if(!Double.isFinite(f)&&is(b.b.mte,COKE))f=fraction(v,tick);
        diagnostics(v,b,psm,tick,sink,multi);
        if(!Double.isFinite(f)){
            v.lastOperationActive=null;v.lastOperationFormed=null;
            // A single-block GUI divides progress by maxProgressTime. Zero-max produces
            // NaN/Infinity when idle or not yet synced; don't fabricate a 0% or a finished batch.
            if(Boolean.TRUE.equals(v.progressAvailable)){
                state.put("progress_available",false);state.put("progress_transition","value_unavailable");
                state.put("previous_sample_fraction",v.lastFraction);state.put("evidence","gregtech_mui2_synced_gui_cache");
                sink.emit("machine_progress_observed",state);v.progressAvailable=false;v.progressBucket=null;
                v.lastFraction=null;v.lastProgressTicks=null;v.lastMaximumTicks=null;v.pendingOutput=null;v.lastProgressSample=tick;
            }return;
        }
        state.put("progress_available",true);state.put("progress_fraction",Math.round(f*1000)/1000.0);
        state.put("evidence","gregtech_mui2_synced_gui_cache");
        int bucket=(int)Math.floor(f*4.0);
        Integer pr=state.get("progress_ticks") instanceof Integer?(Integer)state.get("progress_ticks"):null;
        Integer max=state.get("max_progress_ticks") instanceof Integer?(Integer)state.get("max_progress_ticks"):null;
        firstOperation(v,b,psm,state,f,pr,max,sink,multi);
        boolean initial=v.progressAvailable==null,availableAgain=Boolean.FALSE.equals(v.progressAvailable);
        boolean maxChanged=!initial&&!availableAgain&&!Objects.equals(max,v.lastMaximumTicks);
        // A large observed drop can be reset, restart, interruption, lag or a changing cycle.
        // It is NOT server confirmation of a produced batch. Exact tick values when available
        // catch resets within a single quartile, while tolerance avoids tiny jitter otherwise.
        boolean decrease=false;
        if(!maxChanged&&v.lastFraction!=null){
            if(pr!=null&&v.lastProgressTicks!=null&&max!=null&&max>0){int drop=v.lastProgressTicks-pr;decrease=drop>0&&(pr<=1||drop>=Math.max(1,max/10));}
            else decrease=v.lastFraction-f>=0.125||(v.lastFraction>=0.02&&f<=0.005);
        }
        Map<String,Object> outputs=data("items",state.get("pending_item_outputs"),"fluids",state.get("pending_fluid_outputs"),"max",max,
                "item_entries",state.get("pending_item_output_entries"),"fluid_entries",state.get("pending_fluid_output_entries"));
        boolean pendingChanged=!Objects.equals(outputs,v.pendingOutput);
        if(v.progressBucket==null||pendingChanged||maxChanged||decrease||
                (bucket!=v.progressBucket&&tick-v.progressTick>=10)){
            state.put("initial_observation",initial);
            if(v.lastFraction!=null)state.put("previous_sample_fraction",Math.round(v.lastFraction*1000)/1000.0);
            if(v.lastProgressTicks!=null)state.put("previous_sample_progress_ticks",v.lastProgressTicks);
            if(v.lastProgressSample>=0)state.put("sample_interval_ticks",Math.max(0,tick-v.lastProgressSample));
            if(initial)state.put("progress_transition","initial_value_observed");
            else if(availableAgain)state.put("progress_transition","value_available_again");
            else if(maxChanged)state.put("progress_transition","max_progress_changed_not_completion");
            else if(decrease)state.put("progress_transition","progress_decreased_not_completion");
            else if(pendingChanged)state.put("progress_transition","pending_outputs_changed_not_delivered");
            else state.put("progress_transition","progress_bucket_changed");
            sink.emit("machine_progress_observed",state);v.progressBucket=bucket;v.progressTick=tick;v.pendingOutput=outputs;
        }
        v.progressAvailable=true;v.lastFraction=f;v.lastProgressTicks=pr;v.lastMaximumTicks=max;v.lastProgressSample=tick;
    }
    static void poll(Object p,Object w,long tick,Sink sink) {
        try {
            // Game calls once per client tick; no GUI, no expensive slot/widget sampling.
            if(view==null&&field(mc(),"field_71462_r","currentScreen")==null){if(candidate!=null&&tick-candidate.tick>LEGACY_MATCH_TICKS)candidate=null;return;}
            Bound b=bind(p,w,tick);
            // Legacy binding requires exact inventory identity at opening; keep watching
            // the same displayed container after the click matching window elapsed.
            if(b==null&&view!=null&&view.bound.kind.startsWith("gregtech_mui1")&&view.bound.container==currentContainer(p)
                    &&view.bound.screen==field(mc(),"field_71462_r","currentScreen")&&view.bound.pos.d==dim(p)){
                BlockInfo info=at(w,view.bound.pos);
                if(info!=null&&info.tile==view.bound.b.tile&&info.mte==view.bound.b.mte)b=view.bound;
            }
            if(view!=null&&(b==null||b.container!=view.bound.container||!b.pos.equals(view.bound.pos)||b.b.tile!=view.bound.b.tile||b.b.mte!=view.bound.b.mte))close(sink,b==null?"screen_left":"container_changed");
            if(b==null)return;
            watchMachine(b.pos,b.b);
            if(view==null){
                view=new View(b,tick);observeController(b,sink);
                Map<String,Object> d=b.data();d.put("evidence","client_displayed_container");
                d.put("association",b.kind);
                if(b.b.active!=null)d.put("active_visual",b.b.active);
                if(b.b.works!=null)d.put("allowed_to_work",b.b.works);
                sink.emit("machine_gui_open_observed",d);
            }
            view.lastPollTick=tick;
            // MUI2 declares panel sync readiness. Do not compare a not-yet-initialized
            // client cache with an established snapshot: reopen the baseline after it settles.
            Object psm=mainPsm(b);
            if(b.kind.startsWith("gregtech_mui2")&&psm==null){
                if(view.settled){Map<String,Object>d=b.data();d.put("evidence","client_panel_sync_unavailable");d.put("reason","initialization_or_sync_context_reset");sink.emit("machine_gui_sync_reset_observed",d);}
                view.resetSync();return;
            }
            if(view.syncReadySince<0)view.syncReadySince=tick;
            Object raw=field(b.container,"field_75151_b","inventorySlots");
            if(raw instanceof List&&((List<?>)raw).size()>64&&tick%2!=0)return; // adaptive cap, ordinary GT windows each tick
            Map<String,SlotSnapshot> slots=snapshot(b,view.slots);Map<String,SlotSnapshot> fluids=fluidSnapshot(b,psm);
            long sampleInterval=view.lastSlotSample<0?0:Math.max(0,tick-view.lastSlotSample);view.lastSlotSample=tick;
            if(!view.settled){
                if(!Objects.equals(view.slots,slots)||!Objects.equals(view.fluids,fluids))view.stableSince=tick;
                view.slots=slots;view.fluids=fluids;
                // Best-effort settle interval. Delayed sync can still look like a delta;
                // we never interpret a delta as a confirmed player action or server recipe.
                if(tick-view.syncReadySince<GUI_SETTLE_TICKS||tick-view.stableSince<4)return;
                view.settled=true;
                Map<String,Object>d=b.data();d.put("slots",nonempty(slots));d.put("fluid_slots",nonempty(fluids));
                d.put("evidence","initial_client_gui_snapshot_after_settle");d.put("known_slot_count",slots.size());d.put("known_fluid_slot_count",fluids.size());
                d.put("known_item_slots_by_role",roleCounts(slots));d.put("known_fluid_slots_by_role",roleCounts(fluids));
                d.put("slot_scope","visible_owned_gui_cache_only_not_full_machine_inventory");
                sink.emit("machine_slot_baseline_observed",d);
            } else {
                List<Object> diffs=changes(view.slots,slots),fluidDiffs=changes(view.fluids,fluids);
                if(!diffs.isEmpty()){
                    Map<String,Object> d=b.data();d.put("changes",diffs);
                    d.put("evidence",b.kind.startsWith("gregtech_mui2")?"client_synced_container_slots":"client_visible_container_snapshot");
                    d.put("attribution","unknown_no_causal_transaction");d.put("sample_interval_ticks",sampleInterval);
                    d.put("slot_topology_stable",sameTopology(view.slots,slots));d.put("role_net_changes",roleNet(view.slots,slots,false));
                    d.put("net_scope","same_visible_role_cache_net_change_not_production_or_transfer_total");
                    sink.emit("machine_slot_delta_observed",d);
                }
                if(!fluidDiffs.isEmpty()){
                    Map<String,Object>d=b.data();d.put("changes",fluidDiffs);d.put("evidence","gregtech_mui2_synced_fluid_slot_cache");
                    d.put("attribution","unknown_no_causal_transaction");d.put("sample_interval_ticks",sampleInterval);
                    d.put("slot_topology_stable",sameTopology(view.fluids,fluids));d.put("role_net_changes",roleNet(view.fluids,fluids,true));
                    d.put("net_scope","same_visible_role_cache_net_change_not_production_or_transfer_total");sink.emit("machine_fluid_delta_observed",d);
                }
                view.slots=slots;view.fluids=fluids;
            }
            topology(view,b,slots,fluids,tick,sink);machineGuiState(view,b,psm,tick,sink);
        } catch(RuntimeException|LinkageError unavailable) {
            // Fail closed for this observation; no arbitrary fallback association to a chest/player inventory.
            close(sink,"optional_gui_adapter_unavailable");
        }
    }
}
