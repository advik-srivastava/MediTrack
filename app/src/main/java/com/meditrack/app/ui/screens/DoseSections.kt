package com.meditrack.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import com.meditrack.app.ui.components.icon
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.meditrack.app.data.ApplicationsItem
import com.meditrack.app.data.DayPlan
import com.meditrack.app.data.DaySection
import com.meditrack.app.data.DoseItem
import com.meditrack.app.data.MealInstruction
import com.meditrack.app.data.Medicine
import com.meditrack.app.data.ScheduleType
import com.meditrack.app.ui.components.ApplicationsRow
import com.meditrack.app.ui.components.GroupedDivider
import com.meditrack.app.ui.components.GroupedSection
import com.meditrack.app.ui.components.ListRow
import com.meditrack.app.ui.components.MedicineRow
import com.meditrack.app.ui.components.PremiumBottomSheet
import com.meditrack.app.ui.components.SectionTitle
import com.meditrack.app.ui.components.SheetActionRow
import com.meditrack.app.ui.components.TileDividerInset
import com.meditrack.app.ui.formatTime
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme

private val RowDividerInset = 60.dp

data class DoseActions(
    val toggle: (DoseItem) -> Unit,
    val skip: (DoseItem) -> Unit,
    val openDose: (DoseItem) -> Unit,
    val changeApplications: (ApplicationsItem, Boolean) -> Unit,
    val openApplications: (ApplicationsItem) -> Unit,
)

/** Morning / Afternoon / Evening / Once daily / Throughout the day. Empty sections are hidden. */
fun LazyListScope.doseSections(
    plan: DayPlan,
    nowMinute: Int?,
    showTreatment: Boolean,
    actions: DoseActions,
) {
    val fixedSections = listOf(DaySection.MORNING, DaySection.AFTERNOON, DaySection.EVENING)
    fixedSections.forEach { section ->
        val items = plan.fixedIn(section)
        if (items.isNotEmpty()) {
            item(key = "section-${section.name}") {
                DoseGroup(section.title, items.count { it.isTaken }, items.size) {
                    items.forEachIndexed { i, dose ->
                        if (i > 0) GroupedDivider(RowDividerInset)
                        MedicineRow(
                            item = dose,
                            nowMinute = nowMinute,
                            onToggle = { actions.toggle(dose) },
                            onOpen = { actions.openDose(dose) },
                            showTreatment = showTreatment,
                        )
                    }
                }
            }
        }
    }
    if (plan.onceDaily.isNotEmpty()) {
        item(key = "section-once") {
            DoseGroup(DaySection.ONCE_DAILY.title, plan.onceDaily.count { it.isTaken }, plan.onceDaily.size) {
                plan.onceDaily.forEachIndexed { i, dose ->
                    if (i > 0) GroupedDivider(RowDividerInset)
                    MedicineRow(dose, null, { actions.toggle(dose) }, { actions.openDose(dose) }, showTreatment = showTreatment)
                }
            }
        }
    }
    if (plan.applications.isNotEmpty()) {
        item(key = "section-throughout") {
            DoseGroup(
                DaySection.THROUGHOUT.title,
                plan.applications.sumOf { it.taken },
                plan.applications.sumOf { it.total },
            ) {
                plan.applications.forEachIndexed { i, app ->
                    if (i > 0) GroupedDivider(RowDividerInset)
                    ApplicationsRow(
                        item = app,
                        onIncrement = { actions.changeApplications(app, true) },
                        onDecrement = { actions.changeApplications(app, false) },
                        onOpen = { actions.openApplications(app) },
                        showTreatment = showTreatment,
                    )
                }
            }
        }
    }
}

@Composable
private fun DoseGroup(title: String, taken: Int, total: Int, content: @Composable () -> Unit) {
    Column(
        Modifier
            .padding(horizontal = AppSpacing.screenHorizontal)
            .padding(bottom = AppSpacing.section),
    ) {
        SectionTitle(title, trailing = "$taken of $total")
        GroupedSection { content() }
    }
}

fun Medicine.scheduleSummary(use24h: Boolean): String = when (scheduleType) {
    ScheduleType.FIXED_TIMES -> times.joinToString(", ") { formatTime(it, use24h) }.ifEmpty { "No times set" }
    ScheduleType.ONCE_DAILY -> "Once a day, any time"
    ScheduleType.APPLICATIONS -> "$applicationsPerDay times a day"
}

@Composable
fun DoseDetailSheet(
    dose: DoseItem,
    onToggle: () -> Unit,
    onSkip: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = MediTrackTheme.colors
    val context = LocalContext.current
    val m = dose.medicine
    PremiumBottomSheet(onDismiss = onDismiss, title = m.name, trailing = "Done" to {}) { closer ->
        MedicineFacts(m, dose.treatment?.name, dose.minute?.let { formatTime(context, it) })
        Spacer(Modifier.height(AppSpacing.section))
        GroupedSection {
            SheetActionRow(
                if (dose.isTaken) "Mark as not taken" else "Mark as taken",
                if (dose.isTaken) Icons.AutoMirrored.Rounded.Undo else Icons.Rounded.CheckCircle,
                { closer.close(onToggle) },
                tint = if (dose.isTaken) c.accent else c.success,
            )
            GroupedDivider(TileDividerInset)
            SheetActionRow(
                if (dose.isSkipped) "Undo skip" else "Skip this dose",
                Icons.Outlined.RemoveCircleOutline,
                { closer.close(onSkip) },
            )
            GroupedDivider(TileDividerInset)
            SheetActionRow("Edit medicine", Icons.Outlined.Edit, { closer.close(onEdit) })
        }
    }
}

@Composable
fun ApplicationsDetailSheet(
    item: ApplicationsItem,
    onChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val m = item.medicine
    PremiumBottomSheet(onDismiss = onDismiss, title = m.name, trailing = "Done" to {}) { closer ->
        MedicineFacts(m, item.treatment?.name, "${item.taken} of ${item.total} today")
        Spacer(Modifier.height(AppSpacing.section))
        GroupedSection {
            if (!item.isComplete) {
                SheetActionRow("Log an application", Icons.Rounded.Add, { closer.close { onChange(true) } })
                GroupedDivider(TileDividerInset)
            }
            if (item.taken > 0) {
                SheetActionRow("Undo last application", Icons.Rounded.Remove, { closer.close { onChange(false) } })
                GroupedDivider(TileDividerInset)
            }
            SheetActionRow("Edit medicine", Icons.Outlined.Edit, { closer.close(onEdit) })
        }
    }
}

@Composable
private fun MedicineFacts(m: Medicine, treatment: String?, time: String?) {
    val use24h = com.meditrack.app.ui.is24Hour(LocalContext.current)
    m.photoPath?.let { photo ->
        Box(Modifier.fillMaxWidth().padding(bottom = 20.dp), contentAlignment = Alignment.Center) {
            com.meditrack.app.ui.components.MedicinePhoto(photo, 132.dp, m.form.icon())
        }
    }
    GroupedSection {
        val rows = buildList {
            if (m.dosage.isNotBlank()) add("Dosage" to m.dosage)
            add("Form" to m.form.label)
            if (m.meal != MealInstruction.NONE) add("Take" to m.meal.label)
            if (time != null) add("Due" to time)
            add("Schedule" to m.scheduleSummary(use24h))
            if (treatment != null) add("Treatment" to treatment)
        }
        rows.forEachIndexed { i, (k, v) ->
            if (i > 0) GroupedDivider()
            ListRow(title = k, value = v)
        }
        if (m.notes.isNotBlank()) {
            GroupedDivider()
            ListRow(title = "Notes", subtitle = m.notes)
        }
    }
}
