import { ArrowUpRight, ChevronRight, Film, Search } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { coordinate, eventId, formatDate, formatMs, str, shotSuggestion, type ReplayBounds, type Annotations, type Session } from '@/domain/archive'
import { eventSummary, KIND_LABELS, methodLabel, typeLabel } from '@/domain/labels'
import type { ChronicleEvent, Scene } from '@/domain/deriveScenes'
import { SceneIcon } from './icons'

export function NoResults({onReset}:{onReset:()=>void}){
  return <div className="no-results"><Search className="size-7 text-muted-foreground"/><h2 className="mt-4 text-base font-semibold">没有符合条件的记录</h2><p className="text-sm text-muted-foreground mt-1">调整搜索文字，或清除当前筛选。</p><Button size="sm" variant="outline" className="mt-4" onClick={onReset}>重置筛选</Button></div>
}
export function EventsView({events,sceneMap,annotations,selected,onPick}:{events:ChronicleEvent[];sceneMap:Map<string,Scene>;annotations:Annotations;selected:string|null;onPick:(e:ChronicleEvent)=>void}){
  return <div className="chronicle-list" aria-label="原始事件列表"><table className="archive-table"><thead><tr><th>回放 / 会话时间</th><th>事件类型</th><th>记录内容</th><th>位置</th><th className="wide-col">所属项目</th><th><span className="sr-only">详情</span></th></tr></thead><tbody>
    {events.map(event=>{const id=eventId(event),scene=sceneMap.get(id),time=typeof event.replay?.replay_ms==='number'?event.replay.replay_ms:null,replay=str(event.replay?.replay_file)
    return <tr key={id} data-selected={selected===id||undefined}>
      <td className="tabular-nums whitespace-nowrap"><button className="font-mono text-xs text-left cursor-pointer hover:underline" onClick={()=>onPick(event)}>{formatMs(time??event.session_ms,true)}</button><div className="text-[11px] text-muted-foreground" title={replay?replay+' · '+methodLabel(event.replay?.method):'未关联回放'}>{replay&&time!==null?'回放':'会话'} · #{event.seq}</div></td>
      <td><span className="inline-flex gap-1.5 items-center">{scene&&<SceneIcon kind={scene.kind} className="size-3.5 text-muted-foreground"/>}<span>{typeLabel(event.type)}</span></span><div className="text-[10px] font-mono text-muted-foreground truncate max-w-52" title={event.type}>{event.type}</div></td>
      <td><span>{eventSummary(event)}</span><div className="text-[11px] text-muted-foreground">{formatDate(event.utc_ms)}</div></td>
      <td className="tabular-nums text-xs text-muted-foreground whitespace-nowrap">{coordinate(event.position)}<div>维度 {event.position?.dim!=null?String(event.position.dim):'—'}</div></td>
      <td className="wide-col text-xs">{scene&&annotations[scene.id]?.project||'—'}</td>
      <td><Button variant="ghost" size="icon-sm" aria-label={`查看事件 ${event.seq}：${typeLabel(event.type)}`} onClick={()=>onPick(event)}><ChevronRight/></Button></td>
    </tr>})}
  </tbody></table></div>
}
export function SessionsView({sessions,sceneCounts,matchingCounts,onOpen}:{sessions:Session[];sceneCounts:Map<string,number>;matchingCounts:Map<string,number>;onOpen:(id:string)=>void}){
  return <div className="chronicle-list" aria-label="会话档案列表"><table className="archive-table"><thead><tr><th>开始时间 / 会话</th><th>时长</th><th>记录数</th><th>状态</th><th className="wide-col">关联回放文件</th><th><span className="sr-only">打开</span></th></tr></thead><tbody>{sessions.map(s=><tr key={s.id}>
    <td><button className="font-semibold text-left cursor-pointer hover:underline" onClick={()=>onOpen(s.id)}>{formatDate(s.start)}</button><div className="font-mono text-[11px] text-muted-foreground break-all max-w-64">{s.id}</div></td>
    <td className="tabular-nums whitespace-nowrap">{formatMs(s.duration)}</td><td className="tabular-nums">{s.events.length} 事件<div className="text-xs text-muted-foreground">{matchingCounts.get(s.id)||0}/{sceneCounts.get(s.id)||0} 片段</div></td><td><Badge variant={s.closed?'secondary':'outline'}>{s.closed?'已结束':'未见结束'}</Badge></td>
    <td className="wide-col"><span className="inline-flex items-center gap-1.5"><Film className="size-3.5 text-muted-foreground"/>{s.replayFiles.length} 个</span><div className="font-mono text-[10px] text-muted-foreground max-w-52 truncate" title={s.replayFiles.join('\n')}>{s.replayFiles[0]||'未关联'}</div></td>
    <td><Button size="sm" variant="outline" onClick={()=>onOpen(s.id)}>打开时间轴<ArrowUpRight/></Button></td>
  </tr>)}</tbody></table></div>
}

export function ShotsView({scenes,annotations,selected,bounds,onPick}:{scenes:Scene[];annotations:Annotations;selected:string|null;bounds:ReplayBounds;onPick:(s:Scene)=>void}){
  return <div className="chronicle-list" aria-label="镜头清单"><table className="archive-table"><thead><tr><th>建议片段</th><th>回放文件 / 原始锚点</th><th>候选时间范围</th><th>证据</th><th className="wide-col">项目</th><th><span className="sr-only">查看详情</span></th></tr></thead><tbody>{scenes.map(scene=>{
    const hint=shotSuggestion(scene,bounds)
    return <tr key={scene.id} data-selected={scene.id===selected||undefined}>
      <td><button className="inline-flex items-center gap-2 text-left font-medium cursor-pointer hover:underline" onClick={()=>onPick(scene)}><SceneIcon kind={scene.kind}/>{scene.title}</button><div className="text-xs text-muted-foreground max-w-64 line-clamp-2 mt-1">{scene.summary}</div></td>
      <td><div className="font-mono text-[11px] max-w-56 truncate" title={scene.replayFile||'—'}>{scene.replayFile||'—'}</div><div className="text-xs tabular-nums text-muted-foreground">{formatMs(scene.replayIn,true)} → {formatMs(scene.replayOut,true)}</div></td>
      <td className="font-mono text-xs tabular-nums">{hint?formatMs(hint.in,true)+' → '+formatMs(hint.out,true):'—'}</td>
      <td><Badge variant={scene.evidence==='correlated'?'outline':'secondary'}>{scene.evidence==='correlated'?'关联推断':'客户端观察'}</Badge><div className="text-xs text-muted-foreground">{scene.events.length} 项原始证据</div></td>
      <td className="wide-col text-xs">{annotations[scene.id]?.project||'—'}</td><td><Button variant="ghost" size="icon-sm" aria-label={'查看片段：'+scene.title} onClick={()=>onPick(scene)}><ChevronRight/></Button></td>
    </tr>
  })}</tbody></table></div>
}
