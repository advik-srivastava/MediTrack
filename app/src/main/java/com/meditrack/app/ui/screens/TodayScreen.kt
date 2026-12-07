package com.meditrack.app.ui.screens

import com.meditrack.app.data.UserProfile
import com.meditrack.app.ui.ProfileSheet
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meditrack.app.AppContainer
import com.meditrack.app.appContainer
import com.meditrack.app.data.ApplicationsItem
import com.meditrack.app.data.DayPlan
import com.meditrack.app.data.DoseItem
import com.meditrack.app.data.DoseStatus
import com.meditrack.app.ui.ReminderPermissions
import com.meditrack.app.ui.SystemSettings
import com.meditrack.app.ui.components.Avatar
import com.meditrack.app.ui.components.CircleIconButton
import com.meditrack.app.ui.components.IconTile
import com.meditrack.app.ui.components.LargeTitleHeader
import com.meditrack.app.ui.components.PremiumCard
import com.meditrack.app.ui.components.PrimaryButton
import com.meditrack.app.ui.components.ProgressRing
import com.meditrack.app.ui.components.appClickable
import com.meditrack.app.ui.components.detailLine
import com.meditrack.app.ui.formatDuration
import com.meditrack.app.ui.formatTime
import com.meditrack.app.ui.longDate
import com.meditrack.app.ui.rememberReminderPermissions
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** Emits the current time at every minute boundary. */
fun minuteClock(): Flow<LocalDateTime> = flow {
    while (true) {
        val now = LocalDateTime.now()
        emit(now)
        delay((60 - now.second) * 1000L - now.nano / 1_000_000 + 50)
    }
}

class TodayViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository

    val now: StateFlow<LocalDateTime> = minuteClock()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocalDateTime.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    val plan: StateFlow<DayPlan?> = now.map { it.toLocalDate() }
        .distinctUntilChanged()
        .flatMapLatest { repo.observeDay(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val profile: StateFlow<UserProfile?> = container.settings.settings.map { it.profile }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val profileName: StateFlow<String> = profile.map { it?.name.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")
    val alarmsOn: StateFlow<Boolean> = container.settings.settings.map { it.reminders.alarmsEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)
    fun saveProfile(p: UserProfile) = viewModelScope.launch { container.settings.saveProfile(p) }

    fun toggle(item: DoseItem) = viewModelScope.launch { repo.toggleDose(item) }
    fun skip(item: DoseItem) = viewModelScope.launch {
        repo.setDose(item, if (item.isSkipped) null else DoseStatus.SKIPPED)
    }
    fun changeApplications(item: ApplicationsItem, increment: Boolean) =
        viewModelScope.launch { repo.changeApplications(item, increment) }
}

@Composable
fun TodayScreen(
    bottomPadding: Dp,
    onAddMedicine: () -> Unit,
    onEditMedicine: (Long) -> Unit,
    onOpenProfile: () -> Unit,
) {
    val context = LocalContext.current
    val vm: TodayViewModel = viewModel { TodayViewModel(context.appContainer) }
    val plan by vm.plan.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val name by vm.profileName.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val alarmsOn by vm.alarmsOn.collectAsStateWithLifecycle()
    var editProfile by rememberSaveable { mutableStateOf(false) }
    val permissions = rememberReminderPermissions()
    val c = MediTrackTheme.colors
    val nowMinute = now.hour * 60 + now.minute

    var openDose by remember { mutableStateOf<DoseItem?>(null) }
    var openApp by remember { mutableStateOf<ApplicationsItem?>(null) }
    val actions = remember(vm) {
        DoseActions(
            toggle = vm::toggle,
            skip = vm::skip,
            openDose = { openDose = it },
            changeApplications = vm::changeApplications,
            openApplications = { openApp = it },
        )
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
    ) {
        item(key = "header") {
            val first = name.trim().split(" ").firstOrNull().orEmpty()
            LargeTitleHeader(
                title = if (first.isBlank()) "Today" else "Hi, $first",
                eyebrow = "${greetingFor(now.toLocalTime())} · ${now.toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.getDefault()))}",
                modifier = Modifier.statusBarsPadding(),
            ) {
                CircleIconButton(Icons.Rounded.Add, "Add medicine", onAddMedicine)
                Box(
                    Modifier
                        .size(48.dp)
                        .appClickable(onOpenProfile, onClickLabel = "Open profile and settings")
                        .semantics { contentDescription = "Profile" },
                    contentAlignment = Alignment.Center,
                ) { Avatar(name) }
            }
        }
        profile?.takeIf { !it.isComplete }?.let { pr ->
            item(key = "profile") { CompleteProfileCard(pr, onClick = { editProfile = true }) }
        }
        val p = plan
        when {
            p == null -> Unit
            p.isEmpty -> item(key = "empty") { EmptyToday(onAddMedicine) }
            else -> {
                item(key = "summary") { SummaryCard(p) }
                val needsAlarm = alarmsOn && p.fixed.any { it.medicine.alarmEnabled }
                if (needsAlarm && (!permissions.allCritical || !permissions.overApps)) {
                    item(key = "permissions") { PermissionNotice(permissions) }
                }
                p.nextDose(nowMinute)?.let { next ->
                    item(key = "next") { NextDoseCard(next, nowMinute, onTake = { vm.toggle(next) }) }
                }
                doseSections(p, nowMinute, showTreatment = true, actions = actions)
            }
        }
    }

    openDose?.let { d ->
        val fresh = plan?.let { p -> (p.fixed + p.onceDaily).firstOrNull { it.key == d.key } } ?: d
        DoseDetailSheet(
            dose = fresh,
            onToggle = { vm.toggle(fresh) },
            onSkip = { vm.skip(fresh) },
            onEdit = { onEditMedicine(fresh.medicine.id) },
            onDismiss = { openDose = null },
        )
    }
    if (editProfile) {
        profile?.let { pr -> ProfileSheet(pr, onSave = vm::saveProfile, onDismiss = { editProfile = false }) }
    }
    openApp?.let { a ->
        val fresh = plan?.applications?.firstOrNull { it.key == a.key } ?: a
        ApplicationsDetailSheet(
            item = fresh,
            onChange = { vm.changeApplications(fresh, it) },
            onEdit = { onEditMedicine(fresh.medicine.id) },
            onDismiss = { openApp = null },
        )
    }
}

@Composable
private fun SummaryCard(plan: DayPlan) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val done = plan.total > 0 && plan.taken >= plan.total
    val percent = (plan.progress * 100).toInt().coerceIn(0, 100)
    PremiumCard(
        Modifier
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(bottom = 12.dp),
        contentPadding = PaddingValues(AppSpacing.cardPaddingLarge),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = plan.progress,
                size = 108.dp,
                stroke = 9.dp,
                color = if (done) c.success else c.accent,
                description = "${plan.taken} of ${plan.total} doses taken",
            ) {
                if (done) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .background(c.success, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = c.onSuccess, modifier = Modifier.size(30.dp))
                    }
                } else {
                    // Number and % sign sized apart so three digits always fit inside the ring.
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$percent", style = t.title.copy(fontSize = 26.sp, lineHeight = 30.sp, fontFeatureSettings = "tnum"), color = c.textPrimary)
                        Text("%", style = t.captionMedium, color = c.textSecondary, modifier = Modifier.padding(start = 1.dp, bottom = 4.dp))
                    }
                }
            }
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(if (done) "All done" else "Today's progress", style = t.captionMedium, color = if (done) c.success else c.textSecondary)
                Spacer(Modifier.height(2.dp))
                Text(
                    buildAnnotatedString {
                        append(plan.taken.toString())
                        withStyle(SpanStyle(color = c.textSecondary, fontSize = t.title.fontSize)) { append(" / ${plan.total}") }
                    },
                    style = t.numberLarge,
                    color = c.textPrimary,
                )
                Text(
                    if (done) "Every dose is logged. Nice work." else "doses taken",
                    style = t.secondary,
                    color = c.textSecondary,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(c.separator),
        )
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SummaryStat("Taken", plan.taken, c.success)
            SummaryStat("Pending", plan.pending, c.accent.copy(alpha = 0.55f))
            SummaryStat("Skipped", plan.skipped, c.warning)
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: Int, dot: androidx.compose.ui.graphics.Color) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) {},
    ) {
        Box(
            Modifier
                .size(8.dp)
                .background(dot, CircleShape),
        )
        Spacer(Modifier.width(8.dp))
        Text("$value", style = t.bodyMedium.copy(fontFeatureSettings = "tnum"), color = c.textPrimary)
        Spacer(Modifier.width(4.dp))
        Text(label, style = t.secondary, color = c.textSecondary)
    }
}

@Composable
private fun NextDoseCard(next: DoseItem, nowMinute: Int, onTake: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val context = LocalContext.current
    val minute = next.minute ?: 0
    val overdue = minute < nowMinute
    val whenText = when {
        overdue -> "${formatDuration(nowMinute - minute)} ago"
        minute == nowMinute -> "Due now"
        else -> "In ${formatDuration(minute - nowMinute)}"
    }
    PremiumCard(
        Modifier
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(bottom = AppSpacing.section),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Outlined.Alarm, if (overdue) c.warning else c.accent, size = 40.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "${if (overdue) "Overdue" else "Up next"} · ${formatTime(context, minute)}",
                    style = t.secondaryMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (overdue) c.warning else c.textSecondary,
                )
                Text(next.medicine.name, style = t.headline, color = c.textPrimary)
                val detail = listOf(next.medicine.detailLine(), whenText).filter { it.isNotEmpty() }.joinToString(" · ")
                Text(detail, style = t.secondary, color = c.textSecondary)
            }
            Spacer(Modifier.width(12.dp))
            val haptics = MediTrackTheme.haptics
            PrimaryButton(text = "Take", onClick = { haptics.confirm(); onTake() })
        }
    }
}

@Composable
private fun CompleteProfileCard(profile: UserProfile, onClick: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    PremiumCard(
        Modifier
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(bottom = 12.dp),
        onClick = onClick,
        onClickLabel = "Complete your profile",
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = profile.completedFields / profile.totalFields.toFloat(),
                size = 48.dp,
                stroke = 5.dp,
                color = c.accent,
                description = "${profile.completedFields} of ${profile.totalFields} details added",
            ) {
                Text("${profile.completedFields}/${profile.totalFields}", style = t.caption2.copy(fontFeatureSettings = "tnum"), color = c.textPrimary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Complete your profile", style = t.headline, color = c.textPrimary)
                Text("Add your ${profile.missingSummary}.", style = t.secondary, color = c.textSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = c.textSecondary)
        }
    }
}

@Composable
private fun PermissionNotice(p: ReminderPermissions) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val context = LocalContext.current
    val (title, body, intent) = when {
        !p.notifications -> Triple("Notifications are off", "Turn them on so dose alarms can reach you.", SystemSettings.notifications(context))
        !p.exactAlarms -> Triple("Alarms may be late", "Allow Alarms & reminders so MediTrack rings exactly on time.", SystemSettings.exactAlarms(context))
        !p.fullScreen -> Triple("Full-screen alerts are off", "Allow them so the SOS alarm can appear on your lock screen.", SystemSettings.fullScreen(context))
        else -> Triple("Show alarms over other apps", "Allow Display over other apps so the alarm opens on top of whatever you're using.", SystemSettings.overApps(context))
    }
    PremiumCard(
        Modifier
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(bottom = 12.dp),
        onClick = { SystemSettings.open(context, intent) },
        onClickLabel = "Open system settings",
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Outlined.NotificationsOff, c.warning, size = 40.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = t.headline, color = c.textPrimary)
                Text(body, style = t.secondary, color = c.textSecondary)
                Spacer(Modifier.height(4.dp))
                Text("Open settings", style = t.secondaryMedium, color = c.accent)
            }
        }
    }
}

@Composable
private fun EmptyToday(onAdd: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProgressRing(progress = 0f, size = 88.dp, stroke = 10.dp, color = c.accent)
        Spacer(Modifier.height(8.dp))
        Text("Nothing scheduled", style = t.title, color = c.textPrimary, textAlign = TextAlign.Center)
        Text(
            "Add a medicine and MediTrack will remind you when it's time.",
            style = t.body,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        PrimaryButton("Add medicine", onAdd, icon = Icons.Rounded.Add)
    }
}

