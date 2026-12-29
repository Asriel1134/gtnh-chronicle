import { useMemo,useState } from 'react'
import { ArrowLeft,BookOpen,Check,ChevronRight,Download,FolderPlus,Plus,Trash2 } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { Badge } from '@/components/ui/badge'
import { Label } from '@/components/ui/label'
import { Dialog,DialogContent,DialogDescription,DialogFooter,DialogHeader,DialogTitle } from '@/components/ui/dialog'
import { Select,SelectContent,SelectItem,SelectTrigger,SelectValue } from '@/components/ui/select'
import type { Scene } from '@/domain/deriveScenes'
import { scopeName,signedText } from '@/domain/sceneEvidence'
import { formatDate,formatMs,download,type Session } from '@/domain/archive'
import { PHASES,PHASE_LABELS,worldHint,worldHintLabel,linkDescription,type Candidate,type EvidenceIndex,type Phase } from '@/domain/chapterEvidence'
import { assignScene,confirmSession,createProject,exportProjectCsv,exportProjectMarkdown,phaseProgress,proposedScenes,removeSession,scopeRelation,type Project,type ProjectState,type PhaseChoice } from '@/domain/projects'

type Props={scenes:Scene[];matched:Scene[];sessions:Session[];index:EvidenceIndex;state:ProjectState;onChange:(s:ProjectState)=>void;onPick:(id:string)=>void;demo:boolean}
const choices=[{value:'auto',label:'自动线索'},...PHASES.map(phase=>({value:phase,label:PHASE_LABELS[phase]}))]
const sessionLabel=(s:Session)=>formatDate(s.start)+' · '+worldHintLabel(worldHint(s))
const newId=()=>typeof crypto!=='undefined'&&typeof crypto.randomUUID==='function'?crypto.randomUUID():Date.now().toString(36)+'-'+Math.random().toString(36).slice(2)
const dateStamp=()=>new Date().toISOString().slice(0,10)
function PhasePicker({value,onChange,label}:{value:PhaseChoice;onChange:(phase:PhaseChoice)=>void;label:string}){
 return <Select value={value} items={choices} onValueChange={v=>{if(v!==null)onChange(v as PhaseChoice)}}><SelectTrigger size="sm" aria-label={label}><SelectValue/></SelectTrigger><SelectContent>{choices.map(o=><SelectItem key={o.value} value={o.value}>{o.label}</SelectItem>)}</SelectContent></Select>
}
function Counts({candidate}:{candidate:Candidate}){
 return <div className="project-counts">{PHASES.map(phase=><span key={phase} className={candidate.phaseCounts[phase]?'phase-present':'phase-absent'}>{PHASE_LABELS[phase]} <b>{candidate.phaseCounts[phase]}</b></span>)}</div>
}
export function ProjectsView({scenes,matched,sessions,index,state,onChange,onPick,demo}:Props){
 const [mode,setMode]=useState<'suggestions'|'projects'>(state.projects.length?'projects':'suggestions')
 const [activeId,setActiveId]=useState(state.projects[0]?.id||'')
 const [candidate,setCandidate]=useState<Candidate|null>(null)
 const [dialog,setDialog]=useState<'create'|'scope'|'remove'|'rename'|null>(null)
 const [name,setName]=useState(''),[sessionId,setSessionId]=useState(''),[verified,setVerified]=useState(false)
 const [candidatePage,setCandidatePage]=useState(0),[manualId,setManualId]=useState('')
 const [proposalPage,setProposalPage]=useState(0)
 const project=state.projects.find(p=>p.id===activeId)||state.projects[0]||null
 const sceneMap=useMemo(()=>new Map(scenes.map(s=>[s.id,s])),[scenes])
 const ss=useMemo(()=>new Map(sessions.map(s=>[s.id,s])),[sessions])
 const matchedIds=useMemo(()=>new Set(matched.map(s=>s.id)),[matched])
 const candidates=useMemo(()=>index.candidates.filter(c=>c.sceneIds.some(id=>matchedIds.has(id))),[index,matchedIds])
 const candidatePages=Math.max(1,Math.ceil(candidates.length/12))
 const visibleCandidates=candidates.slice(Math.min(candidatePage,candidatePages-1)*12,Math.min(candidatePage,candidatePages-1)*12+12)
 const confirmed=project?new Set(project.confirmedSessions):new Set<string>()
 const progress=useMemo(()=>project?phaseProgress(project,scenes,index):[],[project,scenes,index])
 const proposals=useMemo(()=>project?proposedScenes(project,scenes,index):[],[project,scenes,index])
 const proposalPages=Math.max(1,Math.ceil(proposals.length/12)),proposalStart=Math.min(proposalPage,proposalPages-1)*12
 const manual=project?matched.filter(s=>confirmed.has(s.session)&&!project.assignments[s.id]?.included&&s.kind!=='session'):[]
 const manualItems=manual.slice(0,80).map(s=>({value:s.id,label:s.title+' · '+formatMs(s.startMs)}))
 const manualSelected=manualItems.some(i=>i.value===manualId)?manualId:manualItems[0]?.value||''
 const otherSessions=sessions.filter(s=>!confirmed.has(s.id))
 const pendingSession=ss.get(sessionId)
 const currentSessionList=dialog==='scope'?otherSessions:sessions
 const projectItems=state.projects.map(p=>({value:p.id,label:p.name}))
 function replace(p:Project){onChange({v:1,projects:state.projects.map(old=>old.id===p.id?p:old)})}
 function beginCreate(c:Candidate|null){
  setCandidate(c);setName(c?.title.replace(/ · 章节候选$/,'')||'');setSessionId(c?.session||sessions.at(-1)?.id||'');setDialog('create')
 }
 function create(){
  if(!name.trim()||!ss.has(sessionId))return
  const p=createProject(newId(),name,sessionId,candidate??undefined)
  onChange({v:1,projects:[...state.projects,p]});setActiveId(p.id);setMode('projects');setDialog(null);setCandidate(null)
 }
 function beginScope(){setSessionId(otherSessions[0]?.id||'');setVerified(false);setDialog('scope')}
 function beginRemove(id:string){setSessionId(id);setDialog('remove')}
 function exportProject(kind:'md'|'csv'){
  if(!project)return
  const body=kind==='md'?exportProjectMarkdown(project,scenes,index,sessions,demo):exportProjectCsv(project,scenes,index,sessions)
  download('Chronicle-'+(demo?'DEMO-':'')+'chapters-'+dateStamp()+'.'+kind,body,kind==='md'?'text/markdown;charset=utf-8':'text/csv;charset=utf-8')
 }
 function adoptScene(id:string){
  const s=sceneMap.get(id)
  if(project&&s)replace(assignScene(project,s,project.assignments[id]?.phase||'auto',true))
 }
 function applyProposals(){
  if(!project)return
  let next=project
  for(const proposal of proposals.slice(proposalStart,proposalStart+12))next=assignScene(next,proposal.scene)
  replace(next)
 }
 const assignmentIds=new Set(progress.flatMap(x=>x.rows.map(r=>r.scene.id)))
 const projectLinks=index.links.filter(l=>assignmentIds.has(l.a)&&assignmentIds.has(l.b))
 return <section className="projects-workspace" aria-label="项目章节工作区">
   <div className="project-topbar">
    <div className="float-panel"><Button size="sm" variant={mode==='suggestions'?'secondary':'ghost'} aria-pressed={mode==='suggestions'} onClick={()=>setMode('suggestions')}><BookOpen/>自动章节建议</Button><Button size="sm" variant={mode==='projects'?'secondary':'ghost'} aria-pressed={mode==='projects'} onClick={()=>setMode('projects')}><FolderPlus/>我的项目 <span className="tabular-nums">{state.projects.length}</span></Button></div>
    <Button size="sm" onClick={()=>beginCreate(null)}><Plus/>新建项目</Button>
   </div>
   {mode==='suggestions'?<>
    <div className="project-lede"><h2>候选发展章节</h2><p>按单一会话的可见材料与操作线索自动归纳。采纳前请核对证据；此处不自动跨会话、跨世界归并。</p></div>
    {!visibleCandidates.length?<p className="text-sm text-muted-foreground py-8">没有符合筛选条件的章节线索。可返回时间轴或直接新建项目。</p>:<div className="project-list divide-y divide-border border-y">
      {visibleCandidates.map(c=><div className="project-suggestion" key={c.id}>
        <div className="min-w-0 flex-1"><h3>{c.title}</h3><p>{ss.get(c.session)?formatDate(ss.get(c.session)!.start):c.session} · {c.sceneIds.length} 项</p><Counts candidate={c}/>{c.inventoryNet.length>0&&<p className="text-xs mt-2">本会话此物料独立库存观察净变化：{c.inventoryNet.map(n=>signedText(n.amount)+'［观察增 '+n.increase+' / 减 '+n.decrease+'］（'+scopeName(n.scope)+'）').join('、')}；不等于本章节产量。</p>}<details className="text-xs text-muted-foreground mt-2"><summary className="cursor-pointer">查看证据片段与阶段理由</summary><p className="mt-1">{c.reason}</p>{c.sceneIds.slice(0,30).map(id=>{const s=sceneMap.get(id);return s?<button className="chapter-evidence-link" key={id} onClick={()=>onPick(id)}><span>{PHASE_LABELS[index.hints.get(id)?.phase||'context']} · {s.title}</span><small>{formatMs(s.startMs)}</small><ChevronRight className="size-3"/></button>:null})}{c.sceneIds.length>30&&<p>此处前 30 项，全部证据可在项目和源记录中查看。</p>}</details></div>
        <Button size="sm" variant="outline" onClick={()=>beginCreate(c)}>采纳为项目<ChevronRight/></Button>
      </div>)}
    </div>}
    <div className="flex items-center justify-between py-3"><p className="text-xs text-muted-foreground">{candidates.length} 个候选{index.truncated?' · 自动线索有上限；原始证据没有删减。':''}</p><div className="flex gap-1 items-center"><Button size="sm" variant="ghost" disabled={candidatePage<=0} onClick={()=>setCandidatePage(p=>Math.max(0,p-1))}>上一组</Button><span className="text-xs tabular-nums">{Math.min(candidatePage,candidatePages-1)+1}/{candidatePages}</span><Button size="sm" variant="ghost" disabled={candidatePage>=candidatePages-1} onClick={()=>setCandidatePage(p=>Math.min(candidatePages-1,p+1))}>下一组</Button></div></div>
   </>:!project?<div className="project-lede"><h2>尚无项目</h2><p>手动建立一个项目，或从自动章节建议选择一个候选，之后可以人工确认并合并不同会话。</p><Button variant="outline" size="sm" className="mt-4" onClick={()=>setMode('suggestions')}><ArrowLeft/>查看章节建议</Button></div>:<>
     <div className="project-lede flex-wrap"><div className="min-w-0 flex-1"><div className="flex items-center gap-2 flex-wrap"><Select value={project.id} items={projectItems} onValueChange={v=>{if(v){setActiveId(v);setProposalPage(0);setManualId('')}}}><SelectTrigger aria-label="已确认项目" className="max-w-64"><SelectValue/></SelectTrigger><SelectContent>{projectItems.map(p=><SelectItem key={p.value} value={p.value}>{p.label}</SelectItem>)}</SelectContent></Select><Button variant="ghost" size="sm" onClick={()=>{setName(project.name);setDialog('rename')}}>重命名</Button></div><p>{project.confirmedSessions.length} 个使用者确认的会话 · {assignmentIds.size} 个已载入片段</p></div><div className="flex gap-1"><Button variant="outline" size="sm" onClick={()=>exportProject('md')}><Download/>章节 Markdown</Button><Button variant="outline" size="sm" onClick={()=>exportProject('csv')}><Download/>证据 CSV</Button></div></div>
     <div className="phase-strip" aria-label="阶段观察进度">{progress.filter(p=>p.phase!=='context').map(({phase,rows,userConfirmed},i)=><div className="phase-step" key={phase}><span className="text-[10px] font-mono text-muted-foreground">0{i+1}</span><strong>{PHASE_LABELS[phase]}</strong><small>{userConfirmed?'使用者标记完成':rows.length?rows.length+' 项观察':'暂无观察'}</small></div>)}</div>
     <p className="text-xs text-muted-foreground mt-2">这是阶段证据覆盖，不是产量、工程完成百分比或解锁判定。</p>
     <section className="project-section">
      <div className="project-section-header"><h3>已确认会话范围</h3><Button size="sm" variant="outline" onClick={beginScope} disabled={!otherSessions.length}><Plus/>人工确认加入会话</Button></div>
      <div className="divide-y border-y">{project.confirmedSessions.map(id=>{const s=ss.get(id);return <div key={id} className="flex items-center justify-between gap-2 py-2.5 text-xs"><div><span className="font-medium">{s?formatDate(s.start):'未导入会话'}</span><div className="text-muted-foreground">{s?worldHintLabel(worldHint(s)):id}</div></div><Button variant="ghost" size="icon-xs" title="移除会话范围" aria-label="移除会话范围" onClick={()=>beginRemove(id)} disabled={project.confirmedSessions.length<=1}><Trash2/></Button></div>})}</div>
      <p className="text-xs text-muted-foreground mt-2">同一连接别名可能经历服务器重置，不保证世界相同。旧版没有世界标识的会话也需要人工确认。</p>
     </section>
     {!!proposals.length&&<section className="project-section"><div className="project-section-header"><h3>建议补充 · {proposals.length} 项</h3><Button size="sm" variant="outline" onClick={applyProposals}>采纳本组</Button></div><p className="text-xs text-muted-foreground mb-2">仅从上述人工确认范围内推荐；不会自动加入，已经排除的片段不会重新建议。</p>
      <div className="divide-y border-y">{proposals.slice(proposalStart,proposalStart+12).map(({scene,reason})=><div className="chapter-assignment" key={scene.id}><button className="chapter-title-button" onClick={()=>onPick(scene.id)}>{scene.title}<small>{reason}</small></button><Button variant="outline" size="xs" onClick={()=>adoptScene(scene.id)}><Plus/>归档</Button></div>)}</div>
      <div className="flex justify-end items-center gap-1 py-2"><Button size="xs" variant="ghost" onClick={()=>setProposalPage(p=>Math.max(0,p-1))} disabled={proposalPage<=0}>上一组</Button><span className="text-xs tabular-nums">{Math.min(proposalPage,proposalPages-1)+1}/{proposalPages}</span><Button size="xs" variant="ghost" onClick={()=>setProposalPage(p=>Math.min(proposalPages-1,p+1))} disabled={proposalPage>=proposalPages-1}>下一组</Button></div>
     </section>}
     <section className="project-section"><div className="project-section-header"><h3>手动归档证据</h3><span className="text-xs text-muted-foreground">{manual.length} 项符合当前筛选</span></div>
      <div className="flex flex-wrap items-center gap-2"><Select value={manualSelected} items={manualItems} onValueChange={v=>{if(v)setManualId(v)}} disabled={!manualItems.length}><SelectTrigger aria-label="待归档片段" className="max-w-sm min-w-56"><SelectValue placeholder="当前没有待归档片段"/></SelectTrigger><SelectContent>{manualItems.map(i=><SelectItem key={i.value} value={i.value}>{i.label}</SelectItem>)}</SelectContent></Select><Button variant="outline" size="sm" disabled={!manualSelected} onClick={()=>adoptScene(manualSelected)}>归入当前项目</Button></div>
      <p className="text-xs text-muted-foreground mt-2">使用上方搜索或会话筛选定位具体片段。可恢复已排除片段。{manual.length>80?'当前下拉显示前 80 项。':''}</p>
     </section>
     <section className="project-section">
      <div className="project-section-header"><h3>章节与证据</h3><span className="text-xs text-muted-foreground">可改阶段、排除或定位回放</span></div>
      {progress.map(({phase,rows,userConfirmed},i)=><div className="chapter-phase" key={phase}>
        <div className="phase-heading"><span className="font-mono text-xs text-muted-foreground">{i<4?'0'+(i+1):'—'}</span><h4>{PHASE_LABELS[phase]}</h4><span className="text-xs text-muted-foreground">{rows.length} 个片段</span>{phase!=='context'&&<Button variant={userConfirmed?'secondary':'ghost'} size="xs" className="ml-auto" aria-pressed={userConfirmed} onClick={()=>replace({...project,manualPhaseDone:{...project.manualPhaseDone,[phase]:!userConfirmed}})}>{userConfirmed?<><Check/>使用者标记完成</>:'手动标记完成'}</Button>}</div>
        {!rows.length?<p className="text-xs text-muted-foreground py-3">尚未归档此阶段的可见证据。</p>:<div className="divide-y border-y">
          {rows.map(r=><div className="chapter-assignment" key={r.scene.id}>
            <button className="chapter-title-button" onClick={()=>onPick(r.scene.id)}>{r.scene.title}<small>{formatMs(r.scene.replayIn??r.scene.startMs,true)} {r.scene.replayFile?'回放钟':'会话钟'} · {r.scene.events.length} 证据 · {r.automatic?'阶段线索':'人工校正'}</small></button>
            <PhasePicker value={project.assignments[r.scene.id]?.phase||'auto'} onChange={p=>replace(assignScene(project,r.scene,p,true))} label={'调整阶段：'+r.scene.title}/>
            <Button variant="ghost" size="icon-xs" aria-label={'排除片段：'+r.scene.title} title="排除片段（不删日志）" onClick={()=>replace(assignScene(project,r.scene,project.assignments[r.scene.id]?.phase||'auto',false))}><Trash2/></Button>
          </div>)}
        </div>}
      </div>)}
     </section>
     {!!projectLinks.length&&<section className="project-section"><div className="project-section-header"><h3>关联观察 · {projectLinks.length} 条</h3></div><div className="divide-y border-y">{projectLinks.slice(0,60).map(link=><div key={link.id} className="py-3"><p className="text-xs font-medium">{link.material?.label||'同目标结构状态'}</p><div className="flex flex-wrap items-center gap-1 text-sm"><button className="hover:underline cursor-pointer text-left" onClick={()=>onPick(link.a)}>{sceneMap.get(link.a)?.title}</button><span className="text-muted-foreground">↔</span><button className="hover:underline cursor-pointer text-left" onClick={()=>onPick(link.b)}>{sceneMap.get(link.b)?.title}</button></div><p className="text-xs text-muted-foreground">{linkDescription(link)} 源事件 #{link.aSeq} / #{link.bSeq}</p></div>)}</div>{projectLinks.length>60&&<p className="text-xs text-muted-foreground">此处前 60 条；导出章节保留全部已归纳关联。</p>}</section>}
   </>}
   <Dialog open={dialog!==null} onOpenChange={open=>{if(!open){setDialog(null);setCandidate(null)}}}>
    <DialogContent className="sm:max-w-lg max-h-[85dvh] overflow-y-auto">
      {dialog==='create'?<><DialogHeader><DialogTitle>确认新建项目</DialogTitle><DialogDescription>仅归档所选择的一个会话，其他会话需要另行人工确认。</DialogDescription></DialogHeader><div className="space-y-3"><div><Label htmlFor="new-project-name">项目名称</Label><Input id="new-project-name" value={name} maxLength={100} onChange={e=>setName(e.target.value)} placeholder="例如：蒸汽动力区"/></div>
        <div><Label>初始会话</Label>{candidate?<p className="text-sm mt-1">{pendingSession?sessionLabel(pendingSession):sessionId}</p>:<Select value={sessionId} items={currentSessionList.map(s=>({value:s.id,label:sessionLabel(s)}))} onValueChange={v=>{if(v)setSessionId(v)}}><SelectTrigger className="w-full mt-1" aria-label="初始会话"><SelectValue/></SelectTrigger><SelectContent>{currentSessionList.map(s=><SelectItem key={s.id} value={s.id}>{sessionLabel(s)}</SelectItem>)}</SelectContent></Select>}</div>
        {candidate&&<div><p className="text-xs text-muted-foreground">将采纳 {candidate.sceneIds.length} 个候选证据，自动阶段可逐项修正或排除。</p><Counts candidate={candidate}/></div>}</div><DialogFooter><Button variant="outline" onClick={()=>setDialog(null)}>取消</Button><Button disabled={!name.trim()||!ss.has(sessionId)} onClick={create}>确认建立项目</Button></DialogFooter></>:dialog==='scope'&&project?<><DialogHeader><DialogTitle>人工确认加入会话</DialogTitle><DialogDescription>世界别名只是连接/存档线索，不保证世界状态相同。请核对后再合并到同一项目。</DialogDescription></DialogHeader><Select value={sessionId} items={otherSessions.map(s=>({value:s.id,label:sessionLabel(s)}))} onValueChange={v=>{if(v){setSessionId(v);setVerified(false)}}}><SelectTrigger aria-label="待确认会话" className="w-full"><SelectValue/></SelectTrigger><SelectContent>{otherSessions.map(s=><SelectItem key={s.id} value={s.id}>{sessionLabel(s)}</SelectItem>)}</SelectContent></Select>
        {pendingSession&&<p className="text-sm">{({same_alias:'记录的别名线索相同（非同一世界证明）',different_alias:'别名线索不同，可能来自不同世界或玩家；请特别核对。',unknown:'世界来源未记录或无法比较；不会自动合并。'} as const)[scopeRelation(project,pendingSession,sessions)]}</p>}
        <label className="flex items-start gap-2 text-sm"><input type="checkbox" className="mt-0.5 size-4 accent-primary" checked={verified} onChange={e=>setVerified(e.target.checked)}/>我已人工核验，这些会话属于我要整理的同一项目。</label>
        <DialogFooter><Button variant="outline" onClick={()=>setDialog(null)}>取消</Button><Button disabled={!verified||!pendingSession} onClick={()=>{replace(confirmSession(project,sessionId,verified));setProposalPage(0);setDialog(null)}}>确认加入</Button></DialogFooter></>:dialog==='remove'&&project?<><DialogHeader><DialogTitle>移除项目会话范围？</DialogTitle><DialogDescription>该会话将不再参与项目章节，已载入的相关归档记录将从项目移除；不删除原始日志。</DialogDescription></DialogHeader><DialogFooter><Button variant="outline" onClick={()=>setDialog(null)}>取消</Button><Button onClick={()=>{replace(removeSession(project,sessionId,sceneMap));setDialog(null)}}>确认移除</Button></DialogFooter></>:dialog==='rename'&&project?<><DialogHeader><DialogTitle>重命名项目</DialogTitle></DialogHeader><Input value={name} onChange={e=>setName(e.target.value)} maxLength={100} aria-label="项目新名称"/><DialogFooter><Button variant="outline" onClick={()=>setDialog(null)}>取消</Button><Button disabled={!name.trim()} onClick={()=>{replace({...project,name:name.trim()});setDialog(null)}}>确认</Button></DialogFooter></>:null}
    </DialogContent>
   </Dialog>
 </section>
}
