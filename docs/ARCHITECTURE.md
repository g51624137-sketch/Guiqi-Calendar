# 架构决策

采用 Android 原生 Java 17 和 XML，API 31 起，便于用现有 SDK 离线验证与 RemoteCollectionItems。实际设备若不满足重新评估。AGP 8.13.2、Gradle 8.13。优先零运行时三方依赖，业务规则可独立 JVM 测试。

CalendarContract → 实例去重、时区及半开区间处理 → 情景、当前和下一项 → RemoteViews → 桌面与应用预览。配置按 appWidgetId 隔离。只用本机日历缓存，不额外保存私人标题。刷新由 URI 变化任务、时间边界、系统广播、宿主回调与手动操作触发，保留低频兜底，避免精确闹钟权限、前台服务和高频轮询。数据可见性由系统同步决定。平台替代条件见 RESEARCH.md。

## alpha.3 实现定位

- CalendarSource 按来源 ID 查询 Calendars 和 Instances。自动选择可见 com.google 来源，手动来源以实例配置为准。普通窗口为北京今天至后天零点，查询扩展一天避免 UTC 全天日期错位。忽略已取消、删除或本人拒绝的事件，按日历 ID、事件 ID、起始时刻去重。全天按 UTC 日期标签重建北京零点。零时长事件暂按一分钟。备注展示最多 180 UTF-16 单位。
- Agenda 使用 [开始,结束)；当日定时事项优先于全天提醒，重叠时取先结束者，下一项按开始时间。学习进度只计经过的时间。出行按已有地点及显式目的地字段展示。指定倒计时按日期额外查选中实例，移动开始时间后可能需重新选取。
- Prefs 独立 SharedPreferences，新建卡片复制默认设置。MainActivity 通过 AppWidgetHostView 预览。WidgetProvider 的三个入口进入 Updates 的单线程读写队列。WidgetViews 复用一套布局，4×4 采用 RemoteCollectionItems。OpenActivity 优先 Google 日历，缺少应用时由 DetailActivity 重新只读查询事件，地点由用户点击后交给地图。
- ChangeJob 用 TriggerContentUri 监听日历根 URI 和子项，更新延迟配置 1.5 秒、最大合并延迟 10 秒，执行后重新注册。数值不是系统时延承诺。非唤醒 RTC 闹钟关注日界、开始结束和提前两小时阈值，附近一小时内有定时事件或正在进行时，最多增加每 15 分钟一次进度刷新。宿主周期配置 1 小时。系统阻止后台或进程被强行停止时需重新打开应用。
- 主项在两小时内、宽度和字号允许时由宿主 Chronometer 计秒。其余相对时间和进度均为上次读数。省电或启动器延迟时可能出现过期画面或短暂负计时。组件只能看到手机已有数据。切换主题、重启、改时区等须在目标机验证时效。
