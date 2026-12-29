import { useMemo } from 'react'
import type { Scene } from '@/domain/deriveScenes'
import { roleName,scopeName,signedText,summarizeObservations,type ItemFact } from '@/domain/sceneEvidence'
function amount(n:number,unit:ItemFact['unit']){return n.toLocaleString('zh-CN')+(unit==='mB'?' mB':'')}
function itemLabel(item:ItemFact){return item.name}
function ItemName({item}:{item:ItemFact}){return <span title={item.id+(item.meta!==null?' #'+item.meta:'')}>{itemLabel(item)}</span>}
export function SceneObservations({scene}:{scene:Scene}){
 const o=useMemo(()=>summarizeObservations(scene.events),[scene.events])
 const states=scene.events.filter(e=>typeof e.data.active_visual==='boolean').map(e=>Boolean(e.data.active_visual))
 const stops=states.filter((v,i)=>i>0&&!v&&states[i-1]).length
 if(!o.slots.length&&!o.inventory.length&&!o.skippedSlots&&!o.skippedInventory&&!o.roleNetEvents&&!o.unstableTopologyEvents&&!states.length)return null
 const scopes=[...new Set(o.inventory.map(i=>i.scope))]
 return <section className="space-y-3" aria-label="片段观察汇总">
  {!!states.length&&<div className="flex items-center justify-between text-xs"><span className="text-muted-foreground">运行视觉状态</span><span className="font-medium">{stops?stops+' 次运行→未运行':states.at(-1)?'观察到运行':'观察到未运行'}</span></div>}
  {!!stops&&<p className="text-[11px] text-muted-foreground -mt-2">视觉状态变化，不等于配方完成次数。</p>}
  {(o.slots.length>0||o.skippedSlots>0||o.roleNetEvents>0||o.unstableTopologyEvents>0)&&<div><h3 className="text-xs font-semibold text-muted-foreground mb-2">槽位快照累计变化</h3>
   <div className="slot-changes"><table className="observation-table"><thead><tr><th>角色 / 物品</th><th>观察增</th><th>观察减</th></tr></thead><tbody>{o.slots.slice(0,60).map((entry)=><tr key={entry.role+entry.item.key}><td><span className="text-[10px] text-muted-foreground block">{roleName(entry.role)}槽</span><ItemName item={entry.item}/>{entry.baselineSamples>0&&<div className="text-[10px] text-muted-foreground">基线单槽最大 {amount(entry.maxBaselineCount??0,entry.item.unit)}</div>}</td><td className="tabular-nums text-right">{entry.samples?amount(entry.increase,entry.item.unit):'—'}</td><td className="tabular-nums text-right">{entry.samples?amount(entry.decrease,entry.item.unit):'—'}</td></tr>)}</tbody></table></div>
   <p className="text-xs text-muted-foreground mt-2 leading-relaxed">{o.roleNetEvents>0?'2.1 稳定拓扑：按同角色净差累计；角色内重排不重复计量。 ':''}{o.legacySlotEvents>0?'逐槽快照资料未包含同角色净差；可能重复计算重排。 ':''}{o.zeroNetEvents>0?o.zeroNetEvents+' 次同角色无净变化。 ':''}{o.unstableTopologyEvents>0?o.unstableTopologyEvents+' 次拓扑不可比，已排除数量汇总。 ':''}初始占用不计入增减。可能漏过自动化瞬时移动，<b>不是完整产量、配方或手动取放量</b>。{o.slots.length>60?' 此处前 60 项，原始记录仍完整保留。':''}{o.skippedSlots?' '+o.skippedSlots+' 项数量未明。':''}</p>
  </div>}
  {(o.inventory.length>0||o.skippedInventory>0)&&<div><h3 className="text-xs font-semibold text-muted-foreground mb-2">{scene.evidence==='correlated'?'附近关联的':'独立观察的'}物品栏净变化</h3>
    {scopes.map(scope=><div key={scope} className="mb-2"><p className="text-[11px] text-muted-foreground mb-1">{scopeName(scope)}</p><dl className="border-y divide-y divide-border">{o.inventory.filter(a=>a.scope===scope).map(e=><div key={e.item.key} className="flex items-center justify-between gap-2 py-1.5 text-xs"><dt><ItemName item={e.item}/><small className="block text-[10px] text-muted-foreground tabular-nums">观察增 {amount(e.increase,e.item.unit)} / 减 {amount(e.decrease,e.item.unit)}</small></dt><dd className="font-medium tabular-nums">{signedText(e.net)}{e.item.unit==='mB'?' mB':''}</dd></div>)}</dl></div>)}
    <p className="text-xs text-muted-foreground mt-2 leading-relaxed">只合计本片段已观察的增减；不说明由哪台机器生产、由谁搬运。{o.skippedInventory?' '+o.skippedInventory+' 条数量未明。':''}</p>
  </div>}
 </section>
}
