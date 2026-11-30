package com.momento.app.alarm

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.momento.app.MainActivity
import com.momento.app.R
import com.momento.app.domain.DailySummary
import com.momento.app.domain.Palette
import com.momento.app.domain.Priority
import com.momento.app.domain.Reminder
import com.momento.app.ui.alarm.AlarmActivity
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Posts reminder notifications. Each reminder occurrence has a stable
 * notification id, so repeated alerts replace the notification instead of
 * stacking duplicates.
 */
class Notifier(private val context: Context) {

    fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    fun showReminder(reminder: Reminder, epochDay: Long, kind: String, snoozeMinutes: Int) {
        if (!canPost()) return

        val id = notificationId(reminder.id, epochDay)
        val timeText = reminder.time.format(
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.getDefault()),
        )
        val body = if (reminder.description.isNotBlank()) reminder.description else timeText
        val urgentChannel = reminder.priority >= Priority.HIGH
        // The alarm screen plays a reminder's own sound, and it opens only when the phone is idle.
        // In use, the notification must carry a sound itself, or the reminder would be silent.
        val ownSoundOnAlarmScreen = reminder.audioId != null && Permissions.alarmScreenWillOpen(context)
        val channelId = when {
            ownSoundOnAlarmScreen -> Channels.CUSTOM_AUDIO
            urgentChannel -> Channels.ALARMS
            else -> Channels.REMINDERS
        }
        val category = if (urgentChannel) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER

        val fullScreen = Intent(context, AlarmActivity::class.java)
            .putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminder.id)
            .putExtra(AlarmScheduler.EXTRA_EPOCH_DAY, epochDay)
            .putExtra(AlarmScheduler.EXTRA_KIND, kind)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val fullScreenPi = PendingIntent.getActivity(
            context, id, fullScreen,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_REMINDER_ID, reminder.id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val openPi = PendingIntent.getActivity(
            context, id + 1, open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(Palette.colors[0])
            .setContentTitle(reminder.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(category)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .setFullScreenIntent(fullScreenPi, true)
            .addAction(
                0,
                context.getString(R.string.notif_action_complete),
                actionIntent(ACTION_COMPLETE, reminder.id, epochDay, index = 1),
            )
            .addAction(
                0,
                context.getString(R.string.notif_action_snooze, snoozeMinutes),
                actionIntent(ACTION_SNOOZE, reminder.id, epochDay, index = 2),
            )
            .addAction(
                0,
                context.getString(R.string.notif_action_dismiss),
                actionIntent(ACTION_DISMISS, reminder.id, epochDay, index = 3),
            )

        NotificationManagerCompat.from(context).notify(id, builder.build())
    }

    /** Posts the day's counts. The summary replaces the previous one, so it never stacks. */
    @SuppressLint("MissingPermission")
    fun showDailySummary(summary: DailySummary) {
        if (!canPost()) return
        val text = context.getString(
            R.string.summary_notif_text,
            summary.done,
            summary.total,
            summary.missed,
            summary.tomorrow,
        )
        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val openPi = PendingIntent.getActivity(
            context,
            DailySummaryScheduler.NOTIFICATION_ID,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, Channels.SUMMARY)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(Palette.colors[0])
            .setContentTitle(context.getString(R.string.summary_notif_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()
        NotificationManagerCompat.from(context).notify(DailySummaryScheduler.NOTIFICATION_ID, notification)
    }

    fun cancel(reminderId: Long, epochDay: Long) {
        NotificationManagerCompat.from(context).cancel(notificationId(reminderId, epochDay))
    }

    private fun actionIntent(action: String, reminderId: Long, epochDay: Long, index: Int): PendingIntent {
        val intent = Intent(context, ActionReceiver::class.java)
            .setAction(action)
            .putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
            .putExtra(AlarmScheduler.EXTRA_EPOCH_DAY, epochDay)
        return PendingIntent.getBroadcast(
            context,
            notificationId(reminderId, epochDay) * 10 + index,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_COMPLETE = "com.momento.app.action.COMPLETE"
        const val ACTION_SNOOZE = "com.momento.app.action.SNOOZE"
        const val ACTION_DISMISS = "com.momento.app.action.DISMISS"

        fun notificationId(reminderId: Long, epochDay: Long): Int =
            ((reminderId * 1_000_003L + epochDay) and 0x7FFFFFFFL).toInt()
    }
}
