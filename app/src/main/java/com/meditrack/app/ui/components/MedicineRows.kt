package com.meditrack.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Bloodtype
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Hearing
import androidx.compose.material.icons.outlined.LocalDrink
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Sanitizer
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Vaccines
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meditrack.app.data.ApplicationsItem
import com.meditrack.app.data.DoseItem
import com.meditrack.app.data.MealInstruction
import com.meditrack.app.data.Medicine
import com.meditrack.app.data.MedicineForm
import com.meditrack.app.data.Treatment
import com.meditrack.app.data.TreatmentCategory
import com.meditrack.app.ui.formatTime
import com.meditrack.app.ui.theme.MediTrackTheme
import com.meditrack.app.ui.theme.categoryColor

fun TreatmentCategory.icon(): ImageVector = when (this) {
    TreatmentCategory.GENERAL -> Icons.Outlined.MedicalServices
    TreatmentCategory.NEUROLOGY -> Icons.Outlined.Psychology
    TreatmentCategory.SKIN -> Icons.Outlined.Face
    TreatmentCategory.ENT -> Icons.Outlined.Hearing
    TreatmentCategory.EYE -> Icons.Outlined.Visibility
    TreatmentCategory.HEART -> Icons.Outlined.FavoriteBorder
    TreatmentCategory.RESPIRATORY -> Icons.Outlined.Air
    TreatmentCategory.DIGESTIVE -> Icons.Outlined.Restaurant
    TreatmentCategory.BONES -> Icons.Outlined.AccessibilityNew
    TreatmentCategory.DIABETES -> Icons.Outlined.Bloodtype
}

fun MedicineForm.icon(): ImageVector = when (this) {
    MedicineForm.TABLET, MedicineForm.CAPSULE, MedicineForm.OTHER -> Icons.Outlined.Medication
    MedicineForm.LIQUID -> Icons.Outlined.LocalDrink
    MedicineForm.DROPS -> Icons.Outlined.WaterDrop
    MedicineForm.CREAM -> Icons.Outlined.Spa
    MedicineForm.INHALER -> Icons.Outlined.Air
    MedicineForm.SPRAY -> Icons.Outlined.Sanitizer
    MedicineForm.INJECTION -> Icons.Outlined.Vaccines
}

fun Medicine.detailLine(): String =
    listOfNotNull(dosage.takeIf { it.isNotBlank() }, meal.takeIf { it != MealInstruction.NONE }?.label)
        .joinToString(" · ")

/** Small treatment label: category glyph in its colour, name in secondary text. */
@Composable
fun TreatmentLabel(treatment: Treatment, modifier: Modifier = Modifier) {
    val c = MediTrackTheme.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            treatment.category.icon(),
            contentDescription = null,
            tint = categoryColor(treatment.category, c.isDark),
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            treatment.name,
            style = MediTrackTheme.type.caption2,
            color = c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Reminders-style medicine row: completion circle, name, dosage and meal, treatment label, time. */
@Composable
fun MedicineRow(
    item: DoseItem,
    nowMinute: Int?,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    showTreatment: Boolean = true,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val context = LocalContext.current
    val overdue = nowMinute != null && item.minute != null && !item.isResolved && item.minute < nowMinute
    val time = item.minute?.let { formatTime(context, it) }
    val name = item.medicine.name
    Row(
        modifier
            .fillMaxWidth()
            .appClickable(onOpen, scale = false, highlight = true, onClickLabel = "Show details for $name")
            .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompletionControl(
            checked = item.isTaken,
            skipped = item.isSkipped,
            onToggle = onToggle,
            contentDescription = listOfNotNull(name, time).joinToString(", "),
        )
        Spacer(Modifier.width(6.dp))
        item.medicine.photoPath?.let { photo ->
            MedicinePhoto(photo, 40.dp, item.medicine.form.icon(), Modifier.padding(end = 12.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                name,
                style = t.headline,
                color = if (item.isResolved) c.textSecondary else c.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val detail = item.medicine.detailLine()
            if (detail.isNotEmpty()) {
                Text(detail, style = t.secondary, color = c.textSecondary)
            }
            if (showTreatment && item.treatment != null) {
                Spacer(Modifier.height(2.dp))
                TreatmentLabel(item.treatment)
            }
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 12.dp)) {
            if (time != null) {
                Text(time, style = t.numericSmall, color = if (overdue) c.warning else c.textSecondary)
            }
            when {
                item.isSkipped -> Text("Skipped", style = t.caption2, color = c.textSecondary)
                overdue -> Text("Overdue", style = t.caption2, color = c.warning)
            }
        }
    }
}

@Composable
fun ApplicationsRow(
    item: ApplicationsItem,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    showTreatment: Boolean = true,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val name = item.medicine.name
    Row(
        modifier
            .fillMaxWidth()
            .appClickable(onOpen, scale = false, highlight = true, onClickLabel = "Show details for $name")
            .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ApplicationsControl(
            taken = item.taken,
            total = item.total,
            onIncrement = onIncrement,
            onDecrement = onDecrement,
            contentDescription = name,
        )
        Spacer(Modifier.width(6.dp))
        item.medicine.photoPath?.let { photo ->
            MedicinePhoto(photo, 40.dp, item.medicine.form.icon(), Modifier.padding(end = 12.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                name,
                style = t.headline,
                color = if (item.isComplete) c.textSecondary else c.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val detail = item.medicine.detailLine()
            if (detail.isNotEmpty()) Text(detail, style = t.secondary, color = c.textSecondary)
            if (showTreatment && item.treatment != null) {
                Spacer(Modifier.height(2.dp))
                TreatmentLabel(item.treatment)
            }
        }
        Text(
            "${item.taken} of ${item.total}",
            style = t.numericSmall,
            color = if (item.isComplete) c.success else c.textSecondary,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}
