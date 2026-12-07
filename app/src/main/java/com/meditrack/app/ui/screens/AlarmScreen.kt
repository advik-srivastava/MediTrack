package com.meditrack.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meditrack.app.alarm.AlarmController
import com.meditrack.app.alarm.AlarmService
import com.meditrack.app.appContainer
import com.meditrack.app.data.AppSettings
import com.meditrack.app.data.DoseItem
import com.meditrack.app.ui.components.CompletionControl
import com.meditrack.app.ui.components.MedicinePhoto
import com.meditrack.app.ui.components.appClickable
import com.meditrack.app.ui.components.detailLine
import com.meditrack.app.ui.components.icon
import com.meditrack.app.ui.formatDuration
import com.meditrack.app.ui.formatTime
import com.meditrack.app.ui.is24Hour
import com.meditrack.app.ui.theme.MediTrackTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val Glass = Color.White.copy(alpha = 0.10f)
private val GlassStrong = Color.White.copy(alpha = 0.15f)
private val Ink = Color.White
private val InkSoft = Color.White.copy(alpha = 0.62f)

/**
 * Lock-screen style alarm: big clock, the medicine (with its photo) inside rippling rings,
 * "slide to take" as the main action, and glass Snooze / Stop buttons.
 */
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
    // Keep every dose that triggered this alarm on screen, even after it's checked off.
    val due: List<DoseItem> = plan?.fixed.orEmpty().filter { it.medicine.alarmEnabled && (it.minute ?: 0) <= nowMinute }
    val pending = due.filter { !it.isResolved }

    var finishing by remember { mutableStateOf(false) }
    LaunchedEffect(plan, pending.size) {
        if (plan == null || test || finishing) return@LaunchedEffect
        if (pending.isEmpty()) {
            finishing = true
            AlarmController.resolved(context)
            if (due.isNotEmpty()) delay(900)
            onFinish()
        }
    }
    // A test alarm stopped from the notification closes this screen too.
    var wasRinging by remember { mutableStateOf(false) }
    LaunchedEffect(ringing) {
        if (ringing) wasRinging = true else if (test && wasRinging) onFinish()
    }

    val use24h = is24Hour(context)
    val timeText = now.format(DateTimeFormatter.ofPattern(if (use24h) "HH:mm" else "h:mm", Locale.getDefault()))
    val amPm = if (use24h) null else now.format(DateTimeFormatter.ofPattern("a", Locale.getDefault()))
    val dateText = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()))

    val single = if (pending.size == 1) pending.first() else if (due.size == 1) due.first() else null
    val title = when {
        test -> "Test alarm"
        due.isNotEmpty() && pending.isEmpty() -> "All done"
        single != null -> single.medicine.name
        else -> "${pending.size} medicines due"
    }
    val subtitle = when {
        test -> "Sound, vibration and this screen are working."
        due.isNotEmpty() && pending.isEmpty() -> "Nice work. Every dose is logged."
        single != null -> single.medicine.detailLine().ifBlank { "Time for your medicine" }
        else -> "Check off each one as you take it."
    }
    val lateBy = single?.minute?.let { nowMinute - it }?.takeIf { it >= 1 && pending.isNotEmpty() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AlarmBackdrop(accent = c.accent, animate = motion.enabled)

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(28.dp))
            Text(dateText, style = t.secondaryMedium.copy(fontSize = 17.sp), color = InkSoft)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(timeText, style = t.clock.copy(fontSize = 92.sp, lineHeight = 96.sp), color = Ink)
                if (amPm != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(amPm, style = t.title, color = InkSoft, modifier = Modifier.padding(bottom = 16.dp))
                }
            }

            Spacer(Modifier.weight(0.6f))

            // Hero: the medicine inside rings that ripple while the alarm rings.
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(232.dp)) {
                Ripples(active = ringing && motion.enabled, color = c.accent)
                val heroSize = 136.dp
                val photo = single?.medicine?.photoPath
                when {
                    test -> HeroIcon(Icons.Rounded.Alarm, heroSize)
                    single != null && photo != null -> MedicinePhoto(photo, heroSize, single.medicine.form.icon())
                    single != null -> HeroIcon(single.medicine.form.icon(), heroSize)
                    else -> HeroIcon(Icons.Rounded.Medication, heroSize, badge = pending.size.takeIf { it > 1 })
                }
            }
            Spacer(Modifier.height(8.dp))
            AnimatedContent(title, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "title") { tx ->
                Text(
                    tx,
                    style = t.largeTitle.copy(fontSize = 32.sp, lineHeight = 38.sp),
                    color = Ink,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading(); liveRegion = LiveRegionMode.Polite },
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(subtitle, style = t.body.copy(fontSize = 17.sp), color = InkSoft, textAlign = TextAlign.Center)
            if (lateBy != null && single != null) {
                Spacer(Modifier.height(12.dp))
                val tone = if (lateBy >= 30) c.danger else c.warning
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(tone.copy(alpha = 0.22f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                ) {
                    Text(
                        "Due ${formatTime(single.minute ?: 0, use24h)} · ${formatDuration(lateBy)} late",
                        style = t.captionMedium,
                        color = tone,
                    )
                }
            }

            // Several doses: a glass list with a check for each.
            if (!test && single == null && due.size > 1) {
                Spacer(Modifier.height(20.dp))
                LazyColumn(
                    Modifier
                        .heightIn(max = 220.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Glass),
                ) {
                    itemsIndexed(due, key = { _, d -> d.key }) { i, dose ->
                        if (i > 0) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 108.dp)
                                    .height(0.5.dp)
                                    .background(Color.White.copy(alpha = 0.12f)),
                            )
                        }
                        AlarmDoseRow(dose, nowMinute, use24h) {
                            container.appScope.launch { container.repository.toggleDose(dose) }
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            if (test) {
                SlideToConfirm(
                    label = "slide to stop",
                    onConfirmed = { haptics.confirm(); AlarmController.stopTest(context); onFinish() },
                )
            } else if (pending.isNotEmpty()) {
                SlideToConfirm(
                    label = if (pending.size > 1) "slide to take all" else "slide to mark as taken",
                    onConfirmed = {
                        haptics.confirm()
                        container.appScope.launch { container.repository.markAllTaken(pending) }
                    },
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassButton("Snooze ${settings.reminders.snoozeMinutes} min", Icons.Rounded.Snooze, Modifier.weight(1f)) {
                        haptics.selection()
                        container.appScope.launch { AlarmController.snooze(context) }
                        onFinish()
                    }
                    GlassButton("Stop sound", Icons.Rounded.NotificationsOff, Modifier.weight(1f), enabled = ringing) {
                        haptics.selection()
                        container.appScope.launch { AlarmController.silence(context) }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Deep black with a slow accent aurora rising behind the medicine. */
@Composable
private fun AlarmBackdrop(accent: Color, animate: Boolean) {
    val breathe by rememberInfiniteTransition(label = "aurora").animateFloat(
        initialValue = 0.85f,
        targetValue = if (animate) 1.1f else 0.85f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(size.width / 2f, size.height * 0.46f)
        val r = size.width * 0.95f * breathe
        drawCircle(
            Brush.radialGradient(
                0f to accent.copy(alpha = 0.42f),
                0.45f to accent.copy(alpha = 0.14f),
                1f to Color.Transparent,
                center = centre,
                radius = r,
            ),
            radius = r,
            center = centre,
        )
        // Cool tint at the top so the clock sits on depth, not flat black.
        drawRect(Brush.verticalGradient(0f to Color(0xFF0B1A2A).copy(alpha = 0.9f), 0.35f to Color.Transparent))
    }
}

@Composable
private fun Ripples(active: Boolean, color: Color) {
    val progress by rememberInfiniteTransition(label = "ripples").animateFloat(
        initialValue = 0f,
        targetValue = if (active) 1f else 0f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "ripple",
    )
    Canvas(Modifier.fillMaxSize()) {
        val base = 68.dp.toPx()
        val max = size.minDimension / 2f
        if (!active) {
            drawCircle(color.copy(alpha = 0.25f), radius = base + 18.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            return@Canvas
        }
        for (i in 0 until 3) {
            val p = (progress + i / 3f) % 1f
            drawCircle(
                color.copy(alpha = 0.55f * (1f - p)),
                radius = base + (max - base) * p,
                style = Stroke(width = (2.5f - 1.5f * p).dp.toPx()),
            )
        }
    }
}

@Composable
private fun HeroIcon(icon: ImageVector, size: Dp, badge: Int? = null) {
    val c = MediTrackTheme.colors
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(c.accent, c.accent.copy(alpha = 0.55f)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(size * 0.44f))
        }
        if (badge != null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Text("$badge", style = MediTrackTheme.type.headline, color = Color.Black)
            }
        }
    }
}

/** iPhone-style "slide to …" track. TalkBack and Switch Access can activate it as a plain button. */
@Composable
private fun SlideToConfirm(label: String, onConfirmed: () -> Unit) {
    val t = MediTrackTheme.type
    val c = MediTrackTheme.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val knob = 60.dp
    val pad = 6.dp
    var done by remember { mutableStateOf(false) }
    val offset = remember { Animatable(0f) }
    val shimmer by rememberInfiniteTransition(label = "shimmer").animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "shimmer",
    )
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(knob + pad * 2)
            .clip(CircleShape)
            .background(GlassStrong)
            .semantics {
                role = Role.Button
                contentDescription = label.replaceFirstChar { it.uppercase() }
                onClick {
                    if (!done) { done = true; onConfirmed() }
                    true
                }
            },
    ) {
        val maxPx = with(density) { (maxWidth - knob - pad * 2).toPx() }
        val fraction = if (maxPx > 0f) (offset.value / maxPx).coerceIn(0f, 1f) else 0f
        // Accent fill trails the knob.
        Box(
            Modifier
                .padding(pad)
                .width(knob + with(density) { offset.value.toDp() })
                .height(knob)
                .clip(CircleShape)
                .background(c.accent.copy(alpha = 0.45f * fraction)),
        )
        Text(
            label,
            style = t.body.copy(fontSize = 17.sp),
            color = Ink.copy(alpha = shimmer * (1f - fraction)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = knob),
        )
        Box(
            Modifier
                .padding(pad)
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .size(knob)
                .clip(CircleShape)
                .background(Color.White)
                .draggable(
                    orientation = Orientation.Horizontal,
                    enabled = !done,
                    state = rememberDraggableState { delta ->
                        scope.launch { offset.snapTo((offset.value + delta).coerceIn(0f, maxPx)) }
                    },
                    onDragStopped = {
                        if (offset.value > maxPx * 0.85f) {
                            offset.animateTo(maxPx, tween(120))
                            done = true
                            onConfirmed()
                        } else {
                            offset.animateTo(0f, spring(dampingRatio = 0.6f))
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (fraction > 0.85f || done) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                null,
                tint = Color(0xFF1C1C1E),
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun GlassButton(text: String, icon: ImageVector, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val t = MediTrackTheme.type
    val fg = if (enabled) Ink else InkSoft.copy(alpha = 0.4f)
    Row(
        modifier
            .height(56.dp)
            .clip(CircleShape)
            .background(if (enabled) Glass else Glass.copy(alpha = 0.05f))
            .appClickable(onClick, enabled = enabled, onClickLabel = text)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, style = t.secondaryMedium.copy(fontSize = 15.sp), color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        MedicinePhoto(dose.medicine.photoPath, 40.dp, dose.medicine.form.icon(), Modifier.padding(end = 12.dp))
        Column(Modifier.weight(1f)) {
            Text(dose.medicine.name, style = t.headline, color = if (dose.isResolved) InkSoft else Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val detail = dose.medicine.detailLine()
            if (detail.isNotEmpty()) Text(detail, style = t.secondary, color = InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatTime(minute, use24h), style = t.numericSmall, color = InkSoft)
            if (!dose.isResolved && late >= 1) {
                Text("${formatDuration(late)} late", style = t.caption2, color = if (late >= 30) c.danger else c.warning)
            }
        }
    }
}
