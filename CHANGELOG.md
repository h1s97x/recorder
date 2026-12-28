# Changelog

All notable changes to ZenKit Recorder will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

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
