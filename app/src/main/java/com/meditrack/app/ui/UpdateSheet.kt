package com.meditrack.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meditrack.app.ui.components.PremiumBottomSheet
import com.meditrack.app.ui.components.PremiumCard
import com.meditrack.app.ui.components.PrimaryButton
import com.meditrack.app.ui.components.SecondaryButton
import com.meditrack.app.ui.screens.AppMark
import com.meditrack.app.ui.theme.AppShapes
import com.meditrack.app.ui.theme.MediTrackTheme
import com.meditrack.app.update.AppRelease
import com.meditrack.app.update.UpdateManager
import com.meditrack.app.update.UpdateState
import java.util.Locale

/** Sheet for an available update: what's new, then download with progress, then install. */
@Composable
fun UpdateSheet(state: UpdateState, updates: UpdateManager, onDismiss: () -> Unit) {
    val release: AppRelease = when (state) {
        is UpdateState.Available -> state.release
        is UpdateState.Downloading -> state.release
        is UpdateState.ReadyToInstall -> state.release
        is UpdateState.Failed -> state.release ?: return
        else -> return
    }
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val context = LocalContext.current
    val haptics = MediTrackTheme.haptics

    PremiumBottomSheet(onDismiss = onDismiss) { closer ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            AppMark(size = 72.dp)
            Spacer(Modifier.height(16.dp))
            Text("MediTrack ${release.version}", style = t.title, color = c.textPrimary)
            Spacer(Modifier.height(4.dp))
            Text(
                buildString {
                    append("You have ${updates.currentVersion}")
                    if (release.sizeBytes > 0) append(" · ${formatSize(release.sizeBytes)} download")
                },
                style = t.secondary,
                color = c.textSecondary,
            )
        }
        Spacer(Modifier.height(20.dp))

        val notes = releaseNotes(release.notes)
        if (notes.isNotEmpty()) {
            PremiumCard(Modifier.fillMaxWidth()) {
                Text("What's new", style = t.captionMedium, color = c.textSecondary)
                Spacer(Modifier.height(8.dp))
                notes.forEach { line ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Box(
                            Modifier
                                .padding(top = 8.dp, end = 10.dp)
                                .width(6.dp)
                                .height(6.dp)
                                .clip(AppShapes.pill)
                                .background(c.accent),
                        )
                        Text(line, style = t.body, color = c.textPrimary)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        when (state) {
            is UpdateState.Downloading -> {
                val p by animateFloatAsState(state.progress, tween(250), label = "download")
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(AppShapes.pill)
                        .background(c.fill),
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(p.coerceIn(0.02f, 1f))
                            .clip(AppShapes.pill)
                            .background(c.accent),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Downloading… ${(state.progress * 100).toInt()}%",
                    style = t.secondaryMedium,
                    color = c.textSecondary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
            is UpdateState.ReadyToInstall -> {
                PrimaryButton(
                    "Install update",
                    onClick = { haptics.confirm(); updates.install(context, state.file) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.InstallMobile,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Android will ask you to confirm. Your medicines and history stay as they are.",
                    style = t.caption,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is UpdateState.Failed -> {
                Text(state.message, style = t.secondary, color = c.danger, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Try again", { updates.download(release) }, Modifier.fillMaxWidth(), icon = Icons.Rounded.Refresh)
            }
            else -> {
                PrimaryButton(
                    "Update now",
                    onClick = { haptics.confirm(); updates.download(release) },
                    modifier = Modifier.fillMaxWidth(),
                    icon = Icons.Rounded.Download,
                )
                Spacer(Modifier.height(10.dp))
                SecondaryButton("Later", { closer.close { updates.dismissedVersion = release.version } }, Modifier.fillMaxWidth())
            }
        }
    }
}

private fun releaseNotes(body: String): List<String> =
    body.lines()
        .map { it.trim() }
        .filter { it.startsWith("- ") || it.startsWith("* ") }
        .map { it.drop(2).replace("**", "").trim() }
        .filter { it.isNotEmpty() }
        .take(8)

private fun formatSize(bytes: Long): String = String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)

