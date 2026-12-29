import type { ChronicleEvent,Scene } from './deriveScenes'
import { eventInventoryFact,slotFacts,netDelta,scopeName } from './sceneEvidence'
import type { Session } from './archive'
export const PHASES=['gather','process','build','commission','context'] as const
export type Phase=typeof PHASES[number]
export const PHASE_LABELS:Record<Phase,string>={gather:'资源采集',process:'材料加工',build:'施工建设',commission:'设备调试',context:'相关证据'}
export type PhaseHint={phase:Phase;reason:string}
const obj=(v:unknown):Record<string,unknown>|null=>v&&typeof v==='object'&&!Array.isArray(v)?v as Record<string,unknown>:null
const str=(v:unknown)=>typeof v==='string'&&v.trim()?v.trim().slice(0,240):''
const num=(v:unknown):number|null=>typeof v==='number'&&Number.isFinite(v)?v:null
export type Material={key:string;id:string;meta:number|null;unit:'item'|'mB';label:string}
export type Point={x:number;y:number;z:number;dim:number;kind:'target'|'player_observation'}
export type Fact={sceneId:string;session:string;seq:number;t:number;segment:number;material:Material;source:string;point:Point|null;baseline:boolean}
export type EvidenceLink={id:string;session:string;a:string;b:string;aSeq:number;bSeq:number;material:Material|null;gapMs:number;distance:number;spatial:'target_to_target'|'observation_only'|'same_target';aSource:string;bSource:string}
export type NetObservation={scope:string;amount:number;increase:number;decrease:number;samples:number}
export type Candidate={inventoryNet:NetObservation[];id:string;session:string;title:string;material:Material|null;sceneIds:string[];phaseCounts:Record<Phase,number>;reason:string}
export type EvidenceIndex={byScene:Map<string,Fact[]>;hints:Map<string,PhaseHint>;links:EvidenceLink[];candidates:Candidate[];truncated:boolean}
export type WorldHint={workspace:string;id:string;kind:string;confidence:string;known:boolean}
const MAX_FACTS=600000,MAX_PER_SCENE=500,MAX_LINKS_PER_SCENE=12,MAX_CANDIDATES_PER_SESSION=100
function material(id:unknown,meta:unknown,label:unknown,unit:'item'|'mB'='item'):Material|null{
 const keyId=str(id)
 if(!keyId||!keyId.includes(':')&&unit==='item')return null
 const variant=unit==='mB'?null:num(meta)
 // Missing metadata isn't evidence of variant identity: retain exact unknown
 // variant separate, and never match it to a known variant.
 return {key:JSON.stringify([unit,keyId,variant]),id:keyId,meta:variant,unit,label:str(label)||keyId}
}
function knownPoint(d:Record<string,unknown>,target:boolean):Point|null{
 const p=target?'block_':''
 const x=num(d[p+'x']),y=num(d[p+'y']),z=num(d[p+'z']),dim=num(d[target?'block_dim':'dim'])
 return x!==null&&y!==null&&z!==null&&dim!==null?{x,y,z,dim,kind:target?'target':'player_observation'}:null
}
const isStorage=(e:ChronicleEvent)=>e.type.startsWith('container_')
function factPoint(e:ChronicleEvent,forcePlayer=false):Point|null {
 const confirmed=!isStorage(e)||['exact_client_inventory_identity','exact_client_tile_identity'].includes(str(e.data.association))
 // Candidate click coordinates are never used as device positions or spatial evidence.
 if(!forcePlayer&&confirmed){const pt=knownPoint(e.data,true);if(pt)return pt}
 return e.position?knownPoint(e.position,false):null
}
const distance=(a:Point,b:Point)=>Math.hypot(a.x-b.x,a.y-b.y,a.z-b.z)
const craft=(type:string)=>type==='crafting_transaction_observed'||type==='crafting_callback_observed'||type==='craft_observed'
const removal=(type:string)=>type==='block_removal_observed'||type==='block_break_observed'||type==='range_mining_observed'
const placement=(type:string)=>type==='block_placement_observed'
const commissioning=(e:ChronicleEvent)=>e.type==='multiblock_structure_observed'||e.type==='multiblock_operation_observed'||e.type==='multiblock_configuration_observed'||e.type==='machine_diagnostic_observed'
export function phaseHint(scene:Scene):PhaseHint{
 const es=scene.events
 if(es.some(placementType=>placement(placementType.type)))return {phase:'build',reason:'已观察方块放置或结构修改；是否为此项目的施工需核实。'}
 if(es.some(e=>removal(e.type)))return {phase:'gather',reason:'已观察拆除或开采变化；是否为采集、实际掉落数量仍需回放确认。'}
 if(es.some(commissioning))return {phase:'commission',reason:'结构、运行或配置诊断线索；不证明稳定投产或整个工程完工。'}
 if(es.some(e=>craft(e.type)||e.type==='machine_slot_delta_observed'||e.type==='machine_fluid_delta_observed'||e.type==='machine_progress_observed'||e.type==='machine_visual_state_observed'))return {phase:'process',reason:'加工设备、合成或物品槽位观察；不确认实际完整配方和产量。'}
 if(es.some(e=>/^(ore_|resource_|vein_|mining_)/.test(e.type)))return {phase:'gather',reason:'资源探查或矿物观察线索；不代表已采得。'}
 return {phase:'context',reason:'仓储、玩家物品栏、任务或其他上下文，不能自动归为某阶段的已完成证明。'}
}
export function worldHint(session:Session|undefined):WorldHint{
 const d=session?.events.find(e=>e.type==='session_start')?.data
 const workspace=str(d?.workspace_id),id=str(d?.world_scope_id),kind=str(d?.world_scope_kind),confidence=str(d?.world_scope_confidence)
 return {workspace,id,kind,confidence,known:!!workspace&&!!id&&['multiplayer_alias','integrated_save_alias'].includes(kind)&&confidence==='connection_alias_only'}
}
export function sameWorldHint(a:WorldHint,b:WorldHint):'same_alias'|'different_alias'|'unknown'{
 if(!a.known||!b.known)return 'unknown'
 return a.workspace===b.workspace&&a.id===b.id&&a.kind===b.kind?'same_alias':'different_alias'
}
export const worldHintLabel=(h:WorldHint)=>!h.known?'世界来源未记录 / 未确认':h.kind==='multiplayer_alias'?'多人连接别名（非世界证明）':'本地存档别名（非世界证明）'
function eventMaterials(scene:Scene,e:ChronicleEvent,segment:number):Fact[]{
 const d=e.data,result:Fact[]=[]
 const seen=new Set<string>()
 function add(m:Material|null,source:string,point:Point|null= factPoint(e),baseline=false){
  if(!m||result.length>=128)return
  const k=m.key+'|'+source+'|'+(point?point.x+','+point.y+','+point.z:'?')
  if(seen.has(k))return;seen.add(k)
  result.push({sceneId:scene.id,session:scene.session,seq:e.seq,t:e.session_ms,segment,material:m,source,point,baseline})
 }
 const slot=slotFacts(e)
 for(const row of slot.rows)add(material(row.item.id,row.item.meta,row.item.name,row.item.unit),
  (isStorage(e)?'储物缓存':'设备')+' · '+(({input:'输入',output:'输出',storage:'储物',circuit:'电路'} as Record<string,string>)[row.role]||row.role)+'快照'+(row.delta>0?'增':'减'))
 if(e.type==='machine_slot_baseline_observed'||e.type==='container_slot_baseline_observed'||e.type==='container_interaction_observed'){
  const snapshots=[...(Array.isArray(d.slots)?d.slots:[]),...(Array.isArray(d.fluid_slots)?d.fluid_slots:[]),...(Array.isArray(d.initial_drawers)?d.initial_drawers:[])]
  for(const snapshot of snapshots){const st=obj(obj(snapshot)?.stack);if(st)add(material(st.fluid||st.item,st.meta,st.display_name,st.fluid?'mB':'item'),isStorage(e)?'储物初始占用':'设备初始占用',factPoint(e),true)}
 }
 if(e.type==='inventory_delta_observed'){
  const inv=eventInventoryFact(e),delta=netDelta(e)
  if(inv&&delta!==null&&delta!==0)add(material(inv.id,inv.meta,inv.name,inv.unit),'物品栏'+(delta>0?'观察增':'观察减'),factPoint(e,true))
 }
 if(e.type==='inventory_first_observed'){
  const inv=eventInventoryFact(e);if(inv)add(material(inv.id,inv.meta,inv.name,inv.unit),'物品栏首次可见',factPoint(e,true),true)
 }
 if(e.type==='block_removal_observed'||e.type==='block_break_observed')add(material(d.before_block||d.block,d.before_meta??d.meta,d.before_name||d.display_name),'目标方块拆除观察')
 if(placement(e.type))add(material(d.after_block||d.block,d.after_meta??d.meta,d.after_name||d.display_name),'目标方块放置观察')
 if(e.type==='range_mining_observed'&&Array.isArray(d.neighbor_changes)){
  for(const value of d.neighbor_changes){const n=obj(value);if(n)add(material(n.before_block,n.before_meta,n.before_name),'邻块变化（未确认归因）',knownPoint(n,true))}
 }
 if(e.type==='ore_discovery_observed')add(material(d.block,d.meta,d.display_name||d.ore_name),'矿石目标观察')
 if(craft(e.type)){
  const out=obj(d.output)||d
  add(material(out.item,out.meta,out.display_name||d.display_name),'合成观察（数量不可累加）',factPoint(e,true))
  // Only use an explicitly visible input grid; configured recipe/reward definitions
  // or predicted outputs aren't actual receipt/processing evidence.
  if(Array.isArray(d.input_grid_before))for(const value of d.input_grid_before){const grid=obj(value);if(grid)add(material(grid.item,grid.meta,grid.display_name),'合成格快照',factPoint(e,true),true)}
 }
 return result
}
const emptyCounts=():Record<Phase,number>=>({gather:0,process:0,build:0,commission:0,context:0})
const betterName=(a:Material,b:Material)=>a.label===a.id&&b.label!==b.id?b:a
export function buildEvidenceIndex(scenes:Scene[]):EvidenceIndex{
 const byScene=new Map<string,Fact[]>(),hints=new Map<string,PhaseHint>(),all=new Map<string,Fact[]>()
 const byId=new Map(scenes.map(s=>[s.id,s]))
 const inventoryNets=new Map<string,Map<string,NetObservation>>()
 const materialKeys=new Map<string,{material:Material;session:string;scenes:Set<string>}>()
 const groups=new Map<string,ChronicleEvent[]>(),segments=new Map<string,number>()
 for(const scene of scenes)for(const event of scene.events){const list=groups.get(event.session);if(list)list.push(event);else groups.set(event.session,[event])}
 for(const events of groups.values()){
  events.sort((a,b)=>a.seq-b.seq);let segment=0,lastDim:unknown=undefined,lastFile:unknown=undefined,lastTime=-1,lastReplay=-1
  for(const e of events){
   const dim=e.data.block_dim??e.position?.dim,file=e.replay?.recording===true?e.replay?.replay_file:null
   const replayMs=num(e.replay?.replay_ms)
   if(e.type==='session_start'||e.type==='inventory_baseline_rebased'||['movement_discontinuity_observed','player_death_observed','player_respawn_observed'].includes(e.type)||
      e.type==='route_sample'&&(e.data.new_segment===true||e.data.gap==='discontinuity_or_fast_travel')||
      lastDim!==undefined&&dim!==undefined&&lastDim!==dim||
      lastFile!==undefined&&file!==lastFile||e.session_ms<lastTime||replayMs!==null&&replayMs<lastReplay)segment++
   segments.set(JSON.stringify([e.session,e.seq]),segment)
   if(dim!==undefined)lastDim=dim;lastFile=file;lastTime=e.session_ms;lastReplay=replayMs??-1
  }
 }
 const buildTargets=new Map<string,{scene:Scene;event:ChronicleEvent;point:Point}>()
 const commissionTargets:Array<{scene:Scene;event:ChronicleEvent;point:Point}>=[]
 let truncated=false,factCount=0
 for(const scene of scenes){
  hints.set(scene.id,phaseHint(scene))
  const facts:Fact[]=[]
  for(const e of scene.events){
   const segment=segments.get(JSON.stringify([e.session,e.seq]))??0
   if(e.type==='inventory_delta_observed'){
    const inv=eventInventoryFact(e),delta=netDelta(e)
    if(inv&&delta!==null){const mat=material(inv.id,inv.meta,inv.name,inv.unit);if(mat&&(mat.meta!==null||mat.unit==='mB')){
      const key=JSON.stringify([scene.session,mat.key]),scope=str(e.data.inventory_scope)||'legacy_unspecified'
      const scopes=inventoryNets.get(key)||new Map<string,NetObservation>(),row=scopes.get(scope)||{scope,amount:0,increase:0,decrease:0,samples:0}
      row.amount+=delta;row.increase+=Math.max(0,delta);row.decrease+=Math.max(0,-delta);row.samples++;scopes.set(scope,row);inventoryNets.set(key,scopes)
    }}
   }
   if(placement(e.type)){
    const point=factPoint(e);if(point?.kind==='target'&&buildTargets.size<MAX_FACTS)buildTargets.set(JSON.stringify([scene.session,segment,point.dim,point.x,point.y,point.z]),{scene,event:e,point})
   }
   if(commissioning(e)){
    const point=factPoint(e);if(point?.kind==='target'&&commissionTargets.length<MAX_FACTS)commissionTargets.push({scene,event:e,point})
   }
   for(const fact of eventMaterials(scene,e,segment)){
    if(facts.length>=MAX_PER_SCENE||factCount>=MAX_FACTS){truncated=true;continue}
    // Unknown meta is retained as a candidate hint, not a cross-scene exact item link.
    facts.push(fact);factCount++
    const key=JSON.stringify([fact.session,fact.material.key])
    const materialGroup=materialKeys.get(key)
    if(materialGroup){materialGroup.scenes.add(scene.id);materialGroup.material=betterName(materialGroup.material,fact.material)}
    else materialKeys.set(key,{session:scene.session,material:fact.material,scenes:new Set([scene.id])})
    if(fact.material.meta===null&&fact.material.unit==='item')continue
    const stream=all.get(key);if(stream)stream.push(fact);else all.set(key,[fact])
   }
  }
  byScene.set(scene.id,facts)
 }
 const linkMap=new Map<string,EvidenceLink>(),degree=new Map<string,number>()
 function save(link:EvidenceLink){
  const old=linkMap.get(link.id)
  if(old){
   if((old.spatial==='observation_only'&&link.spatial!=='observation_only')||(old.spatial===link.spatial&&link.gapMs<old.gapMs))linkMap.set(link.id,link)
   return
  }
  if((degree.get(link.a)||0)>=MAX_LINKS_PER_SCENE||(degree.get(link.b)||0)>=MAX_LINKS_PER_SCENE){truncated=true;return}
  linkMap.set(link.id,link);degree.set(link.a,(degree.get(link.a)||0)+1);degree.set(link.b,(degree.get(link.b)||0)+1)
 }
 // Match actual observations by exact identity, same session/dimension, short
 // time window and nearby observed positions; never assert physical logistics.
 for(const stream of all.values()){
  stream.sort((a,b)=>a.t-b.t||a.seq-b.seq)
  let lo=0
  for(let hi=0;hi<stream.length;hi++){
   const b=stream[hi]
   while(lo<hi&&stream[lo].t<b.t-20000)lo++
   // Bounded recent samples: on dense windows favor close observations, never fake a missing relation.
   if(hi-lo>64)truncated=true
   if(!b.point)continue
   for(let i=hi-1;i>=Math.max(lo,hi-64);i--){
    const a=stream[i]
    if(a.sceneId===b.sceneId||a.segment!==b.segment||!a.point||a.point.dim!==b.point.dim)continue
    const dist=distance(a.point,b.point);if(dist>12)continue
    const spatial=a.point.kind==='target'&&b.point.kind==='target'?'target_to_target':'observation_only'
    const id=JSON.stringify([...[a.sceneId,b.sceneId].sort(),a.material.key])
    save({id,session:b.session,a:a.sceneId,b:b.sceneId,aSeq:a.seq,bSeq:b.seq,material:betterName(a.material,b.material),gapMs:b.t-a.t,distance:Math.round(dist*10)/10,spatial,aSource:a.source,bSource:b.source})
   }
  }
 }
 // Verified identical target coordinates can relate construction and later
 // controller/diagnostic observations without declaring formed/commissioned.
 for(const b of commissionTargets){
  const segment=segments.get(JSON.stringify([b.scene.session,b.event.seq]))??0
  const a=buildTargets.get(JSON.stringify([b.scene.session,segment,b.point.dim,b.point.x,b.point.y,b.point.z]))
  if(!a||a.scene.id===b.scene.id||a.event.session_ms>b.event.session_ms||b.event.session_ms-a.event.session_ms>1800000)continue
  save({id:JSON.stringify([a.scene.id,b.scene.id,'same_target']),session:b.scene.session,a:a.scene.id,b:b.scene.id,aSeq:a.event.seq,bSeq:b.event.seq,material:null,gapMs:b.event.session_ms-a.event.session_ms,distance:0,spatial:'same_target',aSource:'目标方块放置',bSource:'同坐标控制器状态'})
 }
 const links=[...linkMap.values()],linkMaterialKeys=new Set(links.filter(l=>l.material).map(l=>JSON.stringify([l.session,l.material!.key]))),targetPartners=new Map<string,Set<string>>()
 for(const link of links)if(link.spatial==='same_target'){
  const set=targetPartners.get(link.a)||new Set<string>();set.add(link.b);targetPartners.set(link.a,set)
 }
 const choices=new Map<string,Candidate[]>()
 function candidate(session:string,title:string,ids:Set<string>,m:Material|null,reason:string){
  const phaseCounts=emptyCounts(),allIds=[...ids].filter(id=>byId.has(id))
  const main=allIds.filter(id=>hints.get(id)!.phase!=='context'),context=allIds.filter(id=>hints.get(id)!.phase==='context')
  // Prioritize real cache/inventory deltas, then visible baselines. A huge number
  // of idle open-window snapshots should not swamp the four chapter phases.
  const contextScore=(id:string)=>{const facts=byScene.get(id)||[];return facts.some(f=>!f.baseline&&(!m||f.material.key===m.key))?1:0}
  context.sort((a,b)=>contextScore(b)-contextScore(a)||byId.get(a)!.startMs-byId.get(b)!.startMs)
  const sceneIds=[...main,...context.slice(0,28)].sort((a,b)=>byId.get(a)!.startMs-byId.get(b)!.startMs)
  if(context.length>28){reason+=' 已优先选取 28 项相关上下文；另 '+(context.length-28)+' 项可手动归档。';truncated=true}
  const inventoryNet=m?[...(inventoryNets.get(JSON.stringify([session,m.key]))?.values()||[])]:[]
  for(const id of sceneIds)phaseCounts[hints.get(id)!.phase]++
  if(!PHASES.slice(0,4).some(p=>phaseCounts[p])){
   if(!m)return
   const substantive=allIds.filter(id=>(byScene.get(id)||[]).some(f=>f.material.key===m.key&&!f.baseline))
   const observed=substantive.flatMap(id=>(byScene.get(id)||[]).filter(f=>f.material.key===m.key&&!f.baseline))
   const hasStorage=observed.some(f=>f.source.startsWith('储物缓存')),hasInventory=observed.some(f=>f.source.startsWith('物品栏'))
   const hasNearLink=linkMaterialKeys.has(JSON.stringify([session,m.key]))
   if(substantive.length<2||!(hasNearLink||hasStorage&&hasInventory))return
   title=m.label+' · 物流线索候选'
   reason='同一会话的物料缓存/物品栏观察；尚无可靠加工或施工阶段，不是已验证运输路径。 '+reason
  }
  const c:Candidate={inventoryNet,id:JSON.stringify([session,m?.key||title,sceneIds[0]]),session,title,material:m,sceneIds,phaseCounts,reason}
  const list=choices.get(session);if(list)list.push(c);else choices.set(session,[c])
 }
 for(const group of materialKeys.values()){
  // Never use unknown-variant identity as an exact cross-scene match.
  if(group.material.meta===null&&group.material.unit==='item'&&group.scenes.size>1)continue
  const ids=new Set(group.scenes)
  for(const id of group.scenes)for(const partner of targetPartners.get(id)||[])ids.add(partner)
  candidate(group.session,group.material.label+' · 章节候选',ids,group.material,'同一会话中的相同物料观察。阶段为建议，不证明配方或运输路径。')
 }
 // Material-free but meaningful construction/commission events remain discoverable.
 for(const s of scenes){
  const phase=hints.get(s.id)!.phase
  if((phase==='build'||phase==='commission'||phase==='gather'||phase==='process')&&!byScene.get(s.id)?.length){
   candidate(s.session,s.title,new Set([s.id,...(targetPartners.get(s.id)||[])]),null,hints.get(s.id)!.reason)
  }
 }
 const candidates:Candidate[]=[]
 for(const list of choices.values()){
  const score=(c:Candidate)=>PHASES.slice(0,4).filter(p=>c.phaseCounts[p]>0).length*10000+Math.min(1000,c.sceneIds.length)*10+Math.min(10,c.phaseCounts.context)
  list.sort((a,b)=>score(b)-score(a)||a.title.localeCompare(b.title,'zh-CN'))
  if(list.length>MAX_CANDIDATES_PER_SESSION)truncated=true
  const unique=new Set<string>()
  for(const c of list){
   const signature=(c.material?.key||'target')+'|'+c.sceneIds.join('|')
   if(unique.has(signature))continue
   unique.add(signature);candidates.push(c)
   if(unique.size>=MAX_CANDIDATES_PER_SESSION)break
  }
 }
 return {byScene,hints,links,candidates,truncated}
}
export function linkDescription(link:EvidenceLink){
 if(link.spatial==='same_target')return '同会话、同一实际目标坐标；施工与其后状态观察相关，非完工或投产证明。'
 return (link.spatial==='target_to_target'?'相同物料 · 已验证目标相距 ':'相同物料 · 含玩家观察位置，相距 ')+link.distance+' 格 · 间隔 '+(link.gapMs/1000).toFixed(1)+' 秒；仅观察关联，非实际物流。'
}
