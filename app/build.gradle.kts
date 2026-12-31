import java.io.File

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kover)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "com.zenkit.recorder"
    compileSdk {
        version = release(37) {
            minorApiLevel = 0
        }
    }

    defaultConfig {
        applicationId = project.property("APP_ID").toString()
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = project.property("VERSION_CODE").toString().toInt()
        versionName = project.property("VERSION_NAME").toString()
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kover {
    reports {
        variant("debug") {
            verify {
                rule {
                    // 当前 JVM 单测行覆盖率基线约 21.4%（1239 / 5787 行），门槛设为 17% 行覆盖率（留约 4.4 个百分点余量），防止覆盖率回退
                    minBound(17)
                }
            }
        }
    }
}

dependencies {
    implementation(libs.bundles.compose)
    implementation(libs.bundles.lifecycle)
    implementation(libs.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.zenkit.common)

    testImplementation(kotlin("test-junit"))
    testImplementation(libs.coroutines.test)
}

// Keeps release metadata honest: every build fails fast when zh/en strings drift,
// fastlane files are missing, or CHANGELOG lacks the current version section.
val verifyReleaseMetadata by tasks.registering {
    group = "verification"
    description = "Checks zh/en string parity, fastlane metadata and CHANGELOG sections for the current version."

    val moduleDir = layout.projectDirectory.asFile
    val versionName = project.property("VERSION_NAME").toString()
    val versionCode = project.property("VERSION_CODE").toString()

    doLast {
        val problems = mutableListOf<String>()

        fun parseStrings(file: File): Map<String, String> {
            if (!file.isFile) return emptyMap()
            val entry = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            return entry.findAll(file.readText()).associate { it.groupValues[1] to it.groupValues[2] }
        }

        fun placeholders(value: String): List<String> =
            Regex("""%(\d+\$)?[sdf]""").findAll(value).map { it.value }.sorted().toList()

        val resDir = File(moduleDir, "src/main/res")
        val zhStrings = parseStrings(File(resDir, "values/strings.xml"))
        val enStrings = parseStrings(File(resDir, "values-en/strings.xml"))
        if (zhStrings.isEmpty()) problems += "values/strings.xml has no <string> entries"
        if (enStrings.isEmpty()) problems += "values-en/strings.xml has no <string> entries"
        for (key in (zhStrings.keys - enStrings.keys).sorted()) {
            problems += "string $key is missing from values-en/strings.xml"
        }
        for (key in (enStrings.keys - zhStrings.keys).sorted()) {
            problems += "string $key is missing from values/strings.xml"
        }
        for (key in zhStrings.keys intersect enStrings.keys) {
            val zh = placeholders(zhStrings.getValue(key))
            val en = placeholders(enStrings.getValue(key))
            if (zh != en) {
                problems += "string $key placeholders differ: zh=$zh en=$en"
            }
        }

        val fastlaneRoot = File(moduleDir.parentFile, "fastlane/metadata/android")
        for (locale in listOf("zh-CN", "en-US")) {
            val localeDir = File(fastlaneRoot, locale)
            val required = listOf(
                "title.txt",
                "short_description.txt",
                "full_description.txt",
                "changelogs/$versionCode.txt",
            )
            for (name in required) {
                val file = File(localeDir, name)
                val relative = file.toRelativeString(moduleDir.parentFile).replace('\\', '/')
                when {
                    !file.isFile -> problems += "missing fastlane file: $relative"
                    file.readText().isBlank() -> problems += "empty fastlane file: $relative"
                }
            }
        }

        val changelog = File(moduleDir.parentFile, "CHANGELOG.md")
        if (!changelog.isFile) {
            problems += "missing CHANGELOG.md"
        } else {
            val text = changelog.readText()
            if (!text.contains("## [Unreleased]")) problems += "CHANGELOG.md is missing the ## [Unreleased] section"
            if (!text.contains("## [$versionName]")) problems += "CHANGELOG.md is missing the ## [$versionName] section"
        }

        if (problems.isNotEmpty()) {
            throw GradleException(
                "Release metadata check failed for $versionName ($versionCode):\n" +
                    problems.joinToString("\n") { " - $it" },
            )
        }
        logger.lifecycle(
            "Release metadata OK: $versionName ($versionCode), ${zhStrings.size} zh/en strings in sync, " +
                "fastlane metadata for zh-CN/en-US present, CHANGELOG sections present",
        )
    }
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(verifyReleaseMetadata)
}
