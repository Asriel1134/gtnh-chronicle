import { eventId, str, type Annotations } from './archive'
import { sceneStages } from './stage'
import { KIND_LABELS, eventSummary, typeLabel } from './labels'
import type { ChronicleEvent, Scene } from './deriveScenes'

export type Filters={query:string;session:string;kind:'all'|Scene['kind'];project:string;stage:string;linkedOnly:boolean}
export const DEFAULT_FILTERS:Filters={query:'',session:'all',kind:'all',project:'all',stage:'all',linkedOnly:false}
export const PAGE_SIZE=48
export function sceneHaystack(s:Scene,note?:{project:string;note:string;stage?:string}){
  return [
    s.title,s.summary,s.id,s.session,s.replayFile,KIND_LABELS[s.kind],note?.project,note?.note,note?.stage,
    ...s.events.map(e=>[e.type,typeLabel(e.type),eventSummary(e),JSON.stringify(e.data),JSON.stringify(e.position)].join(' '))
  ].filter(Boolean).join(' ').toLowerCase()
}
export function sceneFilter(sc:Scene[],a:Annotations,f:Filters,index?:Map<string,string>){
  const words=f.query.trim().toLowerCase().split(/\s+/).filter(Boolean)
  return sc.filter(s=>{
    if(f.session!=='all'&&f.session!==s.session)return false
    if(f.kind!=='all'&&f.kind!==s.kind)return false
    if(f.project==='untagged'&&a[s.id]?.project)return false
    if(f.project.startsWith('project:')&&a[s.id]?.project!==f.project.slice(8))return false
    if(f.stage!=='all'){const stages=sceneStages(s,a[s.id]);if(f.stage==='unknown'?stages.length>0:!stages.includes(f.stage))return false}
    if(f.linkedOnly&&(!s.replayFile||s.replayIn==null||s.replayOut==null))return false
    if(!words.length)return true
    const haystack=index?.get(s.id)??sceneHaystack(s,a[s.id])
    return words.every(word=>haystack.includes(word))
  })
}
export function sceneByEvent(scenes:Scene[]){
  const map=new Map<string,Scene>()
  for(const scene of scenes)for(const event of scene.events)map.set(eventId(event),scene)
  return map
}
export function filterEvents(events:ChronicleEvent[],matching:Scene[],filters:Filters){
  // A query matches an event directly or its containing scene. Keeping the whole
  // matching scene's evidence prevents a filtered inspection from hiding context.
  const accepted=new Set(matching.flatMap(s=>s.events.map(eventId)))
  return events.filter(e=>accepted.has(eventId(e))&&(filters.session==='all'||e.session===filters.session))
}
export function projects(a:Annotations,scenes:Scene[]){
  return [...new Set(scenes.map(s=>str(a[s.id]?.project)).filter(Boolean))].sort((a,b)=>a.localeCompare(b,'zh-CN'))
}
