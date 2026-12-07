package com.meditrack.app

import android.app.Application
import android.content.Context
import com.meditrack.app.alarm.AlarmScheduler
import com.meditrack.app.alarm.Notifications
import com.meditrack.app.data.AppDatabase
import com.meditrack.app.data.DoseItem
import com.meditrack.app.data.MedRepository
import com.meditrack.app.data.SettingsRepository
import com.meditrack.app.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val settings = SettingsRepository(context)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database: AppDatabase by lazy { AppDatabase.build(context) }
    val scheduler = AlarmScheduler(context, { database }) { settings.current().reminders.alarmsEnabled }
    val repository: MedRepository by lazy { MedRepository(database, scheduler) }
    val updates = UpdateManager(context, appScope)

    /** Fixed-time doses that are due or overdue today, untaken, and have alarms on. */
    suspend fun pendingAlarmDoses(): List<DoseItem> {
        val now = LocalTime.now()
        return repository.dayPlan(LocalDate.now())
            .overdue(now.hour * 60 + now.minute)
            .filter { it.medicine.alarmEnabled }
    }
}

class MediTrackApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        container.appScope.launch { container.scheduler.rescheduleAll() }
    }
}

val Context.appContainer: AppContainer get() = (applicationContext as MediTrackApp).container
