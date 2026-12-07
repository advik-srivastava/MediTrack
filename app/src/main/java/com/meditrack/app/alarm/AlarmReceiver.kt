package com.meditrack.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.meditrack.app.appContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_FIRE -> onFire(app, intent.getStringExtra(EXTRA_KIND) ?: KIND_DOSE)
                    ACTION_SNOOZE -> AlarmController.snooze(app)
                    ACTION_SILENCE -> AlarmController.silence(app)
                    ACTION_STOP_TEST -> AlarmController.stopTest(app)
                }
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun onFire(context: Context, kind: String) {
        val container = context.appContainer
        if (kind != KIND_TEST && !container.settings.current().reminders.alarmsEnabled) {
            container.scheduler.rescheduleAll() // clears anything left over
            return
        }
        val due = container.pendingAlarmDoses()
        if (kind == KIND_TEST || due.isNotEmpty()) {
            if (kind == KIND_DOSE) container.scheduler.repeatCount = 0
            AlarmController.startRinging(context, due, test = kind == KIND_TEST)
        }
        container.scheduler.rescheduleAll()
    }

    companion object {
        const val ACTION_FIRE = "com.meditrack.app.action.FIRE"
        const val ACTION_SNOOZE = "com.meditrack.app.action.SNOOZE"
        const val ACTION_SILENCE = "com.meditrack.app.action.SILENCE"
        const val ACTION_STOP_TEST = "com.meditrack.app.action.STOP_TEST"
        const val EXTRA_KIND = "kind"
        const val KIND_DOSE = "dose"
        const val KIND_REPEAT = "repeat"
        const val KIND_TEST = "test"
    }
}

/** Restores the alarm plan after reboot, app update, clock or time-zone changes, or a permission change. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val app = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.appContainer.scheduler.rescheduleAll()
            } finally {
                result.finish()
            }
        }
    }
}
