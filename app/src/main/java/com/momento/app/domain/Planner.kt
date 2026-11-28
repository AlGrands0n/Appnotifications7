package com.momento.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class ItemState { PENDING, OVERDUE, DONE, PAUSED, INACTIVE }

/** A reminder together with its current active occurrence and completion data. */
data class ReminderItem(
    val reminder: Reminder,
    val active: Occurrence?,
    val state: ItemState,
    val completedDays: Set<Long>,
    val excludedDays: Set<Long>,
)

/** One concrete occurrence on a given day, with its completion flag. */
data class DayEntry(val reminder: Reminder, val occurrence: Occurrence, val done: Boolean)

data class Dashboard(
    val nextUp: ReminderItem?,
    val todayEntries: List<DayEntry>,
    val completionPercent: Int,
    val pendingCount: Int,
    val overdue: List<ReminderItem>,
    val weekCounts: List<Pair<LocalDate, Int>>,
    val important: List<ReminderItem>,
    val recent: List<ReminderItem>,
)

/** Turns raw rows into the derived views the UI needs. Pure and side-effect free. */
object Planner {

    fun items(
        reminders: List<Reminder>,
        completions: Map<Long, Set<Long>>,
        exclusions: Map<Long, Set<Long>>,
        now: Instant,
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<ReminderItem> = reminders.map { reminder ->
        val done = completions[reminder.id].orEmpty()
        val excluded = exclusions[reminder.id].orEmpty()
        when {
            reminder.status != ReminderStatus.ACTIVE ->
                ReminderItem(reminder, null, ItemState.INACTIVE, done, excluded)
            reminder.isPaused ->
                ReminderItem(reminder, null, ItemState.PAUSED, done, excluded)
            else -> {
                val active = RecurrenceEngine.activeOccurrence(reminder.toSeries(excluded, zone), done, now)
                val state = when {
                    active == null -> ItemState.DONE
                    active.instant.isBefore(now) -> ItemState.OVERDUE
                    else -> ItemState.PENDING
                }
                ReminderItem(reminder, active, state, done, excluded)
            }
        }
    }

    /** Occurrences of schedulable reminders between two dates (inclusive), grouped by day. */
    fun entriesBetween(
        items: List<ReminderItem>,
        from: LocalDate,
        to: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Map<LocalDate, List<DayEntry>> {
        val result = HashMap<LocalDate, MutableList<DayEntry>>()
        val start = from.atStartOfDay(zone).toInstant()
        for (item in items) {
            if (!item.isSchedulable()) continue
            val reminder = item.reminder
            val occurrences = RecurrenceEngine.occurrencesFrom(reminder.toSeries(item.excludedDays, zone), start)
                .takeWhile { !it.day.isAfter(to) }
            for (occ in occurrences) {
                result.getOrPut(occ.day) { mutableListOf() }
                    .add(DayEntry(reminder, occ, occ.epochDay in item.completedDays))
            }
        }
        return result
    }

    fun dashboard(items: List<ReminderItem>, now: Instant, zone: ZoneId = ZoneId.systemDefault()): Dashboard {
        val today = now.atZone(zone).toLocalDate()
        val byDay = entriesBetween(items, today, today.plusDays(6), zone)
        val todayEntries = byDay[today].orEmpty().sortedBy { it.occurrence.instant }
        val doneCount = todayEntries.count { it.done }
        val percent = if (todayEntries.isEmpty()) 0 else doneCount * 100 / todayEntries.size
        val weekCounts = (0L..6L).map { offset ->
            val day = today.plusDays(offset)
            day to byDay[day].orEmpty().size
        }
        val pending = items.filter { it.state == ItemState.PENDING || it.state == ItemState.OVERDUE }
        return Dashboard(
            nextUp = items.filter { it.state == ItemState.PENDING }
                .minByOrNull { it.active?.instant ?: Instant.MAX },
            todayEntries = todayEntries,
            completionPercent = percent,
            pendingCount = pending.size,
            overdue = items.filter { it.state == ItemState.OVERDUE }.sortedBy { it.active?.instant },
            weekCounts = weekCounts,
            important = pending
                .filter { it.reminder.priority >= Priority.HIGH }
                .sortedBy { it.active?.instant }
                .take(5),
            recent = items
                .filter { it.reminder.status == ReminderStatus.ACTIVE }
                .sortedByDescending { it.reminder.createdAt }
                .take(3),
        )
    }

    private fun ReminderItem.isSchedulable(): Boolean =
        reminder.status == ReminderStatus.ACTIVE && !reminder.isPaused
}
