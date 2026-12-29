# Chronicle 2.1：携带光标、库存重同步与容器观察

## 1. 先纠正本人物品总量

旧版本只聚合 InventoryPlayer.mainInventory 和 armorInventory，遗漏了玩家正在鼠标光标上携带的 ItemStack。拾起一整组再少量放入机器/漏斗、余量放回原槽的操作，会产生误导性的清空再获得变化。新版以 **mainInventory + armorInventory + InventoryPlayer 唯一 carried cursor** 为同一个观察范围（`inventory_scope: "main_armor_cursor"`）。

已与 Minecraft 1.7.10 的官方 Forge 1614 / MCP Stable_12 映射和真实运行版 ModularUI 2 2.3.99-1.7.10 核对：

- `InventoryPlayer.func_70445_o()` 是 `getItemStack()`，而不是当前手持栏；其私有存储是 `field_70457_g`（itemStack）。
- [ModularUI2 CursorSlotSyncHandler](https://github.com/GTNewHorizons/ModularUI2/blob/2.3.99-1.7.10/src/main/java/com/cleanroommc/modularui/value/sync/CursorSlotSyncHandler.java) 的实际运行字节码读取同一 `func_70445_o` 并在同步时设置同一 `InventoryPlayer.func_70437_b`。因此不能将 MUI2 cursor 和 vanilla cursor 分别相加。
- 同一 ItemStack 对象被界面临时引用到普通槽与 cursor 时只计一次。未知 cursor 接口或不完整库存数组时，跳过整个库存采样，而非仅取一部分导致虚假损失。
- 每 5 tick 采样一次，各物品变体按 registry+meta 聚合；候选数量连续 3 个采样一致后才报告。同一玩家的拖动、鼠标携带、换槽不会被当成投入/消费。窗口打开/关闭/替换后暂停确认 12 tick，并保留上一次已稳定总量；真实投入后马上关闭窗口，仍可在最终总量稳定时记录。
- 登录初始 200 tick 稳定期；玩家、世界、维度、InventoryPlayer 实例更换或观测暂时不可用后，重新建立 40 tick 稳定基线，不将重同步的历史库存作为新收获。正常退出不强行刷新未稳定数量，也不把光标自动清空作为物品损失。
- 总量范围保持显式一致：`inventory_delta_observed`、`inventory_first_observed`、`inventory_stockpile_observed` 增加 `inventory_scope`。新增 `inventory_baseline_rebased` 仅包含 reason、可见物品变体数和范围等元数据，不导出完整基线库存。
- 仍为客户端数量差，而非服务器事务。持续快速变化可能合并为一个净变动；不足约 0.5 秒的短时变化可能被忽略；若长延迟服务器修正跨过稳定窗口，也不能保证还原每次真实动作。没有网络注入或服务器组件。

## 2. 真实仓储 GUI 的独立观察

所有仓储类型严格与实际本地显示屏幕、EntityPlayer.openContainer 和对应 backing inventory 绑定。没有根据视觉布局猜哪些是仓储槽，也不把玩家自己的槽位归入仓储。

### 普通漏斗/箱子

实际 1.7.10 Mojang 客户端字节码经 Forge SRG 映射验证：

- `NetHandlerPlayClient.func_147265_a` 处理 S2DPacketOpenWindow：库存类型 0 创建合成 `InventoryBasic`，库存类型 9 创建新 `TileEntityHopper()`。包内没有普通箱子/漏斗的世界块坐标。客户端 GUI 背后的库存对象可能与刚点击的世界 TileEntity 完全不同。
- 漏斗屏幕真实类是 `net.minecraft.client.gui.GuiHopper`（不是 inventory 子包），底层 `net.minecraft.inventory.ContainerHopper` 私有 `field_94538_a` 为实际 GUI backing inventory。
- 箱子的 `net.minecraft.client.gui.inventory.GuiChest`、`ContainerChest.func_85151_d()`（getLowerChestInventory）。标准箱子 27 槽，双箱子 54 槽；漏斗 5 槽。
- `Container.inventorySlots` 为 `field_75151_b`，`windowId` 为 `field_75152_c`；Slot.inventory = `field_75224_c`，slotIndex = `field_75225_a`。只采纳真实 Slot.inventory 对象与容器 backing inventory 的引用完全一致的槽位。
- 对实际客户端库存对象和世界 TileEntity 引用完全一致的少数情况，或实际 `InventoryLargeChest.func_90010_a(IInventory)` 判断其包含刚点击箱子组件，才记录已验证的 `block_x/y/z/dim`。双箱子坐标仅是已验证的其中一半锚点，所有 54 槽构成整体界面。
- 普通多人客户端若只有合成 backing inventory，则只录制真实 GUI 可见内容。若刚有唯一符合种类的本地右键点击（40 tick 内、块/TE 仍一致），额外记录 `candidate_block_x/y/z/dim`, `candidate_block`，`association: recent_matching_local_click_unverified_position`，**绝不变成已验证坐标**。无匹配或有多个互相冲突的点击时，标注 `unbound_current_client_container`。

### Storage Drawers

GTNH 2.9.3 manifest 确认 StorageDrawers 2.2.31-GTNH。实际运行 JAR 中：

- [GuiHandler](https://github.com/GTNewHorizons/StorageDrawers/blob/2.2.31-GTNH/src/main/java/com/jaquadro/minecraft/storagedrawers/core/handlers/GuiHandler.java) 从收到的坐标取本地 TileEntityDrawers 并创建 [GuiDrawers](https://github.com/GTNewHorizons/StorageDrawers/blob/2.2.31-GTNH/src/main/java/com/jaquadro/minecraft/storagedrawers/client/gui/GuiDrawers.java)。界面的 `tileDrawers` 必须与 `ContainerDrawers.getStorageInventory().tile`、相同世界的实际 TileEntity 精确相同。
- 不调用 Storage Drawers 的 GUI Slot.getStack()，其 InventoryStorage getter 会更新渲染快照及 overrideStack。新版只读 actual TileEntityDrawers 的 `getDrawerCount()`、`isDrawerEnabled(index)`、`getDrawer(index)` 和 IDrawer 的 `getStoredItemPrototype()`、`getStoredItemCount()`。实际记录数量来自真实 drawer client cache，而非 prototype 的 1 个示意物品。
- 本地 Forge 左/右键直接操作抽屉正面时，以实际被点击 tile 身份绑定互动事件，并仅在 40 tick 短窗口内读取该 tile 的客户端缓存。最多同时保留 8 个最近互动对象；不后台扫描抽屉墙。
- 抽屉数量通过客户端同步，可能延迟或不完整。缺少 prototype 而数量 >0 时，不当作空抽屉。打开同一抽屉 GUI 后取消直接互动窗口监测，避免两路重复记录。有些直接行为可被原 Mod 拦截或不发布 Forge 本地交互事件，不能声称完整记录了全部抽屉操作。

### 事件与证据

- `container_gui_open_observed` / `container_gui_close_observed`：实际当前客户端容器的开启/关闭。
- `container_slot_baseline_observed`：GUI 初始稳定缓存，不是新投入。界面至少 10 tick 且快照稳定 4 tick 后才报告。
- `container_slot_delta_observed`：变化包含 slot/index、role:"storage"、before/after 的物品 registry、meta、数量。仓储槽位属于储物，不在事件里猜为输入或输出；归因为 `unknown_no_causal_transaction`。
- `container_interaction_observed`：真实本地抽屉点击证据，附实际 tile 位置及可用的初始抽屉状态。不是成交/取出回执。
- `container_kind`：hopper / chest / double_chest / drawer_ui。scope：vanilla_displayed_container / drawer_gui_client_cache / drawer_front_client_cache；精确位置、候选位置、未知位置分开。GUI 关闭和区块卸载后不继续读取。
- 世界方块/TE 访问前另外验证实际 ChunkProviderClient 已接收、坐标吻合、非空占位 Chunk；不能信任 vanilla client chunkExists 永远 true 的返回值。

## 3. 可复现回归

扩展的 `GameAdapterCheck` 调用 `StorageInventoryCheck`：Java 8 源码独立编译执行通过。所有样本均为构造的测试数据，不附任何实际用户录制文件或身份信息。

- 54 个铁锭拾起到光标，分三次放入漏斗，51 个余量归位；第二轮 51→48。准确得到两条稳定铁锭变化 -3、-3，净 -6；独立记录铁板 +2、+2，总 +4。没有虚假的 -54/+51 或 -51/+48，亦没有把板材输出与具体机器交易强行关联。
- 开/关窗口、两阶段光标/栏位同步、同对象 cursor alias、临时修正、快速转移、归位、实际掉落和未稳定退出均检验。
- 新维度/玩家库存实例的历史库存重新建立基线，无人工里程碑；无法解析 cursor 时拒绝发出部分数量。
- 真实 Hopper/Chest backing 身份匹配，玩家或无关槽排除，冲突点击不定位，合成 GUI 仅候选坐标，真实双箱子组件锚点。
- Storage Drawers 控件验证 exact tile identity，直接互动读取大于 64 的真实缓存数量、GUI 监听，错误 tile 不绑定。收到区块验证避免从未加载页面伪造变化。
- 上述 fixture 不能代替真实客户端多人服务器录制；实机验收仍建议按两轮漏斗加工的小测试重新观察事件序列。
