# Changelog

All notable changes to Recorder will be documented in this file.

The format is based on Keep a Changelog.

## [Unreleased]

## [0.0.6] - 2027-01-01

### 变更

- 版本号 `0.0.5` → `0.0.6`（`VERSION_CODE=6`），新增 `fastlane/metadata/android/zh-CN/changelogs/6.txt` 与 `en-US/changelogs/6.txt`，同步更新 `README.md` 与 `TODO.md`。
- 本版本汇总工程化与 CI 铺设：CNB 推送与 PR 流水线均运行 Kover 覆盖率报告与门槛校验、新增 17% 行覆盖率门槛、同步 `README.md` / `docs/ENGINEERING.md`；不改变业务功能，不新增运行时依赖。
- 验证：2027-01-01 构建校验通过——`:app:testDebugUnitTest` 432 项通过（本轮未新增单测，0 失败 / 跳过）、`:app:assembleDebug` 成功（debug APK 11,290,170 字节）、`:app:ktlintCheck` 通过、`:app:koverXmlReportDebug` 生成报告（行 21.41%，1239 / 5787）、`:app:koverVerifyDebug` 通过 17% 行覆盖率门槛，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.6 (6), 187 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；按要求未启动模拟器 / 真机，CNB 服务端流水线未触发（待下一次推送与 PR 时验证）。

### Added

- **CI 流水线与覆盖率门禁**：`.cnb.yml` 的 `main.pull_request` 由脚手架校验替换为 `pull-request-check`，使用 `ci/android.Dockerfile` 运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`，不引用密钥、不同步 GitHub；`main.push` 的 `build-and-test` 同步补齐 Kover 报告与门槛校验，`sync-to-github` 仍只在 `main.push` 执行；两项脚手架校验作业移除。
- **Kover 行覆盖率门槛**：`app/build.gradle.kts` 为 debug 变体配置验证规则，行覆盖率不得低于 17%（当前基线 21.41%，1239 / 5787 行），低于门槛时 `koverVerifyDebug` 失败。

## [0.0.5] - 2026-12-31

### 变更

- 版本号 `0.0.4` → `0.0.5`（`VERSION_CODE=5`），新增 `fastlane/metadata/android/zh-CN/changelogs/5.txt` 与 `en-US/changelogs/5.txt`，同步更新 `README.md` 与 `TODO.md`。
- 本版本汇总竞品对标第四轮：录音列表排序、收藏星标与「全部 / 收藏」筛选、「最近删除」回收站三项改动。
- 验证：2026-12-31 构建校验通过——`:app:testDebugUnitTest` 432 项通过（新增 36 项，0 失败 / 跳过）、`:app:assembleDebug` 成功（debug APK 11,290,166 字节）、`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.5 (5), 187 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；按要求本轮未启动模拟器 / 真机，运行期验收项见 `TODO.md` 与 `docs/MANUAL_ACCEPTANCE.md` 第 23–25 节。

### Added

- **录音列表排序**：文件页工具栏新增「排序方式」胶囊与下拉菜单，可在最新优先（默认）、最早优先、按名称、按时长（长到短）与按大小（大到小）之间切换，当前项打勾；选择由 `SharedPrefsRecordingSortStore` 持久化，重启后保持。搜索、收藏筛选、排序与全选共用同一排序结果。
- **收藏星标与「全部 / 收藏」筛选**：录音卡片「更多」菜单新增「收藏 / 取消收藏」，已收藏的录音标题前显示星标；工具栏新增「全部 / 收藏」两枚筛选胶囊，可与搜索和排序叠加，收藏列表为空时显示对应引导文案；收藏按文件名保存在 `SharedPrefsFavoriteStore`，重命名自动跟随、删除自动清理、刷新时剔除已不存在的文件，读取失败时退化为空集合不影响列表加载。
- **「最近删除」回收站**：删除录音（单条或批量）改为软删除，音频与 `.wave` / `.marks` 伴随文件移入录音目录下的 `.trash` 子目录，并写入 `.deleted` 元信息记录原创建时间与原文件名；工具栏在回收站有内容时显示「最近删除 (N)」入口，弹层列出删除时间、时长与大小，支持「恢复」「彻底删除」「清空全部」（内联二次确认）；恢复时优先还原原文件名和创建时间，重名自动加后缀，删除失败或异常时保留条目；超过 30 天的条目在刷新列表、删除、恢复、清空时自动清理（`RecordingRepository.TRASH_RETENTION_MILLIS`）。

## [0.0.4] - 2026-12-31

### 变更

- 版本号 `0.0.3` → `0.0.4`（`VERSION_CODE=4`），新增 `fastlane/metadata/android/zh-CN/changelogs/4.txt` 与 `en-US/changelogs/4.txt`，同步更新 `README.md` 与 `TODO.md`。
- 本版本汇总竞品对标第三轮：录音格式（M4A / WAV 无损）与采样率（44.1 / 48 kHz）设置、WAV 无损录制、WAV 裁剪三项改动。
- 验证：2026-12-31 构建校验通过——`:app:testDebugUnitTest` 396 项通过（新增 18 项，0 失败 / 跳过）、`:app:assembleDebug` 成功（debug APK 11,210,502 字节）、`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.4 (4), 157 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；按要求本轮未启动模拟器 / 真机，运行期验收项见 `TODO.md` 与 `docs/MANUAL_ACCEPTANCE.md` 第 21–22 节。

### Added

- **录音格式选择（M4A / WAV 无损）**：设置页新增「录音格式」选项，默认 M4A（AAC），可选 WAV 无损 PCM；`RecordingFormat` 与 `SharedPrefsRecordingSettingsStore` 持久化，切换后立即生效于之后新录制的录音；「录音质量」提示同步说明仅对 M4A 生效。
- **采样率选择（44.1 / 48 kHz）**：设置页新增「采样率」选项（`RecordingSampleRate`）；M4A 通过 `MediaRecorder.setAudioSamplingRate` 生效，WAV 按所选采样率采集，已有录音不变。
- **WAV 无损录制**：新增 `WavAudioRecorderEngine`（`AudioRecord` 16-bit 单声道 PCM，先写占位头、停止时回填数据长度，支持暂停 / 继续与峰值振幅）与纯 Kotlin `WavFormat`（生成标准 44 字节 RIFF 头、扫描 RIFF 块解析、计算时长）；`RecordingService` 按所选格式创建引擎并以 `.wav.part` 预留草稿，`AndroidDurationProbe` 优先从 WAV 头读取时长。
- **WAV 裁剪**：`WavFormat.slice` 按采样帧对齐选区、钳制到数据块范围并重写标准头（不重新编码，保留声道 / 采样率 / 位深）；`AndroidAudioTrimmer` 按扩展名分派 WAV 切片或 M4A 裁剪，`FileRecordingStore.trim` 对 `.m4a` 与 `.wav`（不区分大小写）生效并让输出沿用源扩展名；导入的 MP3、FLAC 等格式仍提示不支持。

## [0.0.3] - 2026-12-31

### 变更

- 版本号 `0.0.2` → `0.0.3`（`VERSION_CODE=3`），新增 `fastlane/metadata/android/zh-CN/changelogs/3.txt` 与 `en-US/changelogs/3.txt`，同步更新 `README.md` 与 `TODO.md`。
- 本版本汇总竞品对标第二轮：设置页（录音质量 / 单条时长上限）、播放页波形横向滚动、录音列表多选与批量删除三项改动。
- 验证：2026-12-31 构建校验通过——`:app:testDebugUnitTest` 378 项通过（新增 23 项，0 失败 / 跳过）、`:app:assembleDebug` 成功（debug APK 11,206,782 字节）、`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.3 (3), 149 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；按要求本轮未启动模拟器 / 真机，运行期验收项见 `TODO.md` 与 `docs/MANUAL_ACCEPTANCE.md` 第 18–20 节。

### Added

- **设置页**：底部导航新增「设置」页签，可分别为之后新录制的录音选择录音质量（标准 128 kbps / 高音质 192 kbps）与单条时长上限（不限、5 / 10 / 30 / 60 分钟）。选择立即保存到应用私有 SharedPreferences，重启后保持；录音服务启动时读取设置，按所选码率创建录音引擎，录制时长达到上限时自动结束并保存（与手动点「结束并保存」一致）。「关于」卡片显示应用版本号与本地存储、不联网说明。
- **播放页波形横向滚动**：全屏播放页的波形改为宽于屏幕的横向滚动视图（64 格横向排列），播放时自动滚动使当前进度保持在视口中间（手动滑动后暂停跟随，松开恢复），支持点击波形任意位置跳到对应时间，标记刻度随波形一起滚动；列表卡片内嵌波形保持整段展示与点击 / 拖动定位不变。`PlaybackMath.scrollOffsetForProgress` 负责计算居中滚动位置并夹紧边界。
- **录音列表多选与批量删除**：文件页标题栏新增「选择」入口，长按任意卡片也可进入多选模式并预选该条；顶部显示已选数量、全选 / 取消全选（遵循当前搜索过滤结果）与删除按钮，卡片以高亮边框和选择圆圈表示选中状态。批量删除前弹出确认弹层显示条数，完成后提示删除条数，单条失败不影响其余录音；进入多选自动停止列表内播放，刷新 / 重命名 / 删除后自动剔除失效选择。

## [0.0.2] - 2026-12-30

### 变更

- 版本号 `0.0.1` → `0.0.2`（`VERSION_CODE=2`），新增 `fastlane/metadata/android/zh-CN/changelogs/2.txt` 与 `en-US/changelogs/2.txt`，同步更新 `README.md` 与 `TODO.md`。
- 本版本汇总录制可靠性（焦点丢失提示、未完成录音恢复 / 清理）、标记与按选区裁剪、录音页剩余存储提示三项改动。
- 验证：2026-12-30 构建校验通过——`:app:testDebugUnitTest` 355 项通过（新增 70 项，0 失败 / 跳过）、`:app:assembleDebug` 成功（debug APK 11,129,674 字节）、`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.2 (2), 124 zh/en strings in sync`；按要求本轮未启动模拟器 / 真机，运行期验收项见 `TODO.md` 与 `docs/MANUAL_ACCEPTANCE.md` 第 13–17 节。

### Added

- **播放音频焦点与耳机拔出**：`AndroidAudioPlayer` 改为需要 `Context`，播放时申请媒体音频焦点（`USAGE_MEDIA` / `CONTENT_TYPE_SPEECH`）；焦点被其他应用永久抢占或短暂打断时自动暂停并同步界面状态，短暂打断结束后自动恢复播放；另一应用压低音量（duck）时降低本应用音量；播放完成、暂停、关闭或切换录音时释放焦点。注册 `ACTION_AUDIO_BECOMING_NOISY`，播放中拔出耳机或断开蓝牙自动暂停。被拒焦点时 `play()` 返回 `false`，界面保持暂停态。
- **录音音频焦点避让**：`RecordingService` 开始 / 继续录音时以瞬时独占方式申请焦点，被其他应用（如来电）抢占时自动暂停录音并更新通知；暂停、结束、销毁时释放焦点。
- **英文界面（zh/en）**：新增 `values-en/strings.xml`，覆盖全部 81 条文案；默认录音名前缀（`Recording_yyyyMMdd_HHmmss`）与日期格式（`Today 16:30` / `Yesterday` / `Dec 27 16:30` / `Dec 27, 2025 16:30`）按系统语言本地化；新增 `res/xml/locales_config.xml` 并接入 `android:localeConfig`，Android 13+ 可在系统设置中单独为本应用选择语言。中文界面与默认命名保持不变。
- **商店元数据**：新增 `fastlane/metadata/android/zh-CN` 与 `en-US` 的标题、短描述、完整描述及版本变更日志（`changelogs/1.txt`），供 F-Droid 等商店读取；同步更新 `README.md`、`TODO.md`、`docs/EXECUTION_PLAN.md` 的已知限制与完成状态。
- **倍速记忆**：播放页记住上次选择的倍速（`SharedPrefsPlaybackSpeedStore` 持久化），下次打开任意录音自动沿用并应用到播放器，不再每次重置为 1.0×。
- **另存与批量导出**：录音卡片菜单新增「另存到…」，通过系统保存文件界面（SAF `CreateDocument`）把单条录音副本保存到用户选择的位置；文件列表底部新增「全部导出到文件夹」，通过系统选择文件夹界面（SAF `OpenDocumentTree`）把全部录音导出到所选文件夹，完成后提示导出条数。`AndroidRecordingExporter` 在 IO 线程按原文件名与对应 MIME 写入，全部流程不需要存储权限。
- **版本与商店元数据自动校验**：新增 Gradle 任务 `verifyReleaseMetadata` 并挂在 `preBuild` 上，每次构建前检查 `values/strings.xml` 与 `values-en/strings.xml` 的文案键双向一致且格式占位符相同，fastlane 元数据（zh-CN / en-US 的标题、短描述、完整描述与 `changelogs/<VERSION_CODE>.txt`）齐全非空，`CHANGELOG.md` 含 `[Unreleased]` 与当前 `VERSION_NAME` 小节；任一不满足时构建失败并列出全部问题。
- **桌面小组件**：新增「快速录音」桌面小组件（`RecorderWidgetProvider`），2×1 圆角卡片展示麦克风图标与名称，图标复用通知栏麦克风矢量并按主题色着色，浅色 / 深色外观跟随系统（独立 `widget_background` / `widget_label` / `widget_accent` 颜色资源）；点击通过 `PendingIntent` 打开应用并切回录音页（同时关闭已打开的播放页）；`recorder_widget_info.xml` 支持横向 / 纵向调整大小，不需要额外权限。
- **导入外部音频**：文件页标题右侧新增导入按钮，调用系统文件选择器（SAF `OpenDocument`，`audio/*`）选取外部音频；`AndroidAudioImporter` 读取显示名后由 `FileRecordingStore.importAudio` 以 `.part` 临时文件复制到应用专属目录，失败或空文件自动清理。音频库支持 `.m4a/.mp3/.wav/.ogg/.flac/.aac/.amr/.opus/.3gp` 多扩展名，重命名保留原扩展名，分享按扩展名匹配 MIME 类型；源文件名非法或缺失时回退为本地化的「导入_时间戳」（英文为 `Imported_...`）并自动去重。无需任何存储权限，列表空状态文案同步补充导入引导。
- **列表内直接播放**：录音卡片新增圆形播放按钮，无需进入播放页或外部播放器即可直接播放 / 暂停 / 重播（播放中变为暂停、播完变为重播）；播放时在卡片内展开波形、进度和已播 / 总时长。`RecordingsViewModel` 持有独立的 `AndroidAudioPlayer` 实例并复用音频焦点回调（失焦暂停、恢复续播）；切到别的录音会释放上一条、重新加载并从头播放；点击卡片进入全屏播放页、重命名、删除、刷新后发现文件已消失、切到后台（`ON_STOP`）或离开页面时自动停止并释放播放器；`PlayerViewModel` 与列表内播放互不干扰。
- **波形回放**：录制过程中按 80ms 采样并累积的实时音量波形在保存时降采样为 64 格峰值写入同目录 `.wave` 伴随文件（每格千分比整数，`Waveform.encode` / `decode`，先写 `.part` 再原子替换）；重命名 / 删除录音时 `.wave` 同步移动 / 删除，`.wave` 不会出现在录音列表里。新增 `WaveformSource` / `FileWaveformSource` 异步加载，`PlaybackWaveform` 组件在列表卡片和全屏播放页按播放进度高亮已播部分（主色 vs 次要色）；导入的音频和没有 `.wave` 的旧录音显示 `Waveform.placeholder` 生成的确定性示意波形（按文件名种子，文档如实标注并非来自音频分析）。
- **波形点击 / 拖动定位**：`PlaybackWaveform` 新增 `onScrub`（按住 / 拖动时持续回报目标进度）与 `onSeek`（松手提交最终位置）回调，新增 `PlaybackMath.progressForX` 把触点横坐标映射为 0–1 进度（越界与非法值夹紧）。全屏播放页波形支持点击 / 拖动定位：拖动时波形高亮与时间文字实时显示目标位置，松手后调用 `seekTo` 并从该位置继续播放（播放中不中断，暂停 / 播完状态保持不变，播完后拖动会清除完成态、再点播放从新位置开始）；列表卡片内波形同样支持点击 / 拖动跳转，`RecordingsViewModel.seekInlinePlayback` 保持播放 / 暂停状态并清除完成态，拖动时卡片时间显示目标位置。
- **录音焦点丢失提示**：`RecorderUiState` 新增 `pausedByFocusLoss`。录音因来电或其他应用占用音频焦点被自动暂停时，录音页提示改为「音频被其他应用占用，已自动暂停；点击继续恢复录制」，通知栏副标题同步说明原因；焦点恢复后不会自动续录，仍需用户手动点「继续」，手动继续、重新开始或结束保存时清除该标记。
- **未完成录音恢复**：服务被系统销毁或进程意外中断时不再直接提交半截文件，改为保留 `.m4a.part` 临时文件与 `.wave` 波形伴随文件。启动时扫描未完成草稿，弹出「发现未完成的录音」弹层，可「恢复」（自动避开重名标题并迁移波形）或「清理」（只删除临时文件），结果以提示条反馈；恢复失败时保留临时文件不丢数据。
- **录制中标记（书签）**：录音 / 暂停时点「标记」在当前已录时长处记下书签（`RecordingMarkers` 负责规范化、去重、平移与选区裁剪），随录音保存到 `.marks` 伴随文件（CSV 毫秒）；播放页加载标记后在波形上绘制刻度，并显示可横向滑动的标记胶囊，点击跳到对应位置；重命名 / 删除 / 恢复草稿 / 清理草稿时 `.marks` 同步移动或删除。
- **按选区裁剪另存**：播放页新增「裁剪」入口与 RangeSlider 选区弹层，波形实时高亮选区；`AndroidAudioTrimmer` 通过 `MediaExtractor` + `MediaMuxer` 纯本地截取 M4A 片段，经 `.part` 临时文件写入「原名 (剪辑)」「原名 (剪辑 2)」… 新文件并保留原文件；新文件的时长、波形（按选区切片）与标记（平移并在选区内去重）正确生成；过短选区（不足 1 秒）、非 M4A、源文件缺失与写入失败都会给出明确提示。
- **剩余存储提示**：新增 `StorageAdvisory`（低于 500 MB 判定空间不足），`AppContainer.usableStorageBytes()` 通过 `StatFs` 查询录音目录所在卷的可用空间；录音页说明卡片新增「可用存储」一行，空闲与保存后刷新，空间不足时以错误色和醒目底色提示先清理再录音，查询失败时静默不显示。

### Fixed

- **加载 / 导入不再卡死**：`RecordingsViewModel.refresh()` 与 `importFrom()` 捕获 `repository.loadAll()` 异常并保留上次列表，加载态与导入态（含 `importing` 与结果回调）经 `try/finally` 保证一定结束。
- **重建不丢操作目标**：文件页的单条导出目标与重命名 / 删除弹层目标改为按文件名 `rememberSaveable` 保存，旋转、深色切换或进程重建后按名解析（`recordingByFileName` / `resolveRecording` / `exportAudioByName`）；系统「另存到…」界面返回时此前被清空的目标不再导致导出静默失败，搜索过滤隐藏的记录也能正确定位。
- **去重标题超出长度上限**：`RecordingNaming.uniqueTitle` 先截断基名再加 ` (N)` 后缀，导入超长重名文件生成的标题不再超过 60 字从而绕过校验。
- **文件大小进位**：`RecordingFormatter.formatSize` 在 1023.95 起提前进位到下一单位，不再显示 `1024.0 KB` / `1024.0 MB`；`formatDuration` 处理超大时长与 `Long.MIN_VALUE`。
- **波形数值健壮性**：`Waveform` 把 `NaN` 采样归一化为 0 并夹紧无穷值。
- **删除 / 重命名防护**：`FileRecordingStore.delete` / `rename` 只接受库内音频文件名，拒绝外来文件、`.part` 临时文件与 `../` 路径穿越。
- **播放焦点与音量**：音频焦点短暂打断恢复时，已播放完成的录音不再被误重启；开始 / 重新播放与永久失焦时恢复满音量（此前被 duck 后可能停在低音量）；`play()` 启动失败时释放音频焦点。
- **服务复用与空闲停止**：`RecordingService.stopAndSave()` 收尾后复位 `finishing`，服务实例在 `onDestroy` 前被新的 `ACTION_START` 复用时不再提前返回、跳过 `startForeground()` 触发前台服务启动超时；空闲态收到 `ACTION_STOP` 只停止服务，不再清空待消费的保存提示 / 错误提示；创建草稿失败按「启动失败」收尾并停止前台，不再让服务卡在异常状态。
- **导出失败不留空文档**：单条「另存到…」与「全部导出到文件夹」写入失败时删除系统已创建的空文档，不再留下 0 字节残文件；批量导出时某条创建失败不影响其余条目计数。
- **仓库与存储异常回退**：文件页 / 播放页的重命名、删除捕获仓库异常并分别返回失败结果 / `false`，界面不再因未捕获异常崩溃；倍速存储读取失败回退 1.0×，保存失败仍推进当前倍速。
- **弹层异常兜底与防连点**：重命名 / 删除确认提交协程捕获异常避免弹层卡在提交中；提交成功后保持 `busy` 直到关闭动画结束，连点确认不会重复重命名或删除。
- **播放页弹层重建保持**：播放页重命名 / 删除弹层开关改为 `rememberSaveable`，旋转、深色切换或进程重建后保持打开。
- **协程取消不再被吞**：文件页 / 播放页的加载、重命名、删除与导入 / 导出、重命名与删除弹层提交在协程被取消（退出页面、配置重建）时重新抛出取消，不再把取消失败当成普通异常处理；导入 / 导出取消时经 `finally` 复位进行中状态且不回调结果，不再误报「导入失败」或「导出 0 条」，弹层提交被取消后不误报失败也不误关。
- **播放页弹层不再残留**：播放页重命名 / 删除弹层的显隐状态从 `rememberSaveable` 迁入保留的 `PlayerViewModel` 状态（`PlayerUiState.dialog`），旋转、深色切换时保持打开，关闭播放页、打开另一条录音或进程重建后不会恢复出上一次的弹层。
- **批量导出与导入响应取消**：`AndroidRecordingExporter.exportAllTo` 在每个文件写入前检查协程取消（`ensureActive`），取消后立即停止、不再为剩余文件创建空文档；`AndroidAudioImporter.import` 在复制前同样检查取消，已退出页面时不再落库。
- **存储操作不再阻塞主线程**：`FileRecordingStore` 的 `loadAll` / `rename` / `delete` / `importAudio` 改在 `Dispatchers.IO` 上执行，文件页加载、时长探测（`MediaMetadataRetriever`）、重命名、删除与导入复制不再占用主线程；`loadAll` 逐个探测前检查取消，被新加载取代的旧扫描可提前结束。
- **草稿标题占用**：新录音、恢复草稿与导入不再被残留 `.m4a.part` 草稿的标题误占——恢复草稿时优先保留原文件名（只有已有正式文件同名时才加后缀），导入音频只避开正式文件，新录音仍避开草稿占用的标题以免覆盖待恢复数据。
- **波形切片边界**：`Waveform.sliceRange` 结束下标改用 `ceil` 取整，选区终点恰好落在桶边界时不再多算一格；同步修正 `RecordingMarkers` 平移与选区内取值的期望。

## [0.0.1] - 2026-12-29

### 变更

- 套件统一发布：版本号统一为 `0.0.1`（`VERSION_NAME=0.0.1`，`VERSION_CODE=1`），与 ZenKit 其余 App 对齐。
- 包名 / `applicationId` 未改动，功能与代码逻辑无变更。

## 0.2.1 — 无障碍、边界状态与收尾打磨

不新增功能；补齐交互边界、无障碍语义与布局健壮性，并新增 `TODO.md` 汇总完成情况与未验清单。

### Fixed

- **通知返回录音页**：点击录音通知（`open_recorder`）时，除切回「录音」页签外，还会关闭已打开的播放页并停止播放，不再停留在播放覆盖层。
- **搜索不再重播入场动画**：录音卡片的错峰入场状态只按文件名记忆，搜索输入每个字符时已有卡片不会闪烁重入。
- **清除搜索按钮**：点击后保留输入焦点与键盘，方便直接重新输入。
- **深色对比度**：列表卡片日期文案改用完整次级文字色（`onSurfaceVariant`），不再额外降低透明度。
- **图标按钮读屏描述**：`RecorderIconButton` 与 `CircleActionButton` 在 `onClickLabel` 之外补充 `contentDescription` 语义，读屏与 uiautomator 可读到「更多操作」「清除搜索」「返回」「开始录音」「暂停」等按钮名。
- **空状态避让键盘**：`imePadding` 由列表上移到包裹四种内容状态的容器，搜索无结果与空库状态也不再被输入法遮挡。
- **通知返回标记只生效一次**：`MainActivity` 读取 `open_recorder` 后立即移除该附加参数，切换深色模式、旋转屏幕或改字体触发界面重建时不再误切回「录音」页或关闭播放页。

### Added

- **搜索体验**：搜索框输入法动作改为「搜索」，确认后收起键盘；键盘弹起时列表用 `imePadding` 留出底部空间；搜索状态下计数胶囊改为「找到 N 条录音」并淡入切换。
- **内容状态转场**：文件列表的加载中 / 空库 / 无结果 / 列表四种状态之间改为淡入 + 轻微缩放（0.98→1）切换。
- **重命名弹层**：输入法动作改为「完成」，可直接提交（与「保存」按钮共用同一提交逻辑）。
- **无障碍**：`RecorderIconButton` 可见圆形保持原尺寸，但触控目标固定 ≥ 48dp，水波纹仍裁切在圆形内；底部页签改用 `selectable` 并保持 48dp 触控高度，读屏可播报选中态；计时器提供「已录制 mm:ss」朗读文本；波形对读屏隐藏（`clearAndSetSemantics`）；录音卡片点击语义为「打开播放页」；倍速胶囊最小高度 48dp。
- **布局健壮性**：计时数字按卡片可用宽度与系统字体缩放自适应字号（34–62sp，大字号不再截断）；播放页整体可滚动，小屏 / 大字号下底部操作卡片可滑出；录音页与文件页标题单行省略，避免与右侧标签 / 计数胶囊挤压。
- **文档**：新增 `TODO.md`（完成情况、已知限制、后续可做、验证记录与未覆盖清单），同步 `README.md`、`docs/EXECUTION_PLAN.md`、`CHANGELOG.md`。
- **版本**：`VERSION_NAME` 升至 `0.2.1`，`VERSION_CODE` 升至 `3`。
- **验证**：2026-12-29 在 Android 16（API 36）模拟器（独立 AVD，1080×2400）上用截图与 `uiautomator` 抓取逐项复核：录音 / 暂停 / 结束并入库、文件列表与计数胶囊、搜索命中 / 无结果 / 清除 / 输入法搜索键、深色模式文件列表与搜索无结果、重命名非法字符内联错误、删除确认弹层与空库状态、浅色播放页与进度条拖动、`open_recorder` 关闭播放页及界面重建后页签保持、系统字体 1.3× 布局、按钮 `content-desc` 与页签选中语义。未覆盖项（Snackbar 外观、真机触感与动画中间帧、通知栏动作按钮点击、2.0× 倍速与重播外观、深色完整链路、小屏布局等）见 `TODO.md`。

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
