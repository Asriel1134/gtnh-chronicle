import test from 'node:test'
import assert from 'node:assert/strict'
import { deriveScenes,type ChronicleEvent } from '../src/domain/deriveScenes'
import { getSessions } from '../src/domain/archive'
import { buildEvidenceIndex,worldHint,sameWorldHint,phaseHint } from '../src/domain/chapterEvidence'
import { createProject,confirmSession,assignScene,assignedRows,proposedScenes,phaseProgress,exportProjectCsv,exportProjectMarkdown,validateProjects } from '../src/domain/projects'
const brick=(count:number)=>({item:'fixture:brick',meta:0,display_name:'演示砖材',count})
const alias={workspace_id:'local-test-workspace',world_scope_id:'local-test-alias',world_scope_kind:'multiplayer_alias',world_scope_confidence:'connection_alias_only'}
function row(session:string,seq:number,type:string,t:number,data:Record<string,unknown>={},position:Record<string,unknown>={}):ChronicleEvent{return {v:2,session,seq,type,utc_ms:1700000000000+(session==='B'?1000000:0)+t,session_ms:t,replay:{recording:true,replay_file:session+'.mcpr',replay_ms:t+100},position:{x:10,y:64,z:10,dim:0,...position},data}}
const device={machine_name:'演示设备',machine_meta_id:106,block_x:12,block_y:64,block_z:10,block_dim:0}
const container={container_kind:'hopper',container_name:'演示料斗',association:'exact_client_inventory_identity',window_id:2,block_x:11,block_y:64,block_z:10,block_dim:0}
const primary=[
 row('A',1,'session_start',0,alias),
 row('A',2,'block_removal_observed',1000,{block_x:10,block_y:64,block_z:10,block_dim:0,before_block:'fixture:brick',before_meta:0,before_name:'演示砖材'}),
 row('A',3,'inventory_delta_observed',1500,{...brick(4),before_count:0,delta:4}),
 row('A',4,'container_slot_delta_observed',5000,{...container,changes:[{role:'storage',before:null,after:brick(4)}]}),
 row('A',5,'machine_slot_delta_observed',8000,{...device,changes:[{role:'input',before:null,after:brick(4)}]}),
 row('A',6,'block_placement_observed',130000,{block_x:12,block_y:64,block_z:10,block_dim:0,after_block:'fixture:brick',after_meta:0,after_name:'演示砖材'}),
 row('A',7,'multiblock_structure_observed',140000,{...device,structure_formed:true,physical_topology_verified:false})
]
const second=[
 row('B',1,'session_start',0,alias),
 row('B',2,'container_slot_delta_observed',1000,{...container,changes:[{role:'storage',before:brick(5),after:brick(3)}]}),
 row('B',3,'inventory_delta_observed',2000,{...brick(2),before_count:0,delta:2}),
 row('B',4,'machine_slot_delta_observed',3000,{...device,changes:[{role:'input',before:null,after:brick(2)}]}),
]
const all=[...primary,...second],scenes=deriveScenes(all),index=buildEvidenceIndex(scenes),sessions=getSessions(all)
const candidate=index.candidates.find(c=>c.session==='A'&&c.material?.id==='fixture:brick')!
test('same alias is only a reconnect hint; each automatic candidate is one session',()=>{
 assert.equal(sameWorldHint(worldHint(sessions[0]),worldHint(sessions[1])),'same_alias')
 assert.ok(candidate);assert.equal(candidate.phaseCounts.gather>0,true);assert.equal(candidate.phaseCounts.process>0,true);assert.equal(candidate.phaseCounts.build>0,true);assert.equal(candidate.phaseCounts.commission>0,true)
 assert.ok(index.candidates.every(c=>c.sceneIds.every(id=>scenes.find(s=>s.id===id)?.session===c.session)))
 assert.equal(worldHint(getSessions([row('OLD',1,'session_start',0,{})])[0]).known,false)
})
test('manual scope confirmation necessary even for same alias, outside-scope assignment is blocked',()=>{
 const project=createProject('p','演示工程','A',candidate),outside=scenes.find(s=>s.session==='B'&&s.kind==='production')!
 assert.deepEqual(project.confirmedSessions,['A'])
 assert.equal(assignScene(project,outside),project)
 assert.equal(confirmSession(project,'B',false),project)
 assert.equal(proposedScenes(project,scenes,index).some(x=>x.scene.session==='B'),false)
 const confirmed=confirmSession(project,'B',true);assert.deepEqual(confirmed.confirmedSessions,['A','B'])
 assert.equal(assignedRows(confirmed,scenes,index).some(x=>x.scene.session==='B'),false)
 assert.ok(proposedScenes(confirmed,scenes,index).some(x=>x.scene.session==='B'))
})
test('phase correction, exclusion, restore, manual status and backups preserve independent evidence',()=>{
 let project=confirmSession(createProject('p','演示工程','A',candidate),'B',true)
 const suggestion=proposedScenes(project,scenes,index).find(x=>x.scene.session==='B')!
 project=assignScene(project,suggestion.scene,'commission')
 assert.equal(assignedRows(project,scenes,index).find(x=>x.scene.id===suggestion.scene.id)?.phase,'commission')
 project=assignScene(project,suggestion.scene,'commission',false)
 assert.ok(!proposedScenes(project,scenes,index).some(x=>x.scene.id===suggestion.scene.id))
 assert.ok(!assignedRows(project,scenes,index).some(x=>x.scene.id===suggestion.scene.id))
 project=assignScene(project,suggestion.scene,'gather',true);project.manualPhaseDone={gather:true}
 assert.equal(phaseProgress(project,scenes,index).find(x=>x.phase==='gather')?.userConfirmed,true)
 const restored=validateProjects(JSON.parse(JSON.stringify({v:1,projects:[project]}))).projects[0]
 assert.deepEqual(restored.confirmedSessions,['A','B']);assert.equal(restored.assignments[suggestion.scene.id].phase,'gather')
 const exported=exportProjectCsv(restored,scenes,index,sessions)
 assert.match(exported,/scope_manual_confirmed/);assert.match(exported,/replay_in_ms/);assert.match(exported,/"manual"/)
 const md=exportProjectMarkdown(restored,scenes,index,sessions)
 assert.match(md,/使用者标记完成/);assert.match(md,/非物流路径/);assert.match(md,/回放钟/)
})
test('material links require exact variant, same session, time and observed location, never candidate coords',()=>{
 const a=row('Z',1,'machine_slot_delta_observed',1000,{...device,changes:[{role:'input',before:null,after:brick(2)}]})
 const far=row('Z',2,'container_slot_delta_observed',1100,{container_kind:'chest',association:'recent_matching_local_click_unverified_position',candidate_block_x:12,candidate_block_y:64,candidate_block_z:10,candidate_block_dim:0,window_id:4,changes:[{role:'storage',before:null,after:brick(2)}]},{x:200,z:200})
 const nearby=row('Z',3,'container_slot_delta_observed',2000,{...container,changes:[{role:'storage',before:null,after:brick(2)}]})
 const otherMeta=row('Z',4,'container_slot_delta_observed',2500,{...container,block_x:13,changes:[{role:'storage',before:null,after:{...brick(2),meta:9}}]})
 const future=row('Z',5,'container_slot_delta_observed',100000,{...container,block_x:15,changes:[{role:'storage',before:null,after:brick(2)}]})
 const data=deriveScenes([a,far,nearby,otherMeta,future]),ix=buildEvidenceIndex(data)
 const farScene=data.find(s=>s.events.includes(far))!,other=data.find(s=>s.events.includes(otherMeta))!,futureScene=data.find(s=>s.events.includes(future))!
 assert.ok(ix.links.some(l=>l.spatial==='target_to_target'&&l.material?.meta===0))
 assert.ok(ix.links.every(l=>l.a!==farScene.id&&l.b!==farScene.id&&l.a!==other.id&&l.b!==other.id&&l.a!==futureScene.id&&l.b!==futureScene.id))
 assert.ok(ix.links.every(l=>l.session==='Z'))
})
test('unbound storage uses player observation position explicitly, not claimed device anchor',()=>{
 const a=row('C',1,'machine_slot_delta_observed',1000,{...device,changes:[{role:'input',before:null,after:brick(2)}]})
 const b=row('C',2,'container_slot_delta_observed',1100,{container_kind:'chest',association:'unbound_current_client_container',window_id:4,changes:[{role:'storage',before:null,after:brick(2)}]})
 const ix=buildEvidenceIndex(deriveScenes([a,b]));assert.equal(ix.links.length,1);assert.equal(ix.links[0].spatial,'observation_only')
})
test('context-only material movement is a low-confidence candidate; baselines alone excluded',()=>{
 const a=row('M',1,'container_slot_delta_observed',1000,{...container,changes:[{role:'storage',before:null,after:brick(5)}]})
 const b=row('M',2,'inventory_delta_observed',2000,{...brick(5),before_count:0,delta:5},{x:40,z:40})
 const base=row('M',3,'container_slot_baseline_observed',50000,{...container,slots:[{role:'storage',stack:{item:'fixture:onlybaseline',meta:0,count:100}}]})
 const data=deriveScenes([a,b,base]),ix=buildEvidenceIndex(data)
 const c=ix.candidates.find(c=>c.material?.id==='fixture:brick')!
 assert.ok(c);assert.match(c.title,/物流线索候选/);assert.ok(c.phaseCounts.context>=2);assert.equal(c.phaseCounts.process,0)
 assert.equal(c.inventoryNet[0].amount,5)
 assert.ok(!ix.candidates.some(c=>c.material?.id==='fixture:onlybaseline'))
})
test('legacy crafting callback stack counts never summed; session inventory net separate from scene partial',()=>{
 const legacy=[1,2,3,4].map((n,i)=>row('CRAFT',i+1,'crafting_callback_observed',1000+i*500,{...brick(n)}))
 const deltas=[row('CRAFT',5,'inventory_delta_observed',2600,{...brick(2),before_count:0,delta:2}),row('CRAFT',6,'inventory_delta_observed',80000,{...brick(4),before_count:2,delta:2},{x:400,z:400})]
 const data=deriveScenes([...legacy,...deltas]),ix=buildEvidenceIndex(data),craft=data.find(s=>s.title.includes('合成观察'))!
 assert.equal(craft.events.filter(e=>e.type==='crafting_callback_observed').length,4)
 assert.match(craft.summary,/1–4/);assert.match(craft.summary,/不累加/)
 assert.equal(ix.candidates.find(c=>c.material?.id==='fixture:brick')?.inventoryNet[0].amount,4)
})
test('range and crafting preview do not invent receipts, death/discontinuity breaks correlation',()=>{
 const a=row('J',1,'machine_visual_state_observed',1000,{...device,active_visual:true})
 const breakEvent=row('J',2,'movement_discontinuity_observed',2000,{new_segment:true})
 const inv=row('J',3,'inventory_delta_observed',2200,{...brick(2),before_count:0,delta:2})
 const preview=row('J',4,'crafting_grid_preview_observed',3000,{result_preview:brick(4),preview_not_delivered:true})
 const range=row('J',5,'range_mining_observed',4000,{block_x:12,block_y:64,block_z:10,block_dim:0,neighbor_count:2,neighbor_changes:[{block_x:13,block_y:64,block_z:10,block_dim:0,before_block:'fixture:brick',before_meta:0,after_block:'minecraft:air'}]})
 const data=deriveScenes([a,breakEvent,inv,preview,range])
 assert.ok(data.every(s=>s.evidence==='observed'))
 assert.equal(phaseHint(data.find(s=>s.events.includes(preview))!).phase,'context')
 assert.match(data.find(s=>s.events.includes(range))!.summary,/不据此计算掉落/)
 const ix=buildEvidenceIndex(data);assert.ok(ix.byScene.get(data.find(s=>s.events.includes(preview))!.id)?.length===0)
})
test('short-window cache association never bridges an explicit observation discontinuity',()=>{
 const rows=[row('RESET',1,'machine_slot_delta_observed',1000,{...device,changes:[{role:'input',before:null,after:brick(4)}]}),row('RESET',2,'movement_discontinuity_observed',1100,{new_segment:true}),row('RESET',3,'container_slot_delta_observed',1200,{...container,changes:[{role:'storage',before:null,after:brick(4)}]})]
 const data=deriveScenes(rows),ix=buildEvidenceIndex(data)
 assert.ok(!ix.links.length)
 // Same-session material chapter hints may still exist, explicitly not logistics.
 assert.ok(ix.candidates.some(c=>c.material?.id==='fixture:brick'))
})
