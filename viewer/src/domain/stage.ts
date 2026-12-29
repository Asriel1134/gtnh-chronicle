import type { Annotation } from './archive'
import type { Scene } from './deriveScenes'
const object=(value:unknown):value is Record<string,unknown>=>Boolean(value&&typeof value==='object'&&!Array.isArray(value))
export const STAGES=['Stone','Steam','LV','MV','HV','EV','IV','LuV','ZPM','UV','UHV','UEV','UIV','UMV','UXV','AE2','Oil','Space','Endgame'] as const
export const stageLabel=(value:string)=>({Stone:'石器',Steam:'蒸汽',Oil:'石油化工',Space:'太空',Endgame:'终局'} as Record<string,string>)[value]||value
export function canonicalStage(value:unknown):string|null {
  if(typeof value!=='string')return null
  return STAGES.find(t=>t.toLowerCase()===value.toLowerCase().trim())||null
}
export function stageHints(scene:Scene):string[]{
  const values=new Set<string>()
  const add=(v:unknown)=>{const normalized=canonicalStage(v);if(normalized)values.add(normalized)}
  function chapters(value:unknown){
    if(!Array.isArray(value))return
    for(const c of value)if(object(c))add(c.stage)
  }
  for(const e of scene.events){
    if(e.type==='tech_milestone_observed'){add(e.data.tier);add(e.data.stage);add(e.data.tier_hint)}
    if(e.type.startsWith('quest_')&&e.type!=='quest_baseline'){
      add(e.data.stage);add(e.data.tier_hint);chapters(e.data.chapters)
      if(Array.isArray(e.data.quests))for(const q of e.data.quests)if(object(q)){chapters(q.chapters);add(q.stage)}
    }
  }
  return STAGES.filter(s=>values.has(s))
}
export function sceneStages(scene:Scene,annotation?:Annotation){
  const hints=stageHints(scene),manual=canonicalStage(annotation?.stage)
  return manual?[...new Set([...hints,manual])]:hints
}
