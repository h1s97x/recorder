package com.zenkit.recorder.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.recorder.BuildConfig
import com.zenkit.recorder.R
import com.zenkit.recorder.domain.recording.RecordingDurationLimit
import com.zenkit.recorder.domain.recording.RecordingFormat
import com.zenkit.recorder.domain.recording.RecordingQuality
import com.zenkit.recorder.domain.recording.RecordingSampleRate
import com.zenkit.recorder.ui.ZenCard
import com.zenkit.recorder.ui.mutedContentColor
import com.zenkit.recorder.ui.rememberRecorderHaptics
import com.zenkit.recorder.ui.theme.RecorderLargeShape
import com.zenkit.recorder.ui.theme.RecorderPillShape

private const val OPTIONS_PER_ROW = 3

/** Settings tab: format, sample rate, quality and duration limit for new recordings, plus an about card. */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settings.collectAsState()
    val haptics = rememberRecorderHaptics()
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            color = scheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(18.dp))

        SectionCard(title = stringResource(R.string.settings_section_recording)) {
            OptionGroup(
                title = stringResource(R.string.settings_format_title),
                hint = stringResource(R.string.settings_format_hint),
                options = RecordingFormat.entries.map { it to stringResource(formatLabelRes(it)) },
                selected = settings.format,
                onSelect = {
                    haptics.tick()
                    viewModel.setFormat(it)
                },
            )
            Spacer(Modifier.height(18.dp))
            OptionGroup(
                title = stringResource(R.string.settings_sample_rate_title),
                hint = stringResource(R.string.settings_sample_rate_hint),
                options = RecordingSampleRate.entries.map { it to stringResource(sampleRateLabelRes(it)) },
                selected = settings.sampleRate,
                onSelect = {
                    haptics.tick()
                    viewModel.setSampleRate(it)
                },
            )
            Spacer(Modifier.height(18.dp))
            OptionGroup(
                title = stringResource(R.string.settings_quality_title),
                hint = stringResource(R.string.settings_quality_hint),
                options = RecordingQuality.entries.map { it to stringResource(qualityLabelRes(it)) },
                selected = settings.quality,
                onSelect = {
                    haptics.tick()
                    viewModel.setQuality(it)
                },
            )
            Spacer(Modifier.height(18.dp))
            OptionGroup(
                title = stringResource(R.string.settings_duration_title),
                hint = stringResource(R.string.settings_duration_hint),
                options = RecordingDurationLimit.entries.map { it to durationLabel(it) },
                selected = settings.durationLimit,
                onSelect = {
                    haptics.tick()
                    viewModel.setDurationLimit(it)
                },
            )
        }

        Spacer(Modifier.height(14.dp))

        SectionCard(title = stringResource(R.string.settings_section_about)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_version),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface,
                )
                Text(
                    text = BuildConfig.VERSION_NAME,
                    style = MaterialTheme.typography.titleSmall,
                    color = mutedContentColor(),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.settings_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = mutedContentColor(),
                lineHeight = 18.sp,
            )
        }

        Spacer(Modifier.height(130.dp))
    }
}

@StringRes
private fun formatLabelRes(format: RecordingFormat): Int = when (format) {
    RecordingFormat.M4A -> R.string.settings_format_m4a
    RecordingFormat.WAV -> R.string.settings_format_wav
}

@StringRes
private fun sampleRateLabelRes(rate: RecordingSampleRate): Int = when (rate) {
    RecordingSampleRate.HZ_44100 -> R.string.settings_sample_rate_44100
    RecordingSampleRate.HZ_48000 -> R.string.settings_sample_rate_48000
}

@StringRes
private fun qualityLabelRes(quality: RecordingQuality): Int = when (quality) {
    RecordingQuality.STANDARD -> R.string.settings_quality_standard
    RecordingQuality.HIGH -> R.string.settings_quality_high
}

@Composable
private fun durationLabel(limit: RecordingDurationLimit): String =
    if (limit == RecordingDurationLimit.UNLIMITED) {
        stringResource(R.string.settings_duration_unlimited)
    } else {
        stringResource(R.string.settings_duration_minutes, limit.minutes)
    }

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column {
        Text(
            text = title,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            color = mutedContentColor(),
        )
        ZenCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RecorderLargeShape,
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun <T> OptionGroup(
    title: String,
    hint: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = scheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = mutedContentColor(),
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.chunked(OPTIONS_PER_ROW).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { (value, label) ->
                        OptionPill(
                            label = label,
                            selected = value == selected,
                            onClick = { onSelect(value) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(OPTIONS_PER_ROW - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RecorderPillShape,
        color = if (selected) scheme.primary else scheme.surfaceContainerHigh,
        border = if (selected) null else BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
        Text(
            text = label,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) scheme.onPrimary else scheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
