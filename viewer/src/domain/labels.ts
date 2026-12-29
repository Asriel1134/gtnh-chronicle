import { scopeName } from './sceneEvidence'
import type { ChronicleEvent, Scene } from './deriveScenes'
import { blockCoordinate, number, object, readable, str } from './archive'

export const KIND_LABELS:Record<Scene['kind'],string>={production:'生产',storage:'储物',construction:'建设',exploration:'探索',milestone:'里程碑',bookmark:'标记',session:'会话',other:'其他'}
const TYPE_LABELS:Record<string,string>={
  range_mining_observed:'范围开采邻块观察',crafting_transaction_observed:'合成操作观察',crafting_grid_preview_observed:'合成格与结果预览',
  tool_wear_observed:'工具耐久观察',tool_state_observed:'工具状态变化',equipment_observed:'装备状态观察',
  quest_reward_baseline:'奖励领取标志基线',quest_reward_claim_state_observed:'奖励领取标志观察',quest_reward_claim_batch_observed:'奖励领取标志批次',quest_reward_state_observed:'奖励状态观察',
  multiblock_operation_observed:'多方块运行进度观察',multiblock_configuration_observed:'多方块配置观察',machine_diagnostic_observed:'设备诊断观察',
  movement_discontinuity_observed:'移动轨迹断点',location_visit_observed:'区域访问观察',player_health_change_observed:'玩家生命状态变化',player_death_observed:'观察到死亡',player_respawn_observed:'观察到复活',combat_attempt_observed:'战斗尝试观察',combat_target_health_observed:'目标生命状态观察',notable_item_observed:'重要物品可见',

  session_start:'开始记录',session_end:'结束会话',dimension_observed:'所在维度',replay_status:'回放状态',
  container_gui_open_observed:'打开储物界面',container_gui_close_observed:'关闭储物界面',container_slot_baseline_observed:'储物槽位初始快照',container_slot_delta_observed:'储物槽位变化',container_interaction_observed:'储物交互观察',inventory_baseline_rebased:'物品栏基线重新建立',
  machine_gui_open_observed:'打开机器界面',machine_gui_close_observed:'关闭机器界面',
  machine_slot_delta_observed:'机器槽位变化',machine_work_state_observed:'工作开关变化',machine_progress_observed:'加工进度观察',machine_circuit_observed:'编程电路变化',machine_fluid_delta_observed:'流体仓变化',
  machine_visual_state_observed:'机器工作视觉状态',
  inventory_delta_observed:'物品栏变化',inventory_first_observed:'首次观察到物品',
  block_placement_observed:'方块放置',block_removal_observed:'方块移除',block_break_observed:'方块移除',
  multiblock_formed_observed:'多方块结构状态',multiblock_state_observed:'多方块结构状态',multiblock_structure_observed:'多方块结构状态',
  quest_baseline:'任务书初始基线',quest_completion_observed:'任务完成记录',quest_batch_observed:'任务同步批次',quest_chapter_progress_observed:'章节进度',quest_condition_progress_observed:'条件进度',quest_completed:'完成任务',quest_completed_observed:'完成任务',
  route_sample:'路线采样',biome_observed:'观察到生物群系',ore_discovery_observed:'观察到矿物',
  crafting_observed:'合成事件',crafting_callback_observed:'合成回调',craft_observed:'合成事件',achievement_observed:'成就',milestone:'发展里程碑',tech_milestone_observed:'科技里程碑',inventory_stockpile_observed:'库存达到数量阈值',
  manual_bookmark:'手动标记',bookmark:'手动标记',journal_overflow:'日志积压状态',project_label:'项目标记'
}
export const typeLabel=(type:string)=>TYPE_LABELS[type]||(/^container_/.test(type)?'储物观察':/^machine_/.test(type)?'机器观察':/^quest_/.test(type)?'任务观察':/^milestone_/.test(type)?'发展节点':type)
export function machineName(data:Record<string,unknown>){
  const machine=str(data.machine_name)||str(data.display_name)||str(data.block)
  const meta=number(data.machine_meta_id)
  return machine+(meta!==null?` · #${meta}`:'')||'未知机器'
}
export function primaryObject(e:ChronicleEvent){
  const d=e.data
  if(e.type.startsWith('container_'))return str(d.container_name)||({hopper:'漏斗',chest:'箱子',double_chest:'大箱子',drawer_ui:'储物抽屉'} as Record<string,string>)[str(d.container_kind)]||str(d.block)||'储物容器'
  if(e.type.startsWith('machine_')||e.type.startsWith('multiblock_'))return machineName(d)
  if(e.type.startsWith('quest_'))return str(d.quest_name)||str(d.title)||str(d.quest_id)||str(d.chapter_name)
  if(e.type.startsWith('block_'))return str(d.after_name)||str(d.before_name)||str(d.after_block)||str(d.before_block)||str(d.block)
  if(e.type==='crafting_transaction_observed'){const out=object(d.output)?d.output:d;return str(out.display_name)||str(d.display_name)||str(out.item)}
  if(e.type==='range_mining_observed')return str(d.primary_block)||'中心方块'
  if(e.type.startsWith('tool_')||e.type==='equipment_observed'){const current=object(d.after)?d.after:object(d.before)?d.before:{};return str(current.display_name)||str(current.item)||str(d.slot)}
  if(e.type==='route_sample')return ''
  return str(d.display_name)||str(d.name)||str(d.label)||str(d.item)||str(d.block)||str(d.biome_name)||str(d.biome)
}
export function eventSummary(e:ChronicleEvent){
  const d=e.data, name=primaryObject(e)
  if(e.type==='session_start')return str(d.target_pack)||'客户端开始本地记录'
  if(e.type==='session_end')return str(d.cause)||'客户端结束记录'
  if(e.type==='dimension_observed')return `维度：${readable(d.from)} → ${readable(d.to)}`
  if(e.type==='replay_status')return e.replay?.recording?'ReplayMod 已关联':'未关联回放'
  if(e.type==='quest_baseline')return `已同步 ${readable(d.count)} 个历史任务；不算本次完成`
  if(e.type==='machine_slot_delta_observed'||e.type==='machine_fluid_delta_observed'||e.type==='container_slot_delta_observed')return `${name} · ${Array.isArray(d.changes)?d.changes.length:'—'} 个槽位变化`
  if(e.type==='crafting_transaction_observed')return name+' · '+readable(d.callback_count)+' 条回调'+(d.quantity_scope==='observed_net_local_inventory_not_crafting_receipt'?' · 窗口物品栏观察净差 '+readable(d.player_output_net_delta):' · 交付数量未证实')
  if(e.type==='crafting_grid_preview_observed')return '预览可见；未确认取出或合成'
  if(e.type==='range_mining_observed')return name+' · '+readable(d.neighbor_count)+' 个邻块变化样本（不确认归因）'
  if(e.type==='multiblock_operation_observed')return name+' · 有进度观察，不等于产物交付'
  if(e.type==='machine_diagnostic_observed')return name+' · 同步诊断标志（不推断根因）'
  if(e.type==='quest_reward_baseline')return '基线：'+readable(d.claimed_count)+' 个已领取标志；不是本次奖励'
  if(e.type.startsWith('quest_reward_'))return name+' · 领取状态观察，不代表已取得配置奖励'
  if(e.type==='combat_attempt_observed')return '本地尝试，未确认命中'
  if(e.type==='combat_target_health_observed')return '目标生命变化，未确认伤害归属'
  if(e.type==='movement_discontinuity_observed')return '采样断点，原因未确定'
  if(e.type==='location_visit_observed')return '区域格 '+readable(d.cell_x)+', '+readable(d.cell_z)+'（首次在此会话观察）'
  if(e.type==='machine_progress_observed'){const p=number(d.progress_fraction);return name+' · '+(p!==null?(p*100).toFixed(1)+'%':readable(d.progress_ticks)+' / '+readable(d.max_progress_ticks)+' ticks')+'（客户端采样）'}
  if(e.type==='machine_circuit_observed')return name+' · 电路 '+readable(d.previous_circuit_number)+' → '+readable(d.circuit_number)
  if(e.type==='machine_work_state_observed'){const active=d.allowed_to_work??d.work_enabled??d.working_enabled;return name+' · '+(typeof active==='boolean'?(active?'已允许工作':'未允许工作'):'开关状态变化')}
  if(e.type==='machine_visual_state_observed'){
    const active=d.active_visual??d.active
    return `${name} · ${typeof active==='boolean'?(active?'观察到运行':'观察到非运行'):'视觉状态变化'}`
  }
  if(e.type==='inventory_delta_observed'){
    const delta=number(d.delta)
    return `${name} · ${delta===null?'数量变化':(delta>=0?'+':'')+delta}`
  }
  if(e.type==='inventory_baseline_rebased')return '重新建立物品栏观察基线；不计数量变化'
  if(e.type==='inventory_first_observed')return `${name} · ${readable(d.count)}`
  if(e.type.startsWith('block_'))return `${name} · ${blockCoordinate(d)}`
  if(e.type.startsWith('multiblock_'))return `${name} · ${readable(d.structure_formed)}`
  return name||str(d.summary)||typeLabel(e.type)
}
const roleNames:Record<string,string>={input:'输入',output:'输出',circuit:'电路',fuel:'燃料',tool:'工具',storage:'储物',unknown:'未知',machine:'机器槽位',player:'玩家物品栏'}
export function slotRole(value:unknown){return roleNames[str(value)]||str(value)||'未知'}
export const methodLabel=(v:unknown)=>{
  if(v==='replaymod_last_packet')return 'ReplayMod 最近数据包'
  if(v==='replaymod_packet_timestamp')return 'ReplayMod 数据包时间'
  if(typeof v==='string'&&/approx|estimate|wall|elapsed/.test(v))return '近似时间关联'
  if(v==='unlinked'||!v)return '未关联'
  return str(v)
}
export const formatDataKey=(key:string)=>({
  container_kind:'容器类型',container_name:'容器名称',window_id:'界面窗口号',association:'位置关联依据',candidate_block_x:'候选 X（未确认）',candidate_block_y:'候选 Y（未确认）',candidate_block_z:'候选 Z（未确认）',candidate_block_dim:'候选维度（未确认）',inventory_scope:'物品栏采样范围',settle_sample_count:'稳定采样次数',machine_name:'机器名称',machine_tier:'档位',machine_meta_id:'机器编号',machine_kind:'机器类型',recipe_map_key:'支持的配方组',structure_formed:'结构成型',
  active_visual:'工作视觉状态',block_x:'方块 X',block_y:'方块 Y',block_z:'方块 Z',block_dim:'方块维度',
  callback_count:'回调条数',callback_count_semantics:'回调数量口径',quantity_scope:'数量证据范围',player_output_before_count:'输出物品栏之前',player_output_after_count:'输出物品栏之后',player_output_net_delta:'窗口净变化（非制造收据）',formation_transition:'结构状态变化',physical_topology_verified:'物理结构是否已验证',upgrade_confirmed:'升级是否已确认',recipe_check_result_id:'配方检查缓存标志',shutdown_reason_id:'可见关机原因标志',recipient_verified:'领奖人是否验证',reward_definition_scope:'奖励定义范围',display_name:'显示名称',before_count:'变化前数量',count:'数量',delta:'增减数量',evidence:'证据来源',attribution:'归属依据',
  quest_name:'任务名称',quest_id:'任务编号',chapter:'章节',chapter_name:'任务章节',task:'条件',
  target_pack:'整合包版本',source:'来源',reason:'原因',cause:'原因',mode:'模式',capture:'捕获范围'
} as Record<string,string>)[key]||key
export function evidenceNotes(e:ChronicleEvent):string[]{
  const notes=['从本地客户端记录，不等同服务端完整审计。']
  if(e.type.includes('visual_state')||e.type==='machine_work_state_observed')notes.push('工作视觉状态不是加工成功、配方或耗时的证明。')
  if(e.type==='machine_slot_delta_observed'||e.type==='machine_fluid_delta_observed')notes.push('槽位前后变化不一定代表由当前玩家主动搬运，不能单凭差分确认完整配方。')
  if(e.type==='machine_progress_observed')notes.push('计划产物或等待输出仅为客户端同步字段，不代表最终已交付。')
  if(e.type==='multiblock_structure_observed')notes.push('结构成型状态只表示该次客户端观察，不保证其他时段的结构，也不证明加工成功。')
  if(e.type==='quest_chapter_progress_observed'||e.type==='quest_condition_progress_observed')notes.push('任务条件和章节数量来自客户端同步定义与采样，不代表科技阶段完整解锁。')
  if(e.type.startsWith('inventory_'))notes.push('物品栏变化不能单独证明物品的生产来源。','采样范围：'+scopeName(e.data.inventory_scope))
  if(e.type==='inventory_baseline_rebased')notes.push('重建基线不作为新增、消耗或生产证据。')
  if(e.type.startsWith('container_'))notes.push('槽位观察不能证明取放主体、物品来源或去向。',['exact_client_inventory_identity','exact_client_tile_identity'].includes(str(e.data.association))?'此坐标由客户端库存或方块实体身份验证。':e.data.association==='recent_matching_local_click_unverified_position'?'候选坐标仅来自近期点击，未确认该界面绑定到此方块。':'该窗口未绑定已验证的具体方块坐标。')
  if(e.type.startsWith('block_'))notes.push('方块变化与本地交互相关；其他玩家或服务端事件仍可能导致同一变化。')
  if(e.type==='crafting_transaction_observed'||e.type==='crafting_callback_observed'||e.type==='crafting_grid_preview_observed')notes.push('回调报告的是堆叠数量，不可累加为产量。合成格快照与计划结果不证明真实材料消耗或交付。窗口物品栏净变化与独立库存变化可能重复，不能相加。')
  if(e.type==='range_mining_observed')notes.push('中心方块另有普通记录；邻块变化只在可观察范围内采样，归因未确认，不是额外实际掉落。')
  if(e.type.startsWith('quest_reward_'))notes.push('领取标志是客户端同步状态；配置奖励不代表核实了领取人和实际收到的物品。')
  if(e.type==='multiblock_operation_observed'||e.type==='multiblock_configuration_observed'||e.type==='machine_diagnostic_observed')notes.push('同步运行进度、配置或诊断标志不证明物理拓扑、设备升级、产物交付或故障根因。')
  if(e.type.startsWith('movement_')||e.type.startsWith('player_')||e.type.startsWith('combat_'))notes.push('状态、尝试或断点观察不证明死亡、移动、伤害或击杀的原因及归属。')
  if(e.type.startsWith('tool_')||e.type==='equipment_observed')notes.push('装备快照变化不证明修复、升级或损耗的原因。')
  if(e.type==='notable_item_observed')notes.push('重要物品可见不证明战利品或制造来源，不与库存增减相加。')
  if(e.type.includes('baseline'))notes.push('基线只表示已有状态，不属于新完成任务。')
  if(e.type==='ore_discovery_observed')notes.push('只表示客户端观察到该矿物，不保证矿脉类型或完整储量。')
  if(e.type==='route_sample')notes.push('离散采样位置，不是逐帧连续轨迹。')
  if(object(e.data)&&e.data.evidence)notes.push(`记录器标记：${readable(e.data.evidence)}`)
  return notes
}
