# 归期 · Guiqi Calendar

归期是一款面向 OPPO ColorOS 桌面的 Android 日程小组件。它把「现在做什么、还有多久、下一站在哪」放在桌面上，默认使用简体中文、北京时间和 24 小时制。

当前版本 **1.0.0-alpha.3** · Android 12 及以上 · `com.guiqi.calendar`

## 三种卡片

- **4×2 标准**是默认布局。当前事项、地点、时间进度与下一项安排集中显示。
- **2×2 紧凑**保留日期、星期、标题、开始时间和短地点，空间允许时显示倒计时。
- **4×4 时间轴**增加可滚动列表、日程颜色、当前时间和次日预告。

每张卡片可以单独选择日历、主题、透明度、字号、信息密度和隐私模式。课程、复习、摄影和出行通过本地关键词规则分类，规则顺序可调整。学习进度只表示计划时间已经过的比例。

## 日程从哪里来

在 Google Calendar 中安排或修改日程，也可以通过已连接 Google Calendar 的 ChatGPT 操作。手机把变更同步到 Android 系统日历后，归期从 Calendar Provider 只读查询事件实例，通过 AppWidget 和 RemoteViews 更新桌面。手动刷新只会重新读取手机已有的数据。

应用仅声明 `READ_CALENDAR` 和 `RECEIVE_BOOT_COMPLETED`，没有网络或日历写入权限，不需要注册归期账号。手机必须有可访问的日历来源。未接入 Google OAuth、OPPO 厂商服务卡片或负一屏。

## 验证范围

- 20 项 JVM 单元测试通过。Android 15 模拟器使用隔离测试日历，验证了三种卡片、跨版本升级、重复事件改期、取消、离线展示和权限恢复。
- OPPO ColorOS 17 实机已安装并启动签名包，系统识别到三种组件，已确认标准卡片绑定至系统桌面。真实 Google 日程、各尺寸视觉效果和后台刷新时延仍需进一步核查。

## 从源码运行

准备 JDK 17、Android SDK Platform 36、Build Tools 35.0.0 和 36.0.0 及 platform-tools。设置 `JAVA_HOME` 和 `ANDROID_HOME` 后，在 Windows PowerShell 中执行以下命令。macOS 和 Linux 可将 `.\gradlew.bat` 换为 `./gradlew`。

```powershell
.\gradlew.bat testReleaseUnitTest lintRelease assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

如已安装其他签名的归期，请使用独立模拟器调试，避免覆盖时签名冲突。仓库不包含个人签名、APK、私有配置或日程数据。

打开归期，允许读取日历，确认「日历来源」后选择尺寸，点「添加到桌面」。已添加的卡片可通过右上角菜单单独配置。若找不到日程，先检查「同步与诊断」和手机账号的日历同步开关。

## 工程结构

- `app/src/main/java/com/guiqi/calendar/` 包含日历查询、日程排序、情景规则、更新任务、卡片渲染和配置界面。
- `app/src/main/res/` 包含组件声明、布局和图标。
- `app/src/test/` 包含时间边界、重复实例、重叠、跨日和情景测试。
- [架构决策](docs/ARCHITECTURE.md) · [技术调研](docs/RESEARCH.md)

## 已知限制

系统日历同步、省电调度和桌面宿主都会影响刷新时机。倒计时可能在事件切换时短暂过期。撤销权限后，桌面可能保留旧画面至下一次刷新。跨时区、极端字号和长时间后台运行仍需更多实机测试。
