# Chronicle 2.2.0 发布验证

本报告把官方构建、真实版本接口复查、隔离观察回归、真实用户**旧版**日志的工作台复验与新版实际私服试录严格分开。前四者通过不代表最后一项已经完成。

## 正式发行

GTNH 2.9.3，Minecraft 1.7.10 / Forge 10.13.4.1614，以原生 GTNHGradle 2.0.34 与 RetroFuturaGradle 2.0.6、Gradle 9.7.1 wrapper、MCP stable12、Java8目标编译。冷环境通过 Mojang/Forge 合并、Fernflower、311个Forge修补与589个泛型注入、官方 reobfJar（66 个 Java8 classfile）。最终 reobfJar 再执行生成一致字节。非独立 javac/ECJ 伪造发行 Mod。最终正式 JAR GTNH-Chronicle-2.2.0.jar 490,588 字节，SHA-256 `23e7ff93535a1fc41da486a9c1bd0e55817bb6ce35a8f47cd5781d34e6198135`；独立 Chronicle-Studio.html 806,159 字节，SHA-256 `e3773d4d3da2665f5c0965c84047a5b2f58dfd74f1a873793c73718a3f978f5c`。随包页面与独立 HTML 逐字节一致。

## 主要测试

- **范围开采与合成**：同区块范围工具 3×3、扩展面、主目标/邻块分开、重叠去重、回滚/区块替换拒绝。四个回调报告栈1、2、3、4分一组，测试可信持有量净增4而不是错误相加10；快移、光标、预览、未确认绑定、有/无稳定后样本，以及 2×2、3×3、支持匠魂工作站的实际窗口形状。观察仍不是服务端交易或掉落证明。
- **多方块与任务**：成型、运行、配置、同步错误和不可用原因的受支持字段，多方块诊断/形成/运行24项；任务奖励状态25项，队伍共享、基线重新稳定、空奖励、未知数据、批量同步。前版基础任务37项、机器采样29项、群系21项等保持绿色。
- **装备**：白名单匠魂固定字段、材料组件注册表（含独立弓弦、箭羽类别）、装备参考替换与同对象变化、已观察耐久；不调用会改动展示metadata的工具损伤读取，不保存任意 NBT 或自定义名称。
- **探索与身份**：26项独立回归覆盖随机本地密钥、scope不可比、连接/存档/本机玩家区分、未知/破损密钥保护、无原始身份字段，实际已接收地块位置、维度/移动断点、本人健康/死亡后恢复、排除玩家和他人攻击事件、目标生命不归因击杀、重要物品去重。
- **摘要与长期写入**：真实发行写入器区分直接目标拆除/邻块样本以及合成组/回调条数，槽位的正负变化、已有占用、个人净差、货物流线索都不重复加为生产量。25,000条队列压力、字符负载限额、超长行122,880字符压缩、不可写磁盘、CSV公式中和及生成查看器版本安全替换。
- **真实二进制和运行时**：实际 2.9.3 GT/BQ/MUI/ReplayMod/EndlessIDs/StorageDrawers/TConstruct/Iguana 等发行二进制、实际 RFG SRG/MCP、公开固定版源码约束的独立检查共475项通过。真实 RFB1.1.1 和 Forge 1614 在 Java17.0.21.1、21.0.13.1、25.0.5.1 分别扫描66个类、实际生成订阅派发14条事件、29项可选适配器断言；真实RFG SRG矩阵2×2/3×3、Typed NBT工具读取、光标、区块、仓储、真实 GT/BQ/MUI 同步类测试通过。最终运行时测试具体计数见 tests/runtime-v2/RESULTS.zh-CN.md。
- **离线前端**：React/TypeScript、真正 shadcn/Base UI Nova/Neutral。项目候选、显式跨会话范围确认、关联物料/位置/时间线索、人工阶段修正/排除/完成标记、CSV/Markdown/状态导出、合成输入格和真实回放锚点。40项单元/领域测试及27项真实 Chromium 本地 file:// 交互全部通过：章节提议、同别名需人工复选确认、跨会话归入、阶段覆盖/排除/恢复、实际 CSV/MD 下载、持久化、关联仓储及合成格检查，无外部请求或运行时错误。

## 用户实际旧版日志复验（非新版实机）

将用户授权的上一版 (2.1) 20分钟长样本读入最终 2.2 工程。纯引擎解析 **1507 条有效行、保存全部1507条源证据，217 个片段**；自动索引同物料/时间/可观察位置的相关线索，候选包括砖块、砖粉、漏斗、铁齿轮及方解石等。单独区分旧日志中已有的直接目标数量与可能缺失的扩展范围（没有凭库存最大值补出未观察的方块），齿轮旧回调1–4不求和；+4 之后还会观察到取用或转移，记录的局部净变化和全会话最终净变化并非总制作量。方解石只有仓储和库存关联线索时不虚造已加工阶段。真实 Chromium 的直接文件导入、候选分页与人工采纳项目检查通过；私人原始日志、位置、录像及用户 ID 不写入发布包。

## 当前真实边界

尚未在用户私服运行2.2版本，不能说真实2.2全程录制已验证。纯客户端只看到同步状态和本地回调：自动化瞬时移动、关闭窗口的机器内部、未收到区块、服务端交易/实际任务受益玩家、真实传送或死亡原因都可能未知。通过新版记录做短时实机验收，再进行长期使用。

执行方法：BUILDING.md，`python smoke.py`、`python tests/run_extra.py`、`python tests/test_reward_claims.py dist/GTNH-Chronicle-2.2.0.jar`、`python tests/test_tool_capture.py dist/GTNH-Chronicle-2.2.0.jar`、`python tests/test_travel_production.py dist/GTNH-Chronicle-2.2.0.jar`、`python tests/check_release_index.py`、`python tests/check_row_budget.py`、`python tests/check_studio_journey.py`、`python tests/test_replay_index.py`，viewer/ 下 npm test / npm run test:browser，实际二进制和运行时复验见 tests/runtime-v2/README.zh-CN.md。
