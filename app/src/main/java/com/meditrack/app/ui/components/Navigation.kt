package com.meditrack.app.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

data class NavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
)

val BottomBarHeight = 64.dp

/**
 * Four-tab bar. Frosted over content on Android 12+ when transparency is allowed,
 * a solid surface otherwise. Sits above the system navigation bar and never draws under gestures.
 */
@Composable
fun PremiumBottomNavigation(
    tabs: List<NavTab>,
    selectedRoute: String?,
    onSelect: (NavTab) -> Unit,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val motion = MediTrackTheme.motion
    val haptics = MediTrackTheme.haptics
    val blur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !MediTrackTheme.appearance.reduceTransparency
    val surface = if (blur) {
        Modifier.hazeChild(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = c.background,
                tints = listOf(HazeTint(c.barSurface.copy(alpha = 0.72f))),
                blurRadius = 24.dp,
                noiseFactor = 0f,
            ),
        )
    } else {
        Modifier.background(c.barSurface)
    }
    Column(modifier.fillMaxWidth().then(surface)) {
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(c.separator))
        Row(
            Modifier
                .fillMaxWidth()
                .height(BottomBarHeight)
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            tabs.forEach { tab ->
                val selected = tab.route == selectedRoute
                val tint by animateColorAsState(
                    if (selected) c.accent else c.textSecondary,
                    motion.tween(180),
                    label = "tab",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .heightIn(min = AppSpacing.touchTarget)
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                if (!selected) haptics.selection()
                                onSelect(tab)
                            },
                        )
                        .padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        if (selected) tab.selectedIcon else tab.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(tab.label, style = t.caption2, color = tint, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
    }
}

/** Large title header: small date line, 34 sp title, optional trailing controls. */
@Composable
fun LargeTitleHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    horizontalPadding: androidx.compose.ui.unit.Dp = AppSpacing.screenHorizontal,
    trailing: @Composable () -> Unit = {},
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding)
            .padding(top = 12.dp, bottom = 16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            if (eyebrow != null) {
                Text(eyebrow, style = t.captionMedium, color = c.textSecondary)
                Spacer(Modifier.height(2.dp))
            }
            Text(
                title,
                style = t.largeTitle,
                color = c.textPrimary,
                modifier = Modifier.semantics { heading() },
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) { trailing() }
    }
}

/** Compact bar for pushed screens: back chevron with the parent's name, trailing actions. */
@Composable
fun TopBar(
    backLabel: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
) {
    val c = MediTrackTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(52.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .heightIn(min = 48.dp)
                .appClickable(onBack, onClickLabel = "Back to $backLabel")
                .padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(32.dp),
            )
            Text(backLabel, style = MediTrackTheme.type.body, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.weight(1f))
        actions()
    }
}
