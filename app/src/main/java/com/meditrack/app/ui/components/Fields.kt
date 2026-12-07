package com.meditrack.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.outlined.Person
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.MediTrackTheme

/** Inline text field for grouped forms: no outline, placeholder in secondary text. */
@Composable
fun FormTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    singleLine: Boolean = true,
    minLines: Int = 1,
    error: String? = null,
) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
    ) {
        if (label != null) {
            Text(label, style = t.body, color = c.textPrimary, modifier = Modifier.width(112.dp))
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = t.body.copy(color = c.textPrimary),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            modifier = Modifier
                .weight(1f)
                .semantics {
                    contentDescription = label ?: placeholder
                    if (error != null) error(error)
                },
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = t.body, color = c.textSecondary)
                    inner()
                }
            },
        )
    }
}

@Composable
fun InlineError(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MediTrackTheme.type.caption,
        color = MediTrackTheme.colors.danger,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
    )
}

@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 36.dp) {
    val c = MediTrackTheme.colors
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
    Box(
        modifier
            .size(size)
            .clip(AppShapes.pill)
            .background(c.fill),
        contentAlignment = Alignment.Center,
    ) {
        if (initials.isNotEmpty()) {
            Text(initials, style = if (size > 48.dp) MediTrackTheme.type.title else MediTrackTheme.type.secondaryMedium, color = c.textPrimary)
        } else {
            androidx.compose.material3.Icon(
                androidx.compose.material.icons.Icons.Outlined.Person,
                contentDescription = null,
                tint = c.textSecondary,
                modifier = Modifier.size(size * 0.55f),
            )
        }
    }
}

