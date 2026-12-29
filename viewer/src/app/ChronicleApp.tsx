import { useCallback, useDeferredValue, useEffect, useMemo, useRef, useState } from 'react'
import { Archive, Check, ChevronLeft, ChevronRight, FileJson, Film, FolderOpen, Maximize, Minus, Plus, Upload, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { Separator } from '@/components/ui/separator'
import { deriveScenes, type ChronicleEvent, type Scene } from '@/domain/deriveScenes'
import { download, eventId, exportShots, formatDate, formatMs, getSessions, loadAnnotations, mergeEvents, object, readLogs, replayBounds, saveAnnotations, validateAnnotations, type Annotation, type ImportIssue } from '@/domain/archive'
import { DEFAULT_FILTERS, filterEvents, PAGE_SIZE, projects, sceneByEvent, sceneFilter, type Filters } from '@/domain/filter'
import { KIND_LABELS } from '@/domain/labels'
import { stageHints,stageLabel } from '@/domain/stage'
import { demoEvents } from '@/domain/demo'
import { Header, FilterBar, type View, Tool } from './controls'
import { TimelineCanvas, type CameraHandle } from '@/features/TimelineCanvas'
import { buildEvidenceIndex } from '@/domain/chapterEvidence'
import { emptyProjects, loadProjects, saveProjects, validateProjects, type ProjectState } from '@/domain/projects'
import { ProjectsView } from '@/features/ProjectsView'
import { Inspector } from '@/features/Inspector'
import { EventsView, NoResults, SessionsView, ShotsView } from '@/features/ArchiveViews'

type Report={text:string;issues:ImportIssue[];issueCount:number}
const EMPTY_ANNOTATION:Annotation={project:'',note:''}
const VIEWS:Record<View,{overline:string;title:string;detail:string}>={
  timeline:{overline:'CHRONICLE / TIMELINE',title:'发展时间轴',detail:'按游戏会话排列的观察片段 · 连线只表示先后顺序，不代表因果或等距时间'},
  projects:{overline:'CHRONICLE / PROJECTS',title:'项目章节',detail:'按证据组织资源采集、材料加工、施工建设与设备调试。跨会话需人工确认范围。'},
  shots:{overline:'CHRONICLE / CUE SHEET',title:'镜头清单',detail:'与 ReplayMod 关联的原始锚点和候选片段；需在游戏中核对实际画面。'},
  events:{overline:'CHRONICLE / EVIDENCE',title:'原始事件',detail:'检索本地客户端的原始记录。筛选将保留匹配片段内的完整证据。'},
  sessions:{overline:'CHRONICLE / SESSIONS',title:'会话档案',detail:'按实际游玩会话整理记录、时长及回放文件，不连接服务器。'},
}
function filesFrom(event:React.ChangeEvent<HTMLInputElement>){const files=Array.from(event.currentTarget.files??[]);event.currentTarget.value='';return files}
const stamp=()=>new Date().toISOString().slice(0,10)
const sessionCounts=(ss:Scene[])=>{const map=new Map<string,number>();for(const s of ss)map.set(s.session,(map.get(s.session)||0)+1);return map}
export function ChronicleApp(){
  const [events,setEvents]=useState<ChronicleEvent[]>([]),eventsRef=useRef(events);eventsRef.current=events
  const [demo,setDemo]=useState(false)
  const [view,setView]=useState<View>('timeline')
  const [filters,setFilters]=useState<Filters>(DEFAULT_FILTERS)
  const deferredQuery=useDeferredValue(filters.query)
  const [selected,setSelected]=useState<string|null>(null),[selectedEvent,setSelectedEvent]=useState<string|null>(null),[panel,setPanel]=useState(false)
  const [annotations,setAnnotations]=useState(loadAnnotations)
  const [projectState,setProjectState]=useState(loadProjects)
  const [canSave,setCanSave]=useState(true)
  const [page,setPage]=useState(0),[zoom,setZoom]=useState(100)
  const [busy,setBusy]=useState(false),busyRef=useRef(false)
  const [progress,setProgress]=useState('')
  const [report,setReport]=useState<Report|null>(null)
  const [dialog,setDialog]=useState<'help'|'report'|'clear'|null>(null)
  const searchRef=useRef<HTMLInputElement>(null),filesRef=useRef<HTMLInputElement>(null),folderRef=useRef<HTMLInputElement>(null),annotationsRef=useRef<HTMLInputElement>(null),canvasRef=useRef<CameraHandle>(null)
  const sessions=useMemo(()=>getSessions(events),[events])
  const scenes=useMemo(()=>deriveScenes(events),[events])
  const chapterIndex=useMemo(()=>buildEvidenceIndex(scenes),[scenes])
  const sceneIndex=useMemo(()=>new Map(scenes.map(s=>[s.id,s])),[scenes])
  const linksByScene=useMemo(()=>{const map=new Map<string,typeof chapterIndex.links>();for(const link of chapterIndex.links)for(const id of [link.a,link.b]){const list=map.get(id)||[];list.push(link);map.set(id,list)}return map},[chapterIndex])
  const selectedLinks=selected?linksByScene.get(selected)||[]:[]
  const bounds=useMemo(()=>replayBounds(events),[events])
  const allCounts=useMemo(()=>sessionCounts(scenes),[scenes])
  const sceneMap=useMemo(()=>sceneByEvent(scenes),[scenes])
  const ssMap=useMemo(()=>new Map(sessions.map(s=>[s.id,s])),[sessions])
  const selectedScene=useMemo(()=>scenes.find(s=>s.id===selected)??null,[scenes,selected])
  const selectedSource=useMemo(()=>selectedScene?.events.find(e=>eventId(e)===selectedEvent)??null,[selectedScene,selectedEvent])
  const projectList=useMemo(()=>projects(annotations,scenes),[annotations,scenes])
  const counts=useMemo(()=>{const result=Object.fromEntries(Object.keys(KIND_LABELS).map(key=>[key,0])) as Record<Scene['kind'],number>;for(const s of scenes)result[s.kind]++;return result},[scenes])
  const effectiveFilters=useMemo(()=>({...filters,query:deferredQuery}),[filters.session,filters.kind,filters.stage,filters.project,filters.linkedOnly,deferredQuery])
  const matched=useMemo(()=>sceneFilter(scenes,annotations,effectiveFilters),[scenes,annotations,effectiveFilters])
  const matchedCounts=useMemo(()=>sessionCounts(matched),[matched])
  const linked=useMemo(()=>matched.filter(s=>s.replayFile&&s.replayIn!=null&&s.replayOut!=null),[matched])
  const matchingEvents=useMemo(()=>view==='events'?(matched.length===scenes.length?events:filterEvents(events,matched,effectiveFilters)):[],[view,events,matched,effectiveFilters,scenes.length])
  const matchingSessions=useMemo(()=>sessions.filter(s=>matchedCounts.has(s.id)),[sessions,matchedCounts])
  const totalTime=sessions.reduce((n,s)=>n+s.duration,0)
  const pagesize=view==='events'?80:view==='sessions'?40:PAGE_SIZE
  const total=view==='timeline'?matched.length:view==='shots'?linked.length:view==='events'?matchingEvents.length:matchingSessions.length
  const maxPage=Math.max(0,Math.ceil(total/pagesize)-1),currentPage=Math.min(page,maxPage),from=currentPage*pagesize,to=from+pagesize
  const displayedScenes=useMemo(()=>matched.slice(from,to),[matched,from,to])
  const changeView=(v:View)=>{setView(v);setPage(0)}
  const updateFilters=(f:Filters)=>{setFilters(f);setPage(0)}
  const pickScene=(id:string)=>{setSelected(id);setSelectedEvent(null);setPanel(true)}
  const pickEvent=(event:ChronicleEvent)=>{setSelected(sceneMap.get(eventId(event))?.id??null);setSelectedEvent(eventId(event));setPanel(true)}
  const openSession=(id:string)=>{setFilters({...DEFAULT_FILTERS,session:id});setView('timeline');setPage(0);setSelected(null);setSelectedEvent(null);setPanel(false)}
  const resetSelection=()=>{setSelected(null);setSelectedEvent(null);setPanel(false)}
  const setAnnotation=(data:Annotation)=>{
    if(!selected)return
    const next={...annotations,[selected]:data}
    if(!demo)setCanSave(saveAnnotations(next))
    setAnnotations(next)
  }
  const changeProjects=(next:ProjectState)=>{setProjectState(next);if(!demo&&!saveProjects(next))setCanSave(false)}
  const onZoom=useCallback((n:number)=>setZoom(n),[])
  function clearArchive(){
    eventsRef.current=[];setEvents([]);setDemo(false);resetSelection()
    setView('timeline');setFilters({...DEFAULT_FILTERS});setPage(0);setReport(null);setDialog(null);setAnnotations(loadAnnotations());setProjectState(loadProjects())
  }
  async function importFiles(files:File[]){
    if(!files.length||busyRef.current)return
    busyRef.current=true;setBusy(true);setReport(null);setProgress('准备读取本地日志…')
    try{
      const result=await readLogs(files,setProgress)
      const merged=mergeEvents(demo&&result.events.length?[]:eventsRef.current,result.events)
      if(demo&&result.events.length){setAnnotations(loadAnnotations());setProjectState(loadProjects());setDemo(false);resetSelection()}
      eventsRef.current=merged.events;setEvents(merged.events)
      if(merged.added){setFilters({...DEFAULT_FILTERS});setPage(0);setView('timeline')}
      const issueCount=result.invalid+result.skipped+merged.conflicts+merged.limited+(result.fileCount===0?1:0)
      const issues=[...result.issues]
      if(merged.conflicts)issues.push({file:'会话合并',message:merged.conflicts+' 个重复序号内容不一致，保留已导入的版本，未覆盖'})
      if(merged.limited)issues.push({file:'会话合并',message:merged.limited+' 条事件超过档案上限，未导入'})
      setReport({text:'导入 '+merged.added.toLocaleString()+' 项 · '+result.fileCount+' 个日志'+(merged.duplicates?' · '+merged.duplicates+' 项重复':'')+(issueCount?' · '+issueCount+' 项提示':''),issues,issueCount})
      if(!merged.added&&issues.length)setDialog('report')
    }catch{setReport({text:'导入失败，原记录未改变',issues:[{file:'本地日志',message:'无法完成导入。请缩小单次选择的日志范围。'}],issueCount:1});setDialog('report')}
    finally{busyRef.current=false;setBusy(false);setProgress('')}
  }
  async function importAnnotation(file:File|undefined){
    if(!file)return
    try{
      if(file.size>16*1024*1024)throw new Error()
      const value:unknown=JSON.parse(await file.text())
      if(!object(value)||value.v!==2||value.format!=='gtnh-chronicle-annotations'||!object(value.annotations))throw new Error()
      const incoming=validateAnnotations(value.annotations),next={...annotations,...incoming}
      if(!demo)setCanSave(saveAnnotations(next))
      setAnnotations(next)
      if(object(value.projects)){const incomingProjects=validateProjects(value.projects);const found=new Map(projectState.projects.map(p=>[p.id,p]));for(const p of incomingProjects.projects)found.set(p.id,p);changeProjects({v:1,projects:[...found.values()]})}
      setReport({text:'已导入 '+Object.keys(incoming).length+' 项批注',issues:[],issueCount:0})
    }catch{setReport({text:'未能读取项目批注',issues:[{file:file.name,message:'需要 Chronicle 2.x 导出的批注 JSON'}],issueCount:1});setDialog('report')}
  }
  function exportClips(onlySelected=false){
    const list=onlySelected?(selectedScene?[selectedScene]:[]):matched
    if(!list.length){setReport({text:'当前没有可导出的片段',issues:[],issueCount:0});return}
    download('Chronicle-'+(demo?'DEMO-':'')+'shots-'+stamp()+'.csv',exportShots(list,annotations,bounds),'text/csv;charset=utf-8')
    setReport({text:'已生成 '+list.length+' 项镜头索引（含未关联记录）',issues:[],issueCount:0})
  }
  function exportAnnotations(){
    download('Chronicle-'+(demo?'DEMO-':'')+'annotations-'+stamp()+'.json',JSON.stringify({v:2,format:'gtnh-chronicle-annotations',annotations:demo?Object.fromEntries(Object.entries(annotations).filter(([key])=>key.startsWith('DEMO-'))):annotations,projects:projectState},null,2),'application/json')
  }
  function exportSummary(){
    const lines=['# GTNH Chronicle 2.2 · 发展摘要',demo?'**演示数据，不是实际记录。**':'本摘要依据本地客户端观察生成。时间关联不证明生产因果；未观察数据不被填补。槽位累计增减与物品栏净变化分列，均不是机器真实生产总量。','','会话 '+sessions.length+' · 合计 '+formatMs(totalTime)+' · 事件 '+events.length+' · 片段 '+scenes.length,'']
    const bySession=new Map<string,Scene[]>();for(const scene of scenes){const list=bySession.get(scene.session);if(list)list.push(scene);else bySession.set(scene.session,[scene])}
    for(const session of sessions){
      lines.push('## '+formatDate(session.start)+' · '+formatMs(session.duration),'会话: '+session.id+'，'+(session.closed?'已结束':'未观察到结束')+'，'+session.events.length+' 项记录。','')
      for(const scene of bySession.get(session.id)||[]){
        if(scene.kind==='session')continue
        const a=annotations[scene.id]
        lines.push('- ['+KIND_LABELS[scene.kind]+' / '+(scene.evidence==='correlated'?'关联推断':'客户端观察')+'] '+scene.title+'：'+scene.summary,'  - '+(scene.replayFile||'未关联回放')+' · '+(scene.replayFile?'回放钟 ':'会话钟 ')+formatMs(scene.replayIn??scene.startMs,true)+' → '+formatMs(scene.replayOut??scene.endMs,true)+' · 源事件 #'+scene.events.map(e=>e.seq).join(', #'))
        const hints=stageHints(scene);if(hints.length)lines.push('  - 自动阶段线索：'+hints.map(stageLabel).join('、')+'（非解锁确认）')
        if(a?.stage)lines.push('  - 人工阶段标签：'+stageLabel(a.stage))
        if(a?.project)lines.push('  - 项目：'+a.project)
        if(a?.note)lines.push('  - 批注：'+a.note)
      }
      lines.push('')
    }
    download('Chronicle-'+(demo?'DEMO-':'')+'summary-'+stamp()+'.md',lines.join('\n'),'text/markdown;charset=utf-8')
  }
  function loadDemo(){
    const synthetic=demoEvents();setEvents(synthetic);eventsRef.current=synthetic;setDemo(true);setProjectState(emptyProjects());setFilters({...DEFAULT_FILTERS});setView('timeline');setPage(0);setReport(null);resetSelection()
  }
  useEffect(()=>{
    function onKey(e:KeyboardEvent){
      const target=e.target as HTMLElement
      if(target.closest('input,textarea,[contenteditable="true"]'))return
      if(e.key==='/'&&events.length){e.preventDefault();searchRef.current?.focus()}
      if(e.key==='Escape'&&!dialog)setPanel(false)
    }
    window.addEventListener('keydown',onKey);return()=>window.removeEventListener('keydown',onKey)
  },[dialog,events.length])
  const current=VIEWS[view]
  const outsideFilter=Boolean(selectedScene&&!matched.some(s=>s.id===selectedScene.id))
  return <main className="workspace chronicle-workspace" data-panel={panel?'open':'closed'} data-view={view}>
    <div className="workspace-paper paper-dots" aria-hidden/>
    <Header view={view} onView={changeView} onFiles={()=>filesRef.current?.click()} onFolder={()=>folderRef.current?.click()} onAnnotations={()=>annotationsRef.current?.click()} onExport={exportClips} onExportAnnotations={exportAnnotations} onSummary={exportSummary} onClear={()=>setDialog('clear')} onHelp={()=>setDialog('help')} panel={panel} onPanel={()=>setPanel(p=>!p)} hasEvents={events.length>0} busy={busy} selected={!!selectedScene}/>
    <input type="file" accept=".jsonl,application/json,text/plain" multiple ref={filesRef} className="sr-only" aria-label="选择 Chronicle 日志文件" onChange={e=>importFiles(filesFrom(e))} tabIndex={-1}/>
    <input type="file" multiple ref={folderRef} {...{webkitdirectory:''}} className="sr-only" aria-label="选择 Chronicle 记录文件夹" onChange={e=>importFiles(filesFrom(e))} tabIndex={-1}/>
    <input type="file" accept=".json,application/json" ref={annotationsRef} className="sr-only" aria-label="选择项目批注文件" onChange={e=>importAnnotation(filesFrom(e)[0])} tabIndex={-1}/>
    <div className="workspace-title chronicle-title">
      <p className="text-[10px] font-mono text-muted-foreground tracking-[.16em]">{current.overline}{demo?' · DEMO':''}</p>
      <div className="flex flex-wrap items-center gap-2"><h1 className="text-2xl font-semibold tracking-tight">{current.title}</h1>{demo&&<Badge variant="outline">演示数据 · 非实际游戏记录</Badge>}</div>
      <p className="text-xs mt-1 text-muted-foreground">{current.detail}</p>
    </div>
    {!events.length?<div className="empty-state">
      <div className="empty-icon"><Film className="size-7"/></div>
      <div className="text-[10px] tracking-[.18em] font-mono text-muted-foreground">LOCAL JOURNAL / 2.2</div>
      <h2 className="text-[1.65rem] font-semibold tracking-tight mt-1">导入你的发展记录</h2>
      <p className="text-sm text-muted-foreground mt-2 leading-relaxed max-w-md">选择 Chronicle 2.x 的事件日志，或整个记录文件夹。所有数据只在本地解析，回放片段也由观察证据生成。</p>
      <div className="flex justify-center flex-wrap gap-2 mt-5"><Button className="h-9" disabled={busy} onClick={()=>folderRef.current?.click()}><FolderOpen/>导入记录文件夹</Button><Button variant="outline" className="h-9" disabled={busy} onClick={()=>filesRef.current?.click()}><FileJson/>导入日志</Button></div>
      <p className="mt-3 text-xs text-muted-foreground">{busy?progress:'仅支持 v2 事件日志；不需要上传 .mcpr。'}</p>
      <Button variant="ghost" size="sm" className="mt-5" onClick={loadDemo} disabled={busy}>查看演示数据</Button>
    </div>:<>
      <FilterBar filters={filters} update={updateFilters} sessions={sessions} projects={projectList} counts={counts} total={scenes.length} matched={matched.length} inputRef={searchRef} busy={busy}/>
      {view==='projects'?<div className="chronicle-content"><ProjectsView scenes={scenes} matched={matched} sessions={sessions} index={chapterIndex} state={projectState} onChange={changeProjects} onPick={pickScene} demo={demo}/></div>:total===0?<div className="chronicle-content"><NoResults onReset={()=>updateFilters({...DEFAULT_FILTERS})}/></div>:view==='timeline'?<TimelineCanvas ref={canvasRef} scenes={displayedScenes} sessions={sessions} selected={selected} annotations={annotations} onPick={pickScene} onZoom={onZoom}/>:<div className="chronicle-content">
        {view==='shots'?<ShotsView scenes={linked.slice(from,to)} annotations={annotations} selected={selected} bounds={bounds} onPick={s=>pickScene(s.id)}/>:view==='events'?<EventsView events={matchingEvents.slice(from,to)} sceneMap={sceneMap} annotations={annotations} selected={selectedEvent} onPick={pickEvent}/>:<SessionsView sessions={matchingSessions.slice(from,to)} sceneCounts={allCounts} matchingCounts={matchedCounts} onOpen={openSession}/>}
      </div>}
      {view!=='projects'&&<div className="float-panel canvas-dock chronicle-dock" aria-label="画布工具栏">
        {view==='timeline'&&<><Tool label="缩小" onClick={()=>canvasRef.current?.zoom(1/1.2)} disabled={!total}><Minus/></Tool><Button size="sm" variant="ghost" title="重置缩放" aria-label="重置缩放" onClick={()=>canvasRef.current?.reset()} className="tabular-nums min-w-12" disabled={!total}>{zoom}%</Button><Tool label="放大" onClick={()=>canvasRef.current?.zoom(1.2)} disabled={!total}><Plus/></Tool><Tool label="适应画布（Home）" onClick={()=>canvasRef.current?.fit()} disabled={!total}><Maximize/></Tool><Separator orientation="vertical" className="!h-5"/></>}
        <Tool label="上一页" onClick={()=>setPage(p=>Math.max(0,p-1))} disabled={currentPage===0}><ChevronLeft/></Tool><span className="px-1 text-xs tabular-nums whitespace-nowrap">{total?currentPage+1:0} / {total?maxPage+1:0}</span><Tool label="下一页" onClick={()=>setPage(p=>Math.min(maxPage,p+1))} disabled={currentPage>=maxPage}><ChevronRight/></Tool><Separator orientation="vertical" className="!h-5"/>
        <span className="px-2 text-xs text-muted-foreground tabular-nums whitespace-nowrap dock-count">{total?from+1:0}–{Math.min(to,total)} / {total} {view==='events'?'项':view==='sessions'?'会话':'片段'}</span>
      </div>}
      <div className="archive-meta text-xs tabular-nums text-muted-foreground"><Archive className="size-3.5"/><span>{sessions.length} 会话 · {events.length.toLocaleString()} 事件 · {formatMs(totalTime)}</span>{!canSave&&<span title="当前浏览器无法持久化批注，请导出备份">· 批注仅暂存</span>}</div>
    </>}
    {panel&&events.length>0&&<Inspector scene={selectedScene} event={selectedSource} session={selectedScene?ssMap.get(selectedScene.session):undefined} annotation={selected?annotations[selected]||EMPTY_ANNOTATION:EMPTY_ANNOTATION} projectList={projectList} onChangeAnnotation={setAnnotation} onEvent={setSelectedEvent} onBack={()=>setSelectedEvent(null)} onClose={()=>setPanel(false)} onExport={()=>exportClips(true)} outsideFilter={outsideFilter} bounds={bounds} links={selectedLinks} sceneIndex={sceneIndex} onRelated={pickScene}/>}
    {(report||busy)&&<div className="float-panel import-notice" role="status">{busy?<Upload className="size-4 animate-pulse text-muted-foreground"/>:<Check className="size-4 text-muted-foreground"/>}<span className="truncate text-xs">{busy?progress:report?.text}</span>{!busy&&report?.issues.length?<Button variant="ghost" size="xs" onClick={()=>setDialog('report')}>查看提示</Button>:null}{!busy&&<Button variant="ghost" size="icon-xs" aria-label="关闭通知" onClick={()=>setReport(null)}><X/></Button>}</div>}
    <Dialog open={dialog!==null} onOpenChange={open=>{if(!open)setDialog(null)}}>
      <DialogContent className="sm:max-w-lg max-h-[85dvh] overflow-y-auto">
        {dialog==='clear'?<><DialogHeader><DialogTitle>卸载当前档案？</DialogTitle><DialogDescription>仅清空本页已导入的内容，磁盘上的日志文件、回放及保存的批注不会删除。</DialogDescription></DialogHeader><DialogFooter><Button variant="outline" onClick={()=>setDialog(null)}>取消</Button><Button onClick={clearArchive}>卸载本页档案</Button></DialogFooter></>:dialog==='report'?<><DialogHeader><DialogTitle>导入提示</DialogTitle><DialogDescription>{report?.text||'暂无提示'}</DialogDescription></DialogHeader>{report?.issues.length?<div className="divide-y divide-border max-h-[50vh] overflow-auto">{report.issues.map((issue,i)=><div key={i} className="py-2.5"><strong className="text-xs break-all">{issue.file}{issue.line?' · '+issue.line+' 行':''}</strong><p className="text-xs mt-1 text-muted-foreground">{issue.message}</p></div>)}</div>:<p className="text-sm text-muted-foreground">无错误。</p>}<DialogFooter><Button onClick={()=>setDialog(null)}>完成</Button></DialogFooter></>:<><DialogHeader><DialogTitle>Chronicle 工作区</DialogTitle><DialogDescription>GTNH 2.9.3 · 记录结构 v2 · 离线查看器 2.2</DialogDescription></DialogHeader><div className="space-y-3 text-sm leading-relaxed">
          <p><b>1. 导入</b> · 选择 Chronicle 生成的 .jsonl 文件或整个记录目录。不会读取 .mcpr、视频或游戏存档。Chronicle 2.x 日志兼容；1.x 不兼容。</p>
          <p><b>2. 浏览</b> · 时间轴按会话展示观察片段；拖动画布或鼠标滚轮缩放。Home 适应画布，/ 聚焦搜索。原始事件页保留细节。</p>
          <p><b>3. 回放</b> · 选中片段获取关联文件名与锚点。候选镜头区间仅为剪辑建议，不自动确认因果、生成摄像机路径或视频。</p>
          <p><b>4. 批注与导出</b> · 用项目及人工阶段标签跨会话检索片段，导出镜头 CSV、发展摘要和批注 JSON。项目章节支持手动确认会话范围、调整阶段和排除片段。批注与项目仅保存在此浏览器，建议导出备份。</p>
          <p className="text-xs text-muted-foreground">隐私：日志不上传，页面外部网络连接已禁用。每次导入最多 256 MiB；当前档案最多 600,000 条事件。超限将明确提示，不静默丢弃。</p>
          <Button size="sm" variant="outline" onClick={()=>{const notice=document.getElementById('chronicle-third-party-notices')?.textContent;if(notice)download('Chronicle-THIRD-PARTY.txt',notice);else setReport({text:'开发模式未内嵌第三方许可，请查看构建产物。',issues:[],issueCount:0})}}>下载第三方许可</Button>
        </div><DialogFooter><Button onClick={()=>setDialog(null)}>确定</Button></DialogFooter></>}
      </DialogContent>
    </Dialog>
  </main>
}
