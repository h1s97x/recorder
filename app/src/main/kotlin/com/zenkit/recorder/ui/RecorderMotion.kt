package com.zenkit.recorder.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView

/** Springy shared motion tokens so every interaction feels like one system. */
object RecorderMotion {
    const val PRESS_SCALE = 0.94f
    const val CARD_PRESS_SCALE = 0.975f
    const val PULSE_DURATION_MS = 1900
}

/** Lightweight haptic wrapper; respects the system touch-feedback setting and never throws. */
class RecorderHaptics(private val view: View) {
    /** Crisp tick for taps on tabs, pills and toggles. */
    fun tick() {
        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }

    /** Slightly heavier confirmation for starting / pausing / stopping a capture. */
    fun confirm() {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }
}

@Composable
fun rememberRecorderHaptics(): RecorderHaptics {
    val view = LocalView.current
    return remember(view) { RecorderHaptics(view) }
}

/**
 * Springy press-scale for any clickable surface. Feed it the same [MutableInteractionSource]
 * that is passed to `clickable(...)` / `Button(...)`.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = RecorderMotion.PRESS_SCALE,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** 0..1 repeating ripple phase used for breathing halos around capture / playback buttons. */
@Composable
fun rememberPulsePhase(active: Boolean, durationMillis: Int = RecorderMotion.PULSE_DURATION_MS): Float {
    if (!active) return 0f
    val transition = rememberInfiniteTransition(label = "pulse")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulsePhase",
    )
    return phase
}
