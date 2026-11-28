package com.momento.app

import android.app.Application
import android.content.Context
import com.momento.app.alarm.AlarmScheduler
import com.momento.app.alarm.Channels
import com.momento.app.alarm.Notifier
import com.momento.app.data.MomentoDatabase
import com.momento.app.data.ReminderRepository
import com.momento.app.settings.AppSettings
import com.momento.app.settings.LocaleHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MomentoApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleHelper.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        Channels.createAll(this)
        container = AppContainer(this)
        // Alarms survive process death, but re-syncing on start is cheap and idempotent.
        container.appScope.launch { container.repository.rescheduleAll() }
    }
}

/** Hand-written dependency container; kept small on purpose. */
class AppContainer(context: Context) {
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val settings: AppSettings = AppSettings(context)

    private val database: MomentoDatabase = MomentoDatabase.build(context)
    private val scheduler: AlarmScheduler = AlarmScheduler(context)
    private val notifier: Notifier = Notifier(context)

    val repository: ReminderRepository = ReminderRepository(database.dao(), scheduler, notifier)
}
