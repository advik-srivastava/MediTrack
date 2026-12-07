package com.meditrack.app.ui.screens

import androidx.compose.material.icons.outlined.Layers
import com.meditrack.app.data.Gender
import com.meditrack.app.data.UserProfile
import com.meditrack.app.ui.ProfileSheet
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AlarmOn
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.SystemUpdate
import com.meditrack.app.update.UpdateState
import androidx.compose.material.icons.outlined.MotionPhotosOff
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meditrack.app.AppContainer
import com.meditrack.app.appContainer
import com.meditrack.app.data.AppSettings
import com.meditrack.app.data.AppearanceSettings
import com.meditrack.app.data.ReminderSettings
import com.meditrack.app.ui.SystemSettings
import com.meditrack.app.ui.components.Avatar
import com.meditrack.app.ui.components.ConfirmDialog
import com.meditrack.app.ui.components.FormTextField
import com.meditrack.app.ui.components.GroupedDivider
import com.meditrack.app.ui.components.GroupedSection
import com.meditrack.app.ui.components.LargeTitleHeader
import com.meditrack.app.ui.components.ListRow
import com.meditrack.app.ui.components.PremiumBottomSheet
import com.meditrack.app.ui.components.SegmentedControl
import com.meditrack.app.ui.components.SelectionSheet
import com.meditrack.app.ui.components.TileDividerInset
import com.meditrack.app.ui.components.ToggleRow
import com.meditrack.app.ui.components.appClickable
import com.meditrack.app.ui.rememberReminderPermissions
import com.meditrack.app.ui.theme.AccentOption
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.DarkStyle
import com.meditrack.app.ui.theme.MediTrackTheme
import com.meditrack.app.ui.theme.ThemeMode
import com.meditrack.app.ui.theme.accentColor
import com.meditrack.app.ui.theme.contrastRatio
import com.meditrack.app.ui.theme.deriveAccessibleAccent
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.settings

    val settings: StateFlow<AppSettings?> = repo.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun appearance(transform: (AppearanceSettings) -> AppearanceSettings) =
        viewModelScope.launch { repo.updateAppearance(transform) }

    fun reminders(transform: (ReminderSettings) -> ReminderSettings) =
        viewModelScope.launch { repo.updateReminders(transform) }

    fun setAlarmsEnabled(on: Boolean) = viewModelScope.launch {
        repo.updateReminders { it.copy(alarmsEnabled = on) }
        if (on) container.scheduler.rescheduleAll() else com.meditrack.app.alarm.AlarmController.disableAll(container.appContext)
    }

    fun restoreAppearance() = viewModelScope.launch { repo.restoreDefaultAppearance() }
    fun saveProfile(p: UserProfile) = viewModelScope.launch { repo.saveProfile(p) }
    fun testAlarm() = container.scheduler.scheduleTest()
}

private enum class SettingsSheet { NAME, SNOOZE, REPEAT, MAX_REPEATS, CUSTOM_ACCENT }

@Composable
fun SettingsScreen(bottomPadding: Dp, onOpenAbout: () -> Unit = {}) {
    val context = LocalContext.current
    val vm: SettingsViewModel = viewModel { SettingsViewModel(context.appContainer) }
    val settings by vm.settings.collectAsStateWithLifecycle()
    val s = settings ?: return
    val a = s.appearance
    val r = s.reminders
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val haptics = MediTrackTheme.haptics
    val permissions = rememberReminderPermissions()

    var sheet by remember { mutableStateOf<SettingsSheet?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    var testScheduled by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (!it) SystemSettings.open(context, SystemSettings.notifications(context))
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(start = AppSpacing.screenHorizontal, end = AppSpacing.screenHorizontal, bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
    ) {
        item(key = "header") {
            LargeTitleHeader("Settings", Modifier.statusBarsPadding(), horizontalPadding = 0.dp)
        }

        item(key = "profile") {
            GroupedSection {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .appClickable({ sheet = SettingsSheet.NAME }, scale = false, highlight = true, onClickLabel = "Edit your profile")
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(s.profileName, size = 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        val pr = s.profile
                        Text(pr.name.ifBlank { "Add your name" }, style = t.headline, color = c.textPrimary)
                        Text(
                            if (pr.isComplete) profileSummary(pr) else "Profile ${pr.completedFields * 100 / pr.totalFields}% complete · Add ${pr.missingSummary}",
                            style = t.secondary,
                            color = if (pr.isComplete) c.textSecondary else c.accent,
                        )
                    }
                }
            }
        }

        item(key = "appearance") {
            GroupedSection(header = "Appearance") {
                AppearanceSelector(a.themeMode) { mode ->
                    haptics.selection()
                    vm.appearance { it.copy(themeMode = mode) }
                }
                GroupedDivider()
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.DarkMode, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Dark style", style = t.body, color = c.textPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    SegmentedControl(
                        options = DarkStyle.entries,
                        selected = a.darkStyle,
                        onSelect = { style -> vm.appearance { it.copy(darkStyle = style) } },
                        label = { it.label },
                    )
                }
                GroupedDivider()
                AccentPicker(
                    selected = a.accent,
                    customSeed = a.customAccent,
                    onSelect = { option ->
                        haptics.selection()
                        if (option == AccentOption.CUSTOM) sheet = SettingsSheet.CUSTOM_ACCENT
                        else vm.appearance { it.copy(accent = option) }
                    },
                )
            }
        }

        item(key = "motion") {
            GroupedSection(
                header = "Motion and feedback",
                footer = "MediTrack also follows Android's Remove animations setting. Without transparency, the tab bar uses a solid surface.",
            ) {
                ToggleRow("Haptic feedback", a.haptics, { on -> vm.appearance { it.copy(haptics = on) } }, icon = Icons.Outlined.TouchApp)
                GroupedDivider(TileDividerInset)
                ToggleRow("Animations", a.animations, { on -> vm.appearance { it.copy(animations = on) } }, icon = Icons.Outlined.Animation)
                GroupedDivider(TileDividerInset)
                ToggleRow("Reduce motion", a.reduceMotion, { on -> vm.appearance { it.copy(reduceMotion = on) } }, icon = Icons.Outlined.MotionPhotosOff)
                GroupedDivider(TileDividerInset)
                ToggleRow(
                    "Reduce transparency", a.reduceTransparency,
                    { on -> vm.appearance { it.copy(reduceTransparency = on) } }, icon = Icons.Outlined.BlurOn,
                )
                GroupedDivider(TileDividerInset)
                ListRow(
                    "Restore default appearance",
                    icon = Icons.Outlined.RestartAlt,
                    titleColor = c.accent,
                    onClick = { confirmRestore = true },
                    chevron = false,
                )
            }
        }

        item(key = "reminders") {
            GroupedSection(
                header = "Alarms",
                footer = when {
                    !r.alarmsEnabled -> "All alarms are off. Your doses still show on Today, but nothing will ring."
                    testScheduled -> "A test alarm will ring in about 5 seconds. Lock your phone to see it on the lock screen."
                    else -> "If a dose stays unmarked, the SOS alarm rings again until the repeat limit."
                },
            ) {
                ToggleRow(
                    "Medicine alarms", r.alarmsEnabled, { on -> haptics.selection(); vm.setAlarmsEnabled(on) },
                    icon = Icons.Outlined.Alarm,
                    subtitle = if (r.alarmsEnabled) "Ring when a dose is due" else "Off for every medicine",
                )
                if (r.alarmsEnabled) {
                    GroupedDivider(TileDividerInset)
                    ListRow("Snooze for", icon = Icons.Outlined.Snooze, value = "${r.snoozeMinutes} min", onClick = { sheet = SettingsSheet.SNOOZE })
                    GroupedDivider(TileDividerInset)
                    ListRow("Repeat SOS every", icon = Icons.Outlined.Repeat, value = "${r.repeatMinutes} min", onClick = { sheet = SettingsSheet.REPEAT })
                    GroupedDivider(TileDividerInset)
                    ListRow(
                        "Repeat up to", icon = Icons.Outlined.AlarmOn,
                        value = if (r.maxRepeats == 1) "1 time" else "${r.maxRepeats} times",
                        onClick = { sheet = SettingsSheet.MAX_REPEATS },
                    )
                    GroupedDivider(TileDividerInset)
                    ToggleRow("Vibrate", r.vibrate, { on -> vm.reminders { it.copy(vibrate = on) } }, icon = Icons.Outlined.Vibration)
                    GroupedDivider(TileDividerInset)
                    ListRow(
                        "Test alarm",
                        icon = Icons.Outlined.Alarm,
                        titleColor = c.accent,
                        onClick = { haptics.confirm(); vm.testAlarm(); testScheduled = true },
                        chevron = false,
                    )
                }
            }
        }

        item(key = "permissions") {
            GroupedSection(
                header = "Permissions",
                footer = "These keep alarms on time, on top of other apps and on the lock screen. MediTrack never unlocks your phone.",
            ) {
                ListRow(
                    "Notifications", icon = Icons.Outlined.Notifications,
                    value = if (permissions.notifications) "Allowed" else "Off",
                    onClick = {
                        if (!permissions.notifications && Build.VERSION.SDK_INT >= 33) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            SystemSettings.open(context, SystemSettings.notifications(context))
                        }
                    },
                )
                GroupedDivider(TileDividerInset)
                ListRow(
                    "Alarms and reminders", icon = Icons.Outlined.Alarm,
                    value = if (permissions.exactAlarms) "Allowed" else "Off",
                    onClick = { SystemSettings.open(context, SystemSettings.exactAlarms(context)) },
                )
                if (Build.VERSION.SDK_INT >= 34) {
                    GroupedDivider(TileDividerInset)
                    ListRow(
                        "Full-screen alerts", icon = Icons.Outlined.PhoneAndroid,
                        value = if (permissions.fullScreen) "Allowed" else "Off",
                        onClick = { SystemSettings.open(context, SystemSettings.fullScreen(context)) },
                    )
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    GroupedDivider(TileDividerInset)
                    ListRow(
                        "Show over other apps", icon = Icons.Outlined.Layers,
                        value = if (permissions.overApps) "Allowed" else "Off",
                        onClick = { SystemSettings.open(context, SystemSettings.overApps(context)) },
                    )
                }
                GroupedDivider(TileDividerInset)
                ListRow(
                    "Battery", icon = Icons.Outlined.BatteryChargingFull,
                    value = if (permissions.batteryUnrestricted) "Unrestricted" else "Optimised",
                    onClick = { SystemSettings.open(context, SystemSettings.battery()) },
                )
            }
        }

        item(key = "about") {
            GroupedSection {
                val updates = context.appContainer.updates
                val update by updates.state.collectAsStateWithLifecycle()
                ListRow("Version", icon = Icons.Outlined.Info, value = updates.currentVersion)
                GroupedDivider(TileDividerInset)
                ListRow(
                    "Check for updates",
                    icon = Icons.Outlined.SystemUpdate,
                    value = when (val u = update) {
                        UpdateState.Checking -> "Checking…"
                        UpdateState.UpToDate -> "Up to date"
                        is UpdateState.Available -> "${u.release.version} available"
                        is UpdateState.Downloading -> "Downloading ${(u.progress * 100).toInt()}%"
                        is UpdateState.ReadyToInstall -> "Ready to install"
                        is UpdateState.Failed -> "Couldn't check"
                        UpdateState.Idle -> null
                    },
                    onClick = { haptics.selection(); updates.checkNowAndShow() },
                )
                GroupedDivider(TileDividerInset)
                ListRow("About MediTrack", icon = Icons.Outlined.Favorite, onClick = onOpenAbout)
            }
        }

        item(key = "credit") {
            MadeWithLove(Modifier.fillMaxWidth().padding(top = 4.dp))
        }
    }

    when (sheet) {
        SettingsSheet.NAME -> ProfileSheet(s.profile, vm::saveProfile) { sheet = null }
        SettingsSheet.SNOOZE -> SelectionSheet(
            "Snooze for", listOf(5, 10, 15, 20, 30), r.snoozeMinutes, { "$it minutes" },
            onSelect = { v -> vm.reminders { it.copy(snoozeMinutes = v) } }, onDismiss = { sheet = null },
        )
        SettingsSheet.REPEAT -> SelectionSheet(
            "Repeat SOS every", listOf(5, 10, 15, 30), r.repeatMinutes, { "$it minutes" },
            onSelect = { v -> vm.reminders { it.copy(repeatMinutes = v) } }, onDismiss = { sheet = null },
        )
        SettingsSheet.MAX_REPEATS -> SelectionSheet(
            "Repeat up to", listOf(1, 2, 3, 5, 8), r.maxRepeats, { if (it == 1) "1 time" else "$it times" },
            onSelect = { v -> vm.reminders { it.copy(maxRepeats = v) } }, onDismiss = { sheet = null },
        )
        SettingsSheet.CUSTOM_ACCENT -> CustomAccentSheet(
            initial = a.customAccent,
            onSave = { seed -> haptics.confirm(); vm.appearance { it.copy(accent = AccentOption.CUSTOM, customAccent = seed) } },
            onDismiss = { sheet = null },
        )
        null -> Unit
    }
    if (confirmRestore) {
        ConfirmDialog(
            title = "Restore default appearance?",
            message = "Theme, dark style, accent colour, motion and haptics go back to their defaults. Your medicines aren't affected.",
            confirmLabel = "Restore",
            onConfirm = { haptics.confirm(); vm.restoreAppearance() },
            onDismiss = { confirmRestore = false },
        )
    }
}

/** System / Light / Dark with miniature previews, like Display & Brightness. */
@Composable
fun AppearanceSelector(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ThemeMode.entries.forEach { mode ->
            val isSelected = mode == selected
            Column(
                Modifier.selectable(
                    selected = isSelected,
                    role = Role.RadioButton,
                    interactionSource = null,
                    indication = null,
                    onClick = { if (!isSelected) onSelect(mode) },
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val border by animateColorAsState(if (isSelected) c.accent else c.separator, MediTrackTheme.motion.tween(200), label = "border")
                Box(
                    Modifier
                        .size(width = 64.dp, height = 104.dp)
                        .border(if (isSelected) 2.5.dp else 1.dp, border, RoundedCornerShape(14.dp))
                        .padding(4.dp)
                        .clip(RoundedCornerShape(10.dp)),
                ) {
                    ThemePreview(mode)
                }
                Spacer(Modifier.height(10.dp))
                Text(mode.label, style = t.secondaryMedium, color = c.textPrimary)
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(AppShapes.pill)
                        .background(if (isSelected) c.accent else Color.Transparent)
                        .border(if (isSelected) 0.dp else 1.5.dp, if (isSelected) Color.Transparent else c.controlStroke, AppShapes.pill),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) Icon(Icons.Rounded.Check, null, tint = c.onAccent, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ThemePreview(mode: ThemeMode) {
    val accent = MediTrackTheme.colors.accent
    Canvas(Modifier.fillMaxSize()) {
        fun drawPhone(bg: Color, card: Color, line: Color) {
            drawRect(bg)
            val w = size.width
            drawRoundRect(line, Offset(w * 0.14f, size.height * 0.1f), Size(w * 0.5f, 6.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx()))
            listOf(0.24f, 0.5f).forEach { y ->
                drawRoundRect(card, Offset(w * 0.1f, size.height * y), Size(w * 0.8f, size.height * 0.2f), androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
                drawCircle(accent, 3.5.dp.toPx(), Offset(w * 0.24f, size.height * (y + 0.1f)))
                drawRoundRect(line, Offset(w * 0.36f, size.height * (y + 0.08f)), Size(w * 0.42f, 4.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            }
        }
        val light = Triple(Color(0xFFF2F2F7), Color.White, Color(0xFFC7C7CC))
        val dark = Triple(Color.Black, Color(0xFF1C1C1E), Color(0xFF48484A))
        when (mode) {
            ThemeMode.LIGHT -> drawPhone(light.first, light.second, light.third)
            ThemeMode.DARK -> drawPhone(dark.first, dark.second, dark.third)
            ThemeMode.SYSTEM -> {
                drawPhone(light.first, light.second, light.third)
                val half = Path().apply {
                    moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close()
                }
                clipPath(half) { drawPhone(dark.first, dark.second, dark.third) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPicker(selected: AccentOption, customSeed: Int, onSelect: (AccentOption) -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Column(Modifier.padding(16.dp)) {
        Text("Accent colour", style = t.body, color = c.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(selected.label, style = t.secondary, color = c.textSecondary)
        Spacer(Modifier.height(8.dp))
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
            maxItemsInEachRow = 4,
        ) {
            AccentOption.entries.forEach { option ->
                val isSelected = option == selected
                val color = accentColor(option, customSeed, c.isDark)
                Box(
                    Modifier
                        .size(48.dp)
                        .selectable(isSelected, role = Role.RadioButton, interactionSource = null, indication = null) { onSelect(option) }
                        .semantics { contentDescription = option.label },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Box(Modifier.size(40.dp).border(2.dp, color, AppShapes.pill))
                    }
                    val swatch = Modifier.size(30.dp).clip(AppShapes.pill)
                    if (option == AccentOption.CUSTOM) {
                        Box(swatch.background(Brush.sweepGradient(HueStops)))
                    } else {
                        Box(swatch.background(color))
                    }
                }
            }
        }
    }
}

private val HueStops = (0..6).map { Color.hsv(it * 60f % 360f, 0.75f, 0.95f) }

@Composable
private fun CustomAccentSheet(initial: Int, onSave: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val startHue = remember {
        FloatArray(3).also { ColorUtils.colorToHSL(initial, it) }[0]
    }
    var hue by remember { mutableFloatStateOf(startHue) }
    val seed = Color.hsl(hue, 0.75f, 0.5f)
    val light = deriveAccessibleAccent(seed, dark = false)
    val dark = deriveAccessibleAccent(seed, dark = true)

    PremiumBottomSheet(
        onDismiss = onDismiss,
        title = "Custom colour",
        leading = "Cancel" to {},
        trailing = "Use" to { onSave(seed.toArgb()) },
    ) {
        GroupedSection(
            footer = "MediTrack adjusts lightness so the colour stays readable in both appearances. Success, warning and SOS colours never change.",
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Hue", style = t.body, color = c.textPrimary)
                Spacer(Modifier.height(12.dp))
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                            .clip(AppShapes.pill)
                            .background(Brush.horizontalGradient(HueStops)),
                    )
                    Slider(
                        value = hue,
                        onValueChange = { hue = it },
                        valueRange = 0f..359f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.Transparent,
                            inactiveTrackColor = Color.Transparent,
                        ),
                        modifier = Modifier.semantics { contentDescription = "Hue" },
                    )
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VariantPreview("Light", light, Color(0xFFF2F2F7), Color.White, Modifier.weight(1f))
                    VariantPreview("Dark", dark, Color(0xFF000000), Color(0xFF1C1C1E), Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun VariantPreview(label: String, accent: Color, bg: Color, card: Color, modifier: Modifier) {
    val t = MediTrackTheme.type
    val text = if (bg.red > 0.5f) Color(0xFF1C1C1E) else Color.White
    Column(
        modifier
            .clip(AppShapes.small)
            .background(bg)
            .padding(12.dp),
    ) {
        Text(label, style = t.caption2, color = text.copy(alpha = 0.7f))
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(AppShapes.pill)
                .background(accent),
            contentAlignment = Alignment.Center,
        ) {
            Text("Take", style = t.secondaryMedium, color = com.meditrack.app.ui.theme.bestOn(accent))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            String.format(Locale.getDefault(), "%.1f:1", contrastRatio(accent, card)),
            style = t.numericSmall,
            color = text,
        )
    }
}

private fun profileSummary(p: UserProfile): String = listOfNotNull(
    p.gender?.takeIf { it != Gender.UNDISCLOSED }?.label,
    p.age?.let { "$it yrs" },
    p.heightCm?.let { "$it cm" },
    p.weightKg?.let { if (it % 1f == 0f) "${it.toInt()} kg" else String.format(Locale.US, "%.1f kg", it) },
).joinToString(" · ").ifEmpty { "Profile complete" }
