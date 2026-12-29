import { stageHints } from './stage'
import type { ChronicleEvent, Scene } from './deriveScenes'

export type { ChronicleEvent, Scene }
export type Annotation={project:string;note:string;stage?:string}
export type Annotations=Record<string,Annotation>
export type ImportIssue={file:string; line?:number; message:string}
export type ImportReport={events:ChronicleEvent[];issues:ImportIssue[];invalid:number}
export type Session={id:string;events:ChronicleEvent[];start:number;duration:number;closed:boolean;replayFiles:string[]}
export const MAX_LINES=600_000
export const MAX_IMPORT_BYTES=256*1024*1024
const MAX_LINE_LENGTH=256*1024
const maxIssueCount=40

export const object=(value:unknown):value is Record<string,unknown> => Boolean(value && typeof value==='object' && !Array.isArray(value))
export const str=(value:unknown):string => typeof value==='string'?value:''
export const number=(value:unknown):number|null => typeof value==='number'&&Number.isFinite(value)?value:null
export const integer=(value:unknown)=>typeof value==='number'&&Number.isSafeInteger(value)
export const eventId=(event:ChronicleEvent)=>JSON.stringify([event.session,event.seq])
export const compareEvents=(a:ChronicleEvent,b:ChronicleEvent)=>a.utc_ms-b.utc_ms||a.session.localeCompare(b.session)||a.seq-b.seq
const isDate=(v:unknown)=>integer(v)&&Math.abs(v as number)<=8.64e15
function isEvent(value:unknown):value is ChronicleEvent {
  if(!object(value)) return false
  return value.v===2 &&
    typeof value.session==='string' && value.session.length>0 && value.session.length<=200 &&
    integer(value.seq) && (value.seq as number)>=1 &&
    typeof value.type==='string' && value.type.length>0 && value.type.length<=128 &&
    isDate(value.utc_ms) && integer(value.session_ms) && (value.session_ms as number)>=0 && isDate((value.utc_ms as number)-(value.session_ms as number)) &&
    object(value.data) &&
    (value.position==null||object(value.position)) &&
    (value.replay==null||object(value.replay))
}
export function parseLog(text:string,file='events.jsonl'):ImportReport {
  const events:ChronicleEvent[]=[]
  const issues:ImportIssue[]=[]
  let invalid=0,lineNumber=0
  const record=(message:string)=>{
    invalid++
    if(issues.length<maxIssueCount) issues.push({file,line:lineNumber,message})
  }
  for(const raw of text.replace(/^\uFEFF/,'').split(/\r?\n/)){
    lineNumber++
    if(!raw.trim()) continue
    if(events.length>=MAX_LINES){record('达到本次读取事件上限。其余行未读取。');break}
    if(raw.length>MAX_LINE_LENGTH){record('单条事件超过大小上限');continue}
    try{
      const item:unknown=JSON.parse(raw)
      if(isEvent(item)) events.push(item)
      else record(object(item)&&(item.v!==2)?'不是 Chronicle v2 事件（不兼容旧版日志（1.x））':'缺少有效的会话、序号、时间、类型或数据')
    }catch{record('这一行不是完整 JSON；可能来自尚未写完的日志')}
  }
  return {events,issues,invalid}
}
export function mergeEvents(current:ChronicleEvent[], incoming:ChronicleEvent[]){
  const map=new Map(current.map(e=>[eventId(e),e]))
  let duplicates=0,conflicts=0,added=0,limited=0
  for(const event of incoming){
    const key=eventId(event),old=map.get(key)
    if(old){duplicates++;if(JSON.stringify(event)!==JSON.stringify(old))conflicts++;continue}
    if(map.size>=MAX_LINES){limited++;continue}
    map.set(key,event);added++
  }
  return {events:[...map.values()].sort(compareEvents),duplicates,conflicts,added,limited}
}
export async function readLogs(files:File[],onProgress?:(progress:string)=>void):Promise<ImportReport &{fileCount:number;skipped:number}> {
  const issues:ImportIssue[]=[],events:ChronicleEvent[]=[]
  let invalid=0,fileCount=0,skipped=0,bytes=0
  const supported=files.filter(f=>/\.jsonl$/i.test(f.name))
  for(const [i,f] of supported.entries()){
    const file=f.webkitRelativePath||f.name
    if(bytes+f.size>MAX_IMPORT_BYTES || events.length>=MAX_LINES){
      skipped++
      if(issues.length<maxIssueCount)issues.push({file,message:'达到单次导入大小或事件上限；可分批导入'})
      continue
    }
    bytes+=f.size
    onProgress?.(`正在读取 ${i+1}/${supported.length} · ${f.name}`)
    try{
      const result=parseLog(await f.text(),file)
      invalid+=result.invalid
      const room=MAX_LINES-events.length
      const keep=result.events.slice(0,room)
      // Chunk append avoids exceeding argument-count limits for a large log.
      for(const event of keep)events.push(event)
      if(result.events.length>keep.length){
        invalid+=result.events.length-keep.length
        if(issues.length<maxIssueCount)issues.push({file,message:'该文件部分事件超过本次导入上限'})
      }
      for(const issue of result.issues)if(issues.length<maxIssueCount)issues.push(issue)
      fileCount++
    }catch{
      invalid++
      if(issues.length<maxIssueCount)issues.push({file,message:'无法读取文件，可能已移动或权限不足'})
    }
    await new Promise(resolve=>setTimeout(resolve,0))
  }
  if(!supported.length)issues.push({file:'选择的文件',message:'没有找到 .jsonl 事件日志；回放视频与 .mcpr 文件不会被读取'})
  return {events,issues,invalid,fileCount,skipped}
}
export function getSessions(events:ChronicleEvent[]):Session[]{
  const groups=new Map<string,ChronicleEvent[]>()
  for(const e of events){const list=groups.get(e.session);if(list)list.push(e);else groups.set(e.session,[e])}
  return [...groups.entries()].map(([id,group])=>{
    const sorted=group.sort((a,b)=>a.seq-b.seq)
    let start=Infinity,duration=0,closed=false
    const replayFiles=new Set<string>()
    for(const e of sorted){
      start=Math.min(start,e.utc_ms-e.session_ms)
      duration=Math.max(duration,e.session_ms)
      if(e.type==='session_end')closed=true
      const name=str(e.replay?.replay_file)
      if(name)replayFiles.add(name)
    }
    return {id,events:sorted,start,duration,closed,replayFiles:[...replayFiles]}
  }).sort((a,b)=>a.start-b.start||a.id.localeCompare(b.id))
}
export const formatDate=(time:number)=>new Intl.DateTimeFormat('zh-CN',{year:'numeric',month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit',second:'2-digit',hour12:false}).format(new Date(time))
export const shortDate=(time:number)=>new Intl.DateTimeFormat('zh-CN',{month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit',hour12:false}).format(new Date(time))
export function formatMs(value:number|null|undefined,precise=false){
  if(typeof value!=='number'||!Number.isFinite(value)||value<0)return '—'
  const ms=Math.floor(value),s=Math.floor(ms/1000)
  const minutes=Math.floor(s/60)%60
  const hours=Math.floor(s/3600)
  const pad=(n:number,len=2)=>String(n).padStart(len,'0')
  return (hours?pad(hours)+':':'')+pad(minutes)+':'+pad(s%60)+(precise?'.'+pad(ms%1000,3):'')
}
export function coordinate(position:Record<string,unknown>|null|undefined){
  if(!position)return '—'
  const clean=(value:unknown)=>typeof value==='number'&&Number.isFinite(value)?String(Math.round(value*10)/10):'?'
  if(!['x','y','z'].some(key=>number(position[key])!=null))return '—'
  return [position.x,position.y,position.z].map(clean).join(', ')
}
export function blockCoordinate(data:Record<string,unknown>){
  return coordinate({x:data.block_x,y:data.block_y,z:data.block_z})
}
export function readable(value:unknown):string {
  if(value===null||value===undefined)return '—'
  if(typeof value==='string')return value
  if(typeof value==='number')return String(value)
  if(typeof value==='boolean')return value?'是':'否'
  if(Array.isArray(value))return value.map(readable).join(' · ')
  if(object(value)){
    const name=str(value.display_name)||str(value.item_name)||str(value.name)||str(value.item)||str(value.fluid)||str(value.block)||str(value.id)
    if(name){
      const count=number(value.count)??number(value.stack_size)
      const amount=number(value.amount_mb)??number(value.amount);return name+(amount!==null?' · '+amount+' mB':count!==null?' × '+count:'')
    }
  }
  return JSON.stringify(value)??'—'
}
export function safeCopyText(text:string){
  if(navigator.clipboard&&window.isSecureContext) return navigator.clipboard.writeText(text)
  const selected=document.activeElement as HTMLElement|null
  const box=document.createElement('textarea')
  box.value=text;box.style.position='fixed';box.style.opacity='0'
  document.body.append(box);box.select()
  const ok=document.execCommand('copy')
  box.remove();selected?.focus()
  return ok?Promise.resolve():Promise.reject(new Error('Clipboard unavailable'))
}
const STORAGE_KEY='gtnh-chronicle-v2-annotations'
export function validateAnnotations(value:unknown):Annotations{
  const out=Object.create(null) as Annotations
  if(!object(value))return out
  for(const [id,a] of Object.entries(value).slice(0,MAX_LINES)){
    if(id.length>1000||!object(a))continue
    if(typeof a.project==='string'&&typeof a.note==='string'){
      out[id]={project:a.project.slice(0,100),note:a.note.slice(0,4000),stage:typeof a.stage==='string'?a.stage.slice(0,40):''}
    }
  }
  return out
}
export function loadAnnotations():Annotations {try{return validateAnnotations(JSON.parse(localStorage.getItem(STORAGE_KEY)||'{}'))}catch{return Object.create(null) as Annotations}}
export function saveAnnotations(a:Annotations):boolean {try{localStorage.setItem(STORAGE_KEY,JSON.stringify(a));return true}catch{return false}}
const csvCell=(v:unknown)=>{
  let value=v==null?'':String(v)
  // Prevent formula injection when opening user-supplied values in Excel or similar.
  if(typeof v!=='number'&&/^[\s\uFEFF]*[=+\-@\t\r\n]/.test(value))value="'"+value
  return '"'+value.replaceAll('"','""')+'"'
}
export type ReplayBounds=Map<string,number>
export const replayKey=(session:string,file:string)=>JSON.stringify([session,file])
export function replayBounds(events:ChronicleEvent[]):ReplayBounds{const map=new Map<string,number>();for(const e of events){const file=str(e.replay?.replay_file),t=number(e.replay?.replay_ms);if(!file||t===null||t<0)continue;const key=replayKey(e.session,file);map.set(key,Math.max(map.get(key)??0,t))}return map}
export function shotSuggestion(scene:Scene,bounds?:ReplayBounds){
  const {replayFile,replayIn,replayOut}=scene
  if(!replayFile||replayIn==null||replayOut==null||!Number.isFinite(replayIn)||!Number.isFinite(replayOut)||replayIn<0||replayOut<replayIn)return null
  // Candidate window constrained by the maximum observed packet time in this recording.
  const maxObserved=Math.max(replayOut,bounds?.get(replayKey(scene.session,replayFile))??replayOut)
  return {file:replayFile,in:Math.max(0,replayIn-3000),out:Math.min(maxObserved,replayOut+5000)}
}
export function exportShots(scenes:Scene[],annotations:Annotations,bounds?:ReplayBounds){
  const headers=['session','scene_id','kind','title','summary','evidence','replay_file','anchor_start_ms','anchor_end_ms','suggested_start_ms','suggested_end_ms','source_event_seq','project','note','manual_stage','stage_clues_not_unlock']
  const rows=scenes.map(s=>{
    const hint=shotSuggestion(s,bounds),annotation=annotations[s.id]
    return [s.session,s.id,s.kind,s.title,s.summary,s.evidence,s.replayFile,s.replayIn,s.replayOut,hint?.in,hint?.out,s.events.map(e=>e.seq).join(' '),annotation?.project,annotation?.note,annotation?.stage,stageHints(s).join(' ')]
  })
  return '\uFEFF'+[headers,...rows].map(row=>row.map(csvCell).join(',')).join('\r\n')
}
export function download(name:string,body:string,type='text/plain;charset=utf-8'){
  const url=URL.createObjectURL(new Blob([body],{type}))
  const anchor=document.createElement('a');anchor.href=url;anchor.download=name
  document.body.append(anchor);anchor.click();anchor.remove()
  setTimeout(()=>URL.revokeObjectURL(url),1000)
}
