import type { ChronicleEvent } from './deriveScenes'

const obj=(v:unknown):Record<string,unknown>|null=>v&&typeof v==='object'&&!Array.isArray(v)?v as Record<string,unknown>:null
const str=(v:unknown)=>typeof v==='string'&&v.trim()?v.trim().slice(0,240):''
const quantity=(v:unknown):number|null=>typeof v==='number'&&Number.isSafeInteger(v)&&v>=0?v:null
const signed=(v:unknown):number|null=>typeof v==='number'&&Number.isSafeInteger(v)?v:null
export type ItemFact={id:string;name:string;meta:number|null;unit:'item'|'mB';key:string;count:number}
export type SlotObservation={role:string;item:ItemFact;increase:number;decrease:number;net:number;samples:number;baselineSamples:number;maxBaselineCount:number|null}
export type InventoryObservation={scope:string;item:ItemFact;net:number;increase:number;decrease:number;samples:number}
export type Observations={slots:SlotObservation[];inventory:InventoryObservation[];slotChanges:number;slotRoles:string[];skippedSlots:number;skippedInventory:number;roleNetEvents:number;legacySlotEvents:number;unstableTopologyEvents:number;zeroNetEvents:number}
const validRole=(v:unknown)=>str(v)||'unknown'
export const scopeName=(v:unknown)=>v==='main_armor_cursor'?'主物品栏、盔甲栏与光标（稳定采样）':v==='legacy_unspecified'||!v?'旧版物品栏采样（范围未注明，可能含光标暂态）':str(v)||'未知范围'
const scope=(v:unknown)=>str(v)||'legacy_unspecified'
export const roleName=(v:string)=>({input:'输入',output:'输出',circuit:'电路',storage:'储物',fuel:'燃料',tool:'工具',unknown:'用途未知'} as Record<string,string>)[v]||v
export const signedText=(v:number)=>v>0?'+'+v.toLocaleString('zh-CN'):v.toLocaleString('zh-CN')

function item(value:unknown):ItemFact|null|undefined{
  if(value===null)return null
  const d=obj(value)
  if(!d)return undefined
  const fluid=str(d.fluid),id=fluid||str(d.item)||str(d.item_id)||str(d.registry_name)
  const label=str(d.display_name)||str(d.item_name)||str(d.name)||fluid||id
  const count=quantity(fluid?d.amount_mb:d.count)
  // Explicit null means empty; missing/invalid snapshots are unknown, not zero.
  if(!label||count===null)return undefined
  const meta=fluid?null:signed(d.meta)
  const unit=fluid?'mB':'item'
  return {id,name:label,meta,unit,key:JSON.stringify([unit,id||'name:'+label,meta]),count}
}
function sameItem(a:ItemFact,b:ItemFact){return a.key===b.key}
function softMatch(a:ItemFact,b:ItemFact){
  // Compare exact registry + metadata if both snapshots provide them.
  if(a.unit!==b.unit)return false
  if(a.id&&b.id)return a.id===b.id&&((a.meta!==null&&b.meta!==null)?a.meta===b.meta:a.meta===b.meta||(a.name!==a.id&&b.name!==b.id&&a.name===b.name))
  return !!a.name&&a.name===b.name
}
export function eventInventoryFact(event:ChronicleEvent):ItemFact|null{
  const d=event.data
  if(event.type==='inventory_baseline_rebased'||event.type==='inventory_baseline')return null
  const base=item(d)
  if(base)return base
  // Legacy logs can omit count while still giving an exact item + delta.
  // For matching only, a neutral count is acceptable; never used as a slot quantity.
  return item({...d,count:0})??null
}
export type SlotFactMode='none'|'legacy_slots'|'role_net'|'unstable'
export function slotFacts(event:ChronicleEvent):{rows:Array<{role:string;item:ItemFact;delta:number}>;changes:number;skipped:number;mode:SlotFactMode}{
  const rows:Array<{role:string;item:ItemFact;delta:number}>=[]
  let changes=0,skipped=0
  if(!['machine_slot_delta_observed','machine_fluid_delta_observed','container_slot_delta_observed'].includes(event.type))return {rows,changes,skipped,mode:'none'}
  const raw=Array.isArray(event.data.changes)?event.data.changes:[]
  const netRows=event.data.role_net_changes
  // New producer compares the entire visible role topology, preventing same-role
  // reshuffles from inflating gross increase/decrease. Never fall back when an
  // explicit topology marker or aggregate indicates that comparison is unavailable.
  if(event.data.slot_topology_stable===false||('role_net_changes' in event.data&&!Array.isArray(netRows))||(event.data.slot_topology_stable===true&&!Array.isArray(netRows))){
    return {rows,changes:raw.length,skipped:raw.length,mode:'unstable'}
  }
  if(Array.isArray(netRows)){
    for(const value of netRows){
      const v=obj(value)
      if(!v){skipped++;continue}
      const fluid=!!str(v.fluid),before=quantity(fluid?v.before_amount_mb:v.before_count),after=quantity(fluid?v.after_amount_mb:v.after_count)
      const delta=signed(fluid?v.delta_mb:v.delta),identity=item(fluid?{...v,amount_mb:after}:{...v,count:after})
      if(!identity||before===null||after===null||delta===null||after-before!==delta){skipped++;continue}
      if(delta)rows.push({role:validRole(v.role),item:identity,delta})
    }
    return {rows,changes:raw.length,skipped,mode:'role_net'}
  }
  for(const value of raw){
    changes++
    const c=obj(value)
    if(!c){skipped++;continue}
    const role=validRole(c.role),before=item(c.before),after=item(c.after)
    if(before===undefined||after===undefined){skipped++;continue}
    if(before&&after&&sameItem(before,after)){
      const delta=after.count-before.count
      if(delta)rows.push({role,item:after,delta})
    }else{
      if(before&&before.count)rows.push({role,item:before,delta:-before.count})
      if(after&&after.count)rows.push({role,item:after,delta:after.count})
    }
  }
  return {rows,changes,skipped,mode:'legacy_slots'}
}
export function matchingSlotEvidence(event:ChronicleEvent,inv:ChronicleEvent){
  return matchingItemFacts(slotFacts(event).rows.map(row=>row.item),inv)
}
export function matchingItemFacts(items:ItemFact[],inv:ChronicleEvent){
  const target=eventInventoryFact(inv)
  return target!==null&&items.some(fact=>softMatch(fact,target))
}
export function netDelta(event:ChronicleEvent):number|null {
  if(event.type!=='inventory_delta_observed')return null
  const d=event.data,delta=signed(d.delta),before=quantity(d.before_count),after=quantity(d.count)
  if(delta===null)return null
  // Validate when all fields are present; legacy logs can have just delta.
  if(before!==null&&after!==null&&after-before!==delta)return null
  return delta
}
export function summarizeObservations(events:ChronicleEvent[]):Observations{
  const slots=new Map<string,SlotObservation>(),inventory=new Map<string,InventoryObservation>()
  let slotChanges=0,skippedSlots=0,skippedInventory=0,roleNetEvents=0,legacySlotEvents=0,unstableTopologyEvents=0,zeroNetEvents=0
  const slotRoles=new Set<string>()
  function getSlot(role:string,identity:ItemFact){
    const key=JSON.stringify([role,identity.key])
    const a=slots.get(key)??{role,item:identity,increase:0,decrease:0,net:0,samples:0,baselineSamples:0,maxBaselineCount:null}
    slots.set(key,a);return a
  }
  for(const event of events){
    const f=slotFacts(event);slotChanges+=f.changes;skippedSlots+=f.skipped
    if(f.mode==='role_net'){roleNetEvents++;if(!f.rows.length&&!f.skipped)zeroNetEvents++}
    else if(f.mode==='unstable')unstableTopologyEvents++
    else if(f.mode==='legacy_slots')legacySlotEvents++
    if(f.changes&&Array.isArray(event.data.changes))for(const raw of event.data.changes){const c=obj(raw);if(c)slotRoles.add(validRole(c.role))}
    for(const row of f.rows){
      const a=getSlot(row.role,row.item)
      a.increase+=Math.max(0,row.delta);a.decrease+=Math.max(0,-row.delta);a.net+=row.delta;a.samples++
    }
    if(event.type==='machine_slot_baseline_observed'||event.type==='container_slot_baseline_observed'||event.type==='container_interaction_observed'){
      const snapshots=[...(Array.isArray(event.data.slots)?event.data.slots:[]),...(Array.isArray(event.data.fluid_slots)?event.data.fluid_slots:[]),...(Array.isArray(event.data.initial_drawers)?event.data.initial_drawers:[])]
      for(const raw of snapshots){
        const c=obj(raw);if(!c)continue
        const stack=item(c.stack);if(!stack)continue
        const a=getSlot(validRole(c.role),stack);a.baselineSamples++;a.maxBaselineCount=Math.max(a.maxBaselineCount??0,stack.count)
      }
    }
    if(event.type==='inventory_delta_observed'){
      const item=eventInventoryFact(event),delta=netDelta(event),group=scope(event.data.inventory_scope)
      if(!item||delta===null){skippedInventory++;continue}
      const key=JSON.stringify([group,item.key])
      const a=inventory.get(key)??{item,scope:group,net:0,increase:0,decrease:0,samples:0}
      a.net+=delta;a.increase+=Math.max(0,delta);a.decrease+=Math.max(0,-delta);a.samples++
      inventory.set(key,a)
    }
  }
  const roleOrder=['input','output','storage','fuel','circuit','tool','unknown']
  const order=(s:string)=>roleOrder.indexOf(s)<0?99:roleOrder.indexOf(s)
  return {slots:[...slots.values()].sort((a,b)=>order(a.role)-order(b.role)||a.item.name.localeCompare(b.item.name,'zh-CN')||a.item.key.localeCompare(b.item.key)),inventory:[...inventory.values()].sort((a,b)=>Math.abs(b.net)-Math.abs(a.net)||a.item.name.localeCompare(b.item.name,'zh-CN')),slotChanges,slotRoles:[...slotRoles],skippedSlots,skippedInventory,roleNetEvents,legacySlotEvents,unstableTopologyEvents,zeroNetEvents}
}
export function slotCaption(o:Observations):string{
  const parts:string[]=[]
  if(o.slotChanges||o.roleNetEvents||o.unstableTopologyEvents){
    const changed=o.slots.filter(s=>s.samples>0),facts=changed.slice(0,4).map(s=>roleName(s.role)+'槽 '+s.item.name+(s.increase?' 增 '+s.increase:'')+(s.decrease?' 减 '+s.decrease:'')+(s.item.unit==='mB'?' mB':''))
    parts.push(o.slotChanges+' 项槽位快照变化'+(facts.length?'：'+facts.join('；'):o.slotRoles.length?'（'+o.slotRoles.map(roleName).join('、')+'）':'')+(changed.length>facts.length?' 等 '+changed.length+' 项':'')+(o.skippedSlots?'（'+o.skippedSlots+' 项数量未明）':'')+'（观察累计，非完整产量或搬运明细）')
  }
  if(o.roleNetEvents)parts.push('其中 '+o.roleNetEvents+' 次按同角色净差累计'+(o.zeroNetEvents?'；'+o.zeroNetEvents+' 次同角色无净变化':'')+'，同角色重排不计')
  if(o.legacySlotEvents)parts.push(o.legacySlotEvents+' 次仅有逐槽快照，无法消除同角色重排')
  if(o.unstableTopologyEvents)parts.push(o.unstableTopologyEvents+' 次槽位拓扑不可比，未统计数量')
  const occupied=o.slots.filter(s=>s.baselineSamples>0&&s.maxBaselineCount!==null)
  if(occupied.length){
    const facts=occupied.slice(0,3).map(s=>roleName(s.role)+'槽 '+s.item.name+' 单槽基线最大样本 '+s.maxBaselineCount+(s.item.unit==='mB'?' mB':''))
    parts.push('另有初始占用：'+facts.join('；')+(occupied.length>facts.length?' 等':'')+'（不计入增减）')
  }
  return parts.join('；')
}
export function inventoryCaption(o:Observations,correlated:boolean):string{
  if(!o.inventory.length)return ''
  const scopes=[...new Set(o.inventory.map(a=>a.scope))]
  const groups=scopes.map(scope=>{
    const entries=o.inventory.filter(x=>x.scope===scope&&x.net!==0),facts=entries.slice(0,4)
    return (facts.length?facts.map(a=>a.item.name+' '+signedText(a.net)+(a.item.unit==='mB'?' mB':'')+'［观察增 '+a.increase+' / 减 '+a.decrease+'］').join('、'):'数量正负变化相抵')+(entries.length>facts.length?' 等':'')+'（'+scopeName(scope)+'）'
  })
  return (correlated?'附近关联的':'')+'本片段物品栏已观察净变化：'+groups.join('；')+'；不能证明来源、真实配方或实际搬运量'
}
