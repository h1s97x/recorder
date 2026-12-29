package com.zenkit.recorder.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zenkit.recorder.navigation.RecorderTab
import com.zenkit.recorder.ui.theme.RecorderPillShape

/** Floating pill-shaped bottom navigation with two tabs, animated selection and springy press. */
@Composable
fun FloatingCapsuleNav(
    selectedTab: RecorderTab,
    onTabSelected: (RecorderTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RecorderPillShape,
        color = scheme.surface,
        border = subtleCardBorder(alpha = 0.6f),
        shadowElevation = 14.dp,
    ) {
        Row(
            modifier = Modifier.padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RecorderTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                val interaction = remember(tab) { MutableInteractionSource() }
                val haptics = rememberRecorderHaptics()
                val container by animateColorAsState(
                    targetValue = if (selected) scheme.primary else Color.Transparent,
                    animationSpec = tween(260),
                    label = "navContainer",
                )
                val content by animateColorAsState(
                    targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                    animationSpec = tween(260),
                    label = "navContent",
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (selected) 1.06f else 0.94f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                    label = "navIconScale",
                )
                Row(
                    modifier = Modifier
                        .pressScale(interaction, 0.94f)
                        .clip(RecorderPillShape)
                        .background(container)
                        .selectable(
                            selected = selected,
                            interactionSource = interaction,
                            indication = LocalIndication.current,
                            enabled = true,
                            role = Role.Tab,
                            onClick = {
                                if (!selected) haptics.tick()
                                onTabSelected(tab)
                            },
                        )
                        // 22dp icon + 13dp * 2 keeps the touch target at 48dp.
                        .padding(horizontal = 24.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RecorderIconImage(
                        icon = tab.icon,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            },
                        tint = content,
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = stringResource(tab.labelRes),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = content,
                    )
                }
            }
        }
    }
}
