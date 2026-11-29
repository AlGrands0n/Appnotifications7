package com.momento.app.ui.alarm

import android.content.Context
import android.os.Build
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.momento.app.AppContainer
import com.momento.app.MomentoApp
import com.momento.app.R
import com.momento.app.alarm.AlarmScheduler
import com.momento.app.audio.AudioPlayback
import com.momento.app.domain.Reminder
import com.momento.app.settings.LocaleHelper
import com.momento.app.ui.components.currentLocale
import com.momento.app.ui.format.Fmt
import com.momento.app.ui.theme.DeepBlue
import com.momento.app.ui.theme.MidnightNavy
import com.momento.app.ui.theme.MomentoTheme
import com.momento.app.ui.theme.Turquoise
import com.momento.app.ui.theme.TurquoiseSoft
import java.time.LocalDate
import kotlinx.coroutines.launch

/**
 * Full-screen alarm shown from the reminder's full-screen notification.
 * It can appear over the lock screen; Android 14+ may still require the user to
 * allow full-screen intents (see Settings).
 */
class AlarmActivity : ComponentActivity() {

    /** Plays the reminder's own sound. Null once the screen is gone, so late results are ignored. */
    private var playback: AudioPlayback? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrap(newBase))
    }

    override fun onDestroy() {
        playback?.stop()
        playback = null
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, -1L)
        val epochDay = intent.getLongExtra(AlarmScheduler.EXTRA_EPOCH_DAY, -1L)
        if (reminderId < 0L) {
            finish()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        val container = (application as MomentoApp).container
        val snoozeMinutes = container.settings.current().snoozeMinutes

        // Custom sounds play here, not in the notification, so the notification is silent for them.
        val player = AudioPlayback(this)
        playback = player
        container.appScope.launch {
            val reminder = container.repository.loadReminder(reminderId) ?: return@launch
            val asset = reminder.audioId?.let { container.repository.loadAudio(it) } ?: return@launch
            val prefs = container.settings.current()
            runOnUiThread {
                player.play(
                    uri = Uri.parse(asset.uri),
                    volumePercent = prefs.alarmVolumePercent,
                    loop = prefs.audioLoop,
                    fadeInSeconds = prefs.fadeInSeconds,
                )
            }
        }

        setContent {
            MomentoTheme(darkTheme = true) {
                AlarmScreen(
                    container = container,
                    reminderId = reminderId,
                    epochDay = epochDay,
                    snoozeMinutes = snoozeMinutes,
                    onComplete = {
                        container.appScope.launch { container.repository.complete(reminderId, epochDay) }
                        finish()
                    },
                    onSnooze = {
                        container.appScope.launch {
                            container.repository.snooze(reminderId, epochDay, snoozeMinutes)
                        }
                        finish()
                    },
                    onDismiss = {
                        container.appScope.launch { container.repository.dismiss(reminderId, epochDay) }
                        finish()
                    },
                )
            }
        }
    }
}

@Composable
private fun AlarmScreen(
    container: AppContainer,
    reminderId: Long,
    epochDay: Long,
    snoozeMinutes: Int,
    onComplete: () -> Unit,
    onSnooze: () -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = currentLocale()
    val reminder by produceState<Reminder?>(initialValue = null, reminderId) {
        value = container.repository.loadReminder(reminderId)
    }
    val day = if (epochDay >= 0L) LocalDate.ofEpochDay(epochDay) else LocalDate.now()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightNavy, DeepBlue)))
            .padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Notifications,
                contentDescription = null,
                tint = Turquoise,
                modifier = Modifier.size(72.dp),
            )
            Text(
                text = stringResource(R.string.alarm_title),
                style = MaterialTheme.typography.titleMedium,
                color = TurquoiseSoft,
            )
            Text(
                text = reminder?.title.orEmpty(),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            reminder?.let { loaded ->
                Text(
                    text = Fmt.time(loaded.time, locale),
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                )
            }
            Text(
                text = Fmt.dayLong(day, locale),
                style = MaterialTheme.typography.bodyLarge,
                color = TurquoiseSoft,
            )
            reminder?.description?.takeIf { it.isNotBlank() }?.let { description ->
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Button(
                onClick = onComplete,
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Text(stringResource(R.string.action_complete))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onSnooze,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Text(stringResource(R.string.alarm_snooze, snoozeMinutes))
                }
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Text(stringResource(R.string.alarm_dismiss))
                }
            }
        }
    }
}
