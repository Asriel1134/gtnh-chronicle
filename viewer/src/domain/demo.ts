import type { ChronicleEvent } from './deriveScenes'
/** Synthetic demonstration only. Never loaded automatically or merged into real imports. */
const base=Date.UTC(2026,0,7,8,0,0)
function row(session:string,seq:number,ms:number,type:string,data:Record<string,unknown>,p:Record<string,unknown>,second=false):ChronicleEvent{
  return {v:2,session,seq,utc_ms:base+(second?3_600_000:0)+ms,session_ms:ms,type,data,position:{dim:0,y:66,yaw:0,pitch:15,...p},replay:type==='session_end'?{recording:false,method:'unlinked'}:{recording:true,replay_file:session+'.mcpr',method:'replaymod_last_packet',replay_ms:ms+500}}
}
export function demoEvents():ChronicleEvent[]{
  const s='DEMO-20260107-080000',s2='DEMO-20260107-090000'
  const pos={x:128,z:32},machine={block:'gregtech:gt.blockmachines',machine_meta_id:112,machine_name:'蒸汽锻造锤',machine_tier:'Steam',machine_kind:'singleblock',block_x:128,block_y:65,block_z:35,block_dim:0}
  const r=(seq:number,ms:number,t:string,d:Record<string,unknown>)=>row(s,seq,ms,t,d,pos)
  const q=(seq:number,ms:number,t:string,d:Record<string,unknown>,p=pos)=>row(s2,seq,ms,t,d,p,true)
  return [
    r(1,0,'session_start',{target_pack:'GTNH 2.9.3',capture:'local_client',mode:'synthetic_demo'}),
    r(2,2500,'quest_baseline',{count:129}),
    r(3,14000,'machine_gui_open_observed',{...machine,evidence:'client_synced_container'}),
    r(4,16000,'machine_slot_delta_observed',{...machine,changes:[{slot:0,role:'input',before:null,after:{display_name:'铁锭',count:2}}],evidence:'client_container_snapshots'}),
    r(5,16500,'machine_visual_state_observed',{...machine,active_visual:true,evidence:'gregtech_client_active_flag'}),
    r(6,22000,'machine_progress_observed',{...machine,progress_fraction:.9,pending_item_outputs:[{display_name:'铁板',count:2}],pending_outputs_not_delivered:true}),
    r(7,23500,'machine_visual_state_observed',{...machine,active_visual:false,evidence:'gregtech_client_active_flag'}),
    r(8,25000,'machine_slot_delta_observed',{...machine,changes:[{slot:1,role:'output',before:{display_name:'铁板',count:2},after:null}],evidence:'client_container_snapshots'}),
    r(9,28500,'inventory_delta_observed',{display_name:'铁板',item:'gregtech:gt.metaitem.01',meta:17032,before_count:0,count:2,delta:2,evidence:'client_inventory'}),
    r(10,32000,'session_end',{cause:'disconnect'}),
    q(1,0,'session_start',{target_pack:'GTNH 2.9.3',mode:'synthetic_demo'}),
    q(2,7000,'block_placement_observed',{block_x:140,block_y:65,block_z:32,block_dim:0,before_block:'minecraft:air',after_block:'minecraft:stone',after_name:'石头',evidence:'client_interaction_and_persistent_world_change'}),
    q(3,11000,'block_placement_observed',{block_x:141,block_y:65,block_z:32,block_dim:0,before_block:'minecraft:air',after_block:'minecraft:stone',after_name:'石头',evidence:'client_interaction_and_persistent_world_change'}),
    q(4,30000,'bookmark',{label:'动力区建设计划（演示）'}),
    q(5,40000,'biome_observed',{biome_name:'森林',biome_id:4},{x:150,z:43}),
    q(6,52000,'ore_discovery_observed',{display_name:'铜矿石',block:'gregtech:gt.blockores',block_x:154,block_y:57,block_z:45,block_dim:0,evidence:'local_client_observation'},{x:154,z:45}),
    q(7,78000,'quest_completion_observed',{title:'演示任务：蒸汽动力',quest_id:123456,chapters:[{chapter_id:1,title:'蒸汽时代（演示）',completed_observed:5,total_defined:20,stage:"Steam"}],conditions:[{task_index:0,task_type:'物品',requirements:[{display_name:'铁板',required_count:2}]}],evidence:'synthetic_demo'}),
    q(8,85000,'session_end',{cause:'disconnect'}),
  ]
}
