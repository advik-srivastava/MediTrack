package com.meditrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.meditrack.app.AppContainer
import com.meditrack.app.appContainer
import com.meditrack.app.data.Medicine
import com.meditrack.app.data.Treatment
import com.meditrack.app.data.TreatmentCategory
import com.meditrack.app.ui.components.CircleIconButton
import com.meditrack.app.ui.components.FormTextField
import com.meditrack.app.ui.components.GroupedDivider
import com.meditrack.app.ui.components.GroupedSection
import com.meditrack.app.ui.components.LargeTitleHeader
import com.meditrack.app.ui.components.PremiumBottomSheet
import com.meditrack.app.ui.components.PrimaryButton
import com.meditrack.app.ui.components.TreatmentCard
import com.meditrack.app.ui.components.appClickable
import com.meditrack.app.ui.components.icon
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme
import com.meditrack.app.ui.theme.categoryColor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TreatmentSummary(
    val treatment: Treatment?,
    val medicines: List<Medicine>,
    val taken: Int,
    val total: Int,
)

data class TreatmentsState(
    val active: List<TreatmentSummary>,
    val archived: List<TreatmentSummary>,
    val unassigned: TreatmentSummary?,
)

class TreatmentsViewModel(container: AppContainer) : ViewModel() {
    private val repo = container.repository

    @OptIn(ExperimentalCoroutinesApi::class)
    private val today = minuteClock().map { it.toLocalDate() }.distinctUntilChanged().flatMapLatest { repo.observeDay(it) }

    val state: StateFlow<TreatmentsState?> = combine(repo.treatments, repo.medicines, today) { treatments, medicines, plan ->
        fun summary(t: Treatment?): TreatmentSummary {
            val meds = medicines.filter { it.treatmentId == t?.id && !it.archived }
            val p = plan.filterTreatment(t?.id)
            return TreatmentSummary(t, meds, p.taken, p.total)
        }
        val unassigned = summary(null).takeIf { it.medicines.isNotEmpty() }
        TreatmentsState(
            active = treatments.filter { !it.archived }.map { summary(it) },
            archived = treatments.filter { it.archived }.map { summary(it) },
            unassigned = unassigned,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun save(t: Treatment) = viewModelScope.launch { repo.saveTreatment(t) }
}

const val UNASSIGNED_TREATMENT_ID = 0L

@Composable
fun TreatmentsScreen(bottomPadding: Dp, onOpen: (Long) -> Unit) {
    val context = LocalContext.current
    val vm: TreatmentsViewModel = viewModel { TreatmentsViewModel(context.appContainer) }
    val state by vm.state.collectAsStateWithLifecycle()
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    var adding by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(c.background),
        contentPadding = PaddingValues(bottom = bottomPadding + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            LargeTitleHeader("Treatments", Modifier.statusBarsPadding()) {
                CircleIconButton(Icons.Rounded.Add, "New treatment", { adding = true })
            }
        }
        val s = state ?: return@LazyColumn
        if (s.active.isEmpty() && s.unassigned == null && s.archived.isEmpty()) {
            item(key = "empty") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 64.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("No treatments yet", style = t.title, color = c.textPrimary)
                    Text(
                        "Group medicines by condition, such as Eye or Neurology, to see each course at a glance.",
                        style = t.body, color = c.textSecondary, textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton("New treatment", { adding = true }, icon = Icons.Rounded.Add)
                }
            }
            return@LazyColumn
        }
        items(s.active, key = { it.treatment!!.id }) { summary -> SummaryCard(summary, onOpen) }
        s.unassigned?.let { u ->
            item(key = "unassigned") {
                TreatmentCard(
                    name = "Other medicines",
                    category = TreatmentCategory.GENERAL,
                    subtitle = "Not part of a treatment",
                    taken = u.taken,
                    total = u.total,
                    medicineCount = u.medicines.size,
                    onClick = { onOpen(UNASSIGNED_TREATMENT_ID) },
                    modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal),
                )
            }
        }
        if (s.archived.isNotEmpty()) {
            item(key = "archived-title") {
                Text(
                    "Archived",
                    style = t.title,
                    color = c.textPrimary,
                    modifier = Modifier.padding(start = AppSpacing.screenHorizontal + 4.dp, top = 16.dp),
                )
            }
            items(s.archived, key = { "a" + it.treatment!!.id }) { summary -> SummaryCard(summary, onOpen) }
        }
    }

    if (adding) {
        TreatmentEditorSheet(existing = null, onSave = vm::save, onDismiss = { adding = false })
    }
}

@Composable
private fun SummaryCard(summary: TreatmentSummary, onOpen: (Long) -> Unit) {
    val tr = summary.treatment!!
    TreatmentCard(
        name = tr.name,
        category = tr.category,
        subtitle = listOf(tr.category.label, tr.doctor).filter { it.isNotBlank() }.joinToString(" · "),
        taken = summary.taken,
        total = summary.total,
        medicineCount = summary.medicines.size,
        archived = tr.archived,
        onClick = { onOpen(tr.id) },
        modifier = Modifier.padding(horizontal = AppSpacing.screenHorizontal),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TreatmentEditorSheet(
    existing: Treatment?,
    onSave: (Treatment) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val haptics = MediTrackTheme.haptics
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var doctor by rememberSaveable { mutableStateOf(existing?.doctor ?: "") }
    var notes by rememberSaveable { mutableStateOf(existing?.notes ?: "") }
    var category by rememberSaveable { mutableStateOf(existing?.category ?: TreatmentCategory.GENERAL) }

    PremiumBottomSheet(
        onDismiss = onDismiss,
        title = if (existing == null) "New treatment" else "Edit treatment",
        leading = "Cancel" to {},
        trailing = "Save" to {
            haptics.confirm()
            onSave(
                (existing ?: Treatment(name = "", category = category, startDay = LocalDate.now().toEpochDay()))
                    .copy(name = name, doctor = doctor, notes = notes, category = category),
            )
        },
        trailingEnabled = name.isNotBlank(),
    ) {
        GroupedSection {
            FormTextField(
                name, { name = it }, "Treatment name",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            )
            GroupedDivider()
            FormTextField(
                doctor, { doctor = it }, "Doctor (optional)",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            )
        }
        Spacer(Modifier.height(AppSpacing.section))
        GroupedSection(header = "Category") {
            FlowRow(
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TreatmentCategory.entries.forEach { cat ->
                    val selected = cat == category
                    val tint = categoryColor(cat, c.isDark)
                    Row(
                        Modifier
                            .height(44.dp)
                            .appClickable({ haptics.selection(); category = cat }, role = Role.RadioButton, onClickLabel = cat.label)
                            .clip(AppShapes.pill)
                            .background(if (selected) tint.copy(alpha = if (c.isDark) 0.28f else 0.16f) else c.fill)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(cat.icon(), contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            cat.label,
                            style = if (selected) t.secondaryMedium else t.secondary,
                            color = c.textPrimary,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(AppSpacing.section))
        GroupedSection(header = "Notes") {
            FormTextField(
                notes, { notes = it }, "Instructions from your doctor",
                singleLine = false, minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }
}

