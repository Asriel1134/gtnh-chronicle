import { useState } from 'react'
import { ArrowLeft, Check, ChevronRight, ClipboardCopy, Film, MapPin, X } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { Input } from '@/components/ui/input'
import { Separator } from '@/components/ui/separator'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { stageLabel, stageHints, STAGES } from '@/domain/stage'
import { Label } from '@/components/ui/label'
import { formatMs, formatDate, coordinate, blockCoordinate, eventId, object, readable, safeCopyText, shotSuggestion, str, type Annotation, type Session, type ReplayBounds } from '@/domain/archive'
import { evidenceNotes, eventSummary, formatDataKey, KIND_LABELS, methodLabel, slotRole, typeLabel } from '@/domain/labels'
import type { ChronicleEvent, Scene } from '@/domain/deriveScenes'
import { SceneIcon } from './icons'
import { ExtendedEvidence } from './ExtendedEvidence'
import { worldHint,worldHintLabel,linkDescription,type EvidenceLink } from '@/domain/chapterEvidence'
import { RouteTrace } from './RouteTrace'
import { SceneObservations } from './SceneObservations'
import { scopeName,slotFacts,signedText } from '@/domain/sceneEvidence'

function Copy({text,label='复制'}:{text:string;label?:string}){
  const [state,setState]=useState<'idle'|'ok'|'failed'>('idle')
  return <Button variant="ghost" size="sm" aria-label={label} title={label} onClick={async()=>{try{await safeCopyText(text);setState('ok')}catch{setState('failed')}setTimeout(()=>setState('idle'),1800)}}>{state==='ok'?<Check/>:<ClipboardCopy/>}{state==='ok'?'已复制':state==='failed'?'复制失败':label}</Button>
}
function Heading({children}:{children:React.ReactNode}){return <h3 className="text-xs font-semibold text-muted-foreground tracking-[.04em] mb-2">{children}</h3>}
function DataLine({label,value}:{label:string;value:React.ReactNode}){
  return <div className="data-line"><dt>{label}</dt><dd>{value}</dd></div>
}
function EvidenceBadge({scene}:{scene:Scene}){return <Badge variant={scene.evidence==='correlated'?'outline':'secondary'}>{scene.evidence==='correlated'?'关联推断':'客户端观察'}</Badge>}
function Stack({value}:{value:unknown}){return <span className="break-words">{readable(value)}</span>}
function SlotChanges({event}:{event:ChronicleEvent}){
  const data=event.data,facts=slotFacts(event)
  if(!Array.isArray(data.changes)||!data.changes.length)return null
  return <section><Heading>{data.changes.some(v=>object(v)&&(object(v.before)&&'amount_mb' in v.before||object(v.after)&&'amount_mb' in v.after))?'流体仓变化':'槽位变化'}</Heading><div className="slot-changes"><table><thead><tr><th>位置</th><th>之前</th><th>之后</th></tr></thead><tbody>{data.changes.map((value,i)=>{
    if(!object(value))return <tr key={i}><td colSpan={3}>{readable(value)}</td></tr>
    return <tr key={i}><td>{slotRole(value.role)}<div className="text-xs text-muted-foreground">{readable(value.slot??value.index??value.slot_index)}</div></td><td><Stack value={value.before??value.old??value.before_stack??value.before_count}/></td><td><Stack value={value.after??value.new??value.after_stack??value.count}/></td></tr>
  })}</tbody></table></div><p className="text-xs text-muted-foreground mt-2">槽位快照差分不是服务端加工配方证明。</p>
  {facts.mode==='role_net'&&<div className="mt-2 border-y divide-y border-border">{facts.rows.length?facts.rows.map((row,i)=><div key={i} className="flex justify-between gap-2 py-1 text-xs"><span>{slotRole(row.role)} · {row.item.name}</span><b className="tabular-nums">{signedText(row.delta)}{row.item.unit==='mB'?' mB':''}</b></div>):<p className="py-1.5 text-xs text-muted-foreground">同角色净变化：{facts.skipped?'数量未明':'无（角色内重排不计）'}</p>}</div>}
  {facts.mode==='unstable'&&<p className="text-xs text-muted-foreground mt-2">槽位拓扑不可比，本次仅保留原始槽位证据，不合计数量。</p>}
  </section>
}
function QuestData({data}:{data:Record<string,unknown>}){
  const chapters=Array.isArray(data.chapters)?data.chapters:Array.isArray(data.chapter_stats)?data.chapter_stats:[]
  const conditions=Array.isArray(data.conditions)?data.conditions:object(data.condition)?[data.condition]:[]
  const quests=Array.isArray(data.quests)?data.quests:[]
  if(!chapters.length&&!conditions.length&&!quests.length)return null
  return <section className="space-y-3">
    {!!chapters.length&&<div><Heading>任务章节（客户端同步定义）</Heading><div className="divide-y divide-border border-y">{chapters.map((c,i)=><div key={i} className="flex justify-between items-start gap-2 py-2"><span>{object(c)?readable(c.title??c.name??c.chapter_id):readable(c)}</span>{object(c)&&<span className="flex-none tabular-nums text-xs text-muted-foreground">{readable(c.completed_observed??c.completed)} / {readable(c.total_defined??c.total)}</span>}</div>)}</div><p className="text-xs text-muted-foreground mt-2">此处数量来自同步定义，不表示科技阶段解锁百分比。</p></div>}
    {!!conditions.length&&<div><Heading>任务条件</Heading><div className="divide-y divide-border border-y">{conditions.map((c,i)=><div key={i} className="py-2"><div className="font-medium">{object(c)?readable(c.task_type??c.type??c.task_index):readable(c)}{object(c)&&c.optional===true?'（可选）':''}</div>{object(c)&&Array.isArray(c.fluid_requirements)&&<ul className="list-disc pl-4 text-xs text-muted-foreground mt-1">{c.fluid_requirements.map((r,k)=><li key={k}>{object(r)?readable(r.fluid)+' · '+readable(r.required_millibuckets)+' mB':readable(r)}</li>)}</ul>}{object(c)&&c.target_entity!=null&&<p className="text-xs text-muted-foreground">{readable(c.target_entity)} · {readable(c.required_count)}</p>}{object(c)&&Array.isArray(c.requirements)&&<ul className="list-disc pl-4 text-xs text-muted-foreground mt-1">{c.requirements.map((r,k)=><li key={k}>{object(r)?readable(r.display_name??r.item??r.ore_dict)+' × '+readable(r.required_count??r.count):readable(r)}</li>)}</ul>}</div>)}</div></div>}
    {Array.isArray(data.observed_counts)&&<div><Heading>条件进度采样</Heading><p className="text-xs text-muted-foreground">{readable(data.previous_counts)} → {readable(data.observed_counts)}（客户端采样，非提交时刻）</p></div>}
    {!!quests.length&&<div><Heading>任务批次</Heading><div className="divide-y divide-border border-y">{quests.map((q,i)=><div key={i} className="py-2"><div className="font-medium">{object(q)?readable(q.title??q.quest_name??q.quest_id):readable(q)}</div>{object(q)&&<QuestData data={q}/>}</div>)}</div></div>}
  </section>
}
function EvidenceDetail({e,onBack}:{e:ChronicleEvent;onBack:()=>void}){
  const d=e.data,raw=JSON.stringify(e,null,2),time=typeof e.replay?.replay_ms==='number'?e.replay.replay_ms:null
  const candidate=coordinate({x:d.candidate_block_x,y:d.candidate_block_y,z:d.candidate_block_z})
  const summaryFields=Object.entries(d).filter(([k,v])=>!Array.isArray(v)&&!object(v)&&k!=='evidence').slice(0,30)
  return <div className="space-y-4">
    <Button variant="ghost" size="sm" onClick={onBack}><ArrowLeft/>返回片段</Button>
    <div><p className="text-xs tabular-nums text-muted-foreground mb-1">原始事件 #{e.seq}</p><h2 className="text-lg font-semibold leading-snug">{typeLabel(e.type)}</h2><p className="text-sm text-muted-foreground mt-1">{eventSummary(e)}</p></div>
    <dl className="data-grid">
      <DataLine label="发生时间" value={formatDate(e.utc_ms)}/><DataLine label="会话时间" value={<span className="tabular-nums">{formatMs(e.session_ms,true)}</span>}/><DataLine label="玩家坐标" value={coordinate(e.position)}/><DataLine label="维度" value={readable(e.position?.dim)}/>
      {blockCoordinate(d)!=='—'&&<DataLine label={e.type.startsWith('container_')&&!['exact_client_inventory_identity','exact_client_tile_identity'].includes(str(d.association))?'坐标（未验证绑定）':'目标坐标'} value={blockCoordinate(d)}/>}
      {candidate!=='—'&&<DataLine label="候选坐标（未确认）" value={candidate}/>}
      {e.type.startsWith('inventory_')&&<DataLine label="采样范围" value={scopeName(d.inventory_scope)}/>}
    </dl>
    <Separator/>
    <section><Heading>回放定位</Heading>
      {str(e.replay?.replay_file)&&time!==null?<><div className="font-mono text-[11px] break-all">{str(e.replay?.replay_file)}</div><div className="flex items-center gap-2 mt-1"><b className="font-mono text-lg tabular-nums">{formatMs(time,true)}</b><Copy text={formatMs(time,true)} label="复制时间"/></div><p className="text-xs text-muted-foreground">{methodLabel(e.replay?.method)}</p></>:<p className="text-sm text-muted-foreground">未关联回放。</p>}
    </section>
    <Separator/>
    <SlotChanges event={e}/>
    {(e.type==='machine_slot_baseline_observed'||e.type==='container_slot_baseline_observed'||(e.type==='container_interaction_observed'&&Array.isArray(d.initial_drawers)))&&<section><Heading>初始槽位快照</Heading><div className="divide-y divide-border border-y">{[...(Array.isArray(d.slots)?d.slots:[]),...(Array.isArray(d.fluid_slots)?d.fluid_slots:[]),...(Array.isArray(d.initial_drawers)?d.initial_drawers:[])].map((value,i)=><div key={i} className="py-2 text-xs">{object(value)?slotRole(value.role)+' #'+readable(value.slot??value.index)+'：'+readable(value.stack):readable(value)}</div>)}</div><p className="text-xs text-muted-foreground mt-2">这是初始客户端快照，不是本次投入或取出。</p></section>}
    {e.type==='machine_progress_observed'&&(Array.isArray(d.pending_item_outputs)||Array.isArray(d.pending_fluid_outputs))&&<section><Heading>计划产物（尚未证明已输出）</Heading><ul className="list-disc pl-4 text-sm space-y-1">{[...(Array.isArray(d.pending_item_outputs)?d.pending_item_outputs:[]),...(Array.isArray(d.pending_fluid_outputs)?d.pending_fluid_outputs:[])].map((value,i)=><li key={i}>{readable(value)}</li>)}</ul></section>}
    <QuestData data={d}/>
    <ExtendedEvidence event={e}/>
    {!!summaryFields.length&&<section><Heading>记录字段</Heading><dl className="data-grid">{summaryFields.map(([key,value])=><DataLine key={key} label={formatDataKey(key)} value={readable(value)}/>)}</dl></section>}
    <section className="evidence-note"><Heading>证据边界</Heading><ul className="list-disc pl-4 space-y-1 text-xs text-muted-foreground">{evidenceNotes(e).map(note=><li key={note}>{note}</li>)}</ul></section>
    <details className="raw-detail"><summary className="text-xs font-medium cursor-pointer">原始 JSON · v2</summary><div className="flex justify-end"><Copy text={raw} label="复制 JSON"/></div><pre className="font-mono text-[11px] whitespace-pre-wrap break-all max-h-96 overflow-auto">{raw}</pre></details>
  </div>
}
export function Inspector({scene,event,session,annotation,projectList,onChangeAnnotation,onEvent,onBack,onClose,onExport,outsideFilter,bounds,links,sceneIndex,onRelated}:{scene:Scene|null;event:ChronicleEvent|null;session?:Session;annotation:Annotation;projectList:string[];onChangeAnnotation:(a:Annotation)=>void;onEvent:(id:string)=>void;onBack:()=>void;onClose:()=>void;onExport:()=>void;outsideFilter:boolean;bounds:ReplayBounds;links:EvidenceLink[];sceneIndex:Map<string,Scene>;onRelated:(id:string)=>void}){
  const suggested=scene&&shotSuggestion(scene,bounds)
  return <aside className="inspector-float" aria-label="详细信息">
    <div className="flex items-center gap-2 p-3 border-b border-border"><span className="flex-1 font-medium text-sm">详细信息</span><Button title="关闭详情" aria-label="关闭详情" size="icon-sm" variant="ghost" onClick={onClose}><X/></Button></div>
    <div className="inspect-content flex-1">
      {outsideFilter&&<p className="text-xs text-muted-foreground mb-3">当前选择不在筛选结果内。</p>}
      {event?<EvidenceDetail key={eventId(event)} e={event} onBack={onBack}/>:scene?<div key={scene.id} className="space-y-4">
        <section><div className="flex items-center flex-wrap gap-2 mb-2"><Badge variant="outline"><SceneIcon kind={scene.kind} className="size-3"/>{KIND_LABELS[scene.kind]}</Badge><EvidenceBadge scene={scene}/></div><h2 className="text-lg leading-snug font-semibold">{scene.title}</h2>{scene.kind==='production'||scene.kind==='storage'?<details className="mt-2"><summary className="cursor-pointer text-xs text-muted-foreground">完整归纳与证据界限</summary><p className="mt-2 text-sm text-muted-foreground leading-relaxed">{scene.summary}</p></details>:<p className="mt-2 text-sm text-muted-foreground leading-relaxed">{scene.summary}</p>}</section>
        <SceneObservations scene={scene}/>
        <dl className="data-grid"><DataLine label="会话" value={session?formatDate(session.start):scene.session}/><DataLine label="世界范围线索" value={worldHintLabel(worldHint(session))}/><DataLine label="会话区间" value={<span className="tabular-nums">{formatMs(scene.startMs,true)} → {formatMs(scene.endMs,true)}</span>}/><DataLine label="证据数" value={scene.events.length+' 条'}/>{scene.events[0]?.position&&<DataLine label="起点坐标" value={coordinate(scene.events[0].position)}/>}</dl>
        <Separator/>
        <section><Heading>镜头定位</Heading>
          {suggested?<><div className="flex gap-2 items-start"><Film className="size-4 shrink-0 mt-1 text-muted-foreground"/><span className="font-mono text-[11px] break-all">{scene.replayFile}</span></div>
            <div className="replay-times"><div><small>原始回放锚点</small><b>{formatMs(scene.replayIn,true)} → {formatMs(scene.replayOut,true)}</b></div><div><small>候选镜头（需实播校准）</small><b>{formatMs(suggested.in,true)} → {formatMs(suggested.out,true)}</b></div></div>
            <div className="flex flex-wrap gap-1 mt-2"><Copy text={scene.replayFile+' '+formatMs(scene.replayIn,true)+' - '+formatMs(scene.replayOut,true)} label="复制定位"/><Button size="sm" variant="outline" onClick={onExport}>导出片段</Button></div>
            <p className="text-xs text-muted-foreground mt-2">时间来源：{[...new Set(scene.events.map(e=>methodLabel(e.replay?.method)).filter(m=>m&&m!=='未关联'))].join('、')||'未注明'}。请在 ReplayMod 中打开对应文件后按时间定位。</p>
          </>:<p className="text-sm text-muted-foreground">此片段没有可用回放时间，仍保留原始日志。</p>}
        </section>
        <RouteTrace scene={scene}/>
        {!!links.length&&<section><Heading>相关观察 · 非真实物流路径</Heading><div className="divide-y border-y">{links.slice(0,12).map(link=>{const to=link.a===scene.id?link.b:link.a;return <button className="source-row" key={link.id} onClick={()=>onRelated(to)}><span className="min-w-0 flex-1"><b className="block text-sm">{sceneIndex.get(to)?.title||to}</b><small className="block text-xs text-muted-foreground">{link.material?.label||'同目标'} · {linkDescription(link)}</small><small className="block text-xs text-muted-foreground">源事件 #{link.aSeq} / #{link.bSeq}</small></span><ChevronRight className="size-4 shrink-0"/></button>})}</div><p className="text-xs text-muted-foreground mt-2">缓存、机器及个人库存的观察可能重复；不把其数量相加为制造量。</p></section>}
        <Separator/>
        <section><Heading>原始证据 · {scene.events.length}</Heading>
          <div className="divide-y divide-border border-y">{scene.events.slice(0,200).map(e=><button key={eventId(e)} className="source-row" onClick={()=>onEvent(eventId(e))}><span className="min-w-0 flex-1"><span className="block font-medium text-sm">{typeLabel(e.type)}</span><span className="block truncate text-xs text-muted-foreground">{eventSummary(e)}</span></span><span className="text-xs font-mono text-muted-foreground tabular-nums">{formatMs(typeof e.replay?.replay_ms==='number'?e.replay.replay_ms:e.session_ms)}<small className="block text-[10px] text-right">{typeof e.replay?.replay_ms==='number'?'回放':'会话'}</small></span><ChevronRight className="size-3.5 shrink-0 text-muted-foreground"/></button>)}</div>
          {scene.events.length>200&&<p className="mt-2 text-xs text-muted-foreground">此处显示前 200 项。原始事件页和导出保留全部证据。</p>}
        </section>
        <Separator/>
        <section className="space-y-2"><Heading>项目与批注</Heading><Label htmlFor="project-name">自由项目标签（仅检索）</Label><Input id="project-name" list="chronicle-projects" maxLength={100} placeholder="例如：蒸汽动力区" value={annotation.project} onChange={e=>onChangeAnnotation({...annotation,project:e.target.value})}/><datalist id="chronicle-projects">{projectList.map(name=><option key={name} value={name}/>)}</datalist><Label htmlFor="manual-stage">人工阶段标签</Label><Select value={annotation.stage||'unset'} items={[{value:'unset',label:'未标注'},...STAGES.map(value=>({value,label:stageLabel(value)}))]} onValueChange={value=>{if(value!==null)onChangeAnnotation({...annotation,stage:value==='unset'?'':value})}}><SelectTrigger id="manual-stage" className="w-full"><SelectValue/></SelectTrigger><SelectContent><SelectItem value="unset">未标注</SelectItem>{STAGES.map(value=><SelectItem key={value} value={value}>{stageLabel(value)}</SelectItem>)}</SelectContent></Select><p className="text-xs text-muted-foreground">自动阶段线索：{stageHints(scene).map(stageLabel).join('、')||'无'}。线索不等于科技阶段已解锁。</p><Label htmlFor="scene-note">剪辑备注</Label><textarea id="scene-note" className="chronicle-textarea" maxLength={4000} placeholder="描述建设目标、补充上下文或镜头想法…" value={annotation.note} onChange={e=>onChangeAnnotation({...annotation,note:e.target.value})}/><p className="text-xs text-muted-foreground">自由标签不自动合并不同世界。要组织阶段，请使用项目章节工作区。</p></section>
        <section className="evidence-note"><Heading>证据边界</Heading><p className="text-xs text-muted-foreground">{scene.evidence==='correlated'?'系统依据时间、坐标与可见物品线索将可能相关的事件合并，不能证明物品确由该设备产出。':'这是客户端实际可观察状态及事件，不等同完整服务端审计。'} 时间轴连接线仅表示观察顺序，不代表因果。</p></section>
      </div>:<div className="text-sm text-muted-foreground px-1 pt-3"><MapPin className="size-6 mb-3 text-muted-foreground"/><h2 className="font-semibold text-foreground">选择一个片段</h2><p className="mt-2">点击时间轴节点或原始事件查看证据、回放位置及项目批注。</p></div>}
    </div>
  </aside>
}
