package com.zenkit.recorder.domain.recording

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class NameError { BLANK, TOO_LONG, ILLEGAL_CHARACTER, DUPLICATE }

sealed interface NameValidation {
    data class Valid(val title: String) : NameValidation
    data class Invalid(val error: NameError) : NameValidation
}

/** Naming rules for recordings: default names, validation, de-duplication and extension handling. */
object RecordingNaming {
    const val EXTENSION = ".m4a"
    const val MAX_TITLE_LENGTH = 60
    const val DEFAULT_PREFIX = "录音"
    const val DEFAULT_IMPORT_PREFIX = "导入"

    /** Extensions accepted in the recording library (recorded `.m4a` plus imported audio). */
    val AUDIO_EXTENSIONS = listOf(".m4a", ".mp3", ".wav", ".ogg", ".flac", ".aac", ".amr", ".opus", ".3gp")

    /** Extensions the trimmer can cut without re-encoding (AAC in MPEG-4 plus PCM WAV). */
    val TRIMMABLE_EXTENSIONS = listOf(".m4a", ".wav")

    private val ILLEGAL_CHARS = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')
    private val STAMP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", Locale.ROOT)

    /** Default title such as `录音_20261228_163000`; [prefix] lets callers localize the leading word. */
    fun defaultTitle(
        timestampMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        prefix: String = DEFAULT_PREFIX,
    ): String {
        val stamp = STAMP_FORMAT.format(Instant.ofEpochMilli(timestampMillis).atZone(zone))
        return "${prefix}_$stamp"
    }

    fun isAudioFile(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return AUDIO_EXTENSIONS.any { lower.endsWith(it) }
    }

    /** Whether the trimmer accepts [fileName] (case-insensitive extension match). */
    fun isTrimmable(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return TRIMMABLE_EXTENSIONS.any { lower.endsWith(it) }
    }

    /** Extension of a library file (lowercased), falling back to [EXTENSION] for unknown names. */
    fun extensionFor(fileName: String?): String {
        val lower = fileName?.lowercase().orEmpty()
        return AUDIO_EXTENSIONS.firstOrNull { lower.endsWith(it) } ?: EXTENSION
    }

    fun titleFor(fileName: String): String {
        val extension = AUDIO_EXTENSIONS.firstOrNull { fileName.lowercase().endsWith(it) }
        return if (extension != null && fileName.length > extension.length) {
            fileName.dropLast(extension.length)
        } else {
            fileName
        }
    }

    fun fileNameFor(title: String, extension: String = EXTENSION): String = title + extension

    /** Title for an imported file: keeps the source file name when valid, otherwise falls back to [prefix]. */
    fun importTitle(
        displayName: String?,
        timestampMillis: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        prefix: String = DEFAULT_IMPORT_PREFIX,
        existingTitles: Set<String> = emptySet(),
    ): String {
        val cleaned = displayName
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.trim()
            .orEmpty()
        val extension = AUDIO_EXTENSIONS.firstOrNull { cleaned.lowercase().endsWith(it) }
        val raw = if (extension != null) cleaned.dropLast(extension.length) else cleaned.substringBeforeLast('.', cleaned)
        val candidate = raw.trim().take(MAX_TITLE_LENGTH).trim()
        val base = if (candidate.isNotEmpty() && validate(candidate) is NameValidation.Valid) {
            candidate
        } else {
            defaultTitle(timestampMillis, zone, prefix)
        }
        return uniqueTitle(base, existingTitles)
    }

    /** Returns [base] if free, otherwise `base (2)`, `base (3)` ... trimming [base] so the result stays within [MAX_TITLE_LENGTH]. */
    fun uniqueTitle(base: String, existingTitles: Set<String>): String {
        if (base !in existingTitles) return base
        var index = 2
        while (true) {
            val suffix = " ($index)"
            val trimmedBase = base.take((MAX_TITLE_LENGTH - suffix.length).coerceAtLeast(0)).trimEnd()
            val candidate = "$trimmedBase$suffix"
            if (candidate !in existingTitles) return candidate
            index++
        }
    }

    /**
     * Title for a trimmed copy of [base]: `base (suffix)`, then `base (suffix 2)` ... keeping the
     * result within [MAX_TITLE_LENGTH]. [base] is trimmed from the end if needed.
     */
    fun trimTitle(base: String, suffix: String, existingTitles: Set<String>): String {
        var index = 1
        while (true) {
            val tag = if (index == 1) " ($suffix)" else " ($suffix $index)"
            val trimmedBase = base.take((MAX_TITLE_LENGTH - tag.length).coerceAtLeast(0)).trimEnd()
            val candidate = "$trimmedBase$tag"
            if (candidate !in existingTitles) return candidate
            index++
        }
    }

    fun validate(
        raw: String,
        existingTitles: Set<String> = emptySet(),
        currentTitle: String? = null,
    ): NameValidation {
        val title = raw.trim()
        if (title.isEmpty()) return NameValidation.Invalid(NameError.BLANK)
        if (title.length > MAX_TITLE_LENGTH) return NameValidation.Invalid(NameError.TOO_LONG)
        if (title == "." || title == "..") return NameValidation.Invalid(NameError.ILLEGAL_CHARACTER)
        if (title.any { it in ILLEGAL_CHARS || it.isISOControl() }) {
            return NameValidation.Invalid(NameError.ILLEGAL_CHARACTER)
        }
        if (title != currentTitle && title in existingTitles) {
            return NameValidation.Invalid(NameError.DUPLICATE)
        }
        return NameValidation.Valid(title)
    }
}
