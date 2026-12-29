import { useMemo } from 'react'
import { number } from '@/domain/archive'
import type { Scene } from '@/domain/deriveScenes'
export function RouteTrace({scene}:{scene:Scene}){
  const path=useMemo(()=>scene.events.flatMap(e=>{
    if(e.type!=='route_sample')return []
    const x=number(e.position?.x),z=number(e.position?.z)
    return x==null||z==null?[]:[{x,z,break:e.data.new_segment===true||Boolean(e.data.gap)}]
  }),[scene])
  if(path.length<1)return null
  const w=260,h=138,pad=13
  let minX=Infinity,maxX=-Infinity,minZ=Infinity,maxZ=-Infinity
  for(const p of path){minX=Math.min(minX,p.x);maxX=Math.max(maxX,p.x);minZ=Math.min(minZ,p.z);maxZ=Math.max(maxZ,p.z)}
  const scale=Math.min((w-2*pad)/Math.max(1,maxX-minX),(h-2*pad)/Math.max(1,maxZ-minZ))
  const px=(x:number)=>(w-(maxX-minX)*scale)/2+(x-minX)*scale
  const pz=(z:number)=>(h-(maxZ-minZ)*scale)/2+(z-minZ)*scale
  return <section><h3 className="text-xs font-semibold text-muted-foreground mb-2">移动轨迹采样 · X / Z</h3>
    <svg viewBox={`0 0 ${w} ${h}`} className="w-full border border-border rounded-md" aria-label="实际移动采样位置；不连接跳跃或传送间隔">
      {path.map((p,i)=>i&&!p.break?<line key={'line'+i} x1={px(path[i-1].x)} y1={pz(path[i-1].z)} x2={px(p.x)} y2={pz(p.z)} stroke="var(--muted-foreground)" strokeWidth="1" strokeDasharray="2 3"/>:null)}
      {path.map((p,i)=><circle key={i} cx={px(p.x)} cy={pz(p.z)} r={i===0||i===path.length-1?3.3:2} fill="var(--foreground)"><title>{p.x}, {p.z}</title></circle>)}
      <text x="8" y="13" fill="var(--muted-foreground)" fontSize="9">Z ↓　X →</text>
    </svg><p className="text-xs text-muted-foreground mt-2">{path.length} 个已观察点；虚线仅供视觉连接，不代表实际行走路线。</p>
  </section>
}
