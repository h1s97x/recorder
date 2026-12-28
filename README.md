# ZenKit 录音机（ZenKit Recorder）

面向国内使用习惯的 Android 原生录音机应用，全简体中文界面，纯本地运行、不联网（**不声明 `INTERNET` 权限**），无账号、无云同步、无广告、无统计，是对标 OPPO ColorOS 17 系统录音机的国产化替代，也是 ZenKit 中文化工具套件的一员。

> 当前状态：**0.2.0**（ColorOS 17 风格视觉与动效升级，不扩功能；debug APK 可产出；93 项 JVM 单元测试全部通过；已接入 ZenKit v1 统一应用图标；已在 Android 16 模拟器完成核心链路验收与 0.2.0 浅色 / 深色逐屏截图检查）。

## 功能（MVP）

整体为浅色 tonal 卡片式界面（0.2.0 起）：大圆角卡片（24 / 28 / 32dp）、大号细体等宽计时数字、红色主色，页面带柔和渐变背景；底部为悬浮胶囊导航，共 2 个页签：**录音 / 文件**；点击文件进入全屏播放页。

### 视觉与动效（0.2.0）

- **色板与背景**：`ui/theme/RecorderTheme.kt` 内建浅色 / 深色完整 tonal 色板（`primary`、`primaryContainer`、`surface` 系、`outlineVariant` 等），录音页与播放页使用 `tonalPageBrush()` / `tonalPlayerBrush()` 渐变背景；统一字体层级与圆角规范（卡片 24dp、大卡片 28dp、主视觉 32dp、小控件 16dp、胶囊形）。
- **录音页**：标题 + 「纯本地」锁定标签；32dp 圆角主视觉卡片（状态胶囊含呼吸脉冲圆点、格式标签、62sp 计时、状态提示、64 格波形）；空闲态为带呼吸光晕的 86dp 麦克风主按钮，录音中切换为「暂停 / 结束」双按钮，暂停后「继续」变实心主色、「结束」变中性按钮 + 红色图标；底部格式与隐私说明卡片；权限引导为 `primaryContainer` 色调卡片，进出带展开收起动画。
- **波形**：每格独立弹簧动画，按采样新旧做透明度渐变；录音中主色、暂停时柔和半透明、空闲为低透明度装饰波形、有历史数据时保留浅色波形。
- **文件列表**：计数胶囊（缩放淡入）、50dp 胶囊搜索框（聚焦加粗变主色 + 缩放清除按钮）、卡片错峰入场（每项 42ms）、按压回弹、增删位移动画、圆角菜单；空状态为同心圆环 + 弹簧入场。
- **播放页**：28dp 圆角主卡片；圆形主色滑块手柄；播放 / 拖动时当前时间强调加粗；84dp 播放按钮带呼吸光晕，图标缩放交叉切换；倍速胶囊非 1.0× 时高亮，切换时数字上下滚动 + 回弹放大；底部三张等宽操作卡片（重命名 / 分享 / 删除）。
- **弹层与转场**：重命名 / 删除确认使用自绘动画弹层（遮罩渐隐、卡片 88%→100% 弹簧入场、退出先缩后关、`imePadding` 适配输入法）；页签切换方向性滑动淡入、播放页上滑覆盖、Snackbar 20dp 圆角 `inverseSurface` 平滑移动。
- **动效与触感**：`ui/RecorderMotion.kt` 提供按压回弹（`pressScale`）、呼吸相位（`rememberPulsePhase`）与触感反馈（`RecorderHaptics`），用于主按钮、卡片、页签、倍速胶囊与列表点击。

- **录音**：
  - 运行时申请 `RECORD_AUDIO`（Android 13+ 同时申请 `POST_NOTIFICATIONS`），权限被永久拒绝时引导前往系统设置。
  - `MediaRecorder` 录制 M4A（MPEG_4 容器 / AAC 编码，44.1kHz，128kbps）。
  - 前台服务（`foregroundServiceType="microphone"` + 常驻通知 + `PARTIAL_WAKE_LOCK`），熄屏、切后台继续录音；通知栏显示录音状态与已录时长，并提供「暂停 / 继续」「结束并保存」快捷操作，点击通知返回录音页。
  - 录音中：大号计时（单调时钟，暂停不计时）、暂停 / 继续、实时音量波形（每 80ms 采样 `maxAmplitude`，平方根曲线归一化，64 格滑动窗口）。
  - 先写入 `<文件名>.m4a.part` 临时文件，结束后校验并转正为 `.m4a`；不足 1 秒的录音不保存，空文件 / 异常文件不进入列表。
  - 默认命名 `录音_yyyyMMdd_HHmmss`，同名自动追加 `(2)`、`(3)`…；重命名与新建共用同一套命名校验（空、超长、非法字符、重名）。
- **文件列表**：显示名称、时长、大小、日期（今天 / 昨天 / M月d日 / 带年份）；按时间倒序；支持关键词搜索（名称 / 文件名，不区分大小写）；空库与搜索无结果各有独立中文空状态；右上角菜单可重命名、分享、删除（二次确认）。
- **播放**：进度条拖动定位、播放 / 暂停、播放结束自动停在末尾（可重播）、0.5× / 1.0× / 1.5× / 2.0× 循环倍速（切换倍速保持暂停状态）；播放页内也可重命名、分享、删除。
- **分享**：`FileProvider` 授权 + 系统分享面板（`audio/mp4`），应用本身不联网。
- **深色模式**：浅色 / 深色跟随系统。

## 技术栈

- Kotlin 2.4.21 + Jetpack Compose + Material 3
- AGP 9.4.1（内置 Kotlin）+ Gradle 9.8.2，JVM 17
- minSdk 26 / targetSdk 36 / compileSdk 37（`androidx.core:core-ktx` 1.19.1 要求）
- 共享设计系统：`com.zenkit:common`（本仓库不修改，通过 `-PzenkitCommonPath` 引用本地源码）
- 录音：`MediaRecorder`（AAC in MP4）；播放：`MediaPlayer` + `PlaybackParams`；时长探测：`MediaMetadataRetriever`
- 依赖原则：除 Compose / AndroidX / `zenkit-common` 外不引入额外三方库；未使用 GMS、Firebase、广告或统计 SDK

## 模块与目录

```text
app/src/main/kotlin/com/zenkit/recorder/
  domain/recording/  纯 Kotlin 业务逻辑：Recording / RecordingRepository 抽象、RecordingNaming（命名与校验）、
                     RecordingClock（单调时钟计时状态机）、Waveform（振幅归一化与滑动窗口）、
                     RecordingFormatter（时长 / 大小 / 中文日期）、RecordingQuery（排序与搜索）、
                     Playback（倍速与进度换算）
  data/              FileRecordingStore（文件型仓库，纯 JVM 可测）、AndroidDurationProbe、
                     AudioRecorderEngine / AndroidMediaRecorderEngine、AudioPlayer / AndroidAudioPlayer
  recorder/          RecorderController（服务↔界面状态桥）、RecordingService（前台服务 + 计时 + 波形采样）、
                     RecordingNotifier（通知渠道 / 常驻通知 / 快捷操作）、RecorderViewModel、RecorderScreen
  files/             RecordingsViewModel、RecordingsScreen（列表、搜索、空状态、重命名 / 删除入口）
  player/            PlayerViewModel、PlayerScreen（进度条、倍速、重命名 / 分享 / 删除）
  ui/                RecorderIcons（Canvas 手绘图标）、ZenCard、按钮、RecorderControls（圆形主按钮 + 呼吸光晕）、
                     RecorderMotion（按压回弹 / 呼吸相位 / 触感）、FloatingCapsuleNav、AudioPermission、Dialogs、RecordingSharer
  ui/theme/          RecorderTheme（浅色 / 深色 tonal 色板、字体层级、圆角规范、页面 / 播放页渐变背景）
  navigation/        RecorderTab（2 个页签）与 RecorderApp（单 Activity + 状态导航 + Snackbar）
  MainActivity.kt / RecorderApplication.kt / AppContainer.kt
app/src/main/res/    strings.xml（全部中文文案）、主题、通知小图标、FileProvider 路径、Launcher 图标
app/src/test/kotlin/com/zenkit/recorder/
  domain/recording/  命名、计时、波形、格式化、查询、倍速 / 进度单测
  data/              FileRecordingStore 单测（临时目录 + 注入时长探测）
  files/ player/     RecordingsViewModel、PlayerViewModel 单测（协程测试调度器 + Fake AudioPlayer / Repository）
```

设计要点：

- `domain/` 不依赖 Android；录音引擎、播放器、时长探测均以接口 / 函数注入，ViewModel 与文件仓库可在纯 JVM 上单测。
- 录音文件保存在应用专属外部目录 `Android/data/com.zenkit.recorder/files/Music/recordings/`（不可用时退回内部 `files/recordings/`），卸载应用会一并删除；FileProvider 仅暴露这两个目录。
- 计时使用单调时钟（`SystemClock.elapsedRealtime()`），暂停 / 继续只累计有效录制时长。
- 录音服务与界面通过进程内单例 `RecorderController`（`StateFlow`）同步状态；通知栏快捷操作通过 `PendingIntent` 发送到服务。
- 不引入 `navigation-compose`、Room：当前使用轻量 Tab 状态导航 + 文件系统仓库，减少离线依赖与版本冲突。
- 列表图标为 Canvas 手绘（不引入 material-icons-extended）；主题在 `ui/theme/RecorderTheme.kt` 内自建浅色 / 深色配色（红色主色 `#E5484D`）。

## 构建与测试

环境要求：JDK 17、Android SDK（platform `android-37.0`）。本机 C 盘空间紧张时建议把 Gradle 缓存放在其他盘（如 `F:/gradle`），并搭配本地 `zenkit-common` 源码：

```bash
# 单元测试
GRADLE_USER_HOME=F:/gradle ./gradlew :app:testDebugUnitTest -PzenkitCommonPath=F:/code/h1s97x/zenkit-common

# 构建 debug APK（产物：app/build/outputs/apk/debug/app-debug.apk）
GRADLE_USER_HOME=F:/gradle ./gradlew :app:assembleDebug -PzenkitCommonPath=F:/code/h1s97x/zenkit-common
```

联网环境下可去掉 `--offline`；本机实测加 `--offline` 会因 `kotlinx-coroutines-test` 元数据缓存不匹配而失败，默认建议不加。

单元测试共 **93 项**（全部通过）：

| 测试类 | 数量 | 覆盖内容 |
| --- | --- | --- |
| `RecordingNamingTest` | 13 | 默认命名、扩展名处理、去重、重命名校验（空 / 超长 / 非法字符 / 重名 / 保留当前名） |
| `RecordingClockTest` | 9 | 开始 / 暂停 / 继续 / 结束状态机与非法转换 |
| `WaveformTest` | 11 | 振幅归一化曲线、最小可见值、滑动窗口裁剪 |
| `RecordingFormatterTest` | 10 | 时长、文件大小（二进制单位）、中文日期（今天 / 昨天 / 月日 / 带年份） |
| `RecordingQueryTest` | 6 | 时间倒序 + 标题倒序、关键词过滤（不区分大小写、匹配文件名） |
| `PlaybackTest` | 7 | 倍速循环、进度与播放位置换算及边界裁剪 |
| `FileRecordingStoreTest` | 13 | 列表扫描、忽略 `.part` / 空文件 / 外来文件、草稿创建与去重、重命名、删除、时长探测调用 |
| `RecordingsViewModelTest` | 6 | 刷新、搜索、重命名、删除及失败分支 |
| `PlayerViewModelTest` | 18 | 打开自动播放、加载失败、播放 / 暂停、拖动、倍速、进度轮询、播放完成重播、重命名 / 删除 / 关闭 |

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `RECORD_AUDIO` | 录制麦克风声音（运行时申请） |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MICROPHONE` | 录音前台服务，保证熄屏 / 后台继续录制 |
| `POST_NOTIFICATIONS` | Android 13+ 显示录音状态常驻通知（运行时申请） |
| `WAKE_LOCK` | 录音期间保持 CPU 唤醒，避免熄屏后计时与采样中断 |

**不声明** `INTERNET`、`ACCESS_NETWORK_STATE` 等任何联网权限，也不声明 `READ/WRITE_EXTERNAL_STORAGE`（仅使用应用专属目录）。

## 图标

接入 ZenKit v1 统一应用图标（key = `recorder`，紫色 `#8E5AE6` 渐变底 + 白色胶囊麦克风 + U 形托架 + 立杆底座）：采用规范的 PNG 图层方案——`mipmap-anydpi-v26/ic_launcher.xml` 与 `ic_launcher_round.xml` 引用 `mipmap-xxxhdpi` 下的 432×432 前景 / 背景位图层（`ic_launcher_foreground.png`、`ic_launcher_background.png`），并以完整图标 `png/recorder.png` 缩放生成 mdpi–xxxhdpi（48 / 72 / 96 / 144 / 192 px）的传统 `ic_launcher.png` 兜底；`AndroidManifest` 的 `android:icon` / `android:roundIcon` 指向 adaptive icon。未提供 monochrome 主题图标层。通知栏小图标为单色矢量麦克风。图标主色为紫色，应用内交互主色仍为红色 `#E5484D`。

## 已知限制与未完成项

- 验证范围：JVM 单元测试 93 项全部通过；另于 2026-12-28 在 Android 16（API 36）模拟器（`emulator-5554`）完成一轮核心链路验收——冷启动与运行时权限引导、开始 / 暂停 / 继续 / 结束保存（`.m4a.part` 转正为 `.m4a`）、应用退后台与熄屏约 4 秒期间文件持续增长（前台服务 `microphone` 类型 + `PARTIAL_WAKE_LOCK` 生效）、通知状态与时长更新、列表展示（时长 / 大小 / 日期）、自动播放 / 暂停 / 1.5× 倍速、重命名（含空名校验与磁盘文件改名）、`FileProvider` 分享面板、删除二次确认与空状态、通知点击回到录音页的 Intent（`open_recorder`），全程无崩溃。
- 0.2.0 视觉升级验证：`:app:testDebugUnitTest`（93 项）与 `:app:assembleDebug` 均通过；模拟器上以截图逐屏检查了浅色与深色下的无权限引导、空闲首页、录音中、暂停、停止后回空闲、文件列表、播放中 / 播放完成 / 倍速切换高亮、重命名弹层（含输入法弹起）。由于模拟器同时被其他会话反复抢占（前台被切走、屏幕熄灭、出现其他应用 ANR），以下项目**只做了代码检查、未完成截图确认**：重命名内联校验错误、删除确认弹层及其进出动画、空库 / 搜索无结果空状态、搜索框聚焦与清除、进度条拖动时的时间强调、浅色下播放页新手柄、Snackbar 提示条外观；触感反馈的实际手感、按压缩放 / 列表入场 / 页签与播放页转场的中间帧也无法用截图确认。
- 尚未在真机及国产 ROM 的后台限制下验收；模拟器熄屏仅验证约 4 秒，未做长时录制与 Doze 测试。通知栏的「暂停 / 继续」「结束并保存」按钮只确认了通知中已注册对应动作与 `PendingIntent`（应用内暂停 / 继续已验证），未实际点击通知按钮；列表搜索输入、进度条拖动、2.0× 倍速、播放结束重播、深色模式、API < 26 传统图标外观仅由单测 / 编译 / 资源检查覆盖。
- 未做音频焦点（`AudioFocus`）与耳机拔出处理：播放时可能与系统音乐同时出声；录音期间来电 / 其他应用占用麦克风时会录音失败并提示。
- 未做列表内直接播放、波形回放、录音剪辑、导入外部音频。
- 倍速不跨录音记忆（每次打开播放页重置为 1.0×）。
- 录音文件仅保存在应用专属目录，未提供「另存到公共音乐目录」或批量导出（分享单条可用）。
- 时长通过 `MediaMetadataRetriever` 探测，个别损坏文件探测失败时列表显示 `00:00`；播放页以播放器实际时长为准。
- 未做桌面小组件、英文界面与多语言、应用商店元数据；按要求未做账号 / 云同步 / AI 转写 / 通话录音。

## 相关文档

- 决策记录：`docs/DECISION.md`
- 执行计划：`docs/EXECUTION_PLAN.md`
- 变更记录：`CHANGELOG.md`
