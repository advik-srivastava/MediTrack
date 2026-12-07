package com.meditrack.app.alarm

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import com.meditrack.app.MainActivity
import com.meditrack.app.data.AppDatabase
import com.meditrack.app.data.ScheduleType
import com.meditrack.app.data.isScheduledOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Plans exactly one "next dose" alarm plus an optional follow-up (snooze or SOS repeat).
 * Re-run after every data change, on boot, and on time or time-zone changes.
 */
class AlarmScheduler(
    private val context: Context,
    private val db: () -> AppDatabase,
    private val alarmsEnabled: suspend () -> Boolean = { true },
) {

    private val alarmManager: AlarmManager = context.getSystemService()!!
    private val prefs = context.getSharedPreferences("alarm_state", Context.MODE_PRIVATE)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    fun canNotify(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun canUseFullScreen(): Boolean =
        Build.VERSION.SDK_INT < 34 || context.getSystemService<NotificationManager>()!!.canUseFullScreenIntent()

    /** Time of the next planned dose alarm, or null. */
    val nextAlarmAt: Long? get() = prefs.getLong(KEY_NEXT, 0L).takeIf { it > 0 }

    suspend fun rescheduleAll() = withContext(Dispatchers.IO) {
        val next = if (alarmsEnabled()) findNextDoseMillis(System.currentTimeMillis()) else null
        if (next == null) {
            cancel(REQ_MAIN)
            prefs.edit().remove(KEY_NEXT).apply()
        } else {
            set(REQ_MAIN, next, AlarmReceiver.KIND_DOSE)
            prefs.edit().putLong(KEY_NEXT, next).apply()
        }
    }

    private suspend fun findNextDoseMillis(now: Long): Long? {
        val database = db()
        val medicines = database.medicineDao().getAll()
            .filter { it.scheduleType == ScheduleType.FIXED_TIMES && it.alarmEnabled && !it.archived && it.times.isNotEmpty() }
        if (medicines.isEmpty()) return null
        val archivedTreatments = database.treatmentDao().getAll().filter { it.archived }.map { it.id }.toSet()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        for (offset in 0L..8L) {
            val date = today.plusDays(offset)
            val logs = database.doseLogDao().getDay(date.toEpochDay())
            val candidates = medicines
                .filter { it.treatmentId !in archivedTreatments && it.isScheduledOn(date) }
                .flatMap { m ->
                    m.times.filter { minute ->
                        logs.none { it.medicineId == m.id && it.slot == minute }
                    }
                }
                .map { minute -> LocalDateTime.of(date, java.time.LocalTime.of(minute / 60, minute % 60)).atZone(zone).toInstant().toEpochMilli() }
                .filter { it > now }
            candidates.minOrNull()?.let { return it }
        }
        return null
    }

    fun scheduleFollowUp(atMillis: Long, kind: String) = set(REQ_FOLLOW_UP, atMillis, kind)

    fun cancelFollowUp() = cancel(REQ_FOLLOW_UP)

    fun canDrawOverApps(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || android.provider.Settings.canDrawOverlays(context)

    /** Rings a test alarm a few seconds from now so people can check sound and full-screen alerts. */
    fun scheduleTest(delayMillis: Long = 5_000) =
        set(REQ_TEST, System.currentTimeMillis() + delayMillis, AlarmReceiver.KIND_TEST)

    var repeatCount: Int
        get() = prefs.getInt(KEY_REPEATS, 0)
        set(value) = prefs.edit().putInt(KEY_REPEATS, value).apply()

    private fun set(requestCode: Int, atMillis: Long, kind: String) {
        val operation = receiverIntent(requestCode, kind)
        if (canScheduleExact()) {
            // setAlarmClock is the most reliable path: exempt from Doze and shown in the status bar.
            val show = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(atMillis, show), operation)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMillis, operation)
        }
    }

    private fun cancel(requestCode: Int) {
        alarmManager.cancel(receiverIntent(requestCode, AlarmReceiver.KIND_DOSE))
    }

    private fun receiverIntent(requestCode: Int, kind: String): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_FIRE).putExtra(AlarmReceiver.EXTRA_KIND, kind),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        private const val REQ_MAIN = 100
        private const val REQ_FOLLOW_UP = 101
        private const val REQ_TEST = 102
        private const val KEY_NEXT = "next_alarm"
        private const val KEY_REPEATS = "repeat_count"
    }
}
