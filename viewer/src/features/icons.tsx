import { Activity, Archive, Blocks, Compass, Factory, Flag, History, Star } from 'lucide-react'
import type { Scene } from '@/domain/deriveScenes'
export const KIND_ICONS:Record<Scene['kind'],typeof Activity>={production:Factory,storage:Archive,construction:Blocks,exploration:Compass,milestone:Star,bookmark:Flag,session:History,other:Activity}
export function SceneIcon({kind,className='size-4'}:{kind:Scene['kind'];className?:string}){const Icon=KIND_ICONS[kind];return <Icon className={className} aria-hidden/>}
