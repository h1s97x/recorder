# Changelog

All notable changes to ZenKit Recorder will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

## 0.2.0 — ColorOS 17 风格视觉与动效升级

不新增功能，仅重做界面视觉与交互反馈；业务逻辑、权限与数据层未改动。

### Changed

- **主题与色板**：重写 `RecorderTheme`，浅色 / 深色各一套完整的 tonal 色板（primary / primaryContainer / surface 系 / outlineVariant 等），页面与播放页使用 `Brush` 渐变背景（`tonalPageBrush` / `tonalPlayerBrush`）；统一字体层级（`RecorderTypography`）与圆角规范（卡片 24dp、大卡片 28dp、主视觉 32dp、小控件 16dp、胶囊形）。
- **录音页**：标题区加大号标题 + 「纯本地」锁定标签；主视觉卡片（32dp 圆角）内依次为状态胶囊（录音中带呼吸脉冲圆点）、格式标签、62sp 细体等宽计时数字（录音中主色、暂停时置灰，颜色平滑过渡）、状态提示文案、64 格波形；空闲态为带呼吸光晕的 86dp 麦克风主按钮，录音中切换为「暂停 / 结束」双按钮，暂停后「继续」变为实心主色按钮、「结束」变为中性按钮 + 红色图标；底部新增格式与隐私两行说明卡片；权限引导卡片改为 `primaryContainer` 色调卡片 + 圆形麦克风图标 + 全宽主按钮，进入 / 退出带展开收起动画。
- **波形**：每格波形独立弹簧动画（高度归一化 + 最近采样更亮的透明度渐变），录音中主色、暂停时柔和半透明、空闲无数据时显示低透明度装饰波形、有历史数据时保留浅色波形。
- **文件列表**：标题右侧新增「共 N 条录音」计数胶囊（缩放淡入）；搜索框改为 50dp 胶囊形，聚焦时边框加粗、图标变主色，输入内容后出现带缩放动画的清除按钮；录音卡片支持错峰入场（每项延迟 42ms、上移淡入）、按压回弹、增删位移动画；更多菜单圆角 20dp、无 tonal 抬升、带阴影；空状态重做为同心圆环 + 弹簧缩放入场。
- **播放页**：顶部返回按钮 + 标题；主卡片 28dp 圆角，标题 / 元信息 / 进度条 / 时间 / 播放按钮 / 倍速胶囊依次排列；M3 4 默认竖条滑块手柄替换为 22dp 圆形主色手柄（带同色阴影）；播放或拖动时当前时间变为强调色并加粗；播放按钮 84dp、播放中带呼吸光晕，图标在播放 / 暂停 / 重播间缩放交叉切换；倍速胶囊为非 1.0× 时高亮（`primaryContainer` 底色），切换时数字上下滚动并回弹放大；底部重命名 / 分享 / 删除改为三张等宽圆角操作卡片。
- **对话框**：重命名与删除确认改用自绘动画弹层（`RecorderDialogCard`）：遮罩渐隐渐显、卡片 88%→100% 弹簧缩放入场、退出时先缩小淡出再回调关闭，自动适配输入法弹起（`imePadding`）；重命名标题左对齐、内联错误提示带展开 / 收起动画；删除确认改为居中布局（56dp 圆形 `errorContainer` 图标 + 标题 + 说明 + 取消 / 删除胶囊按钮）。
- **导航与转场**：底部悬浮胶囊导航页签切换增加方向性滑动 + 淡入淡出转场，图标带弹簧缩放与按压回弹，切换时触发轻触感；播放页以向上滑入 + 淡出转场覆盖；Snackbar 提示条为 20dp 圆角 `inverseSurface` 配色，随显隐上下平滑移动。
- **动效与触感**：新增 `RecorderMotion.kt`（`RecorderMotion` 常量、`pressScale` 按压回弹修饰符、`rememberPulsePhase` 呼吸相位、`RecorderHaptics` 轻触 / 确认反馈）；主按钮、卡片、页签、倍速胶囊均有按压缩放；录音开始 / 暂停 / 继续 / 结束、播放 / 暂停、倍速与列表点击均带触感反馈。
- **字符串**：新增 9 条无障碍 / 按钮文案（返回、纯本地、更多操作、清除搜索、播放 / 暂停 / 重播、切换倍速），全部中文。
- **验证**：2026-12-28 在 Android 16（API 36）模拟器（`emulator-5554`）浅色与深色下截图检查了：无权限引导、空闲、录音中、暂停、停止后回到空闲、文件列表、播放中 / 播放完成 / 倍速切换后高亮、重命名弹层（含输入法弹起）。同机多会话争用期间未完成截图检查的项目见 `README.md` 已知限制。
- **版本**：`VERSION_NAME` 升至 `0.2.0`，`VERSION_CODE` 升至 `2`。

## 0.1.0 — MVP 全中文录音机

### Added

- Android 原生单模块工程骨架：Kotlin 2.4.21 + Jetpack Compose + Material 3，AGP 9.4.1 / Gradle 9.8.2，包名 `com.zenkit.recorder`；接入共享库 `zenkit-common`。
- 纯 Kotlin 领域层 `domain/recording`：`RecordingNaming`（默认命名 `录音_yyyyMMdd_HHmmss`、去重、重命名校验）、`RecordingClock`（单调时钟 + 暂停 / 继续）、`Waveform`（振幅归一化、64 格滑动窗口）、`RecordingFormatter`（时长 / 文件大小 / 中文日期）、`RecordingQuery`（时间倒序 + 关键词搜索）、`PlaybackSpeed` / `PlaybackMath`（0.5×–2.0× 倍速、进度与位置换算）。
- 数据层：`FileRecordingStore`（文件型 `RecordingRepository`，写入 `.m4a.part` 临时文件后转正）、`AndroidMediaRecorderEngine`（MediaRecorder，AAC / MP4 / 44.1kHz / 128kbps）、`AndroidAudioPlayer`（MediaPlayer + 倍速）、`AndroidDurationProbe`（MediaMetadataRetriever）。
- 录音页：`RECORD_AUDIO`（Android 13+ 含 `POST_NOTIFICATIONS`）运行时权限申请与永久拒绝后的系统设置引导；大号计时、暂停 / 继续、实时振幅波形、异常提示（启动失败 / 保存失败 / 录音过短）。
- 前台服务 `RecordingService`：`foregroundServiceType="microphone"`，常驻通知显示录音状态与时长，通知栏「暂停 / 继续」「结束并保存」快捷操作，点击通知返回录音页；`PARTIAL_WAKE_LOCK` 保证熄屏继续录制。
- 文件列表：名称、时长、大小、日期（今天 / 昨天 / M月d日 / 带年份）、搜索、空库 / 无结果中文空状态、重命名对话框（内联中文错误）、删除二次确认、FileProvider 分享。
- 播放页：进度条拖动、播放 / 暂停 / 重播、循环倍速、重命名 / 分享 / 删除。
- 浅色 / 深色主题（红色主色 `#E5484D`）、悬浮胶囊底部导航、Canvas 手绘图标（不引入 material-icons-extended）。
- 单元测试：领域层、`FileRecordingStore`、`RecordingsViewModel`、`PlayerViewModel` 共 93 项，全部通过。
- 验证：2026-12-28 在 Android 16（API 36）模拟器（`emulator-5554`）完成一轮核心链路验收（权限引导、录音 / 暂停 / 继续 / 结束保存、退后台与熄屏后台继续录制、通知状态更新、列表、播放 / 倍速、重命名、分享面板、删除与空状态、通知点击回到录音页），未发现崩溃。
- 中文文档：`README.md`、`docs/EXECUTION_PLAN.md`、`docs/DECISION.md`、`CHANGELOG.md`。

### Changed

- 接入 ZenKit v1 统一应用图标（key = `recorder`）：Adaptive Icon 前景 / 背景层（`mipmap-xxxhdpi/ic_launcher_foreground.png`、`ic_launcher_background.png`）+ `mipmap-anydpi-v26/ic_launcher.xml` / `ic_launcher_round.xml`，完整图标作为 mdpi–xxxhdpi 传统 `ic_launcher.png` 兜底；移除占位矢量前景与占位背景色，`AndroidManifest` 的 `android:icon` / `android:roundIcon` 指向 adaptive icon。
- `compileSdk` 采用 AGP 9 的 `compileSdk { version = release(37) { minorApiLevel = 0 } }`（`androidx.core:core-ktx` 1.19.1 的最低要求），`targetSdk` 保持 36。
