# ZenKit Recorder 技术决策

状态：2026-12-28 定稿

## 决策

ZenKit Recorder 采用 Android-only 原生路线：

```text
Kotlin + Jetpack Compose + Material 3 + AndroidX + Gradle
```

不采用 WebView / Flutter / React Native 作为运行时主线；不引入任何联网能力。

## 原因

录音机是系统级工具，核心能力都依赖 Android 原生组件：

- `MediaRecorder` / `MediaPlayer` 音频采集与播放、`PlaybackParams` 倍速
- 前台服务（`foregroundServiceType="microphone"`）与常驻通知，保证熄屏 / 后台录音
- 运行时权限（麦克风、通知）与系统设置跳转
- 应用专属存储与 `FileProvider` 分享
- 深色模式、原生返回手势

这些能力在 Android 原生中是一等公民，同时纯 Kotlin 领域层可以在 JVM 上快速单测。

## 产品边界

- 全简体中文界面，纯本地运行：**不声明 `INTERNET` 权限**。
- 不做账号、云同步、AI / 转写、通话录音、广告、统计。
- 首版 MVP 范围：录音（暂停 / 继续 / 实时波形 / 前台服务）、列表（搜索 / 重命名 / 删除 / 分享）、播放（进度 / 倍速）。

## 技术选型

- **录音格式**：M4A（MPEG_4 容器 + AAC 编码，44.1kHz，128kbps），与 ColorOS 系统录音机一致，体积小、兼容性好。
- **录音持久化**：先写 `<文件名>.m4a.part`，结束后校验再改名为 `.m4a`，避免中断产生半截文件进入列表；空文件 / 过短文件直接删除。
- **计时**：单调时钟 `SystemClock.elapsedRealtime()`，暂停期间不计时；不使用墙上时钟。
- **状态同步**：前台服务与界面同进程，使用 `RecorderController` 单例 `StateFlow` 桥接；通知栏操作通过 `PendingIntent` 发 Intent 给服务。
- **存储**：应用专属外部目录 `getExternalFilesDir(DIRECTORY_MUSIC)/recordings`（无需存储权限，卸载即清理），不可用时回退内部目录；FileProvider 仅暴露这两个目录。
- **导航**：单 Activity + Compose 状态导航（2 个页签 + 播放页覆盖层），不引入 `navigation-compose`。
- **图标**：列表 / 按钮图标使用 Canvas 手绘，不引入 `material-icons-extended`；应用图标使用 ZenKit v1 统一图标资产（key = `recorder`）。

## 仓库形态

- `h1s97x/recorder`：本仓库，单模块 Android App（`app/` + 纯 Kotlin `domain/`）
- `h1s97x/zenkit-common`：共享 Android 库（本仓库不修改）
- 同系列兄弟仓：`weather`、`calendar`、`clock`、`calculator`、`notes`

```text
App name: ZenKit 录音机（ZenKit Recorder）
Package:  com.zenkit.recorder
Theme:    自建浅色 / 深色主题，红色主色 #E5484D（对齐 ZenKit 卡片式风格）
```
