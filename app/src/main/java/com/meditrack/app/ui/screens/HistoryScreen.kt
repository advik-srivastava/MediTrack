package com.meditrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meditrack.app.AppContainer
import com.meditrack.app.appContainer
import com.meditrack.app.data.DayPlan
import com.meditrack.app.ui.components.GroupedDivider
import com.meditrack.app.ui.components.GroupedSection
import com.meditrack.app.ui.components.LargeTitleHeader
import com.meditrack.app.ui.components.PremiumCard
import com.meditrack.app.ui.components.ProgressRing
import com.meditrack.app.ui.components.detailLine
import com.meditrack.app.ui.formatTime
import com.meditrack.app.ui.relativeDayLabel
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

data class HistoryState(val now: LocalDateTime, val days: List<DayPlan>)

class HistoryViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.repository

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<HistoryState?> = minuteClock()
        .distinctUntilChanged { a, b -> a.toLocalDate() == b.toLocalDate() && a.hour == b.hour && a.minute / 5 == b.minute / 5 }
        .flatMapLatest { now ->
            val today = now.toLocalDate()
            repo.observeHistory(today.minusDays(29), today).map { HistoryState(now, it) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

private enum class Outcome { TAKEN, SKIPPED, MISSED, UPCOMING }

private data class HistoryEntry(
    val name: String,
    val detail: String,
    val outcome: Outcome,
    val label: String,
)

/** Adherence counts only doses whose time has passed, so today's later doses never count as missed. */
private fun DayPlan.dueTotals(now: LocalDateTime): Pair<Int, Int> {
    val isToday = date == now.toLocalDate()
    val nowMinute = now.hour * 60 + now.minute
    var due = 0
    var taken = 0
    fixed.forEach { if (!isToday || (it.minute ?: 0) <= nowMinute || it.isResolved) { due++; if (it.isTaken) taken++ } }
    onceDaily.forEach { if (!isToday || it.isResolved) { due++; if (it.isTaken) taken++ } }
    applications.forEach { if (!isToday) { due += it.total; taken += it.taken } else { due += it.taken; taken += it.taken } }
    return taken to due
}

@Composable
fun HistoryScreen(bottomPadding: Dp) {
    val context = LocalContext.current
    val vm: HistoryViewModel = viewModel { HistoryViewModel(context.appContainer) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
    ) {
        item(key = "header") { LargeTitleHeader("History", Modifier.statusBarsPadding()) }
        val s = state ?: return@LazyColumn
        val withDoses = s.days.filter { !it.isEmpty }
        if (withDoses.isEmpty()) {
            item(key = "empty") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("No history yet", style = t.title, color = c.textPrimary)
                    Text(
                        "Doses you take or skip will appear here, day by day.",
                        style = t.body, color = c.textSecondary, textAlign = TextAlign.Center,
                    )
                }
            }
            return@LazyColumn
        }
        item(key = "week") { WeekCard(s) }
        items(withDoses, key = { it.date.toEpochDay() }) { day -> DaySection(day, s.now) }
    }
}

@Composable
private fun WeekCard(s: HistoryState) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val week = s.days.take(7).reversed()
    fun rate(days: List<DayPlan>): Int? {
        val (taken, due) = days.fold(0 to 0) { acc, d -> d.dueTotals(s.now).let { acc.first + it.first to acc.second + it.second } }
        return if (due == 0) null else (taken * 100f / due).roundToInt()
    }
    val week7 = rate(s.days.take(7))
    val month = rate(s.days)
    PremiumCard(
        Modifier
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(bottom = AppSpacing.section),
        contentPadding = PaddingValues(AppSpacing.cardPaddingLarge),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            week.forEach { day ->
                val (taken, due) = day.dueTotals(s.now)
                val isToday = day.date == s.now.toLocalDate()
                val letter = day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = "${relativeDayLabel(day.date)}: " +
                            if (day.isEmpty) "nothing scheduled" else "$taken of $due due doses taken"
                    },
                ) {
                    ProgressRing(
                        progress = if (due == 0) 0f else taken.toFloat() / due,
                        size = 34.dp,
                        stroke = 4.5.dp,
                        color = if (day.isEmpty) c.controlStroke else c.success,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(letter, style = t.caption2, color = if (isToday) c.accent else c.textSecondary)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth()) {
            Stat("Last 7 days", week7, Modifier.weight(1f))
            Stat("Last 30 days", month, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(label: String, percent: Int?, modifier: Modifier) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Column(modifier) {
        Text(label, style = t.secondaryMedium, color = c.textSecondary)
        Text(percent?.let { "$it%" } ?: "–", style = t.numberLarge, color = c.textPrimary)
        Text("of due doses taken", style = t.caption, color = c.textSecondary)
    }
}

@Composable
private fun DaySection(day: DayPlan, now: LocalDateTime) {
    val context = LocalContext.current
    val isToday = day.date == now.toLocalDate()
    val nowMinute = now.hour * 60 + now.minute
    fun loggedAt(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalTime().let { it.hour * 60 + it.minute }

    val entries = buildList {
        day.fixed.forEach { d ->
            val time = formatTime(context, d.minute ?: 0)
            val outcome = when {
                d.isTaken -> Outcome.TAKEN
                d.isSkipped -> Outcome.SKIPPED
                isToday && (d.minute ?: 0) > nowMinute -> Outcome.UPCOMING
                else -> Outcome.MISSED
            }
            val label = when (outcome) {
                Outcome.TAKEN -> "Taken ${formatTime(context, loggedAt(d.log!!.loggedAt))}"
                Outcome.SKIPPED -> "Skipped"
                Outcome.UPCOMING -> "Due $time"
                Outcome.MISSED -> if (isToday) "Not taken" else "Missed"
            }
            add(HistoryEntry(d.medicine.name, listOf(time, d.medicine.detailLine()).filter { it.isNotBlank() }.joinToString(" · "), outcome, label))
        }
        day.onceDaily.forEach { d ->
            val outcome = when {
                d.isTaken -> Outcome.TAKEN
                d.isSkipped -> Outcome.SKIPPED
                isToday -> Outcome.UPCOMING
                else -> Outcome.MISSED
            }
            val label = when (outcome) {
                Outcome.TAKEN -> "Taken ${formatTime(context, loggedAt(d.log!!.loggedAt))}"
                Outcome.SKIPPED -> "Skipped"
                Outcome.UPCOMING -> "Any time today"
                Outcome.MISSED -> "Missed"
            }
            add(HistoryEntry(d.medicine.name, listOf("Once daily", d.medicine.detailLine()).filter { it.isNotBlank() }.joinToString(" · "), outcome, label))
        }
        day.applications.forEach { a ->
            val outcome = when {
                a.isComplete -> Outcome.TAKEN
                isToday -> Outcome.UPCOMING
                else -> Outcome.MISSED
            }
            add(HistoryEntry(a.medicine.name, a.medicine.detailLine(), outcome, "${a.taken} of ${a.total} applied"))
        }
    }.sortedBy { it.outcome == Outcome.UPCOMING }

    val (taken, due) = day.dueTotals(now)
    Column(
        Modifier
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(bottom = AppSpacing.section),
    ) {
        GroupedSection(header = "${relativeDayLabel(day.date)} · $taken of $due taken") {
            entries.forEachIndexed { i, e ->
                if (i > 0) GroupedDivider(52.dp)
                HistoryRow(e)
            }
        }
    }
}

@Composable
private fun HistoryRow(e: HistoryEntry) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val (icon: ImageVector, tint: Color) = when (e.outcome) {
        Outcome.TAKEN -> Icons.Rounded.CheckCircle to c.success
        Outcome.SKIPPED -> Icons.Outlined.RemoveCircleOutline to c.textSecondary
        Outcome.MISSED -> Icons.Outlined.ErrorOutline to c.warning
        Outcome.UPCOMING -> Icons.Outlined.Schedule to c.textSecondary
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(e.name, style = t.bodyMedium, color = c.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (e.detail.isNotBlank()) Text(e.detail, style = t.caption.copy(fontFeatureSettings = "tnum"), color = c.textSecondary)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            e.label,
            style = t.secondary.copy(fontFeatureSettings = "tnum"),
            color = when (e.outcome) {
                Outcome.MISSED -> c.warning
                Outcome.TAKEN -> c.textPrimary
                else -> c.textSecondary
            },
        )
    }
}

