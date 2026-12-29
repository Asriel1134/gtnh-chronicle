# Chronicle 2.1：群系就绪、机器净变化和短进度采样

## 群系误报的实际原因与修复

GTNH 2.9.3 清单固定 EndlessIDs 1.7.4。它的 [ChunkMixin](https://github.com/GTMEGA/EndlessIDs/blob/1.7.4/src/main/java/com/falsepattern/endlessids/mixin/mixins/common/biome/vanilla/ChunkMixin.java) 给每个 client chunk 的16×16群系列初始化 `short[]` 全部为 -1（unsigned `0xffff`）；客户端还没有收到实际群系时，游戏 `getBiomeGenForWorldCoords` 返回 Ocean 作为占位值。原来的 `World.getBiomeGenForCoords` 因此可能在玩家坐标未变时，先记录 Ocean，稍后才记录真实 Jade Cliffs。真实用户记录的表现与此完全吻合；不用人为把 Ocean 排除，也不依赖硬编码登录延迟。

实现只检查实际 `ChunkProviderClient` 的接收区块。Minecraft 1.7.10 `chunkExists` 在客户端始终返回真，故还拒绝 `EmptyChunk`、`isEmpty()` 非 false、`isChunkLoaded` 非 true、区块坐标错误/缺失。群系列从 EndlessIDs 已公开读取接口 [ChunkBiomeHook#getBiomeShortArray](https://github.com/GTMEGA/EndlessIDs/blob/1.7.4/src/main/java/com/falsepattern/endlessids/mixin/helpers/ChunkBiomeHook.java) 得到，无扩展时只读 vanilla `blockBiomeArray` 字段。16位 `0xffff`/8位 `255` 均是尚未确定的列，拒绝写日志；**不调用 EndlessIDs 会故意抛异常的旧 `getBiomeArray`**，不调用可能回退/生成数据的 `World.getBiomeGenForCoords`。使用原始玩家 X/Z 而非四舍五入显示坐标，并核对实际 `BiomeGenBase.getBiome(id)` 返回对象自身 ID，以排除未知 ID 回退。

每10客户端游戏刻检查一次，两个不同刻的连续就绪、同群系观察至少间隔8刻才记一次；未知列/未加载块/跨维度/替换世界/超过64格飞跃/异常采样间隔均取消待确认观察。确认后的首次群系按维度和群系ID（最多2048）去重，真实ID 0 的 Ocean 正常记录。路径仍每40刻稀疏采样，最短两格变化；不会宣称确认-观察之间的精确踏入时刻。新增 `biome_observed` 数据 `stable_sample_ticks`、`block_x/block_z/block_dim`、`chunk_x/chunk_z`、`biome_id_source=received_chunk_column_array_no_generator`、`evidence=client_received_chunk_column_biome`。实际坐标字段供后期取证，外层玩家位置/回放时钟仍是观察当刻。捕获区块检查同时可供普通方块和储物适配器使用，以避免远离区块的卸载空白被解释成拆除。</n
运行时独立核对：GTNH 2.9.3 原版 Mojang 1.7.10 客户端字节码、Stable_12 映射、实际 EndlessIDs 1.7.4 与 ChunkAPI 0.8.4 发行包的 API/哨兵机制；`func_73149_a`、`func_73154_d`、`func_72863_F`、`func_76621_g`、`field_76636_d`、`field_76635_g`、`field_76647_h`、`field_76651_r`、`func_150568_d` 已核实。参考上游 [ExtendedConstants](https://github.com/GTMEGA/EndlessIDs/blob/1.7.4/src/main/java/com/falsepattern/endlessids/constants/ExtendedConstants.java) 的16位 ID mask 和 null sentinel。实际存在的合法高位 ID 也可以确认；没有公开数组或已注册 ID 时安全跳过，不改客户端地形。

## 生产 GUI 2.1 改进

保留 2.0 原先严格的 GT `PosGuiData` 本人、World、机器实体绑定及 MUI1 精确槽位对象绑定策略。只在真实已绑定的机器窗口采样物品/流体/进度缓存；关闭、拆换上下文不会读取其他机器或另一维度。普通窗口由每两刻改为每客户端游戏刻采样，超过64个 GUI 槽的窗口仍只在偶数刻采样；最多遍历192槽。未打开 GUI 则立即返回；过时的点击候选释放；稳定槽重复使用已脱离游戏对象的 ID/meta/数量/默认名称 Map，避免反复格式化名称，绝不保留 NBT 内容或将带 NBT 时的自定义名写入日志。进度 widget 树最多256个，绑定主面板中每20刻最多刷新一次查找，普通采样复用 widget 引用。仅单一已打开机器窗口、无额外全服扫描。没有新增 coremod、packet hook 或服务端组件。

MUI2 `PanelSyncManager.isInitialised` 必须为真后才开始稳定期，需至少10刻且快照连续4刻不变。稳定后失去就绪状态单次发 `machine_gui_sync_reset_observed`，取消先前槽位、流体、进度和结构基线；再次稳定的初始缓存不是产出，也不计为差值。无法获得该标志的旧 MUI1 保留稳定观测策略，不冒充真实服务器初始化协议。基线追加 `known_fluid_slot_count`、`known_item_slots_by_role`、`known_fluid_slots_by_role`；`slot_scope=visible_owned_gui_cache_only_not_full_machine_inventory`。

物品/流体 `machine_slot_delta_observed` / `machine_fluid_delta_observed` 仍保留每槽原始 before/after 供取证，新增采样间隔、`slot_topology_stable` 和 `role_net_changes`：

- 仅同一窗口、整份可见槽位索引和角色完全一致时聚合，按角色＋真实 Registry 名＋meta（流体按角色＋流体名）相减；同一 role 的库位之间挪动物品产生原始槽差，但净变化为空。槽位拓扑改变时无净聚合，`slot_topology_stable=false`；没有伪造增减。
- 物品行 `role,item,meta,display_name?,before_count,after_count,delta`；流体行 `role,fluid,before_amount_mb,after_amount_mb,delta_mb`；使用长整数。净变化为空不等于机器没有加工，不能以后退到原始槽差来计算产量。`net_scope=same_visible_role_cache_net_change_not_production_or_transfer_total`，归属仍是未知。
- 观察到的输入减少、输出增加或输出减少都是客户端收到的缓存前后变化，不能确定由玩家点击、漏斗自动提取、机器内部移动或延迟同步造成。已收到的极短期变化可因每刻采样改善捕获，但服务器没有同步、同一采样间隔内抵消、关闭 GUI 后的任何产量仍不可获知，不生成真实加工总量或自动化吞吐率。

进度 `machine_progress_observed` 保留真实可读分数或标准多方块 GUI 的 ticks/max 与 pending 输出。短期进度回退、max 改变、预计输出变化可在同一四分位区间内产生观察事件；普通四分位变化仍至少10刻间隔。`progress_transition` 明确 `progress_decreased_not_completion`、`max_progress_changed_not_completion`、`pending_outputs_changed_not_delivered`、`value_unavailable` / `value_available_again` 等。实际读取 basic progress bar 源码除法 `mProgresstime / mMaxProgresstime` 有零分母和无效值；不把 NaN/Infinity 写作0%或100%，已有效值变无效时写 `progress_available=false` 并省略进度分数。标准多方块的待输出列表仍明确非实际交付，最多64条且提供实际条目总数和截断标记（条目数不是产量）。

核对 [MTEBasicMachineBaseGui](https://github.com/GTNewHorizons/GT5-Unofficial/blob/5.09.54.279/src/main/java/gregtech/common/gui/modularui/singleblock/base/MTEBasicMachineBaseGui.java) 的 DoubleSyncValue 计算与输入输出槽，[MUI2 ItemSlotSH](https://github.com/GTNewHorizons/ModularUI2/blob/2.3.99-1.7.10/src/main/java/com/cleanroommc/modularui/value/sync/ItemSlotSH.java) 缓存与同步，均与2.0已核对的实际版本固定；没有读取服务器独有的原料/内部待处理配方，不把可见 slot、pending 或可视active标志当作服务器确认的完成回执。

## 验证

`python tests/test_travel_production.py [发行 JAR 路径]`：21项群系边界/未确定列/高位ID/真实Ocean等回归与29项GT机器缓存回归在集成观测源码中通过。生产测试使用真实 Game.tick 入口并模拟明确 GUI/同步状态；验证每刻收到缓存的短时输出变化、同角色槽间移动、流体净差、拓扑不稳不合计、同步丢失不会伪造新产出、角色可见范围、基础机器同四分位回退、无效进度、结构边界、待输出截断及 NBT标签排除。该结果不等于实际服务器通过。仍需用用户GTNH 2.9.3的真实长时间/焦炉传输/锻造锤/离开及回到基地进行验收。
