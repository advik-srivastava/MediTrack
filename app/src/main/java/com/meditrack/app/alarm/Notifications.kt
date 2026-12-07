package com.meditrack.app.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import com.meditrack.app.MainActivity
import com.meditrack.app.R

object Notifications {
    const val CHANNEL_ALARM = "medicine_sos"
    const val CHANNEL_REMINDER = "medicine_reminder"
    const val CHANNEL_STATUS = "medicine_status"
    const val ID_ALARM = 1001
    const val ID_STATUS = 1002

    private const val BRAND_GREEN = 0xFF1E7B34.toInt()

    fun createChannels(context: Context) {
        // Channels exist from Android 8.0; older versions use the per-notification priority and sound instead.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService<NotificationManager>() ?: return
        val alarm = NotificationChannel(CHANNEL_ALARM, "Medicine SOS alarms", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Full-screen alarm when a dose is due. Sound and vibration are played by the alarm itself."
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            setBypassDnd(false)
        }
        val reminder = NotificationChannel(CHANNEL_REMINDER, "Dose reminders", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Used when the full alarm cannot start."
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            enableVibration(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        val status = NotificationChannel(CHANNEL_STATUS, "Snoozed and pending doses", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Quiet notes about snoozed or still-pending doses."
        }
        nm.createNotificationChannels(listOf(alarm, reminder, status))
    }

    fun alarmActivityIntent(context: Context, test: Boolean): PendingIntent = PendingIntent.getActivity(
        context,
        if (test) 21 else 20,
        Intent(context, AlarmActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
            .putExtra(AlarmActivity.EXTRA_TEST, test),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun actionIntent(context: Context, action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        code,
        Intent(context, AlarmReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun publicVersion(context: Context, channel: String) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(BRAND_GREEN)
            .setContentTitle("Medicine reminder")
            .setContentText("Unlock to see details")
            .build()

    fun alarm(context: Context, title: String, text: String, test: Boolean, channel: String = CHANNEL_ALARM) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(BRAND_GREEN)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion(context, channel))
            .setOngoing(channel == CHANNEL_ALARM)
            .setAutoCancel(channel != CHANNEL_ALARM)
            .setOnlyAlertOnce(true)
            .setFullScreenIntent(alarmActivityIntent(context, test), true)
            .setContentIntent(alarmActivityIntent(context, test))
            .apply {
                if (test) {
                    addAction(0, "Stop", actionIntent(context, AlarmReceiver.ACTION_STOP_TEST, 33))
                } else {
                    addAction(0, "Snooze", actionIntent(context, AlarmReceiver.ACTION_SNOOZE, 31))
                    addAction(0, "Stop sound", actionIntent(context, AlarmReceiver.ACTION_SILENCE, 32))
                }
            }
            .build()

    fun status(context: Context, title: String, text: String) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        val open = PendingIntent.getActivity(
            context, 40, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_stat_pill)
            .setColor(BRAND_GREEN)
            .setContentTitle(title)
            .setContentText(text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion(context, CHANNEL_STATUS))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(ID_STATUS, n)
        } catch (_: SecurityException) {
        }
    }

    fun cancelAll(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID_ALARM)
        NotificationManagerCompat.from(context).cancel(ID_STATUS)
    }
}
