package com.zenkit.recorder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** ColorOS-inspired big-radius shapes. */
val RecorderCardShape = RoundedCornerShape(24.dp)
val RecorderLargeShape = RoundedCornerShape(28.dp)
val RecorderSmallShape = RoundedCornerShape(16.dp)
val RecorderPillShape = RoundedCornerShape(percent = 50)

private val LightColors = lightColorScheme(
    primary = Color(0xFFE5484D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFDE1E2),
    onPrimaryContainer = Color(0xFF5A0F12),
    secondary = Color(0xFFF05A5E),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F3F5),
    onBackground = Color(0xFF14161A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14161A),
    surfaceVariant = Color(0xFFF4F5F7),
    onSurfaceVariant = Color(0xFF6E737C),
    outline = Color(0xFFD8DBE0),
    outlineVariant = Color(0xFFE9EBEF),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF7A7E),
    onPrimary = Color(0xFF3A0608),
    primaryContainer = Color(0xFF4A1417),
    onPrimaryContainer = Color(0xFFFFDADB),
    secondary = Color(0xFFFF8C90),
    onSecondary = Color(0xFF3A0608),
    background = Color(0xFF0E0F12),
    onBackground = Color(0xFFF1F2F5),
    surface = Color(0xFF1A1C21),
    onSurface = Color(0xFFF1F2F5),
    surfaceVariant = Color(0xFF23262C),
    onSurfaceVariant = Color(0xFF9EA3AD),
    outline = Color(0xFF3A3E47),
    outlineVariant = Color(0xFF2A2D34),
    error = Color(0xFFFF6B6F),
    onError = Color(0xFF2A0505),
)

private val RecorderShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RecorderCardShape,
    extraLarge = RecorderLargeShape,
)

/** App-wide Material 3 theme: light gray canvas, white large-radius cards, recording-red accent. */
@Composable
fun RecorderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = RecorderShapes,
        content = content,
    )
}
