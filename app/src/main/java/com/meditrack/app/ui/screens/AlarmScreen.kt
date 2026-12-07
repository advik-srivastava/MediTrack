package com.meditrack.app.ui.screens

import androidx.compose.material.icons.rounded.Medication
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meditrack.app.alarm.AlarmController
import com.meditrack.app.alarm.AlarmService
import com.meditrack.app.appContainer
import com.meditrack.app.data.AppSettings
import com.meditrack.app.data.DoseItem
import com.meditrack.app.ui.components.CompletionControl
import com.meditrack.app.ui.components.GroupedDivider
import com.meditrack.app.ui.components.PrimaryButton
import com.meditrack.app.ui.components.SecondaryButton
import com.meditrack.app.ui.components.detailLine
import com.meditrack.app.ui.formatDuration
import com.meditrack.app.ui.formatTime
import com.meditrack.app.ui.is24Hour
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.MediTrackTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Clock-inspired SOS: big time, pulsing alarm glyph, pending doses with individual checks, pill actions. */
@Composable
fun AlarmScreen(test: Boolean, onFinish: () -> Unit) {
    val context = LocalContext.current
    val container = context.appContainer
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val motion = MediTrackTheme.motion
    val haptics = MediTrackTheme.haptics

    val today = remember { LocalDate.now() }
    val plan by remember { container.repository.observeDay(today) }.collectAsState(initial = null)
    val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val ringing by AlarmService.ringing.collectAsState()
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(1_000L - System.currentTimeMillis() % 1_000L)
        }
    }
    val nowMinute = now.hour * 60 + now.minute
    // Keep every dose that triggered this alarm on screen, even after it is checked off.
    val due: List<DoseItem> = plan?.fixed.orEmpty().filter { it.medicine.alarmEnabled && (it.minute ?: 0) <= nowMinute }
    val pending = due.count { !it.isResolved }

    var finishing by remember { mutableStateOf(false) }
    LaunchedEffect(plan, pending) {
        if (plan == null || test || finishing) return@LaunchedEffect
        if (pending == 0) {
            finishing = true
            AlarmController.resolved(context)
            if (due.isNotEmpty()) delay(900)
            onFinish()
        }
    }

    val use24h = is24Hour(context)
    val timeText = now.format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm", Locale.getDefault()))
    val amPm = if (use24h) null else now.format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))

    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (motion.enabled && ringing) 1.12f else 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale",
    )
    val tilt by pulse.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(140), RepeatMode.Reverse),
        label = "tilt",
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(28.dp))
        Box(
            Modifier
                .size(76.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(AppShapes.pill)
                .background(c.danger.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Alarm,
                contentDescription = null,
                tint = c.danger,
                modifier = Modifier
                    .size(40.dp)
                    .graphicsLayer { rotationZ = if (motion.enabled && ringing) tilt else 0f },
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            if (test) "Test alarm" else "Medicine SOS",
            style = t.title,
            color = c.textPrimary,
            modifier = Modifier.semantics { heading() },
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(timeText, style = t.clock, color = c.textPrimary)
            if (amPm != null) {
                Spacer(Modifier.width(6.dp))
                Text(amPm, style = t.title, color = c.textSecondary, modifier = Modifier.padding(bottom = 12.dp))
            }
        }
        Text(
            when {
                test -> "Sound, vibration and full-screen alerts are working."
                pending == 0 && due.isNotEmpty() -> "All done. Nice work."
                pending == 1 -> "1 dose needs attention"
                else -> "$pending doses need attention"
            },
            style = t.body,
            color = if (pending == 0 && !test) c.success else c.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        Spacer(Modifier.height(24.dp))

        if (due.isNotEmpty()) {
            LazyColumn(
                Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .clip(AppShapes.group)
                    .background(c.card),
            ) {
                itemsIndexed(due, key = { _, d -> d.key }) { i, dose ->
                    if (i > 0) GroupedDivider(60.dp)
                    AlarmDoseRow(dose, nowMinute, use24h) {
                        container.appScope.launch { container.repository.toggleDose(dose) }
                    }
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(20.dp))

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (test) {
                PrimaryButton("Done", { AlarmController.resolved(context); onFinish() }, Modifier.fillMaxWidth())
            } else {
                if (pending > 1) {
                    PrimaryButton(
                        "Mark all as taken",
                        {
                            haptics.confirm()
                            container.appScope.launch { container.repository.markAllTaken(due) }
                        },
                        Modifier.fillMaxWidth(),
                        icon = Icons.Rounded.CheckCircle,
                        container = c.success,
                        content = c.onSuccess,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SecondaryButton(
                        "Snooze ${settings.reminders.snoozeMinutes} min",
                        {
                            haptics.selection()
                            container.appScope.launch { AlarmController.snooze(context) }
                            onFinish()
                        },
                        Modifier.weight(1f),
                        contentColor = c.warning,
                    )
                    SecondaryButton(
                        "Dismiss sound",
                        {
                            haptics.selection()
                            container.appScope.launch { AlarmController.silence(context) }
                        },
                        Modifier.weight(1f),
                        enabled = ringing,
                        contentColor = c.textPrimary,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AlarmDoseRow(dose: DoseItem, nowMinute: Int, use24h: Boolean, onToggle: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val minute = dose.minute ?: 0
    val late = nowMinute - minute
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompletionControl(
            checked = dose.isTaken,
            skipped = dose.isSkipped,
            onToggle = onToggle,
            contentDescription = dose.medicine.name,
        )
        Spacer(Modifier.width(6.dp))
        dose.medicine.photoPath?.let { photo ->
            com.meditrack.app.ui.components.MedicinePhoto(photo, 48.dp, Icons.Rounded.Medication, Modifier.padding(end = 12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(dose.medicine.name, style = t.headline, color = if (dose.isResolved) c.textSecondary else c.textPrimary)
            val detail = dose.medicine.detailLine()
            if (detail.isNotEmpty()) Text(detail, style = t.secondary, color = c.textSecondary)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatTime(minute, use24h), style = t.numericSmall, color = c.textSecondary)
            if (!dose.isResolved && late >= 1) {
                // Amber once late, red only after half an hour.
                Text(
                    "${formatDuration(late)} late",
                    style = t.caption2,
                    color = if (late >= 30) c.danger else c.warning,
                )
            }
        }
    }
}
