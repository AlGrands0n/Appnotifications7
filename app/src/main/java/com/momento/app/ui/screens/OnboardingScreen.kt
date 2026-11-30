@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.momento.app.R
import com.momento.app.alarm.Permissions
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.PinSetupDialog

/**
 * First-run guide: what the app does, the permissions it needs and why, and an
 * optional PIN. Every step can be skipped; the permissions can also be changed later in Settings.
 */
@Composable
fun OnboardingScreen(
    vm: MomentoViewModel,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var step by rememberSaveable { mutableStateOf(0) }
    var notificationsOk by remember { mutableStateOf(Permissions.notificationsGranted(context)) }
    var exactOk by remember { mutableStateOf(Permissions.exactAlarmsAllowed(context)) }
    var batteryOk by remember { mutableStateOf(Permissions.batteryUnrestricted(context)) }
    var fullScreenOk by remember { mutableStateOf(Permissions.fullScreenAllowed(context)) }
    var pinSet by remember { mutableStateOf(vm.settings.value.isPinSet) }
    var showPinSetup by remember { mutableStateOf(false) }

    // Permission state changes in system settings, so re-read it whenever the screen returns.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsOk = Permissions.notificationsGranted(context)
                exactOk = Permissions.exactAlarmsAllowed(context)
                batteryOk = Permissions.batteryUnrestricted(context)
                fullScreenOk = Permissions.fullScreenAllowed(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val requestNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsOk = Permissions.notificationsGranted(context)
    }

    val lastStep = 4
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Icon(
                imageVector = when (step) {
                    1 -> Icons.Filled.Notifications
                    2 -> Icons.Filled.Alarm
                    3 -> Icons.Filled.Lock
                    4 -> Icons.Filled.CheckCircle
                    else -> Icons.Filled.Notifications
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(84.dp),
            )
            Text(
                text = stringResource(R.string.onboarding_step_count, step + 1, lastStep + 1),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(titleFor(step)),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(bodyFor(step)),
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            when (step) {
                1 -> {
                    StatusLine(notificationsOk)
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                runCatching { requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) }.onFailure { Permissions.openSettings(context, Permissions.appDetailsIntent(context)) }
                            } else {
                                Permissions.openSettings(context, Permissions.appDetailsIntent(context))
                            }
                        },
                        enabled = !notificationsOk,
                    ) { Text(stringResource(R.string.onboarding_allow_notifications)) }
                }
                2 -> {
                    StatusLine(exactOk, stringResource(R.string.onboarding_exact_on), stringResource(R.string.onboarding_exact_off))
                    OutlinedButton(
                        onClick = { Permissions.openSettings(context, Permissions.exactAlarmSettingsIntent(context)) },
                        enabled = !exactOk,
                    ) { Text(stringResource(R.string.onboarding_allow_exact)) }
                    StatusLine(batteryOk, stringResource(R.string.onboarding_battery_on), stringResource(R.string.onboarding_battery_off))
                    OutlinedButton(
                        onClick = { Permissions.openSettings(context, Permissions.batterySettingsIntent()) },
                        enabled = !batteryOk,
                    ) { Text(stringResource(R.string.onboarding_allow_battery)) }
                    StatusLine(fullScreenOk, stringResource(R.string.onboarding_fullscreen_on), stringResource(R.string.onboarding_fullscreen_off))
                    OutlinedButton(
                        onClick = { Permissions.openSettings(context, Permissions.fullScreenSettingsIntent(context)) },
                        enabled = !fullScreenOk,
                    ) { Text(stringResource(R.string.onboarding_allow_fullscreen)) }
                }
                3 -> {
                    StatusLine(pinSet, stringResource(R.string.onboarding_pin_on), stringResource(R.string.onboarding_pin_off))
                    OutlinedButton(onClick = { showPinSetup = true }, enabled = !pinSet) {
                        Text(stringResource(R.string.onboarding_set_pin))
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (step > 0) {
                TextButton(onClick = { step-- }) { Text(stringResource(R.string.action_back)) }
            }
            Spacer(Modifier.weight(1f))
            if (step in 1..3) {
                TextButton(onClick = { step++ }) { Text(stringResource(R.string.onboarding_skip)) }
            }
            Button(onClick = {
                if (step < lastStep) {
                    step++
                } else {
                    vm.updateSettings { it.copy(onboardingDone = true) }
                    onFinished()
                }
            }) {
                Text(stringResource(if (step < lastStep) R.string.action_next else R.string.onboarding_finish))
            }
        }
    }

    if (showPinSetup) {
        PinSetupDialog(
            vm = vm,
            changing = false,
            onDone = {
                showPinSetup = false
                pinSet = true
            },
            onDismiss = { showPinSetup = false },
        )
    }
}

@Composable
private fun StatusLine(
    ok: Boolean,
    onText: String = stringResource(R.string.onboarding_granted),
    offText: String = stringResource(R.string.onboarding_not_granted),
) {
    Text(
        text = if (ok) onText else offText,
        style = MaterialTheme.typography.bodyMedium,
        color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        fontWeight = FontWeight.SemiBold,
    )
}

private fun titleFor(step: Int): Int = when (step) {
    0 -> R.string.onboarding_welcome_title
    1 -> R.string.onboarding_notifications_title
    2 -> R.string.onboarding_alarms_title
    3 -> R.string.onboarding_pin_title
    else -> R.string.onboarding_done_title
}

private fun bodyFor(step: Int): Int = when (step) {
    0 -> R.string.onboarding_welcome_body
    1 -> R.string.onboarding_notifications_body
    2 -> R.string.onboarding_alarms_body
    3 -> R.string.onboarding_pin_body
    else -> R.string.onboarding_done_body
}
