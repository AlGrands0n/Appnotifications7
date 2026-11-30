@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.alarm.Permissions
import com.momento.app.domain.DailySummaries
import com.momento.app.domain.DashboardSection
import com.momento.app.domain.DayEntry
import com.momento.app.domain.Dashboard
import com.momento.app.domain.ItemState
import com.momento.app.domain.ReminderItem
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.EntryRow
import com.momento.app.ui.components.ItemRow
import com.momento.app.ui.components.LiveClock
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.SectionTitle
import com.momento.app.ui.components.currentLocale
import com.momento.app.ui.components.rememberPermissionSnapshot
import com.momento.app.ui.format.Fmt
import com.momento.app.ui.theme.DeepBlue
import com.momento.app.ui.theme.Turquoise
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    vm: MomentoViewModel,
    onMenu: () -> Unit,
    onOpenReminder: (Long) -> Unit,
    onCreate: () -> Unit,
    onCalendar: () -> Unit,
) {
    val snapshot by vm.snapshot.collectAsState()
    val dashboard by vm.dashboard.collectAsState()
    val settings by vm.settings.collectAsState()
    val locale = currentLocale()
    val context = LocalContext.current
    val permissions = rememberPermissionSnapshot()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val undoLabel = stringResource(R.string.action_undo)
    val completedMessage = stringResource(R.string.snackbar_completed)
    val today = LocalDate.now()
    val summary = remember(snapshot) {
        DailySummaries.forDay(snapshot.items, today, snapshot.now, ZoneId.systemDefault())
    }

    fun completeEntry(entry: DayEntry) {
        val id = entry.reminder.id
        val day = entry.occurrence.epochDay
        if (entry.done) {
            vm.undoCompletion(id, day)
            return
        }
        vm.complete(id, day)
        scope.launch {
            val result = snackbar.showSnackbar(
                message = completedMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) vm.undoCompletion(id, day)
        }
    }

    fun completeItem(item: ReminderItem) {
        val active = item.active ?: return
        completeEntry(DayEntry(item.reminder, active, done = false))
    }

    Scaffold(
        topBar = {
            MomentoTopBar(
                title = stringResource(R.string.nav_dashboard),
                navIcon = Icons.Filled.Menu,
                navDescription = stringResource(R.string.action_menu),
                onNav = onMenu,
                actions = {
                    IconButton(onClick = onCalendar) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = stringResource(R.string.nav_calendar))
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreate,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_quick_add)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                HeaderCard(
                    locale = locale,
                    today = today,
                    completionPercent = dashboard.completionPercent,
                    pendingCount = dashboard.pendingCount,
                )
            }

            if (!permissions.essentialsGranted) {
                item(key = "permissions") {
                    PermissionBanner(onFix = {
                        Permissions.openSettings(context, Permissions.exactAlarmSettingsIntent(context).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    })
                }
            }

            // Sections appear in the order and visibility chosen in Settings.
            settings.dashboard.visible().forEach { section ->
                when (section) {
                    DashboardSection.NEXT_UP -> item(key = "next") {
                        NextUpCard(
                            item = dashboard.nextUp,
                            now = snapshot.now,
                            locale = locale,
                            onOpen = onOpenReminder,
                        )
                    }

                    DashboardSection.STATS -> item(key = "stats") {
                        StatsRow(
                            todayTotal = dashboard.todayEntries.size,
                            todayDone = dashboard.todayEntries.count { it.done },
                            overdue = dashboard.overdue.size,
                        )
                    }

                    DashboardSection.WEEK -> item(key = "week") {
                        WeekStrip(counts = dashboard.weekCounts, today = today, locale = locale)
                    }

                    DashboardSection.SUMMARY -> item(key = "summary") {
                        SummaryCard(
                            done = summary.done,
                            total = summary.total,
                            missed = summary.missed,
                            tomorrow = summary.tomorrow,
                        )
                    }

                    DashboardSection.TODAY -> {
                        item(key = "today-title") { SectionTitle(stringResource(R.string.dashboard_today)) }
                        if (dashboard.todayEntries.isEmpty()) {
                            item(key = "today-empty") { HintText(stringResource(R.string.dashboard_today_empty)) }
                        } else {
                            items(
                                items = dashboard.todayEntries,
                                key = { "today-${it.reminder.id}-${it.occurrence.epochDay}" },
                            ) { entry ->
                                EntryRow(
                                    entry = entry,
                                    locale = locale,
                                    onOpen = { onOpenReminder(entry.reminder.id) },
                                    onToggle = { completeEntry(entry) },
                                )
                            }
                        }
                    }

                    DashboardSection.OVERDUE -> if (dashboard.overdue.isNotEmpty()) {
                        item(key = "overdue-title") { SectionTitle(stringResource(R.string.dashboard_overdue)) }
                        items(dashboard.overdue, key = { "overdue-${it.reminder.id}" }) { item ->
                            ItemRow(
                                item = item,
                                locale = locale,
                                onOpen = { onOpenReminder(item.reminder.id) },
                                onComplete = { completeItem(item) },
                            )
                        }
                    }

                    DashboardSection.IMPORTANT -> if (dashboard.important.isNotEmpty()) {
                        item(key = "important-title") { SectionTitle(stringResource(R.string.dashboard_important)) }
                        items(dashboard.important, key = { "important-${it.reminder.id}" }) { item ->
                            ItemRow(
                                item = item,
                                locale = locale,
                                onOpen = { onOpenReminder(item.reminder.id) },
                                onComplete = { completeItem(item) },
                            )
                        }
                    }

                    DashboardSection.RECENT -> if (dashboard.recent.isNotEmpty()) {
                        item(key = "recent-title") { SectionTitle(stringResource(R.string.dashboard_recent)) }
                        items(dashboard.recent, key = { "recent-${it.reminder.id}" }) { item ->
                            ItemRow(
                                item = item,
                                locale = locale,
                                onOpen = { onOpenReminder(item.reminder.id) },
                                onComplete = null,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCard(
    locale: Locale,
    today: LocalDate,
    completionPercent: Int,
    pendingCount: Int,
) {
    val hour = LocalTime.now().hour
    val greeting = when {
        hour < 12 -> stringResource(R.string.greeting_morning)
        hour < 18 -> stringResource(R.string.greeting_afternoon)
        else -> stringResource(R.string.greeting_evening)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(DeepBlue, Color(0xFF1B6F8A), Turquoise.copy(alpha = 0.85f))))
            .padding(20.dp),
    ) {
        Column {
            Text(greeting, style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.9f))
            Text(
                text = Fmt.dayLong(today, locale),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(8.dp))
            LiveClock(
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.dashboard_progress, completionPercent, pendingCount),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.9f),
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { completionPercent / 100f },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f),
            )
        }
    }
}

@Composable
private fun PermissionBanner(onFix: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.dashboard_permissions_warning),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onFix) { Text(stringResource(R.string.action_fix)) }
        }
    }
}

@Composable
private fun NextUpCard(
    item: ReminderItem?,
    now: Instant,
    locale: Locale,
    onOpen: (Long) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val active = item?.active
    Card(
        onClick = { item?.let { onOpen(it.reminder.id) } },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.secondaryContainer),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = stringResource(R.string.dashboard_next),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSecondaryContainer,
            )
            Spacer(Modifier.height(6.dp))
            if (item == null || active == null) {
                Text(
                    text = stringResource(R.string.dashboard_next_none),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSecondaryContainer,
                )
            } else {
                Text(
                    text = item.reminder.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSecondaryContainer,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = Fmt.occurrence(active, locale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSecondaryContainer,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = countdownText(Fmt.remaining(now, active.instant)),
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun countdownText(remaining: Duration?): String {
    if (remaining == null) return stringResource(R.string.countdown_now)
    val hours = remaining.toHours()
    val minutes = remaining.toMinutes() % 60
    return when {
        remaining.toDays() > 0 -> stringResource(R.string.countdown_dh, remaining.toDays(), hours % 24)
        hours > 0 -> stringResource(R.string.countdown_hm, hours, minutes)
        else -> stringResource(R.string.countdown_m, maxOf(minutes, 1L))
    }
}

@Composable
private fun StatsRow(todayTotal: Int, todayDone: Int, overdue: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StatTile(
            label = stringResource(R.string.dashboard_today_count),
            value = "$todayDone/$todayTotal",
            modifier = Modifier.weight(1f),
        )
        StatTile(
            label = stringResource(R.string.dashboard_overdue_count),
            value = overdue.toString(),
            modifier = Modifier.weight(1f),
            highlight = overdue > 0,
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (highlight) scheme.error else scheme.primary,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SummaryCard(done: Int, total: Int, missed: Int, tomorrow: Int) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.dashboard_summary_title),
                style = MaterialTheme.typography.titleSmall,
                color = scheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(R.string.dashboard_summary_today, done, total),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = stringResource(R.string.dashboard_summary_missed, missed),
                style = MaterialTheme.typography.bodyMedium,
                color = if (missed > 0) scheme.error else scheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.dashboard_summary_tomorrow, tomorrow),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WeekStrip(counts: List<Pair<LocalDate, Int>>, today: LocalDate, locale: Locale) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            counts.forEach { (day, count) ->
                val isToday = day == today
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = day.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) scheme.primary else scheme.onSurfaceVariant,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (isToday) scheme.primary else scheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isToday) scheme.onPrimary else scheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
}
