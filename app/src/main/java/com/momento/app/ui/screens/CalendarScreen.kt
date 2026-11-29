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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.unit.sp
import com.momento.app.R
import com.momento.app.domain.DayEntry
import com.momento.app.domain.WeekCalendar
import com.momento.app.ui.MomentoViewModel
import com.momento.app.ui.components.EntryRow
import com.momento.app.ui.components.MomentoTopBar
import com.momento.app.ui.components.SectionTitle
import com.momento.app.ui.components.categoryName
import com.momento.app.ui.components.currentLocale
import com.momento.app.ui.format.Fmt
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The four calendar views. */
enum class CalendarMode { DAY, WEEK, MONTH, YEAR }

/**
 * Calendar with day, week, month and year views. The first day of the week comes
 * from Settings. [focus] is the selected day; the views show the period around it.
 */
@Composable
fun CalendarScreen(
    vm: MomentoViewModel,
    onMenu: () -> Unit,
    onOpenReminder: (Long) -> Unit,
    onCreateOnDay: (Long) -> Unit,
) {
    val snapshot by vm.snapshot.collectAsState()
    val categories by vm.categories.collectAsState()
    val settings by vm.settings.collectAsState()
    val locale = currentLocale()
    val firstDay = settings.firstDayOfWeek
    // Not derived from snapshot.now: the snapshot starts as Instant.EPOCH until the first emission.
    val today = LocalDate.now()

    var mode by remember { mutableStateOf(CalendarMode.MONTH) }
    var focus by remember { mutableStateOf(today) }
    var categoryFilter by remember { mutableStateOf<Long?>(null) }
    var entries by remember { mutableStateOf<Map<LocalDate, List<DayEntry>>>(emptyMap()) }

    val range = visibleRange(mode, focus, firstDay)
    LaunchedEffect(range.first, range.second, snapshot) {
        entries = vm.entriesBetween(range.first, range.second)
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
            FloatingActionButton(onClick = { onCreateOnDay(focus.toEpochDay()) }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.action_quick_add))
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "modes") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CalendarMode.values().forEach { option ->
                        FilterChip(
                            selected = mode == option,
                            onClick = { mode = option },
                            label = { Text(stringResource(modeLabelRes(option))) },
                        )
                    }
                }
            }

            item(key = "header") {
                PeriodHeader(
                    mode = mode,
                    focus = focus,
                    firstDay = firstDay,
                    locale = locale,
                    onPrevious = { focus = shiftFocus(mode, focus, -1) },
                    onNext = { focus = shiftFocus(mode, focus, 1) },
                    onToday = { focus = today },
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

            when (mode) {
                CalendarMode.DAY -> dayContent(
                    day = focus,
                    entries = visibleEntries[focus].orEmpty(),
                    locale = locale,
                    vm = vm,
                    onOpenReminder = onOpenReminder,
                )
                CalendarMode.WEEK -> {
                    WeekCalendar.weekDays(focus, firstDay).forEach { day ->
                        item(key = "week-title-$day") { SectionTitle(Fmt.dayLong(day, locale)) }
                        val dayEntries = visibleEntries[day].orEmpty()
                        if (dayEntries.isEmpty()) {
                            item(key = "week-empty-$day") { EmptyLine(stringResource(R.string.calendar_no_events)) }
                        } else {
                            items(dayEntries, key = { "week-${it.reminder.id}-${it.occurrence.epochDay}" }) { entry ->
                                EntryRow(
                                    entry = entry,
                                    locale = locale,
                                    onOpen = { onOpenReminder(entry.reminder.id) },
                                    onToggle = { toggleEntry(vm, entry) },
                                )
                            }
                        }
                    }
                }
                CalendarMode.MONTH -> {
                    item(key = "grid") {
                        MonthGrid(
                            month = YearMonth.from(focus),
                            firstDay = firstDay,
                            locale = locale,
                            today = today,
                            selected = focus,
                            entries = visibleEntries,
                            onSelect = { focus = it },
                        )
                    }
                    dayContent(
                        day = focus,
                        entries = visibleEntries[focus].orEmpty(),
                        locale = locale,
                        vm = vm,
                        onOpenReminder = onOpenReminder,
                    )
                }
                CalendarMode.YEAR -> {
                    val months = (1..12).map { YearMonth.of(focus.year, it) }
                    months.chunked(3).forEachIndexed { index, row ->
                        item(key = "year-row-$index") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                row.forEach { month ->
                                    MiniMonth(
                                        month = month,
                                        firstDay = firstDay,
                                        locale = locale,
                                        today = today,
                                        entries = visibleEntries,
                                        onOpen = {
                                            focus = month.atDay(1)
                                            mode = CalendarMode.MONTH
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.dayContent(
    day: LocalDate,
    entries: List<DayEntry>,
    locale: Locale,
    vm: MomentoViewModel,
    onOpenReminder: (Long) -> Unit,
) {
    item(key = "day-title-$day") { SectionTitle(Fmt.dayLong(day, locale)) }
    if (entries.isEmpty()) {
        item(key = "day-empty-$day") { EmptyLine(stringResource(R.string.calendar_no_events)) }
    } else {
        val sorted = entries.sortedBy { it.occurrence.instant }
        items(sorted, key = { "day-${it.reminder.id}-${it.occurrence.epochDay}" }) { entry ->
            EntryRow(
                entry = entry,
                locale = locale,
                onOpen = { onOpenReminder(entry.reminder.id) },
                onToggle = { toggleEntry(vm, entry) },
            )
        }
    }
}

private fun toggleEntry(vm: MomentoViewModel, entry: DayEntry) {
    if (entry.done) {
        vm.undoCompletion(entry.reminder.id, entry.occurrence.epochDay)
    } else {
        vm.complete(entry.reminder.id, entry.occurrence.epochDay)
    }
}

@Composable
private fun EmptyLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
}

@Composable
private fun PeriodHeader(
    mode: CalendarMode,
    focus: LocalDate,
    firstDay: DayOfWeek,
    locale: Locale,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit,
) {
    val label = when (mode) {
        CalendarMode.DAY -> Fmt.dayLong(focus, locale)
        CalendarMode.WEEK -> {
            val days = WeekCalendar.weekDays(focus, firstDay)
            "${Fmt.dayShort(days.first(), locale)} – ${Fmt.dayShort(days.last(), locale)}"
        }
        CalendarMode.MONTH -> YearMonth.from(focus).format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        CalendarMode.YEAR -> focus.year.toString()
    }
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
            text = label,
            style = MaterialTheme.typography.titleMedium,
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
    firstDay: DayOfWeek,
    locale: Locale,
    today: LocalDate,
    selected: LocalDate,
    entries: Map<LocalDate, List<DayEntry>>,
    onSelect: (LocalDate) -> Unit,
) {
    val cells = WeekCalendar.monthCells(month, firstDay)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            WeekCalendar.weekdayOrder(firstDay).forEach { day ->
                Text(
                    text = day.getDisplayName(TextStyle.SHORT, locale),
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

/** A small month for the year view. Tapping it opens that month. */
@Composable
private fun MiniMonth(
    month: YearMonth,
    firstDay: DayOfWeek,
    locale: Locale,
    today: LocalDate,
    entries: Map<LocalDate, List<DayEntry>>,
    onOpen: () -> Unit,
    modifier: Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val count = entries.entries.filter { YearMonth.from(it.key) == month }.sumOf { it.value.size }
    Card(
        onClick = onOpen,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = month.month.getDisplayName(TextStyle.SHORT, locale),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (month.month == Month.from(today) && month.year == today.year) scheme.primary else scheme.onSurface,
            )
            Text(
                text = stringResource(R.string.calendar_month_count, count),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant,
            )
            WeekCalendar.monthCells(month, firstDay).chunked(7).forEach { week ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    week.forEach { day ->
                        val has = day != null && entries[day].orEmpty().isNotEmpty()
                        Box(
                            modifier = Modifier.weight(1f).height(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (day != null) {
                                Text(
                                    text = day.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 8.sp,
                                    color = if (has) scheme.primary else scheme.onSurfaceVariant,
                                    fontWeight = if (day == today) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Shifts the focus by one period in the current mode. */
fun shiftFocus(mode: CalendarMode, focus: LocalDate, direction: Long): LocalDate = when (mode) {
    CalendarMode.DAY -> focus.plusDays(direction)
    CalendarMode.WEEK -> focus.plusWeeks(direction)
    CalendarMode.MONTH -> focus.plusMonths(direction)
    CalendarMode.YEAR -> focus.plusYears(direction)
}

/** First and last date the mode shows, so only that span is loaded. */
fun visibleRange(mode: CalendarMode, focus: LocalDate, firstDay: DayOfWeek): Pair<LocalDate, LocalDate> = when (mode) {
    CalendarMode.DAY -> focus to focus
    CalendarMode.WEEK -> {
        val days = WeekCalendar.weekDays(focus, firstDay)
        days.first() to days.last()
    }
    CalendarMode.MONTH -> YearMonth.from(focus).let { it.atDay(1) to it.atEndOfMonth() }
    CalendarMode.YEAR -> LocalDate.of(focus.year, 1, 1) to LocalDate.of(focus.year, 12, 31)
}

private fun modeLabelRes(mode: CalendarMode): Int = when (mode) {
    CalendarMode.DAY -> R.string.calendar_mode_day
    CalendarMode.WEEK -> R.string.calendar_mode_week
    CalendarMode.MONTH -> R.string.calendar_mode_month
    CalendarMode.YEAR -> R.string.calendar_mode_year
}
