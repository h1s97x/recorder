package com.zenkit.recorder.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zenkit.recorder.ui.theme.RecorderCardShape
import com.zenkit.recorder.ui.theme.RecorderPillShape

val TabularNumbers: TextStyle = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun mutedContentColor(): Color = MaterialTheme.colorScheme.onSurfaceVariant

/** Hairline card outline that keeps tonal cards crisp in both light and dark themes. */
@Composable
fun subtleCardBorder(alpha: Float = 0.75f): BorderStroke =
    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha))

enum class RecorderIcon {
    MIC,
    FILES,
    PLAY,
    PAUSE,
    STOP,
    REPLAY,
    SEARCH,
    CLOSE,
    MORE,
    BACK,
    EDIT,
    DELETE,
    SHARE,
    CHECK,
    LOCK,
    INFO,
    IMPORT,
    EXPORT,
    MARK,
    TRIM,
    SETTINGS,
    SORT,
    STAR,
}

/** Hand-drawn icons on a 24dp grid so the app does not need the extended icon pack. */
@Composable
fun RecorderIconImage(
    icon: RecorderIcon,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Canvas(modifier = modifier.size(24.dp)) {
        val unit = size.minDimension / 24f
        val sw = 1.9f * unit
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(x * unit, y * unit)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, width: Float = 1.9f) {
            drawLine(tint, p(x1, y1), p(x2, y2), width * unit, StrokeCap.Round)
        }
        fun polyline(vararg pts: Float, close: Boolean = false) {
            val path = Path()
            path.moveTo(pts[0] * unit, pts[1] * unit)
            var i = 2
            while (i + 1 < pts.size) {
                path.lineTo(pts[i] * unit, pts[i + 1] * unit)
                i += 2
            }
            if (close) path.close()
            drawPath(path, tint, style = stroke)
        }

        when (icon) {
            RecorderIcon.MIC -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(9f, 3f),
                    size = Size(6f * unit, 11f * unit),
                    cornerRadius = CornerRadius(3f * unit, 3f * unit),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = p(5.5f, 7.5f),
                    size = Size(13f * unit, 9.5f * unit),
                    style = stroke,
                )
                line(12f, 17.2f, 12f, 20.8f)
                line(8.6f, 20.8f, 15.4f, 20.8f)
            }

            RecorderIcon.FILES -> polyline(
                3.6f, 19f,
                3.6f, 6.6f,
                9.2f, 6.6f,
                11.4f, 8.9f,
                20.4f, 8.9f,
                20.4f, 19f,
                close = true,
            )

            RecorderIcon.PLAY -> {
                val path = Path().apply {
                    moveTo(8.5f * unit, 5.4f * unit)
                    lineTo(19f * unit, 12f * unit)
                    lineTo(8.5f * unit, 18.6f * unit)
                    close()
                }
                drawPath(path, tint)
            }

            RecorderIcon.PAUSE -> {
                drawRoundRect(tint, p(7f, 5.5f), Size(3.6f * unit, 13f * unit), CornerRadius(1.4f * unit, 1.4f * unit))
                drawRoundRect(tint, p(13.4f, 5.5f), Size(3.6f * unit, 13f * unit), CornerRadius(1.4f * unit, 1.4f * unit))
            }

            RecorderIcon.STOP -> drawRoundRect(
                color = tint,
                topLeft = p(6.5f, 6.5f),
                size = Size(11f * unit, 11f * unit),
                cornerRadius = CornerRadius(2.4f * unit, 2.4f * unit),
            )

            RecorderIcon.REPLAY -> {
                drawArc(
                    color = tint,
                    startAngle = -50f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = p(5f, 5f),
                    size = Size(14f * unit, 14f * unit),
                    style = stroke,
                )
                polyline(16.7f, 6.7f, 16.9f, 3.3f)
                polyline(16.7f, 6.7f, 13.4f, 6.1f)
            }

            RecorderIcon.SEARCH -> {
                drawCircle(tint, radius = 6f * unit, center = p(10.5f, 10.5f), style = stroke)
                line(15.1f, 15.1f, 20f, 20f)
            }

            RecorderIcon.CLOSE -> {
                line(6.5f, 6.5f, 17.5f, 17.5f)
                line(17.5f, 6.5f, 6.5f, 17.5f)
            }

            RecorderIcon.MORE -> {
                drawCircle(tint, 1.7f * unit, p(12f, 5.5f))
                drawCircle(tint, 1.7f * unit, p(12f, 12f))
                drawCircle(tint, 1.7f * unit, p(12f, 18.5f))
            }

            RecorderIcon.BACK -> polyline(14.5f, 5.5f, 8f, 12f, 14.5f, 18.5f)

            RecorderIcon.EDIT -> {
                polyline(4.5f, 19.5f, 5.6f, 15.2f, 15.8f, 5f, 19f, 8.2f, 8.8f, 18.4f, 4.5f, 19.5f, close = true)
                line(13.8f, 7f, 17f, 10.2f)
            }

            RecorderIcon.DELETE -> {
                line(4.5f, 7f, 19.5f, 7f)
                polyline(9.5f, 7f, 9.5f, 4.5f, 14.5f, 4.5f, 14.5f, 7f)
                polyline(6.5f, 7f, 7.6f, 20f, 16.4f, 20f, 17.5f, 7f)
                line(10.2f, 10.5f, 10.2f, 16.8f, 1.7f)
                line(13.8f, 10.5f, 13.8f, 16.8f, 1.7f)
            }

            RecorderIcon.SHARE -> {
                drawCircle(tint, 2.4f * unit, p(6.2f, 12f), style = stroke)
                drawCircle(tint, 2.4f * unit, p(17f, 5.8f), style = stroke)
                drawCircle(tint, 2.4f * unit, p(17f, 18.2f), style = stroke)
                line(8.2f, 11f, 15.1f, 6.9f, 1.7f)
                line(8.2f, 13f, 15.1f, 17.1f, 1.7f)
            }

            RecorderIcon.CHECK -> polyline(5f, 12.5f, 10f, 17.5f, 19f, 7.5f)

            RecorderIcon.LOCK -> {
                drawRoundRect(
                    color = tint,
                    topLeft = p(5.2f, 10.4f),
                    size = Size(13.6f * unit, 9.6f * unit),
                    cornerRadius = CornerRadius(2.6f * unit, 2.6f * unit),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = p(8.2f, 4.4f),
                    size = Size(7.6f * unit, 10f * unit),
                    style = stroke,
                )
                drawCircle(tint, 1.35f * unit, p(12f, 15.2f))
            }

            RecorderIcon.INFO -> {
                drawCircle(tint, radius = 8.4f * unit, center = p(12f, 12f), style = stroke)
                line(12f, 11f, 12f, 16.4f)
                drawCircle(tint, 1.15f * unit, p(12f, 7.7f))
            }

            RecorderIcon.IMPORT -> {
                line(12f, 3.8f, 12f, 14.6f)
                polyline(8.1f, 10.8f, 12f, 14.8f, 15.9f, 10.8f)
                polyline(4.6f, 15.8f, 4.6f, 19.6f, 19.4f, 19.6f, 19.4f, 15.8f)
            }

            RecorderIcon.EXPORT -> {
                line(12f, 15.4f, 12f, 4.6f)
                polyline(8.1f, 8.4f, 12f, 4.4f, 15.9f, 8.4f)
                polyline(4.6f, 15.8f, 4.6f, 19.6f, 19.4f, 19.6f, 19.4f, 15.8f)
            }

            RecorderIcon.MARK -> polyline(
                7f, 4f,
                17f, 4f,
                17f, 20f,
                12f, 16.2f,
                7f, 20f,
                close = true,
            )

            RecorderIcon.TRIM -> {
                polyline(7.2f, 4.2f, 7.2f, 16.8f, 19.8f, 16.8f)
                polyline(4.2f, 7.2f, 16.8f, 7.2f, 16.8f, 19.8f)
            }

            RecorderIcon.SETTINGS -> {
                line(4.5f, 7f, 19.5f, 7f)
                line(4.5f, 12f, 19.5f, 12f)
                line(4.5f, 17f, 19.5f, 17f)
                drawCircle(tint, 2.3f * unit, p(9f, 7f))
                drawCircle(tint, 2.3f * unit, p(15f, 12f))
                drawCircle(tint, 2.3f * unit, p(10f, 17f))
            }

            RecorderIcon.SORT -> {
                line(4.5f, 7f, 13.5f, 7f, 1.7f)
                line(4.5f, 12f, 11f, 12f, 1.7f)
                line(4.5f, 17f, 8.5f, 17f, 1.7f)
                line(17f, 5f, 17f, 18.2f, 1.7f)
                polyline(14.4f, 15.6f, 17f, 18.4f, 19.6f, 15.6f)
            }

            RecorderIcon.STAR -> {
                val path = Path().apply {
                    moveTo(12f * unit, 3.8f * unit)
                    lineTo(14.12f * unit, 9.09f * unit)
                    lineTo(19.8f * unit, 9.47f * unit)
                    lineTo(15.42f * unit, 13.11f * unit)
                    lineTo(16.82f * unit, 18.63f * unit)
                    lineTo(12f * unit, 15.6f * unit)
                    lineTo(7.18f * unit, 18.63f * unit)
                    lineTo(8.58f * unit, 13.11f * unit)
                    lineTo(4.2f * unit, 9.47f * unit)
                    lineTo(9.88f * unit, 9.09f * unit)
                    close()
                }
                drawPath(path, tint)
            }
        }
    }
}

@Composable
fun ZenCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    shape: Shape = RecorderCardShape,
    border: BorderStroke? = subtleCardBorder(),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = border,
        content = content,
    )
}

@Composable
fun PrimaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    leadingIcon: RecorderIcon? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberRecorderHaptics()
    Button(
        onClick = {
            haptics.tick()
            onClick()
        },
        modifier = modifier
            .height(54.dp)
            .pressScale(interaction, RecorderMotion.PRESS_SCALE),
        enabled = enabled,
        shape = RecorderPillShape,
        interactionSource = interaction,
        contentPadding = PaddingValues(horizontal = 18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
        ),
    ) {
        if (leadingIcon != null) {
            RecorderIconImage(
                icon = leadingIcon,
                modifier = Modifier.size(20.dp),
                tint = LocalContentColor.current,
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SecondaryActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberRecorderHaptics()
    OutlinedButton(
        onClick = {
            haptics.tick()
            onClick()
        },
        modifier = modifier
            .height(54.dp)
            .pressScale(interaction, RecorderMotion.PRESS_SCALE),
        enabled = enabled,
        shape = RecorderPillShape,
        interactionSource = interaction,
        contentPadding = PaddingValues(horizontal = 16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.14f else 0.08f)),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Pill button used inside dialogs: solid tonal fill, springy press and a light haptic tick. */
@Composable
fun DialogPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberRecorderHaptics()
    Box(
        modifier = modifier
            .height(48.dp)
            .pressScale(interaction, 0.95f)
            .clip(RecorderPillShape)
            .background(if (enabled) containerColor else containerColor.copy(alpha = 0.38f))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = {
                    haptics.tick()
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = if (enabled) contentColor else contentColor.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Circular tonal icon button for headers and list overflow actions.
 * The touch target is always at least 48dp while the visible circle keeps [size];
 * the ripple is clipped to that circle.
 */
@Composable
fun RecorderIconButton(
    icon: RecorderIcon,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 22.dp,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberRecorderHaptics()
    val label = contentDescription
    val target = if (size < 48.dp) 48.dp else size
    Box(
        modifier = modifier
            .size(target)
            .pressScale(interaction, 0.88f),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .semantics { this.contentDescription = label }
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    role = Role.Button,
                    onClickLabel = label,
                    onClick = {
                        haptics.tick()
                        onClick()
                    },
                ),
        )
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(containerColor)
                .indication(interaction, LocalIndication.current),
            contentAlignment = Alignment.Center,
        ) {
            RecorderIconImage(
                icon = icon,
                modifier = Modifier.size(iconSize),
                tint = contentColor,
            )
        }
    }
}
