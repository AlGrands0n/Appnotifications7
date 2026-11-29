package com.momento.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.momento.app.domain.DailySummaries
import com.momento.app.settings.AppPrefs
import java.time.ZonedDateTime

/**
 * Keeps one alarm for the daily summary notification in line with the settings.
 * The receiver schedules the following day's alarm after each one fires, so the
 * alarm survives across days without a repeating alarm that drifts.
 */
class DailySummaryScheduler(private val context: Context) {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    /** Schedules the next summary when enabled, or cancels it when disabled. Safe to call often. */
    fun sync(prefs: AppPrefs, now: ZonedDateTime = ZonedDateTime.now()) {
        cancel()
        if (!prefs.dailySummaryEnabled) return
        val next = DailySummaries.nextTrigger(now, prefs.dailySummaryMinutes)
        // Inexact on purpose: a summary a few minutes late is fine and needs no exact-alarm permission.
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            next.toInstant().toEpochMilli(),
            pendingIntent(),
        )
    }

    fun cancel() {
        val existing = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            baseIntent(),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(existing)
        existing.cancel()
    }

    private fun pendingIntent(): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        baseIntent(),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun baseIntent(): Intent =
        Intent(context, DailySummaryReceiver::class.java).setAction(ACTION)

    companion object {
        const val ACTION = "com.momento.app.action.DAILY_SUMMARY"
        const val NOTIFICATION_ID = 7_000_002
        private const val REQUEST_CODE = 7_000_001
    }
}
