package com.meditrack.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.LocalInSheet
import com.meditrack.app.ui.theme.MediTrackTheme

@Composable
fun groupBackground(): Color =
    if (LocalInSheet.current) MediTrackTheme.colors.sheetCard else MediTrackTheme.colors.card

/** A rounded surface. No border, no shadow: layering alone separates it from the background. */
@Composable
fun PremiumCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentPadding: PaddingValues = PaddingValues(AppSpacing.cardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.appClickable(onClick, onClickLabel = onClickLabel) else Modifier)
            .clip(AppShapes.card)
            .background(groupBackground())
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Row(
        modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, bottom = AppSpacing.headerToContent),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            title,
            style = t.title,
            color = c.textPrimary,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (trailing != null) {
            Text(trailing, style = t.numericSmall, color = c.textSecondary)
        }
    }
}

/** Apple Settings-style grouped list section with optional header and footer. */
@Composable
fun GroupedSection(
    modifier: Modifier = Modifier,
    header: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Column(modifier.fillMaxWidth()) {
        if (header != null) {
            Text(
                header,
                style = t.captionMedium,
                color = c.textSecondary,
                modifier = Modifier
                    .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                    .semantics { heading() },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(AppShapes.group)
                .background(groupBackground()),
            content = content,
        )
        if (footer != null) {
            Text(
                footer,
                style = t.caption,
                color = c.textSecondary,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }
    }
}

@Composable
fun GroupedDivider(startInset: Dp = 16.dp) {
    Box(
        Modifier
            .padding(start = startInset)
            .fillMaxWidth()
            .height(0.5.dp)
            .background(MediTrackTheme.colors.separator),
    )
}

@Composable
fun IconTile(icon: ImageVector, tint: Color = MediTrackTheme.colors.accent, size: Dp = 30.dp) {
    Box(
        Modifier
            .size(size)
            .clip(AppShapes.tile)
            .background(tint.copy(alpha = if (MediTrackTheme.colors.isDark) 0.2f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.6f))
    }
}

/** Inset of the divider that lines up with text after an [IconTile]. */
val TileDividerInset = 60.dp

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = MediTrackTheme.colors.accent,
    value: String? = null,
    titleColor: Color = MediTrackTheme.colors.textPrimary,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    chevron: Boolean = onClick != null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Row(
        modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) Modifier.appClickable(onClick, scale = false, highlight = true, onClickLabel = onClickLabel) else Modifier,
            )
            .heightIn(min = AppSpacing.rowMinHeight)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        if (icon != null) {
            IconTile(icon, iconTint)
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = t.body, color = titleColor)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = t.caption, color = c.textSecondary)
            }
        }
        if (value != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                value,
                style = t.body,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 200.dp),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
        if (chevron) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = c.controlStroke,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val haptics = MediTrackTheme.haptics
    val interaction = remember { MutableInteractionSource() }
    ListRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = interaction,
            indication = null,
            onValueChange = {
                haptics.selection()
                onCheckedChange(it)
            },
        ),
        chevron = false,
        trailing = { AppSwitch(checked = checked, onCheckedChange = null, enabled = enabled) },
    )
}
