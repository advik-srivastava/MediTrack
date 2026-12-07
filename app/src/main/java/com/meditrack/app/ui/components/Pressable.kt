package com.meditrack.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import com.meditrack.app.ui.theme.MediTrackTheme

/**
 * Apple-style press feedback: a gentle scale for buttons and cards, or a soft highlight
 * for list rows. No Material ripple.
 */
@Composable
fun Modifier.appClickable(
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClickLabel: String? = null,
    scale: Boolean = true,
    highlight: Boolean = false,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = MediTrackTheme.motion
    val target = if (pressed && scale) 0.97f else 1f
    val s by animateFloatAsState(target, motion.spring(), label = "press")
    val highlightColor = MediTrackTheme.colors.fill
    return this
        .then(if (scale) Modifier.graphicsLayer { scaleX = s; scaleY = s } else Modifier)
        .then(
            if (highlight) {
                Modifier.drawWithContent {
                    drawContent()
                    if (pressed) drawRect(highlightColor)
                }
            } else {
                Modifier
            },
        )
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            onClickLabel = onClickLabel,
            role = role,
            onClick = onClick,
        )
}
