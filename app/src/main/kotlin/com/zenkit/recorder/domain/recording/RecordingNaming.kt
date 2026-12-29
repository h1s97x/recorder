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

    fun titleFor(fileName: String): String =
        if (fileName.endsWith(EXTENSION)) fileName.dropLast(EXTENSION.length) else fileName

    fun fileNameFor(title: String): String = title + EXTENSION

    /** Returns [base] if free, otherwise `base (2)`, `base (3)` ... */
    fun uniqueTitle(base: String, existingTitles: Set<String>): String {
        if (base !in existingTitles) return base
        var index = 2
        while (true) {
            val candidate = "$base ($index)"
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
