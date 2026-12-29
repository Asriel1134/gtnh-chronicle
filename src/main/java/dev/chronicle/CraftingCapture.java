package dev.chronicle;

import java.util.*;
import static dev.chronicle.Game.*;

/**
 * Local crafting evidence. FML 1.7.10 ItemCraftedEvent carries an ItemStack object
 * which may have a cumulative cursor count or have been partly merged by a shift craft.
 * Group callbacks; never sum stackSize. Only correlate a prior real GUI frame's
 * ownership count with a stable later local inventory+cursor count.
 */
final class CraftingCapture {
    private static final String VANILLA="net.minecraft.inventory.";
    private static final String TIC="tconstruct.tools.";
    private static final int MAX_REPORTED=128, QUIET_TICKS=6, MAX_WAIT_TICKS=100, STABLE_TICKS=4, CLOSE_HOLD_TICKS=12;
    private static Frame frame;
    private static Batch batch;
    private static Preview pendingPreview,lastPreview;
    private static long previewSince;
    private CraftingCapture(){}
    static void reset(){frame=null;batch=null;pendingPreview=lastPreview=null;previewSince=0;}
    static void finish(Sink sink){flush(sink,"session_end",false);reset();}
    static void worldChanged(Sink sink){flush(sink,"client_context_changed",false);reset();}
    private static boolean is(Object o,String cls){Class<?> c=Game.cls(cls);return c!=null&&c.isInstance(o);}
    private static final class Bound {
        final Object c,screen,matrix,result;final String scope;final Pos pos;final BlockInfo block;
        final int width,window;
        Bound(Object c,Object screen,Object matrix,Object result,String scope,int width,Pos pos,BlockInfo b){
            this.c=c;this.screen=screen;this.matrix=matrix;this.result=result;this.scope=scope;this.width=width;this.pos=pos;this.block=b;
            window=intVal(field(c,"field_75152_c","windowId"),-1);
        }
        boolean same(Bound other){return other!=null&&c==other.c&&screen==other.screen&&matrix==other.matrix&&result==other.result;}
        Map<String,Object> fields(){
            Map<String,Object>d=data("crafting_gui_scope",scope,"grid_width",width,"grid_height",width);
            if(window>=0)d.put("window_id",window);
            if(pos!=null&&block!=null){d.putAll(pos.data());d.put("block",block.id);d.put("meta_block",block.meta);d.put("association","exact_client_crafting_station_tile");}
            else d.put("association","displayed_container_only");
            return d;
        }
    }
    private static final class Grid {
        final int width; final Map<Integer,Map<String,Object>> slots;
        Grid(int width,Map<Integer,Map<String,Object>>slots){this.width=width;this.slots=slots;}
        List<Object> nonempty(){
            List<Object>list=new ArrayList<>();for(Map.Entry<Integer,Map<String,Object>>e:slots.entrySet()){
                if(e.getValue()==null)continue;Map<String,Object>d=new LinkedHashMap<>(e.getValue());
                d.put("slot",e.getKey());d.put("row",e.getKey()/width);d.put("column",e.getKey()%width);list.add(d);
            }return list;
        }
        @Override public boolean equals(Object o){return o instanceof Grid&&width==((Grid)o).width&&slots.equals(((Grid)o).slots);}
        @Override public int hashCode(){return Objects.hash(width,slots);}
    }
    private static final class Frame {
        final Bound bound;final Grid grid;final Map<String,Object> preview;final Integer previewOwnedCount;final long tick;
        Frame(Bound b,Grid g,Map<String,Object> result,Integer count,long tick){bound=b;grid=g;preview=result;previewOwnedCount=count;this.tick=tick;}
    }
    private static final class Preview {
        final Bound bound;final Grid grid;final Map<String,Object> result;
        Preview(Frame f){this.bound=f.bound;this.grid=f.grid;this.result=f.preview;}
        boolean same(Preview o){return o!=null&&bound.same(o.bound)&&Objects.equals(grid,o.grid)&&Objects.equals(result,o.result);}
    }
    private static final class Batch {
        final Object player,world,matrix;final Bound bound;
        final Map<String,Object>output;final long firstTick;
        final Integer beforeCount;final Grid beforeGrid,firstCallbackGrid;
        long lastTick,afterGridTick=-1,lastContextChange,countSince;
        int callbacks;Integer countCandidate;Grid afterGrid,lastCallbackGrid;
        final List<Integer>reported=new ArrayList<>();boolean reportedTruncated;
        Map<String,Object>outputTool;
        Object lastContainer,lastScreen;
        Batch(Object p,Object w,Object m,Bound bound,Map<String,Object>output,long tick,Frame before,Grid callbackGrid){
            player=p;world=w;matrix=m;this.bound=bound;this.output=output;firstTick=lastTick=tick;
            beforeCount=before==null?null:before.previewOwnedCount;beforeGrid=before==null?null:before.grid;
            firstCallbackGrid=callbackGrid;lastCallbackGrid=callbackGrid;
            lastContainer=field(p,"field_71070_bA","openContainer");lastScreen=field(mc(),"field_71462_r","currentScreen");
            lastContextChange=tick;countSince=tick;
        }
        String item(){return (String)output.get("item");}
        int meta(){return intVal(output.get("meta"),0);}
        boolean matches(Object p,Object w,Object m,Bound b,Map<String,Object>result,Map<String,Object>tool,long tick){
            if(player!=p||world!=w||matrix!=m||!sameItem(output,result)||!Objects.equals(outputTool,tool)||tick-lastTick>QUIET_TICKS)return false;
            return bound==null?b==null:bound.same(b);
        }
    }
    private static boolean sameItem(Map<String,Object>a,Map<String,Object>b){
        return a!=null&&b!=null&&Objects.equals(a.get("item"),b.get("item"))&&Objects.equals(a.get("meta"),b.get("meta"));
    }
    private static Map<String,Object> item(Object stack,boolean retainCount) {
        Map<String,Object>d=stackDetails(stack,"client_visible_stack");
        if(d==null)return null;d.remove("evidence");if(!retainCount)d.remove("count");
        else if(intVal(d.get("count"),0)<=0)return null;
        if(retainCount&&is(call(stack,n("func_77973_b","getItem")),"tconstruct.library.tools.ToolCore")){
            Map<String,Object> observed=ToolCapture.describeStack(stack);
            if(observed!=null&&observed.get("tool_family")!=null)d.put("tool_snapshot",observed);
        }
        return d;
    }
    private static boolean knownMatrix(Object matrix) {
        if(matrix==null)return false;String c=matrix.getClass().getName();
        return c.equals(VANILLA+"InventoryCrafting")||c.equals(TIC+"inventory.InventoryCraftingStation");
    }
    private static Grid grid(Object matrix) {
        if(!knownMatrix(matrix))return null;
        int size=intVal(call(matrix,n("func_70302_i_","getSizeInventory")),-1);
        if(size!=4&&size!=9)return null;
        int width=size==4?2:3;Map<Integer,Map<String,Object>> values=new LinkedHashMap<>();
        for(int i=0;i<size;i++) values.put(i,item(call(matrix,n("func_70301_a","getStackInSlot"),i),true));
        return new Grid(width,values);
    }
    private static List<Object> differences(Grid before,Grid after){
        List<Object>changes=new ArrayList<>();
        if(before==null||after==null||before.width!=after.width)return changes;
        for(int i:before.slots.keySet()){
            Map<String,Object>a=before.slots.get(i),b=after.slots.get(i);
            if(!Objects.equals(a,b))changes.add(data("slot",i,"row",i/before.width,"column",i%before.width,"before",a,"after",b));
        }
        return changes;
    }
    private static Bound bind(Object p,Object w) {
        Object c=field(p,"field_71070_bA","openContainer"),screen=field(mc(),"field_71462_r","currentScreen");
        if(c==null||screen==null||field(screen,"field_147002_h","inventorySlots")!=c)return null;
        String cl=c.getClass().getName();
        Object matrix,result;String scope;int width;Pos pos=null;BlockInfo block=null;
        if(cl.equals(VANILLA+"ContainerPlayer")&&is(screen,"net.minecraft.client.gui.inventory.GuiInventory")&&c==field(p,"field_71069_bz","inventoryContainer")){
            matrix=field(c,"field_75181_e","craftMatrix");result=field(c,"field_75179_f","craftResult");
            scope="vanilla_player_inventory";width=2;
        }else if(cl.equals(VANILLA+"ContainerWorkbench")&&is(screen,"net.minecraft.client.gui.inventory.GuiCrafting")){
            matrix=field(c,"field_75162_e","craftMatrix");result=field(c,"field_75160_f","craftResult");
            scope="vanilla_workbench_displayed_container";width=3;
            // Vanilla multiplayer OpenWindow does not send the actual clicked workbench coordinates.
        }else if(cl.equals(TIC+"inventory.CraftingStationContainer")&&is(screen,TIC+"gui.CraftingStationGui")){
            if(field(c,"player")!=p||field(c,"worldObj")!=w)return null;
            matrix=field(c,"craftMatrix");result=field(c,"craftResult");
            Object logic=field(c,"logic");if(logic==null||field(matrix,"logic")!=logic||field(result,"logic")!=logic)return null;
            int x=intVal(field(c,"posX"),Integer.MIN_VALUE),y=intVal(field(c,"posY"),-1),z=intVal(field(c,"posZ"),Integer.MIN_VALUE);
            if(x==Integer.MIN_VALUE||z==Integer.MIN_VALUE||y<0||y>=256||!Travel.loadedColumn(w,x,z))return null;
            if(call(w,n("func_147438_o","getTileEntity"),x,y,z)!=logic)return null;
            pos=new Pos(x,y,z,dim(p));block=at(w,pos);if(block==null)return null;
            scope="tconstruct_station_exact_tile";width=3;
        }else return null;
        if(!knownMatrix(matrix)||result==null||intVal(call(matrix,n("func_70302_i_","getSizeInventory")),-1)!=width*width
                ||intVal(call(result,n("func_70302_i_","getSizeInventory")),-1)!=1)return null;
        // Verify the displayed output and each grid slot's inventory identity, not a
        // foreign attached chest or recipe preview widget. Never read side storage.
        Object raw=field(c,"field_75151_b","inventorySlots");if(!(raw instanceof List))return null;
        List<?>list=(List<?>)raw;if(list.size()<width*width+1)return null;
        Object slot0=list.get(0);if(field(slot0,"field_75224_c","inventory")!=result)return null;
        for(int i=0;i<width*width;i++){
            Object slot=list.get(i+1);if(field(slot,"field_75224_c","inventory")!=matrix)return null;
            int index=intVal(call(slot,n("getSlotIndex")),intVal(field(slot,"field_75225_a","slotIndex"),-1));
            if(index!=i)return null;
        }
        return new Bound(c,screen,matrix,result,scope,width,pos,block);
    }
    private static Frame frame(Object p,Object w,long tick){
        Bound bound=bind(p,w);if(bound==null)return null;
        Grid g=grid(bound.matrix);if(g==null)return null;
        Map<String,Object> preview=item(call(bound.result,n("func_70301_a","getStackInSlot"),0),true);
        Integer count=preview==null?null:InventoryCapture.observedVariantCount(p,(String)preview.get("item"),intVal(preview.get("meta"),0));
        return new Frame(bound,g,preview,count,tick);
    }
    /** Event contains actual local callback player, crafting stack, and matrix. */
    static void callback(Object event,Object p,long tick,Sink sink) {
        if(event==null||p==null||sink==null||field(event,"player")!=p)return;
        Object raw=field(event,"crafting"),matrix=field(event,"craftMatrix");
        Map<String,Object> result=item(raw,false);if(result==null)return;
        Object w=world(); // Chronicle's local current world (same as caller's player)
        Bound bound=bind(p,w);
        // A callback from an unknown/mismatched grid still establishes a callback
        // observation, but does not link it to arbitrary displayed inventory slots.
        if(bound!=null&&bound.matrix!=matrix)bound=null;
        Grid callbackGrid=grid(matrix);
        Map<String,Object>tool=ToolCapture.describeStack(raw);
        if(tool!=null&&tool.get("tool_family")==null)tool=null;
        if(batch!=null&&!batch.matches(p,w,matrix,bound,result,tool,tick))flush(sink,"next_output_or_context",false);
        if(batch==null){
            Frame before=frame!=null&&bound!=null&&bound.same(frame.bound)&&frame.tick<=tick&&tick-frame.tick<=2
                    &&sameItem(frame.preview,result)?frame:null;
            batch=new Batch(p,w,matrix,bound,result,tick,before,callbackGrid);
        }
        batch.lastTick=tick;batch.callbacks++;batch.lastCallbackGrid=callbackGrid;
        int reported=intVal(field(raw,"field_77994_a","stackSize"),-1);
        if(reported>=0&&batch.reported.size()<MAX_REPORTED)batch.reported.add(reported);
        else if(reported>=0)batch.reportedTruncated=true;
        batch.outputTool=tool;
        // New callback invalidates any previously sampled post-callback count.
        batch.countCandidate=null;batch.countSince=tick;
    }
    private static void emitPreview(Frame f,long tick,Sink sink){
        if(f==null||f.preview==null||f.grid.nonempty().isEmpty()){pendingPreview=lastPreview=null;return;}
        Preview next=new Preview(f);
        if(lastPreview!=null&&next.same(lastPreview))return;
        if(!next.same(pendingPreview)){pendingPreview=next;previewSince=tick;return;}
        if(tick-previewSince<2)return;
        Map<String,Object>d=f.bound.fields();d.put("input_grid",f.grid.nonempty());d.put("result_preview",f.preview);
        d.put("evidence","client_displayed_crafting_grid_and_result_preview");
        d.put("preview_not_delivered",true);sink.emit("crafting_grid_preview_observed",d);
        lastPreview=next;pendingPreview=null;
    }
    private static void flush(Sink sink,String reason,boolean settled) {
        Batch b=batch;if(b==null)return;batch=null;
        Map<String,Object>d=b.bound==null?data("crafting_gui_scope","local_callback_without_verified_gui","association","unbound_local_callback"):b.bound.fields();
        d.put("item",b.item());d.put("meta",b.meta());if(b.output.containsKey("display_name"))d.put("display_name",b.output.get("display_name"));
        d.put("output",b.output);d.put("callback_count",b.callbacks);
        d.put("callback_reported_counts",new ArrayList<>(b.reported));d.put("callback_count_semantics","reported_stack_sizes_not_new_units");
        if(b.reportedTruncated)d.put("callback_counts_truncated",true);
        d.put("first_callback_tick",b.firstTick);d.put("last_callback_tick",b.lastTick);d.put("closure_reason",reason);
        d.put("evidence","client_local_fml_crafting_callbacks_grouped");
        d.put("attribution","local_callback_observed_not_server_transaction");
        if(b.outputTool!=null)d.put("output_tool_snapshot",b.outputTool);
        if(b.beforeGrid!=null){d.put("input_grid_before",b.beforeGrid.nonempty());d.put("grid_width",b.beforeGrid.width);d.put("grid_height",b.beforeGrid.width);}
        if(b.firstCallbackGrid!=null){
            d.put("input_grid_at_first_callback",b.firstCallbackGrid.nonempty());d.putIfAbsent("grid_width",b.firstCallbackGrid.width);d.putIfAbsent("grid_height",b.firstCallbackGrid.width);
            if(b.lastCallbackGrid!=null&&!b.firstCallbackGrid.equals(b.lastCallbackGrid))d.put("input_grid_at_last_callback",b.lastCallbackGrid.nonempty());
        }
        if(b.afterGrid!=null&&b.afterGridTick>b.lastTick){
            d.put("input_grid_after",b.afterGrid.nonempty());
            if(b.beforeGrid!=null){List<Object>diff=differences(b.beforeGrid,b.afterGrid);d.put("input_grid_changes",diff);d.put("grid_change_scope","client_same_gui_snapshot_change_not_consumed_receipt");}
        }
        if(settled&&b.beforeCount!=null&&b.countCandidate!=null){
            d.put("player_output_before_count",b.beforeCount);d.put("player_output_after_count",b.countCandidate);
            d.put("player_output_net_delta",b.countCandidate-b.beforeCount);
            d.put("inventory_scope",InventoryCapture.SCOPE);
            d.put("inventory_variant_identity","registry_meta_not_nbt");
            d.put("quantity_scope","observed_net_local_inventory_not_crafting_receipt");
        }else {
            d.put("quantity_scope","unknown_callback_report_only");
            if(b.beforeCount!=null)d.put("player_output_before_count",b.beforeCount);
        }
        // In particular, never write a summed callback stack count or asserted crafted quantity.
        sink.emit("crafting_transaction_observed",d);
    }
    static void tick(Object p,Object w,long tick,Sink sink){
        Frame current=frame(p,w,tick);
        if(batch!=null){
            Batch b=batch;
            if(b.player!=p||b.world!=w){flush(sink,"client_context_changed",false);}
            else {
                Object c=field(p,"field_71070_bA","openContainer"),screen=field(mc(),"field_71462_r","currentScreen");
                if(c!=b.lastContainer||screen!=b.lastScreen){
                    b.lastContainer=c;b.lastScreen=screen;b.lastContextChange=tick;b.countCandidate=null;b.countSince=tick;
                }
                if(current!=null&&b.bound!=null&&b.bound.same(current.bound)&&tick>b.lastTick){
                    b.afterGrid=current.grid;b.afterGridTick=tick;
                }
                // Inventory after is separate read-only observation. If no pre-frame sample
                // or this callback was not bound to a known craft GUI, never infer a net.
                if(b.beforeCount!=null&&tick-b.lastTick>=2){
                    Integer count=InventoryCapture.observedVariantCount(p,b.item(),b.meta());
                    if(!Objects.equals(b.countCandidate,count)){b.countCandidate=count;b.countSince=tick;}
                }
                boolean quiet=tick-b.lastTick>=QUIET_TICKS;
                boolean contextSettled=(b.lastContextChange==b.firstTick||tick-b.lastContextChange>=CLOSE_HOLD_TICKS);
                boolean countSettled=b.beforeCount==null||(b.countCandidate!=null&&tick-b.countSince>=STABLE_TICKS);
                if(quiet&&contextSettled&&countSettled)flush(sink,"callback_burst_settled",b.beforeCount!=null&&b.countCandidate!=null);
                else if(tick-b.firstTick>=MAX_WAIT_TICKS)flush(sink,"observation_window_expired",false);
            }
        }
        // Recipe preview is context only, including multiplayer cases where no
        // client FML callback was delivered. No preview is a craft output.
        if(batch==null)emitPreview(current,tick,sink);
        else {lastPreview=null;pendingPreview=null;}
        frame=current;
    }
}
