# Chronicle 2.0：客户端生产、建设和探索观测

## 固定版本依据

- GTNH 2.9.3：GregTech 5-Unofficial `5.09.54.279`；实际整合包 ModularUI1 `1.3.5`、ModularUI2 `2.3.99-1.7.10`。使用官方 GTNHGradle/RetroFuturaGradle 构建框架；兼容层通过 SRG、MCP 和 GT/MUI 原生名字只读反射，未新增网络协议。
- [BaseMetaTileEntity](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/api/metatileentity/BaseMetaTileEntity.java)：利用原版服务器发送的 texture/common data：bit 8 active、bit 64 works；读取客户端状态，不证明加工完成。
- [MetaTileEntityGuiHandler](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/api/modularui2/MetaTileEntityGuiHandler.java)：MUI2 的 gregtech:mte 工厂确实传输 PosGuiData 坐标。仅接受本地玩家当前屏幕的实际 ModularContainer，对等 PosGuiData 的玩家、World 和 TileEntity 必须一致；SidedPosGuiData（覆盖板）不接受为机器主界面。旧 MUI1 仅当短时间内本地右键点击且当前真实槽位持有同一机器的 inventory/handler 才关联。
- [MTEBasicMachineBaseGui](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/common/gui/modularui/singleblock/base/MTEBasicMachineBaseGui.java)：读取实际机器 handler 的 input/output 槽位；机器索引从 getInputSlot()/getOutputSlot()/mInputSlotCount/mOutputItems.length 判断；不是按画面坐标或相邻槽位猜测。流体槽只在 handler 的真实 tank 对象与机器输入/输出 tank 身份一致时记录。
- [MTEBrickedBlastFurnaceGui](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/common/gui/modularui/multiblock/MTEBrickedBlastFurnaceGui.java)：0–2 输入、3–5 输出；自定义 GUI 只有进度条，不读取服务器独有的 mMachine 来假装已确认结构。
- [MTECokeOvenGui](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/common/gui/modularui/multiblock/MTECokeOvenGui.java)、[MTEHatchCokeOvenGui](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/common/gui/modularui/hatch/MTEHatchCokeOvenGui.java)：焦炉控制器 0 输入、1 输出；唯一的输出流体缓存可读；仓室 mode 由 tile readFromStream 同步，流体输出模式另由 fluidOutput GUI 值限定。
- [MTEMultiBlockBaseGui](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/common/gui/modularui/multiblock/base/MTEMultiBlockBaseGui.java)：结构标记 `machine:0`、错误码 `errorID:0`、进度与最大进度、预计物品/流体产物从主 PanelSyncManager 缓存读取。两结构标志要求一致（`errorID & 64` 表示结构不完整）；首先记录“已观察状态”，不称为刚成型。
- [GhostCircuitSyncHandler](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/common/modularui2/sync/GhostCircuitSyncHandler.java)：`ghostCircuitIndex:0` 为零起始索引，0 实际电路 1；-1 表示无电路，日志 circuit_number 写 null，并保留 configuration_index。
- [MUI2 ItemSlotSH](https://github.com/GTNewHorizons/ModularUI2/blob/2.3.99-1.7.10/src/main/java/com/cleanroommc/modularui/value/sync/ItemSlotSH.java)：lastStoredItem 是客户端缓存，一般由网络同步而来，但某些路径会共享 ItemStack 引用。只记录可观测缓存，不作为事务回执，不把所有变化归属玩家。
- [GTBlockOre](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/common/blocks/GTBlockOre.java)：从本人当前射线命中的实际已接收矿石方块获取材料与大小；不依据 seed 推断完整矿脉。
- MCP Stable_12 实际字段映射用于玩家、容器、槽位、方块/群系与界面：field_71070_bA=openContainer、field_147002_h=GuiContainer.inventorySlots、field_75151_b=Container.inventorySlots、field_75152_c=windowId、field_75225_a=slotIndex、field_75224_c=inventory、func_72807_a=getBiomeGenForCoords、field_76756_M=biomeID、field_76791_y=biomeName。未使用 func_75219_a（它是 stack limit，不是 slot index）。

## 新事件

所有事件有会话、位置、UTC 时间、ReplayMod 文件名与最后数据包时间（如可用）。

| type | 主要 data |
|---|---|
| machine_gui_open_observed / machine_gui_close_observed | 实际机器坐标、ID、默认名称、机器类型、gui_kind、window_id、evidence；关闭原因 |
| machine_slot_baseline_observed | 初始稳定采样，包括已知物品/流体槽位，不作为投入/取出的证明 |
| machine_slot_delta_observed | changes，内含槽位索引、role(input/output/circuit/unknown)，前后物品 registry 名、meta、数量；attribution 未知 |
| machine_fluid_delta_observed | changes，role、前后流体 registry 名及 amount_mb |
| machine_baseline_observed | 初见 active_visual / allowed_to_work 状态 |
| machine_visual_state_observed | 机器 active_visual 变化、上一次采样值和时间间隔；仅纹理活动标记 |
| machine_work_state_observed | 客户端允许工作的标记前后值 |
| machine_circuit_observed | 配置电路编号（null 表示未设置）、配置索引、上一次值、是否初见 |
| machine_progress_observed | progress_fraction；标准多方块另外有 progress_ticks/max_progress_ticks 及预计的物品/流体产物（pending_outputs_not_delivered） |
| multiblock_structure_observed | 结构 GUI 缓存两标志一致时状态和初见标记；并非结构成型的精确时刻 |
| inventory_delta_observed | 本人物品栏 registry 名与 meta 聚合后的 before_count、count、delta；不把本人物品栏内换槽算成交易 |
| route_sample | 稀疏位置采样；跨维度、远距离跳跃标为新段，不跨段画确定路径 |
| biome_observed | 当前已接收地形 column 的 biome_id、biome_name，当前会话首次观察 |
| ore_discovery_observed | 真实命中方块的坐标、registry、meta、矿石材料和小型标记（可用时）；该会话对同类同区块去重 |
| 既有 block_placement_observed / block_removal_observed | 增加 before_/after_ 分类（管道、控制器、机器、外壳、矿石、普通方块等）及真实机器信息；保留本地操作与持久方块变化的证据 |

## 性能、隐私与不确定性边界

- 交互关联只读、仅本地客户端；未安装服务端组件，无需 OP 权限，不扫描整个地图或其他玩家物品栏。客户端没有接收的数据无法恢复。
- 相邻机器活动每 10 tick 检查一次、最多 128 个在 48 格内的机器；初次来自本人点击、指向或放置。普通方块前后探针最多 96 个。库存每 20 tick 聚合检测，常见无意义的泥土、圆石等增减不写作物品事件（它们的建设行为仍可记录）。
- GUI 每 2 tick 采样本地真实机器窗口，至少 10 tick 初始稳定期（并要求 4 tick 快照稳定）；太短/太快/初次延迟同步时无法完整捕获；槽位遍历最多 192，Widget/SyncHandler 遍历最多 256，预计产物列表最多 64。进度按区间及预计产物变化写入，不逐帧日志。关闭后的机器 GUI 不再读槽位/配方缓存。
- 机器允许工作状态并不等于正在运行；active flag 也不是已成功产出。多个观察事件可在查看器里时间关联但不能当作服务端确认的交易。
- 输入消耗、输出增加、提取、其他自动化操作可能同时发生在两次采样之间；零净变化、离开窗口、服务器缓存延迟均可能漏记。不能从待产出物品推导唯一配方或宣称已经收到成品。标准多方块只在 GUI 实际同步其结构标志期间可报告形成状态；BBF 不暴露该标志而保持未知。
- 移动/群系每 40 tick 采样，仅移动至少 2 格才写位置点；每会话对群系及矿石去重，目标矿石观测只证明本人当时收到并指向该方块，不推算矿脉规模。
- 不保存原始 NBT、其他玩家聊天、用户名/UUID、服务器路径、GUI 输入文字等。ItemStack 若包含 NBT，不读自定义显示名称。数量按 registry + meta 聚合，不区分只有 NBT 差异的物品。

## 回归测试

`tests/game-fixtures/dev/chronicle/GameAdapterCheck.java`：Java 8 独立编译与运行通过。包括 1.0.1 旧交互观察行为、Forge SRG 持续挖掘、预测回滚、真实机器和 GUI 绑定、错误玩家/覆盖板/非机器槽位拒绝、初始同步无误报、短活动状态变化、机器输入/输出变化与本人物品数量变化各自独立、自己的换槽无虚假交易、编程电路编号校正、结构缓存标志一致性、预计产物不等于已产出、正常结束关闭缓存视图、路线断段与新群系记录。测试为可执行仿真 fixture，不是实际服务器游戏窗口录制。
