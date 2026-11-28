@file:OptIn(ExperimentalMaterial3Api::class)

package com.momento.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.momento.app.R
import com.momento.app.domain.Category
import com.momento.app.domain.DayEntry
import com.momento.app.domain.ReminderStatus
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.EntryRow
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.SectionTitle
import com.momento.app.ui.components.categoryName
import com.momento.app.ui.components.currentLocale
import com.momento.app.ui.format.Fmt
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun CalendarScreen(
    vm: MomentoViewModel,
    onMenu: () -> Unit,
    onOpenReminder: (Long) -> Unit,
    onCreateOnDay: (Long) -> Unit,
) {
    val snapshot by vm.snapshot.collectAsState()
    val categories by vm.categories.collectAsState()
    val locale = currentLocale()
    // Not derived from snapshot.now: the snapshot starts as Instant.EPOCH until the first emission.
    val today = LocalDate.now()

    var month by remember { mutableStateOf(YearMonth.from(today)) }
    var selected by remember { mutableStateOf(today) }
    var categoryFilter by remember { mutableStateOf<Long?>(null) }
    var entries by remember { mutableStateOf<Map<LocalDate, List<DayEntry>>>(emptyMap()) }

    LaunchedEffect(month, snapshot) {
        entries = vm.entriesBetween(month.atDay(1), month.atEndOfMonth())
    }

    val visibleEntries: Map<LocalDate, List<DayEntry>> = entries.mapValues { (_, list) ->
        val filter = categoryFilter
        if (filter == null) list else list.filter { it.reminder.categoryId == filter }
    }

    Scaffold(
        topBar = {
            MomentoTopBar(
                title = stringResource(R.string.nav_calendar),
                navIcon = Icons.Filled.Menu,
                navDescription = stringResource(R.string.action_menu),
                onNav = onMenu,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { onCreateOnDay(selected.toEpochDay()) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_quick_add))
            }
        },
    ) { innerPadding ->
        val dayItems = visibleEntries[selected].orEmpty().sortedBy { it.occurrence.instant }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "month") {
                MonthHeader(
                    month = month,
                    locale = locale,
                    onPrevious = { month = month.minusMonths(1) },
                    onNext = { month = month.plusMonths(1) },
                    onToday = {
                        month = YearMonth.from(today)
                        selected = today
                    },
                )
            }

            item(key = "filter") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = categoryFilter == null,
                        onClick = { categoryFilter = null },
                        label = { Text(stringResource(R.string.calendar_all_categories)) },
                    )
                    categories.forEach { category ->
                        FilterChip(
                            selected = categoryFilter == category.id,
                            onClick = { categoryFilter = category.id },
                            label = { Text(categoryName(category)) },
                        )
                    }
                }
            }

            item(key = "grid") {
                MonthGrid(
                    month = month,
                    firstDayOfWeek = WeekFields.of(locale).firstDayOfWeek,
                    locale = locale,
                    today = today,
                    selected = selected,
                    entries = visibleEntries,
                    onSelect = { selected = it },
                )
            }

            item(key = "day-title") { SectionTitle(Fmt.dayLong(selected, locale)) }

            if (dayItems.isEmpty()) {
                item(key = "day-empty") {
                    Text(
                        text = stringResource(R.string.calendar_no_events),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    )
                }
            } else {
                items(dayItems, key = { "cal-${it.reminder.id}-${it.occurrence.epochDay}" }) { entry ->
                    EntryRow(
                        entry = entry,
                        locale = locale,
                        onOpen = { onOpenReminder(entry.reminder.id) },
                        onToggle = {
                            if (entry.done) {
                                vm.undoCompletion(entry.reminder.id, entry.occurrence.epochDay)
                            } else {
                                vm.complete(entry.reminder.id, entry.occurrence.epochDay)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthHeader(
    month: YearMonth,
    locale: Locale,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    val formatter = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPrevious) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = stringResource(R.string.calendar_previous),
            )
        }
        Text(
            text = month.format(formatter),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onToday) { Text(stringResource(R.string.calendar_today)) }
        IconButton(onClick = onNext) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.calendar_next),
            )
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    firstDayOfWeek: java.time.DayOfWeek,
    locale: Locale,
    today: LocalDate,
    selected: LocalDate,
    entries: Map<LocalDate, List<DayEntry>>,
    onSelect: (LocalDate) -> Unit,
) {
    val leading = (month.atDay(1).dayOfWeek.value - firstDayOfWeek.value + 7) % 7
    val daysInMonth = month.lengthOfMonth()
    val totalCells = ((leading + daysInMonth + 6) / 7) * 7
    val cells: List<LocalDate?> = (0 until totalCells).map { index ->
        val dayNumber = index - leading + 1
        if (dayNumber in 1..daysInMonth) month.atDay(dayNumber) else null
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            (0 until 7).forEach { offset ->
                Text(
                    text = firstDayOfWeek.plus(offset.toLong()).getDisplayName(java.time.format.TextStyle.SHORT, locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                week.forEach { day ->
                    DayCell(
                        day = day,
                        today = today,
                        selected = selected,
                        dayEntries = if (day == null) emptyList() else entries[day].orEmpty(),
                        onSelect = onSelect,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate?,
    today: LocalDate,
    selected: LocalDate,
    dayEntries: List<DayEntry>,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier,
) {
    if (day == null) {
        Spacer(modifier.height(60.dp))
        return
    }
    val scheme = MaterialTheme.colorScheme
    val isSelected = day == selected
    val isToday = day == today
    val textColor = if (isSelected) scheme.onPrimary else scheme.onSurface
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .height(60.dp)
            .clip(shape)
            .background(if (isSelected) scheme.primary else Color.Transparent)
            .border(width = if (isToday && !isSelected) 1.5.dp else 0.dp, color = scheme.primary, shape = shape)
            .clickable { onSelect(day) }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = day.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            dayEntries.take(3).forEach { entry ->
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) scheme.onPrimary else Color(entry.reminder.colorArgb)),
                )
            }
        }
        if (dayEntries.isNotEmpty()) {
            Text(
                text = dayEntries.size.toString(),
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) scheme.onPrimary else scheme.onSurfaceVariant,
            )
        }
    }
}
