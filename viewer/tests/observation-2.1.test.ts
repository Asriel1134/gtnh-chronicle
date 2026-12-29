import test from 'node:test'
import assert from 'node:assert/strict'
import { deriveScenes,type ChronicleEvent } from '../src/domain/deriveScenes'
import { summarizeObservations,scopeName,slotCaption } from '../src/domain/sceneEvidence'
import { DEFAULT_FILTERS,sceneFilter } from '../src/domain/filter'

const iron=(count:number)=>({item:'fixture:metal',meta:1,display_name:'演示铁锭',count})
const plate=(count:number)=>({item:'fixture:metal',meta:2,display_name:'演示铁板',count})
const hammer={machine_name:'演示蒸汽锻造锤',machine_meta_id:112,block_x:8,block_y:64,block_z:16,block_dim:0}
const grinder={machine_name:'演示研磨机',machine_meta_id:107,block_x:9,block_y:64,block_z:16,block_dim:0}
const r=(seq:number,type:string,t:number,data:Record<string,unknown>={},position:Record<string,unknown>={}):ChronicleEvent=>({v:2,session:'FIXTURE-2.1',seq,type,session_ms:t,utc_ms:1700000000000+t,position:{x:8,y:65,z:15,dim:0,...position},replay:{recording:true,replay_file:'fixture.mcpr',replay_ms:t+100},data})
const slot=(seq:number,t:number,role:string,before:unknown,after:unknown,meta=hammer)=>r(seq,'machine_slot_delta_observed',t,{...meta,changes:[{slot:role==='input'?1:2,role,before,after}]})
const inv=(seq:number,t:number,item:ReturnType<typeof iron>,delta:number,before:number,scope?:string)=>r(seq,'inventory_delta_observed',t,{...item,delta,before_count:before,...(scope?{inventory_scope:scope}:{})})
test('two visual cycles, sparse output samples, legacy cursor transients, and incidental grinder GUI stay distinct',()=>{
 const src=[
  r(1,'machine_gui_open_observed',100,hammer),
  inv(2,500,iron(19),-1,20),slot(3,700,'input',null,iron(1)),
  inv(4,900,iron(18),-1,19),slot(5,1000,'input',iron(1),iron(2)),
  inv(6,1300,iron(17),-1,18),slot(7,1500,'input',iron(2),iron(3)),
  inv(8,1600,iron(12),-5,17),inv(9,1800,iron(17),5,12),
  r(10,'machine_visual_state_observed',2100,{...hammer,active_visual:true}),slot(11,2200,'input',iron(3),null),
  r(12,'machine_progress_observed',5000,{...hammer,progress_fraction:.8,pending_item_outputs:[plate(2)],pending_outputs_not_delivered:true}),
  slot(13,5800,'output',null,plate(1)),r(14,'machine_visual_state_observed',6100,{...hammer,active_visual:false}),slot(15,6300,'output',plate(1),null),
  r(16,'machine_gui_close_observed',6600,hammer),inv(17,9000,plate(2),2,0),
  r(18,'machine_gui_open_observed',9200,hammer),
  inv(19,10000,iron(16),-1,17),slot(20,10300,'input',null,iron(1)),
  inv(21,10500,iron(15),-1,16),slot(22,10600,'input',iron(1),iron(2)),
  inv(23,10900,iron(14),-1,15),slot(24,11000,'input',iron(2),iron(3)),
  r(25,'machine_visual_state_observed',12000,{...hammer,active_visual:true}),slot(26,12100,'input',iron(3),null),
  r(27,'machine_gui_close_observed',12600,hammer),
  r(28,'machine_gui_open_observed',16000,grinder),r(29,'machine_slot_baseline_observed',16200,{...grinder,slots:[]}),r(30,'machine_gui_close_observed',16300,grinder),
  r(31,'machine_gui_open_observed',16400,hammer),r(32,'machine_visual_state_observed',16800,{...hammer,active_visual:false}),
  r(33,'machine_slot_baseline_observed',17000,{...hammer,slots:[{index:2,role:'output',stack:plate(1)}]}),
  slot(34,17200,'output',plate(1),null),r(35,'machine_gui_close_observed',17600,hammer),
  inv(36,20800,plate(4),2,2),
 ]
 const scenes=deriveScenes(src)
 const machine=scenes.find(s=>s.title.includes('锻造锤'))!
 const unrelated=scenes.find(s=>s.title.includes('研磨机'))!
 assert.equal(scenes.length,2)
 assert.deepEqual(unrelated.events.map(e=>e.seq),[28,29,30])
 assert.equal(unrelated.evidence,'observed');assert.equal(machine.evidence,'correlated')
 const obs=summarizeObservations(machine.events)
 const input=obs.slots.find(s=>s.role==='input')!,output=obs.slots.find(s=>s.role==='output')!
 assert.deepEqual([input.increase,input.decrease],[6,6])
 assert.deepEqual([output.increase,output.decrease,output.maxBaselineCount],[1,2,1])
 assert.deepEqual(obs.inventory.map(i=>[i.item.meta,i.net,i.scope]),[[1,-6,'legacy_unspecified'],[2,4,'legacy_unspecified']])
 assert.match(machine.summary,/2 次运行→未运行（非加工次数）/)
 assert.match(machine.summary,/初始占用/)
 assert.match(machine.summary,/旧版物品栏采样/)
 assert.match(machine.summary,/非完整产量/)
 assert.equal(machine.replayIn,200);assert.equal(machine.replayOut,20900)
 assert.equal(machine.events.length,33)
})
test('exact identity matters; different metadata and fluid variants never cancel',()=>{
 const rows=[slot(1,0,'output',iron(2),plate(3)),
    r(2,'machine_fluid_delta_observed',1,{...hammer,changes:[{role:'output',before:{fluid:'water',amount_mb:1000},after:{fluid:'steam',amount_mb:2000}}]}),
    slot(3,2,'output',undefined,plate(9)),
    slot(4,3,'output',plate(-1),null)]
 const o=summarizeObservations(rows)
 const map=new Map(o.slots.map(x=>[x.item.id+':'+x.item.meta,[x.increase,x.decrease]]))
 assert.deepEqual(map.get('fixture:metal:1'),[0,2])
 assert.deepEqual(map.get('fixture:metal:2'),[3,0])
 assert.deepEqual(map.get('water:null'),[0,1000])
 assert.deepEqual(map.get('steam:null'),[2000,0])
 assert.equal(o.skippedSlots,2)
})
test('baseline-only item occupancy never counted as a slot increase or delivered pending item',()=>{
 const events=[r(1,'machine_slot_baseline_observed',1,{...hammer,slots:[{role:'output',stack:plate(4)},{role:'output',stack:plate(2)}]}),r(2,'machine_progress_observed',5,{...hammer,pending_item_outputs:[plate(20)],pending_outputs_not_delivered:true})]
 const o=summarizeObservations(events);assert.equal(o.slots.length,1)
 assert.deepEqual([o.slots[0].increase,o.slots[0].decrease,o.slots[0].maxBaselineCount,o.slots[0].baselineSamples],[0,0,4,2])
 assert.match(slotCaption(o),/单槽基线最大样本 4/)
 assert.ok(!slotCaption(o).includes('20'))
})
test('inventory scope is independent, rebase is a hard correlation boundary and not gains',()=>{
 const a=slot(1,100,'output',null,plate(2)),b=inv(2,150,plate(2),2,0),c=r(3,'inventory_baseline_rebased',200,{inventory_scope:'main_armor_cursor',known_variant_count:42}),
 d=inv(4,300,plate(4),2,2,'main_armor_cursor')
 const scenes=deriveScenes([a,b,c,d]);assert.equal(scenes.length,3)
 assert.equal(scenes.find(s=>s.events.includes(d))?.evidence,'observed')
 assert.equal(scenes.find(s=>s.events.includes(c))?.kind,'session')
 const o=summarizeObservations([b,c,d]);assert.equal(o.inventory.length,2)
 assert.equal(o.inventory.find(i=>i.scope==='main_armor_cursor')?.net,2)
 assert.equal(o.inventory.find(i=>i.scope==='legacy_unspecified')?.net,2)
 assert.match(scopeName('main_armor_cursor'),/光标/)
})
test('invalid net arithmetic is omitted rather than inventing gains',()=>{
 const o=summarizeObservations([inv(1,100,plate(2),8,1,'main_armor_cursor')])
 assert.equal(o.inventory.length,0);assert.equal(o.skippedInventory,1)
})
test('unbound storage groups by window epoch, not candidate coordinate; matching storage suppresses production association',()=>{
 const box={container_kind:'chest',container_name:'演示箱子',window_id:3,association:'recent_matching_local_click_unverified_position',candidate_block_x:8,candidate_block_y:64,candidate_block_z:16,candidate_block_dim:0}
 const src=[slot(1,0,'output',null,plate(1)),
  r(2,'container_gui_open_observed',100,box),
  r(3,'container_slot_baseline_observed',200,{...box,slots:[{role:'storage',stack:plate(5)}]}),
  r(4,'container_slot_delta_observed',400,{...box,changes:[{role:'storage',before:plate(5),after:plate(3)}]}),
  inv(5,450,plate(2),2,0,'main_armor_cursor'),
  r(6,'container_gui_close_observed',550,box),
  r(7,'container_gui_open_observed',1000,box),
  r(8,'container_gui_close_observed',1200,box)]
 const ss=deriveScenes(src),stores=ss.filter(s=>s.kind==='storage')
 assert.equal(stores.length,2);assert.deepEqual(stores[0].events.map(e=>e.seq),[2,3,4,6]);assert.deepEqual(stores[1].events.map(e=>e.seq),[7,8])
 assert.equal(ss.find(s=>s.events.some(e=>e.seq===5))?.evidence,'observed')
 assert.equal(ss.find(s=>s.title.includes('锻造锤'))?.events.length,1)
 assert.equal(sceneFilter(ss,{}, {...DEFAULT_FILTERS,kind:'storage'}).length,2)
 const o=summarizeObservations(stores[0].events);assert.deepEqual([o.slots[0].increase,o.slots[0].decrease,o.slots[0].maxBaselineCount],[0,2,5])
})
test('exact bound storage can correlate matching item, never asserts who transferred it',()=>{
 const box={container_kind:'hopper',container_name:'演示漏斗',window_id:4,block:'minecraft:hopper',meta:0,block_x:8,block_y:64,block_z:14,block_dim:0,association:'exact_client_inventory_identity'}
 const ss=deriveScenes([r(1,'container_gui_open_observed',0,box),r(2,'container_slot_delta_observed',500,{...box,changes:[{role:'storage',before:plate(2),after:null}]}),inv(3,800,plate(2),2,0,'main_armor_cursor')])
 assert.equal(ss.length,1);assert.equal(ss[0].kind,'storage');assert.equal(ss[0].evidence,'correlated')
 assert.match(ss[0].summary,/不确认存取主体/)
})
test('ambiguous same item clues from two real nearby machines stay independent',()=>{
 const rows=[slot(1,100,'output',null,plate(2)),slot(2,200,'output',null,plate(2),grinder),inv(3,1000,plate(2),2,0,'main_armor_cursor')]
 assert.ok(deriveScenes(rows).every(s=>s.evidence==='observed'))
})
test('direct drawer tile observations have verified coordinates but remain separate from overlapping GUI cache',()=>{
 const base={container_kind:'drawer_ui',container_name:'演示抽屉',block:'fixture:drawer',meta:0,block_x:8,block_y:64,block_z:15,block_dim:0}
 const front={...base,association:'exact_client_tile_identity',observation_scope:'drawer_front_client_cache'}
 const gui={...base,association:'exact_client_inventory_identity',observation_scope:'drawer_gui',window_id:6}
 const ss=deriveScenes([r(1,'container_interaction_observed',0,{...front,initial_drawers:[{role:'storage',stack:plate(7)}]}),
 r(2,'container_slot_delta_observed',100,{...front,changes:[{role:'storage',before:plate(7),after:plate(6)}]}),
 r(3,'container_gui_open_observed',150,gui),r(4,'container_slot_delta_observed',200,{...gui,changes:[{role:'storage',before:plate(7),after:plate(6)}]})])
 assert.equal(ss.length,2)
 const o=summarizeObservations(ss[0].events)
 assert.deepEqual([o.slots[0].increase,o.slots[0].decrease,o.slots[0].maxBaselineCount],[0,1,7])
 assert.equal(summarizeObservations(ss[1].events).slots[0].decrease,1)
})
test('2.1 stable role nets override raw rearrangement and exclude unstable topology; legacy remains explicit',()=>{
 const a=r(1,'machine_slot_delta_observed',0,{...hammer,slot_topology_stable:true,changes:[{slot:1,role:'input',before:iron(4),after:null},{slot:2,role:'input',before:null,after:iron(4)}],role_net_changes:[]})
 const b=r(2,'machine_slot_delta_observed',100,{...hammer,slot_topology_stable:true,changes:[{role:'input',before:iron(4),after:null}],role_net_changes:[{role:'input',...iron(3),before_count:4,after_count:3,delta:-1}]})
 const c=r(3,'machine_slot_delta_observed',200,{...hammer,slot_topology_stable:false,changes:[{role:'output',before:null,after:plate(64)}],role_net_changes:[]})
 const d=r(4,'machine_fluid_delta_observed',300,{...hammer,slot_topology_stable:true,changes:[],role_net_changes:[{role:'output',fluid:'fixture:oil',before_amount_mb:2000,after_amount_mb:4000,delta_mb:2000}]})
 const o=summarizeObservations([a,b,c,d])
 assert.equal(o.zeroNetEvents,1);assert.equal(o.roleNetEvents,3);assert.equal(o.unstableTopologyEvents,1);assert.equal(o.legacySlotEvents,0)
 assert.deepEqual([o.slots.find(x=>x.item.meta===1)?.increase,o.slots.find(x=>x.item.meta===1)?.decrease],[0,1])
 assert.equal(o.slots.some(x=>x.item.meta===2),false)
 assert.equal(o.slots.find(x=>x.item.unit==='mB')?.increase,2000)
 assert.match(slotCaption(o),/同角色无净变化/)
 assert.match(slotCaption(o),/拓扑不可比/)
 const legacy=summarizeObservations([slot(5,400,'input',null,iron(3))]);assert.equal(legacy.legacySlotEvents,1);assert.match(slotCaption(legacy),/无法消除同角色重排/)
})
