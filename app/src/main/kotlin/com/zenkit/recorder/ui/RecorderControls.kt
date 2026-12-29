package com.zenkit.recorder.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Round capture / playback control with:
 * - springy press-scale + haptic tick
 * - icon cross-morph (pause <-> play <-> replay) with scale + fade
 * - animated container / content colors
 * - optional breathing halo (two staggered ripples) for active states
 */
@Composable
fun CircleActionButton(
    icon: RecorderIcon,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    onClickLabel: String? = null,
    size: Dp = 72.dp,
    iconSize: Dp = 30.dp,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    enabled: Boolean = true,
    halo: Boolean = false,
    haloColor: Color = containerColor,
    border: BorderStroke? = null,
    elevation: Dp = 6.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = rememberRecorderHaptics()
    val description = contentDescription
    val bg by animateColorAsState(containerColor, tween(280), label = "circleBg")
    val fg by animateColorAsState(contentColor, tween(280), label = "circleFg")
    val haloAlpha by animateFloatAsState(if (halo) 1f else 0f, tween(320), label = "haloAlpha")
    val phase = rememberPulsePhase(active = haloAlpha > 0.01f)

    // Reserve room around the circle so the breathing halo is never clipped by the layout bounds.
    val haloPad = 14.dp
    Box(modifier = modifier.size(size + haloPad * 2), contentAlignment = Alignment.Center) {
        if (haloAlpha > 0.01f) {
            Canvas(Modifier.matchParentSize()) {
                val base = (this.size.minDimension - haloPad.toPx() * 2f) / 2f
                listOf(phase, (phase + 0.5f) % 1f).forEach { p ->
                    drawCircle(
                        color = haloColor.copy(alpha = (1f - p) * 0.26f * haloAlpha),
                        radius = base * (1f + p * 0.32f),
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .size(size)
                .pressScale(interaction, 0.9f)
                .shadow(
                    elevation = elevation,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = bg.copy(alpha = 0.42f),
                    spotColor = bg.copy(alpha = 0.42f),
                )
                .clip(CircleShape)
                .background(bg)
                .then(if (border != null) Modifier.border(border, CircleShape) else Modifier)
                .then(if (description != null) Modifier.semantics { this.contentDescription = description } else Modifier)
                .clickable(
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    enabled = enabled,
                    onClickLabel = onClickLabel ?: description,
                    role = Role.Button,
                    onClick = {
                        haptics.tick()
                        onClick()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = icon,
                transitionSpec = {
                    val enter = fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.55f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
                    )
                    val exit = fadeOut(tween(110)) + scaleOut(targetScale = 0.55f)
                    enter togetherWith exit
                },
                contentAlignment = Alignment.Center,
                label = "circleIcon",
            ) { target ->
                RecorderIconImage(
                    icon = target,
                    modifier = Modifier.size(iconSize),
                    tint = fg,
                )
            }
        }
    }
}
