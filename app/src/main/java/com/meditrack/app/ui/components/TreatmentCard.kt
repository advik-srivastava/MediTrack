package com.meditrack.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meditrack.app.data.TreatmentCategory
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme
import com.meditrack.app.ui.theme.categoryColor

@Composable
fun TreatmentCard(
    name: String,
    category: TreatmentCategory,
    subtitle: String,
    taken: Int,
    total: Int,
    medicineCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    archived: Boolean = false,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val tint = categoryColor(category, c.isDark)
    PremiumCard(
        modifier = modifier,
        onClick = onClick,
        onClickLabel = "Open $name",
        contentPadding = PaddingValues(AppSpacing.cardPadding),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(category.icon(), tint, size = 40.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = t.headline, color = c.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = t.secondary, color = c.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                val medicines = if (medicineCount == 1) "1 medicine" else "$medicineCount medicines"
                val today = when {
                    archived -> "Archived"
                    total == 0 -> "Nothing due today"
                    else -> "$taken of $total today"
                }
                Text("$medicines · $today", style = t.numericSmall.copy(fontWeight = t.caption.fontWeight), color = c.textSecondary)
            }
            if (total > 0 && !archived) {
                Spacer(Modifier.width(12.dp))
                ProgressRing(
                    progress = taken.toFloat() / total,
                    size = 36.dp,
                    stroke = 5.dp,
                    description = "$taken of $total doses taken today",
                ) {
                    if (taken >= total) {
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = c.success, modifier = Modifier.width(16.dp))
                    }
                }
            }
        }
    }
}
