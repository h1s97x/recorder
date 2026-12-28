package com.zenkit.recorder.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

val TabularNumbers: TextStyle = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun mutedContentColor(): Color = MaterialTheme.colorScheme.onSurfaceVariant

enum class RecorderIcon {
    MIC, FILES, PLAY, PAUSE, STOP, REPLAY, SEARCH, CLOSE, MORE, BACK, EDIT, DELETE, SHARE, CHECK,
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
        }
    }
}

@Composable
fun ZenCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = com.zenkit.recorder.ui.theme.RecorderCardShape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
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
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        enabled = enabled,
        shape = com.zenkit.recorder.ui.theme.RecorderPillShape,
        contentPadding = PaddingValues(horizontal = 18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
            disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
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
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        enabled = enabled,
        shape = com.zenkit.recorder.ui.theme.RecorderPillShape,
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
