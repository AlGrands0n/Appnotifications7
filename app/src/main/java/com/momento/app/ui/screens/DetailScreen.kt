@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.domain.ItemState
import com.momento.app.domain.Recurrence
import com.momento.app.domain.RepeatType
import com.momento.app.domain.ReminderItem
import com.momento.app.domain.ReminderStatus
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.CountdownText
import com.momento.app.ui.components.EmptyState
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.PriorityBadge
import com.momento.app.ui.components.categoryName
import com.momento.app.ui.components.currentLocale
import com.momento.app.ui.components.stateLabelRes
import com.momento.app.ui.format.Fmt
import com.momento.app.ui.components.categoryKeyRes
import com.momento.app.ui.components.SectionTitle
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first

@Composable
fun DetailScreen(
    vm: MomentoViewModel,
    reminderId: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
) {
    val snapshot by vm.snapshot.collectAsState()
    val categories by vm.categories.collectAsState()
    val locale = currentLocale()
    val item = snapshot.items.firstOrNull { it.reminder.id == reminderId }
    var confirmTrash by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            MomentoTopBar(
                title = item?.reminder?.title ?: stringResource(R.string.nav_reminder),
                navIcon = Icons.AutoMirrored.Filled.ArrowBack,
                navDescription = stringResource(R.string.action_back),
                onNav = onBack,
                actions = {
                    if (item != null && item.reminder.status != ReminderStatus.DELETED) {
                        IconButton(onClick = { vm.toggleFavorite(reminderId) }) {
                            Icon(
                                imageVector = if (item.reminder.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                contentDescription = stringResource(R.string.favorite_label),
                            )
                        }
                        IconButton(onClick = { onEdit(reminderId) }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        if (item == null) {
            EmptyState(
                icon = Icons.Filled.Notifications,
                title = stringResource(R.string.detail_not_found),
                body = stringResource(R.string.detail_not_found_body),
                modifier = Modifier.padding(innerPadding),
            )
            return@Scaffold
        }

        val reminder = item.reminder
        val active = item.active
        val category = categories.firstOrNull { it.id == reminder.categoryId }
        val scrollState = rememberScrollState()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(reminder.colorArgb)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = reminder.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = category?.let { categoryName(it) }.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    PriorityBadge(reminder.priority)
                }
            }

            // Facts
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FactRow(
                        label = stringResource(R.string.detail_when),
                        value = whenText(item, locale),
                    )
                    FactRow(label = stringResource(R.string.detail_repeat), value = repeatLabel(reminder.recurrence))
                    FactRow(label = stringResource(R.string.detail_alerts), value = alertsText(reminder.alertOffsetsMinutes))
                    FactRow(label = stringResource(R.string.detail_status), value = statusText(item))
                    item.active
                        ?.takeIf { item.state == ItemState.PENDING }
                        ?.let { occurrence ->
                            CountdownFactRow(
                                label = stringResource(R.string.detail_time_left),
                                target = occurrence.instant,
                            )
                        }
                    if (item.completedDays.isNotEmpty()) {
                        FactRow(
                            label = stringResource(R.string.detail_completed_count),
                            value = item.completedDays.size.toString(),
                        )
                    }
                    if (reminder.description.isNotBlank()) {
                        SectionTitle(stringResource(R.string.detail_description))
                        Text(reminder.description, style = MaterialTheme.typography.bodyMedium)
                    }
                    if (reminder.notes.isNotBlank()) {
                        SectionTitle(stringResource(R.string.detail_notes))
                        Text(reminder.notes, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // Actions
            when (reminder.status) {
                ReminderStatus.DELETED -> {
                    Button(onClick = { vm.setStatus(reminderId, ReminderStatus.ACTIVE) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Restore, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_restore))
                    }
                }
                ReminderStatus.ARCHIVED -> {
                    OutlinedButton(onClick = { vm.setStatus(reminderId, ReminderStatus.ACTIVE) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.action_restore))
                    }
                }
                ReminderStatus.ACTIVE -> {
                    if (active != null && (item.state == ItemState.PENDING || item.state == ItemState.OVERDUE)) {
                        Button(
                            onClick = { vm.complete(reminderId, active.epochDay) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.action_complete))
                        }
                        OutlinedButton(
                            onClick = { vm.snooze(reminderId, active.epochDay) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.action_snooze_default, vm.settings.value.snoozeMinutes))
                        }
                        if (reminder.recurrence.isRepeating) {
                            TextButton(
                                onClick = { vm.skipOccurrence(reminderId, active.epochDay) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.action_skip_occurrence))
                            }
                        }
                    }
                    if (item.completedDays.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { vm.undoCompletion(reminderId, item.completedDays.max()) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.action_undo))
                        }
                    }
                    OutlinedButton(
                        onClick = { vm.setPaused(reminderId, !reminder.isPaused) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(
                                if (reminder.isPaused) R.string.action_resume else R.string.action_pause,
                            ),
                        )
                    }
                    OutlinedButton(
                        onClick = { vm.setStatus(reminderId, ReminderStatus.ARCHIVED) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Filled.Archive, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_archive))
                    }
                    TextButton(onClick = { confirmTrash = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_move_to_trash), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmTrash) {
        AlertDialog(
            onDismissRequest = { confirmTrash = false },
            title = { Text(stringResource(R.string.confirm_trash_title)) },
            text = { Text(stringResource(R.string.confirm_trash_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmTrash = false
                    vm.setStatus(reminderId, ReminderStatus.DELETED)
                    onBack()
                }) {
                    Text(stringResource(R.string.action_move_to_trash))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmTrash = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun FactRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(text = value, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun CountdownFactRow(label: String, target: Instant) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CountdownText(
            target = target,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun whenText(item: ReminderItem, locale: java.util.Locale): String {
    val active = item.active
    return if (active != null) {
        Fmt.occurrence(active, locale)
    } else {
        Fmt.dayShort(item.reminder.startDate, locale) + " · " +
            Fmt.time(item.reminder.time, locale)
    }
}

@Composable
private fun statusText(item: ReminderItem): String {
    val reminderStatus = when (item.reminder.status) {
        ReminderStatus.ACTIVE -> null
        ReminderStatus.ARCHIVED -> R.string.nav_archive
        ReminderStatus.DELETED -> R.string.nav_trash
    }
    if (reminderStatus != null) return stringResource(reminderStatus)
    val res = stateLabelRes(item.state) ?: R.string.state_done
    return stringResource(res)
}

@Composable
fun repeatLabel(recurrence: Recurrence): String = when (recurrence.type) {
    RepeatType.NONE -> stringResource(R.string.repeat_none)
    RepeatType.DAILY -> stringResource(R.string.repeat_daily)
    RepeatType.WEEKDAYS -> stringResource(R.string.repeat_weekdays)
    RepeatType.WEEKENDS -> stringResource(R.string.repeat_weekends)
    RepeatType.WEEKLY -> stringResource(R.string.repeat_weekly)
    RepeatType.SELECTED_WEEKDAYS -> stringResource(R.string.repeat_selected_days)
    RepeatType.BIWEEKLY -> stringResource(R.string.repeat_biweekly)
    RepeatType.MONTHLY -> stringResource(R.string.repeat_monthly)
    RepeatType.YEARLY -> stringResource(R.string.repeat_yearly)
    RepeatType.EVERY_N_DAYS -> stringResource(R.string.repeat_every_days, recurrence.interval)
    RepeatType.EVERY_N_WEEKS -> stringResource(R.string.repeat_every_weeks, recurrence.interval)
    RepeatType.EVERY_N_MONTHS -> stringResource(R.string.repeat_every_months, recurrence.interval)
}

@Composable
fun alertsText(offsets: List<Int>): String {
    if (offsets.isEmpty()) return stringResource(R.string.alert_none)
    // map is inline, so stringResource (a @Composable call) is allowed inside it; joinToString's lambda is not.
    return offsets.sorted().map { minutes ->
        if (minutes == 0) {
            stringResource(R.string.alert_at_time)
        } else {
            stringResource(R.string.alert_before_minutes, minutes)
        }
    }.joinToString(" · ")
}
