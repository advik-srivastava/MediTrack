package com.meditrack.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlarmOn
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.NoAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.meditrack.app.appContainer
import com.meditrack.app.ui.components.GroupedDivider
import com.meditrack.app.ui.components.GroupedSection
import com.meditrack.app.ui.components.IconTile
import com.meditrack.app.ui.components.ListRow
import com.meditrack.app.ui.components.TileDividerInset
import com.meditrack.app.ui.components.TopBar
import com.meditrack.app.ui.components.appClickable
import com.meditrack.app.ui.theme.AppSpacing
import com.meditrack.app.ui.theme.MediTrackTheme
import com.meditrack.app.update.UpdateManager

const val STUDIO_NAME = "Crazified Studios"
const val STUDIO_URL = "https://crazifiedstudios.com"

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val context = LocalContext.current
    val version = context.appContainer.updates.currentVersion
    val open: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background),
    ) {
        TopBar(backLabel = "Settings", onBack = onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppSpacing.screenHorizontal,
                end = AppSpacing.screenHorizontal,
                top = 8.dp,
                bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.section),
        ) {
            item(key = "hero") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppMark(size = 88.dp)
                    Spacer(Modifier.height(18.dp))
                    Text("MediTrack", style = t.largeTitle, color = c.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Version $version", style = t.secondaryMedium, color = c.textSecondary)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "A calm, private way to remember every medicine, on time, every day.",
                        style = t.body,
                        color = c.textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }

            item(key = "privacy") {
                GroupedSection(
                    header = "Your privacy",
                    footer = "Uninstalling MediTrack removes all of its data from your phone.",
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Outlined.Shield, tint = c.success)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Your data stays on your phone", style = t.headline, color = c.textPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "MediTrack doesn't collect, sell or share anything about you.",
                                style = t.secondary,
                                color = c.textSecondary,
                            )
                        }
                    }
                    GroupedDivider()
                    ListRow(
                        "Stored only on this device",
                        subtitle = "Medicines, doses and history live in a private database that other apps can't read.",
                        icon = Icons.Outlined.PhoneAndroid,
                    )
                    GroupedDivider(TileDividerInset)
                    ListRow("No account needed", subtitle = "No sign-up, email or phone number.", icon = Icons.Outlined.NoAccounts)
                    GroupedDivider(TileDividerInset)
                    ListRow("No ads or tracking", subtitle = "No analytics, no advertising IDs, no third-party SDKs.", icon = Icons.Outlined.VisibilityOff)
                    GroupedDivider(TileDividerInset)
                    ListRow(
                        "Not backed up to the cloud",
                        subtitle = "Health data isn't copied to Google Drive or anywhere else.",
                        icon = Icons.Outlined.CloudOff,
                    )
                    GroupedDivider(TileDividerInset)
                    ListRow(
                        "Internet only for updates",
                        subtitle = "The app only asks GitHub whether a newer version exists. Nothing about you is sent.",
                        icon = Icons.Outlined.Lock,
                    )
                }
            }

            item(key = "features") {
                GroupedSection(header = "What MediTrack does") {
                    ListRow("Daily plan", subtitle = "Every dose for today, grouped by morning, afternoon and night.", icon = Icons.Outlined.Medication)
                    GroupedDivider(TileDividerInset)
                    ListRow("On-time reminders", subtitle = "Exact alarms that ring even when your phone is locked.", icon = Icons.Outlined.Notifications)
                    GroupedDivider(TileDividerInset)
                    ListRow("SOS alarm", subtitle = "Rings again until you mark a missed dose.", icon = Icons.Outlined.AlarmOn)
                    GroupedDivider(TileDividerInset)
                    ListRow("History", subtitle = "See how consistent you've been, day by day.", icon = Icons.Outlined.History)
                }
            }

            item(key = "links") {
                GroupedSection(
                    footer = "MediTrack helps you remember your medicines. It does not give medical advice; always follow your doctor's instructions.",
                ) {
                    ListRow("Crazified Studios", icon = Icons.Outlined.Language, value = "Website", onClick = { open(STUDIO_URL) })
                    GroupedDivider(TileDividerInset)
                    ListRow("Release notes", icon = Icons.Outlined.NewReleases, onClick = { open(UpdateManager.RELEASES_URL) })
                    GroupedDivider(TileDividerInset)
                    ListRow(
                        "Check for updates",
                        icon = Icons.Outlined.SystemUpdate,
                        onClick = { context.appContainer.updates.checkNowAndShow() },
                    )
                }
            }

            item(key = "credit") {
                MadeWithLove(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .navigationBarsPadding(),
                    showCopyright = true,
                )
            }
        }
    }
}

/** "Made with ♥ by Crazified Studios", with the studio site as a link underneath. */
@Composable
fun MadeWithLove(modifier: Modifier = Modifier, showCopyright: Boolean = false) {
    val c = MediTrackTheme.colors
    val t = MediTrackTheme.type
    val context = LocalContext.current
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Made with ❤️ by $STUDIO_NAME",
            style = t.secondaryMedium,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "crazifiedstudios.com",
            style = t.captionMedium,
            color = c.accent,
            modifier = Modifier
                .appClickable(
                    { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(STUDIO_URL))) } },
                    onClickLabel = "Open the Crazified Studios website",
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
        if (showCopyright) {
            Text("© 2026 $STUDIO_NAME", style = t.caption, color = c.textSecondary)
        }
    }
}
