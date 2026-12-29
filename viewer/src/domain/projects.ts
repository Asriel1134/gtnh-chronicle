import type { Scene } from './deriveScenes'
import type { Session } from './archive'
import { formatDate,formatMs } from './archive'
import { PHASES,PHASE_LABELS,worldHint,worldHintLabel,sameWorldHint,linkDescription,type Phase,type Candidate,type EvidenceIndex } from './chapterEvidence'
export type PhaseChoice=Phase|'auto'
export type Assignment={phase:PhaseChoice;included:boolean}
export type Project={id:string;name:string;confirmedSessions:string[];assignments:Record<string,Assignment>;manualPhaseDone:Partial<Record<Phase,boolean>>;materialKeys:string[]}
export type ProjectState={v:1;projects:Project[]}
const KEY='gtnh-chronicle-projects-v1'
const safeRecord=<T>():Record<string,T>=>Object.create(null) as Record<string,T>
const obj=(v:unknown):v is Record<string,unknown>=>Boolean(v&&typeof v==='object'&&!Array.isArray(v))
const validString=(v:unknown,len=420)=>typeof v==='string'&&!!v.trim()&&v.length<=len
const validPhase=(v:unknown):v is PhaseChoice=>v==='auto'||PHASES.includes(v as Phase)
export function emptyProjects():ProjectState{return {v:1,projects:[]}}
export function validateProjects(value:unknown):ProjectState{
 if(!obj(value)||value.v!==1||!Array.isArray(value.projects))return emptyProjects()
 const result:Project[]=[];const ids=new Set<string>()
 for(const p of value.projects.slice(0,1000)){
  if(!obj(p)||!validString(p.id,120)||ids.has(p.id as string)||!validString(p.name,100)||!Array.isArray(p.confirmedSessions)||!obj(p.assignments))continue
  const confirmedSessions=[...new Set(p.confirmedSessions.filter(v=>validString(v,200)) as string[])].slice(0,10000)
  const assignments=safeRecord<Assignment>()
  for(const [k,v] of Object.entries(p.assignments).slice(0,200000))if(validString(k,420)&&obj(v)&&validPhase(v.phase)&&typeof v.included==='boolean')assignments[k]={phase:v.phase,included:v.included}
  const manualPhaseDone:Partial<Record<Phase,boolean>>={}
  if(obj(p.manualPhaseDone))for(const phase of PHASES)if(p.manualPhaseDone[phase]===true)manualPhaseDone[phase]=true
  const materialKeys=Array.isArray(p.materialKeys)?[...new Set(p.materialKeys.filter(v=>validString(v,600)) as string[])].slice(0,100):[]
  const id=p.id as string;ids.add(id)
  result.push({id,name:(p.name as string).trim(),confirmedSessions,assignments,manualPhaseDone,materialKeys})
 }
 return {v:1,projects:result}
}
export function loadProjects():ProjectState{try{return validateProjects(JSON.parse(localStorage.getItem(KEY)||'null'))}catch{return emptyProjects()}}
export function saveProjects(state:ProjectState){try{localStorage.setItem(KEY,JSON.stringify(state));return true}catch{return false}}
export function createProject(id:string,name:string,session:string,candidate?:Candidate):Project {
 const assignments=safeRecord<Assignment>()
 if(candidate&&candidate.session===session)for(const sceneId of candidate.sceneIds)assignments[sceneId]={phase:'auto',included:true}
 return {id,name:name.trim().slice(0,100)||'未命名项目',confirmedSessions:[session],assignments,manualPhaseDone:{},materialKeys:candidate?.session===session&&candidate.material?[candidate.material.key]:[]}
}
export function confirmSession(project:Project,session:string,confirmed:boolean):Project{
 if(!confirmed||project.confirmedSessions.includes(session)||!validString(session,200))return project
 return {...project,confirmedSessions:[...project.confirmedSessions,session]}
}
export function removeSession(project:Project,session:string,sceneMap:Map<string,Scene>):Project {
 // Remove this scope and any known assignment; orphan IDs cannot be shown/exported
 // without a confirmed session. Keep other-session assignments intact.
 const assignments=safeRecord<Assignment>()
 for(const [id,a] of Object.entries(project.assignments)){
  const s=sceneMap.get(id)
  if(s?.session!==session)assignments[id]=a
 }
 return {...project,confirmedSessions:project.confirmedSessions.filter(s=>s!==session),assignments}
}
export function assignScene(project:Project,scene:Scene,phase:PhaseChoice='auto',included=true):Project{
 if(!project.confirmedSessions.includes(scene.session)||!validPhase(phase))return project
 return {...project,assignments:{...project.assignments,[scene.id]:{phase,included}}}
}
export function assignedRows(project:Project,scenes:Scene[],index:EvidenceIndex){
 const allowed=new Set(project.confirmedSessions)
 return scenes.flatMap(scene=>{
  const a=project.assignments[scene.id]
  if(!a?.included||!allowed.has(scene.session))return []
  const hint=index.hints.get(scene.id)
  return [{scene,phase:a.phase==='auto'?hint?.phase||'context':a.phase,automatic:a.phase==='auto',reason:a.phase==='auto'?hint?.reason||'无明确阶段线索':'手动阶段校正'}]
 }).sort((a,b)=>a.scene.events[0].utc_ms-b.scene.events[0].utc_ms)
}
export function phaseProgress(project:Project,scenes:Scene[],index:EvidenceIndex){
 const rows=assignedRows(project,scenes,index)
 return PHASES.map(phase=>({phase,rows:rows.filter(r=>r.phase===phase),userConfirmed:project.manualPhaseDone[phase]===true}))
}
export function proposedScenes(project:Project,scenes:Scene[],index:EvidenceIndex){
 const allowed=new Set(project.confirmedSessions),keys=new Set(project.materialKeys),sceneMap=new Map(scenes.map(s=>[s.id,s]))
 // Use known item identity only; no cross-session auto-assignment, even for a
 // matching local world alias. The project must already explicitly include each session.
 for(const row of assignedRows(project,scenes,index))for(const fact of index.byScene.get(row.scene.id)||[]){
  if(fact.material.meta!==null||fact.material.unit==='mB')keys.add(fact.material.key)
 }
 const proposed=new Map<string,{scene:Scene;reason:string}>()
 for(const candidate of index.candidates){
  if(!allowed.has(candidate.session)||!candidate.material||!keys.has(candidate.material.key))continue
  if(candidate.material.unit==='item'&&candidate.material.meta===null)continue
  for(const id of candidate.sceneIds){
   // An explicit exclusion is an assignment entry too; never propose it again.
   const s=sceneMap.get(id)
   if(!s||!allowed.has(s.session)||Object.prototype.hasOwnProperty.call(project.assignments,id))continue
   proposed.set(id,{scene:s,reason:'已确认会话内同物料线索：'+candidate.material.label})
  }
 }
 return [...proposed.values()].sort((a,b)=>a.scene.events[0].utc_ms-b.scene.events[0].utc_ms)
}
export function scopeRelation(project:Project,session:Session,sessions:Session[]):'same_alias'|'different_alias'|'unknown'{
 const map=new Map(sessions.map(s=>[s.id,s]))
 const relation=project.confirmedSessions.map(id=>sameWorldHint(worldHint(map.get(id)),worldHint(session)))
 return relation.includes('different_alias')?'different_alias':relation.includes('same_alias')?'same_alias':'unknown'
}
export function exportProjectMarkdown(project:Project,scenes:Scene[],index:EvidenceIndex,sessions:Session[],demo=false){
 const rows=assignedRows(project,scenes,index),ids=new Set(rows.map(r=>r.scene.id)),sessionMap=new Map(sessions.map(s=>[s.id,s]))
 const lines=['# '+project.name+' · 章节进度',demo?'**合成演示数据**':'', '项目包含的会话由使用者手动确认。连接/存档别名仅为线索。以下为观察证据及手动阶段标记，不证明完成产量、物流路径、服务端行为或整个工程。','','## 已确认会话']
 for(const id of project.confirmedSessions){const s=sessionMap.get(id);lines.push('- '+(s?formatDate(s.start)+' · '+worldHintLabel(worldHint(s)):'未导入本次档案')+' · '+id)}
 for(const phase of PHASES){
  const matching=rows.filter(r=>r.phase===phase)
  lines.push('','## '+PHASE_LABELS[phase]+' · '+matching.length+' 个观察片段'+(project.manualPhaseDone[phase]?'（使用者标记完成）':'（未标记完成）'))
  for(const r of matching){
   const s=r.scene
   lines.push('- '+s.title+' ['+(r.automatic?'自动阶段线索':'手动归类')+' / '+(s.evidence==='correlated'?'关联推断':'客户端观察')+']：'+s.summary,
    '  - 会话 '+s.session+' · '+(s.replayFile?s.replayFile+' / 回放钟 '+formatMs(s.replayIn,true)+' → '+formatMs(s.replayOut,true):'未关联回放 / 会话钟 '+formatMs(s.startMs,true)+' → '+formatMs(s.endMs,true))+' · 源事件 #'+s.events.map(e=>e.seq).join(', #'))
  }
 }
 lines.push('','## 相关观察线索（非物流路径）')
 const linked=index.links.filter(l=>ids.has(l.a)&&ids.has(l.b))
 for(const l of linked)lines.push('- '+(l.material?.label||'同目标状态')+' · '+l.a+' #'+l.aSeq+' 与 '+l.b+' #'+l.bSeq+'：'+linkDescription(l))
 return lines.join('\n')
}
function csvCell(v:unknown){let text=v==null?'':String(v);if(typeof v!=='number'&&/^[\s\uFEFF]*[=+\-@\t\r\n]/.test(text))text="'"+text;return '"'+text.replaceAll('"','""')+'"'}
export function exportProjectCsv(project:Project,scenes:Scene[],index:EvidenceIndex,sessions:Session[]){
 const rows=assignedRows(project,scenes,index),map=new Map(sessions.map(s=>[s.id,s]))
 const headers=['project','phase','phase_source','phase_user_confirmed','session','world_scope_label','scene','title','evidence','summary','replay_file','replay_in_ms','replay_out_ms','session_start_ms','session_end_ms','source_event_seq','scope_manual_confirmed']
 return '\uFEFF'+[headers,...rows.map(({scene:s,phase,automatic})=>[project.name,phase,automatic?'suggested':'manual',project.manualPhaseDone[phase]===true?'yes':'no',s.session,worldHintLabel(worldHint(map.get(s.session))),s.id,s.title,s.evidence,s.summary,s.replayFile,s.replayIn,s.replayOut,s.startMs,s.endMs,s.events.map(e=>e.seq).join(' '),'yes'])].map(r=>r.map(csvCell).join(',')).join('\r\n')
}
