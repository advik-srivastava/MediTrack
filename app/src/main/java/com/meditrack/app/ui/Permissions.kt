package com.meditrack.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.meditrack.app.appContainer

data class ReminderPermissions(
    val notifications: Boolean,
    val exactAlarms: Boolean,
    val fullScreen: Boolean,
    val batteryUnrestricted: Boolean,
    /** "Display over other apps": lets the alarm screen open on top of whatever is on screen. */
    val overApps: Boolean = true,
) {
    val allCritical: Boolean get() = notifications && exactAlarms && fullScreen
}

fun readPermissions(context: Context): ReminderPermissions {
    val scheduler = context.appContainer.scheduler
    val power = context.getSystemService<PowerManager>()
    return ReminderPermissions(
        notifications = scheduler.canNotify(),
        exactAlarms = scheduler.canScheduleExact(),
        fullScreen = scheduler.canUseFullScreen(),
        batteryUnrestricted = Build.VERSION.SDK_INT < Build.VERSION_CODES.M ||
            (power?.isIgnoringBatteryOptimizations(context.packageName) ?: true),
        overApps = scheduler.canDrawOverApps(),
    )
}

/** Re-reads permission state every time the screen resumes (people come back from system settings). */
@Composable
fun rememberReminderPermissions(): ReminderPermissions {
    val context = LocalContext.current
    var state by remember { mutableStateOf(readPermissions(context)) }
    LifecycleResumeEffect(Unit) {
        state = readPermissions(context)
        onPauseOrDispose { }
    }
    return state
}

object SystemSettings {
    fun notifications(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            appDetails(context)
        }

    fun exactAlarms(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
        } else {
            appDetails(context)
        }

    fun fullScreen(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= 34) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))
        } else {
            notifications(context)
        }

    fun overApps(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
        } else {
            appDetails(context)
        }

    @SuppressLint("InlinedApi")
    fun battery(): Intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun appDetails(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    fun open(context: Context, intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            context.startActivity(appDetails(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
