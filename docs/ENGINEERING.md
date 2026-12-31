# 工程化基线（ZenKit Recorder）

更新于 2027-01-01。记录本仓 CI、测试、覆盖率与静态检查的现状，作为后续趋势对比的基线。

构建环境：Gradle `9.8.2`、AGP `9.4.1`、Kotlin `2.4.21`、JVM `17`。

## CI（CNB）

`.cnb.yml` 在 `main.push` 下包含 `build-and-test` 与 `sync-to-github`，在 `main.pull_request` 下包含 `pull-request-check`：

- `main.push`：`build-and-test` 运行单测、构建 debug APK、ktlint 检查、Kover XML 报告与覆盖率门槛验证；全部通过后由 `sync-to-github` 同步到 GitHub 同名仓库。
- `main.pull_request`：PR 创建、重新打开或源分支推送时触发 `pull-request-check`，运行同样的单测、构建、ktlint 与覆盖率检查；不引用密钥仓库、不同步 GitHub。
- 此前用于占位的 `recorder-skeleton-check`（push）与 `recorder-pr-skeleton-check`（PR）两项脚手架校验作业已由真实构建作业取代并移除。
- 构建环境：`ci/android.Dockerfile`（`eclipse-temurin:17-jdk-jammy` + Android cmdline-tools + `platforms;android-37.0`、`build-tools;36.0.0`、`platform-tools`），由 CNB 的 `docker.build` 构建并缓存。
- 公共库：通过 JitPack 坐标 `com.github.h1s97x:common:v0.1.0` 解析（首次需要联网），`settings.gradle.kts` 将 JitPack 仓库放在首位，避免其他镜像源抢先解析 `com.github.h1s97x` 坐标；本地如需源码联调，仍可通过 `-PzenkitCommonPath=<zenkit-common 目录>` 走 composite build。
- 命令（`build-and-test` 与 `pull-request-check` 相同）：

  ```bash
  chmod +x ./gradlew
  ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck \
    :app:koverXmlReportDebug :app:koverVerifyDebug \
    --no-daemon --console=plain
  ```

- Gradle 缓存：声明 `gradle:/root/.gradle:copy-on-write` 数据卷。

## 本地基线（2027-01-01）

- `:app:testDebugUnitTest`：19 个测试类、432 项单元测试全部通过（0 失败 / 0 错误 / 0 跳过）。
- `:app:assembleDebug`：构建成功，产物 `app/build/outputs/apk/debug/app-debug.apk`（0.0.6，11,290,170 字节）。
- `:app:ktlintCheck`：主源码、单测源码与 Kotlin 脚本均通过，0 项告警。
- `:app:koverVerifyDebug`：通过行覆盖率不低于 17% 的门槛校验。
- 本地命令：`./gradlew :app:testDebugUnitTest :app:assembleDebug :app:ktlintCheck :app:koverXmlReportDebug :app:koverVerifyDebug`（本地源码联调追加 `-PzenkitCommonPath=<zenkit-common 目录>`；未运行 `gradlew --stop`）。

## 覆盖率（Kover）

- 已接入 Kover Gradle 插件 `0.9.11`（`org.jetbrains.kotlinx.kover`，Apache-2.0）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未新增运行时依赖。
- 最低门槛：`app/build.gradle.kts` 中为 `debug` 变体配置 Kover `verify` 规则 `minBound(17)`（默认 `CoverageUnit.LINE`、`AggregationType.COVERED_PERCENTAGE`），即 `:app` debug 变体行覆盖率不得低于 17%；低于门槛时 `:app:koverVerifyDebug` 失败。该任务已纳入 CNB 的 `main.push` 与 `main.pull_request` 流水线。
- 生成报告：

  ```bash
  ./gradlew :app:koverHtmlReportDebug :app:koverXmlReportDebug
  ```

  报告位置：`app/build/reports/kover/htmlDebug/index.html`、`app/build/reports/kover/reportDebug.xml`（JaCoCo 兼容格式）。报告与验证任务会自动触发该构建变体的单元测试。
- 基线（2027-01-01，`:app` debug 变体，19 个测试类 432 项 JVM 单元测试）：

  | 指标 | 已覆盖 / 总数 | 覆盖率 |
  | --- | --- | --- |
  | 行（LINE） | 1239 / 5787 | 21.41% |
  | 指令（INSTRUCTION） | 10195 / 55758 | 18.28% |
  | 分支（BRANCH） | 734 / 2842 | 25.83% |
  | 方法（METHOD） | 282 / 795 | 35.47% |
  | 类（CLASS） | 90 / 189 | 47.62% |

- 说明：当前只统计本地 JVM 单元测试（不含 `androidTest` / 真机插桩测试），统计范围包含 Compose UI、依赖 `Context` / `ContentResolver` / `AudioRecord` / `MediaRecorder` 的实现与 `BuildConfig` 等。行覆盖率门槛 17% 按当前 21.41% 基线设置，留出约 4.4 个百分点波动余量，用于防止覆盖率回退。各包行覆盖率：`domain.recording` 96.0%（436 / 454）、`data` 46.7%（302 / 646）、`player` 27.3%（138 / 506）、`files` 25.5%（326 / 1280）、`settings` 7.4%（13 / 175）、`recorder` 1.7%（14 / 842）、`ui` 0.7%（10 / 1491）、`ui.theme` / `navigation` / `widget` 与根包（`AppContainer` / `BuildConfig` 等）0%；未覆盖行主要集中在 Compose 界面、录音前台服务与 `AudioRecord` / `MediaRecorder` 引擎、依赖 `Context` / `SharedPreferences` 的存储实现及桌面小组件，纯 JVM 单测无法触达；如需继续提升需引入 Robolectric 或仪器化测试。

## 静态检查（ktlint）

- 已接入 ktlint Gradle 插件 `15.0.1`（`org.jlleitschuh.gradle.ktlint`，使用插件默认 ktlint `1.5.0`）：版本写在 `gradle/libs.versions.toml`，根 `build.gradle.kts` 声明 `apply false`，`app/build.gradle.kts` 应用插件；未额外接入 detekt。
- 配置（根 `.editorconfig`）：采用 `ktlint_code_style = intellij_idea` 对齐现有写法；`ktlint_function_naming_ignore_when_annotated_with = Composable` 允许 Compose 组件首字母大写；关闭当前代码未遵循的规则：`argument-list-wrapping`、`class-signature`、`comment-wrapping`、`condition-wrapping`、`function-signature`、`multiline-if-else`、`statement-wrapping`、`trailing-comma-on-declaration-site`。其余规则全部启用。
- 为通过检查只做了不改变语义的格式化修正：主源码：`AudioRecorderEngine.kt` 注释前补空行，`RecordingsViewModel.kt` 私有字段 `_all` 更名为 `_recordings` 以匹配公开属性命名，`RecorderApp.kt`、`RecorderScreen.kt`、`RecorderControls.kt` 转场表达式拆为局部变量以符合换行规则，`RecorderIcons.kt` 枚举项改为逐行，移除 3 个未使用 import；单测：4 个测试文件调整 import 排序。
- 当前基线：`./gradlew :app:ktlintCheck` **0 项告警**；已纳入 CNB 的 `build-and-test` 与 `pull-request-check` 流水线。
- 后续可逐步开启上述关闭的规则并在 CI 中收紧，不建议使用 `ignoreFailures` 掩盖新告警。
