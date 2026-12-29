# Chronicle 2 事件交换约定

`v` 必须为整数 **2**；2.1.0 与 2.2.0 是添加字段和事件类型的改版，可直接查看既有 schema-v2 数据。1.x 的 `schema:1`、缺字段、无效 JSON 等不会被导入为新格式。不会读取 1.x 或自动改写任何历史日志。

每行 JSON 是一个本地客户端观察。唯一键为 (session, seq)，不要用 utc_ms 或 replay_ms 去重，同一毫秒可以出现多条事件。

| 字段 | 类型/含义 |
|---|---|
| v, session, seq | 版本、会话 ID、会话内自增序号（满队列丢弃时允许缺口） |
| type, data | 事件类型与该类型的原始证据；解析方应保留未知事件，不凭空解释 |
| utc_ms | 写入事件时的系统 UTC 毫秒；可受用户校时影响 |
| session_ms | 单调会话时间，单位毫秒，不是影片时间 |
| position | 观察者所处维度、坐标和可取到的朝向；不是默认的目标方块坐标 |
| replay | 可用时含 recording、method、replay_file、replay_ms；无连接时没有可信时间码 |

机器位置以 `data.block_x/y/z/block_dim` 为准。meta 是普通方块元数据；`machine_meta_id` 才是 GT MetaTileEntity 注册号。工作视觉信号是**客户端观察**，不是服务器配方开始/完成通知。只有在窗口绑定、机器或槽位角色能被识别时才提供相应的机器上下文。读不到的字段保留未知或省略，不用 `0` 和 `false` 编造成功。所有数量都指对应快照或差分；角色未核实的槽位不可推断为原料或产物。

## 片段推导

1. 按会话和序号排序，划分维度、回放文件/录制状态以及时钟回退等边界。不跨连接或区段关联。
2. 同一已识别机器坐标上的分离观察，在时间邻近时归为生产片段。库存变化只有在同维度、6 格内、最近 8 秒内只有一台候选机器时才作为**相关**而非因果加入。候选多台、没有位置/可信来源或过期时，保留为独立背包记录。
3. 建设把时间连续、邻近的方块操作合并，给出放置/拆除观察计数；它不是建筑识别器，也不会把 14 次控制器放置称为已建成 14 台可工作的多方块。路线允许采样点成组，不填补看不到的路线段。
4. 每个片段保留组成事件、同一回放文件和实际观察的首末时间；不把会话毫秒伪装成回放时间。若开头或结尾很短，剪辑者可自行向两端留镜头。无录像链接也保留片段供回顾。
5. 书签、技术里程碑和任务观察只是剪辑线索。项目标签是人工归档，而非自动成立的建筑/产线事实。首次观测是“在此会话内首次观察”，不是世界历史首次。

## 源文件和用户数据分离

源码包含合成测试及其预期行为，而不包含用户原始游戏录像、上传事件、地图、玩家信息或任何外部令牌。实际游玩数据近似敏感本地位置历史；日志和原回放由使用者决定是否共享。跨玩家/服务器的数据不应混作同一方块连续状态。

## 机器与任务事件词汇

- `machine_baseline_observed`、`machine_slot_baseline_observed`：初始状态，不把打开机器时已有的物品统计成刚刚投入/产出。
- `machine_gui_open_observed` / `machine_gui_close_observed`：窗口及绑定到的机器。输入槽/输出槽/电路/未知等角色按受支持的容器记录，不推断玩家是否亲手搬运。
- `machine_slot_delta_observed`、`machine_fluid_delta_observed`：一组 before/after 快照。与物品交互不同，后续客户端同步也会改变这些快照。
- `machine_progress_observed`、`machine_circuit_observed`、`machine_work_state_observed`：支持的窗口提供的进度、配置电路和工作开关。`pending_*_outputs` 是同步的**待产出**，不是已收到的产物。
- `multiblock_structure_observed`：仅在受支持的窗口提供经过识别的结构信号时记录。仅持有、放下控制器或看到机器发亮，不能证实成型、首次运行或投产。
- `inventory_delta_observed`：采样期间某一物品总数量差；`inventory_first_observed` / `inventory_stockpile_observed` 仍分别代表首次观察和库存阈值。
- `quest_condition_progress_observed`、`quest_chapter_progress_observed`：受支持的客户端样本；`conditions` 中需求清单属于任务定义，不表示这次消费了列出材料。章节分母范围见事件 scope；隐藏、跨章节和团队同步会影响解读。
- `route_sample`、`biome_observed`、`ore_discovery_observed`：来自本地位置、群系、观察目标，不是服务器测绘。
- 为保护游戏线程与离线查看器，过大的事件（122,880 个 UTF-16 代码单元）保留原类型、关键字段、`details_truncated:true` 与原因。manifest 汇总此类尝试数量；它和队列满丢弃是不同指标。


## 2.1 新增观察语义

- `inventory_scope:"main_armor_cursor"`：当前确实可读到主物品栏、盔甲及光标持有栈的合计。拿起又放回不计为整体净变化。若不能可信获得快照则在重新稳定后 `inventory_baseline_rebased`；不能用旧的 2.0.0 物品栏差值直接认定存取操作。掉落、实际放入、取走等都仍属于数量快照，不推定具体动作。
- `container_gui_open_observed`、`container_gui_close_observed`、`container_slot_baseline_observed`、`container_slot_delta_observed`：真实本地已打开仓储界面。StorageDrawers 的 `container_interaction_observed` 与可读取的抽屉前端缓存是不同范围的观察。普通箱和漏斗的客户端 OpenWindow 不携带方块坐标；已验证真实 TileEntity/库存身份才记录 `block_x/y/z/dim`，否则将最近单次匹配点击作为 `candidate_block_x/y/z/dim`，并明确 association。禁止据候选声称已确认世界位置或物流来源。实际支持原版 Chest/Hopper、StorageDrawers 对应接口，不假称兼容所有仓储 Mod。
- 同一已确认机器窗口的 `role_net_changes`：物品条目包含角色、item/meta、before_count/after_count/delta；流体对应 fluid/before_amount_mb/after_amount_mb/delta_mb。仅当 `slot_topology_stable=true` 时是同一可见角色缓存的净差。空数组是观察到零角色净差；不得回退把同角色挪动累加；拓扑不稳忽略汇总但保留源槽位快照。老记录没此字段，注明只基于旧逐槽样本。进度的 pending 仍不是已交付产物。
- `machine_gui_sync_reset_observed`、`progress_available`、`progress_transition` 等描述同步基线/进度变化，其中进度不可用不能当作归零或加工完成。
- 群系仅在确实收到的客户端区块和连续两次有效群系 ID 样本时记录。EndlessIDs 65535 是未同步占位；不会将它映射成 Ocean。真实 Ocean=0 仍有效。
- `summary.json` 是流式有限摘要，新含 device_observations、sampled_slot_transitions、initial_slot_samples（槽位已有占用与后续净增减严格分离）、personal_inventory_samples 与采样范围、重复高亮节流和独立省略计数。流体单位 mB、普通物品 unit=item。没有数据可证实服务端配方、产量、漏斗路径或实际搬运方向时，不从这些数值补出答案。
- `manifest.json` 新增 dropped_queue_memory_budget（已包含在 dropped_queue_full 中）、failed_type，以及录制期间约30秒刷新。会话写入固定 gtnh-chronicle/sessions，不因版本改变目录。记录文件不被原地升级。工作台为 `Chronicle-Studio.html`，mod 仅替换自己部署且 SHA-256 匹配的未修改文件。


## 2.2 新增（schema 仍为 2）

### 项目范围和证据

session_start.data 的 workspace_id/world_scope_id 为本地密钥 HMAC 派生的匿名别名；world_scope_kind 为 multiplayer_alias、integrated_save_alias 或 unknown。world_scope_confidence=connection_alias_only 只说明连接目的地或本地存档别名相同，不证明物理世界相同。不同范围或旧日志无该字段时不可自行合并。即使同一范围，跨会话归入工程也需要使用者确认。自动阶段 gather、process、build、commission、context 是由源观察提出的建议，不是工程百分比或实际投产证明。手工确认、排除、阶段覆盖、完成标记与源事件分开，导出保留记录序号、证据和真实回放锚点。

### 范围开采与合成

- range_mining_observed：已记录的单目标变化相关的邻块快照；neighbor_count/neighbor_changes 仅为邻块，无主目标重复行。geometry 与 held tool 依据实际支持的匠魂范围工具；同一接收区块、时间相近、持续变化；其 attribution 不能证实这些邻块全部由该玩家操作。不能据其推定实际掉落数量或恢复未观测矿脉。
- crafting_grid_preview_observed：已验证的本地 GUI 网格/结果预览；preview_not_delivered。
- crafting_transaction_observed：按近邻实际 FML 回调、相同输出身份/合成网格分组。callback_count 是回调条数，callback_reported_counts 各个原始报告栈大小，不可累加为制作数。input_grid_before、input_grid_at_first_callback、input_grid_at_last_callback、input_grid_after 和 input_grid_changes 仅当相应实际 GUI/矩阵关联且可比较时存在，不能当作已确认的服务端消耗。player_output_before_count/after_count/net_delta 是可比较个人库存样本（含光标）的净变化，不能和同一观察的 inventory_delta 重复加总；quantity_scope 标明是否可信，unknown_callback_report_only 不提供虚构产量。output_tool_snapshot 可含固定白名单语义。

### 装备、探索、生存和任务

equipment_observed、tool_state_observed、tool_wear_observed：已验证本地装备/手持槽位，before/after 标签和组件/修饰数值仅固定字段。工具对象替换与同一引用的数值改变分开；不能推定修复、增加强化槽或装备制作的原因。movement_discontinuity_observed 记录位姿跳跃或维度切换的 from/to，不是已确认传送。location_visit_observed 为128×128格网访问；player_health_change_observed、player_death_observed、player_respawn_observed 仅本人健康同步变化；combat_attempt_observed / combat_target_health_observed 排除其他玩家、攻击尝试不等于命中、零健康不等于该玩家击杀。notable_item_observed 是选定重要物品出现线索，不是独立产出或实锤战利品。

quest_reward_baseline、quest_reward_claim_state_observed、quest_reward_state_observed、quest_reward_claim_batch_observed：BetterQuesting已同步的本人对应领取标志/可配置奖励。已领取登录基线不是新完成；队伍同步、配置选择奖励均不证明当前操作者拿到实际物品。多方块运行/configuration/diagnostic观察按受支持的明确同步状态；未知诊断不上猜测性原因。

summary.json 追加 block_observations、range_neighbor_only_observations、crafting_operation_groups_observed、crafting_callback_records_observed、reward_claim_state_event_records。区分直接目标/邻块/放置，回调组/条数与玩家净差不加为产量，限256种块及变体条目，溢出明确计数。详情请见 research/ 下的2.2来源与限制说明。
