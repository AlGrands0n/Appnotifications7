@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.data.AudioFiles
import com.momento.app.domain.AudioAsset
import com.momento.app.domain.Category
import com.momento.app.domain.MAX_ALERTS
import com.momento.app.domain.Palette
import com.momento.app.domain.Priority
import com.momento.app.domain.Recurrence
import com.momento.app.domain.RepeatType
import com.momento.app.domain.Reminder
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.ColorPicker
import com.momento.app.ui.components.EmptyState
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.categoryName
import com.momento.app.ui.components.currentLocale
import com.momento.app.ui.components.priorityLabelRes
import com.momento.app.ui.components.rememberPhoneSoundPicker
import com.momento.app.ui.format.Fmt
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

private val ALERT_CHOICES = listOf(0, 5, 10, 15, 30, 60)
private val EVERY_N_TYPES = setOf(RepeatType.EVERY_N_DAYS, RepeatType.EVERY_N_WEEKS, RepeatType.EVERY_N_MONTHS)

@Composable
fun EditorScreen(
    vm: MomentoViewModel,
    reminderId: Long,
    dayEpoch: Long,
    onBack: () -> Unit,
) {
    val categories by vm.categories.collectAsState()
    val audioAssets by vm.audio.collectAsState()
    var loaded by remember(reminderId) { mutableStateOf<Reminder?>(null) }
    var notFound by remember(reminderId) { mutableStateOf(false) }

    LaunchedEffect(reminderId) {
        if (reminderId == 0L) {
            loaded = newReminderDraft(dayEpoch)
        } else {
            val found = vm.loadReminder(reminderId)
            if (found == null) notFound = true else loaded = found
        }
    }

    val draft = loaded
    Scaffold(
        topBar = {
            MomentoTopBar(
                title = stringResource(if (reminderId == 0L) R.string.editor_new_title else R.string.editor_edit_title),
                navIcon = Icons.AutoMirrored.Filled.ArrowBack,
                navDescription = stringResource(R.string.action_back),
                onNav = onBack,
            )
        },
    ) { innerPadding ->
        when {
            notFound -> EmptyState(
                icon = Icons.Filled.Notifications,
                title = stringResource(R.string.detail_not_found),
                body = stringResource(R.string.detail_not_found_body),
                modifier = Modifier.padding(innerPadding),
            )
            draft == null || categories.isEmpty() -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            else -> EditorForm(
                initial = draft,
                categories = categories,
                audios = audioAssets,
                importSound = { asset -> vm.importAudio(asset) },
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                onSave = { reminder -> vm.saveReminder(reminder, onBack) },
            )
        }
    }
}

/** A new reminder, starting one hour from now (or at the start of the chosen day). */
private fun newReminderDraft(dayEpoch: Long): Reminder {
    val day = if (dayEpoch >= 0L) LocalDate.ofEpochDay(dayEpoch) else LocalDate.now()
    val time = LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0)
    return Reminder(
        title = "",
        categoryId = 0L,
        colorArgb = Palette.colors[0],
        startDate = day,
        time = time,
    )
}

@Composable
private fun EditorForm(
    initial: Reminder,
    categories: List<Category>,
    audios: List<AudioAsset>,
    importSound: suspend (AudioAsset) -> Long,
    modifier: Modifier,
    onSave: (Reminder) -> Unit,
) {
    val locale = currentLocale()
    val context = LocalContext.current
    val is24Hour = DateFormat.is24HourFormat(context)

    var title by remember { mutableStateOf(initial.title) }
    var description by remember { mutableStateOf(initial.description) }
    var notes by remember { mutableStateOf(initial.notes) }
    var categoryId by remember {
        mutableStateOf(
            if (initial.categoryId != 0L) {
                initial.categoryId
            } else {
                categories.firstOrNull { it.nameKey == "personal" }?.id ?: categories.first().id
            },
        )
    }
    var colorArgb by remember { mutableStateOf(initial.colorArgb) }
    var priority by remember { mutableStateOf(initial.priority) }
    var favorite by remember { mutableStateOf(initial.isFavorite) }
    var allDay by remember { mutableStateOf(initial.isAllDay) }
    var date by remember { mutableStateOf(initial.startDate) }
    var time by remember { mutableStateOf(initial.time) }
    var repeatType by remember { mutableStateOf(initial.recurrence.type) }
    var interval by remember { mutableStateOf(initial.recurrence.interval.toString()) }
    var weekdays by remember { mutableStateOf(initial.recurrence.weekdays) }
    var untilDate by remember { mutableStateOf(initial.recurrence.untilDate) }
    var offsets by remember { mutableStateOf(initial.alertOffsetsMinutes.toSet()) }
    // Null means the default alarm sound. A chosen audio asset is played by the alarm screen.
    var audioId by remember { mutableStateOf(initial.audioId) }

    // The sound is picked from the phone for this reminder. The file is kept in the app's sound table.
    val importScope = rememberCoroutineScope()
    suspend fun attachPhoneSound(uri: Uri) {
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        val asset = runCatching { withContext(Dispatchers.IO) { AudioFiles.describe(context, uri) } }.getOrNull()
        if (asset == null) {
            Toast.makeText(context, context.getString(R.string.audio_unsupported), Toast.LENGTH_LONG).show()
            return
        }
        // The same file picked again reuses its entry instead of adding a duplicate.
        audioId = audios.firstOrNull { it.uri == asset.uri }?.id ?: importSound(asset)
    }
    val pickSound = rememberPhoneSoundPicker(
        onPicked = { uri -> importScope.launch { attachPhoneSound(uri) } },
        onFailed = { reason ->
            Toast.makeText(context, context.getString(R.string.audio_picker_failed, reason), Toast.LENGTH_LONG).show()
        },
    )

    var showTitleError by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showUntilPicker by remember { mutableStateOf(false) }
    var repeatMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = {
                title = it
                showTitleError = false
            },
            label = { Text(stringResource(R.string.editor_title_label)) },
            singleLine = true,
            isError = showTitleError,
            supportingText = {
                if (showTitleError) Text(stringResource(R.string.editor_title_required))
            },
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text(stringResource(R.string.editor_description_label)) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it },
            label = { Text(stringResource(R.string.editor_notes_label)) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )

        SectionLabel(stringResource(R.string.editor_category_label))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { category ->
                FilterChip(
                    selected = categoryId == category.id,
                    onClick = { categoryId = category.id },
                    label = { Text(categoryName(category)) },
                )
            }
        }

        SectionLabel(stringResource(R.string.editor_color_label))
        ColorPicker(selected = colorArgb, onSelect = { colorArgb = it })

        SectionLabel(stringResource(R.string.editor_priority_label))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Priority.values().forEach { option ->
                FilterChip(
                    selected = priority == option,
                    onClick = { priority = option },
                    label = { Text(stringResource(priorityLabelRes(option))) },
                )
            }
        }

        SwitchRow(stringResource(R.string.editor_favorite), favorite) { favorite = it }
        SwitchRow(stringResource(R.string.editor_all_day), allDay) { allDay = it }

        SectionLabel(stringResource(R.string.editor_schedule_label))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
                Text(Fmt.dayLong(date, locale))
            }
            if (!allDay) {
                OutlinedButton(onClick = { showTimePicker = true }, modifier = Modifier.weight(1f)) {
                    Text(Fmt.time(time, locale))
                }
            }
        }

        SectionLabel(stringResource(R.string.editor_repeat_label))
        Box {
            OutlinedButton(onClick = { repeatMenuOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text(repeatLabel(Recurrence(type = repeatType, interval = interval.toIntOrNull() ?: 1)))
            }
            DropdownMenu(expanded = repeatMenuOpen, onDismissRequest = { repeatMenuOpen = false }) {
                RepeatType.values().forEach { option ->
                    DropdownMenuItem(
                        text = { Text(repeatLabel(Recurrence(type = option, interval = interval.toIntOrNull() ?: 1))) },
                        onClick = {
                            repeatType = option
                            repeatMenuOpen = false
                        },
                    )
                }
            }
        }

        if (repeatType in EVERY_N_TYPES) {
            OutlinedTextField(
                value = interval,
                onValueChange = { value ->
                    if (value.length <= 3 && value.all { it.isDigit() }) interval = value
                },
                label = { Text(stringResource(R.string.editor_interval_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (repeatType == RepeatType.SELECTED_WEEKDAYS) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DayOfWeek.values().forEach { day ->
                    FilterChip(
                        selected = day in weekdays,
                        onClick = {
                            weekdays = if (day in weekdays) weekdays - day else weekdays + day
                        },
                        label = {
                            Text(day.getDisplayName(java.time.format.TextStyle.SHORT, locale))
                        },
                    )
                }
            }
        }

        if (repeatType != RepeatType.NONE) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(onClick = { showUntilPicker = true }, modifier = Modifier.weight(1f)) {
                    val until = untilDate
                    Text(
                        if (until == null) {
                            stringResource(R.string.editor_no_end_date)
                        } else {
                            stringResource(R.string.editor_until, Fmt.dayLong(until, locale))
                        },
                    )
                }
                if (untilDate != null) {
                    TextButton(onClick = { untilDate = null }) {
                        Text(stringResource(R.string.action_clear))
                    }
                }
            }
        }

        SectionLabel(stringResource(R.string.editor_alerts_label))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ALERT_CHOICES.forEach { minutes ->
                val selected = minutes in offsets
                FilterChip(
                    selected = selected,
                    onClick = {
                        offsets = when {
                            selected -> offsets - minutes
                            offsets.size < MAX_ALERTS -> offsets + minutes
                            else -> offsets
                        }
                    },
                    label = {
                        Text(
                            if (minutes == 0) {
                                stringResource(R.string.alert_at_time)
                            } else {
                                stringResource(R.string.alert_before_minutes, minutes)
                            },
                        )
                    },
                )
            }
        }

        SectionLabel(stringResource(R.string.editor_sound_label))
        val selectedName = audios.firstOrNull { it.id == audioId }?.displayName
        OutlinedButton(onClick = pickSound, modifier = Modifier.fillMaxWidth()) {
            Text(selectedName ?: stringResource(R.string.editor_sound_pick))
        }
        if (audioId != null) {
            TextButton(onClick = { audioId = null }) {
                Text(stringResource(R.string.editor_sound_clear))
            }
        }

        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (title.isBlank()) {
                    showTitleError = true
                } else {
                    onSave(
                        Reminder(
                            id = initial.id,
                            title = title.trim(),
                            description = description.trim(),
                            notes = notes.trim(),
                            categoryId = categoryId,
                            colorArgb = colorArgb,
                            priority = priority,
                            isFavorite = favorite,
                            isAllDay = allDay,
                            startDate = date,
                            time = if (allDay) LocalTime.of(9, 0) else time,
                            recurrence = Recurrence(
                                type = repeatType,
                                interval = interval.toIntOrNull()?.coerceIn(1, 365) ?: 1,
                                weekdays = if (repeatType == RepeatType.SELECTED_WEEKDAYS) weekdays else emptySet(),
                                untilDate = if (repeatType == RepeatType.NONE) null else untilDate,
                                count = null,
                            ),
                            alertOffsetsMinutes = offsets.sorted(),
                            audioId = audioId,
                            isPaused = initial.isPaused,
                            status = initial.status,
                            createdAt = initial.createdAt,
                            updatedAt = initial.updatedAt,
                        ),
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.action_save))
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateToMillis(date))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { date = millisToDate(it) }
                    showDatePicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showUntilPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateToMillis(untilDate ?: date))
        DatePickerDialog(
            onDismissRequest = { showUntilPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { untilDate = millisToDate(it) }
                    showUntilPicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showUntilPicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = time.hour,
            initialMinute = time.minute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    time = LocalTime.of(timeState.hour, timeState.minute)
                    showTimePicker = false
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.action_cancel)) }
            },
            text = { TimePicker(state = timeState) },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun dateToMillis(day: LocalDate): Long =
    day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun millisToDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
