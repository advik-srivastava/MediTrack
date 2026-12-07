package com.meditrack.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.MediTrackTheme

// region Completion

/**
 * The large circular completion control. 48 dp touch target around a 28 dp visual circle.
 * Pending: neutral outline (3.3:1 against cards). Taken: filled success circle with a drawn check.
 */
@Composable
fun CompletionControl(
    checked: Boolean,
    onToggle: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    skipped: Boolean = false,
    size: Dp = 28.dp,
) {
    val c = MediTrackTheme.colors
    val motion = MediTrackTheme.motion
    val haptics = MediTrackTheme.haptics
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    LaunchedEffect(checked) { progress.animateTo(if (checked) 1f else 0f, motion.spring()) }
    val fill by animateColorAsState(if (checked) c.success else Color.Transparent, motion.tween(180), label = "fill")
    val pop by animateFloatAsState(if (checked) 1f else 0.92f, motion.bouncy(), label = "pop")
    val stroke = if (skipped) c.warning else c.controlStroke

    Box(
        modifier
            .size(48.dp)
            .appClickable(
                onClick = {
                    if (checked) haptics.undo() else haptics.confirm()
                    onToggle()
                },
                role = Role.Checkbox,
                scale = true,
            )
            .semantics {
                this.contentDescription = contentDescription
                stateDescription = when {
                    checked -> "Taken"
                    skipped -> "Skipped"
                    else -> "Not taken"
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size).scale(if (checked) pop else 1f)) {
            val w = this.size.width
            if (checked || fill.alpha > 0f) {
                drawCircle(fill)
            }
            if (!checked) {
                drawCircle(stroke, radius = w / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
                if (skipped) {
                    drawLine(stroke, Offset(w * 0.3f, w * 0.5f), Offset(w * 0.7f, w * 0.5f), 2.dp.toPx(), StrokeCap.Round)
                }
            }
            val p = progress.value
            if (p > 0f) {
                val path = Path().apply {
                    moveTo(w * 0.28f, w * 0.52f)
                    lineTo(w * 0.44f, w * 0.67f)
                    lineTo(w * 0.73f, w * 0.36f)
                }
                val measure = PathMeasure().apply { setPath(path, false) }
                val partial = Path()
                measure.getSegment(0f, measure.length * p.coerceIn(0f, 1f), partial, true)
                drawPath(partial, c.onSuccess, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** Segmented ring for medicines applied several times a day. Tap adds one; when full, tap removes the last. */
@Composable
fun ApplicationsControl(
    taken: Int,
    total: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val c = MediTrackTheme.colors
    val haptics = MediTrackTheme.haptics
    val complete = taken >= total
    Box(
        modifier
            .size(48.dp)
            .appClickable(
                onClick = {
                    if (complete) {
                        haptics.undo(); onDecrement()
                    } else {
                        haptics.confirm(); onIncrement()
                    }
                },
                onClickLabel = if (complete) "Undo last application" else "Log an application",
            )
            .semantics {
                this.contentDescription = contentDescription
                stateDescription = "$taken of $total applications"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(28.dp)) {
            val strokePx = 2.6.dp.toPx()
            val gap = if (total > 1) 14f else 0f
            val sweep = 360f / total
            val inset = strokePx / 2
            for (i in 0 until total) {
                drawArc(
                    color = if (i < taken) c.success else c.controlStroke,
                    startAngle = -90f + i * sweep + gap / 2,
                    sweepAngle = sweep - gap,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    style = Stroke(strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Icon(
            if (complete) Icons.Rounded.Remove else Icons.Rounded.Add,
            contentDescription = null,
            tint = if (complete) c.textSecondary else c.accent,
            modifier = Modifier.size(15.dp),
        )
    }
}

// endregion

// region Progress

@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp,
    stroke: Dp = 12.dp,
    color: Color = MediTrackTheme.colors.success,
    description: String? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val motion = MediTrackTheme.motion
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), motion.slow(), label = "ring")
    Box(
        modifier
            .size(size)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f)
                if (description != null) contentDescription = description
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val px = stroke.toPx()
            val arcSize = Size(this.size.width - px, this.size.height - px)
            val topLeft = Offset(px / 2, px / 2)
            drawArc(color.copy(alpha = 0.14f), 0f, 360f, false, topLeft, arcSize, style = Stroke(px))
            if (animated > 0f) {
                // Sweep gradient starts at 3 o'clock, so rotate the canvas to begin at 12.
                rotate(-90f) {
                    val brush = if (animated >= 0.999f) {
                        androidx.compose.ui.graphics.SolidColor(color)
                    } else {
                        androidx.compose.ui.graphics.Brush.sweepGradient(
                            0f to color.copy(alpha = 0.55f),
                            animated to color,
                            1f to color,
                        )
                    }
                    drawArc(brush, 0f, 360f * animated, false, topLeft, arcSize, style = Stroke(px, cap = StrokeCap.Round))
                }
            }
        }
        content()
    }
}

// endregion

// region Buttons

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    container: Color = MediTrackTheme.colors.accent,
    content: Color = MediTrackTheme.colors.onAccent,
) {
    val c = MediTrackTheme.colors
    PillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
        container = if (enabled) container else c.fill,
        contentColor = if (enabled) content else c.textSecondary,
    )
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    contentColor: Color = MediTrackTheme.colors.accent,
) {
    PillButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        icon = icon,
        container = MediTrackTheme.colors.fill,
        contentColor = if (enabled) contentColor else MediTrackTheme.colors.textSecondary,
    )
}

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    icon: ImageVector?,
    container: Color,
    contentColor: Color,
) {
    Row(
        modifier
            .heightIn(min = 52.dp)
            .appClickable(onClick, enabled = enabled)
            .clip(AppShapes.pill)
            .background(container)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MediTrackTheme.type.headline, color = contentColor, textAlign = TextAlign.Center)
    }
}

/** Plain text action for toolbars ("Cancel", "Add"). */
@Composable
fun TextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    emphasized: Boolean = false,
    color: Color = MediTrackTheme.colors.accent,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Box(
        modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .appClickable(onClick, enabled = enabled)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = if (emphasized) t.headline else t.body,
            color = if (enabled) color else c.textSecondary.copy(alpha = 0.6f),
        )
    }
}

/** Circular icon button with a 48 dp touch target. */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    tint: Color = MediTrackTheme.colors.accent,
    size: Dp = 36.dp,
) {
    val c = MediTrackTheme.colors
    Box(
        modifier
            .size(48.dp)
            .appClickable(onClick, onClickLabel = contentDescription)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(size)
                .clip(AppShapes.pill)
                .background(if (filled) c.fill else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.58f))
        }
    }
}

// endregion

// region Selection controls

@Composable
fun AppSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = MediTrackTheme.colors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        thumbContent = { Spacer(Modifier.size(1.dp)) },
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = c.accent,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = if (c.isDark) Color(0xFF39393D) else Color(0xFFE2E2E7),
            uncheckedBorderColor = Color.Transparent,
            disabledCheckedTrackColor = c.accent.copy(alpha = 0.4f),
            disabledUncheckedTrackColor = c.fill,
            disabledCheckedThumbColor = Color.White,
            disabledUncheckedThumbColor = Color.White.copy(alpha = 0.7f),
        ),
    )
}

/** Rounded segmented control with a sliding selection. */
@Composable
fun <T> SegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val motion = MediTrackTheme.motion
    val haptics = MediTrackTheme.haptics
    val index = options.indexOf(selected).coerceAtLeast(0)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(AppShapes.control)
            .background(c.fill)
            .padding(3.dp),
    ) {
        val segment = maxWidth / options.size
        val offset by animateDpAsStateCompat(segment * index, motion)
        Box(
            Modifier
                .offset(x = offset)
                .width(segment)
                .fillMaxHeight()
                .clip(RoundedSegment)
                .background(c.segmentSelected),
        )
        Row(Modifier.fillMaxSize().selectableGroup()) {
            options.forEach { option ->
                val isSelected = option == selected
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                if (!isSelected) {
                                    haptics.selection()
                                    onSelect(option)
                                }
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label(option),
                        style = if (isSelected) t.secondaryMedium else t.secondary,
                        color = c.textPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private val RoundedSegment = androidx.compose.foundation.shape.RoundedCornerShape(9.dp)

@Composable
private fun animateDpAsStateCompat(target: Dp, motion: com.meditrack.app.ui.theme.Motion) =
    androidx.compose.animation.core.animateDpAsState(target, motion.spring(), label = "segment")

/** Pill-shaped selectable chip with a 48 dp touch target. */
@Composable
fun SelectableChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MediTrackTheme.colors
    val motion = MediTrackTheme.motion
    val haptics = MediTrackTheme.haptics
    val bg by animateColorAsState(if (selected) c.accent else c.fill, motion.tween(180), label = "chip")
    val fg by animateColorAsState(if (selected) c.onAccent else c.textPrimary, motion.tween(180), label = "chipText")
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                interactionSource = null,
                indication = null,
                onClick = { haptics.selection(); onClick() },
            )
            .clip(AppShapes.pill)
            .background(bg)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MediTrackTheme.type.secondaryMedium, color = fg)
    }
}

@Composable
fun Stepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    valueDescription: String = value.toString(),
) {
    val c = MediTrackTheme.colors
    val haptics = MediTrackTheme.haptics
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(
            Icons.Rounded.Remove, "Decrease",
            onClick = { if (value > range.first) { haptics.selection(); onValueChange(value - 1) } },
            tint = if (value > range.first) c.accent else c.textSecondary,
            size = 32.dp,
        )
        Text(
            value.toString(),
            style = MediTrackTheme.type.numeric,
            color = c.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .widthIn(min = 28.dp)
                .semantics { contentDescription = valueDescription },
        )
        CircleIconButton(
            Icons.Rounded.Add, "Increase",
            onClick = { if (value < range.last) { haptics.selection(); onValueChange(value + 1) } },
            tint = if (value < range.last) c.accent else c.textSecondary,
            size = 32.dp,
        )
    }
}

@Composable
fun RowScope.FlexSpacer() = Spacer(Modifier.weight(1f))

// endregion
