@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import android.Manifest
import android.app.Activity
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.alarm.Permissions
import com.momento.app.data.BackupFiles
import com.momento.app.domain.BackupData
import com.momento.app.domain.BackupParseResult
import com.momento.app.domain.DashboardSection
import com.momento.app.settings.AppLanguage
import com.momento.app.settings.FADE_IN_CHOICES
import com.momento.app.settings.FontSize
import com.momento.app.settings.ThemeMode
import com.momento.app.settings.TimeFormat
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.ClockPickerDialog
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.PinRemoveDialog
import com.momento.app.ui.components.PinSetupDialog
import com.momento.app.ui.components.SectionTitle
import com.momento.app.ui.components.currentLocale
import com.momento.app.ui.components.rememberPermissionSnapshot
import com.momento.app.ui.components.uses24Hour
import com.momento.app.ui.format.Fmt
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SNOOZE_CHOICES = listOf(5, 10, 15, 30)

/** Types offered when picking a backup. Some file managers label JSON as generic bytes. */
private val BACKUP_MIME_TYPES = arrayOf("application/json", "text/plain", "application/octet-stream")

private enum class BackupAction { RESTORE, IMPORT }

/** A validated backup that is waiting for the user to confirm it. */
private data class PendingBackup(val action: BackupAction, val data: BackupData)

private enum class PinDialog { SET, CHANGE, REMOVE }

@Composable
fun SettingsScreen(
    vm: MomentoViewModel,
    onMenu: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val prefs by vm.settings.collectAsState()
    val permissions = rememberPermissionSnapshot()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val locale = currentLocale()
    val biometricAvailable = remember {
        BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    var backupAction by remember { mutableStateOf(BackupAction.RESTORE) }
    var pending by remember { mutableStateOf<PendingBackup?>(null) }
    var invalidProblems by remember { mutableStateOf<List<String>?>(null) }
    var pinDialog by remember { mutableStateOf<PinDialog?>(null) }
    var pickingSummaryTime by remember { mutableStateOf(false) }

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

    val backupSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = runCatching {
                    val text = vm.createBackupText()
                    withContext(Dispatchers.IO) { BackupFiles.write(context, uri, text) }
                }.isSuccess
                Toast.makeText(
                    context,
                    if (ok) R.string.backup_created else R.string.backup_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    val backupOpenLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val action = backupAction
            scope.launch {
                val text = runCatching {
                    withContext(Dispatchers.IO) { BackupFiles.read(context, uri) }
                }.getOrNull()
                if (text == null) {
                    Toast.makeText(context, R.string.backup_read_failed, Toast.LENGTH_SHORT).show()
                } else {
                    // Validation only; nothing changes until the user confirms the dialog below.
                    when (val parsed = vm.parseBackup(text)) {
                        is BackupParseResult.Valid -> {
                            pending = PendingBackup(action, parsed.data)
                        }
                        is BackupParseResult.Invalid -> {
                            invalidProblems = parsed.problems
                        }
                    }
                }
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
    val timeLabels = mapOf(
        TimeFormat.SYSTEM to stringResource(R.string.time_system),
        TimeFormat.H12 to stringResource(R.string.time_12h),
        TimeFormat.H24 to stringResource(R.string.time_24h),
    )
    val fontLabels = mapOf(
        FontSize.SMALL to stringResource(R.string.font_small),
        FontSize.NORMAL to stringResource(R.string.font_normal),
        FontSize.LARGE to stringResource(R.string.font_large),
        FontSize.XLARGE to stringResource(R.string.font_xlarge),
    )
    val fadeOffLabel = stringResource(R.string.settings_fade_off)

    // The permission snapshot refreshes on resume, so the result of this request needs no handling here.
    val requestNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    pending?.let { request ->
        val isRestore = request.action == BackupAction.RESTORE
        val data = request.data
        AlertDialog(
            onDismissRequest = { pending = null },
            title = {
                Text(stringResource(if (isRestore) R.string.backup_restore_title else R.string.backup_import_title))
            },
            text = {
                Text(
                    if (isRestore) {
                        stringResource(
                            R.string.backup_restore_body,
                            data.reminders.size,
                            data.categories.size,
                            data.completions.size,
                            data.exclusions.size,
                        )
                    } else {
                        stringResource(R.string.backup_import_body, data.reminders.size, data.categories.size)
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pending = null
                        scope.launch {
                            val message = runCatching {
                                if (isRestore) {
                                    vm.restoreBackup(data)
                                    context.getString(R.string.backup_restored)
                                } else {
                                    val summary = vm.importBackup(data)
                                    context.getString(R.string.backup_imported, summary.reminders)
                                }
                            }.getOrElse { context.getString(R.string.backup_failed) }
                            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                        }
                    },
                ) {
                    Text(
                        stringResource(
                            if (isRestore) R.string.backup_confirm_restore else R.string.backup_confirm_import,
                        ),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    invalidProblems?.let { problems ->
        AlertDialog(
            onDismissRequest = { invalidProblems = null },
            title = { Text(stringResource(R.string.backup_invalid_title)) },
            text = {
                Text(stringResource(R.string.backup_invalid_body) + "\n\n" + problems.joinToString("\n"))
            },
            confirmButton = {
                TextButton(onClick = { invalidProblems = null }) { Text(stringResource(R.string.action_ok)) }
            },
        )
    }

    pinDialog?.let { which ->
        when (which) {
            PinDialog.SET, PinDialog.CHANGE -> PinSetupDialog(
                vm = vm,
                changing = which == PinDialog.CHANGE,
                onDone = { pinDialog = null },
                onDismiss = { pinDialog = null },
            )
            PinDialog.REMOVE -> PinRemoveDialog(
                vm = vm,
                onDone = {
                    pinDialog = null
                    // Biometric unlock needs a PIN, so it is switched off together with the PIN.
                    vm.updateSettings { it.copy(biometricUnlock = false) }
                },
                onDismiss = { pinDialog = null },
            )
        }
    }

    if (pickingSummaryTime) {
        val minutes = prefs.dailySummaryMinutes
        ClockPickerDialog(
            initial = LocalTime.of(minutes / 60, minutes % 60),
            is24Hour = uses24Hour(context),
            onConfirm = { time ->
                pickingSummaryTime = false
                vm.updateSettings { it.copy(dailySummaryMinutes = time.hour * 60 + time.minute) }
            },
            onDismiss = { pickingSummaryTime = false },
        )
    }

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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_time_format), style = MaterialTheme.typography.bodyLarge)
                    ChoiceRow(
                        options = TimeFormat.values().toList(),
                        selected = prefs.timeFormat,
                        labelOf = { timeLabels[it].orEmpty() },
                        onSelect = { format ->
                            if (format != prefs.timeFormat) {
                                vm.updateSettings { it.copy(timeFormat = format) }
                                (context as? Activity)?.recreate()
                            }
                        },
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_font_size), style = MaterialTheme.typography.bodyLarge)
                    ChoiceRow(
                        options = FontSize.values().toList(),
                        selected = prefs.fontSize,
                        labelOf = { fontLabels[it].orEmpty() },
                        onSelect = { size ->
                            if (size != prefs.fontSize) {
                                vm.updateSettings { it.copy(fontSize = size) }
                                (context as? Activity)?.recreate()
                            }
                        },
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_calendar)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_first_day), style = MaterialTheme.typography.bodyLarge)
                    ChoiceRow(
                        options = DayOfWeek.values().toList(),
                        selected = prefs.firstDayOfWeek,
                        labelOf = { day -> day.getDisplayName(TextStyle.SHORT, locale) },
                        onSelect = { day -> vm.updateSettings { it.copy(firstDayOfWeek = day) } },
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_dashboard)) }
            item {
                Text(
                    text = stringResource(R.string.settings_dashboard_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item {
                Column {
                    val layout = prefs.dashboard
                    layout.order.forEachIndexed { index, section ->
                        DashboardSectionRow(
                            label = sectionLabel(section),
                            shown = section !in layout.hidden,
                            canMoveUp = index > 0,
                            canMoveDown = index < layout.order.lastIndex,
                            onToggle = { vm.updateSettings { it.copy(dashboard = it.dashboard.toggle(section)) } },
                            onMoveUp = { vm.updateSettings { it.copy(dashboard = it.dashboard.move(section, -1)) } },
                            onMoveDown = { vm.updateSettings { it.copy(dashboard = it.dashboard.move(section, 1)) } },
                        )
                    }
                }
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
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.settings_volume),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.settings_percent, prefs.alarmVolumePercent),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Slider(
                        value = prefs.alarmVolumePercent.toFloat(),
                        onValueChange = { value ->
                            vm.updateSettings { it.copy(alarmVolumePercent = value.roundToInt()) }
                        },
                        valueRange = 10f..100f,
                        steps = 8,
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.settings_audio_loop),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = prefs.audioLoop,
                        onCheckedChange = { on -> vm.updateSettings { it.copy(audioLoop = on) } },
                    )
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.settings_fade_in), style = MaterialTheme.typography.bodyLarge)
                    ChoiceRow(
                        options = FADE_IN_CHOICES,
                        selected = prefs.fadeInSeconds,
                        labelOf = { seconds ->
                            if (seconds == 0) fadeOffLabel else context.getString(R.string.settings_seconds, seconds)
                        },
                        onSelect = { seconds -> vm.updateSettings { it.copy(fadeInSeconds = seconds) } },
                    )
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_summary), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = stringResource(R.string.settings_summary_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.dailySummaryEnabled,
                        onCheckedChange = { on -> vm.updateSettings { it.copy(dailySummaryEnabled = on) } },
                    )
                }
            }
            if (prefs.dailySummaryEnabled) {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.settings_summary_time),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { pickingSummaryTime = true }) {
                            val minutes = prefs.dailySummaryMinutes
                            Text(Fmt.time(LocalTime.of(minutes / 60, minutes % 60), locale))
                        }
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.settings_security)) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (prefs.isPinSet) {
                        OutlinedButton(onClick = { pinDialog = PinDialog.CHANGE }) {
                            Text(stringResource(R.string.pin_change_title))
                        }
                        OutlinedButton(onClick = { pinDialog = PinDialog.REMOVE }) {
                            Text(stringResource(R.string.pin_remove_action))
                        }
                        if (biometricAvailable) {
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.settings_biometric),
                                    style = MaterialTheme.typography.bodyLarge,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = prefs.biometricUnlock,
                                    onCheckedChange = { on -> vm.updateSettings { it.copy(biometricUnlock = on) } },
                                )
                            }
                        }
                    } else {
                        OutlinedButton(onClick = { pinDialog = PinDialog.SET }) {
                            Text(stringResource(R.string.pin_set_title))
                        }
                    }
                    Text(
                        text = stringResource(R.string.settings_pin_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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
                    OutlinedButton(onClick = { backupSaveLauncher.launch("momento-backup-${LocalDate.now()}.json") }) {
                        Text(stringResource(R.string.settings_backup_create))
                    }
                    OutlinedButton(
                        onClick = {
                            backupAction = BackupAction.RESTORE
                            backupOpenLauncher.launch(BACKUP_MIME_TYPES)
                        },
                    ) {
                        Text(stringResource(R.string.settings_backup_restore))
                    }
                    OutlinedButton(
                        onClick = {
                            backupAction = BackupAction.IMPORT
                            backupOpenLauncher.launch(BACKUP_MIME_TYPES)
                        },
                    ) {
                        Text(stringResource(R.string.settings_backup_import))
                    }
                    Text(
                        text = stringResource(R.string.settings_backup_note),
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
                            runCatching { requestNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) }.onFailure { Permissions.openSettings(context, Permissions.appDetailsIntent(context)) }
                        } else {
                            Permissions.openSettings(context, Permissions.appDetailsIntent(context))
                        }
                    },
                )
            }
            item {
                PermissionRow(
                    title = stringResource(R.string.perm_exact_alarms),
                    granted = permissions.exactAlarms,
                    actionLabel = stringResource(R.string.action_fix),
                    onAction = { Permissions.openSettings(context, Permissions.exactAlarmSettingsIntent(context)) },
                )
            }
            item {
                PermissionRow(
                    title = stringResource(R.string.perm_battery),
                    granted = permissions.battery,
                    actionLabel = stringResource(R.string.action_fix),
                    onAction = { Permissions.openSettings(context, Permissions.batterySettingsIntent()) },
                )
            }
            item {
                PermissionRow(
                    title = stringResource(R.string.perm_fullscreen),
                    granted = permissions.fullScreen,
                    actionLabel = stringResource(R.string.action_fix),
                    onAction = { Permissions.openSettings(context, Permissions.fullScreenSettingsIntent(context)) },
                )
            }
            item {
                Text(
                    text = stringResource(R.string.settings_oem_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenAudio) { Text(stringResource(R.string.nav_audio)) }
                    OutlinedButton(onClick = onOpenAbout) { Text(stringResource(R.string.nav_about)) }
                }
            }
        }
    }
}

@Composable
private fun sectionLabel(section: DashboardSection): String = stringResource(
    when (section) {
        DashboardSection.NEXT_UP -> R.string.dashboard_next
        DashboardSection.STATS -> R.string.dash_section_stats
        DashboardSection.WEEK -> R.string.dash_section_week
        DashboardSection.SUMMARY -> R.string.dash_section_summary
        DashboardSection.TODAY -> R.string.dashboard_today
        DashboardSection.OVERDUE -> R.string.dashboard_overdue
        DashboardSection.IMPORTANT -> R.string.dashboard_important
        DashboardSection.RECENT -> R.string.dashboard_recent
    },
)

@Composable
private fun DashboardSectionRow(
    label: String,
    shown: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onMoveUp, enabled = canMoveUp) {
            Icon(Icons.Filled.ArrowUpward, contentDescription = stringResource(R.string.action_move_up))
        }
        IconButton(onClick = onMoveDown, enabled = canMoveDown) {
            Icon(Icons.Filled.ArrowDownward, contentDescription = stringResource(R.string.action_move_down))
        }
        Switch(checked = shown, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun <T> ChoiceRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { option ->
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
