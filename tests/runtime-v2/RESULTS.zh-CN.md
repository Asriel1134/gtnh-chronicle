# Chronicle 2.2.0 独立运行时测试结果

**最终正式发行 JAR SHA-256**：`23e7ff93535a1fc41da486a9c1bd0e55817bb6ce35a8f47cd5781d34e6198135`（490588 字节）。官方 GTNHGradle + RetroFuturaGradle `reobfJar` 生成。以下三个独立 JVM 测试均实际读取并输出上述同一个最终 JAR 哈希，不以源码或较早候选替代。

真实固定版生产二进制、发布源码及映射静态核验：**475 个断言全部通过**。包含 2.1 全部 319 项，以及 GTNH 2.9.3 实际 TinkersConstruct 1.14.126-GTNH、IguanaTweaksTConstruct 2.7.15、TiC 工具材料/部件和独立弓弦/箭羽 ID、Forge 真实加工回调顺序、GT 多方块诊断缓存及错误字段、BQ 领取记录、维度/服务端标识/战斗 SRG 接口。所有文件均为固定官方公开版本，下载只用于本地核验，不包含于发布包。

| 通过项 | Java 17.0.21.1 | Java 21.0.13.1 | Java 25.0.5.1 |
|---|---:|---:|---:|
| GTNH lwjgl3ify 3.1.0 内置真实 RFB 1.1.1 + Forge 1614 ASM 发现最终 JAR | 66 类 | 66 类 | 66 类 |
| Forge ASM 实际生成的订阅包装器调用发行版 tick；schema 2、背包 0→2→1、游标别名、维度重同步及会话/移动 | 14 事件 | 14 事件 | 14 事件 |
| 可选 BQ/ReplayMod 隔离模拟器基线与失效处理 | 29 检查 | 29 检查 | 29 检查 |
| 真实 GT ID112/113；真实 RFG SRG Minecraft + Netty，MUI2 解码本地 PacketBuffer，BQ 四类真实任务进度隔离 | 通过 | 通过 | 通过 |
| 实际 InventoryPlayer 游标读取；实际缺失/接收区块与 biome 哨兵，正式版 Travel 不修改原数组 | 通过 | 通过 | 通过 |
| 实际 vanilla 5/27/54 槽漏斗/箱子，正式版 StorageCapture.snapshot 排除所有 36 个玩家槽 | 通过 | 通过 | 通过 |
| 实际 vanilla 2×2/3×3 InventoryCrafting，正式版 CraftingCapture.grid 准确读取格位和真实堆叠数量，排除其它库存 | 通过 | 通过 | 通过 |
| 实际 SRG NBTTagCompound，正式版 ToolCapture 固定类型数值/布尔读取，错误类型/缺失键安全拒绝，原数据未被修改；实际 ItemStack 原版耐久字段准确且无修改 | 通过 | 通过 | 通过 |
| 最终 JAR ToolCapture 专项隔离模拟器：材料注册名称、未知 ID、弓弦/箭羽 ID 冲突、真实损伤字段、青金石计数、同引用状态变化、换件不冒充升级、限频与维度重置 | 通过 | 通过 | 通过 |

官方 RFG SRG merged Minecraft 本地测试产物 SHA-256 `d253f2106b6c42cd09e68e3eb271a05bffc1063ab065ac1a7425f1586d3b5891`。真实类型测试分支不使用 Minecraft 类型桩；它只在独立内存中构造合成工具、区块、容器、任务与 PacketBuffer，不连接服务器，也不读取私人日志、存档、回放或资料。TiC 具体工具和 TGregworks 材料在隔离测试中属于源码/生产二进制 API 核验与工具语义模拟，**没有启动完整 TiC/GTNH Mixin 环境**。不能把这些测试解读为所有模组已经实机联机运行过。

**尚未实际启动完整 GTNH 图形客户端或联机。** 建议用户在自己的 2.9.3 实例中复现：普通/大锤挖掘，坠落与生命变化，工作台/匠魂工具台，仓库取放，蒸汽锻造锤和多方块诊断、任务奖励、跨维度及跨登录世界范围。观察日志与 ReplayMod 的时间关联、是否漏报、是否出现意外性能影响；没有服务器提供的数据不能凭空证明事件因果。正常 JVM CDS 和隔离 Log4j/Netty 初始化提示不代表测试失败。

## 历史记录：2.1.0 独立验证（已被本次最终测试覆盖）

**正式候选 JAR SHA-256** `5aa874c7a25414b16b60f053d6f3a8213207ca58c854752fb00761037014ec77`（414408 字节）。由官方 GTNHGradle + RetroFuturaGradle 的 `reobfJar` 生成。

真实固定版生产二进制及映射静态核验：**319 个断言全部通过**。包括 GTNH 2.9.3 清单、GT5U（Java 21/25 实际 Multi-Release 类）、BetterQuesting、实际 ModularUI 1/2、ReplayMod、StorageDrawers 2.2.31、EndlessIDs 1.7.4、ChunkAPI 0.8.4、MCP stable12、Forge SRG 映射及 Mojang 1.7.10 客户端原始类指令。

| 通过项 | Java 17.0.21.1 | Java 21.0.13.1 | Java 25.0.5.1 |
|---|---:|---:|---:|
| GTNH lwjgl3ify 3.1.0 内置真实 RFB 1.1.1 + Forge 1614 ASM 扫描 | 50 个类 | 50 个类 | 50 个类 |
| Forge ASM 动态订阅包装器调用发行版 tick；schema 2、背包增减、会话与位置、维度基线、鼠标持有栈与对象别名不会产生假增减 | 13 条事件 | 13 条事件 | 13 条事件 |
| 可选 BQ/ReplayMod 测试桩兼容、基线与失效处理 | 29 个断言 | 29 个断言 | 29 个断言 |
| 真正的 RFG SRG Minecraft 类型与 Netty，MUI2 本地缓冲读取、BQ 四种真实任务类按合成 UUID 隔离进度、GT ID112/113 | 通过 | 通过 | 通过 |
| 真正 InventoryPlayer 的 SRG 游标字段和方法：正式版 CursorAccessor 读取身份、区分实际空游标 | 通过 | 通过 | 通过 |
| 真正 ChunkProviderClient 的缺失/已有区块查询；正式版 Travel 从实际原始列数组读 ID 并跳过未初始化值，不修改数组 | 通过 | 通过 | 通过 |
| 真实 vanilla 5/27/54 槽漏斗/箱子容器；正式版 StorageCapture.snapshot 读取全部 GUI 固有槽位，排除全部 36 个玩家槽 | 通过 | 通过 | 通过 |

独立测试使用的 SRG merged Minecraft 产物 SHA-256 `d253f2106b6c42cd09e68e3eb271a05bffc1063ab065ac1a7425f1586d3b5891`，由官方 RFG 生成，不在发行包中分发。最后四项使用真实二进制和实际游戏 SRG 类型，不使用 MC 类型桩。它们在单独 JVM 的内存中生成合成游标、区块、容器与任务状态，绝不连接服务器、保存世界或读用户资料。

**仍未完整启动 GTNH 图形客户端或实际联机。** 真实类加载、真实生产方法的隔离测试并不等同于已经在完整 Mixin/所有模组初始化环境及用户私服长时运行；建议使用自己 2.9.3 实例复现蒸汽锻造锤、漏斗/箱子、抽屉、游标取放、维度及真实群系切换流程。Logger/JVM CDS 提示为隔离测试环境的预期初始化提示，无失败断言。
