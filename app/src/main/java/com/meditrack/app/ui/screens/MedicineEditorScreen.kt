package com.meditrack.app.ui.screens

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import com.meditrack.app.ui.components.MedicinePhoto
import com.meditrack.app.ui.components.PremiumBottomSheet
import com.meditrack.app.ui.components.SheetActionRow
import com.meditrack.app.ui.components.TileDividerInset
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meditrack.app.AppContainer
import com.meditrack.app.appContainer
import com.meditrack.app.data.MealInstruction
import com.meditrack.app.data.Medicine
import com.meditrack.app.data.MedicineForm
import com.meditrack.app.data.ScheduleType
import com.meditrack.app.data.Treatment
import com.meditrack.app.ui.components.ConfirmDialog
import com.meditrack.app.ui.components.DatePickerSheet
import com.meditrack.app.ui.components.FormTextField
import com.meditrack.app.ui.components.GroupedDivider
import com.meditrack.app.ui.components.GroupedSection
import com.meditrack.app.ui.components.InlineError
import com.meditrack.app.ui.components.ListRow
import com.meditrack.app.ui.components.SegmentedControl
import com.meditrack.app.ui.components.SelectableChip
import com.meditrack.app.ui.components.SelectionSheet
import com.meditrack.app.ui.components.Stepper
import com.meditrack.app.ui.components.TextAction
import com.meditrack.app.ui.components.TimePickerSheet
import com.meditrack.app.ui.components.ToggleRow
import com.meditrack.app.ui.components.appClickable
import com.meditrack.app.ui.components.icon
import com.meditrack.app.ui.formatTime
import com.meditrack.app.ui.shortDate
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme
import com.meditrack.app.ui.theme.categoryColor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Times of day offered when a medicine is taken two or three times a day. */
enum class DayPart(val label: String, val defaultMinute: Int) {
    MORNING("Morning", 8 * 60),
    AFTERNOON("Afternoon", 14 * 60),
    NIGHT("Night", 21 * 60);

    companion object {
        fun of(minute: Int): DayPart = when {
            minute < 12 * 60 -> MORNING
            minute < 17 * 60 -> AFTERNOON
            else -> NIGHT
        }
    }
}

private val Units = listOf("mg", "mcg", "g", "ml", "IU", "tablet", "capsule", "drop", "puff", "spray", "application", "unit")

/** Form state for adding or editing a medicine. */
class MedicineEditorViewModel(
    container: AppContainer,
    private val medicineId: Long?,
    presetTreatmentId: Long?,
) : ViewModel() {
    private val repo = container.repository
    private val appContext = container.appContext
    private var original: Medicine? = null
    private var saved = false

    var loaded by mutableStateOf(medicineId == null)
    var name by mutableStateOf("")
    var amount by mutableStateOf("")
    var unit by mutableStateOf("mg")
    var form by mutableStateOf(MedicineForm.TABLET)
    var treatmentId by mutableStateOf(presetTreatmentId)
    var scheduleType by mutableStateOf(ScheduleType.FIXED_TIMES)
    var times by mutableStateOf(listOf(8 * 60))
    var applications by mutableStateOf(3)
    var meal by mutableStateOf(MealInstruction.NONE)
    var alarm by mutableStateOf(true)
    var daysMask by mutableStateOf(Medicine.EVERY_DAY)
    var startDay by mutableStateOf(LocalDate.now().toEpochDay())
    var endDay by mutableStateOf<Long?>(null)
    var notes by mutableStateOf("")
    var nameTouched by mutableStateOf(false)
    var photoPath by mutableStateOf<String?>(null)
    var photoBusy by mutableStateOf(false)

    /** Chosen times of day, in pick order, when taken 2 or 3 times a day. Empty otherwise. */
    var parts by mutableStateOf<List<DayPart>>(emptyList())
        private set
    private var partTimes by mutableStateOf<Map<DayPart, Int>>(emptyMap())
    val usesDayParts: Boolean get() = times.size in 2..3 && parts.size == times.size
    /** Rows to show, in the order of the day. */
    val sortedParts: List<DayPart> get() = parts.sortedBy { it.ordinal }

    val treatments: StateFlow<List<Treatment>> = repo.treatments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val isEditing: Boolean get() = medicineId != null

    init {
        if (medicineId != null) viewModelScope.launch {
            repo.getMedicine(medicineId)?.let { m ->
                original = m
                name = m.name
                val parts = m.dosage.trim().split(" ", limit = 2)
                if (parts.size == 2 && parts[0].replace(",", ".").toDoubleOrNull() != null) {
                    amount = parts[0]; unit = parts[1]
                } else {
                    amount = m.dosage; unit = ""
                }
                form = m.form
                treatmentId = m.treatmentId
                scheduleType = m.scheduleType
                times = m.times.ifEmpty { listOf(8 * 60) }
                applications = m.applicationsPerDay.coerceAtLeast(1)
                meal = m.meal
                alarm = m.alarmEnabled
                daysMask = m.daysMask
                startDay = m.startDay
                endDay = m.endDay
                notes = m.notes
                photoPath = m.photoPath
                adoptDayParts()
            }
            loaded = true
        }
    }

    val nameError: String? get() = if (nameTouched && name.isBlank()) "Enter the medicine name." else null
    val amountError: String?
        get() = if (amount.isNotBlank() && unit.isNotBlank() && amount.replace(",", ".").toDoubleOrNull() == null) "Use a number, such as 500 or 2.5." else null
    val daysError: String? get() = if (daysMask == 0) "Choose at least one day." else null
    val canSave: Boolean
        get() = name.isNotBlank() && amountError == null && daysError == null &&
            (scheduleType != ScheduleType.FIXED_TIMES || times.isNotEmpty())

    /** How many times a day: 1, 2, 3, or 4+ (4 and up use plain numbered doses). */
    fun setFrequency(n: Int) {
        when (n) {
            1 -> { times = listOf(times.firstOrNull() ?: 8 * 60); parts = emptyList() }
            2, 3 -> {
                parts = if (n == 3) DayPart.entries.toList() else listOf(DayPart.MORNING, DayPart.NIGHT)
                syncTimesFromParts()
            }
            else -> { times = listOf(8 * 60, 12 * 60, 16 * 60, 20 * 60); parts = emptyList() }
        }
    }

    /** With two doses, tapping a new time of day swaps out the one picked longest ago. */
    fun pickPart(p: DayPart) {
        if (p in parts || times.size !in 2..3) return
        parts = parts.drop(1) + p
        syncTimesFromParts()
    }

    private fun syncTimesFromParts() {
        times = parts.sortedBy { it.ordinal }.map { partTimes[it] ?: it.defaultMinute }
    }

    /** For an existing medicine: label its 2 or 3 times as morning, afternoon and night when they fall that way. */
    private fun adoptDayParts() {
        if (times.size !in 2..3) return
        val derived = times.map { DayPart.of(it) }
        if (derived.distinct().size == times.size) {
            parts = derived
            partTimes = derived.zip(times).toMap()
        }
    }

    fun addTime() {
        val last = times.maxOrNull() ?: (8 * 60 - 6 * 60)
        val next = listOf(8 * 60, 14 * 60, 20 * 60, 22 * 60).firstOrNull { it > last } ?: ((last + 60) % (24 * 60))
        times = (times + next).distinct().sorted()
    }

    fun setTime(index: Int, minute: Int) {
        if (usesDayParts) {
            val p = sortedParts[index]
            partTimes = partTimes + (p to minute)
            syncTimesFromParts()
        } else {
            times = times.toMutableList().also { it[index] = minute }.distinct().sorted()
        }
    }

    fun removeTime(index: Int) {
        times = times.toMutableList().also { it.removeAt(index) }
    }

    fun setPhoto(uri: android.net.Uri) = viewModelScope.launch {
        photoBusy = true
        val path = com.meditrack.app.ui.components.MedicinePhotos.import(appContext, uri)
        photoBusy = false
        if (path != null) {
            discardUnsavedPhoto()
            photoPath = path
        }
    }

    fun removePhoto() {
        discardUnsavedPhoto()
        photoPath = null
    }

    /** Deletes a photo taken in this session that hasn't been saved yet. */
    private fun discardUnsavedPhoto() {
        if (photoPath != null && photoPath != original?.photoPath) com.meditrack.app.ui.components.MedicinePhotos.delete(photoPath)
    }

    override fun onCleared() {
        if (!saved) discardUnsavedPhoto()
    }

    fun save(onSaved: () -> Unit) = viewModelScope.launch {
        val dosage = listOf(amount.trim(), unit.trim()).filter { it.isNotEmpty() }.joinToString(" ")
            .takeIf { amount.isNotBlank() } ?: ""
        val base = original ?: Medicine(name = name, startDay = startDay)
        repo.saveMedicine(
            base.copy(
                name = name,
                dosage = dosage,
                form = form,
                treatmentId = treatmentId,
                scheduleType = scheduleType,
                times = if (scheduleType == ScheduleType.FIXED_TIMES) times.distinct().sorted() else emptyList(),
                applicationsPerDay = if (scheduleType == ScheduleType.APPLICATIONS) applications else 0,
                meal = meal,
                alarmEnabled = alarm,
                daysMask = daysMask,
                startDay = startDay,
                endDay = endDay,
                notes = notes.trim(),
                photoPath = photoPath,
            ),
        )
        saved = true
        original?.photoPath?.takeIf { it != photoPath }?.let { com.meditrack.app.ui.components.MedicinePhotos.delete(it) }
        onSaved()
    }

    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        original?.let { repo.deleteMedicine(it) }
        saved = true
        com.meditrack.app.ui.components.MedicinePhotos.delete(photoPath)
        original?.photoPath?.let { com.meditrack.app.ui.components.MedicinePhotos.delete(it) }
        onDone()
    }
}

private enum class EditorSheet { FORM, UNIT, TREATMENT, START, END, PHOTO }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedicineEditorScreen(
    medicineId: Long?,
    treatmentId: Long?,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val vm: MedicineEditorViewModel = viewModel(key = "editor-$medicineId-$treatmentId") {
        MedicineEditorViewModel(context.appContainer, medicineId, treatmentId)
    }
    val treatments by vm.treatments.collectAsStateWithLifecycle()
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val haptics = MediTrackTheme.haptics
    val motion = MediTrackTheme.motion

    var sheet by remember { mutableStateOf<EditorSheet?>(null) }
    var editingTime by remember { mutableStateOf<Int?>(null) }
    var advanced by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    // Ask for notification permission in context: when the first alarm-backed medicine is saved.
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onClose() }
    fun saveAndClose() {
        haptics.confirm()
        vm.save {
            val needsAsk = Build.VERSION.SDK_INT >= 33 && vm.alarm && vm.scheduleType == ScheduleType.FIXED_TIMES &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            if (needsAsk) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else onClose()
        }
    }

    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { vm.setPhoto(it) }
    }
    var pendingCapture by rememberSaveable { mutableStateOf<android.net.Uri?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        pendingCapture?.takeIf { ok }?.let { vm.setPhoto(it) }
    }

    LaunchedEffect(vm.loaded) {
        if (vm.endDay != null || vm.daysMask != Medicine.EVERY_DAY || vm.notes.isNotBlank()) advanced = true
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding(),
    ) {
        // Toolbar: Cancel — title — Add/Save
        Box(
            Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 8.dp),
        ) {
            TextAction("Cancel", onClose, Modifier.align(Alignment.CenterStart))
            Text(
                if (vm.isEditing) "Edit medicine" else "New medicine",
                style = t.headline,
                color = c.textPrimary,
                modifier = Modifier.align(Alignment.Center),
            )
            TextAction(
                if (vm.isEditing) "Save" else "Add",
                { vm.nameTouched = true; if (vm.canSave) saveAndClose() },
                Modifier.align(Alignment.CenterEnd),
                enabled = vm.canSave,
                emphasized = true,
            )
        }
        if (!vm.loaded) return@Column

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.screenHorizontal)
                .padding(top = 8.dp, bottom = 40.dp),
        ) {
            PhotoPicker(
                path = vm.photoPath,
                busy = vm.photoBusy,
                fallback = vm.form.icon(),
                onClick = { sheet = EditorSheet.PHOTO },
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp, bottom = 24.dp),
            )

            // Name and dosage
            GroupedSection {
                FormTextField(
                    vm.name, { vm.name = it }, "Medicine name",
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    error = vm.nameError,
                )
                GroupedDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FormTextField(
                        vm.amount, { vm.amount = it }, "Amount, e.g. 500",
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        error = vm.amountError,
                    )
                    Row(
                        Modifier
                            .height(52.dp)
                            .appClickable({ sheet = EditorSheet.UNIT }, onClickLabel = "Choose unit")
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(vm.unit.ifBlank { "Unit" }, style = t.body, color = c.accent)
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.accent, modifier = Modifier.size(20.dp).rotate(90f))
                    }
                }
            }
            vm.nameError?.let { InlineError(it) }
            vm.amountError?.let { InlineError(it) }

            Spacer(Modifier.height(AppSpacing.section))
            GroupedSection {
                ListRow("Form", value = vm.form.label, icon = vm.form.icon(), onClick = { sheet = EditorSheet.FORM })
                GroupedDivider(60.dp)
                val tr = treatments.firstOrNull { it.id == vm.treatmentId }
                ListRow(
                    "Treatment",
                    value = tr?.name ?: "None",
                    icon = tr?.category?.icon() ?: com.meditrack.app.data.TreatmentCategory.GENERAL.icon(),
                    iconTint = tr?.let { categoryColor(it.category, c.isDark) } ?: c.accent,
                    onClick = { sheet = EditorSheet.TREATMENT },
                )
            }

            // Schedule
            Spacer(Modifier.height(AppSpacing.section))
            GroupedSection(
                header = "Schedule",
                footer = when (vm.scheduleType) {
                    ScheduleType.FIXED_TIMES -> if (vm.alarm) "An alarm rings at each time until you mark the dose." else null
                    ScheduleType.ONCE_DAILY -> "Take it any time during the day. No alarm rings."
                    ScheduleType.APPLICATIONS -> "For drops, creams or sprays used several times a day. No alarm rings."
                },
            ) {
                Box(Modifier.padding(12.dp)) {
                    SegmentedControl(
                        options = ScheduleType.entries,
                        selected = vm.scheduleType,
                        onSelect = { vm.scheduleType = it },
                        label = {
                            when (it) {
                                ScheduleType.FIXED_TIMES -> "At set times"
                                ScheduleType.ONCE_DAILY -> "Once a day"
                                ScheduleType.APPLICATIONS -> "Several"
                            }
                        },
                    )
                }
                Column(Modifier.animateContentSize(motion.spring<androidx.compose.ui.unit.IntSize>())) {
                    when (vm.scheduleType) {
                        ScheduleType.FIXED_TIMES -> {
                            GroupedDivider()
                            FrequencyPicker(vm.times.size) { haptics.selection(); vm.setFrequency(it) }
                            if (vm.usesDayParts) {
                                GroupedDivider()
                                DayPartPicker(vm.parts, needed = vm.times.size) { vm.pickPart(it) }
                                vm.sortedParts.forEachIndexed { i, part ->
                                    GroupedDivider()
                                    TimeRow(
                                        label = part.label,
                                        time = formatTime(context, vm.times[i]),
                                        canRemove = false,
                                        onEdit = { editingTime = i },
                                        onRemove = {},
                                    )
                                }
                            } else {
                                vm.times.forEachIndexed { i, minute ->
                                    GroupedDivider()
                                    TimeRow(
                                        label = if (vm.times.size == 1) "Time" else "Dose ${i + 1}",
                                        time = formatTime(context, minute),
                                        canRemove = vm.times.size > 4,
                                        onEdit = { editingTime = i },
                                        onRemove = { haptics.undo(); vm.removeTime(i) },
                                    )
                                }
                                if (vm.times.size in 4 until 8) {
                                    GroupedDivider()
                                    ListRow(
                                        "Add a time",
                                        icon = Icons.Rounded.Add,
                                        titleColor = c.accent,
                                        onClick = { haptics.selection(); vm.addTime() },
                                        chevron = false,
                                    )
                                }
                            }
                            GroupedDivider()
                            ToggleRow("Alarm", vm.alarm, { vm.alarm = it }, subtitle = "Sound, vibration and full-screen SOS")
                        }
                        ScheduleType.ONCE_DAILY -> Unit
                        ScheduleType.APPLICATIONS -> {
                            GroupedDivider()
                            ListRow(
                                "Times per day",
                                chevron = false,
                                trailing = {
                                    Stepper(vm.applications, { vm.applications = it }, 1..12, valueDescription = "${vm.applications} times per day")
                                },
                            )
                        }
                    }
                }
            }

            // Meal instruction
            Spacer(Modifier.height(AppSpacing.section))
            GroupedSection(header = "Food") {
                FlowRow(
                    Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MealInstruction.entries.forEach { m ->
                        SelectableChip(m.label, vm.meal == m, { vm.meal = m })
                    }
                }
            }

            // Advanced, collapsed by default
            Spacer(Modifier.height(AppSpacing.section))
            val chevronTurn by animateFloatAsState(if (advanced) 90f else 0f, motion.spring(), label = "chevron")
            GroupedSection {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .appClickable({ advanced = !advanced }, scale = false, highlight = true, onClickLabel = if (advanced) "Hide options" else "Show options")
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("More options", style = t.body, color = c.textPrimary, modifier = Modifier.weight(1f))
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight, null,
                        tint = c.controlStroke,
                        modifier = Modifier.size(22.dp).rotate(chevronTurn),
                    )
                }
                AnimatedVisibility(advanced) {
                    Column {
                        GroupedDivider()
                        Text("Days", style = t.secondary, color = c.textSecondary, modifier = Modifier.padding(start = 16.dp, top = 12.dp))
                        DaysOfWeekPicker(vm.daysMask) { vm.daysMask = it }
                        GroupedDivider()
                        ListRow("Starts", value = shortDate(LocalDate.ofEpochDay(vm.startDay)), onClick = { sheet = EditorSheet.START })
                        GroupedDivider()
                        ToggleRow(
                            "Ends",
                            vm.endDay != null,
                            { on -> vm.endDay = if (on) maxOf(vm.startDay, LocalDate.now().toEpochDay()) + 6 else null },
                        )
                        vm.endDay?.let { end ->
                            GroupedDivider()
                            ListRow("End date", value = shortDate(LocalDate.ofEpochDay(end)), onClick = { sheet = EditorSheet.END })
                        }
                        GroupedDivider()
                        FormTextField(
                            vm.notes, { vm.notes = it }, "Notes",
                            singleLine = false, minLines = 2,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        )
                    }
                }
            }
            vm.daysError?.let { InlineError(it) }

            if (vm.isEditing) {
                Spacer(Modifier.height(AppSpacing.section))
                GroupedSection {
                    ListRow("Delete medicine", titleColor = c.danger, onClick = { confirmDelete = true }, chevron = false)
                }
            }
        }
    }

    when (sheet) {
        EditorSheet.FORM -> SelectionSheet(
            title = "Form", options = MedicineForm.entries, selected = vm.form, label = { it.label },
            icon = { it.icon() }, onSelect = { vm.form = it }, onDismiss = { sheet = null },
        )
        EditorSheet.UNIT -> SelectionSheet(
            title = "Unit", options = Units, selected = vm.unit, label = { it },
            onSelect = { vm.unit = it }, onDismiss = { sheet = null },
        )
        EditorSheet.TREATMENT -> SelectionSheet(
            title = "Treatment",
            options = listOf<Treatment?>(null) + treatments.filter { !it.archived || it.id == vm.treatmentId },
            selected = treatments.firstOrNull { it.id == vm.treatmentId },
            label = { it?.name ?: "None" },
            icon = { (it?.category ?: com.meditrack.app.data.TreatmentCategory.GENERAL).icon() },
            iconTint = { tr -> tr?.let { categoryColor(it.category, c.isDark) } ?: c.textSecondary },
            onSelect = { vm.treatmentId = it?.id },
            onDismiss = { sheet = null },
            footer = "Create treatments from the Treatments tab.",
        )
        EditorSheet.START -> DatePickerSheet(
            "Starts", vm.startDay,
            onConfirm = { it?.let { d -> vm.startDay = d; vm.endDay?.let { e -> if (e < d) vm.endDay = d } } },
            onDismiss = { sheet = null },
        )
        EditorSheet.END -> DatePickerSheet(
            "Ends", vm.endDay, minDay = vm.startDay,
            onConfirm = { vm.endDay = it },
            onDismiss = { sheet = null },
        )
        EditorSheet.PHOTO -> PremiumBottomSheet(onDismiss = { sheet = null }, title = "Medicine photo") { closer ->
            Text(
                "A photo of the strip, box or pill makes it easy to pick the right one when the alarm rings.",
                style = t.secondary,
                color = c.textSecondary,
                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp),
            )
            GroupedSection {
                SheetActionRow("Take photo", Icons.Outlined.PhotoCamera, {
                    closer.close {
                        runCatching {
                            val uri = com.meditrack.app.ui.components.MedicinePhotos.captureUri(context)
                            pendingCapture = uri
                            takePhoto.launch(uri)
                        }
                    }
                })
                GroupedDivider(TileDividerInset)
                SheetActionRow("Choose from gallery", Icons.Outlined.PhotoLibrary, {
                    closer.close { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                })
                if (vm.photoPath != null) {
                    GroupedDivider(TileDividerInset)
                    SheetActionRow("Remove photo", Icons.Outlined.Delete, { closer.close { vm.removePhoto() } }, tint = c.danger)
                }
            }
        }
        null -> Unit
    }
    editingTime?.let { index ->
        TimePickerSheet(
            title = if (vm.usesDayParts) vm.sortedParts[index].label else if (vm.times.size == 1) "Time" else "Dose ${index + 1}",
            initialMinute = vm.times.getOrElse(index) { 8 * 60 },
            onConfirm = { vm.setTime(index, it) },
            onDismiss = { editingTime = null },
        )
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete ${vm.name.ifBlank { "this medicine" }}?",
            message = "Its reminders and dose history will be removed. This can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { vm.delete(onClose) },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun TimeRow(label: String, time: String, canRemove: Boolean, onEdit: () -> Unit, onRemove: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Row(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(start = 4.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canRemove) {
            Box(
                Modifier
                    .size(48.dp)
                    .appClickable(onRemove, onClickLabel = "Remove $label")
                    .semantics { contentDescription = "Remove $label" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.RemoveCircle, null, tint = c.danger, modifier = Modifier.size(22.dp))
            }
        } else {
            Spacer(Modifier.size(12.dp))
        }
        Text(label, style = t.body, color = c.textPrimary, modifier = Modifier.weight(1f))
        Box(
            Modifier
                .height(40.dp)
                .appClickable(onEdit, onClickLabel = "Change time for $label")
                .clip(AppShapes.control)
                .background(c.fill)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(time, style = t.numeric, color = c.textPrimary)
        }
    }
}

@Composable
private fun DaysOfWeekPicker(mask: Int, onChange: (Int) -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val haptics = MediTrackTheme.haptics
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        DayOfWeek.entries.forEachIndexed { i, day ->
            val on = mask and (1 shl i) != 0
            Box(
                Modifier
                    .size(48.dp)
                    .toggleable(on, role = Role.Checkbox, interactionSource = null, indication = null) {
                        haptics.selection(); onChange(mask xor (1 shl i))
                    }
                    .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, Locale.getDefault()) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(AppShapes.pill)
                        .background(if (on) c.accent else c.fill),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        day.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        style = t.secondaryMedium,
                        color = if (on) c.onAccent else c.textPrimary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoPicker(path: String?, busy: Boolean, fallback: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(112.dp)
                .appClickable(onClick, onClickLabel = if (path == null) "Add a photo of this medicine" else "Change photo"),
            contentAlignment = Alignment.Center,
        ) {
            if (path != null) {
                MedicinePhoto(path, 112.dp, fallback)
            } else {
                // Dashed ring invites a tap without looking like an error.
                androidx.compose.foundation.Canvas(Modifier.size(112.dp)) {
                    drawCircle(c.accentSoft)
                    drawCircle(
                        c.accent.copy(alpha = 0.55f),
                        radius = size.minDimension / 2f - 2.dp.toPx(),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
                        ),
                    )
                }
                Icon(Icons.Outlined.AddAPhoto, null, tint = c.accent, modifier = Modifier.size(34.dp))
            }
            if (busy) {
                Box(Modifier.size(112.dp).clip(AppShapes.pill).background(c.background.copy(alpha = 0.6f)))
            }
            // Small edit badge on the rim.
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(34.dp)
                    .clip(AppShapes.pill)
                    .background(c.background)
                    .padding(3.dp)
                    .clip(AppShapes.pill)
                    .background(c.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (path == null) Icons.Rounded.Add else Icons.Outlined.Edit, null, tint = c.onAccent, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(if (path == null) "Add photo" else "Change photo", style = t.secondaryMedium, color = c.accent)
    }
}

@Composable
private fun FrequencyPicker(count: Int, onSelect: (Int) -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) {
        Text("How many times a day", style = t.secondary, color = c.textSecondary)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(1 to "1", 2 to "2", 3 to "3", 4 to "4+").forEach { (n, label) ->
                val selected = if (n == 4) count >= 4 else count == n
                SelectableChip(label, selected, { if (!(n == 4 && count >= 4)) onSelect(n) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayPartPicker(parts: List<DayPart>, needed: Int, onPick: (DayPart) -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) {
        Text(
            if (needed == 3) "Morning, afternoon and night" else "When do you take it? Pick 2",
            style = t.secondary,
            color = c.textSecondary,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            DayPart.entries.forEach { p ->
                val icon = when (p) {
                    DayPart.MORNING -> Icons.Outlined.WbTwilight
                    DayPart.AFTERNOON -> Icons.Outlined.WbSunny
                    DayPart.NIGHT -> Icons.Outlined.Bedtime
                }
                DayPartChip(p.label, icon, p in parts, { onPick(p) }, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DayPartChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val haptics = MediTrackTheme.haptics
    val motion = MediTrackTheme.motion
    val bg by androidx.compose.animation.animateColorAsState(if (selected) c.accent else c.fill, motion.tween(180), label = "part")
    val fg by androidx.compose.animation.animateColorAsState(if (selected) c.onAccent else c.textPrimary, motion.tween(180), label = "partText")
    Column(
        modifier
            .clip(AppShapes.control)
            .background(bg)
            .toggleable(selected, role = Role.Checkbox, interactionSource = null, indication = null) { haptics.selection(); onClick() }
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(4.dp))
        Text(label, style = t.captionMedium, color = fg)
    }
}
