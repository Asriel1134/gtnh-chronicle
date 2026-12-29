package dev.chronicle;
import java.nio.file.*;
import java.util.*;

/** Synthetic hopper automation: slot increases and personal inventory net are explicitly independent. */
public class SessionSummaryCheck {
    static Map<String,Object> slot(String role,Map<String,Object> before,Map<String,Object> after){
        return Json.obj("slot",role.equals("input")?5:6,"role",role,"before",before,"after",after);
    }
    static Map<String,Object> item(String id,String label,int count){return Json.obj("item",id,"display_name",label,"meta",0,"count",count);}
    static Map<String,Object> with(Map<String,Object> base,Object...kv){Map<String,Object> out=new LinkedHashMap<>(base);out.putAll(Json.obj(kv));return out;}
    public static void main(String[] args)throws Exception {
        Journal j=new Journal(Paths.get(args[0]).resolve("gtnh-chronicle/sessions"));
        Map<String,Object> pose=Json.obj("x",1,"y",62,"z",1,"dim",0),
            machine=Json.obj("block","fixture:machine","block_x",1,"block_y",62,"block_z",2,"block_dim",0,"machine_meta_id",112,"machine_name","演示锻造锤"),
            replay=Json.obj("recording",true,"method","replaymod_last_packet","replay_file","synthetic.mcpr","replay_ms",1200L,"recording_start_epoch_ms",5000L);
        Map<String,Object> iron=item("fixture:iron","铁锭",3),plate=item("fixture:plate","铁板",1);
        for(int cycle=0;cycle<2;cycle++){
            j.append("machine_gui_open_observed",machine,pose,replay);
            j.append("machine_slot_baseline_observed",with(machine,"slots",Collections.emptyList()),pose,replay);
            j.append("machine_slot_delta_observed",with(machine,"changes",Collections.singletonList(slot("input",null,iron))),pose,replay);
            j.append("inventory_delta_observed",Json.obj("item","fixture:iron","meta",0,"display_name","铁锭","before_count",54-3*cycle,"count",51-3*cycle,"delta",-3,"inventory_scope","player_inventory_including_carried"),pose,replay);
            j.append("machine_visual_state_observed",with(machine,"active_visual",true),pose,replay);
            j.append("machine_slot_delta_observed",with(machine,"changes",Collections.singletonList(slot("input",iron,null))),pose,replay);
            if(cycle==0)j.append("machine_slot_delta_observed",with(machine,"changes",Collections.singletonList(slot("output",null,plate))),pose,replay);
            else j.append("machine_slot_baseline_observed",with(machine,"slots",Collections.singletonList(Json.obj("slot",6,"role","output","stack",plate))),pose,replay);
            j.append("machine_slot_delta_observed",with(machine,"changes",Collections.singletonList(slot("output",plate,null))),pose,replay);
            j.append("machine_visual_state_observed",with(machine,"active_visual",false),pose,replay);
            j.append("inventory_delta_observed",Json.obj("item","fixture:plate","meta",0,"display_name","铁板","before_count",cycle*2,"count",cycle*2+2,"delta",2,"inventory_scope","player_inventory_including_carried"),pose,replay);
            j.append("machine_gui_close_observed",machine,pose,replay);
        }
        // Stable empty role net means rearrangement, not additional observed resource.
        j.append("machine_slot_delta_observed",with(machine,"changes",Arrays.asList(slot("input",iron,null),slot("input",null,iron)),"role_net_changes",Collections.emptyList(),"slot_topology_stable",true),pose,replay);
        // A changing topology lacks comparable roles; do not count arbitrary newly visible quantities.
        j.append("machine_slot_delta_observed",with(machine,"changes",Collections.singletonList(slot("output",null,item("fixture:plate","铁板",9))),"role_net_changes",Collections.emptyList(),"slot_topology_stable",false),pose,replay);
        j.append("machine_fluid_delta_observed",with(machine,"role_net_changes",Collections.singletonList(Json.obj("role","output","fluid","fixture:steam","delta_mb",4000)),"slot_topology_stable",true),pose,replay);
        j.append("container_gui_open_observed",Json.obj("container_name","漏斗","candidate_block_x",1,"candidate_block_y",62,"candidate_block_z",3,"candidate_block_dim",0),pose,replay);
        j.append("container_slot_delta_observed",Json.obj("container_name","漏斗","candidate_block_x",1,"changes",Collections.singletonList(slot("storage",null,plate))),pose,replay);
        j.append("block_removal_observed",Json.obj("before_block","fixture:brick","before_meta",0),pose,replay);
        j.append("range_mining_observed",Json.obj("neighbor_count",2,"neighbor_changes",Arrays.asList(
            Json.obj("before_block","fixture:brick","before_meta",0),
            Json.obj("before_block","fixture:brick","before_meta",0))),pose,replay);
        j.append("crafting_transaction_observed",Json.obj("item","fixture:gear","meta",0,"callback_count",4,"reported_counts",Arrays.asList(1,2,3,4),"player_output_net_delta",4),pose,replay);
        j.append("quest_reward_claim_state_observed",Json.obj("title","演示任务领取标志变化"),pose,replay);
        j.close("fixture");if(!j.await(5000)||j.failed)throw new AssertionError("not closed");
        if(j.queuedChars.get()!=0L)throw new AssertionError("queue weight leak");
        System.out.println(j.folder);
        // Deterministic memory budget counter exercise: reserve simulated large in-flight events.
        Journal budget=new Journal(Paths.get(args[0]).resolve("budget/sessions"),1536);
        budget.queuedChars.set(Journal.MAX_QUEUED_CHARS);
        budget.append("bookmark",Json.obj("title","should drop by memory"),null,null);
        if(budget.dropped.get()!=1||budget.droppedMemory.get()!=1||budget.queuedChars.get()!=Journal.MAX_QUEUED_CHARS)throw new AssertionError("memory pressure counter");
        budget.queuedChars.set(0);
        budget.append("bookmark",Json.obj("title","recovered"),null,null);
        budget.close("fixture");if(!budget.await(5000)||budget.failed||budget.queuedChars.get()!=0)throw new AssertionError("budget recovery");
        System.out.println(budget.folder);
    }
}
