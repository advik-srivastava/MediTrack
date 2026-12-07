package com.meditrack.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meditrack.app.ui.is24Hour
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.LocalInSheet
import com.meditrack.app.ui.theme.MediTrackTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Lets sheet content close the sheet with the slide-down animation. */
fun interface SheetCloser {
    fun close(then: () -> Unit)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumBottomSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    leading: Pair<String, () -> Unit>? = null,
    trailing: Pair<String, () -> Unit>? = null,
    trailingEnabled: Boolean = true,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.(SheetCloser) -> Unit,
) {
    val c = MediTrackTheme.colors
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val closer = SheetCloser { then ->
        scope.launch { state.hide() }.invokeOnCompletion {
            then()
            onDismiss()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = c.sheetBackground,
        contentColor = c.textPrimary,
        scrimColor = Color.Black.copy(alpha = if (c.isDark) 0.5f else 0.3f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 8.dp, bottom = 4.dp)
                    .width(36.dp)
                    .height(5.dp)
                    .clip(AppShapes.pill)
                    .background(c.controlStroke.copy(alpha = 0.5f)),
            )
        },
    ) {
        CompositionLocalProvider(LocalInSheet provides true) {
            if (title != null || leading != null || trailing != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 8.dp),
                ) {
                    leading?.let { (label, action) ->
                        TextAction(label, { closer.close(action) }, Modifier.align(Alignment.CenterStart))
                    }
                    if (title != null) {
                        Text(
                            title,
                            style = MediTrackTheme.type.headline,
                            color = c.textPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 96.dp),
                            maxLines = 1,
                        )
                    }
                    trailing?.let { (label, action) ->
                        TextAction(
                            label, { closer.close(action) }, Modifier.align(Alignment.CenterEnd),
                            enabled = trailingEnabled, emphasized = true,
                        )
                    }
                }
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(horizontal = AppSpacing.screenHorizontal)
                    .padding(top = 8.dp, bottom = 24.dp)
                    .navigationBarsPadding(),
            ) {
                content(closer)
            }
        }
    }
}

/** A grouped list of options with a check on the selected one (Apple Settings style). */
@Composable
fun <T> SelectionSheet(
    title: String,
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    icon: ((T) -> ImageVector)? = null,
    iconTint: @Composable (T) -> Color = { MediTrackTheme.colors.accent },
    footer: String? = null,
    extra: (@Composable ColumnScope.(SheetCloser) -> Unit)? = null,
) {
    val haptics = MediTrackTheme.haptics
    PremiumBottomSheet(onDismiss = onDismiss, title = title, trailing = "Done" to {}) { closer ->
        GroupedSection(footer = footer) {
            options.forEachIndexed { i, option ->
                if (i > 0) GroupedDivider(if (icon != null) TileDividerInset else 16.dp)
                ListRow(
                    title = label(option),
                    icon = icon?.invoke(option),
                    iconTint = iconTint(option),
                    onClick = {
                        haptics.selection()
                        closer.close { onSelect(option) }
                    },
                    chevron = false,
                    trailing = {
                        if (option == selected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MediTrackTheme.colors.accent, modifier = Modifier.size(22.dp))
                        }
                    },
                )
            }
        }
        extra?.invoke(this, closer)
    }
}

@Composable
fun TimePickerSheet(
    title: String,
    initialMinute: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var minute by remember { mutableIntStateOf(initialMinute) }
    val context = LocalContext.current
    PremiumBottomSheet(
        onDismiss = onDismiss,
        title = title,
        leading = "Cancel" to {},
        trailing = "Done" to { onConfirm(minute) },
        scrollable = false,
    ) {
        Spacer(Modifier.height(8.dp))
        WheelTimePicker(minuteOfDay = initialMinute, onChange = { minute = it }, use24h = is24Hour(context))
        Spacer(Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerSheet(
    title: String,
    initialDay: Long?,
    onConfirm: (Long?) -> Unit,
    onDismiss: () -> Unit,
    minDay: Long? = null,
) {
    val c = MediTrackTheme.colors
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDay?.let { LocalDate.ofEpochDay(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() },
        selectableDates = object : androidx.compose.material3.SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val day = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                return minDay == null || day >= minDay
            }
        },
    )
    PremiumBottomSheet(
        onDismiss = onDismiss,
        title = title,
        leading = "Cancel" to {},
        trailing = "Done" to {
            onConfirm(state.selectedDateMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() })
        },
    ) {
        DatePicker(
            state = state,
            title = null,
            headline = null,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = c.sheetBackground,
                titleContentColor = c.textSecondary,
                headlineContentColor = c.textPrimary,
                weekdayContentColor = c.textSecondary,
                subheadContentColor = c.textSecondary,
                navigationContentColor = c.accent,
                yearContentColor = c.textPrimary,
                currentYearContentColor = c.accent,
                selectedYearContainerColor = c.accent,
                selectedYearContentColor = c.onAccent,
                dayContentColor = c.textPrimary,
                selectedDayContainerColor = c.accent,
                selectedDayContentColor = c.onAccent,
                todayContentColor = c.accent,
                todayDateBorderColor = c.accent,
                dividerColor = c.separator,
            ),
        )
    }
}

/** Apple-style alert: short title, one line of context, Cancel plus one clear action. */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.sheetBackground,
        shape = AppShapes.card,
        title = { Text(title, style = t.headline, color = c.textPrimary) },
        text = { Text(message, style = t.secondary, color = c.textSecondary) },
        dismissButton = { TextAction("Cancel", onDismiss) },
        confirmButton = {
            TextAction(
                confirmLabel,
                onClick = { onConfirm(); onDismiss() },
                emphasized = true,
                color = if (destructive) c.danger else c.accent,
            )
        },
    )
}

/** A two-line row used inside sheets for primary actions. */
@Composable
fun SheetActionRow(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tint: Color = MediTrackTheme.colors.accent,
) {
    ListRow(title = title, icon = icon, iconTint = tint, titleColor = tint, onClick = onClick, chevron = false)
}

@Composable
fun Labeled(content: @Composable () -> Unit) = Row(verticalAlignment = Alignment.CenterVertically) { content() }
