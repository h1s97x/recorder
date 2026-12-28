# ZenKit Recorder 执行计划

## P0 — Repository scaffold

- [x] 明确 Android 原生技术路线（见 `docs/DECISION.md`）
- [x] 建立单模块 Android app 骨架（`app/` + 纯 Kotlin `domain/`）
- [x] 对齐兄弟仓工程结构与版本目录（`gradle/libs.versions.toml`、`settings.gradle.kts`）
- [x] 增加中文 README、决策与执行计划文档
- [x] 配置 CNB 空仓库为 `origin`（分支 `main`，先不 push）

## P1 — Core domain

- [x] `domain/recording`：命名规则与校验（默认名、非法字符、长度、重名、去重）
- [x] `domain/recording`：单调时钟计时状态机（开始 / 暂停 / 继续 / 结束）
- [x] `domain/recording`：波形归一化与滑动窗口
- [x] `domain/recording`：时长 / 大小 / 中文日期格式化
- [x] `domain/recording`：排序与搜索、倍速与进度换算
- [x] 纯 Kotlin 单元测试

## P2 — Design system & shell

- [x] 接入 `zenkit-common`（共享库依赖 + `-PzenkitCommonPath` 本地源码）
- [x] 自建浅色 / 深色主题与卡片、按钮、悬浮胶囊导航
- [x] Canvas 手绘图标（不引入 material-icons-extended）
- [x] 单 Activity + Compose 壳（2 个页签 + 播放页覆盖层，不引入 navigation-compose）
- [x] 占位 Launcher 图标 → 接入 ZenKit v1 统一图标（key = `recorder`）

## P3 — Features

- [x] 录音页：计时、暂停 / 继续、实时波形、状态提示
- [x] 录音引擎：`MediaRecorder`（M4A / AAC，44.1kHz，128kbps）
- [x] 文件型仓库：`.part` 临时文件 → `.m4a` 转正、空文件过滤、重命名、删除
- [x] 文件列表：名称 / 时长 / 大小 / 日期、搜索、空状态与无结果状态
- [x] 重命名（内联校验错误）、删除（二次确认）
- [x] 播放：进度条拖动、播放 / 暂停 / 重播、0.5×–2.0× 倍速
- [x] 分享：`FileProvider` + 系统分享面板

## P4 — Native capabilities

- [x] 运行时权限：`RECORD_AUDIO`、`POST_NOTIFICATIONS`，永久拒绝引导系统设置
- [x] 前台服务 `RecordingService`（`microphone` 类型）+ `PARTIAL_WAKE_LOCK`
- [x] 常驻通知：录音状态、已录时长、暂停 / 继续 / 结束并保存快捷操作
- [x] 通知渠道（低重要性、静音、不角标）
- [x] `FileProvider`（仅暴露应用专属录音目录）
- [ ] 音频焦点与耳机拔出处理
- [ ] 录音文件另存到公共目录 / 批量导出

## P5 — Release

- [x] JVM 单元测试全部通过（93 项：领域层 56、`FileRecordingStore` 13、`RecordingsViewModel` 6、`PlayerViewModel` 18）
- [x] `assembleDebug` 构建成功
- [x] Android 16（API 36）模拟器一轮核心链路验收（权限引导、录音 / 暂停 / 继续 / 结束保存、退后台与熄屏约 4 秒后台继续录制、前台服务与通知、列表、自动播放 / 暂停 / 1.5× 倍速、重命名、分享面板、删除二次确认与空状态、通知点击 Intent 切回录音页）
- [ ] 真机验收：通知栏动作按钮实际点击、熄屏长时录制与 Doze、不同国产 ROM 后台限制
- [ ] 模拟器补验：列表搜索输入、进度条拖动、2.0× 倍速、播放结束重播、深色模式、API < 26 传统图标
- [ ] zh/en i18n
- [ ] 应用商店 / F-Droid 元数据
- [ ] 版本与变更日志自动化
- [ ] 推送到 CNB（等用户确认）
