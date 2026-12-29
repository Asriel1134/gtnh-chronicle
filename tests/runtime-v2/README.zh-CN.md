# Chronicle 2.2.0 独立运行时审计（保留 2.1 历史证据）

本目录只包含验证代码/文档，不含第三方模组、用户日志或游戏存档。以下依赖用于本地测试，**不得打进 Chronicle JAR**。

## 真实依赖和 GTNH 2.9.3 版本

[官方发布清单](https://github.com/GTNewHorizons/DreamAssemblerXXL/blob/5774aeded4bf6a8ac3ffe829306475e6bda8ab40/releases/manifests/2.9.3.json) 明确固定实际运行时 ModularUI 1.3.5 和 ModularUI2 2.3.99-1.7.10。不能仅核对 GregTech 编译用的较旧 1.3.4 / 2.3.92-1.7.10。GT5-Unofficial 是 Multi-Release JAR，静态检查分别选择 Java 21 及 Java 25 实际版本。

将下表官方资源下载至任意独立测试缓存目录，并按左列命名（不在源码 ZIP 或发行包中分发这些二进制）。校验哈希由脚本强制执行。

| 测试缓存文件 | 发布来源 |
|---|---|
| pack-2.9.3.json | [DreamAssemblerXXL 2.9.3 固定清单](https://raw.githubusercontent.com/GTNewHorizons/DreamAssemblerXXL/5774aeded4bf6a8ac3ffe829306475e6bda8ab40/releases/manifests/2.9.3.json) |
| forgePatches.jar | [lwjgl3ify 3.1.0 forgePatches（包含真实 RFB 1.1.1）](https://github.com/GTNewHorizons/lwjgl3ify/releases/download/3.1.0/lwjgl3ify-3.1.0-forgePatches.jar) |
| gt.jar | [GT5-Unofficial 5.09.54.279 生产 JAR](https://github.com/GTNewHorizons/GT5-Unofficial/releases/download/5.09.54.279/gregtech-5.09.54.279.jar) |
| bq.jar | [BetterQuesting 3.8.96-GTNH](https://github.com/GTNewHorizons/BetterQuesting/releases/download/3.8.96-GTNH/BetterQuesting-3.8.96-GTNH.jar) |
| mui1-runtime.jar | [ModularUI 1.3.5](https://github.com/GTNewHorizons/ModularUI/releases/download/1.3.5/modularui-1.3.5.jar) |
| mui2-runtime.jar | [ModularUI2 2.3.99-1.7.10](https://github.com/GTNewHorizons/ModularUI2/releases/download/2.3.99-1.7.10/modularui2-2.3.99-1.7.10.jar) |
| replay.jar | [ReplayMod for GTNH V2.0 可选独立模组](https://github.com/Strawxg/Replaymod-For-GTNH/releases/download/V2.0/Replaymod-2.5.2-GTNH-release2.0.jar) |
| drawers.jar | [StorageDrawers 2.2.31-GTNH](https://github.com/GTNewHorizons/StorageDrawers/releases/download/2.2.31-GTNH/StorageDrawers-2.2.31-GTNH.jar) |
| endless.jar | [EndlessIDs 1.7.4](https://github.com/GTMEGA/EndlessIDs/releases/download/1.7.4/endlessids-mc1.7.10-1.7.4.jar) |
| chunkapi.jar | [ChunkAPI 0.8.4](https://github.com/LegacyModdingMC/ChunkAPI/releases/download/0.8.4/chunkapi-mc1.7.10-0.8.4.jar) |
| minecraft-1.7.10-client.jar | [Mojang 1.7.10 原始 client.jar](https://launcher.mojang.com/v1/objects/e80d9b3bf5085002218d4be59e668bac718abbc6/client.jar)（仅本地核验，勿随模组分发） |
| mcp-stable12.zip | [MCP 1.7.10 stable12 映射](https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp_stable/12-1.7.10/mcp_stable-12-1.7.10.zip) |

## 本地复验

先完成源码根目录的官方 GTNHGradle 编译与 smoke.py 依赖准备；Java 21 和 Java 25 任一都可运行类加载测试，静态核查建议使用 JDK 25 的 javap。

```sh
python tests/runtime-v2/verify_apis.py --cache /path/to/pinned-cache --javap /path/to/jdk25/bin/javap --forge .build/deps/forge.jar --srg-minecraft build/rfg/srg_merged_minecraft.jar --patched-source build/rfg/srg_patched_minecraft-sources.jar
python tests/runtime-v2/run_rfb.py --artifact dist/GTNH-Chronicle-2.2.0.jar --patch /path/to/pinned-cache/forgePatches.jar --java /path/to/jdk21/bin/java --binary-cache /path/to/pinned-cache
python tests/runtime-v2/run_rfb.py --artifact dist/GTNH-Chronicle-2.2.0.jar --patch /path/to/pinned-cache/forgePatches.jar --java /path/to/jdk25/bin/java --binary-cache /path/to/pinned-cache
```

- 第一条：审计固定版生产 jar 的真实字节码，包括 GT 客户端活动/工作许可、机器界面真实坐标、槽位索引/角色/库存绑定、MUI2 同步缓存、流体缓存、进度、电路及多方块同步字段、BQ 任务定义与进度、ReplayMod 文件名和最后数据包时钟。另核对 Forge 1614 内置 SRG 数据配合 MCP stable12 字段语义。
- 第二、三条：真实 lwjgl3ify/RFB 1.1.1 子类加载器、Forge 1614 ASM 发现以及 **Forge 实际动态生成的订阅包装器**派发最终 JAR 的 tick；隔离 SRG 形状测试桩检查会话，背包事件，无泄漏、维度、关闭及新 schema 行。独立 JVM 使用原来的可选模组模拟器校验 ReplayMod/BQ 路径。不会把测试桩打进模组。
- 若给出 --binary-cache，再通过相同真实 RFB 加载**原发布 GT5、BQ 和 MUI2**的基础类。验证真实 GT 枚举的蒸汽锻造锤编号 112/113（可重现用户的早期测试）、UuidDatabase 实际 Map 行为、DBEntry 方法、MUI2 Boolean/Int 值缓存，在 getter 改变但缓存未更新时仍读缓存，sync key `machine:0`，以及发行版 `Game.call` / `Game.field` 调用这些真实依赖方法与字段。不提供以下参数时，三个极小 MC 类型桩只为链接而设，不调用其游戏逻辑。如果官方 Gradle 已生成 SRG merged Minecraft，可追加：

```sh
--srg-minecraft build/rfg/srg_merged_minecraft.jar --netty /path/to/netty-all-4.0.10.Final.jar
```

该分支完全移除 MC 类型桩，使用真正的 RFG SRG 类、官方 Minecraft 依赖 Netty 4.0.10.Final（哈希固定）。在本地内存构造 PacketBuffer，实际调用 MUI2 Boolean/IntSyncValue.read 后，用最终记录器的反射助手读出同步结果；实际构造 BQ TaskRetrieval、TaskCrafting、TaskFluid、TaskHunt 并检查两组虚构 UUID 的进度隔离。**仍未启动完整游戏或进行网络通信**。

## 2.1 新增实际二进制证据与测试

- InventoryPlayer 的 SRG `func_70445_o` 返回鼠标持有栈，`field_70457_g` 是同一个存储字段。MUI2 2.3.99 的 ModularSyncManager.getCursorItem 与 CursorSlotSyncHandler 使用相同 vanilla API，不能额外再统计一份。
- Minecraft 1.7.10 原版客户端的 NetHandlerPlayClient.handleOpenWindow（Forge SRG `func_147265_a`）在箱子窗口使用新建的 InventoryBasic，在漏斗窗口使用新建的 TileEntityHopper，而不是世界中的方块实体。该数据包没有方块坐标；仅可记录窗口实际可见内容，将本地最近一次点击作为未确认的候选位置。漏斗 GUI 的实际类名为 `net.minecraft.client.gui.GuiHopper`（不是 inventory 子包）；箱子为 `net.minecraft.client.gui.inventory.GuiChest`。真正本地对象有一致性证据时才使用精确位置。
- Storage Drawers 2.2.31-GTNH 的 GUI 处理器从实际客户端 World 按坐标读取 TileEntityDrawers，GuiDrawers.tileDrawers 与 ContainerDrawers.getStorageInventory().tile 可核对身份。InventoryStorage.getStackInSlot 读取会更新内部 InventorySnapshot 及 render override，因此纪录器不应调用它来轮询；读 IDrawer.getStoredItemPrototype/getStoredItemCount 的客户端缓存。缓存变化依然不证明交易主体。
- 真正的 ChunkProviderClient.chunkExists 恒为 true，不能证明收到数据。其 provideChunk 为现有 LongHashMap 查找，缺失时返回 EmptyChunk；后者 isEmpty=true。普通 Chunk 的原始字节数组未初始化值为 255；EndlessIDs 1.7.4 注入短数组，读取 ID 取无符号值，未初始化值 65535，在客户端查询普通 biome 方法会返回海洋默认值。避免原版 getBiomeArray（EID 明确抛出异常），优先读 getBiomeShortArray；仅在真实接收区块、已加载及正确 chunk 坐标且缓存非哨兵时采集列 ID。GTNH 同版 ChunkAPI 负责扩展数据同步；不把默认回退当作真实生物群系。
- `run_rfb.py` 启用 `--srg-minecraft` 时，2.1 新分支还通过真实 InventoryPlayer 和正式版本 CursorAccessor 检查相同真实 SRG 游标身份与空游标；实际 ChunkProviderClient 在隔离空世界引用下查找缺失/已有区块，读取真实未初始化 biome sentinel，并让正式版 Travel 读取实际原始列数组；实际构造 5、27、54 槽的 vanilla 容器，用正式版 StorageCapture 的 snapshot 精确读取实际存储槽，排除 36 个玩家槽（无需打开 GUI 或启动图形游戏）。这些是对真实实现及映射的本地隔离测试，不代表完整 Mixin 环境已联机验收。

## 记录语义及局限

MUI2 的 ItemSlotSH 缓存正常由 readOnClient 网络中解码更新，但缓存对象可能传给当前槽位且存在 forceSyncItem()。因此**记录到本地同步缓存变化不等于已经证明服务器事务或玩家亲自输入/取出**。GT 多方块运行字段、错误位 64 与结构标志组合来自实际 GUI 缓存；只表示该时刻客户端观察，不能凭日志精确证明结构首次成型/实际完成时刻。BQ getUsersProgress(UUID) 读该任务的内存 TreeMap；没有写服务器任务进度或读取全部用户。ReplayMod 时钟是最后录制包，不是 GUI/交互触发的准确游戏时刻。

整个审计未建立完整实机联机测试：没有启动 GTNH 完整客户端、完整 Mixin 链、连接私人服务器、加载用户存档或打开真实游戏机器 GUI。即使测试通过，也建议用户在自己 2.9.3 实例的同一机器上复现之前的蒸汽锻造锤流程、确认新的 GUI/槽位/任务事件，并验证录制过程中性能。

## 2.2 新增真实版本依赖与工具/装备核验

| 本地缓存文件 | 固定公开发布资源 |
|---|---|
| tc.jar | [TinkersConstruct 1.14.126-GTNH](https://github.com/GTNewHorizons/TinkersConstruct/releases/download/1.14.126-GTNH/TConstruct-1.14.126-GTNH.jar) |
| tc-sources.jar | [TinkersConstruct 1.14.126-GTNH source](https://github.com/GTNewHorizons/TinkersConstruct/releases/download/1.14.126-GTNH/TConstruct-1.14.126-GTNH-sources.jar) |
| iguana.jar | [IguanaTweaksTConstruct 2.7.15](https://github.com/GTNewHorizons/IguanaTweaksTConstruct/releases/download/2.7.15/IguanaTweaksTConstruct-2.7.15.jar) |
| iguana-sources.jar | [IguanaTweaksTConstruct 2.7.15 source](https://github.com/GTNewHorizons/IguanaTweaksTConstruct/releases/download/2.7.15/IguanaTweaksTConstruct-2.7.15-sources.jar) |

2.2 复用所有上述 2.1 真实二进制回归，并新增真实 API 及发布源码约束。在原静态命令追加 `--srg-minecraft build/rfg/srg_merged_minecraft.jar --patched-source build/rfg/srg_patched_minecraft-sources.jar`；运行时改为最终 2.2.0 JAR。独立工具回归：`python tests/test_tool_capture.py dist/GTNH-Chronicle-2.2.0.jar`（省略 JAR 参数将测试源码）。JDK 由 `CHRONICLE_JAVA` 指定可执行文件。

### 真实工具数据与安全边界

- TiC 1.14.126-GTNH 的 `ToolCore.getDamage(ItemStack)` **会修改**原始 metadata，并把真实损伤折算成百分比，不能用来观察真实耐久。2.2 只读取固定数值键 `InfiTool.Damage`、`TotalDurability` 等；其他未识别工具记录物品身份，不猜耐久。原版的实际 metadata/最大耐久字段也已从 SRG 核对。
- 从已注册 TiC 材料的 `TConstructRegistry.toolMaterials` 映射读取数值 ID 对应的注册名称。GT5U 实际 bwcrossmod.tgregworks.MaterialsInjector 调用 TGregRegistry.addToolMaterial；工具观察只依赖 TiC 注册表中已出现的记录，不猜测没有注册的 TGregworks 材料，也没有单独启动 TGregworks 1.0.34。注意 `getMaterial(int)` 对未知 ID 有木材回退，不能据此假报材料；未知 ID 保留数字。四个部件仅采用 Head/Handle/Accessory/Extra 与实际 getPartAmount。弓弦与箭羽根据实际部件物品区分 CustomMaterial 类型；独立命名空间中 ID 不得匹配同号普通材料（如 ID 9 不代表纸质弓弦），只保留实际注册材料物品及原始变种 ID。
- 仅读取固定类型的公开数值/布尔字段，如采掘等级、剩余强化槽、青金石/红石/石英/烈焰粉数值、Iguana ToolLevel、强化宽高、精准采集；数值强化数组只公开计数，不公开 tooltip 索引或任何自定义文字。没有原始 NBT、地图上的其他玩家、自定义名字。未实现的模组特殊标签不猜测。
- `equipment_observed` 初始或切换/替换（不是升级）；`tool_state_observed` 同一客户端 ItemStack 引用下的状态变化（仍不能保证游戏中的唯一物品身份或动作原因）；`tool_wear_observed` 为限定频率的损伤数值改变，不能直接称为维修、挖掘或服务器同步。装备样本需稳定，切换容器及维度重新等待。只记录当前握持的工具类与四个原版护甲槽，普通方块/物品切换不会产生装备记录风暴。整类工具状态也可附带到挖掘观察中。
- TiC Hammer/Excavator 的实际 `AOEHarvestTool` 在服务器按命中面、玩家朝向、宽高/深度、工具是否有效、潜行、损坏及排除配置执行范围采掘；该几何用于限定**候选观察**，不证明每块由玩家亲自破坏。LumberAxe/Scythe 自定义算法不假装相同。
- 真实 Forge 1614 官方 RFG patched SlotCrafting 在扣减材料之前发布 FML crafting callback；普通回调可展示当时所见配方格，输出数量为回调所见，不凭空计算批处理总数。TiC CraftingStation 修改/修理自有路径绕过原版回调，多玩家环境也可能完全没有客户端回调，因此工具的后续状态与界面快照必须保持独立解释。

完整模组 Mixin 与联机环境仍需用户自己的服务器/客户端进行实机验收；隔离测试只基于真实接口与合成内存数据，不是录制真实玩家活动。
