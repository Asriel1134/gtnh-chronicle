package dev.chronicle;

import java.util.*;
import static dev.chronicle.Game.*;

/**
 * Observe only the displayed local storage GUI or a directly clicked Storage Drawers
 * tile's documented client cache. Vanilla OpenWindow carries no block coordinates:
 * never attach synthetic hopper/chest inventory contents to a guessed world tile.
 */
final class StorageCapture {
    private static final String DRAWERS="com.jaquadro.minecraft.storagedrawers.";
    private static final int MAX_SLOTS=128, MAX_DRAWERS=16, CLICK_TTL=40, MAX_FRONT=8;
    private static final long GUI_SETTLE=10, STABLE_TICKS=4;
    private static Click click;
    private static View view;
    private static final LinkedHashMap<Pos,Front> fronts=new LinkedHashMap<>();
    private static final Deque<Map<String,Object>> interactions=new ArrayDeque<>();
    private StorageCapture(){}
    static void reset(){click=null;view=null;fronts.clear();interactions.clear();}
    static void finish(Sink sink){close(sink,"session_end");click=null;fronts.clear();interactions.clear();}
    static void worldChanged(Sink sink){close(sink,"client_context_changed");click=null;fronts.clear();interactions.clear();}

    private static boolean is(Object o,String name){Class<?> c=cls(name);return c!=null&&c.isInstance(o);}
    private static String vanillaKind(String block) {
        if("minecraft:hopper".equals(block))return "hopper";
        if("minecraft:chest".equals(block)||"minecraft:trapped_chest".equals(block))return "chest";
        return null;
    }
    private static String name(String kind) {
        switch(kind){
            case "hopper":return "Hopper";
            case "chest":return "Chest";
            case "double_chest":return "Double Chest";
            case "drawer_ui":return "Storage Drawers";
            default:return "Storage";
        }
    }
    private static final class Click {
        final Pos pos;final Object tile;final BlockInfo block;final String kind;final long at;final boolean ambiguous;
        Click(Pos p,Object tile,BlockInfo b,String kind,long at,boolean ambiguous){pos=p;this.tile=tile;block=b;this.kind=kind;this.at=at;this.ambiguous=ambiguous;}
    }
    private static final class Bound {
        final Object c,screen,storage,tile; final String kind,scope,association;
        final Pos pos,candidate;final BlockInfo block,candidateBlock;
        Bound(Object c,Object screen,Object storage,Object tile,String kind,String scope,String association,Pos pos,BlockInfo b,Pos candidate,BlockInfo candidateBlock) {
            this.c=c;this.screen=screen;this.storage=storage;this.tile=tile;this.kind=kind;this.scope=scope;this.association=association;this.pos=pos;this.block=b;this.candidate=candidate;this.candidateBlock=candidateBlock;
        }
        Map<String,Object> data(){
            Map<String,Object> d=Game.data("container_kind",kind,"container_name",name(kind),"gui_kind",scope,
                    "association",association,"observation_scope",scope);
            int window=intVal(field(c,"field_75152_c","windowId"),-1);if(window>=0)d.put("window_id",window);
            if(pos!=null&&block!=null) {
                d.putAll(pos.data());d.put("block",block.id);d.put("meta",block.meta);
                if(kind.equals("double_chest"))d.put("anchor_scope","clicked_half_whole_container_contents");
            }
            if(candidate!=null&&candidateBlock!=null){
                d.put("candidate_block_x",candidate.x);d.put("candidate_block_y",candidate.y);d.put("candidate_block_z",candidate.z);
                d.put("candidate_block_dim",candidate.d);d.put("candidate_block",candidateBlock.id);d.put("candidate_meta",candidateBlock.meta);
            }
            return d;
        }
    }
    private static class Samples {
        Map<Integer,Map<String,Object>> committed,candidate;
        long since;
        void clear(){committed=candidate=null;since=0;}
    }
    private static final class View {
        final Bound bound;final long opened;final Samples samples=new Samples();
        View(Bound b,long opened){bound=b;this.opened=opened;}
    }
    private static final class Front {
        final Pos p;final BlockInfo b;final Object tile;final Samples samples=new Samples();long expires,lastMarker;
        Front(Pos pos,BlockInfo info,Object tile,long tick,Map<Integer,Map<String,Object>> initial) {
            p=pos;b=info;this.tile=tile;expires=tick+CLICK_TTL;lastMarker=tick;
            samples.committed=initial;
        }
        Map<String,Object> data(){Map<String,Object>d=p.data();d.put("block",b.id);d.put("meta",b.meta);
            d.put("container_kind","drawer_ui");d.put("container_name",name("drawer_ui"));
            d.put("gui_kind","drawer_front_client_cache");d.put("observation_scope","drawer_front_client_cache");
            d.put("association","exact_client_tile_identity");return d;}
    }

    private static Object tileAt(Object w,Pos pos) {
        if(pos==null||pos.y<0||pos.y>=256||!Travel.loadedColumn(w,pos.x,pos.z)||!Boolean.TRUE.equals(call(w,n("func_72899_e","blockExists"),pos.x,pos.y,pos.z)))return null;
        return call(w,n("func_147438_o","getTileEntity"),pos.x,pos.y,pos.z);
    }
    static void clicked(Object p,Object w,Pos pos,BlockInfo block,String action,long tick) {
        if(p==null||w==null||pos==null)return;
        if(block==null||block.air()){if("RIGHT_CLICK_BLOCK".equals(action))click=null;return;}
        String kind=vanillaKind(block.id);Object tile=null;
        if(kind!=null||block.id.toLowerCase(Locale.ROOT).contains("drawer"))tile=tileAt(w,pos);
        if(kind!=null&&"RIGHT_CLICK_BLOCK".equals(action)){
            // Two distinct eligible recent clicks make an ensuing synthetic window ambiguous.
            boolean ambiguous=click!=null&&tick-click.at<=CLICK_TTL&&(!click.pos.equals(pos)||click.ambiguous);
            click=new Click(pos,tile,block,kind,tick,ambiguous);
        }else if("RIGHT_CLICK_BLOCK".equals(action))click=null;
        if(!is(tile,DRAWERS+"block.tile.TileEntityDrawers"))return;
        Map<Integer,Map<String,Object>> before=drawerSnapshot(tile);
        Front f=fronts.get(pos);
        if(f==null||f.tile!=tile){
            if(fronts.size()>=MAX_FRONT)fronts.remove(fronts.keySet().iterator().next());
            f=new Front(pos,block,tile,tick,before);fronts.put(pos,f);
            queueInteraction(f,action,tick,before);
        }else{
            f.expires=tick+CLICK_TTL;
            if(tick-f.lastMarker>=4){f.lastMarker=tick;queueInteraction(f,action,tick,null);}
        }
    }
    private static void queueInteraction(Front f,String action,long tick,Map<Integer,Map<String,Object>> before) {
        if(interactions.size()>=MAX_FRONT*2)interactions.removeFirst();
        Map<String,Object>d=f.data();d.put("interaction",action.toLowerCase(Locale.ROOT));d.put("evidence","local_player_block_interaction");
        d.put("attribution","interaction_not_transfer_receipt");d.put("interaction_tick",tick);
        if(before!=null){d.put("initial_drawers",nonempty(before));d.put("known_slot_count",before.size());}
        interactions.addLast(d);
    }
    private static Bound bind(Object p,Object w,long tick){
        Object c=field(p,"field_71070_bA","openContainer"),screen=field(mc(),"field_71462_r","currentScreen");
        if(c==null||screen==null||c==field(p,"field_71069_bz","inventoryContainer")||field(screen,"field_147002_h","inventorySlots")!=c)return null;
        if(is(c,DRAWERS+"inventory.ContainerDrawers")&&is(screen,DRAWERS+"client.gui.GuiDrawers")){
            Object tile=field(screen,"tileDrawers"),storage=call(c,n("getStorageInventory"));
            if(!is(tile,DRAWERS+"block.tile.TileEntityDrawers")||field(storage,"tile")!=tile)return null;
            Object tw=field(tile,"field_145850_b","worldObj");if(tw!=w)return null;
            int x=intVal(field(tile,"field_145851_c","xCoord"),Integer.MIN_VALUE);
            int y=intVal(field(tile,"field_145848_d","yCoord"),-1);
            int z=intVal(field(tile,"field_145849_e","zCoord"),Integer.MIN_VALUE);
            if(x==Integer.MIN_VALUE||z==Integer.MIN_VALUE||y<0||y>=256)return null;
            Pos pos=new Pos(x,y,z,dim(p));if(tileAt(w,pos)!=tile)return null;
            BlockInfo b=at(w,pos);if(b==null)return null;
            return new Bound(c,screen,storage,tile,"drawer_ui","drawer_gui_client_cache","exact_client_inventory_identity",pos,b,null,null);
        }
        Object storage=null;String kind=null,baseKind=null;
        if(c.getClass().getName().equals("net.minecraft.inventory.ContainerHopper")&&is(screen,"net.minecraft.client.gui.GuiHopper")) {
            storage=field(c,"field_94538_a","hopperInventory");kind=baseKind="hopper";
        } else if(c.getClass().getName().equals("net.minecraft.inventory.ContainerChest")&&is(screen,"net.minecraft.client.gui.inventory.GuiChest")){
            storage=call(c,n("func_85151_d","getLowerChestInventory"));baseKind="chest";
            int size=intVal(call(storage,n("func_70302_i_","getSizeInventory")),-1);
            kind=size==54?"double_chest":"chest";
        }
        if(storage==null||storage==field(p,"field_71071_by","inventory"))return null;
        int size=intVal(call(storage,n("func_70302_i_","getSizeInventory")),-1);
        if(("hopper".equals(kind)&&size!=5)||("chest".equals(kind)&&size!=27)||("double_chest".equals(kind)&&size!=54))return null;
        // Require actual backing ownership of visible GUI slots, never assume the first N indices.
        Object slots=field(c,"field_75151_b","inventorySlots");if(!(slots instanceof List))return null;
        int owned=0,seen=0;
        for(Object slot:(List<?>)slots){if(++seen>MAX_SLOTS)return null;
            if(field(slot,"field_75224_c","inventory")==storage)owned++;
        }
        if(owned!=size)return null;
        if(view!=null&&view.bound.c==c&&view.bound.screen==screen&&view.bound.storage==storage)return view.bound;
        Click match=click;
        if(match!=null&&tick-match.at<=CLICK_TTL&&!match.ambiguous&&match.pos.d==dim(p)&&baseKind.equals(match.kind)){
            Object current=tileAt(w,match.pos);BlockInfo b=at(w,match.pos);
            if(current==match.tile&&current!=null&&b!=null&&match.block.same(b)){
                boolean exact=storage==current||
                        (is(storage,"net.minecraft.inventory.InventoryLargeChest")&&Boolean.TRUE.equals(call(storage,n("func_90010_a","isPartOfLargeChest"),current)));
                if(exact)return new Bound(c,screen,storage,current,kind,"vanilla_displayed_container","exact_client_inventory_identity",match.pos,b,null,null);
                // Multiplayer GUI type/title/count is known, but the OpenWindow packet
                // contains no block position. Do not publish candidate coords as confirmed.
                return new Bound(c,screen,storage,null,kind,"vanilla_displayed_container",
                        "recent_matching_local_click_unverified_position",null,null,match.pos,b);
            }
        }
        return new Bound(c,screen,storage,null,kind,"vanilla_displayed_container","unbound_current_client_container",null,null,null,null);
    }
    private static Map<String,Object> item(Object stack,int count){
        if(stack==null||count<0)return null;
        Map<String,Object>d=stackDetails(stack,"local_storage_observation");
        if(d==null)return null;d.remove("evidence");d.put("count",count);return d;
    }
    private static Map<Integer,Map<String,Object>> drawerSnapshot(Object tile){
        int count=intVal(call(tile,n("getDrawerCount")),-1);
        if(count<1||count>MAX_DRAWERS)return null;
        Map<Integer,Map<String,Object>> result=new LinkedHashMap<>();
        for(int i=0;i<count;i++){
            Object enabled=call(tile,n("isDrawerEnabled"),i);
            if(!(enabled instanceof Boolean))return null;
            if(!Boolean.TRUE.equals(enabled))continue;
            Object drawer=call(tile,n("getDrawer"),i);
            if(drawer==null)return null;
            Object quantity=call(drawer,n("getStoredItemCount"));
            if(!(quantity instanceof Number))return null;
            int amount=intVal(quantity,-1);if(amount<0)return null;
            Object prototype=call(drawer,n("getStoredItemPrototype"));
            if(prototype==null&&amount>0)return null; // incomplete client sync
            result.put(i,item(prototype,amount));
        }
        return result;
    }
    private static Map<Integer,Map<String,Object>> snapshot(Bound bound){
        if(bound.kind.equals("drawer_ui"))return drawerSnapshot(bound.tile);
        Object list=field(bound.c,"field_75151_b","inventorySlots");
        if(!(list instanceof List))return null;
        Map<Integer,Map<String,Object>>result=new LinkedHashMap<>();int seen=0;
        for(Object slot:(List<?>)list){
            if(++seen>MAX_SLOTS)return null;
            if(field(slot,"field_75224_c","inventory")!=bound.storage)continue;
            int index=intVal(call(slot,n("getSlotIndex")),intVal(field(slot,"field_75225_a","slotIndex"),-1));
            if(index<0||result.containsKey(index))return null;
            Object stack=call(slot,n("func_75211_c","getStack"));
            int count=intVal(field(stack,"field_77994_a","stackSize"),0);
            result.put(index,count<=0?null:item(stack,count));
        }
        int expected=intVal(call(bound.storage,n("func_70302_i_","getSizeInventory")),-1);
        return result.size()==expected?result:null;
    }
    private static List<Object> nonempty(Map<Integer,Map<String,Object>> snapshot){
        List<Object> result=new ArrayList<>();
        for(Map.Entry<Integer,Map<String,Object>>e:snapshot.entrySet())if(e.getValue()!=null)
            result.add(data("slot",e.getKey(),"index",e.getKey(),"role","storage","stack",e.getValue()));
        return result;
    }
    private static List<Object> changes(Map<Integer,Map<String,Object>> before,Map<Integer,Map<String,Object>> after){
        List<Object>d=new ArrayList<>();
        for(Map.Entry<Integer,Map<String,Object>>e:after.entrySet()){
            int index=e.getKey();if(!before.containsKey(index)||Objects.equals(before.get(index),e.getValue()))continue;
            d.add(data("slot",index,"index",index,"role","storage","before",before.get(index),"after",e.getValue()));
        }
        return d;
    }
    private static void update(Samples state,Map<Integer,Map<String,Object>>sample,long tick,long after,Map<String,Object> context,String evidence,Sink sink){
        if(sample==null){state.clear();return;}
        if(!Objects.equals(state.candidate,sample)){state.candidate=sample;state.since=tick;return;}
        if(tick<after||tick-state.since<STABLE_TICKS)return;
        if(state.committed==null){
            state.committed=sample;
            Map<String,Object>d=new LinkedHashMap<>(context);d.put("slots",nonempty(sample));d.put("known_slot_count",sample.size());
            d.put("evidence","initial_client_storage_snapshot_after_settle");
            sink.emit("container_slot_baseline_observed",d);return;
        }
        List<Object>diff=changes(state.committed,sample);state.committed=sample;
        if(diff.isEmpty())return;
        Map<String,Object>d=new LinkedHashMap<>(context);d.put("changes",diff);d.put("evidence",evidence);
        d.put("attribution","unknown_no_causal_transaction");
        d.put("settle_ticks",STABLE_TICKS);sink.emit("container_slot_delta_observed",d);
    }
    private static void close(Sink sink,String reason) {
        if(view==null)return;
        Map<String,Object>d=view.bound.data();d.put("reason",reason);d.put("evidence","client_displayed_container");
        d.put("observation_settled",view.samples.committed!=null);
        sink.emit("container_gui_close_observed",d);view=null;
    }
    static void poll(Object p,Object w,long tick,Sink sink){
        try {
            Bound b=bind(p,w,tick);
            if(view!=null&&(b==null||b.screen!=view.bound.screen||b.c!=view.bound.c||b.storage!=view.bound.storage||b.tile!=view.bound.tile))close(sink,b==null?"screen_left":"container_changed");
            if(b!=null){
                if(view==null){
                    view=new View(b,tick);Map<String,Object>d=b.data();d.put("evidence","client_displayed_container");
                    sink.emit("container_gui_open_observed",d);click=null;
                }
                Map<Integer,Map<String,Object>>slots=snapshot(b);
                update(view.samples,slots,tick,view.opened+GUI_SETTLE,b.data(),
                        b.kind.equals("drawer_ui")?"storagedrawers_client_storage_cache":"client_visible_container_snapshot",sink);
            }
            while(!interactions.isEmpty())sink.emit("container_interaction_observed",interactions.removeFirst());
            Iterator<Map.Entry<Pos,Front>>iter=fronts.entrySet().iterator();
            while(iter.hasNext()){
                Front f=iter.next().getValue();
                if(tick>f.expires||f.p.d!=dim(p)||tileAt(w,f.p)!=f.tile||
                        (view!=null&&view.bound.tile==f.tile&&view.bound.kind.equals("drawer_ui"))){iter.remove();continue;}
                // No GUI observations for unrelated drawers; limit to the exact directly
                // interacted client tile for a short window and never claim a transaction.
                update(f.samples,drawerSnapshot(f.tile),tick,0,f.data(),"storagedrawers_client_storage_cache",sink);
            }
        }catch(RuntimeException|LinkageError unavailable){
            close(sink,"optional_storage_adapter_unavailable");fronts.clear();interactions.clear();
        }
    }
}
