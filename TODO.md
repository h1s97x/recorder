# TODO

ZenKit 录音机（`com.zenkit.recorder`）的完成情况、已知限制与验证记录。日常变更见 `CHANGELOG.md`，详细计划见 `docs/EXECUTION_PLAN.md`。

## 完成情况

### 功能（MVP，0.1.0）

- [x] 录音：运行时权限（`RECORD_AUDIO`，Android 13+ 含 `POST_NOTIFICATIONS`）、永久拒绝引导系统设置
- [x] 录音引擎：`MediaRecorder`（M4A / AAC，44.1kHz，128kbps），`.m4a.part` 临时文件 → 校验后转正
- [x] 前台服务 `RecordingService`（`microphone` 类型）+ 常驻通知（状态、已录时长、暂停 / 继续 / 结束并保存）+ `PARTIAL_WAKE_LOCK`
- [x] 录音页：计时、暂停 / 继续、实时波形、状态提示、异常提示（启动失败 / 保存失败 / 过短不保存）
- [x] 文件列表：名称 / 时长 / 大小 / 日期、搜索、空库 / 无结果状态、重命名（内联校验）、删除二次确认、分享（`FileProvider`）
- [x] 播放页：进度条拖动、播放 / 暂停 / 重播、0.5×–2.0× 倍速、重命名 / 分享 / 删除
- [x] 浅色 / 深色主题、悬浮胶囊底部导航、Canvas 手绘图标、ZenKit v1 统一应用图标
- [x] 纯本地：不声明 `INTERNET` 权限，文件仅存应用专属目录

### 视觉与动效（0.2.0）

- [x] tonal 色板、页面渐变背景、字体层级、圆角规范（`ui/theme/RecorderTheme.kt`）
- [x] 录音页重做：状态胶囊、计时颜色过渡、波形逐格动画、三态按钮切换、权限卡片、说明卡片
- [x] 文件列表重做：计数胶囊、胶囊搜索框、卡片错峰入场 / 按压回弹 / 位移动画、同心圆环空状态
- [x] 播放页重做：圆形滑块手柄、播放按钮光晕、倍速胶囊滚动 + 回弹 + 高亮、三张操作卡片
- [x] 重命名 / 删除确认自绘动画弹层（进出动画、输入法适配）
- [x] 页签方向性转场、播放页上滑覆盖、Snackbar 平滑移动、按压回弹与触感反馈

### 收尾打磨（0.2.1）

- [x] 录音通知点击（`open_recorder`）同时关闭已打开的播放页，回到录音页
- [x] 搜索时不再逐键重播列表卡片入场动画；文件内容状态（加载 / 空库 / 无结果 / 列表）淡入缩放切换
- [x] 搜索框输入法动作改为「搜索」并收起键盘；键盘弹起时列表用 `imePadding` 避让；清除按钮保留键盘
- [x] 计数胶囊在搜索时显示「找到 N 条录音」
- [x] 重命名弹层支持输入法「完成」直接提交
- [x] 计时数字按可用宽度与字体缩放自适应（大字号不截断）；播放页内容可滚动（小屏 / 大字号）
- [x] 无障碍：图标按钮触控目标 ≥ 48dp、倍速胶囊高度 ≥ 48dp、底部页签改用 `selectable`（读屏可播报选中态）、计时器播报「已录制 mm:ss」、波形对读屏隐藏、列表卡片点击语义「打开播放页」、标题单行省略防挤压
- [x] 无障碍补充：图标按钮与圆形主按钮增加 `contentDescription` 语义，读屏 / uiautomator 可读取「更多操作」「清除搜索」「返回」「开始录音」「暂停」等按钮名
- [x] 「加载中 / 空库 / 无结果 / 列表」统一避让输入法（`imePadding` 上移到内容容器），搜索无结果与空库不再被键盘遮挡
- [x] `open_recorder` 一次性标记消费后移除，深色切换 / 旋转 / 改字体触发 Activity 重建时不再误切回「录音」页
- [x] 列表日期文案改为完整次级文字色（深色下对比度更稳）
- [x] 新增 `TODO.md`，同步 `README.md` / `docs/EXECUTION_PLAN.md` / `CHANGELOG.md`

### 音频焦点、多语言与商店元数据（[Unreleased]）

- [x] 播放接入音频焦点：申请媒体焦点（`USAGE_MEDIA` / `CONTENT_TYPE_SPEECH`）；被永久 / 短暂抢占时自动暂停并同步界面，短暂打断结束后自动恢复，音量压低场景降低音量；播放完成、暂停、关闭或切换录音时释放；焦点被拒时保持暂停态
- [x] 耳机拔出处理：播放中收到 `ACTION_AUDIO_BECOMING_NOISY`（拔耳机 / 断开蓝牙）自动暂停并释放焦点
- [x] 录音接入音频焦点：开始 / 继续录音时瞬时独占申请焦点，被其他应用（如来电）抢占时自动暂停录音并更新通知；暂停 / 结束 / 销毁时释放
- [x] zh/en i18n：新增 `values-en/strings.xml` 覆盖全部 81 条文案；默认录音名前缀（`Recording_...`）与日期格式按语言本地化；`locales_config` 支持 Android 13+ 按应用设置语言
- [x] F-Droid / fastlane 商店元数据：`fastlane/metadata/android/zh-CN` 与 `en-US` 的标题、短描述、完整描述、`changelogs/1.txt`
- [x] 同步 `README.md` / `CHANGELOG.md` / `docs/EXECUTION_PLAN.md`（已去掉变更日志标题里的 ZenKit 前缀）

### 体验补全（[Unreleased]）

- [x] 倍速记忆：播放页记住上次选择的倍速（`SharedPrefsPlaybackSpeedStore`），下次打开任意录音沿用该倍速
- [x] 导入外部音频：文件页右上角导入按钮 → 系统文件选择器（SAF，`OpenDocument`，`audio/*`），`AndroidAudioImporter` 读取显示名并复制到应用专属目录；支持 `.m4a/.mp3/.wav/.ogg/.flac/.aac/.amr/.opus/.3gp` 多扩展名入库、重命名保留原扩展名、分享使用对应 MIME；名称非法或缺失时回退为本地化的「导入_时间戳」；无需存储权限
- [x] 另存与批量导出：录音卡片菜单「另存到…」（SAF `CreateDocument`）把单条录音副本保存到用户选择的位置；列表底部「全部导出到文件夹」（SAF `OpenDocumentTree` + `DocumentsContract.createDocument`）一次导出全部录音并提示导出条数；`AndroidRecordingExporter` 在 IO 线程按原文件名与对应 MIME 写入，无需存储权限
- [x] 版本与变更日志自动化：`app/build.gradle.kts` 新增 `verifyReleaseMetadata` 任务并挂在 `preBuild` 上，每次构建前校验 zh/en `strings.xml` 键双向一致、格式占位符一致（`%s/%d/%f` 与位置参数），fastlane zh-CN / en-US 的标题、短描述、完整描述与 `changelogs/<VERSION_CODE>.txt` 存在且非空，`CHANGELOG.md` 含 `[Unreleased]` 与当前 `VERSION_NAME` 小节；不通过时失败并列出全部问题
- [x] 桌面小组件：新增 `widget/RecorderWidgetProvider`（`AppWidgetProvider`）与 `res/layout/recorder_widget.xml`、`res/drawable/widget_background.xml`、`res/xml/recorder_widget_info.xml`，「快速录音」2×1 圆角卡片，图标复用通知栏麦克风矢量并按主题色着色；点击通过 `PendingIntent` 带 `open_recorder` 标记打开 `MainActivity`（同时关闭已打开的播放页并切回录音页）；浅色 / 深色使用独立 `widget_background` / `widget_label` / `widget_accent` 颜色资源；zh/en 新增 3 条文案

### 健壮性与边界（[Unreleased]）

- [x] 文件库加载 / 导入异常不再卡死：`RecordingsViewModel.refresh` 与 `importFrom` 捕获仓库异常（保留原列表并结束加载 / 导入态），`_importing` 与结果回调经 `try/finally` 保证一定收尾
- [x] 配置变更 / 进程重建不丢操作目标：文件页单条导出目标、重命名 / 删除弹层目标改为 `rememberSaveable` 保存文件名，重建后按名重新解析（`recordingByFileName` / `resolveRecording` / `exportAudioByName`），系统文件选择器返回后仍能正确导出
- [x] 文件名与格式化边界：`RecordingNaming.uniqueTitle` 截断超长基名使去重结果不超过 60 字；`RecordingFormatter.formatSize` 在 1023.95 起提前进位（不再出现 `1024.0 KB/MB`）；`formatDuration` 处理超大时长与 `Long.MIN_VALUE`；`Waveform` 把 `NaN` 归一化为 0 并夹紧无穷值
- [x] 删除安全：`FileRecordingStore.delete` / `rename` 只接受库内音频文件名，拒绝外来文件、`.part` 临时文件与 `../` 路径穿越
- [x] 播放状态机：音频焦点短暂打断恢复时已完成录音不再重启播放；播放（重）开始与永久失焦时恢复满音量（曾 duck 后不再停留在低音量）；`play()` 失败释放焦点
- [x] 单测补齐 28 项（121 → 149）：命名去重 / 导入标题、格式化极值、波形窗口与 NaN、倍速与进度边界、时钟状态、存储删除 / 重命名防护与导入去重递增、ViewModel 加载失败 / 隐藏记录查找 / 导入收尾、播放完成与失焦 / 加载失败恢复
- [x] 服务重启与空闲动作：`RecordingService.stopAndSave()` 收尾后复位 `finishing`，服务实例在 `onDestroy` 前被新的 `ACTION_START` 复用时不再提前返回跳过 `startForeground()`；空闲态收到 `ACTION_STOP` 只停止服务，不清空待消费的 `savedTitle` / `error`；`repository.createDraft()` 失败时按 `START_FAILED` 收尾并停止前台
- [x] 失败残留清理：`AndroidRecordingExporter` 单条另存与批量导出写入失败时删除系统已创建的空文档，不再留下 0 字节文件
- [x] 仓库 / 存储异常回退：`RecordingsViewModel` / `PlayerViewModel` 的 `rename`、`delete` / `deleteCurrent` 捕获仓库异常并返回 `RenameResult.Failed` / `false`；倍速存储读取失败回退 1.0×，保存失败仍推进当前倍速
- [x] 弹层防连点与重建保持：`Dialogs.kt` 重命名 / 删除确认协程做异常兜底，提交成功后保持 `busy` 直到关闭动画结束，避免连点二次提交；播放页重命名 / 删除弹层开关改为 `rememberSaveable`，旋转或重建后保持打开
- [x] 单测补齐 31 项（149 → 180）：新增 `RecorderController` 状态与一次性事件消费，ViewModel 仓库 / 倍速存储异常回退，查询空列表 / 大小写 / 排序稳定性，命名扩展名与已占后缀，格式化 1023.95 进位边界与未知 Locale，倍速循环 / 位置换算，录音时钟二次停止与重置
- [x] 协程取消不再被吞：`RecordingsViewModel`（`reloadLibrary` / `resolveRecording` / `rename` / `delete` / `importFrom` / `exportFrom`）、`PlayerViewModel`（`rename` / `deleteCurrent`）、`Dialogs.kt`（重命名 / 删除确认提交）把 `runCatching` / `catch (Throwable)` 改为先重新抛出 `CancellationException`，其余异常仍按原逻辑回退；导入 / 导出被取消时经 `finally` 复位 `importing` / `exporting` 且不回调结果，不再误报「导入失败」或「导出 0 条」，弹层提交被取消后不误关弹层
- [x] 单测补齐 33 项（180 → 213）：存储目录路径为文件 / 子目录同名音频 / 0 字节残留占位 / 导入去路径前缀 / 覆盖上次残留 `.part`；命名 UTC 零点、去重前裁尾空格、校验裁剪后判长、导入名去非音频后缀与首尾空格、控制字符回退；格式化单位只进位一次、跨年「昨天」与年初日期；倍速枚举顺序与名称往返、极值进度与长时长换算；时钟回跳不倒退；`PlayerViewModel` 取消透传、加载失败态忽略恢复焦点与拖动、倍速逐步保存、负时长归零、完成后重开新录音；`RecordingsViewModel` 取消透传与导入 / 导出取消收尾
- [x] 播放页弹层状态迁入 ViewModel：`PlayerViewModel` 新增 `PlayerDialog` 与 `PlayerUiState.dialog`（`showRenameDialog` / `showDeleteDialog` / `dismissDialog`），`PlayerScreen` 不再用 `rememberSaveable` 保存弹层开关；旋转 / 深色切换仍保持弹层打开，关闭播放页、打开另一条录音或进程重建后不再恢复出残留弹层
- [x] 导入 / 导出取消检查点：`AndroidRecordingExporter.exportAllTo` 在写每个文件前调用 `currentCoroutineContext().ensureActive()` 并改为显式循环，取消后立即停止批量创建文档；`AndroidAudioImporter.import` 在查询显示名后、复制前补一次 `ensureActive()`；取消异常在两者中被重新抛出，不当作普通失败
- [x] 单测补齐 8 项（213 → 221）：`PlayerViewModel` 弹层打开 / 切换 / 关闭、无打开录音时忽略、打开另一条与 `close()` 复位、删除成功关闭播放器并清空弹层、重命名失败保留弹层；`FileRecordingStore` 仅扩展名显示名回退默认导入名并保留扩展名、重命名保留修改时间
- [x] 存储阻塞操作移出主线程：`FileRecordingStore` 的 `loadAll` / `rename` / `delete` / `importAudio` 改为在 `Dispatchers.IO` 上执行（调用方是主线程 `viewModelScope`，此前目录扫描、`MediaMetadataRetriever` 时长探测与文件复制都阻塞主线程）；`loadAll` 在逐个探测前检查协程取消，被替代的扫描可提前停下
- [x] 单测补齐 2 项（221 → 223）：`FileRecordingStore` 的 `loadAll` 时长探测与 `importAudio` 流复制确实不在调用线程执行
- [x] 单测补齐 13 项（223 → 236）：`RecordingsViewModel` 公共入口契约——未配置导入器 / 导出器时立即返回 `false` / `0`；`importAudio` 成功刷新并置已加载、导入器异常不刷新；`exportAudio` 结果与参数透传、导出器异常返回失败；`exportAllTo` 未加载时回退仓库加载、已加载不重复加载、导出器异常归零；`exportAudioByName` 能解析被搜索隐藏的记录、缺失时不调用导出器。测试用 `android.net.StubUri` 仅作 `Uri` 占位，不触达框架

### 列表内播放与波形回放（[Unreleased]）

- [x] 列表内直接播放：`RecordingsViewModel` 持有独立 `AudioPlayer` 实例，新增 `InlinePlaybackState`（当前文件名 / 是否播放中 / 位置 / 时长 / 是否播完 / 是否加载失败 / 波形）与 `toggleInlinePlayback`、`stopInlinePlayback`；同一条播放中再点暂停、暂停后继续、播完再点从头重播（`seekTo(0)`）、点别的录音释放上一条并重新加载从头播放；100ms 轮询更新进度并夹紧到时长；加载失败标记失败态可重试，播放被拒只保持暂停不标记失败；音频焦点失焦自动暂停、短暂打断恢复后仅对未播完的继续；未配置播放器时为空操作
- [x] 列表卡片播放入口：`RecordingsScreen` 录音卡片新增 48dp 圆形播放按钮（播放 / 暂停 / 重播图标，带 `content-desc` 与点击语义），播放中卡片底部展开 `InlinePlaybackPanel`（波形 + 已播 / 总时长 + 加载失败提示）；重命名 / 删除当前播放录音、刷新后文件消失、点击卡片进入播放页、切到后台（`ON_STOP`）或离开页面时自动停止并释放播放器；`RecorderApp` 为 `RecordingsViewModel` 与 `PlayerViewModel` 各自注入独立 `AndroidAudioPlayer`，互不抢占回调；zh/en 新增 4 条文案（`files_action_play` / `files_action_pause_playback` / `files_action_replay_playback` / `files_action_waveform`）
- [x] 录制波形持久化：`Waveform` 新增 `downsample`（按桶取峰值，保尾）、`encode` / `decode`（千分比整数，容错空白与越界）、`placeholder`（按文件名种子生成确定性示意波形）；`WaveformSidecar` 读写 `<音频文件名>.wave`（先写 `.wave.part` 再替换，空波形删除伴随文件），`RecordingService` 录制中累积每 80ms 的归一化振幅、停止保存 / 录制中销毁时降采样为 64 格写入；`FileRecordingStore.rename` / `delete` 同步移动 / 删除 `.wave`；`.wave` 不在音频扩展名内，不会出现在列表
- [x] 波形回放显示：新增 `WaveformSource` / `FileWaveformSource`（IO 线程读取）、`ui/PlaybackWaveform` 组件（64 格、按 `progress` 高亮已播部分，高度 / 颜色动画，带读屏描述）；`PlayerViewModel` 打开录音先显示占位波形、异步加载到真实波形后替换（取消 / 切换录音 / 无波形 / 读取异常均保留占位，迟到的旧请求不覆盖新录音）；`PlayerScreen` 进度条上方、列表 `InlinePlaybackPanel` 均接入
- [x] 单测补齐 42 项（236 → 278）：`WaveformTest` 新增 12 项（`downsample` 空 / 短输入夹紧 / 峰值 / 桶数与尾部 / 非法桶数，`encode` 千分比与夹紧，`decode` 往返 / 非法输入 / 空白夹紧 / 超长降采样，`placeholder` 确定性 / 范围 / 种子差异）；新增 `WaveformSidecarTest` 7 项（读写往返与无 `.part` 残留、缺失 / 损坏返回 null、空波形删除、delete、rename 移动与无害、`FileWaveformSource` 读取）；`FileRecordingStoreTest` 新增 2 项（删除附带 `.wave`、重命名同步移动 `.wave`）；`PlayerViewModelTest` 新增 7 项（占位 → 已保存波形、无波形 / 异常 / 空 / 无来源保留占位、切换录音重置占位、关闭丢弃迟到加载、重命名保留波形）；`RecordingsViewModelTest` 新增 14 项（列表内播放启动 / 暂停续播 / 切换释放 / 播完重播 / 加载失败重试 / 播放被拒 / 焦点失焦与恢复 / 无播放器空操作 / 轮询进度与夹紧 / 停止释放幂等 / 删除或重命名或文件消失时停止 / 波形加载失败回退占位）
- [x] 波形点击 / 拖动定位：`PlaybackWaveform` 新增 `onScrub`（按住 / 拖动持续回报目标进度）与 `onSeek`（松手提交）回调及 `pointerInput` 手势（触点横坐标经 `PlaybackMath.progressForX` 映射为 0–1，越界 / NaN / 零宽夹紧），`clearAndSetSemantics` 保持读屏描述；全屏播放页波形接入 `dragProgress` 预览，拖动时波形高亮与时间文字实时显示目标位置，松手后 `viewModel.seekTo` 并从该位置继续（播放中不中断、暂停保持暂停、完成后拖动清除完成态）；列表卡片 `InlinePlaybackPanel` 波形接入 `RecordingsViewModel.seekInlinePlayback`（保持播放 / 暂停状态并清除完成态，无会话 / 加载失败 / 无播放器时忽略），拖动时卡片时间显示目标位置；波形高度列表内由 28dp 调到 36dp 方便触控
- [x] 单测补齐 7 项（278 → 285）：`PlaybackTest` 新增 1 项（`progressForX` 中点 / 负值 / 越界 / 零宽 / 负宽 / NaN / 无穷夹紧）；`PlayerViewModelTest` 新增 1 项（播放中 `seekTo` 保持播放并从新位置继续）；`RecordingsViewModelTest` 新增 5 项（`seekInlinePlayback` 播放中跳转保持播放、位置夹紧到 0 与时长、完成后跳转清除完成态且不自动重播、暂停中跳转保持暂停、无会话 / 加载失败 / 无播放器时忽略）

### 录制可靠性、标记裁剪与界面打磨（[Unreleased]，0.0.2）

- [x] 音频焦点丢失自动暂停提示：`RecorderUiState.pausedByFocusLoss`，焦点丢失自动暂停时录音页提示与通知副标题说明原因；焦点恢复后不自动续录，由用户手动点「继续」，手动继续 / 重新开始 / 结束保存时清除标记
- [x] 进程中断保留临时录音：服务被系统销毁不再直接提交半截文件，保留 `.m4a.part` 与 `.wave`；`RecordingRepository` 新增 `pendingDrafts` / `recoverDraft` / `discardDraft`，启动扫描后弹出恢复 / 清理弹层，结果经提示条反馈，恢复失败保留临时文件；新录音选名避开草稿标题
- [x] 录制中标记（书签）：`RecordingMarkers`（`add` / `encode` / `decode` / `shift` / `within`）+ `MarkerSidecar`（`<音频>.marks`，CSV 毫秒），`RecordingService` 的 `ACTION_MARK` 随录音保存或销毁时写入草稿；播放页 `MarkerSource` 加载标记，波形绘制刻度，标记胶囊可横向滚动、点击跳到对应位置；重命名 / 删除 / 草稿恢复与清理同步处理 `.marks`
- [x] 按选区裁剪另存：`TrimMath`（选区归一、最短 1 秒、可裁剪校验）+ `AndroidAudioTrimmer`（`MediaExtractor` + `MediaMuxer`，仅 M4A）+ `FileRecordingStore.trim`（经 `.part` 写入「原名 (剪辑)」/「原名 (剪辑 2)」新文件，保留原文件）；新文件波形按选区切片、标记平移去重；`PlayerViewModel` / `PlayerScreen` 裁剪弹层（`RangeSlider` 选区、波形高亮、开始 / 结束 / 保留时长文案、错误提示）
- [x] 剩余存储提示：`StorageAdvisory`（低于 500 MB 判定不足）+ `AppContainer.usableStorageBytes()`（`StatFs`），录音页说明卡片显示「可用存储」，空闲与保存后刷新，空间不足时错误色 + 醒目底色提示；查询失败静默不显示
- [x] 修复草稿标题占用（`existingTitles` 区分正式文件与草稿：恢复草稿优先保留原名、导入只避开正式文件）与 `Waveform.sliceRange` 结束下标 `ceil` 取整
- [x] 单测补齐 70 项（285 → 355，0 失败 / 跳过）：`RecorderControllerTest` 焦点暂停标记 1 项；`FileRecordingStoreTest` 16 项（草稿列表 / 恢复 / 清理 / 标题避让 6 项、`.marks` 随重命名 / 删除 / 恢复 / 清理 4 项、裁剪另存与校验 6 项）；`MarkerSidecarTest` 7 项；`RecordingMarkersTest` 8 项；`TrimMathTest` 7 项；`RecordingNamingTest` 裁剪命名 2 项；`WaveformTest.sliceRange` 5 项；`RecordingsViewModelTest` 草稿操作 8 项；`PlayerViewModelTest` 标记与裁剪 13 项；`StorageAdvisoryTest` 3 项

### 竞品对标第二轮：设置页、波形滚动与多选批量删除（[Unreleased]，0.0.3）

- [x] 设置页：底部页签新增「设置」（`RecorderTab.SETTINGS` + `RecorderIcon.SETTINGS` 手绘图标），`RecordingQuality`（标准 128kbps / 高音质 192kbps）与 `RecordingDurationLimit`（不限 / 5 / 10 / 30 / 60 分钟）两组单选胶囊，`RecordingSettingsStore` / `SharedPrefsRecordingSettingsStore` 持久化选择，`SettingsViewModel` 立即保存；「关于」卡片显示版本号与本地存储说明；`RecordingService` 读取设置按码率创建引擎，录制到上限自动结束并保存
- [x] 播放页波形横向滚动：`PlaybackMath.scrollOffsetForProgress` 计算居中滚动位置（边界夹紧），新增 `ScrollingPlaybackWaveform`（64 格 × 11dp 横向滚动、播放时自动跟随保持进度居中、点击任意位置跳转、标记刻度随内容滚动），播放页接入替换原整段波形；列表卡片内嵌 `PlaybackWaveform` 保持整段展示与点击 / 拖动定位
- [x] 录音列表多选与批量删除：`RecordingsViewModel` 新增 `LibrarySelectionState` 与 `startSelection` / `toggleSelection` / `toggleSelectAll` / `exitSelection` / `deleteSelected`；标题栏「选择」与长按卡片进入多选、全选 / 取消全选遵循搜索过滤、选中高亮与选择圆圈、隐藏播放按钮 / 更多菜单 / 全部导出；`DeleteSelectedDialog` 二次确认并提示删除条数，逐条容错，刷新 / 重命名 / 删除后剔除失效选择
- [x] 单测补齐 23 项（355 → 378，0 失败 / 跳过）：`RecordingSettingsTest` 4 项、`SettingsViewModelTest` 6 项、`PlaybackTest` 新增 3 项（`scrollOffsetForProgress` 居中夹紧 / 非法几何 / 单调）、`RecordingsViewModelTest` 新增 10 项（多选进入 / 切换 / 全选与过滤 / 批量删除成功 / 部分失败 / 仓库异常 / 空选择 / 选择清理）
- [x] zh/en 新增文案同步：`tab_settings`、设置页 12 条与多选批量删除 11 条（149 条键与占位符一致）

### 竞品对标第三轮：录音格式与采样率、WAV 无损录制与裁剪（[Unreleased]，0.0.4）

- [x] 录音格式与采样率设置：`RecordingFormat`（M4A / WAV）、`RecordingSampleRate`（44.1 / 48 kHz）、`RecordingSettings` 扩展字段与 SharedPrefs 持久化；设置页两组单选胶囊，`AndroidMediaRecorderEngine` 支持传入采样率，`settings_quality_hint` 明确仅对 M4A 生效
- [x] WAV 无损录制：`WavAudioRecorderEngine`（`AudioRecord` 16-bit 单声道 PCM，占位头 + 停止回填，暂停 / 继续，峰值振幅）、`WavFormat`（头生成 / RIFF 块解析 / 时长）、`RecordingRepository.createDraft` 按扩展名预留 `.m4a.part` / `.wav.part`、`RecordingService` 按格式创建引擎、`AndroidDurationProbe` 优先读 WAV 头
- [x] WAV 裁剪：`WavFormat.slice`（帧对齐 + 钳制 + 重写头）、`RecordingNaming.TRIMMABLE_EXTENSIONS` / `isTrimmable`、`AndroidAudioTrimmer` 按扩展名分派、`FileRecordingStore.trim` 输出沿用源扩展名；`trim_unsupported` 中英文案更新
- [x] 单测补齐 18 项（378 → 396，0 失败 / 跳过）：`RecordingSettingsTest` 2 项、`SettingsViewModelTest` 2 项、`WavFormatTest` 10 项、`RecordingNamingTest` 1 项、`FileRecordingStoreTest` 3 项（按扩展名创建草稿 1、WAV 裁剪 2）、`RecordingsViewModelTest` / `PlayerViewModelTest` 假仓库签名同步
- [x] zh/en 新增 8 条设置页文案（录音格式 / 采样率）并更新质量提示与裁剪不支持提示（157 条键与占位符一致）

### 竞品对标第四轮：列表排序、收藏筛选与最近删除（[Unreleased]，0.0.5）

- [x] 录音列表排序：`RecordingSort`（NEWEST / OLDEST / TITLE / DURATION / SIZE）与 `RecordingSortStore` / `SharedPrefsRecordingSortStore` 持久化；`RecordingQuery.sort` 按所选顺序排列（最新 / 最早按创建时间，名称不区分大小写，时长与大小从大到小，并列时按创建时间），搜索、收藏筛选与全选共用同一排序结果；工具栏新增排序胶囊与下拉菜单（当前项打勾），`RecorderIcon.SORT` 手绘图标
- [x] 收藏星标与筛选：`FavoriteStore` / `SharedPrefsFavoriteStore` 按文件名持久化收藏集合；卡片更多菜单新增「收藏 / 取消收藏」，已收藏标题前显示星标；工具栏「全部 / 收藏」筛选胶囊（`LibraryFilter`），可与搜索、排序叠加，收藏为空时显示引导文案，全选遵循当前筛选；重命名自动跟随、删除自动清理、刷新剔除已不存在的文件，读取 / 保存失败不影响列表加载
- [x] 最近删除（回收站）：`TrashedRecording` 与 `RecordingRepository` 新增 `loadTrash` / `restoreFromTrash` / `deleteFromTrash` / `emptyTrash` / `purgeTrash` 默认实现（`TRASH_RETENTION_DAYS = 30`）；`FileRecordingStore` 删除改为软删除到 `.trash` 子目录（音频与 `.wave` / `.marks` 伴随文件一起移动，写入 `.deleted` 元信息记录原创建时间与原文件名）；恢复优先还原原文件名与创建时间、重名自动加后缀；刷新时自动清理超过 30 天的条目；工具栏「最近删除 (N)」入口（回收站空时隐藏）与 `TrashDialog` 弹层（删除时间 / 时长 / 大小、恢复、彻底删除、清空全部，后两者内联二次确认）
- [x] 单测补齐 36 项（396 → 432，0 失败 / 跳过）：`RecordingQueryTest` 5 项（排序 / `fromName`）、`RecordingsViewModelTest` 排序恢复与切换 4 项 + 收藏 8 项（切换与持久化 / 未知文件与存储异常 / 恢复与刷新剔除 / 加载失败 / 筛选与搜索排序叠加 / 重命名跟随与删除清理 / 批量删除清理 / 全选遵循筛选）+ 回收站 8 项（刷新清理 / 单条软删除 / 批量软删除 / 恢复成功与失败 / 彻底删除 / 清空 / 仓库异常保留旧列表）、`FileRecordingStoreTest` 11 项（移入回收站含伴随文件与元信息 / 列表字段与排序 / 同名二次删除与恢复原名 / 恢复创建时间与伴随文件 / 原名被占用自动加后缀 / 拒绝外来与非法名 / 彻底删除 / 清空保留外来文件 / 30 天清理与默认保留期 / `.trash` 无法创建时保留原文件）
- [x] zh/en 新增 30 条文案（排序 6、收藏 7、回收站 17，并更新单条 / 批量删除提示说明先进入「最近删除」保留 30 天；187 条键与占位符一致）
- [ ] 上机实测：排序切换与重启保持、收藏 / 取消收藏与标题星标、全部 / 收藏筛选与搜索排序及全选联动、删除后「最近删除 (N)」入口、弹层恢复 / 彻底删除 / 清空二次确认与结果提示、超过 30 天条目刷新后自动清理（见 `docs/MANUAL_ACCEPTANCE.md` 第 23–25 节）

### 工程化与 CI：PR 流水线与 Kover 覆盖率门槛（[Unreleased]，0.0.6）

- [x] CNB 流水线补齐：`main.push` 的 `build-and-test` 与新增 `main.pull_request` 的 `pull-request-check` 均运行 `:app:testDebugUnitTest`、`:app:assembleDebug`、`:app:ktlintCheck`、`:app:koverXmlReportDebug`、`:app:koverVerifyDebug`；PR 作业不引用密钥、不同步 GitHub，`sync-to-github` 仍只在 `main.push` 执行；两项脚手架校验作业（push / PR）由真实构建作业取代并移除
- [x] Kover 行覆盖率门槛：`app/build.gradle.kts` 为 debug 变体配置 `minBound(17)`（基线 21.41%，1239 / 5787 行，留约 4.4 个百分点余量），`:app:koverVerifyDebug` 纳入 CI
- [x] README 新增「CI 与覆盖率」章节，`docs/ENGINEERING.md` 更新至 2027-01-01（CI 作业、19 个测试类 432 项单测基线、Kover 指标表与各包行覆盖率）
- [ ] 在 CNB 服务端实际触发验证：下一次推送 `main` 的 `build-and-test`（含 Kover 报告与门槛）与 `sync-to-github`，以及向 `main` 提 PR 时的 `pull-request-check`（确认不引用密钥、不同步 GitHub，Docker 镜像内能正常解析并运行 Kover 0.9.11 与覆盖率门槛）

## 已知限制与降级项

- 列表内直接播放与波形回放已实现（见上），但导入的音频和早期没有 `.wave` 的录音显示示意波形，不是从音频分析得到的真实波形。
- 裁剪仅支持 M4A 录音与标准 PCM WAV（16-bit PCM 未压缩），导入的 MP3 / FLAC 等格式会提示不支持；选区至少 1 秒；裁剪结果总是另存为新文件，原录音保留。
- 标记与真实波形依赖同目录的 `.marks` / `.wave` 伴随文件；另存 / 批量导出只导出音频文件本身，不含伴随文件。
- 「最近删除」回收站保存在应用专属目录下的 `.trash` 子目录（不参与列表 / 搜索 / 排序 / 导出），最多保留 30 天；超期条目不会后台定时清理，而是在下次刷新列表、删除、恢复或清空时一并清除（按回收站文件修改时间计算）；清空或彻底删除后无法恢复。
- 剩余存储提示按录音目录所在卷的可用空间估算，低于 500 MB 时提醒，只是提示，不会阻止开始录音。
- 「设置」页的录音格式、采样率、录音质量与单条时长上限仅对之后新录制的录音生效，已有录音不会改变；WAV 无损录制为 16-bit 单声道 PCM（约 88 KB/s @ 44.1 kHz、96 KB/s @ 48 kHz），不支持码率选择；到达时长上限自动结束并保存依赖录音服务的计时轮询（约 200ms 粒度）。
- 播放页波形为横向滚动视图，支持自动跟随与点击跳转，暂不支持在播放页拖动波形定位；列表卡片内嵌波形为整段展示，不支持横向滚动。
- 录音文件仅保存在应用专属目录，卸载应用会一并删除；不声明 `READ/WRITE_EXTERNAL_STORAGE`。
- 时长通过 `MediaMetadataRetriever` 探测，个别损坏文件探测失败时列表显示 `00:00`；播放页以播放器实际时长为准。
- fastlane 商店元数据已就绪但尚未发布到任何应用商店；按要求不做账号 / 云同步 / AI 转写 / 通话录音。
- API < 26 传统图标外观仅由资源检查覆盖；未在真机及国产 ROM 上验收后台限制。

## 后续可做

- [x] 音频焦点与耳机拔出处理（播放暂停 / 录音避让）
- [x] 导入外部音频（SAF 文件选择器，多格式入库）
- [x] 录音另存与批量导出（SAF 保存文件 / 选择文件夹，无需存储权限）
- [ ] 真机验收：通知栏动作按钮实际点击、熄屏长时录制与 Doze、不同国产 ROM 后台限制
- [ ] 小屏（720p 及以下）布局复查（需设备或模拟器）
- [x] zh/en i18n
- [x] 应用商店 / F-Droid 元数据
- [x] 版本与变更日志自动化（构建前 `verifyReleaseMetadata` 校验文案、fastlane 元数据与 CHANGELOG）
- [x] 桌面小组件（「快速录音」快捷入口，点击打开录音页）
- [x] 列表内直接播放（卡片播放 / 暂停 / 重播 + 卡片内波形、进度与时长）
- [x] 波形回放（录制时波形存 `.wave` 伴随文件，列表与播放页按进度高亮；无波形音频显示示意波形）
- [ ] 列表内播放与波形回放的上机实测：卡片播放按钮实际点击与读屏播报、播放 / 暂停 / 重播 / 切换录音、播放中切后台 / 进播放页 / 重命名 / 删除自动停止、音频焦点与来电打断、真实波形外观与导入音频示意波形、全屏播放页与列表卡片波形点击 / 拖动定位的实际手感（需设备或模拟器）
- [x] 推送到 CNB（2026-12-30 起每轮改动验证后自动 push 到 `origin main`）
- [ ] 本轮 [Unreleased] 改动的上机实测：播放 / 录音音频焦点与耳机拔出、英文界面及按应用语言切换（需设备或模拟器）
- [x] 录制可靠性：焦点丢失自动暂停提示、进程中断保留临时文件并可恢复 / 清理
- [x] 录制中标记（书签）与回放页跳转、按选区裁剪另存新文件（M4A，纯本地）
- [x] 录音页剩余存储提示（低于 500 MB 提醒）
- [x] 设置页（录音质量 / 单条时长上限）与播放页波形横向滚动（第十轮完成）
- [ ] 设置页、波形滚动与多选批量删除的上机实测：设置页选择质量 / 时长并重启后保持、高音质录音码率变化、到达时长上限自动结束并保存、播放页波形横向滚动与自动跟随 / 点击跳转 / 标记刻度滚动、列表内嵌波形点击拖动仍正常、多选进入 / 全选与搜索过滤 / 批量删除二次确认与结果提示（需设备或模拟器）
- [ ] 录制可靠性、标记与裁剪的上机实测：录音焦点被来电抢占自动暂停与提示、通知栏焦点暂停副标题、杀进程后启动弹出恢复 / 清理弹层并验证恢复或清理结果、新录音避开草稿标题、录音中打标记并在播放页点胶囊跳转、裁剪选区波形高亮与新文件时长 / 命名 / 波形 / 标记、剩余存储显示与低空间警示（需设备或模拟器）
- [x] 录音格式（M4A / WAV 无损）与采样率（44.1 / 48 kHz）选择、WAV 无损录制与 WAV 裁剪（第十一轮完成）
- [ ] 录音格式 / 采样率与 WAV 录制、WAV 裁剪的上机实测：设置页选择 WAV 或 48 kHz 并重启后保持、WAV 录音可入库并在列表 / 播放页正常播放且时长正确、48 kHz M4A 新录音采样率变化、导入 PCM WAV 与 WAV 录音裁剪后新文件扩展名 / 时长 / 可播放、导入 MP3 / FLAC 裁剪提示不支持（需设备或模拟器）
- [x] 录音列表排序、收藏星标与「全部 / 收藏」筛选、最近删除回收站（第十二轮完成）
- [ ] 列表排序、收藏与最近删除的上机实测：排序胶囊与下拉菜单切换并重启保持、卡片更多菜单收藏 / 取消收藏与标题星标、全部 / 收藏筛选与搜索排序叠加及空状态引导、全选遵循筛选、删除后工具栏出现「最近删除 (N)」、弹层恢复（含重名加后缀）/ 彻底删除 / 清空二次确认与结果提示、超过 30 天条目刷新后自动清理（需设备或模拟器）
- [x] CI 流水线与 Kover 覆盖率门槛：推送与 PR 双流水线运行单测 / 构建 / ktlint / Kover 报告与 17% 行覆盖率门槛，README 新增「CI 与覆盖率」章节，`docs/ENGINEERING.md` 同步基线（2027-01-01）
- [ ] CNB 服务端实跑验证：推送 `main` 的 `build-and-test`（含 Kover 报告与门槛）与 `sync-to-github`、向 `main` 提 PR 的 `pull-request-check` 在 CNB 的 Docker 构建镜像内实际跑通（本机只执行过同样的 Gradle 命令，未在 CNB 服务端触发）

## 验证记录

### 已实测

- [x] JVM 单元测试 93 项全部通过（领域层、`FileRecordingStore`、`RecordingsViewModel`、`PlayerViewModel`），`:app:assembleDebug` 通过（debug APK 约 10.5 MB，`versionName 0.2.1` / `versionCode 3`）
- [x] 2026-12-28，Android 16（API 36）模拟器 `emulator-5554`：核心链路（权限引导、录音 / 暂停 / 继续 / 结束保存、后台与熄屏约 4 秒继续录制、前台服务与通知、列表、自动播放 / 暂停 / 1.5× 倍速、重命名、分享面板、删除二次确认与空状态、通知点击回到录音页）
- [x] 2026-12-28，同模拟器浅色 / 深色截图：无权限引导、空闲首页、录音中、暂停、停止后回空闲、文件列表、播放中 / 播放完成 / 倍速 1.5× 高亮、重命名弹层（含输入法弹起）
- [x] 2026-12-28，同模拟器列表搜索与重命名校验：搜索过滤、计数胶囊「找到 1 条录音」、清除按钮保留键盘、输入法「搜索」键收起键盘、非法名称 `a/b` 内联错误
- [x] 2026-12-29，独立新建的 Android 16（API 36）AVD（`emulator-5556`，1080×2400，后续修复完成后重新安装复核）：
  - 空闲首页、开始录音 → 录音中（计时「已录制 00:16」朗读文本、暂停 / 结束并保存按钮带 `content-desc`）→ 结束并保存回到空闲并重新入库
  - 文件列表与计数胶囊「共 N 条录音」；清除搜索后列表恢复且键盘保持；输入法「搜索」键收起键盘
  - 搜索无结果（修复后）：「没有找到匹配的录音」「换个关键词试试」位于键盘上方可见区域；深色模式下「找到 0 条录音」胶囊与清除按钮正常
  - 重命名弹层：输入法「完成」提交非法名称 `a/b`，弹层保持打开并显示内联错误「名称不能包含 / \ : * ? < > | 等字符」
  - 删除二次确认弹层、确认删除后计数更新；连续删除至空库显示「暂无录音」与引导文案
  - 浅色播放页：自动播放、拖动进度条到 01:49、返回按钮 `content-desc=返回`、播放按钮 `content-desc=暂停`、三张操作卡片
  - `open_recorder`：播放页打开时发送 `--ez open_recorder true` 关闭播放页并切回录音页；切到「文件」页签后切换深色模式、旋转屏幕重建 Activity 仍停留在「文件」页签
  - 深色模式抽查：文件列表卡片与日期对比度正常
  - 系统字体 1.3×：录音页计时不截断、提示正常换行，文件页卡片与播放页三张操作卡片完整可见
  - 无障碍节点：更多操作 / 清除搜索 / 返回 / 开始录音 / 暂停 均带 `content-desc` 且热区 ≥ 48dp；底部页签节点 `selected` 状态可读
- [x] 2026-12-29 修复后重新构建：`:app:testDebugUnitTest` 93 项通过、`:app:assembleDebug` 成功
- [x] 2026-12-29（[Unreleased] 音频焦点 / 多语言 / 商店元数据）：`:app:testDebugUnitTest` 101 项通过（新增播放焦点 3 项、英文日期格式 3 项、默认命名前缀 2 项），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,463,207 字节）；按要求本轮未启用模拟器 / AVD，运行期表现见下方未覆盖项
- [x] 2026-12-29（[Unreleased] 倍速记忆 / 导入外部音频）：`:app:testDebugUnitTest` 118 项通过（倍速记忆新增 3 项，导入外部音频新增 14 项：多扩展名识别、`importTitle` 保留 / 去重 / 截断 / 回退、字节复制、失败清理、多格式加载、重命名保留扩展名、ViewModel 导入状态），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,465,019 字节）；按要求未启用模拟器 / AVD，运行期表现见下方未覆盖项
- [x] 2026-12-29（[Unreleased] 另存与批量导出）：`:app:testDebugUnitTest` 121 项通过（新增 3 项：ViewModel 导出状态 / 计数 / 异常归零，`RecordingSharer.mimeTypeFor` 9 种扩展名映射），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,467,331 字节）；按要求未启用模拟器 / AVD，运行期表现见下方未覆盖项
- [x] 2026-12-29（[Unreleased] 版本与变更日志自动化）：构建日志出现 `:app:verifyReleaseMetadata` 与 `Release metadata OK: 0.0.1 (1), 90 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；`:app:testDebugUnitTest` 121 项通过、`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,467,331 字节）；临时移走 `fastlane/metadata/android/en-US/title.txt` 复测，构建按预期中止并列出 `missing fastlane file: fastlane/metadata/android/en-US/title.txt`，已还原；按要求未启用模拟器 / AVD
- [x] 2026-12-29（[Unreleased] 桌面小组件）：`:app:testDebugUnitTest` 121 项通过、`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,469,521 字节），`verifyReleaseMetadata` 输出 `93 zh/en strings in sync`；用 `aapt2 dump xmltree` 确认 APK 清单已注册 `com.zenkit.recorder.widget.RecorderWidgetProvider`（`APPWIDGET_UPDATE` + `android.appwidget.provider` 元数据）；按要求未启用模拟器 / AVD，小组件实际显示与点击跳转见下方未覆盖项
- [x] 2026-12-30（[Unreleased] 健壮性与边界）：`:app:testDebugUnitTest` 149 项通过（新增 28 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,469,521 字节），`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 93 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；`AndroidAudioPlayer` 音量复位与焦点释放、文件页 `rememberSaveable` 重建恢复仅编译与单测覆盖，未上机
- [x] 2026-12-30（[Unreleased] 健壮性与边界 · 第二轮）：`:app:testDebugUnitTest` 180 项通过（新增 31 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,469,521 字节），`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 93 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；`RecordingService` 复用复位与空闲 `ACTION_STOP`、导出失败清理空文档、弹层防连点与播放页弹层重建保持仅编译与单测覆盖，未上机
- [x] 2026-12-30（[Unreleased] 健壮性与边界 · 第三轮）：`:app:testDebugUnitTest` 213 项通过（新增 33 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,469,521 字节），`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 93 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；协程取消透传与导入 / 导出取消收尾仅单测覆盖，未上机
- [x] 2026-12-30（[Unreleased] 健壮性与边界 · 第四轮）：`:app:testDebugUnitTest` 221 项通过（新增 8 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,469,521 字节），`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 93 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；播放页弹层迁入 ViewModel 后旋转保持 / 进程重建不残留、批量导出取消即停、导入取消不落库仅编译与单测覆盖，未上机
- [x] 2026-12-30（[Unreleased] 健壮性与边界 · 第五轮）：`:app:testDebugUnitTest` 223 项通过（新增 2 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,469,521 字节），`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 93 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；存储改在 IO 线程执行由线程断言单测覆盖，真机卡顿改善程度未上机
- [x] 2026-12-30（[Unreleased] 健壮性与边界 · 第六轮）：`:app:testDebugUnitTest` 236 项通过（新增 13 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,469,521 字节），`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 93 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；本轮仅补 `RecordingsViewModel` 导入 / 导出契约单测，未改动生产代码
- [x] 2026-12-30（[Unreleased] 列表内播放与波形回放）：`:app:testDebugUnitTest` 278 项通过（新增 42 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,533,057 字节），`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 97 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；列表内播放与波形回放仅编译、单测与 ktlint 覆盖，未启用模拟器 / 真机，运行期表现见下方未覆盖项
- [x] 2026-12-30（[Unreleased] 波形点击 / 拖动定位 · 第八轮）：`:app:testDebugUnitTest` 285 项通过（新增 7 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.1` / `versionCode 1`，debug APK 11,533,057 字节），`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.1 (1), 97 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；波形手势、拖动预览与松手定位仅编译、单测与 ktlint 覆盖，未启用模拟器 / 真机，运行期表现见下方未覆盖项
- [x] 2026-12-30（[Unreleased] 录制可靠性 / 标记与裁剪 / 剩余存储 · 第九轮，版本 0.0.2）：`:app:testDebugUnitTest` 355 项通过（新增 70 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.2` / `versionCode 2`，debug APK 11,129,674 字节），`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.2 (2), 124 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；录音焦点丢失提示、未完成录音恢复 / 清理弹层、录制中标记与回放跳转、按选区裁剪输出、剩余存储提示仅编译、单测与 ktlint 覆盖，按要求未启动模拟器 / 真机，运行期表现见下方未覆盖项
- [x] 2026-12-31（[Unreleased] 设置页 / 波形横向滚动 / 多选批量删除 · 第十轮，版本 0.0.3）：`:app:testDebugUnitTest` 378 项通过（新增 23 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.3` / `versionCode 3`，debug APK 11,206,782 字节），`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.3 (3), 149 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；设置页（录音质量 / 单条时长上限）、播放页波形横向滚动、列表多选与批量删除均为纯代码改动，按要求未启动模拟器 / 真机，运行期验收项见下方「尚未覆盖」与 `docs/MANUAL_ACCEPTANCE.md` 第 18–20 节
- [x] 2026-12-31（[Unreleased] 录音格式 / 采样率与 WAV 录制、WAV 裁剪 · 第十一轮，版本 0.0.4）：`:app:testDebugUnitTest` 396 项通过（新增 18 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.4` / `versionCode 4`，debug APK 11,210,502 字节），`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.4 (4), 157 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；录音格式与采样率设置、WAV 无损录制与 WAV 裁剪均为纯代码改动，按要求未启动模拟器 / 真机，运行期验收项见下方「尚未覆盖」与 `docs/MANUAL_ACCEPTANCE.md` 第 21–22 节
- [x] 2026-12-31（[Unreleased] 列表排序 / 收藏筛选 / 最近删除 · 第十二轮，版本 0.0.5）：`:app:testDebugUnitTest` 432 项通过（新增 36 项，0 失败 / 跳过），`:app:assembleDebug` 成功（`versionName 0.0.5` / `versionCode 5`，debug APK 11,290,166 字节），`:app:ktlintCheck` 通过，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.5 (5), 187 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；列表排序、收藏星标与筛选、最近删除回收站均为纯代码改动（界面在文件页工具栏新增排序 / 筛选 / 回收站入口），按要求未启动模拟器 / 真机，运行期验收项见下方「尚未覆盖」与 `docs/MANUAL_ACCEPTANCE.md` 第 23–25 节
- [x] 2027-01-01（[Unreleased] CI 与覆盖率铺设 · 第十三轮，版本 0.0.6）：`:app:testDebugUnitTest` 432 项通过（本轮未新增单测，0 失败 / 跳过，19 个测试类），`:app:assembleDebug` 成功（`versionName 0.0.6` / `versionCode 6`，debug APK 11,290,170 字节），`:app:ktlintCheck` 通过，`:app:koverXmlReportDebug` 报告行覆盖率 21.41%（1239 / 5787；指令 18.28%、分支 25.83%、方法 35.47%、类 47.62%），`:app:koverVerifyDebug` 通过 17% 行覆盖率门槛，`verifyReleaseMetadata` 输出 `Release metadata OK: 0.0.6 (6), 187 zh/en strings in sync, fastlane metadata for zh-CN/en-US present, CHANGELOG sections present`；本机只执行了与 CI 相同的 Gradle 命令（附 `-PzenkitCommonPath` 源码联调），未在 CNB 服务端 Docker 镜像触发流水线，按要求未启动模拟器 / 真机

### 尚未覆盖（未能验证，不视为已完成）

逐条验收步骤见 `docs/MANUAL_ACCEPTANCE.md`。

- [ ] Snackbar 外观（测试 AVD 客户机时钟约 30× 快，Snackbar 停留时间过短未能截到）
- [ ] 触感反馈手感、按压回弹 / 入场 / 转场中间帧（需真机或多帧录屏）
- [ ] 通知栏「暂停 / 继续」「结束并保存」按钮实际点击（0.1.0 仅确认动作与 `PendingIntent` 已注册）
- [ ] 2.0× 倍速与播放结束重播按钮外观、重命名「完成」键提交成功路径的界面确认（本轮只验了非法名称内联错误）
- [ ] 深色模式完整链路（本轮只抽查文件列表与搜索无结果）、小屏（720p 及以下）布局、API < 26 传统图标外观
- [ ] 音频焦点与耳机拔出 / 蓝牙断开的运行期行为（播放暂停与短暂打断后自动恢复、压低音量、录音被抢占自动暂停）——本轮只有单测与编译覆盖
- [ ] 英文界面实际显示、英文默认录音名与日期格式、Android 13+ 按应用语言切换——本轮未上机
- [ ] 导入外部音频的系统文件选择器、文件复制入库、导入中进度与结果提示——本轮只有单测与编译覆盖
- [ ] 另存到… / 全部导出到文件夹的系统保存与选目录界面、文件写入与提示——本轮只有单测与编译覆盖
- [ ] 倍速记忆跨录音重开后的实际生效路径（打开任意录音自动沿用上次倍速）——本轮只有单测与编译覆盖
- [ ] 桌面小组件添加到桌面后的实际显示（浅色 / 深色外观、2×1 尺寸与调整大小）以及点击打开录音页并关闭播放页——本轮只有编译覆盖，未上机
- [ ] fastlane 元数据被 F-Droid 等商店实际解析（需发布流程）
- [ ] 播放页重命名 / 删除弹层旋转或重建后保持打开、服务实例被新 `ACTION_START` 复用后正常开始录音、导出失败不留空文档、弹层提交后连点不重复执行——本轮只有编译与单测覆盖
- [ ] 导入 / 导出进行中被取消（退出页面、配置重建）后状态复位、不弹出错误结果——只有单测覆盖
- [ ] 播放页弹层在旋转 / 深色切换后保持打开，且进程被杀重建、重新打开另一条录音后不再弹出残留弹层；批量导出中途取消后不再创建剩余文档——只有编译与单测覆盖
- [ ] 大文件库（上百条录音）打开文件页 / 重命名 / 导入时的主线程流畅度（存储已移到 IO 线程，仅单测线程断言覆盖）
- [ ] 列表内播放的真机 / 模拟器行为：卡片播放按钮外观与读屏描述、播放 / 暂停 / 重播 / 切换录音时的听感与进度刷新、播完自动停在结尾、点别的播放按钮立即切换、点击卡片进入全屏播放页时列表播放停止、切到后台（`ON_STOP`）或离开文件页自动停止、重命名 / 删除正在播放的录音时停止、来电 / 其他应用抢占音频焦点时暂停与恢复、与录音页同时录音时焦点/录音互斥实际表现——只有单测与编译覆盖
- [ ] 波形回放的真机 / 模拟器行为：新录一条录音后停止保存是否生成 `.wave`（列表与播放页显示录制时真实波形而不是示意波形）、导入音频与旧录音是否显示示意波形、波形已播 / 未播高亮是否随进度推进、重命名 / 删除后 `.wave` 同步处理、`.wave` 不出现在列表中、不同屏幕宽度与系统字体下 64 格波形的显示效果——只有单测与编译覆盖
- [ ] 波形点击 / 拖动定位的真机 / 模拟器行为：全屏播放页点击波形不同位置是否跳到对应时间、拖动时波形高亮与左侧时间是否实时显示目标位置、松手后是否从该位置继续播放（播放中不中断、暂停时保持暂停、播完后拖动再点播放从新位置开始）、位置对应的实际听感是否准确；列表卡片波形点击 / 拖动跳转、拖动时卡片时间显示目标位置、播放 / 暂停状态保持；波形区手势与 `LazyColumn` 纵向滚动、卡片点击进入播放页之间是否冲突，列表内 36dp 波形触控高度是否好按——只有单测与编译覆盖
- [ ] 录音焦点丢失提示的运行期表现：来电或其他应用占用音频焦点时录音自动暂停、录音页提示切换为焦点暂停文案、通知栏副标题显示焦点暂停说明、焦点恢复后需手动点「继续」才续录、手动继续后提示恢复正常——只有单测与编译覆盖
- [ ] 未完成录音恢复的运行期表现：录音中强杀进程或服务被系统销毁后 `.part` 与 `.wave` 保留（不生成坏文件）、下次启动弹出恢复 / 清理弹层、点「恢复」后录音入库且可播放、点「清理」后临时文件删除、恢复失败时临时文件保留、新录音不被草稿标题顶名——只有单测与编译覆盖
- [ ] 录制中标记与回放跳转的运行期表现：录音 / 暂停时「标记」按钮外观与可点状态、生成 `.marks` 随保存 / 重命名 / 删除 / 恢复 / 清理同步处理、播放页波形标记刻度与可滚动胶囊、点击胶囊跳到对应位置的听感与位置准确性、导入音频无标记时不显示标记区——只有单测与编译覆盖
- [ ] 按选区裁剪的运行期表现：播放页「裁剪」入口、弹层 `RangeSlider` 拖动、波形选区高亮、开始 / 结束 / 保留时长文案实时更新、选区不足 1 秒提示、非 M4A 导入音频提示不支持、裁剪后生成「原名 (剪辑)」新文件且原录音保留、新文件时长 / 播放 / 波形 / 标记正确、列表刷新出现新文件——只有单测与编译覆盖
- [ ] 剩余存储提示的运行期表现：录音页说明卡片「可用存储」显示实际可用空间、保存后刷新、模拟低存储（或小分区设备）时错误色与低空间提示、查询失败时不显示该行——只有单测与编译覆盖
- [ ] 设置页的运行期表现：设置页签显示与切换、质量 / 时长选择即时高亮并在重启后保持、高音质（192 kbps）新录音码率变化、录到时长上限自动结束保存并提示、改回「不限」不再自动停止、关于卡片版本号与文案——只有单测与编译覆盖
- [ ] 播放页波形横向滚动的运行期表现：波形宽于视口可横向滚动、播放时自动跟随使当前进度居中、手动滑动后播放恢复跟随、点击波形跳转到对应时间、标记刻度随内容滚动、播放结束停在末尾与重播回到开头、列表内嵌波形保持整段点击 / 拖动定位——只有单测与编译覆盖
- [ ] 多选与批量删除的运行期表现：标题栏「选择」与长按进入多选、选择圆圈与高亮边框、全选 / 取消全选遵循搜索过滤、批量删除确认弹层与删除条数提示、空选择删除按钮不可用、进入多选自动停止列表内播放、隐藏「更多」菜单与「全部导出」——只有单测与编译覆盖
- [ ] 录音格式 / 采样率与 WAV 录制、WAV 裁剪的运行期表现：设置页「录音格式」「采样率」选择即时高亮并在重启后保持、WAV 无损录音生成 `.wav` 且列表 / 播放页时长与播放正常、48 kHz M4A 新录音采样率变化、WAV 录音与导入 PCM WAV 可裁剪并输出「原名 (剪辑).wav」（时长 / 大小 / 可播放正确）、导入 MP3 / FLAC 或非 PCM WAV 提示不支持——只有单测与编译覆盖
- [ ] 列表排序 / 收藏筛选 / 最近删除的运行期表现：排序胶囊与下拉菜单切换后列表顺序正确且重启保持、卡片「更多」菜单收藏 / 取消收藏与标题星标、「全部 / 收藏」筛选与搜索 / 排序叠加、收藏为空时的引导文案、全选遵循筛选、删除后工具栏出现「最近删除 (N)」且弹层列出删除时间 / 时长 / 大小、恢复（重名加后缀）/ 彻底删除 / 清空二次确认与结果提示、超过 30 天条目刷新后自动清理——只有单测与编译覆盖
- [ ] CNB 服务端流水线实跑：`main.push` 的 `build-and-test`（含 `:app:koverXmlReportDebug` / `:app:koverVerifyDebug`）与 `sync-to-github`、PR 的 `pull-request-check`（确认不引用密钥、不同步 GitHub）——本机只运行过相同的 Gradle 命令且使用 `-PzenkitCommonPath` 本地源码联调，未在 CNB 服务端 Docker 镜像中触发
- [ ] 真机及国产 ROM 验收（后台限制、Doze）
