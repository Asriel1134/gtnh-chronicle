package dev.chronicle;

import java.util.*;

/** Writer-thread-only bounded documentary index. No server-side resource accounting.
 * All totals are either sampled slot transitions, sampled personal inventory net changes,
 * or counts of explicit client observations. Never sum the categories as production. */
final class SessionReport {
    static final int MAX_RECORDINGS=128, MAX_HIGHLIGHTS=200, MAX_ACTIVITIES=256, MAX_ITEMS=512, MAX_BLOCK_TYPES=256;
    final Map<String,Long> counts=new LinkedHashMap<>();
    final Map<String,ReplayRange> files=new LinkedHashMap<>();
    final List<Highlight> highlights=new ArrayList<>();
    final Map<String,Activity> activities=new LinkedHashMap<>();
    final Map<String,Flow> inventory=new LinkedHashMap<>();
    final Map<String,BlockTally> blocks=new LinkedHashMap<>();
    long omittedBlockTypes,rangeNeighborRows,craftGroups,craftCallbackRows,rewardClaimObservations;
    final Map<String,Long> lastHighlight=new LinkedHashMap<String,Long>(256,0.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,Long> e){return size()>512;}
    };
    long highlightsOmitted,highlightsThrottled,recordingObservationsOmitted,activityOmitted,itemOmitted,minMs=-1,maxMs=0;
    private static long number(Object v,long fallback){return v instanceof Number?((Number)v).longValue():fallback;}
    private static String text(Object v,String fallback){return v instanceof String&&!((String)v).isEmpty()?((String)v).substring(0,Math.min(160,((String)v).length())):fallback;}
    static final class Item {
        final String id,name,unit;final long meta,count;
        Item(String id,long meta,String name,long count){this(id,meta,name,count,"item");}
        Item(String id,long meta,String name,long count,String unit){this.id=id;this.meta=meta;this.name=name;this.count=count;this.unit=unit;}
        static Item of(Object v){
            if(!(v instanceof Map))return null;
            Map<?,?> m=(Map<?,?>)v;
            String id=text(m.get("item"),"");long count=number(m.get("count"),0);
            if(id.isEmpty()){String fluid=text(m.get("fluid"),"");long amount=number(m.get("amount_mb"),0);return fluid.isEmpty()||amount<=0?null:new Item(fluid,-1,text(m.get("display_name"),fluid),amount,"mB");}
            if(count<=0)return null;
            return new Item(id,number(m.get("meta"),-1),text(m.get("display_name"),id),count);
        }
        String key(){return unit+"/"+id+"/"+meta;}
    }
    static final class ObservedFlow {
        final String key,role;final Item item;final long up,down;final boolean baseline;
        ObservedFlow(String role,Item item,long up,long down){this(role,item,up,down,false);}
        ObservedFlow(String role,Item item,long up,long down,boolean baseline){this.role=role;this.item=item;this.key=role+"|"+item.key();this.up=up;this.down=down;this.baseline=baseline;}
    }
    private static void netAdd(Map<String,ObservedFlow> map,String role,Item item,long delta){
        if(item==null||delta==0)return;
        String key=role+"|"+item.key();ObservedFlow f=map.get(key);
        map.put(key,new ObservedFlow(role,item,(f==null?0:f.up)+Math.max(0,delta),(f==null?0:f.down)+Math.max(0,-delta)));
    }
    static final class Flow {
        final String scope,role;final Item item;long up,down,records,baselineSamples,maxBaselineCount;
        Flow(String scope,String role,Item item){this.scope=scope;this.role=role;this.item=item;}
        void add(long a,long b){up+=a;down+=b;records++;}
        Map<String,Object> row(){return Json.obj("scope",scope,"role",role,"item",item.id,"meta",item.meta,"display_name",item.name,"unit",item.unit,
            "sampled_increase",up,"sampled_decrease",down,"sampled_net",up-down,"observations",records,"initial_slot_samples",baselineSamples,"max_initial_single_slot_count",baselineSamples==0?null:Long.valueOf(maxBaselineCount));}
    }
    static final class BlockTally{
        final String id,label,variant;final long meta;long targetsRemoved,placed,neighborOnly;
        BlockTally(String id,long meta,String label,String variant){this.id=id;this.meta=meta;this.label=label;this.variant=variant;}
        Map<String,Object> row(){return Json.obj("block",id,"meta",meta,"display_name",label,"variant_hint",variant.isEmpty()?null:variant,
            "direct_target_removal_observations",targetsRemoved,"placement_observations",placed,
            "range_neighbor_only_observations",neighborOnly,"scope","world_snapshot_changes_not_inventory_drop_or_causality");}
    }
    static final class BlockObservation{
        final String id,label,variant;final long meta;final String mode;
        BlockObservation(Map<?,?> data,boolean removal,String mode){
            String prefix=removal?"before_":"after_";this.mode=mode;
            id=text(data.get(prefix+"block"),"");meta=number(data.get(prefix+"meta"),-1);
            label=text(data.get(prefix+"display_name"),text(data.get(prefix+"name"),id));
            Object machine=data.get(prefix+"machine_meta_id");variant=machine instanceof Number?"machine:"+machine:text(data.get(prefix+"ore_material"),"");
        }
    }
    static final class ReplayRange {
        final String name; final long epoch;long first,last,observations;
        ReplayRange(String name,long epoch,long t){this.name=name;this.epoch=epoch;first=last=t;}
        Map<String,Object> row(){return Json.obj("replay_file",name,"recording_start_epoch_ms",epoch<0?null:Long.valueOf(epoch),
            "first_observed_ms",first,"last_observed_ms",last,"observations",observations);}
    }
    static final class Highlight {
        final Map<String,Object> row;final int priority;
        Highlight(Entry e,int p){priority=p;row=Json.obj("seq",e.seq,"type",e.type,"title",e.title,"session_ms",e.time,
            "replay_file",e.file,"replay_ms",e.file!=null?Long.valueOf(e.replayMs):null,"evidence","client_observation_anchor");}
    }
    static final class Activity {
        final String key,kind,title;final Map<String,Object> where;
        final Map<String,Flow> flows=new LinkedHashMap<>();long omitted;
        long first,last,events,guiOpens,activeChanges,progressSamples,slotChanges,structureSamples,unaggregatedTopology;
        Activity(Entry e){key=e.activityKey;kind=e.type.startsWith("container_")?"storage":"machine";title=e.title;where=e.where;first=last=e.time;}
        Map<String,Object> row(){
            List<Object> list=new ArrayList<>();for(Flow f:flows.values())list.add(f.row());
            Map<String,Object> out=Json.obj("kind",kind,"title",title,"first_session_ms",first,"last_session_ms",last,
                "observations",events,"gui_open_observations",guiOpens,"visual_state_changes",activeChanges,
                "progress_samples",progressSamples,"slot_delta_records",slotChanges,"structure_state_samples",structureSamples,"slot_delta_records_with_unstable_topology",unaggregatedTopology,
                "sampled_slot_transitions",list,"slot_item_records_omitted",omitted,
                "scope","client_snapshot_transitions_not_production_totals");
            out.putAll(where);return out;
        }
    }
    static final class Entry {
        final String json,csv,type,file,title,activityKey;final long seq,time,replayMs,epoch;
        final Map<String,Object> where;final List<ObservedFlow> slotFlows;
        final String inventoryScope; final Item personalItem; final long inventoryDelta;
        final boolean baseline,unstableTopology;final List<BlockObservation> blockChanges;final long callbackRows;
        Entry(String json,String csv,Map<String,Object> m,String type,Map<String,Object>d,Map<String,Object>replay){
            this.json=json;this.csv=csv;this.type=type;
            seq=number(m.get("seq"),0);time=number(m.get("session_ms"),0);
            Object f=Cue.get(replay,"replay_file"),r=Cue.get(replay,"replay_ms");
            replayMs=number(r,-1);epoch=number(Cue.get(replay,"recording_start_epoch_ms"),-1);
            file=f instanceof String&&Boolean.TRUE.equals(Cue.get(replay,"recording"))&&replayMs>=0
                &&"replaymod_last_packet".equals(Cue.get(replay,"method"))&&((String)f).length()<=1024?(String)f:null;
            title=text(Cue.get(d,"title","display_name","machine_name","container_name","biome_name","before_name","after_name","before_block","after_block","item","label","kind"),"");
            baseline=Boolean.TRUE.equals(d.get("initial_observation"))||type.contains("baseline");
            where=new LinkedHashMap<>();
            String key=null;
            if(type.startsWith("machine_")||type.startsWith("multiblock_")||type.startsWith("container_")){
                String[] coords={"block_dim","block_x","block_y","block_z"};boolean valid=true;
                for(String c:coords){Object v=d.get(c);if(!(v instanceof Number)){valid=false;break;}where.put(c,v);}
                if(valid){where.put("block",text(d.get("block"),""));if(d.get("machine_meta_id") instanceof Number)where.put("machine_meta_id",d.get("machine_meta_id"));
                    key=(type.startsWith("container_")?"storage":"machine")+"|"+where.toString();
                }else{where.clear(); // Do not claim position from candidate click or an unbound vanilla window.
                    // Unbound windows are indexed as one storage category (no identity across opens).
                    if(type.startsWith("container_")){where.put("association","unbound_or_unverified_window");key="storage-unbound";}
                }
            }
            activityKey=key;
            List<BlockObservation> observed=new ArrayList<>();
            if(type.equals("block_removal_observed"))observed.add(new BlockObservation(d,true,"target"));
            if(type.equals("block_placement_observed"))observed.add(new BlockObservation(d,false,"placement"));
            if(type.equals("range_mining_observed")){
                Object rows=d.get("neighbor_changes");if(rows instanceof List){int n=0;
                    for(Object row:(List<?>)rows){if(++n>64)break;if(row instanceof Map)observed.add(new BlockObservation((Map<?,?>)row,true,"neighbor_only"));}
                }
            }
            blockChanges=observed;
            callbackRows=type.equals("crafting_callback_observed")?1:type.equals("crafting_transaction_observed")?
                Math.max(0,Math.min(4096,number(Cue.get(d,"callback_count","callbacks_observed","callback_rows"),0))):0;
            List<ObservedFlow> flows=new ArrayList<>();
            Object changes=d.get("changes"),netRows=d.get("role_net_changes");
            boolean slotEvent=type.equals("machine_slot_delta_observed")||type.equals("machine_fluid_delta_observed")||type.equals("container_slot_delta_observed");
            unstableTopology=slotEvent&&Boolean.FALSE.equals(d.get("slot_topology_stable"));
            if(slotEvent&&!unstableTopology&&netRows instanceof List){
                // Authoritative only about net differences of the same visible role: same-role
                // slot relocation cancels. Stable empty array intentionally means no net change.
                int limit=0;for(Object c:(List<?>)netRows){if(++limit>128)break;if(!(c instanceof Map))continue;
                    Map<?,?> row=(Map<?,?>)c;String role=text(row.get("role"),"unknown");
                    String id=text(row.get("item"),"");boolean fluid=id.isEmpty();
                    if(fluid)id=text(row.get("fluid"),"");
                    long delta=number(row.get(fluid?"delta_mb":"delta"),0);
                    if(id.isEmpty()||delta==0||delta==Long.MIN_VALUE)continue;
                    Item i=new Item(id,number(row.get("meta"),-1),text(row.get("display_name"),id),0,fluid?"mB":"item");
                    flows.add(new ObservedFlow(role,i,Math.max(0,delta),Math.max(0,-delta)));
                }
            }else if(slotEvent&&!unstableTopology&&!d.containsKey("role_net_changes")&&changes instanceof List){
                // Old-schema raw sampled slots and storage windows without net aggregation.
                // Never reconstruct missing role-net rows from a known unstable topology.
                Map<String,ObservedFlow> net=new LinkedHashMap<>();
                int limit=0;for(Object c:(List<?>)changes){if(++limit>128)break;if(!(c instanceof Map))continue;
                    Map<?,?> row=(Map<?,?>)c;String role=text(row.get("role"),"unknown");
                    Item before=Item.of(row.get("before")),after=Item.of(row.get("after"));
                    netAdd(net,role,before,before==null?0:-before.count);netAdd(net,role,after,after==null?0:after.count);
                }
                for(ObservedFlow change:net.values())if(change.up!=change.down)flows.add(new ObservedFlow(change.role,change.item,Math.max(change.up-change.down,0),Math.max(change.down-change.up,0)));
            }
            if(type.equals("machine_slot_baseline_observed")||type.equals("container_slot_baseline_observed")||type.equals("container_interaction_observed")){
                int n=0;for(String listKey:new String[]{"slots","fluid_slots","initial_drawers"}){
                    Object rows=d.get(listKey);if(!(rows instanceof List))continue;
                    for(Object c:(List<?>)rows){if(++n>128)break;if(!(c instanceof Map))continue;
                        Map<?,?> row=(Map<?,?>)c;Item i=Item.of(row.get("stack"));if(i!=null)
                            flows.add(new ObservedFlow(text(row.get("role"),"storage"),i,0,0,true));
                    }
                }
            }
            slotFlows=flows;
            if(type.equals("inventory_delta_observed")&&d.get("item") instanceof String&&d.get("delta") instanceof Number){
                String id=text(d.get("item"),"");long delta=number(d.get("delta"),0);
                personalItem=id.isEmpty()?null:new Item(id,number(d.get("meta"),-1),text(d.get("display_name"),id),0);
                inventoryScope=text(Cue.get(d,"inventory_scope","scope"),"unspecified_legacy_inventory");inventoryDelta=delta;
            }else{personalItem=null;inventoryScope="";inventoryDelta=0;}
        }
        long cost(){return (long)json.length()+(csv==null?0:csv.length())+slotFlows.size()*256L+blockChanges.size()*256L+256L;}
    }
    private static int priority(Entry e){
        if(e.type.equals("bookmark"))return 100;
        if(e.type.equals("tech_milestone_observed")||e.type.equals("quest_completion_observed")||e.type.equals("quest_reward_claim_state_observed")||e.type.equals("quest_reward_claim_batch_observed"))return 95;
        if(e.type.equals("player_death_observed")||e.type.equals("movement_discontinuity_observed")||e.type.equals("player_respawn_observed"))return 90;
        if(e.type.equals("crafting_transaction_observed")||e.type.equals("tool_state_observed")||e.type.equals("notable_item_observed"))return 85;
        if(e.type.equals("multiblock_operation_observed")||e.type.equals("multiblock_configuration_observed")||e.type.equals("machine_diagnostic_observed"))return e.baseline?0:85;
        if(e.type.equals("range_mining_observed"))return 60;
        if(e.type.equals("combat_attempt_observed")||e.type.equals("combat_target_health_observed"))return 55;
        if(e.type.equals("location_visit_observed"))return 35;
        if(e.type.equals("multiblock_structure_observed")&&!e.baseline)return 90;
        if(e.type.equals("machine_visual_state_observed"))return 80;
        if(e.type.equals("block_placement_observed")||e.type.equals("block_removal_observed"))return 45;
        if(e.type.equals("ore_discovery_observed"))return 65;
        if(e.type.equals("biome_observed"))return 40;
        if(!e.baseline)for(ObservedFlow f:e.slotFlows)if(!f.baseline)return 70;
        return 0;
    }
    private void cue(Entry e){
        int p=priority(e);if(p==0)return;
        if(p<90){
            String key=e.type+"|"+(e.activityKey==null?e.title:e.activityKey);
            Long previous=lastHighlight.get(key);
            if(previous!=null&&e.time-previous<8000){highlightsThrottled++;return;}
            lastHighlight.put(key,e.time);
        }
        Highlight h=new Highlight(e,p);
        if(highlights.size()<MAX_HIGHLIGHTS){highlights.add(h);return;}
        // Keep milestones/bookmarks even after a full evening of automation. Within equal
        // priority, preserve the earliest evidence; JSONL always retains original event rows.
        int lowest=-1;for(int i=0;i<highlights.size();i++)if(lowest<0||highlights.get(i).priority<highlights.get(lowest).priority)lowest=i;
        if(lowest>=0&&p>highlights.get(lowest).priority)highlights.set(lowest,h);
        highlightsOmitted++;
    }
    void accept(Entry e){
        Long old=counts.get(e.type);counts.put(e.type,old==null?1:old+1);
        if(minMs<0)minMs=e.time;maxMs=e.time;
        if(e.file!=null){
            String key=e.file+"|"+e.epoch;ReplayRange f=files.get(key);
            if(f==null&&files.size()<MAX_RECORDINGS){f=new ReplayRange(e.file,e.epoch,e.replayMs);files.put(key,f);}
            if(f==null)recordingObservationsOmitted++;else{f.first=Math.min(f.first,e.replayMs);f.last=Math.max(f.last,e.replayMs);f.observations++;}
        }
        cue(e);
        if(e.type.equals("crafting_transaction_observed"))craftGroups++;
        craftCallbackRows+=e.callbackRows;
        if(e.type.equals("quest_reward_claim_state_observed")||e.type.equals("quest_reward_claim_batch_observed"))rewardClaimObservations++;
        for(BlockObservation block:e.blockChanges){
            if(block.mode.equals("neighbor_only"))rangeNeighborRows++;
            if(block.id.isEmpty())continue;
            String key=block.id+"|"+block.meta+"|"+block.variant;
            BlockTally tally=blocks.get(key);
            if(tally==null&&blocks.size()<MAX_BLOCK_TYPES){tally=new BlockTally(block.id,block.meta,block.label,block.variant);blocks.put(key,tally);}
            if(tally==null){omittedBlockTypes++;continue;}
            if(block.mode.equals("target"))tally.targetsRemoved++;
            else if(block.mode.equals("placement"))tally.placed++;else tally.neighborOnly++;
        }
        if(e.activityKey!=null){
            Activity a=activities.get(e.activityKey);
            if(a==null&&activities.size()<MAX_ACTIVITIES){a=new Activity(e);activities.put(e.activityKey,a);}
            if(a==null)activityOmitted++;
            else{
                a.events++;a.last=e.time;if(e.type.endsWith("_gui_open_observed"))a.guiOpens++;
                if(e.type.equals("machine_visual_state_observed"))a.activeChanges++;
                if(e.type.equals("machine_progress_observed"))a.progressSamples++;
                if(e.type.endsWith("_slot_delta_observed")||e.type.equals("machine_fluid_delta_observed")){a.slotChanges++;if(e.unstableTopology)a.unaggregatedTopology++;}
                if(e.type.equals("multiblock_structure_observed"))a.structureSamples++;
                for(ObservedFlow change:e.slotFlows){Flow f=a.flows.get(change.key);
                    if(f==null&&a.flows.size()<32){f=new Flow("sampled_slot_only",change.role,change.item);a.flows.put(change.key,f);}
                    if(f==null)a.omitted++;else if(change.baseline){f.baselineSamples++;f.maxBaselineCount=Math.max(f.maxBaselineCount,change.item.count);}else f.add(change.up,change.down);
                }
            }
        }
        if(e.personalItem!=null&&e.inventoryDelta!=0){
            String key=e.inventoryScope+"|"+e.personalItem.key();Flow f=inventory.get(key);
            if(f==null&&inventory.size()<MAX_ITEMS){f=new Flow(e.inventoryScope,"personal_inventory",e.personalItem);inventory.put(key,f);}
            if(f==null)itemOmitted++;else f.add(Math.max(0,e.inventoryDelta),Math.max(0,-e.inventoryDelta));
        }
    }
    Map<String,Object> finish(String session,long written,long dropped,long memoryDropped){
        List<Object> segments=new ArrayList<>(),acts=new ArrayList<>(),inv=new ArrayList<>(),high=new ArrayList<>(),blockTallies=new ArrayList<>();
        for(BlockTally t:blocks.values())blockTallies.add(t.row());
        for(ReplayRange f:files.values())segments.add(f.row());
        for(Activity a:activities.values())acts.add(a.row());
        for(Flow f:inventory.values())inv.add(f.row());
        highlights.sort(Comparator.comparingLong(h->number(h.row.get("seq"),0)));for(Highlight h:highlights)high.add(h.row);
        return Json.obj("v",2,"version",Journal.VERSION,"session",session,"scope","written_client_events_only","written_events",written,
            "dropped_queue_full",dropped,"dropped_queue_memory_budget",memoryDropped,"first_session_ms",minMs<0?null:Long.valueOf(minMs),
            "last_session_ms",minMs<0?null:Long.valueOf(maxMs),"types",counts,"replay_ranges",segments,
            "extra_recording_observations_omitted",recordingObservationsOmitted,"highlights",high,"extra_highlights_omitted",highlightsOmitted,
            "repeated_highlights_suppressed",highlightsThrottled,"device_observations",acts,"device_observations_omitted",activityOmitted,
            "personal_inventory_samples",inv,"personal_inventory_item_observations_omitted",itemOmitted,
            "block_observations",blockTallies,"block_observations_omitted",omittedBlockTypes,"range_neighbor_only_observations",rangeNeighborRows,
            "crafting_operation_groups_observed",craftGroups,"crafting_callback_records_observed",craftCallbackRows,
            "reward_claim_state_event_records",rewardClaimObservations,
            "quantity_caveat","Sampled slot transitions, pending outputs, and personal inventory net change are NOT production totals or confirmed transfers.");
    }
}
