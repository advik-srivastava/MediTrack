package com.meditrack.app.alarm

import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.meditrack.app.appContainer
import com.meditrack.app.data.DoseItem
import com.meditrack.app.ui.formatTime
import java.time.Instant
import java.time.ZoneId

/** Shared alarm actions used by the receiver, the ringing service and the SOS screen. */
object AlarmController {

    fun describe(due: List<DoseItem>): Pair<String, String> {
        if (due.isEmpty()) return "Medicine SOS" to "Time for your medicine."
        val title = if (due.size == 1) "Time for ${due.first().medicine.name}" else "${due.size} doses need attention"
        val text = due.joinToString(", ") { d ->
            listOf(d.medicine.name, d.medicine.dosage).filter { it.isNotBlank() }.joinToString(" ")
        }
        return title to text
    }

    fun startRinging(context: Context, due: List<DoseItem>, test: Boolean) {
        val (title, text) = if (test) "Test alarm" to "Sound, vibration and the alarm screen are working." else describe(due)
        try {
            ContextCompat.startForegroundService(context, AlarmService.ringIntent(context, title, text, test))
        } catch (e: IllegalStateException) {
            // Foreground service start can be refused (for example with inexact alarms on Android 12+).
            // Fall back to a high-priority notification that still carries the full-screen intent and alarm sound.
            postFallback(context, title, text, test)
        } catch (e: SecurityException) {
            postFallback(context, title, text, test)
        }
    }

    private fun postFallback(context: Context, title: String, text: String, test: Boolean) {
        try {
            NotificationManagerCompat.from(context).notify(
                Notifications.ID_ALARM,
                Notifications.alarm(context, title, text, test, Notifications.CHANNEL_REMINDER),
            )
        } catch (_: SecurityException) {
        }
    }

    /** Ends a test alarm. Never touches real dose follow-ups. */
    fun stopTest(context: Context) {
        AlarmService.stop(context)
        NotificationManagerCompat.from(context).cancel(Notifications.ID_ALARM)
    }

    /** Master switch turned off: stop anything ringing and clear every planned alarm. */
    suspend fun disableAll(context: Context) {
        val container = context.appContainer
        AlarmService.stop(context)
        container.scheduler.cancelFollowUp()
        container.scheduler.repeatCount = 0
        container.scheduler.rescheduleAll()
        Notifications.cancelAll(context)
    }

    /** Stops the sound and plans a follow-up after the snooze length. */
    suspend fun snooze(context: Context) {
        val container = context.appContainer
        AlarmService.stop(context)
        NotificationManagerCompat.from(context).cancel(Notifications.ID_ALARM)
        val minutes = container.settings.current().reminders.snoozeMinutes
        val at = System.currentTimeMillis() + minutes * 60_000L
        container.scheduler.scheduleFollowUp(at, AlarmReceiver.KIND_REPEAT)
        Notifications.status(context, "Snoozed", "MediTrack will remind you again at ${formatTime(context, at.toLocalMinute())}.")
    }

    /** Stops the sound. If doses are still pending, the SOS repeats until the repeat limit is reached. */
    suspend fun silence(context: Context) {
        val container = context.appContainer
        AlarmService.stop(context)
        NotificationManagerCompat.from(context).cancel(Notifications.ID_ALARM)
        val due = container.pendingAlarmDoses()
        if (due.isEmpty()) {
            resolved(context)
            return
        }
        val reminders = container.settings.current().reminders
        val scheduler = container.scheduler
        if (scheduler.repeatCount < reminders.maxRepeats) {
            scheduler.repeatCount = scheduler.repeatCount + 1
            val at = System.currentTimeMillis() + reminders.repeatMinutes * 60_000L
            scheduler.scheduleFollowUp(at, AlarmReceiver.KIND_REPEAT)
            Notifications.status(
                context,
                describe(due).first,
                "Still pending. The alarm will ring again at ${formatTime(context, at.toLocalMinute())}.",
            )
        } else {
            Notifications.status(context, describe(due).first, "Still pending. Open MediTrack to mark it.")
        }
    }

    /** Everything due has been taken: stop ringing and clear follow-ups. */
    fun resolved(context: Context) {
        val container = context.appContainer
        AlarmService.stop(context)
        container.scheduler.cancelFollowUp()
        container.scheduler.repeatCount = 0
        Notifications.cancelAll(context)
    }

    private fun Long.toLocalMinute(): Int {
        val t = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalTime()
        return t.hour * 60 + t.minute
    }

    val supportsFullScreenCheck: Boolean get() = Build.VERSION.SDK_INT >= 34
}
