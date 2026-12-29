# 可选模组适配核查

- GTNH 2.9.3 发布清单 `github_mods.BetterQuesting.version`：3.8.96-GTNH。
- BetterQuesting：<https://github.com/GTNewHorizons/BetterQuesting/tree/3.8.96-GTNH> （git tree/commit 97d9d3ac9dbb44e4e16c79c0b52edb8302566ef2）。
  - 实际发布 JAR SHA256: 6a82e56ae46ff961005fd53c0741f265a95365e88afddc2f49d4c72fde49a38e。已核查其 NetQuestSync 字节码引用 SRG `func_71410_x`、`func_71387_A`。
  - `QuestingAPI.getQuestingUUID(EntityPlayer)` 用服务器名称缓存修正离线 UUID。只在内存中获取玩家自身身份，不导出名字/UUID。
  - `NameCache.getName(UUID)` 不认识 UUID 时返回其字符串，可作为登录期间的未同步判据。
  - `QuestCache#getVisibleQuests` + 名称缓存 + 稳定任务库用于保守地等待初始同步。网络可能按不同包发送任务定义、个人进度、名称与可见任务。稳定等待仍不是服务器同步完成协议。
  - `QuestDatabase.INSTANCE` 的 UUID 键映射以及 `IQuest.getCompletionInfo(UUID)` 给出实际同步到客户端的个人任务完成记录。避免调用 `isComplete(UUID)`，后者会包含全局完成记录。
  - `QuestTranslation.translateQuestName(UUID,IQuest)` 是实际任务展示名翻译方法。
  - `NetQuestSync` 只在接收个人进度后产生客户端更新，`QuestEvent.COMPLETED` 是服务器事件；通知不是可靠完成信号。仅在专用服务器客户端内存中调用。集成服务器（单机或局域网主机）/ BQ 进度目录非空时禁用任务扫描，避免通过 getCompletionInfo 触发服务器磁盘进度加载。本适配轮询客户端记录，记录首次观察，不虚构服务器事件。
  - 登录/重同步/任务定义变化时，等待至少15秒、至少三次相同的完整个人进度集合；完整库变化（UUID键、definitionRevision、定义对象标识）或完成集合回退使基线作废。这可能忽略登录期间、回退后的少量新任务；强制选择宁可漏掉也不把旧任务当新完成。
- Replaymod-For-GTNH V2.0：<https://github.com/Strawxg/Replaymod-For-GTNH/releases/tag/V2.0>
  - 实际 release JAR `Replaymod-2.5.2-GTNH-release2.0.jar` SHA256: 00d7b2ef2f7c70ca2dc0d99028f7eaaeb2787076716406cc9f23d8502cb9bb09，大小 10,946,585 bytes。通过读取实际 class 文件字段/方法签名核查。
  - `ReplayModReplay.instance.getReplayHandler()` 非空表示正在回放；该判断方法同样被 V2.0 兼容层自身广泛使用。
  - `ReplayModRecording.instance.getConnectionEventHandler().getPacketListener()` 可获取录像器。其公有 `getCurrentDuration()` 返回录像包时钟（最近一个包时间戳，实测 release class 字节码为读取字段 lastSentPacket 后直接 lreturn）；私有 `outputPath` 为当前计划输出路径，`startTime` 为录像元数据日期基准，`saveService.isShutdown()` 区分失效的旧录像器。
  - 以 `replaymod_last_packet` 标示实际录像包时钟，而非本地时间相减；可能落后于现场事件（例如服务器没有发新包），最终录像改名、分割、删除或恢复后需要手工对应，未读取或修改回放文件本身。
  - 仅输出文件名、不输出目录或服务器信息。未安装或不兼容时不会硬依赖 ReplayMod。
