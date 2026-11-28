package com.momento.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.momento.app.domain.MAX_ALERTS
import com.momento.app.domain.Reminder
import com.momento.app.domain.ReminderStatus
import com.momento.app.domain.RecurrenceEngine
import com.momento.app.domain.toSeries
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Schedules exact alarms with AlarmManager.
 *
 * Every reminder owns a block of request codes: one slot per alert
 * (0 until [MAX_ALERTS]) plus one snooze slot. Re-scheduling a reminder
 * cancels its alert slots and sets the new ones, so nothing is duplicated.
 * Alarms are rebuilt from the database after reboot, app update, and
 * time-zone or clock changes (see [BootReceiver]).
 */
class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager =
        context.getSystemService(AlarmManager::class.java)

    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    /**
     * Replaces all alert alarms for [reminder] with the next upcoming ones.
     * Snooze alarms are only cancelled when the reminder is no longer active.
     */
    fun apply(
        reminder: Reminder,
        completedDays: Set<Long>,
        excludedDays: Set<Long>,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ) {
        cancelAlerts(reminder.id)
        if (reminder.status != ReminderStatus.ACTIVE) {
            cancelSnooze(reminder.id)
            return
        }
        if (reminder.isPaused) return

        val offsets = reminder.alertOffsetsMinutes.take(MAX_ALERTS)
        if (offsets.isEmpty()) return

        val series = reminder.toSeries(excludedDays, zone)
        val occurrence = RecurrenceEngine.nextAlarmOccurrence(series, completedDays, now, offsets) ?: return

        offsets.forEachIndexed { slot, offset ->
            val fireAt = occurrence.instant.minus(Duration.ofMinutes(offset.toLong()))
            if (fireAt.isAfter(now)) {
                setAlarm(fireAt.toEpochMilli(), pending(reminder.id, slot, occurrence.epochDay, KIND_ALERT))
            }
        }
    }

    fun scheduleSnooze(reminderId: Long, epochDay: Long, minutes: Int, now: Instant = Instant.now()) {
        val fireAt = now.plus(Duration.ofMinutes(minutes.toLong()))
        setAlarm(fireAt.toEpochMilli(), pending(reminderId, SLOT_SNOOZE, epochDay, KIND_SNOOZE))
    }

    fun cancelAlerts(reminderId: Long) {
        for (slot in 0 until MAX_ALERTS) cancelSlot(reminderId, slot)
    }

    fun cancelSnooze(reminderId: Long) = cancelSlot(reminderId, SLOT_SNOOZE)

    fun cancelAll(reminderId: Long) {
        cancelAlerts(reminderId)
        cancelSnooze(reminderId)
    }

    private fun setAlarm(triggerAtMillis: Long, operation: PendingIntent) {
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
        } else {
            // Exact alarms are not allowed (Android 12+ without permission). Fall back
            // to an inexact alarm; the settings screen explains how to fix this.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, operation)
        }
    }

    private fun cancelSlot(reminderId: Long, slot: Int) {
        val existing = PendingIntent.getBroadcast(
            context,
            requestCode(reminderId, slot),
            baseIntent(),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(existing)
        existing.cancel()
    }

    private fun pending(reminderId: Long, slot: Int, epochDay: Long, kind: String): PendingIntent {
        val intent = baseIntent()
            .putExtra(EXTRA_REMINDER_ID, reminderId)
            .putExtra(EXTRA_EPOCH_DAY, epochDay)
            .putExtra(EXTRA_KIND, kind)
        return PendingIntent.getBroadcast(
            context,
            requestCode(reminderId, slot),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun baseIntent(): Intent =
        Intent(context, AlarmReceiver::class.java).setAction(ACTION_FIRE)

    private fun requestCode(reminderId: Long, slot: Int): Int =
        ((reminderId * 16 + slot) and 0x7FFFFFFFL).toInt()

    companion object {
        const val ACTION_FIRE = "com.momento.app.action.FIRE"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_EPOCH_DAY = "epoch_day"
        const val EXTRA_KIND = "kind"
        const val KIND_ALERT = "alert"
        const val KIND_SNOOZE = "snooze"

        private const val SLOT_SNOOZE = 9
    }
}
