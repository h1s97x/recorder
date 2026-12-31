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
- [x] 音频焦点与耳机拔出处理（播放暂停 / 自动恢复、录音避让）
- [x] 录音文件另存到公共目录 / 批量导出（SAF `CreateDocument` 单条另存 + `OpenDocumentTree` 批量导出，无需存储权限）

## P5.5 — 视觉与动效升级（0.2.0，不扩功能）

- [x] tonal 色板与页面渐变背景、字体层级、圆角规范（`ui/theme/RecorderTheme.kt`）
- [x] 动效基座：`RecorderMotion`（按压回弹、呼吸相位、触感）、`RecorderControls`（圆形主按钮 + 呼吸光晕）
- [x] 录音页重做：状态胶囊、计时颜色过渡、波形逐格动画、空闲 / 录音 / 暂停三态按钮切换、权限卡片、说明卡片
- [x] 文件列表重做：计数胶囊、聚焦动画搜索框、卡片错峰入场 / 按压回弹 / 位移动画、同心圆环空状态
- [x] 播放页重做：圆形滑块手柄、播放按钮光晕、倍速胶囊滚动 + 回弹 + 高亮、三张操作卡片
- [x] 重命名 / 删除确认改为自绘动画弹层（入场 / 退出 / 输入法适配）
- [x] 页签方向性转场、播放页上滑覆盖、Snackbar 平滑移动
- [x] `:app:testDebugUnitTest`（93 项通过）与 `:app:assembleDebug` 通过
- [x] 模拟器浅色 / 深色截图检查：权限引导、空闲、录音中、暂停、停止、文件列表、播放中 / 完成、倍速高亮、重命名弹层
- [x] 模拟器补截图：重命名校验错误、删除弹层、空库 / 无结果、搜索聚焦与清除、进度条拖动、浅色播放页（2026-12-29 在独立 API 36 AVD 补齐；Snackbar 外观见 P5.6）
- [ ] 触感、按压回弹、入场与转场中间帧（需真机或多帧录屏确认）

## P5.6 — 无障碍、边界状态与收尾打磨（0.2.1，不扩功能）

- [x] 通知 `open_recorder` 同时关闭播放页（`MainActivity` → `RecorderApp` 信号）
- [x] 录音卡片入场只按文件名触发；加载 / 空库 / 无结果 / 列表之间淡入缩放切换
- [x] 搜索框输入法动作「搜索」+ 收起键盘、列表 `imePadding`、清除按钮保留键盘；搜索时计数胶囊「找到 N 条录音」
- [x] 重命名弹层输入法「完成」直接提交
- [x] 计时数字自适应字号（`BoxWithConstraints` + `fontScale`）；播放页可滚动；标题单行省略；列表日期完整次级文字色
- [x] 无障碍：`RecorderIconButton` 触控目标 ≥ 48dp（水波纹裁圆）、页签 `selectable` + 48dp、倍速胶囊 48dp、计时器朗读、波形隐藏、卡片点击语义
- [x] 无障碍补充：`RecorderIconButton` 与 `CircleActionButton` 补充 `contentDescription` 语义（读屏可读按钮名）
- [x] 「加载中 / 空库 / 无结果 / 列表」统一避让输入法（`imePadding` 上移到内容容器）
- [x] `open_recorder` 一次性标记消费后移除，界面重建不再误切回「录音」页
- [x] 新增 `TODO.md` 并同步 `CHANGELOG.md` / 本文件；`README.md` 重写为面向使用者的说明
- [x] `:app:testDebugUnitTest`（93 项通过）与 `:app:assembleDebug` 通过
- [x] 模拟器截图确认 0.2.1 改动（独立 API 36 AVD，2026-12-29）：搜索计数胶囊、键盘避让（含无结果状态）、`open_recorder` 关闭播放页及重建后页签保持、深色抽查、系统字体 1.3× 布局
- [x] 模拟器补截图（0.2.0 遗留）：重命名校验错误、删除弹层、空库 / 无结果、搜索聚焦与清除、进度条拖动、浅色播放页
- [ ] 小屏（720p 及以下）布局复查
- [ ] Snackbar 外观截图（测试 AVD 时钟过快未截到）
- [ ] 触感、按压回弹、入场与转场中间帧（需真机或多帧录屏确认）

## P5.7 — 音频焦点、多语言与商店元数据（[Unreleased]，不扩功能）

- [x] 播放接入音频焦点：申请媒体焦点，永久 / 短暂被抢占时暂停，短暂打断结束后自动恢复，音量压低场景降低音量；播放完成、暂停、关闭或切换录音时释放
- [x] 耳机拔出处理：`AndroidAudioPlayer` 注册 `ACTION_AUDIO_BECOMING_NOISY`，播放中拔出耳机或断开蓝牙自动暂停并释放焦点
- [x] 录音接入音频焦点：`RecordingService` 以瞬时独占方式申请焦点，被其他应用抢占（如来电）时自动暂停避让并更新通知，暂停 / 结束 / 销毁时释放
- [x] zh/en i18n：补齐 `values-en` 全部 81 条文案；默认录音名前缀与日期格式按语言本地化；`locales_config` 支持 Android 13+ 按应用设置语言
- [x] F-Droid / fastlane 商店元数据：`fastlane/metadata/android` 下 zh-CN / en-US 标题、短描述、完整描述与版本变更日志
- [x] `:app:testDebugUnitTest`（101 项通过）与 `:app:assembleDebug` 通过

## P5.8 — 体验补全（[Unreleased]，纯代码功能缺口）

- [x] 倍速记忆：`PlaybackSpeedStore` + `SharedPrefsPlaybackSpeedStore`，`PlayerViewModel` 打开录音时读取、切换倍速时保存；`PlaybackSpeed.fromName` 按枚举名反序列化，未知值回退 1.0×
- [x] 导入外部音频：`AudioImporter` / `AndroidAudioImporter`（SAF `OpenDocument` + `OpenableColumns.DISPLAY_NAME`）→ `RecordingRepository.importAudio`；`FileRecordingStore` 支持多音频扩展名、`.part` 临时文件复制与失败清理、多格式重命名保留扩展名；`RecordingNaming.importTitle` 保留合法源文件名、超长截断、非法 / 缺失回退本地化「导入_时间戳」并去重；`RecordingSharer.mimeTypeFor` 按扩展名给出 MIME；文件页标题栏导入按钮 + 导入中进度指示 + 结果 Snackbar；zh/en 新增 4 条文案
- [x] 另存到公共目录 / 批量导出：`RecordingExporter` / `AndroidRecordingExporter`（SAF `CreateDocument` + `OpenDocumentTree` + `DocumentsContract.createDocument`，IO 线程按原文件名与对应 MIME 写入），文件页卡片菜单「另存到…」+ 列表底部「全部导出到文件夹」；zh/en 新增 5 条文案
- [x] 桌面小组件：`RecorderWidgetProvider`（`AppWidgetProvider`）+ `res/layout/recorder_widget.xml` + `res/drawable/widget_background.xml` + `res/xml/recorder_widget_info.xml`，2×1 圆角卡片「快速录音」，点击带 `open_recorder` 标记打开 `MainActivity` 并切回录音页；浅色 / 深色独立颜色资源；zh/en 新增 3 条文案
- [x] 版本与变更日志自动化：`verifyReleaseMetadata` 挂在 `preBuild`，校验 zh/en 文案键与占位符一致、fastlane zh-CN / en-US 元数据齐全非空、`CHANGELOG.md` 含 `[Unreleased]` 与当前版本小节

## P5.9 — 健壮性与边界（[Unreleased]，纯代码修复）

- [x] `RecordingsViewModel.refresh` / `importFrom` 捕获仓库异常，加载态与导入态（含回调）经 `try/finally` 保证收尾；新增 `recordingByFileName` / `resolveRecording` / `exportAudioByName`
- [x] 文件页单条导出与重命名 / 删除弹层目标改为按文件名 `rememberSaveable`，重建后可恢复
- [x] `RecordingNaming.uniqueTitle` 截断基名保证结果 ≤ 60 字；`RecordingFormatter.formatSize` 1023.95 提前进位、`formatDuration` 极值安全；`Waveform` NaN / 无穷值夹紧
- [x] `FileRecordingStore.delete` / `rename` 拒绝外来文件、`.part` 与路径穿越
- [x] `AndroidAudioPlayer` 播放 / 永久失焦时恢复满音量、`play()` 失败释放焦点；`PlayerViewModel.onFocusResumed` 不重启已完成录音
- [x] `:app:testDebugUnitTest`（149 项通过，新增 28 项）与 `:app:assembleDebug` 通过；`verifyReleaseMetadata` 通过
- [x] `RecordingService.stopAndSave()` 收尾后复位 `finishing`，避免实例被新 `ACTION_START` 复用时跳过 `startForeground()`；空闲态 `ACTION_STOP` 只停止服务不清空一次性事件；`createDraft()` 失败按 `START_FAILED` 收尾并停止前台
- [x] `AndroidRecordingExporter` 单条另存与批量导出写入失败时删除系统已创建的空文档，不留 0 字节残留
- [x] `RecordingsViewModel` / `PlayerViewModel` 的 `rename`、`delete` / `deleteCurrent` 捕获仓库异常并返回失败结果；倍速存储读取失败回退 1.0×、保存失败仍推进当前倍速
- [x] `Dialogs.kt` 重命名 / 删除确认协程异常兜底，提交成功后保持 `busy` 至关闭动画结束防连点；`PlayerScreen` 重命名 / 删除弹层开关改为 `rememberSaveable`
- [x] 第二轮单测：`:app:testDebugUnitTest`（180 项通过，新增 31 项，含新增 `RecorderControllerTest`）与 `:app:assembleDebug` 通过；`verifyReleaseMetadata` 通过
- [x] 协程取消透传：`RecordingsViewModel`（`reloadLibrary` / `resolveRecording` / `rename` / `delete` / `importFrom` / `exportFrom`）、`PlayerViewModel`（`rename` / `deleteCurrent`）、`Dialogs.kt` 重命名 / 删除确认提交重新抛出 `CancellationException`；导入 / 导出取消经 `finally` 复位状态且不回调结果
- [x] 第三轮单测：`:app:testDebugUnitTest`（213 项通过，新增 33 项：存储 / 命名 / 格式化 / 倍速 / 时钟边界，两处 ViewModel 取消透传与加载失败态）与 `:app:assembleDebug` 通过；`verifyReleaseMetadata` 通过
- [x] 播放页弹层状态迁入 `PlayerViewModel`：新增 `PlayerDialog` 枚举与 `PlayerUiState.dialog`，`showRenameDialog()` / `showDeleteDialog()` / `dismissDialog()`；`PlayerScreen` 去掉 `rememberSaveable` 弹层开关，旋转保持而进程重建 / 重开后不残留
- [x] `AndroidRecordingExporter.exportAllTo` 每个文件写入前 `ensureActive()`（显式循环 + 取消重抛）；`AndroidAudioImporter.import` 查询显示名后、复制前补 `ensureActive()`
- [x] 第四轮单测：`:app:testDebugUnitTest`（221 项通过，新增 8 项：播放页弹层状态机与删除 / 重命名结果、仅扩展名导入回退、重命名保留修改时间）与 `:app:assembleDebug` 通过；`verifyReleaseMetadata` 通过
- [x] `FileRecordingStore` 的 `loadAll` / `rename` / `delete` / `importAudio` 改在 `Dispatchers.IO` 上执行，`loadAll` 逐个探测前 `ensureActive()`；避免主线程上的目录扫描、时长探测与文件复制
- [x] 第五轮单测：`:app:testDebugUnitTest`（223 项通过，新增 2 项：时长探测与导入流复制不在调用线程执行）与 `:app:assembleDebug` 通过；`verifyReleaseMetadata` 通过
- [x] 第六轮单测：`:app:testDebugUnitTest`（236 项通过，新增 13 项：`RecordingsViewModel` 导入 / 导出公共入口契约——缺省协作者、导入 / 导出异常回退、`exportAllTo` 仓库回退与复用已加载列表、`exportAudioByName` 按名解析被搜索隐藏或缺失的记录）与 `:app:assembleDebug` 通过；`verifyReleaseMetadata` 通过

## P5.10 — 列表内直接播放与波形回放（[Unreleased]，纯代码功能）

- [x] 列表内直接播放：`RecordingsViewModel` 新增 `InlinePlaybackState`（文件名 / `isPlaying` / `positionMs` / `durationMs` / `completed` / `loadFailed` / `waveform`）、`toggleInlinePlayback` 与 `stopInlinePlayback`，持有独立 `AudioPlayer` 实例并接入 `onCompletion` / `onFocusPaused` / `onFocusResumed`；同条播放 / 暂停 / 续播、播完重播回到 0、切换录音释放旧播放器并重新加载、加载失败可重试、播放被拒保持暂停、100ms 轮询更新进度并夹紧时长；重命名 / 删除 / 刷新后文件消失 / `onCleared` 自动停止释放
- [x] 列表卡片入口：`RecordingsScreen` 录音卡片新增 48dp 圆形播放按钮（播放 / 暂停 / 重播图标与 `content-desc`），播放中在卡片内展开 `InlinePlaybackPanel`（`PlaybackWaveform` + 已播 / 总时长 + 加载失败提示）；点击卡片进入全屏播放页、切后台（`ON_STOP`）、离开页面自动停止；`RecorderApp` 为文件页与播放页分别注入独立 `AndroidAudioPlayer` 实例；zh/en 新增 4 条文案（97 条同步）
- [x] 录制波形持久化：`Waveform` 新增 `downsample` / `encode` / `decode` / `placeholder`；`WaveformSidecar` 以 `.wave.part` 临时文件原子写入 `<音频>.wave`（千分比整数，64 格），`RecordingService` 录制中累计每 80ms 归一化振幅并在停止保存 / 录制中销毁时降采样写入，`FileRecordingStore.rename` / `delete` 同步移动 / 删除 `.wave`；`.wave` 不进入音频库
- [x] 波形回放显示：新增 `WaveformSource` / `FileWaveformSource`（IO 线程读取）与 `ui/PlaybackWaveform`（64 格、已播主色 / 未播次要色高亮、弹簧高度与颜色动画、读屏描述）；`PlayerViewModel` 打开录音先显示 `Waveform.placeholder` 占位、异步加载真实波形替换（无波形 / 异常 / 空结果 / 无来源保留占位，切换录音或关闭后丢弃迟到结果）；`PlayerScreen` 进度条上方与列表 `InlinePlaybackPanel` 接入
- [x] 按要求本轮不做剪辑 / 裁剪
- [x] `:app:testDebugUnitTest`（278 项通过，新增 42 项，0 失败 / 跳过）、`:app:assembleDebug`、`:app:ktlintCheck` 通过；`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 97 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；debug APK 11,533,057 字节
- [ ] 真机 / 模拟器验证：卡片内播放 / 暂停 / 重播 / 切换的实际听感与进度刷新、切后台与进播放页自动停止、焦点被来电抢占与恢复、新录录音的真实波形与导入音频示意波形外观、重命名 / 删除后 `.wave` 同步（见 `TODO.md` 尚未覆盖清单）

## P5.11 — 波形点击 / 拖动定位（[Unreleased]，纯代码功能）

- [x] `PlaybackWaveform` 新增 `onScrub`（按住 / 拖动持续回报目标进度）与 `onSeek`（松手提交最终位置）回调，`pointerInput` + `awaitEachGesture` / `awaitFirstDown` / `drag` 处理点击与拖动（水平拖动消费事件），`rememberUpdatedState` 避免过期回调；未传 `onSeek` 时保持纯展示、不拦截手势
- [x] `PlaybackMath.progressForX(x, width)`：触点横坐标映射为 0–1 进度，负值 / 越界 / 零宽 / 负宽 / NaN 夹紧到安全值
- [x] 全屏播放页：波形接入 `dragProgress` 预览，拖动时已播高亮与时间文字实时显示目标位置并强调为主色，松手后 `PlayerViewModel.seekTo` 并从该位置继续（播放中不中断、暂停保持暂停、完成后拖动清除完成态），时长 ≤ 0 时禁用交互
- [x] 列表卡片：`InlinePlaybackPanel` 波形接入 `RecordingsViewModel.seekInlinePlayback`（位置夹紧、保持播放 / 暂停状态并清除完成态；无活动会话 / 加载失败 / 未配置播放器时忽略），拖动时卡片时间显示目标位置；列表内波形高度 28 → 36dp 方便触控
- [x] `:app:testDebugUnitTest`（285 项通过，新增 7 项，0 失败 / 跳过）、`:app:assembleDebug`、`:app:ktlintCheck` 通过；`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 97 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；debug APK 11,533,057 字节
- [ ] 真机 / 模拟器验证：点击与拖动波形的手势与触控手感、拖动时目标时间与高亮、松手后继续播放与定位听感、与列表纵向滚动的手势冲突（见 `TODO.md` 尚未覆盖清单）

## P5.12 — 录制可靠性、标记裁剪与剩余存储（[Unreleased]，0.0.2）

- [x] 音频焦点丢失自动暂停提示：`RecorderUiState.pausedByFocusLoss`，焦点丢失自动暂停时录音页提示与通知副标题说明原因；焦点恢复后仍需用户手动点「继续」，手动继续 / 重新开始 / 结束保存时清除标记
- [x] 进程中断保留临时录音：服务被销毁不再直接提交半截文件，保留 `.m4a.part` 与 `.wave`；`RecordingRepository` 新增 `pendingDrafts` / `recoverDraft` / `discardDraft`，启动扫描后弹出恢复 / 清理弹层，结果经提示条反馈，恢复失败保留临时文件；新录音选名避开草稿标题
- [x] 录制中标记（书签）：`RecordingMarkers` + `MarkerSidecar`（`.marks` CSV 毫秒）；`RecordingService` 支持 `ACTION_MARK` 并随保存 / 草稿写入；播放页波形标记刻度与可横向滚动胶囊、点击跳转；重命名 / 删除 / 草稿恢复与清理同步处理 `.marks`
- [x] 按选区裁剪另存：`TrimMath` + `AndroidAudioTrimmer`（`MediaExtractor` + `MediaMuxer`，仅 M4A）+ `FileRecordingStore.trim`（`.part` 写入「原名 (剪辑)」新文件，保留原文件，波形切片、标记平移去重）；播放页裁剪弹层（`RangeSlider` 选区、波形高亮、开始 / 结束 / 保留时长、错误提示）
- [x] 剩余存储提示：`StorageAdvisory` + `AppContainer.usableStorageBytes()`（`StatFs`），录音页说明卡片显示「可用存储」，空闲与保存后刷新，低于 500 MB 醒目提示
- [x] 草稿标题占用修复与 `Waveform.sliceRange` 结束下标 `ceil` 取整
- [x] `:app:testDebugUnitTest`（355 项通过，新增 70 项，0 失败 / 跳过）、`:app:assembleDebug`、`:app:ktlintCheck` 通过（版本号 0.0.1 → 0.0.2，单独原子提交）
- [ ] 真机 / 模拟器验证：焦点丢失自动暂停提示、未完成录音恢复 / 清理弹层、录制中标记与播放页跳转、裁剪选区与输出文件、剩余存储提示与低空间警示（见 `TODO.md` 尚未覆盖清单与 `docs/MANUAL_ACCEPTANCE.md` 第 13–17 节）
- [x] 本轮 P1 余项在第十轮完成：设置页（录音质量 / 单条时长上限）、播放页波形横向滚动（见 P5.13）

## P5.13 — 设置页、播放页波形横向滚动与列表多选（[Unreleased]，0.0.3）

- [x] 设置页：`RecordingQuality`（STANDARD 128kbps / HIGH 192kbps）与 `RecordingDurationLimit`（UNLIMITED / 5 / 10 / 30 / 60 分钟）领域模型，`RecordingSettingsStore` + `SharedPrefsRecordingSettingsStore` 持久化，`SettingsViewModel` 立即保存；`SettingsScreen` 两组单选胶囊与「关于」卡片（版本号、本地存储说明）；底部页签新增「设置」与 `RecorderIcon.SETTINGS`；`AndroidMediaRecorderEngine` 支持传入码率，`RecordingService` 读取设置并在录制达到时长上限时自动结束并保存
- [x] 播放页波形横向滚动：`PlaybackMath.scrollOffsetForProgress(progress, contentWidth, viewportWidth)` 计算居中滚动位置并夹紧边界 / 非法几何返回 0；`ScrollingPlaybackWaveform`（64 格 × 11dp 内容、横向滚动、自动跟随当前进度、点击跳转、标记刻度随内容滚动、未传 `onSeek` 时只读）；`PlayerScreen` 接入并替换原整段波形；列表卡片内嵌 `PlaybackWaveform` 保持整段展示与点击 / 拖动定位
- [x] 列表多选与批量删除：`LibrarySelectionState` 与 `startSelection` / `toggleSelection` / `toggleSelectAll` / `exitSelection` / `deleteSelected`（逐条容错、返回删除数、刷新后剔除失效选择、重命名 / 删除同步清理）；标题栏多选操作栏（退出、已选数量、全选 / 取消全选、删除）与普通模式「选择」入口，卡片 `combinedClickable` 长按进入多选、选择圆圈与高亮边框、多选时隐藏播放按钮 / 更多菜单 / 全部导出；`DeleteSelectedDialog` 二次确认并提示删除条数
- [x] 单测补齐 23 项（355 → 378）：设置模型与持久化回退、设置 ViewModel、滚动位置计算、多选与批量删除行为
- [ ] 真机 / 模拟器验证：设置页交互与持久化、高音质与时长上限自动保存、波形滚动 / 自动跟随 / 点击跳转手感、多选与批量删除界面流程（见 `TODO.md` 尚未覆盖清单与 `docs/MANUAL_ACCEPTANCE.md` 第 18–20 节）

## P5.14 — 录音格式与采样率、WAV 无损录制与裁剪（[Unreleased]，0.0.4）

- [x] 录音格式与采样率设置：`RecordingFormat`（M4A / WAV）与 `RecordingSampleRate`（44.1 / 48 kHz）枚举，`RecordingSettings` 增加 `format` / `sampleRate` 并在 `SharedPrefsRecordingSettingsStore` 持久化；`SettingsViewModel` 新增 `setFormat` / `setSampleRate`，设置页新增两组单选胶囊与「仅对 M4A 生效」质量提示
- [x] WAV 无损录制：`WavAudioRecorderEngine`（`AudioRecord` MIC 单声道 16-bit PCM，占位头 + 停止时回填数据长度，暂停 / 继续，峰值振幅）与 `WavFormat`（44 字节标准头、RIFF 块扫描解析、时长计算）；`RecordingRepository.createDraft(timestampMillis, extension)` 按格式预留草稿（`.m4a.part` / `.wav.part`）；`RecordingService` 按格式创建引擎并按采样率录音；`AndroidMediaRecorderEngine` 支持传入采样率；`AndroidDurationProbe` 优先读取 WAV 头时长
- [x] WAV 裁剪：`WavFormat.slice`（按采样帧对齐、钳制 data 块范围、重写标准头并流式拷贝数据，保留声道 / 采样率 / 位深）；`RecordingNaming.TRIMMABLE_EXTENSIONS` / `isTrimmable`；`AndroidAudioTrimmer` 按扩展名分派 WAV / M4A；`FileRecordingStore.trim` 接受 `.m4a` / `.wav` 并让输出沿用源扩展名
- [x] 单测补齐 18 项（378 → 396）：设置模型与持久化、设置 ViewModel、WAV 头与解析（额外块 / 奇数对齐 / 流式长度 / 非法文件）、WAV 切片（头与区间 / 立体声帧对齐与钳制 / 非法输入）、按扩展名创建草稿、WAV 裁剪端到端
- [ ] 真机 / 模拟器验证：设置页格式与采样率持久化、WAV 录音与播放、48 kHz M4A 录音、WAV 裁剪输出与不支持格式提示（见 `TODO.md` 尚未覆盖清单与 `docs/MANUAL_ACCEPTANCE.md` 第 21–22 节）

## P5.15 — 列表排序、收藏筛选与最近删除（[Unreleased]，0.0.5）

- [x] 录音列表排序：`RecordingSort`（NEWEST / OLDEST / TITLE / DURATION / SIZE）与 `RecordingSortStore` / `SharedPrefsRecordingSortStore` 持久化；`RecordingQuery.sort` 按所选顺序排列（时长 / 大小从大到小，名称不区分大小写，并列时按创建时间），搜索、收藏筛选与全选共用同一结果；工具栏排序胶囊 + 下拉菜单（当前项打勾）与 `RecorderIcon.SORT`
- [x] 收藏星标与筛选：`FavoriteStore` / `SharedPrefsFavoriteStore` 按文件名保存收藏集合；卡片更多菜单「收藏 / 取消收藏」、已收藏标题前星标；工具栏「全部 / 收藏」筛选胶囊（`LibraryFilter`），可与搜索、排序叠加，收藏空状态引导，全选遵循当前筛选；重命名自动跟随、删除自动清理、刷新剔除失效文件、存储异常降级为空
- [x] 最近删除（回收站）：`TrashedRecording` 与 `RecordingRepository` 新增 `loadTrash` / `restoreFromTrash` / `deleteFromTrash` / `emptyTrash` / `purgeTrash` 默认实现（保留 30 天）；`FileRecordingStore` 删除改为软删除到 `.trash` 子目录（音频与 `.wave` / `.marks` 伴随文件一起移动，`.deleted` 元信息记录原创建时间与原文件名）；恢复优先还原原文件名与创建时间、重名加后缀；`reloadTrash` 时调 `purgeTrash` 清理超期条目；工具栏「最近删除 (N)」入口与 `TrashDialog` 弹层（删除时间 / 时长 / 大小、恢复、彻底删除、清空全部，内联二次确认）
- [x] 单测补齐 36 项（396 → 432）：排序（`RecordingQueryTest` 5 + `RecordingsViewModelTest` 4）、收藏（`RecordingsViewModelTest` 8）、回收站（`FileRecordingStoreTest` 11 + `RecordingsViewModelTest` 8）
- [ ] 真机 / 模拟器验证：排序切换与持久化、收藏与筛选联动、最近删除弹层恢复 / 彻底删除 / 清空与 30 天清理（见 `TODO.md` 尚未覆盖清单与 `docs/MANUAL_ACCEPTANCE.md` 第 23–25 节）

## P5.16 — CI 与覆盖率铺设（[Unreleased]，0.0.6）

- [x] CNB 流水线：`main.push` 的 `build-and-test` 增加 `:app:koverXmlReportDebug` 与 `:app:koverVerifyDebug`；新增 `main.pull_request` 的 `pull-request-check`（`ci/android.Dockerfile` + 同样五项任务），不引用密钥、不同步 GitHub；`sync-to-github` 只在 `main.push` 执行；移除两项脚手架校验作业
- [x] Kover 门槛：measured 行覆盖率 21.41%（1239 / 5787），`app/build.gradle.kts` 配置 `minBound(17)`（留约 4.4 个百分点余量）；插件 0.9.11 已在 `libs.versions.toml` 声明并在根 `build.gradle.kts` `apply false`、`app/build.gradle.kts` 应用
- [x] 文档：README 新增「CI 与覆盖率」章节；`docs/ENGINEERING.md` 更新至 2027-01-01（CI 作业、19 个测试类 432 项单测、Kover 指标表、各包行覆盖率与未覆盖说明）
- [ ] CNB 服务端实跑：下一次 push 与 PR 在 Docker 镜像内验证 Kover 报告与门槛生效（本地只执行了相同的 Gradle 命令）

## P5 — Release

- [x] JVM 单元测试全部通过（93 项：领域层 56、`FileRecordingStore` 13、`RecordingsViewModel` 6、`PlayerViewModel` 18）
- [x] `assembleDebug` 构建成功
- [x] Android 16（API 36）模拟器一轮核心链路验收（权限引导、录音 / 暂停 / 继续 / 结束保存、退后台与熄屏约 4 秒后台继续录制、前台服务与通知、列表、自动播放 / 暂停 / 1.5× 倍速、重命名、分享面板、删除二次确认与空状态、通知点击 Intent 切回录音页）
- [ ] 真机验收：通知栏动作按钮实际点击、熄屏长时录制与 Doze、不同国产 ROM 后台限制
- [ ] 模拟器补验：列表搜索输入、进度条拖动、2.0× 倍速、播放结束重播、深色模式、API < 26 传统图标
- [x] zh/en i18n（界面文案、日期格式、默认录音名前缀；`values-en` + 按应用语言设置）
- [x] 应用商店 / F-Droid 元数据（`fastlane/metadata/android`，zh-CN / en-US）
- [x] 版本与变更日志自动化（构建前 `verifyReleaseMetadata` 任务）
- [x] 推送到 CNB（2026-12-30 起每轮改动验证后以 HTTPS 推送到 `origin main`，不重写历史、不强推）
