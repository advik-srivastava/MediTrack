package com.meditrack.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.meditrack.app.data.Gender
import com.meditrack.app.data.UserProfile
import com.meditrack.app.ui.components.FormTextField
import com.meditrack.app.ui.components.GroupedDivider
import com.meditrack.app.ui.components.GroupedSection
import com.meditrack.app.ui.components.PremiumBottomSheet
import com.meditrack.app.ui.components.SelectableChip
import java.time.LocalDate
import java.util.Locale

/** Editable text state for the profile form; numbers stay as typed until saved. */
@Stable
class ProfileDraft(name: String, gender: Gender?, age: String, height: String, weight: String) {
    var name by mutableStateOf(name)
    var gender by mutableStateOf(gender)
    var age by mutableStateOf(age)
    var height by mutableStateOf(height)
    var weight by mutableStateOf(weight)

    val ageError: String? get() = age.takeIf { it.isNotBlank() }?.toIntOrNull().let { if (age.isNotBlank() && (it == null || it !in 1..120)) "Enter an age from 1 to 120" else null }
    val heightError: String? get() = if (height.isNotBlank() && height.toIntOrNull()?.let { it in 40..250 } != true) "Enter a height from 40 to 250 cm" else null
    val weightError: String? get() = if (weight.isNotBlank() && weight.replace(',', '.').toFloatOrNull()?.let { it in 2f..400f } != true) "Enter a weight from 2 to 400 kg" else null
    val isValid: Boolean get() = ageError == null && heightError == null && weightError == null

    fun toProfile(): UserProfile = UserProfile(
        name = name.trim(),
        gender = gender,
        birthYear = age.toIntOrNull()?.takeIf { it in 1..120 }?.let { LocalDate.now().year - it },
        heightCm = height.toIntOrNull()?.takeIf { it in 40..250 },
        weightKg = weight.replace(',', '.').toFloatOrNull()?.takeIf { it in 2f..400f },
    )

    companion object {
        fun from(p: UserProfile) = ProfileDraft(
            p.name,
            p.gender,
            p.age?.toString().orEmpty(),
            p.heightCm?.toString().orEmpty(),
            p.weightKg?.let { if (it % 1f == 0f) it.toInt().toString() else String.format(Locale.US, "%.1f", it) }.orEmpty(),
        )

        val Saver: Saver<ProfileDraft, Any> = listSaver(
            save = { listOf(it.name, it.gender?.name.orEmpty(), it.age, it.height, it.weight) },
            restore = { ProfileDraft(it[0], it[1].takeIf { g -> g.isNotEmpty() }?.let { g -> Gender.valueOf(g) }, it[2], it[3], it[4]) },
        )
    }
}

@Composable
fun rememberProfileDraft(profile: UserProfile): ProfileDraft =
    rememberSaveable(saver = ProfileDraft.Saver) { ProfileDraft.from(profile) }

@Composable
fun NameField(draft: ProfileDraft, imeAction: ImeAction = ImeAction.Next, modifier: Modifier = Modifier) {
    FormTextField(
        draft.name, { draft.name = it.take(40) }, "Your first name",
        modifier = modifier,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = imeAction),
    )
}

/** Gender chips plus age, height and weight. Every field is optional. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileDetailsFields(draft: ProfileDraft) {
    GroupedSection(header = "Gender") {
        FlowRow(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Gender.entries.forEach { g ->
                SelectableChip(g.label, draft.gender == g, { draft.gender = if (draft.gender == g) null else g })
            }
        }
    }
    Spacer(Modifier.height(20.dp))
    val number = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
    val firstError = draft.ageError ?: draft.heightError ?: draft.weightError
    GroupedSection(header = "Body", footer = firstError ?: "Used for your profile only. It never leaves this phone.") {
        FormTextField(draft.age, { draft.age = it.filter(Char::isDigit).take(3) }, "Years", label = "Age", keyboardOptions = number, error = draft.ageError)
        GroupedDivider()
        FormTextField(draft.height, { draft.height = it.filter(Char::isDigit).take(3) }, "cm", label = "Height", keyboardOptions = number, error = draft.heightError)
        GroupedDivider()
        FormTextField(
            draft.weight, { v -> draft.weight = v.filter { it.isDigit() || it == '.' || it == ',' }.take(5) }, "kg", label = "Weight",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            error = draft.weightError,
        )
    }
}

/** Edit everything in one place, from Settings or the "Complete your profile" card. */
@Composable
fun ProfileSheet(profile: UserProfile, onSave: (UserProfile) -> Unit, onDismiss: () -> Unit) {
    val draft = rememberProfileDraft(profile)
    PremiumBottomSheet(
        onDismiss = onDismiss,
        title = "Your profile",
        leading = "Cancel" to {},
        trailing = "Save" to { onSave(draft.toProfile()) },
        trailingEnabled = draft.name.isNotBlank() && draft.isValid,
    ) {
        GroupedSection(header = "Name") { NameField(draft) }
        Spacer(Modifier.height(20.dp))
        ProfileDetailsFields(draft)
    }
}
