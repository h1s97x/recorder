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

## 已知限制与降级项

- 未做列表内直接播放、波形回放、录音剪辑。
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
- [x] 推送到 CNB（2026-12-30 起每轮改动验证后自动 push 到 `origin main`）
- [ ] 本轮 [Unreleased] 改动的上机实测：播放 / 录音音频焦点与耳机拔出、英文界面及按应用语言切换（需设备或模拟器）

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
- [ ] 真机及国产 ROM 验收（后台限制、Doze）
