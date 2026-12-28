package com.zenkit.recorder.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** ColorOS 17-inspired big-radius shapes shared by every surface. */
val RecorderCardShape = RoundedCornerShape(24.dp)
val RecorderLargeShape = RoundedCornerShape(28.dp)
val RecorderHeroShape = RoundedCornerShape(32.dp)
val RecorderSmallShape = RoundedCornerShape(16.dp)
val RecorderPillShape = RoundedCornerShape(percent = 50)

/** Exposes the active theme mode so tonal backdrops can tune their wash strength. */
val LocalRecorderDarkTheme = staticCompositionLocalOf { false }

/**
 * Tonal palette: neutral canvas + full surface container ladder, recording red as the only accent.
 * Light mirrors ColorOS' soft gray canvas with white cards; dark uses layered charcoal containers.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFFE5484D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE2E2),
    onPrimaryContainer = Color(0xFF5C1013),
    secondary = Color(0xFFF05A5E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFE2E2),
    onSecondaryContainer = Color(0xFF3B0A0C),
    background = Color(0xFFF2F3F5),
    onBackground = Color(0xFF14161A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF14161A),
    surfaceVariant = Color(0xFFF4F5F7),
    onSurfaceVariant = Color(0xFF6E737C),
    surfaceTint = Color(0xFFE5484D),
    surfaceDim = Color(0xFFDDE0E5),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8F9FB),
    surfaceContainer = Color(0xFFF1F2F5),
    surfaceContainerHigh = Color(0xFFE9EBEF),
    surfaceContainerHighest = Color(0xFFE1E4E9),
    inverseSurface = Color(0xFF2B2E34),
    inverseOnSurface = Color(0xFFF4F5F7),
    inversePrimary = Color(0xFFFFB3B5),
    outline = Color(0xFFD5D8DE),
    outlineVariant = Color(0xFFE7E9ED),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF7A7E),
    onPrimary = Color(0xFF3A0608),
    primaryContainer = Color(0xFF4A1417),
    onPrimaryContainer = Color(0xFFFFDADB),
    secondary = Color(0xFFFF8C90),
    onSecondary = Color(0xFF3A0608),
    secondaryContainer = Color(0xFF4A1B1C),
    onSecondaryContainer = Color(0xFFFFDADB),
    background = Color(0xFF0E0F12),
    onBackground = Color(0xFFF1F2F5),
    surface = Color(0xFF1A1C21),
    onSurface = Color(0xFFF1F2F5),
    surfaceVariant = Color(0xFF23262C),
    onSurfaceVariant = Color(0xFF9EA3AD),
    surfaceTint = Color(0xFFFF7A7E),
    surfaceDim = Color(0xFF0E0F12),
    surfaceBright = Color(0xFF34373F),
    surfaceContainerLowest = Color(0xFF0A0B0D),
    surfaceContainerLow = Color(0xFF14161A),
    surfaceContainer = Color(0xFF1A1C21),
    surfaceContainerHigh = Color(0xFF23262C),
    surfaceContainerHighest = Color(0xFF2D3038),
    inverseSurface = Color(0xFFE9EBEF),
    inverseOnSurface = Color(0xFF17191D),
    inversePrimary = Color(0xFFE5484D),
    outline = Color(0xFF3B3F48),
    outlineVariant = Color(0xFF2A2D34),
    error = Color(0xFFFF6B6F),
    onError = Color(0xFF2A0505),
    errorContainer = Color(0xFF4E1718),
    onErrorContainer = Color(0xFFFFDAD6),
)

/** Clear type scale: heavy display titles, semibold cards, quiet captions. */
private val RecorderTypography = Typography(
    headlineLarge = TextStyle(
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.4).sp,
    ),
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 34.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp,
    ),
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleLarge = TextStyle(
        fontSize = 21.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.1.sp,
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.15.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp,
    ),
)

private val RecorderShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RecorderCardShape,
    extraLarge = RecorderHeroShape,
)

/**
 * Tonal page backdrop for the tab pages: a soft red wash at the top that melts into the
 * neutral canvas, so the white cards sit on a gentle gradient instead of a flat gray.
 */
@Composable
fun tonalPageBrush(): Brush {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalRecorderDarkTheme.current
    val top = scheme.primaryContainer.copy(alpha = if (dark) 0.55f else 0.85f)
    return Brush.verticalGradient(
        0f to top,
        0.38f to scheme.background,
        1f to scheme.background,
    )
}

/** Stronger tonal wash used by the full-screen player. */
@Composable
fun tonalPlayerBrush(): Brush {
    val scheme = MaterialTheme.colorScheme
    val dark = LocalRecorderDarkTheme.current
    val top = scheme.primaryContainer.copy(alpha = if (dark) 0.8f else 0.92f)
    return Brush.verticalGradient(
        0f to top,
        0.52f to scheme.background,
        1f to scheme.background,
    )
}

/** App-wide Material 3 theme: tonal red palette, big-radius shapes and a clear type hierarchy. */
@Composable
fun RecorderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalRecorderDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = RecorderShapes,
            typography = RecorderTypography,
            content = content,
        )
    }
}
