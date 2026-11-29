package com.momento.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.momento.app.MomentoApp
import kotlinx.coroutines.launch

/** Fires when an alert alarm or a snooze alarm goes off. */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AlarmScheduler.ACTION_FIRE) return
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId < 0L) return
        val epochDay = intent.getLongExtra(AlarmScheduler.EXTRA_EPOCH_DAY, -1L)
        val kind = intent.getStringExtra(AlarmScheduler.EXTRA_KIND) ?: AlarmScheduler.KIND_ALERT

        val container = (context.applicationContext as MomentoApp).container
        val result = goAsync()
        container.appScope.launch {
            try {
                container.repository.onAlarmFired(
                    id = reminderId,
                    epochDay = epochDay,
                    kind = kind,
                    snoozeMinutes = container.settings.current().snoozeMinutes,
                )
            } finally {
                result.finish()
            }
        }
    }
}

/** Handles the Complete, Snooze and Dismiss buttons on reminder notifications. */
class ActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId < 0L) return
        val epochDay = intent.getLongExtra(AlarmScheduler.EXTRA_EPOCH_DAY, -1L)

        val container = (context.applicationContext as MomentoApp).container
        val result = goAsync()
        container.appScope.launch {
            try {
                when (intent.action) {
                    Notifier.ACTION_COMPLETE -> container.repository.complete(reminderId, epochDay)
                    Notifier.ACTION_SNOOZE -> container.repository.snooze(
                        reminderId,
                        epochDay,
                        container.settings.current().snoozeMinutes,
                    )
                    Notifier.ACTION_DISMISS -> container.repository.dismiss(reminderId, epochDay)
                }
            } finally {
                result.finish()
            }
        }
    }
}

/** Rebuilds all alarms after reboot, app update, or time-zone and clock changes. */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as MomentoApp).container
        val result = goAsync()
        container.appScope.launch {
            try {
                container.repository.rescheduleAll()
                container.dailySummary.sync(container.settings.current())
            } finally {
                result.finish()
            }
        }
    }
}
