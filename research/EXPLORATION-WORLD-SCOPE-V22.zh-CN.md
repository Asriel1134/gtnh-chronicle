# 2.2 本地会话范围与探索/生存观察

不引入新的网络协议、核心修改或服务端依赖。不保存服务器地址、存档路径、玩家名/UUID、原始 NBT、其他玩家身份或原始输入。此模块仅从已存在的本地客户端状态、Forge 本人回调读取。

## 会话范围

`WorldScopes` 在当前实例的 gtnh-chronicle 根目录中创建32字节随机密钥文件 .workspace-scope.key。该文件用于本地 HMAC-SHA256，不写入任何日志、HTML 或导出，也不应分享。缺失时只创建新文件，非法现有文件不覆盖；不可读取时返回未知 scope。每个出现的标识均为截短到128位的 HMAC，而非公开可字典枚举的普通地址哈希。

session_start.data:
- workspace_id：本地实例密钥衍生的安装范围。
- world_scope_id：按经过域区分的连接别名加本机玩家标识衍生；两种范围为 multiplayer_alias、integrated_save_alias。集成存档目录名和远端连接地址只在内存用于输入，未联网解析。
- world_scope_kind/world_scope_confidence：connection_alias_only，或者 unknown；同一值仅为重连别名。服务器重置、同地址代理分流、存档替换、多个角色和新安装都会影响实际身份，不能当作世界权威 ID。以前的日志无此字段，默认不同会话互不合并。项目需要使用者明确确认会话范围。

已核对官方 RFG 生成的实际 1.7.10 SRG 二进制与 MCP stable12：
Minecraft.func_71387_A (isIntegratedServerRunning), func_71401_C (getIntegratedServer), MinecraftServer.func_71270_I (getFolderName), Minecraft.func_147104_D (getCurrentServerData), ServerData.field_78845_b (serverIP)。只取本地玩家 func_110124_au 的 UUID 做 HMAC。日志值并不能还原上述输入；不要任意转发本地密钥。

## 探索与生存

| 事件 | 客户端证据和限制 |
|---|---|
| movement_discontinuity_observed | 相邻最多5游戏刻位姿样本距离至少64格、较大位置上下文改变或维度变化；跨维度不计算欧氏距离。不是精确传送事件，原因也可能为门户、重生、服务器纠正。20 tick rate limit，维度变化独立记录。 |
| location_visit_observed | 128×128 格网按维度，仅本地玩家所在已同步区块列。有界每会话4096格网，40 tick采样，格网访问不等于发现村庄或命名地标。原路线/群系/矿物目标记录保留。 |
| player_health_change_observed | 本地 EntityLivingBase 健康值读取，20 tick 小窗口采样的下降、恢复、最小值；不解释伤害原因。实体/世界上下文变化重建基线。 |
| player_death_observed / player_respawn_observed | 本人已观察正健康转零或真实本地 GameOver GUI；随后正健康的本地观察。无服务器死亡原因或重生手续的权威证明。 |
| combat_attempt_observed | 真实 Forge AttackEntityEvent 回调且 actor===本地玩家、target 为同世界非玩家 EntityLivingBase，仅聚合最多16个 registry 类型的本人尝试。不是命中或击杀数量。 |
| combat_target_health_observed | 仅短时观察最后一个本人尝试的非玩家目标对象的健康下降/零健康（200 ticks 窗口，5 ticks采样），不以消失/卸载判定死亡，不归因击杀，不保留目标 UUID、名称或玩家身份。 |
| notable_item_observed | 少量登记明确的纪录片物品线索（钻石、绿宝石、下界之星、龙蛋、烈焰棒/恶魂之泪、金苹果特定meta、凋零骷髅头等）。只在首次个人持有或正向数量快照可见时产生，非真实战利品/奖励/矿物来源判断。 |

实际 API：EntityLivingBase.func_110143_aJ、Entity.field_70170_p、EntityList.func_75621_b、Forge AttackEntityEvent.target 与 PlayerEvent.entityPlayer，真实目标版本二进制已核对。Forge 的攻击尝试可能只来自客户端本地回调，不读取服务器伤害事件。

## 可复验边界

tests/exploration-fixtures 是独立隔离替身（26项）。检查随机安装范围持久、连接/存档/玩家隔离、未知范围、无原始身份、错误密钥保留，健康/死亡/恢复、移动断点、两个格网及维度、非本地/玩家目标排除、非玩家零健康不归因、重要物品去重；不声称整个 Minecraft 联机环境已验收。实际 RFG/Forge 类解析和发布 JAR 测试另见正式运行时报告。
