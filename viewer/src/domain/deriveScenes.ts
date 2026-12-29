import { eventInventoryFact,inventoryCaption,matchingItemFacts,slotCaption,slotFacts,summarizeObservations,type ItemFact } from './sceneEvidence'
/**
 * Chronicle Studio 2: turn *observations* into a cue sheet, not a recipe oracle.
 * All state is local to one import. Replay segment changes, dimensions, discontinuities and
 * ambiguity are hard boundaries. Every scene retains the original evidence.
 */
export interface ChronicleEvent {
  v:2; session:string; seq:number; type:string; utc_ms:number; session_ms:number;
  position?:Record<string,unknown>|null; replay?:Record<string,unknown>|null;
  data:Record<string,unknown>;
}
export type Kind='production'|'storage'|'construction'|'exploration'|'milestone'|'bookmark'|'session'|'other';
export interface Scene {
  id:string;session:string;kind:Kind;title:string;summary:string;evidence:'observed'|'correlated';
  events:ChronicleEvent[];startMs:number;endMs:number;replayFile:string|null;replayIn:number|null;replayOut:number|null;
}
type Point={x:number;y:number;z:number};
type Work=Scene & {group:string;boundary:number;anchor:Point|null;lastMachineMs:number;machine:boolean};
const num=(n:unknown):n is number=>typeof n==='number'&&Number.isFinite(n);
const str=(...x:unknown[]):string=>{for(const v of x)if(typeof v==='string'&&v.trim())return v.trim().slice(0,180);return ''};
const obj=(x:unknown):Record<string,unknown> => x&&typeof x==='object'&&!Array.isArray(x)?x as Record<string,unknown>:{};
function xyz(e:ChronicleEvent,block=false):Point|null {
  const o=block?e.data:(e.position||{}); const p=block?'block_':'';
  const x=o[p+'x'],y=o[p+'y'],z=o[p+'z'];return num(x)&&num(y)&&num(z)?{x,y,z}:null;
}
const distance=(a:Point,b:Point)=>Math.hypot(a.x-b.x,a.y-b.y,a.z-b.z);
const storage=(t:string)=>t.startsWith('container_');
const crafting=(t:string)=>t==='crafting_callback_observed'||t==='crafting_transaction_observed'||t==='craft_observed';
const inventory=(t:string)=>t==='inventory_delta_observed'||t==='inventory_first_observed'||t==='inventory_stockpile_observed'||t==='inventory_stack_milestone'||t==='inventory_quantity_milestone';
function kind(t:string):Kind {
  if(t==='bookmark')return 'bookmark';
  if(storage(t))return 'storage';
  if(t.startsWith('machine_')||t.startsWith('multiblock_')||inventory(t)||t.startsWith('craft'))return 'production';
  if(t.startsWith('block_')||t.startsWith('construction_')||t==='range_mining_observed')return 'construction';
  if(/^(route_|biome_|ore_|dimension_|movement_|location_|combat_|player_health_|player_death_|player_respawn_)/.test(t))return 'exploration';
  if(t==='quest_baseline'||t==='quest_reward_baseline'||(t==='inventory_baseline'||t==='inventory_baseline_rebased')||t==='achievement_baseline'||t.startsWith('session_')||t==='replay_status')return 'session';
  if(/^(quest_|tech_|achievement_|tool_|equipment_|notable_item_)/.test(t))return 'milestone';
  return 'other';
}
const labels:Record<string,string>={range_mining_observed:'范围开采邻块观察',crafting_transaction_observed:'合成操作观察',tool_wear_observed:'工具耐久观察',tool_state_observed:'工具状态变化',equipment_observed:'装备状态观察',quest_reward_baseline:'奖励领取基线',quest_reward_claim_state_observed:'奖励领取标志观察',quest_reward_state_observed:'奖励状态观察',quest_reward_claim_batch_observed:'奖励领取标志批次',multiblock_operation_observed:'多方块运行进度观察',multiblock_configuration_observed:'多方块配置观察',machine_diagnostic_observed:'设备诊断观察',movement_discontinuity_observed:'移动轨迹断点',location_visit_observed:'区域访问观察',player_health_change_observed:'生命状态变化',player_death_observed:'观察到死亡',player_respawn_observed:'观察到复活',combat_attempt_observed:'战斗尝试观察',combat_target_health_observed:'目标生命状态观察',notable_item_observed:'重要物品可见',session_start:'开始游玩', session_end:'离开游戏',replay_status:'回放连接状态',
 quest_baseline:'任务进度基线',inventory_baseline:'背包基线',inventory_baseline_rebased:'物品栏基线重新建立',achievement_baseline:'成就基线',
 quest_completion_observed:'任务完成记录',quest_batch_observed:'任务同步',tech_milestone_observed:'科技里程碑',
 achievement_observed:'成就记录',dimension_observed:'进入维度',dimension_changed:'切换维度',
 quest_chapter_progress_observed:'任务章节进度',quest_condition_progress_observed:'任务条件进度',crafting_callback_observed:'本地合成回调',inventory_stockpile_observed:'背包库存阈值',
 machine_baseline_observed:'首次观察机器状态',machine_slot_baseline_observed:'机器槽位基线',
 multiblock_structure_observed:'多方块结构状态',machine_fluid_delta_observed:'机器流体槽变化',machine_circuit_observed:'配置电路变化',
 container_gui_open_observed:'打开储物界面',container_gui_close_observed:'关闭储物界面',container_slot_baseline_observed:'储物槽位初始快照',container_slot_delta_observed:'储物槽位变化',container_interaction_observed:'储物交互观察',
 machine_gui_open_observed:'打开机器界面',machine_gui_close_observed:'关闭机器界面',
 machine_slot_delta_observed:'机器槽位变化',machine_work_state_observed:'工作开关变化',
 machine_visual_state_observed:'运行状态',machine_progress_observed:'加工进度',
 inventory_delta_observed:'背包数量变化',inventory_first_observed:'背包首次观察',
 route_sample:'移动轨迹',biome_observed:'群系观察',ore_discovery_observed:'矿石观察',
 block_placement_observed:'放置方块',block_removal_observed:'拆除方块',bookmark:'手动书签'};
export const eventTitle=(t:string)=>labels[t]||t;
const isMachine=(t:string)=>t.startsWith('machine_')||t.startsWith('multiblock_');
const file=(e:ChronicleEvent)=>e.replay?.recording===true&&num(e.replay?.replay_ms)&&e.replay.replay_ms>=0?(str(e.replay?.replay_file)||null):null;
const machineName=(e:ChronicleEvent)=>str(e.data.machine_name,e.data.machine_display_name,e.data.display_name)||(num(e.data.machine_meta_id)?'GT 设备 #'+e.data.machine_meta_id:'设备');
function craftOutput(e:ChronicleEvent){const output=obj(e.data.output);return Object.keys(output).length?output:e.data;}
function craftFact(e:ChronicleEvent){return eventInventoryFact({...e,data:craftOutput(e)});}
function latest<T>(a:T[], match:(x:T)=>boolean):T|undefined {for(let i=a.length-1;i>=0;i--)if(match(a[i]))return a[i];return undefined;}
function caption(s:Work):void {
 const es=s.events, first=es[0], d=first.data;
 const mc=es.find(e=>isMachine(e.type)),inv=es.filter(e=>inventory(e.type)), slots=es.filter(e=>e.type==='machine_slot_delta_observed'||e.type==='machine_fluid_delta_observed');
 const store=es.find(e=>storage(e.type));
 const crafts=es.filter(e=>crafting(e.type));
 const observations=summarizeObservations(es);
 const place=es.filter(e=>e.type==='block_placement_observed').length,remove=es.filter(e=>e.type==='block_removal_observed').length;
 if(mc){
   s.title=machineName(mc)+' · '+(slots.length?'槽位变化':es.some(e=>e.type.includes('gui_'))?'界面操作':'运行观察');
   const notes:string[]=[];
   const a=es.filter(e=>typeof e.data.active_visual==='boolean'); if(a.length){
     const states=a.map(e=>Boolean(e.data.active_visual)),stops=states.filter((v,i)=>i>0&&!v&&states[i-1]).length;
     notes.push(a.length===1?'客户端显示'+(states[0]?'运行':'未运行'):
       '客户端运行状态：'+(states[0]?'运行':'未运行')+' → '+(states.at(-1)?'运行':'未运行')+(stops?'；观察到 '+stops+' 次运行→未运行（非加工次数）':''));}
   const slotText=slotCaption(observations);
   if(slotText)notes.push(slotText);
   const formation=es.filter(e=>e.type==='multiblock_structure_observed'&&typeof e.data.structure_formed==='boolean');
   if(formation.length){s.title=machineName(mc)+' · 结构状态';notes.push('界面同步的结构状态：'+(formation[0].data.structure_formed?'已成型':'未成型')+
     (formation.length>1?' → '+(formation[formation.length-1].data.structure_formed?'已成型':'未成型'):'')+'（仅代表观察时刻）');}
   const circuit=es.filter(e=>e.type==='machine_circuit_observed'&&num(e.data.circuit_number));
   if(circuit.length)notes.push('观察到配置电路编号 '+circuit[circuit.length-1].data.circuit_number);
   const time=es.filter(e=>e.type==='machine_progress_observed');
   if(time.length){const g=time[time.length-1].data;if(num(g.progress_ticks)&&num(g.max_progress_ticks))notes.push('同步进度 '+g.progress_ticks+'/'+g.max_progress_ticks+' tick');else if(num(g.progress_fraction))notes.push('同步进度 '+Math.round(g.progress_fraction*100)+'%');
    const outputs=Array.isArray(g.pending_item_outputs)?g.pending_item_outputs:[];if(outputs.length){const name=str(obj(outputs[0]).display_name,obj(outputs[0]).item);if(name)notes.push('待产出：'+name+'（不等于已送出）');}}
   if(inv.length){s.evidence='correlated';notes.push(inventoryCaption(observations,true)||'附近有物品栏观察；时间、位置或物品线索相关，不能证明来自该机器');}
   if(!notes.length)notes.push('已记录设备状态或界面事件；未确认加工配方。');
   s.summary=notes.join('；');return;
 }
 if(store){
   const name=str(store.data.container_name,store.data.display_name)||({hopper:'漏斗',chest:'箱子',double_chest:'大箱子',drawer_ui:'储物抽屉'} as Record<string,string>)[str(store.data.container_kind)]||str(store.data.block)||'储物容器';
   s.title=name+' · '+(observations.slotChanges?'储物槽变化':'界面观察');
   const notes=[slotCaption(observations),inventoryCaption(observations,true)].filter(Boolean);
   if(inv.length)s.evidence='correlated';
   s.summary=(notes.length?notes.join('；')+'；':'')+'客户端储物观察，不确认存取主体、自动化来源或物品实际去向。';return;
 }
 if(crafts.length){
   const out=craftOutput(crafts[0]);s.title='合成观察 · '+(str(out.display_name,crafts[0].data.display_name,out.item)||'物品');
   const old=crafts.filter(e=>e.type==='crafting_callback_observed'),modern=crafts.filter(e=>e.type==='crafting_transaction_observed');
   const counts=old.map(e=>craftOutput(e).count).filter(num),min=counts.reduce((a,b)=>Math.min(a,b),Infinity),max=counts.reduce((a,b)=>Math.max(a,b),-Infinity);
   const notes:string[]=[];
   if(old.length)notes.push('观察到 '+old.length+' 条合成回调'+(counts.length?'（报告堆叠 '+min+'–'+max+'）':'')+'；回调数值不是新增数量，不累加');
   if(modern.length){notes.push('观察到 '+modern.length+' 项合成操作汇总；回调与合成格变化不是服务端交易凭证');const deltas=modern.filter(e=>e.data.quantity_scope==='observed_net_local_inventory_not_crafting_receipt'&&num(e.data.player_output_net_delta)).slice(0,4).map(e=>String(e.data.player_output_net_delta));if(deltas.length)notes.push('合成窗口观察的物品栏净变化 '+deltas.join('、')+'（每窗口单列，不与下方库存变化相加）');}
   if(inv.length){s.evidence='correlated';notes.push(inventoryCaption(observations,true)||'附近有同物料观察，不能证明产量');}
   s.summary=notes.join('；')+'；操作、回调与物品栏证据可能重复表达同一事件。';return;
 }
 if(first.type==='crafting_grid_preview_observed'){s.title='合成界面预览';s.summary='本地显示的材料格和结果预览；未确认点击取出、合成或产物交付。';return;}
 if(s.kind==='construction'){
   const members=es.filter(e=>e.data.category==='controller'||e.data.block_category==='controller'||e.data.machine_kind==='multiblock_controller'||e.data.construction_role==='controller').length;
   const many=new Map<string,number>();let pipe=false;
   for(const x of es){const v=x.data,a=x.type==='block_removal_observed';const name=str(a?v.before_name:v.after_name,v.machine_name,a?v.before_block:v.after_block,v.block);if(name)many.set(name,(many.get(name)||0)+1);
     if([v.category,v.block_category,v.construction_role,v.construction_category].some(y=>typeof y==='string'&&/pipe|cable/.test(y)))pipe=true;}
   const top=[...many].sort((a,b)=>b[1]-a[1]).slice(0,3).map(([name,n])=>name+' ×'+n);
   const ranges=es.filter(e=>e.type==='range_mining_observed');const neighbors=ranges.reduce((n,e)=>n+(num(e.data.neighbor_count)?e.data.neighbor_count:0),0);
   s.title=members?'控制器附近施工':pipe?'管线施工':!place&&(remove||ranges.length)?'拆除 / 采集观察':'方块施工';
   s.summary='本地观察：放置 '+place+' 次，拆除 '+remove+' 次。'+(top.length?top.join('、')+'。':'')+(ranges.length?'范围工具 '+ranges.length+' 项、邻块变化样本 '+neighbors+'；中心已单列，邻块未确认归因，不据此计算掉落。':'')+(members?'观察到控制器，不等于结构已成型。':'连续近邻操作按时间和地点合并。');
 }else if(s.kind==='exploration'){
   const b=es.find(e=>e.type==='biome_observed'),o=es.find(e=>e.type==='ore_discovery_observed');
   if(o){s.title='观察矿石 · '+(str(o.data.display_name,o.data.ore_name,o.data.block)||'矿石');s.summary='本地观察到矿石目标；不据此确认整条矿脉。';}
   else if(b){s.title='经过 '+(str(b.data.biome_name)||'群系');s.summary='群系与位置取自已加载客户端；不代表全服务器首次发现。';}
   else if(first.type==='movement_discontinuity_observed'){s.title=eventTitle(first.type);s.summary='位置采样断点；原因未确认，另起轨迹，不从两点补画移动路径。';}
   else if(first.type==='combat_attempt_observed'||first.type==='combat_target_health_observed'){s.title=eventTitle(first.type);s.summary='战斗尝试或目标生命状态观察，不等于确认命中、伤害归属或击杀。';}
   else if(first.type.startsWith('player_')){s.title=eventTitle(first.type);s.summary='本地玩家生命或界面状态观察；原因未知，不强行归因。';}
   else{s.title=eventTitle(first.type);s.summary=es.length>1?'记录 '+es.length+' 个位置采样点。':'来自本地位置或维度观察。';}
 }else if(s.kind==='milestone'){s.title=str(d.title,d.name,d.label)||eventTitle(first.type);s.summary=first.type.startsWith('quest_reward_')?'客户端奖励领取状态；配置的奖励不证明实际领取人、物品或数量。':first.type==='notable_item_observed'?'重要物品已在本地库存观察，不确认战利品或产出来源。':/^(tool_|equipment_)/.test(first.type)?'本地装备槽位观察，不推断修复、升级或损耗原因。':str(d.description,d.evidence)||'客户端收到的任务、物品或成就记录；不推定服务器完成时刻。';}
 else if(s.kind==='bookmark'){s.title=str(d.label,d.title)||'手动书签';s.summary='建议优先回看此处及前后片段。';}
 else if(inv.length){s.title=inv.length>1?'物品栏观察 · '+inv.length+' 项':eventTitle(first.type)+' · '+(str(d.display_name,d.item)||'物品');s.summary=inventoryCaption(observations,false)||'仅确认物品栏观察，不据此判定制作或获取方式。';}
 else if(first.type==='movement_discontinuity_observed'){s.title=eventTitle(first.type);s.summary='位置采样断点；原因未确认，另起轨迹，不从两点补画移动路径。';}
   else if(first.type==='combat_attempt_observed'||first.type==='combat_target_health_observed'){s.title=eventTitle(first.type);s.summary='战斗尝试或目标生命状态观察，不等于确认命中、伤害归属或击杀。';}
   else if(first.type.startsWith('player_')){s.title=eventTitle(first.type);s.summary='本地玩家生命或界面状态观察；原因未知，不强行归因。';}
   else{s.title=eventTitle(first.type);s.summary=es.length>1?'合并 '+es.length+' 项相关记录。':first.type==='quest_baseline'?'既有任务数量：'+(num(d.count)?d.count:'未知')+'。这不是本次完成的任务。':'原始客户端事件，请在检查器查看证据。';}
}
type Signal={event:ChronicleEvent;work:Work;boundary:number;dim:unknown;at:number;substantive:boolean;matching:boolean;items:ItemFact[]};
type Pending={event:ChronicleEvent;boundary:number;dim:unknown;point:Point|null};
function isTransfer(e:ChronicleEvent){return ['machine_slot_delta_observed','machine_fluid_delta_observed','container_slot_delta_observed'].includes(e.type)&&Array.isArray(e.data.changes)&&e.data.changes.length>0;}
function weakSignal(e:ChronicleEvent){
 return e.type==='machine_visual_state_observed'||
   (e.type==='machine_progress_observed'&&e.data.initial_observation!==true&&(num(e.data.progress_fraction)||num(e.data.progress_ticks)));
}
function append(target:Work,e:ChronicleEvent){
 const rt=e.replay?.replay_ms;target.events.push(e);target.startMs=Math.min(target.startMs,e.session_ms);target.endMs=Math.max(target.endMs,e.session_ms);
 if(target.replayFile&&num(rt)&&rt>=0){target.replayIn=target.replayIn===null?rt:Math.min(target.replayIn,rt);target.replayOut=target.replayOut===null?rt:Math.max(target.replayOut,rt);}
}
function makeWork(e:ChronicleEvent,k:Kind,f:string|null,key:string,boundary:number,anchor:Point|null,machine:boolean):Work {
 return {id:e.session+':'+e.seq,session:e.session,kind:k,title:'',summary:'',evidence:'observed',events:[],startMs:e.session_ms,endMs:e.session_ms,replayFile:f,replayIn:null,replayOut:null,group:key,boundary,anchor,lastMachineMs:-Infinity,machine};
}
export function deriveScenes(events:ChronicleEvent[]):Scene[] {
 const sessions=new Map<string,ChronicleEvent[]>();for(const e of events){const arr=sessions.get(e.session);if(arr)arr.push(e);else sessions.set(e.session,[e]);}
 const result:Work[]=[];
 for(const group of sessions.values()){
  group.sort((a,b)=>a.seq-b.seq);
  let boundary=0,lastDim:unknown=undefined,lastFile:string|null|undefined=undefined,lastReplay=-1,lastTime=-1;
  let active:Work[]=[];
  const windows=new Map<string,Work>();
  const signals=new Map<number,Signal[]>(),pending:Pending[]=[];
  for(const e of group){
    const dim=e.data.block_dim??e.position?.dim, f=file(e), rt=e.replay?.replay_ms, t=e.session_ms;
    const routeBreak=(e.type==='route_sample'&&(e.data.new_segment===true||e.data.gap==='discontinuity_or_fast_travel'))||['movement_discontinuity_observed','player_death_observed','player_respawn_observed'].includes(e.type);
    if(routeBreak||e.type==='inventory_baseline_rebased'||(lastDim!==undefined&&dim!==undefined&&lastDim!==dim)||(lastFile!==undefined&&lastFile!==f)||(num(rt)&&rt<lastReplay)||t<lastTime||e.type==='session_start'){
       boundary++;active=[];windows.clear();
    }
    if(dim!==undefined)lastDim=dim;
    lastFile=f;lastTime=t;lastReplay=num(rt)?rt:-1;
    active=active.filter(x=>t-x.endMs<=45_000&&t-x.startMs<=120_000);
    const k=kind(e.type), store=storage(e.type), b=store&&!['exact_client_inventory_identity','exact_client_tile_identity'].includes(str(e.data.association))?null:xyz(e,true),p=xyz(e), machine=isMachine(e.type),inv=inventory(e.type);
    if(inv){pending.push({event:e,boundary,dim,point:p});continue;}
    const craft=crafting(e.type),cf=craft?craftFact(e):null;
    const loc=b?[b.x,b.y,b.z].join('/'):'seq'+e.seq;
    const windowKey=store&&num(e.data.window_id)&&Number.isSafeInteger(e.data.window_id)&&e.data.window_id>=0?String(e.data.window_id):null;
    const unbound=store&&!b;
    if(store&&e.type==='container_gui_open_observed')windows.clear();
    const key=machine?'machine:'+String(dim)+':'+loc+':'+(e.data.machine_meta_id??''):store?'storage:'+String(dim)+':'+loc+':'+(e.data.block??'')+':'+(e.data.container_kind??'')+':'+(e.data.meta??'')+':'+(e.data.observation_scope??''):craft&&cf?'craft:'+cf.key:k==='construction'?'build':e.type==='route_sample'?'route':e.type;
    let target:Work|undefined;
    if(unbound&&windowKey){const previous=windows.get(windowKey);if(previous&&t-previous.startMs<=120000)target=previous;}
    else if(machine||store)target=latest(active,s=>s.group===key&&t-s.lastMachineMs<=35_000);
    else if(craft&&cf&&p)target=latest(active,s=>s.group===key&&s.anchor!==null&&distance(s.anchor,p)<=6&&t-s.endMs<=6500&&t-s.startMs<=30000);
    else if(k==='construction'&&b)target=latest(active,s=>s.group===key&&s.anchor!==null&&distance(s.anchor,b)<=12&&t-s.endMs<=20_000);
    else if(e.type==='route_sample')target=latest(active,s=>s.group===key&&t-s.endMs<=30_000);
    if(!target){
      target=makeWork(e,k,f,key,boundary,craft?p:b,machine);result.push(target);
      if(unbound&&windowKey){if(windows.size>=128)windows.clear();windows.set(windowKey,target);}
      if(machine||store||craft||k==='construction'||e.type==='route_sample'){
        active.push(target);if(active.length>128)active.shift();
      }
    }
    append(target,e);if(machine||store)target.lastMachineMs=t;
    const transfer=isTransfer(e),weak=machine&&weakSignal(e);
    if((machine||store)&&dim!==undefined&&(transfer||weak)&&(b||store)){
      const row={event:e,work:target,boundary,dim,at:t,substantive:weak,matching:transfer,items:transfer?slotFacts(e).rows.map(row=>row.item):[]};
      const list=signals.get(boundary);if(list)list.push(row);else signals.set(boundary,[row]);
    }
    if(craft&&cf&&p&&dim!==undefined){const row={event:e,work:target,boundary,dim,at:t,substantive:false,matching:true,items:[cf]};const list=signals.get(boundary);if(list)list.push(row);else signals.set(boundary,[row]);}
    if(unbound&&windowKey&&e.type==='container_gui_close_observed')windows.delete(windowKey);
    if(e.type==='session_end'){active=[];windows.clear();boundary++;}
  }
  // Match item observations with actual slot evidence (including short look-ahead for
  // client samples arriving in the opposite order), not baseline or idle GUI events.
  // If more than one device supplies the same item clue, or a window is saturated,
  // keep inventory separate. A unique time/position fallback is still only correlation.
  const pointers=new Map<number,{lo:number;hi:number}>();
  let standalone:Work|null=null;
  for(const item of pending){
    const {event:e,boundary,dim,point:p}=item,t=e.session_ms,f=file(e),list=signals.get(boundary)??[];
    const window=pointers.get(boundary)??{lo:0,hi:0};
    while(window.lo<list.length&&list[window.lo].at<t-12000)window.lo++;
    window.hi=Math.max(window.hi,window.lo);while(window.hi<list.length&&list[window.hi].at<=t+1600)window.hi++;
    pointers.set(boundary,window);
    let target:Work|undefined;
    if(p&&dim!==undefined&&window.hi-window.lo<=128){
      const strong=new Set<Work>(),weak=new Set<Work>();let unboundStorageMatch=false;
      for(let i=window.lo;i<window.hi;i++){
        const s=list[i];if(s.dim!==dim)continue;
        const match=s.matching&&matchingItemFacts(s.items,e);
        if(!s.work.anchor){if(s.work.kind==='storage'&&(match||!s.items.length))unboundStorageMatch=true;continue;}
        if(distance(s.work.anchor,p)>6)continue;
        if(match)strong.add(s.work);
        if(s.substantive&&s.at<=t&&s.at>=t-8000)weak.add(s.work);
      }
      // Unknown-position storage observations can explain matching inventory events
      // without furnishing a spatially verified source. Don't force an attribution.
      if(!unboundStorageMatch&&strong.size===1)target=[...strong][0];
      else if(!unboundStorageMatch&&!strong.size&&weak.size===1&&e.type==='inventory_delta_observed')target=[...weak][0];
    }
    if(!target){
      // Keep adjacent unassociated item deltas compact without rewriting their net.
      const near=standalone&&standalone.boundary===boundary&&p&&standalone.anchor&&distance(p,standalone.anchor)<=6&&t-standalone.endMs<=3000&&t-standalone.startMs<=12000;
      if(e.type==='inventory_delta_observed'&&near&&standalone!.events.every(v=>v.type==='inventory_delta_observed'&&v.data.inventory_scope===e.data.inventory_scope))target=standalone!;
      else{target=makeWork(e,'production',f,'inventory',boundary,p,false);result.push(target);standalone=target;}
    }else standalone=null;
    append(target,e);
  }
 }
 for(const s of result){s.events.sort((a,b)=>a.seq-b.seq);caption(s);}
 return result.sort((a,b)=>a.events[0].utc_ms-b.events[0].utc_ms||a.session.localeCompare(b.session)||a.events[0].seq-b.events[0].seq).map(
  ({group:_g,boundary:_b,anchor:_a,lastMachineMs:_l,machine:_m,...s})=>s
 );
}
