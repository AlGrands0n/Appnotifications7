@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.item
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.alarm.Permissions
import com.momento.app.settings.AppLanguage
import com.momento.app.settings.ThemeMode
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.SectionTitle
import com.momento.app.ui.components.rememberPermissionSnapshot
import android.widget.Toast
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SNOOZE_CHOICES = listOf(5, 10, 15, 30)

@Composable
fun SettingsScreen(vm: MomentoViewModel, onMenu: () -> Unit) {
    val prefs by vm.settings.collectAsState()
    val permissions = rememberPermissionSnapshot()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/calendar"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = runCatching {
                    val text = vm.exportIcs()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)
                            ?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                            ?: error("No output stream for the chosen file")
                    }
                }.isSuccess
                Toast.makeText(
                    context,
                    if (ok) R.string.export_done else R.string.export_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val themeLabels = mapOf(
        ThemeMode.SYSTEM to stringResource(R.string.theme_system),
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark),
    )
    val languageLabels = mapOf(
        AppLanguage.ARABIC to stringResource(R.string.language_arabic),
        AppLanguage.ENGLISH to stringResource(R.string.language_english),
    )

    // The permission snapshot refreshes on resume, so the result of this request needs no handling here.
    val requestNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    Scaffold(
        topBar = {
            MomentoTopBar(
                title = stringResource(R.string.nav_settings),
                navIcon = Icons.Filled.Menu,
                navDescription = stringResource(R.string.action_menu),
                onNav = onMenu,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SectionTitle(stringResource(R.string.settings_appearance)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyLarge)
                    ChoiceRow(
                        options = ThemeMode.values().toList(),
                        selected = prefs.theme,
                        labelOf = { themeLabels[it].orEmpty() },
                        onSelect = { mode -> vm.updateSettings { it.copy(theme = mode) } },
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_language)) }
            item {
                ChoiceRow(
                    options = AppLanguage.values().toList(),
                    selected = prefs.language,
                    labelOf = { languageLabels[it].orEmpty() },
                    onSelect = { language ->
                        if (language != prefs.language) {
                            vm.updateSettings { it.copy(language = language) }
                            // The locale is applied in attachBaseContext, so the activity must be recreated.
                            (context as? Activity)?.recreate()
                        }
                    },
                )
            }

            item { SectionTitle(stringResource(R.string.settings_alarms)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_snooze), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SNOOZE_CHOICES.forEach { minutes ->
                            FilterChip(
                                selected = prefs.snoozeMinutes == minutes,
                                onClick = { vm.updateSettings { it.copy(snoozeMinutes = minutes) } },
                                label = { Text(stringResource(R.string.settings_minutes, minutes)) },
                            )
                        }
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.settings_data)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { exportLauncher.launch("momento-calendar.ics") }) {
                        Text(stringResource(R.string.settings_export_ics))
                    }
                    Text(
                        text = stringResource(R.string.settings_export_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_permissions)) }
            item {
                PermissionRow(
                    title = stringResource(R.string.perm_notifications),
                    granted = permissions.notifications,
                    actionLabel = stringResource(R.string.action_fix),
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            context.startActivity(Permissions.appDetailsIntent(context))
                        }
                    },
                )
            }
            item {
                PermissionRow(
                    title = stringResource(R.string.perm_exact_alarms),
                    granted = permissions.exactAlarms,
                    actionLabel = stringResource(R.string.action_fix),
                    onAction = { context.startActivity(Permissions.exactAlarmSettingsIntent(context)) },
                )
            }
            item {
                PermissionRow(
                    title = stringResource(R.string.perm_battery),
                    granted = permissions.battery,
                    actionLabel = stringResource(R.string.action_fix),
                    onAction = { context.startActivity(Permissions.batterySettingsIntent()) },
                )
            }
            item {
                PermissionRow(
                    title = stringResource(R.string.perm_fullscreen),
                    granted = permissions.fullScreen,
                    actionLabel = stringResource(R.string.action_fix),
                    onAction = { context.startActivity(Permissions.appDetailsIntent(context)) },
                )
            }
            item {
                Text(
                    text = stringResource(R.string.settings_oem_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun <T> ChoiceRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(labelOf(option)) },
            )
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.Warning,
            contentDescription = null,
            tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(if (granted) R.string.perm_granted else R.string.perm_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!granted) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
