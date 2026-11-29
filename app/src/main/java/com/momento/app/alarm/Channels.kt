package com.momento.app.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import com.momento.app.R

/** Notification channels. Channel sounds are immutable once created, so ids are versioned. */
object Channels {
    const val ALARMS = "momento_alarms_v1"
    const val REMINDERS = "momento_reminders_v1"
    const val SUMMARY = "momento_summary_v1"

    /**
     * Used by reminders with their own imported sound. The notification itself is
     * silent; the sound plays in the alarm screen instead, so it does not play twice.
     */
    const val CUSTOM_AUDIO = "momento_custom_audio_v1"

    fun createAll(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)

        val alarmAudio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val reminderAudio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val alarms = NotificationChannel(
            ALARMS,
            context.getString(R.string.channel_alarms),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_alarms_desc)
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), alarmAudio)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 800L, 400L, 800L)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val reminders = NotificationChannel(
            REMINDERS,
            context.getString(R.string.channel_reminders),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_reminders_desc)
            setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION), reminderAudio)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val summary = NotificationChannel(
            SUMMARY,
            context.getString(R.string.channel_summary),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = context.getString(R.string.channel_summary_desc)
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }

        val customAudio = NotificationChannel(
            CUSTOM_AUDIO,
            context.getString(R.string.channel_custom_audio),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.channel_custom_audio_desc)
            setSound(null, null)
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 800L, 400L, 800L)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        manager.createNotificationChannels(listOf(alarms, reminders, summary, customAudio))
    }
}
