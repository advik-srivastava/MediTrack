package com.meditrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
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
import com.meditrack.app.data.Medicine
import com.meditrack.app.data.Treatment
import com.meditrack.app.ui.components.ConfirmDialog
import com.meditrack.app.ui.components.GroupedDivider
import com.meditrack.app.ui.components.GroupedSection
import com.meditrack.app.ui.components.ListRow
import com.meditrack.app.ui.components.PremiumCard
import com.meditrack.app.ui.components.ProgressRing
import com.meditrack.app.ui.components.SectionTitle
import com.meditrack.app.ui.components.TileDividerInset
import com.meditrack.app.ui.components.TopBar
import com.meditrack.app.ui.components.icon
import com.meditrack.app.ui.is24Hour
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme
import com.meditrack.app.ui.theme.categoryColor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class TreatmentDetailViewModel(container: AppContainer, private val treatmentId: Long) : ViewModel() {
    private val repo = container.repository
    private val filterId: Long? = treatmentId.takeIf { it != UNASSIGNED_TREATMENT_ID }

    val now: StateFlow<LocalDateTime> = minuteClock()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocalDateTime.now())

    val treatment: StateFlow<Treatment?> =
        (if (filterId == null) flowOf(null) else repo.observeTreatment(filterId))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Same central data as Today, filtered to this treatment. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val plan: StateFlow<DayPlan?> = now.map { it.toLocalDate() }.distinctUntilChanged()
        .flatMapLatest { repo.observeDay(it) }
        .map { it.filterTreatment(filterId) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val medicines: StateFlow<List<Medicine>> = repo.medicines
        .map { all -> all.filter { it.treatmentId == filterId && !it.archived } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun toggle(item: DoseItem) = viewModelScope.launch { repo.toggleDose(item) }
    fun skip(item: DoseItem) = viewModelScope.launch { repo.setDose(item, if (item.isSkipped) null else DoseStatus.SKIPPED) }
    fun changeApplications(item: ApplicationsItem, inc: Boolean) = viewModelScope.launch { repo.changeApplications(item, inc) }
    fun save(t: Treatment) = viewModelScope.launch { repo.saveTreatment(t) }
    fun setArchived(archived: Boolean) = viewModelScope.launch {
        treatment.value?.let { repo.saveTreatment(it.copy(archived = archived)) }
    }
    fun delete(onDone: () -> Unit) = viewModelScope.launch {
        treatment.value?.let { repo.deleteTreatment(it, deleteMedicines = false) }
        onDone()
    }
}

@Composable
fun TreatmentDetailScreen(
    treatmentId: Long,
    onBack: () -> Unit,
    onAddMedicine: (Long?) -> Unit,
    onEditMedicine: (Long) -> Unit,
) {
    val context = LocalContext.current
    val vm: TreatmentDetailViewModel = viewModel(key = "treatment-$treatmentId") {
        TreatmentDetailViewModel(context.appContainer, treatmentId)
    }
    val treatment by vm.treatment.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val medicines by vm.medicines.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val isUnassigned = treatmentId == UNASSIGNED_TREATMENT_ID
    val use24h = is24Hour(context)

    var menu by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var openDose by remember { mutableStateOf<DoseItem?>(null) }
    var openApp by remember { mutableStateOf<ApplicationsItem?>(null) }
    val actions = remember(vm) {
        DoseActions(vm::toggle, vm::skip, { openDose = it }, vm::changeApplications, { openApp = it })
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background),
    ) {
        TopBar(backLabel = "Treatments", onBack = onBack) {
            if (!isUnassigned && treatment != null) {
                Box {
                    com.meditrack.app.ui.components.CircleIconButton(Icons.Rounded.MoreHoriz, "More actions", { menu = true })
                    DropdownMenu(
                        expanded = menu,
                        onDismissRequest = { menu = false },
                        containerColor = c.sheetBackground,
                        shape = AppShapes.small,
                    ) {
                        val itemColors = MenuDefaults.itemColors(textColor = c.textPrimary, leadingIconColor = c.textPrimary)
                        DropdownMenuItem(
                            text = { Text("Edit treatment", style = t.body) },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                            colors = itemColors,
                            onClick = { menu = false; editing = true },
                        )
                        val archived = treatment?.archived == true
                        DropdownMenuItem(
                            text = { Text(if (archived) "Restore" else "Archive", style = t.body) },
                            leadingIcon = { Icon(if (archived) Icons.Outlined.Unarchive else Icons.Outlined.Inventory2, null) },
                            colors = itemColors,
                            onClick = { menu = false; vm.setArchived(!archived) },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete", style = t.body, color = c.danger) },
                            leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = c.danger) },
                            colors = itemColors,
                            onClick = { menu = false; confirmDelete = true },
                        )
                    }
                }
            }
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 32.dp), modifier = Modifier.navigationBarsPadding()) {
            item(key = "title") {
                val tr = treatment
                Column(Modifier.padding(horizontal = AppSpacing.screenHorizontal).padding(top = 4.dp, bottom = 20.dp)) {
                    Text(
                        if (isUnassigned) "Other medicines" else tr?.name.orEmpty(),
                        style = t.largeTitle,
                        color = c.textPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                    if (tr != null) {
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(tr.category.icon(), null, tint = categoryColor(tr.category, c.isDark), modifier = Modifier.width(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                listOf(tr.category.label, tr.doctor, if (tr.archived) "Archived" else "").filter { it.isNotBlank() }.joinToString(" · "),
                                style = t.secondary,
                                color = c.textSecondary,
                            )
                        }
                        if (tr.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(tr.notes, style = t.body, color = c.textSecondary)
                        }
                    }
                }
            }
            val p = plan
            if (p != null && !p.isEmpty) {
                item(key = "progress") {
                    PremiumCard(Modifier.padding(horizontal = AppSpacing.screenHorizontal).padding(bottom = AppSpacing.section)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ProgressRing(p.progress, size = 52.dp, stroke = 7.dp, description = "${p.taken} of ${p.total} taken today")
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text("Today", style = t.secondaryMedium, color = c.textSecondary)
                                Text("${p.taken} of ${p.total} doses", style = t.headline.copy(fontFeatureSettings = "tnum"), color = c.textPrimary)
                            }
                        }
                    }
                }
                doseSections(p, now.hour * 60 + now.minute, showTreatment = false, actions = actions)
            }
            item(key = "medicines") {
                Column(Modifier.padding(horizontal = AppSpacing.screenHorizontal)) {
                    SectionTitle("Medicines", trailing = medicines.size.takeIf { it > 0 }?.toString())
                    GroupedSection(footer = if (medicines.isEmpty()) "No medicines in this treatment yet." else null) {
                        medicines.forEach { m ->
                            ListRow(
                                title = m.name,
                                subtitle = listOf(m.dosage, m.scheduleSummary(use24h)).filter { it.isNotBlank() }.joinToString(" · "),
                                icon = m.form.icon(),
                                onClick = { onEditMedicine(m.id) },
                                onClickLabel = "Edit ${m.name}",
                            )
                            GroupedDivider(TileDividerInset)
                        }
                        ListRow(
                            title = "Add medicine",
                            icon = Icons.Rounded.Add,
                            titleColor = c.accent,
                            onClick = { onAddMedicine(treatment?.id) },
                            chevron = false,
                        )
                    }
                }
            }
        }
    }

    if (editing) treatment?.let { TreatmentEditorSheet(existing = it, onSave = vm::save, onDismiss = { editing = false }) }
    if (confirmDelete) {
        ConfirmDialog(
            title = "Delete this treatment?",
            message = "Its medicines and history stay in MediTrack under Other medicines. This can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = { vm.delete(onBack) },
            onDismiss = { confirmDelete = false },
        )
    }
    openDose?.let { d ->
        val fresh = plan?.let { p -> (p.fixed + p.onceDaily).firstOrNull { it.key == d.key } } ?: d
        DoseDetailSheet(fresh, { vm.toggle(fresh) }, { vm.skip(fresh) }, { onEditMedicine(fresh.medicine.id) }, { openDose = null })
    }
    openApp?.let { a ->
        val fresh = plan?.applications?.firstOrNull { it.key == a.key } ?: a
        ApplicationsDetailSheet(fresh, { vm.changeApplications(fresh, it) }, { onEditMedicine(fresh.medicine.id) }, { openApp = null })
    }
}

