import type { ChronicleEvent } from '@/domain/deriveScenes'
import { object,readable,coordinate,str } from '@/domain/archive'
function H({children}:{children:React.ReactNode}){return <h3 className="text-xs font-semibold text-muted-foreground mb-2">{children}</h3>}
function StackList({values}:{values:unknown[]}){
 return <div className="divide-y border-y">{values.slice(0,100).map((value,i)=><div className="py-1.5 text-xs flex items-start justify-between gap-2" key={i}>{object(value)?<><span>{value.row!=null?'('+readable(value.row)+','+readable(value.column)+') ':value.slot!=null?'#'+readable(value.slot)+' ':''}{readable(value.display_name??value.item??value.fluid??value.name??value.reward_type??value.field??value)}</span><span className="tabular-nums text-right">{value.configured_count!=null?'配置 × '+readable(value.configured_count):value.count!=null?'× '+readable(value.count):value.before!=null||value.after!=null?readable(value.before)+' → '+readable(value.after):''}</span></>:<span>{readable(value)}</span>}</div>)}</div>
}
function Grid({label,values}:{label:string;values:unknown}){
 if(!Array.isArray(values))return null
 return <details className="mt-2"><summary className="cursor-pointer font-medium text-xs">{label} · {values.length} 项</summary><StackList values={values}/></details>
}
export function ExtendedEvidence({event}:{event:ChronicleEvent}){
 const d=event.data
 if(event.type==='crafting_transaction_observed'||event.type==='crafting_grid_preview_observed'||event.type==='crafting_callback_observed'){
  const out=object(d.output)?d.output:object(d.result_preview)?d.result_preview:d
  return <section className="space-y-2"><H>{event.type==='crafting_grid_preview_observed'?'合成界面预览（未交付）':'合成操作、物品栏和材料格'}</H>
    <div className="text-sm font-medium">{readable(out.display_name??d.display_name??out.item)}</div>
    {Array.isArray(d.callback_reported_counts)&&<p className="text-xs">回调堆叠样本：{readable(d.callback_reported_counts)}（不可累加为新增量）</p>}
    {event.type==='crafting_callback_observed'&&<p className="text-xs">回调报告堆叠：{readable(d.count)}；不是实际新增数。</p>}
    {d.quantity_scope==='observed_net_local_inventory_not_crafting_receipt'&&<div className="border-y py-2"><p className="text-xs text-muted-foreground">该操作窗口的物品栏净变化（非合成收据）</p><p className="font-mono tabular-nums">{readable(d.player_output_before_count)} → {readable(d.player_output_after_count)} / 净 {readable(d.player_output_net_delta)}</p><p className="text-xs text-muted-foreground">与独立物品栏事件可能重叠，不能相加。</p></div>}
    {d.quantity_scope==='unknown_callback_report_only'&&<p className="text-xs text-muted-foreground">实际新增数量无法由回调确认。</p>}
    <Grid label="初始材料格" values={d.input_grid_before}/><Grid label="首回调材料格" values={d.input_grid_at_first_callback}/><Grid label="末回调材料格" values={d.input_grid_at_last_callback}/><Grid label="结束材料格" values={d.input_grid_after}/><Grid label="材料格变化" values={d.input_grid_changes}/><Grid label="显示中的材料格" values={d.input_grid}/>
    <p className="text-xs text-muted-foreground">均为可见界面快照，不推断实际消耗、配方或完成次数。</p>
  </section>
 }
 if(event.type==='range_mining_observed')return <section><H>范围邻块变化（非确认开采数量）</H><div className="text-xs space-y-1"><p>工具：{readable(d.tool)} · 中心方块：{readable(d.primary_block)}</p><p>平面 {readable(d.plane)} · 邻块变化样本 {readable(d.neighbor_count)}；中心方块另有记录。</p></div>{Array.isArray(d.neighbor_changes)&&<details className="mt-2"><summary className="cursor-pointer text-xs">查看邻块变化</summary><div className="divide-y border-y">{d.neighbor_changes.slice(0,100).map((v,i)=><p className="text-xs py-1" key={i}>{object(v)?coordinate({x:v.block_x,y:v.block_y,z:v.block_z})+' · '+readable(v.before_block)+' → '+readable(v.after_block):readable(v)}</p>)}</div></details>}</section>
 if(event.type.startsWith('quest_reward_'))return <section className="space-y-2"><H>奖励领取状态与配置定义</H><p className="text-xs text-muted-foreground">标志：{readable(d.previous_claim_state)} → {readable(d.claim_state)}。配置奖励不等于已领取，领取人未确认。</p>{Array.isArray(d.reward_definitions)&&<details><summary className="cursor-pointer text-xs">配置奖励定义（非收到物品）</summary>{d.reward_definitions.map((v,i)=><div key={i} className="py-2 border-b text-xs">{object(v)?<><b>{readable(v.reward_type)}</b>{Array.isArray(v.items)&&<StackList values={v.items}/>}<Grid label="可选奖励（不确认实际选择）" values={v.choices}/></>:readable(v)}</div>)}</details>}</section>
 if(event.type==='equipment_observed'||event.type.startsWith('tool_'))return <section><H>装备槽位观察</H><p className="text-xs">{readable(d.slot)}：{readable(d.transition)}</p>{object(d.before)&&<div className="mt-2 text-xs"><b>之前</b><StackList values={[d.before]}/></div>}{object(d.after)&&<div className="mt-2 text-xs"><b>之后</b><StackList values={[d.after]}/></div>}<p className="text-xs text-muted-foreground mt-1">状态变化不确认修复、升级或损耗原因。</p></section>
 if(event.type==='multiblock_configuration_observed'||event.type==='machine_diagnostic_observed'||event.type==='multiblock_operation_observed')return <section><H>同步配置 / 运行诊断观察</H><p className="text-xs text-muted-foreground">可见标志与进度不能证明物理拓扑、实际产物或故障根因。</p>{Array.isArray(d.changes)&&<StackList values={d.changes}/>}<Grid label="维护工具缺失标志" values={d.maintenance_tools_missing}/><Grid label="结构错误标志" values={d.structure_error_ids}/>{Array.isArray(d.structure_error_details)&&<details className="mt-2"><summary className="cursor-pointer text-xs">同步错误方位与期望方块键</summary><div className="divide-y border-y">{d.structure_error_details.slice(0,16).map((v,i)=><div key={i} className="py-2 text-xs">{object(v)?<><b>{readable(v.structure_error_id??v.translation_key)}</b><p className="tabular-nums text-muted-foreground">{coordinate({x:v.error_x,y:v.error_y,z:v.error_z})}</p>{Array.isArray(v.expected_block_keys)&&<p className="break-all">{readable(v.expected_block_keys)}</p>}</>:readable(v)}</div>)}</div><p className="text-xs text-muted-foreground mt-1">坐标和方块键来自客户端同步错误信息，不是对整个多方块世界结构的扫描。可能截断。</p></details>}</section>
 if(event.type==='movement_discontinuity_observed')return <section><H>移动采样断点</H><p className="text-xs">{coordinate(object(d.from)?d.from:null)} → {coordinate(object(d.to)?d.to:null)}</p><p className="text-xs text-muted-foreground">原因未确认（可能传送、维度切换或校正），不补画连续路径。</p></section>
 return null
}
