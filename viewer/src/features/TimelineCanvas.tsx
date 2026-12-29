import { forwardRef, useEffect, useId, useImperativeHandle, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { Button } from '@/components/ui/button'
import { SceneIcon } from './icons'
import { formatMs, formatDate, type Annotations, type Session } from '@/domain/archive'
import { KIND_LABELS } from '@/domain/labels'
import type { Scene } from '@/domain/deriveScenes'
import { cn } from '@/lib/utils'

type Point={x:number;y:number}
type Camera=Point&{s:number}
type Tile={scene:Scene;x:number;y:number}
type Edge={from:Tile;to:Tile}
type Group={id:string;title:string;caption:string;y:number}
type Diagram={width:number;height:number;tiles:Tile[];edges:Edge[];groups:Group[]}
export interface CameraHandle{fit():void;zoom(factor:number):void;reset():void}
const W=226,H=96,GX=38,GY=35,HEADER=49,SESSION_GAP=38
const clamp=(n:number,a:number,b:number)=>Math.min(b,Math.max(a,n))
function makeDiagram(scenes:Scene[],sessions:Session[]):Diagram{
  const groups=new Map<string,Scene[]>()
  const byId=new Map(sessions.map(s=>[s.id,s]))
  for(const scene of scenes){const group=groups.get(scene.session);if(group)group.push(scene);else groups.set(scene.session,[scene])}
  const columns=Math.min(4,Math.max(1,...[...groups.values()].map(g=>g.length)))
  const width=columns*W+(columns-1)*GX
  let y=0
  const tiles:Tile[]=[],edges:Edge[]=[],headers:Group[]=[]
  for(const [session,group] of groups){
    const meta=byId.get(session),rows=Math.ceil(group.length/columns)
    headers.push({id:session,title:meta?formatDate(meta.start):session,caption:`${group.length} 个片段 · ${meta?formatMs(meta.duration):'—'} · ${meta?.closed?'已结束':'未见结束'}`,y})
    const gTiles:Tile[]=[]
    for(const [index,scene] of group.entries()){
      const row=Math.floor(index/columns),col=row%2?columns-1-index%columns:index%columns
      const tile={scene,x:col*(W+GX),y:y+HEADER+row*(H+GY)}
      if(gTiles.length)edges.push({from:gTiles[gTiles.length-1],to:tile})
      gTiles.push(tile);tiles.push(tile)
    }
    y+=HEADER+rows*H+(rows-1)*GY+SESSION_GAP
  }
  return {width,height:Math.max(1,y-SESSION_GAP),tiles,edges,groups:headers}
}
function wire({from:a,to:b}:Edge){
  if(a.y===b.y){
    const dir=b.x>a.x?1:-1,x=a.x+(dir>0?W:0),ex=b.x+(dir>0?0:W),y=a.y+H/2
    return `M${x} ${y} H${ex}`
  }
  const x=a.x+W/2,sy=a.y+H,ey=b.y,ex=b.x+W/2,mid=(sy+ey)/2
  return `M${x} ${sy} V${mid} H${ex} V${ey}`
}
export const TimelineCanvas=forwardRef<CameraHandle,{scenes:Scene[];sessions:Session[];selected:string|null;annotations:Annotations;onPick:(id:string)=>void;onZoom:(pct:number)=>void}>(function TimelineCanvas({scenes,sessions,selected,annotations,onPick,onZoom},ref){
  const diagram=useMemo(()=>makeDiagram(scenes,sessions),[scenes,sessions])
  const marker=useId()
  const root=useRef<HTMLDivElement>(null)
  const pointer=useRef<{id:number;x:number;y:number}|null>(null)
  const [camera,setCamera]=useState<Camera>({x:20,y:20,s:1})
  const cameraRef=useRef(camera);cameraRef.current=camera
  const diagramRef=useRef(diagram);diagramRef.current=diagram
  const layoutKey=diagram.width+':'+diagram.height+':'+diagram.tiles.map(tile=>tile.scene.id).join('|')
  function fit(initial=false){
    const r=root.current?.getBoundingClientRect();if(!r)return
    const d=diagramRef.current
    const fitScale=clamp(Math.min((r.width-48)/d.width,(r.height-48)/d.height),.16,1.2)
    const s=initial?Math.max(Math.min(1,fitScale),Math.min(.82,(r.width-24)/d.width)):fitScale
    setCamera({s,x:Math.max(24,(r.width-d.width*s)/2),y:Math.max(24,(r.height-d.height*s)/2)})
  }
  function zoom(factor:number,px?:number,py?:number){
    const r=root.current?.getBoundingClientRect();if(!r)return
    const x=px??r.width/2,y=py??r.height/2
    setCamera(old=>{const s=clamp(old.s*factor,.14,3);return {s,x:x-(x-old.x)*s/old.s,y:y-(y-old.y)*s/old.s}})
  }
  useImperativeHandle(ref,()=>({fit:()=>fit(),zoom,reset:()=>zoom(1/cameraRef.current.s)}))
  useLayoutEffect(()=>fit(true),[layoutKey])
  useLayoutEffect(()=>{onZoom(Math.round(camera.s*100))},[camera.s,onZoom])
  // Maintain a stable camera across inspector resizing; only ensure selection stays visible.
  useLayoutEffect(()=>{
    const element=root.current;if(!element)return
    let last=element.getBoundingClientRect()
    const observer=new ResizeObserver(()=>{
      const next=element.getBoundingClientRect()
      if(next.width===last.width&&next.height===last.height)return
      const target=selected?diagramRef.current.tiles.find(t=>t.scene.id===selected):undefined
      const dw=next.width-last.width,dh=next.height-last.height
      setCamera(c=>{
        const d=diagramRef.current
        // If the old viewport showed the complete diagram, keep it fully framed
        // when opening the inspector; don't reset a deliberately panned camera.
        const wasFit=c.x>=0&&c.y>=0&&c.x+d.width*c.s<=next.width-dw+2&&c.y+d.height*c.s<=next.height-dh+2
        if(wasFit&&next.width>0&&next.height>0){
          const s=clamp(Math.min(c.s,(next.width-40)/d.width,(next.height-40)/d.height),.14,3)
          return {s,x:Math.max(20,(next.width-d.width*s)/2),y:Math.max(20,(next.height-d.height*s)/2)}
        }
        let x=c.x+dw/2,y=c.y+dh/2
        if(target){
          const tx=x+target.x*c.s,ty=y+target.y*c.s
          if(tx<8||tx+W*c.s>next.width-8)x=(next.width-W*c.s)/2-target.x*c.s
          if(ty<8||ty+H*c.s>next.height-8)y=(next.height-H*c.s)/2-target.y*c.s
        }
        return {s:c.s,x,y}
      })
      last=next
    })
    observer.observe(element);return ()=>observer.disconnect()
  },[selected])
  useEffect(()=>{
    const el=root.current;if(!el)return
    function wheel(e:WheelEvent){e.preventDefault();const r=el!.getBoundingClientRect();zoom(Math.exp(-e.deltaY*.0015),e.clientX-r.left,e.clientY-r.top)}
    el.addEventListener('wheel',wheel,{passive:false})
    return()=>el.removeEventListener('wheel',wheel)
  },[])
  const spacing=24*camera.s*(camera.s<.55?2:1)
  return <div ref={root} className="chronicle-canvas graph-stage paper-dots" aria-label="发展时间轴画布" tabIndex={0}
    style={{backgroundSize:`${spacing}px ${spacing}px`,backgroundPosition:`${camera.x}px ${camera.y}px`}}
    onKeyDown={e=>{
      if(e.target!==root.current)return
      if(e.key==='Home'){e.preventDefault();fit(false)}
      else if(['+','=','-'].includes(e.key)){e.preventDefault();zoom(e.key==='-'?1/1.2:1.2)}
      else if(['ArrowLeft','ArrowRight','ArrowUp','ArrowDown'].includes(e.key)){e.preventDefault();setCamera(c=>({...c,x:c.x+(e.key==='ArrowLeft'?36:e.key==='ArrowRight'?-36:0),y:c.y+(e.key==='ArrowUp'?36:e.key==='ArrowDown'?-36:0)}))}
    }}
    onAuxClick={e=>{if(e.button===1)e.preventDefault()}}
    onPointerDown={e=>{if(e.button>1||(e.button===0&&(e.target as Element).closest('button')))return;e.preventDefault();root.current?.focus({preventScroll:true});e.currentTarget.setPointerCapture(e.pointerId);pointer.current={id:e.pointerId,x:e.clientX,y:e.clientY}}}
    onPointerMove={e=>{const p=pointer.current;if(!p||p.id!==e.pointerId)return;const dx=e.clientX-p.x,dy=e.clientY-p.y;p.x=e.clientX;p.y=e.clientY;setCamera(c=>({...c,x:c.x+dx,y:c.y+dy}))}}
    onPointerUp={()=>{pointer.current=null}}
    onLostPointerCapture={()=>{pointer.current=null}}>
    <div className="absolute left-0 top-0 origin-top-left" style={{width:diagram.width,height:diagram.height,transform:`translate(${camera.x}px,${camera.y}px) scale(${camera.s})`}}>
      <svg className="pointer-events-none absolute inset-0 overflow-visible" width={diagram.width} height={diagram.height} aria-hidden><defs><marker id={marker} markerWidth="5" markerHeight="5" refX="4.2" refY="2.5" orient="auto"><path d="M0 0L5 2.5L0 5Z" fill="var(--muted-foreground)"/></marker></defs>{diagram.edges.map(edge=><path key={edge.from.scene.id+'→'+edge.to.scene.id} d={wire(edge)} fill="none" stroke="var(--muted-foreground)" opacity=".56" strokeWidth="1.25" markerEnd={`url(#${marker})`}/>)}</svg>
      {diagram.groups.map(group=><div key={group.id} className="absolute flex h-10 items-center gap-2 border-b border-border px-1" style={{left:0,top:group.y,width:diagram.width}}><b className="text-sm tabular-nums">{group.title}</b><span className="ml-auto text-xs text-muted-foreground">{group.caption}</span></div>)}
      {diagram.tiles.map(tile=>{
        const {scene}=tile,note=annotations[scene.id]
        return <Button key={scene.id} variant="outline" className={cn('chronicle-node absolute justify-start gap-2.5 px-3 text-left',selected===scene.id&&'selected-node')} style={{left:tile.x,top:tile.y,width:W,height:H}} data-scene-id={scene.id} title={scene.title} aria-pressed={selected===scene.id} onClick={()=>onPick(scene.id)}>
          <span className="scene-glyph"><SceneIcon kind={scene.kind} className="size-[18px]"/></span>
          <span className="flex min-w-0 flex-1 flex-col gap-1">
            <small className="text-[0.67rem] leading-none font-normal text-muted-foreground truncate">{KIND_LABELS[scene.kind]} <span className="mx-0.5">·</span> {scene.events.length} 项{note?.project?' · '+note.project:''}</small>
            <strong className="line-clamp-2 whitespace-normal break-words text-[0.8125rem] leading-[1.05rem] font-semibold">{scene.title}</strong>
            <small className="truncate text-xs font-normal text-muted-foreground tabular-nums">{formatMs(scene.replayIn??scene.startMs,true)} {scene.evidence==='correlated'?'· 关联推断':scene.replayFile?'· 回放':'· 会话'}</small>
          </span>
        </Button>
      })}
    </div>
  </div>
})
