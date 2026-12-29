# Chronicle 2.2：合成语义与范围采矿证据

## 1. 合成不是回调堆叠数量的求和

GTNH 2.9.3 使用 Minecraft 1.7.10、Forge 10.13.4.1614，MCP Stable_12。Forge 的实际 `PlayerEvent.ItemCraftedEvent` 公开字段是 `player`、`crafting`（ItemStack）、`craftMatrix`（IInventory）。真实 Forge patch 后的 `SlotCrafting.func_82870_a` 在消耗普通合成格之前首先调用 `FMLCommonHandler.firePlayerCraftingEvent(player, result, matrix)`；传入 ItemStack 可能是经过合并、被移动或正在累积的堆叠。**不能把四个回调汇报的 stackSize=1、2、3、4 相加成 10 个成品。**

2.2 将相同本地玩家、同一世界/合成矩阵、同一实际容器以及相同成品身份在连续时间内的回调分为一组（工具成品额外比较可见白名单状态，避免不同工具部件被混在同一组）。记录回调数量、原始汇报尺寸列表（最多 128 项）、首末 tick 等证据；不输出“已合成总数量”的臆测字段。

如果回调前一至两 tick 内确有同一实际合成 GUI 的相同结果预览，同时读到了该物品在本地物品栏 + 盔甲栏 + 唯一携带光标内的聚合数量，则在回调结束后等待可见持有总量稳定，记录前后差。差值只表示本地物品净增加或减少，不能确认服务端实际产出或精确配方总次数。打开窗口过快、关闭时仍未稳定、另一个输出/容器切入、掉线、客户端未拥有该输出（例如自动送入旁边箱子）时明确标记边界；没有可用前后读数则数量未知，不用回调数量补猜。

### 实际界面和输入矩阵

- `net.minecraft.inventory.ContainerPlayer` + `net.minecraft.client.gui.inventory.GuiInventory`：2×2 合成格，矩阵 `field_75181_e`、结果 `field_75179_f`；必须等于本人实际 inventoryContainer/openContainer。
- `net.minecraft.inventory.ContainerWorkbench` + `net.minecraft.client.gui.inventory.GuiCrafting`：3×3 合成格，矩阵 `field_75162_e`、结果 `field_75160_f`。普通多人 OpenWindow 不携带真实工作台世界坐标，因此只绑定实际显示容器，不把推测坐标作为已确认位置。
- [Tinkers' Construct 1.14.126-GTNH CraftingStationContainer](https://github.com/GTNewHorizons/TinkersConstruct/blob/1.14.126-GTNH/src/main/java/tconstruct/tools/inventory/CraftingStationContainer.java)、[CraftingStationGui](https://github.com/GTNewHorizons/TinkersConstruct/blob/1.14.126-GTNH/src/main/java/tconstruct/tools/gui/CraftingStationGui.java)：精确类型、容器当前玩家/世界、私有 posX/Y/Z、logic、InventoryCraftingStation.logic、InventoryCraftingStationResult.logic，均要求与当前真实收到的世界 TileEntity 引用相同。原始槽位 0 结果、1-9 3×3 矩阵；10-45 玩家栏，46+ 旁边箱子，后两组不作为输入矩阵读取。
- 所有支持的窗口还要求实际显示 screen.inventorySlots 等于本地玩家 openContainer，结果槽和输入槽的 Slot.inventory 引用与矩阵/结果对象精确一致，矩阵 slotIndex 准确。只调用已缓存的 InventoryCrafting.getStackInSlot 和 InventoryCraftResult.getStackInSlot，绝不调用配方匹配、修改工具、消耗材料等方法。
- TiC [InventoryCraftingStation](https://github.com/GTNewHorizons/TinkersConstruct/blob/1.14.126-GTNH/src/main/java/tconstruct/tools/inventory/InventoryCraftingStation.java) 与 [InventoryCraftingStationResult](https://github.com/GTNewHorizons/TinkersConstruct/blob/1.14.126-GTNH/src/main/java/tconstruct/tools/inventory/InventoryCraftingStationResult.java) 仅从实际逻辑库存读取对应缓存；不读取侧边储物内容。
- TiC [SlotCraftingStation](https://github.com/GTNewHorizons/TinkersConstruct/blob/1.14.126-GTNH/src/main/java/tconstruct/tools/inventory/SlotCraftingStation.java) 的修理/强化分支若结果与中心格为 IModifyable，自己走 ToRemove/消耗分支而不经 super.onPickupFromSlot；不能假装收到了 FML 回调。工具白名单状态由独立 ToolCapture 记录；合成格/预览里的 TiC 工具也可含白名单工具状态（非已交付产物），不保存原始 NBT。

### 新事件字段

`crafting_grid_preview_observed`：已验证本地合成 GUI 中可见 `input_grid`、`result_preview`、`grid_width/height`，`preview_not_delivered:true`。仅稳定预览，非合成完成。即使服务器未向客户端触发合成回调，也可看到已摆好的材料/结果预览，不推导“成功制作”。

`crafting_transaction_observed`：

- 成品 registry、meta、默认名称（可读时），与 `output` 身份对象。身份对象没有虚假的 count 字段。
- `callback_count`：真实本地回调条数；`callback_reported_counts`：原始汇报的 stackSize 序列；`callback_count_semantics:"reported_stack_sizes_not_new_units"`。保留首/末 tick、关闭原因，不把回调序列相加。
- `crafting_gui_scope`：vanilla_player_inventory / vanilla_workbench_displayed_container / tconstruct_station_exact_tile / local_callback_without_verified_gui；已匹配时 window_id，真实 TiC tile 时有确定世界坐标。
- `input_grid_before`、`input_grid_at_first_callback`、`input_grid_at_last_callback`、`input_grid_after`：各个实际可读时刻的非空槽位，包含 slot, row, column, item, meta, count。网格前后存在可信同容器帧时附带 `input_grid_changes`，范围 `client_same_gui_snapshot_change_not_consumed_receipt`。它是前后槽位变化，不等于服务端已消费的材料收据。回调自身的矩阵亦只接受实际已核对类型；没有看到的槽位或数量不会补造。
- `quantity_scope:"observed_net_local_inventory_not_crafting_receipt"`：同时具有可比的前帧与稳定后读数，此时 `player_output_before_count`、`player_output_after_count`、`player_output_net_delta` 是 **registry+meta 聚合（不按 NBT 区分）** 的本地持有变化。范围 `main_armor_cursor`。结果为 0 也不表示没有合成，可能流向附属箱子。
- `quantity_scope:"unknown_callback_report_only"`：没有可靠配对读数；没有可宣称的产量。
- `output_tool_snapshot`：可读到的真实客户端回调工具状态白名单，非自定义名称或原始 NBT。TiC 预览与输入工具同样只有限定白名单字段。

稳定策略：相同输出回调有 6 tick 安静间隔，合成结果的本地持有量在后采样持续稳定至少 4 tick；GUI 切换暂停确认 12 tick；观察最多 100 tick，超时或结束仅发不完整证据而不强行补数。

## 2. 范围采矿：中心目标和邻近变化独立

实际 GTNH 2.9.3 Tinkers' Construct 为 `1.14.126-GTNH`：

- [AOEHarvestTool](https://github.com/GTNewHorizons/TinkersConstruct/blob/1.14.126-GTNH/src/main/java/tconstruct/library/tools/AOEHarvestTool.java) 的 `onBlockStartBreak` 在服务端处理真正的范围破坏：需要有效目标、InfiTool tag、工具未破损、非潜行；`breakRadius`/ `breakDepth` 决定范围，`Width++` 与 `Height++` 在各自轴上扩大半径一格；地板/顶板的宽度与高度根据玩家朝向旋转，侧面则依据命中面。服务器还检查排除表、目标硬度、采掘条件、工具损耗；客户端无法证明这些全部执行。
- 仅接受经过源码与真实二进制检查的精确类 [Hammer](https://github.com/GTNewHorizons/TinkersConstruct/blob/1.14.126-GTNH/src/main/java/tconstruct/items/tools/Hammer.java)、[Excavator](https://github.com/GTNewHorizons/TinkersConstruct/blob/1.14.126-GTNH/src/main/java/tconstruct/items/tools/Excavator.java)；标准半径 1、深度 0。读取其实际公开半径/深度、白名单的未损坏/扩展标记与本地非潜行状态。LumberAxe 自定义整棵树算法、Scythe 特殊收获、Battleaxe、其他不明范围工具不按相同几何猜测。
- [HarvestTool.isEffective(Block,int)](https://github.com/GTNewHorizons/TinkersConstruct/blob/1.14.126-GTNH/src/main/java/tconstruct/library/tools/HarvestTool.java) 是依据工具有效采掘类别/方块材质的查询，用作额外保守筛选，而非模拟完整服务端算法。排除机器/其他不确定类别；没有有效性结果时不扩大观察。
- 在本人实际左键目标（Forge 事件或按住攻击键时的真实方块命中面）尚存在时，按验证的平面几何记录候选邻近方块。最多 4 组，每组最多 48 个邻近位置、每轴半径不超过 3；仅同一个已接收且加载的 Chunk 对象内。跨 Chunk 即便已经加载也不纳入，不使用生成器、不会从缺失区块造出“空气”。
- 要先存在正常本地直接目标的持久移除事件。邻近位置还必须在中心首次观察移除前后 6 tick 内变为空气并持续至少 12 tick，没有被回滚，也没有独立的待确认本地目标。多个范围组的重叠邻近位置去重；中心和其他明确直接目标依旧各自使用正常 `block_removal_observed`，在范围组中不再次计数。
- 如同坐标 chunk 对象被卸载/reload、世界或维度变更、切换为普通工具/潜行使旧有效范围意图不成立，或中心未完成观察，则丢弃该组。快速瞬时破坏可能在最早快照之前发生；服务器没有发来、观察期间无法同一 Chunk 读取、超时、超范围、无可靠命中面等均不补猜。

`range_mining_observed`：中心坐标、primary_block/meta、工具身份与受支持平面信号、clicked_face、plane、width_radius/height_radius/radius；`primary_counted_separately:true`、`neighbor_changes` 列表及 `neighbor_count`（去重后的候选邻近移除，均有实际前后块、metadata 和确认间隔），`same_received_chunk_only:true`。每项及整组注明 **nearby_changes_observed_not_confirmed_local**，因为其他玩家或服务器变化也可能同时发生。它不是“确定本人用一锤挖掉 N 个”的服务端证明。

## 3. 核对与实测边界

- 固定整合包 manifest、真实 TConstruct 1.14.126-GTNH JAR/源码、Forge 1614/MCP SRG 字段由独立审计核对。TiC ToolCore#getDamage 会更新显示元数据，因此记录器在工具身份上不调用它；工具损伤、部件、修理/强化白名单由 ToolCapture 直接读取允许字段。非 TiC 物品优先使用 ItemStack 原始 metadata 字段，不通过任意 mod 显示损伤方法改变堆叠。
- `tests/game-fixtures/dev/chronicle/CraftingMiningCheck.java` 通过 `GameAdapterCheck` 执行，Java 8 独立编译运行通过：合成回调 1/2/3/4 分组成一条净 +4，不是 +10；已有成品后快速转移回调 6 只观察到 +2；2×2/3×3、TC 真实 tile、侧箱可能接收但本人净 0、缺少前帧、结束未稳定等条件；正常预览不计成品。范围 3×3 的 8 个邻居、展开后按实际朝向 5×3 的 14 个邻居；明确中心/重叠组去重、同块边界、已接收 Chunk 对象更换、潜行、普通工具替换、回滚均验证；旧版库存光标/储物测试仍通过。
- 测试为构造的仿真 fixture，无任何实录用户数据文件、服务器地址、玩家 UUID 或私人聊天。Forge 正式构建、实际模块接口审计与真实用户安装后的多人录制验收分开报告。
