package com.momento.app.data

import com.momento.app.domain.Category
import com.momento.app.domain.Priority
import com.momento.app.domain.Recurrence
import com.momento.app.domain.RepeatType
import com.momento.app.domain.Reminder
import com.momento.app.domain.ReminderStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

fun ReminderEntity.toDomain(): Reminder = Reminder(
    id = id,
    title = title,
    description = description,
    notes = notes,
    categoryId = categoryId,
    colorArgb = colorArgb,
    priority = Priority.valueOf(priority),
    isFavorite = isFavorite,
    isAllDay = isAllDay,
    startDate = LocalDate.ofEpochDay(startEpochDay),
    time = LocalTime.of(timeMinutes / 60, timeMinutes % 60),
    recurrence = Recurrence(
        type = RepeatType.valueOf(repeatType),
        interval = repeatInterval.coerceAtLeast(1),
        weekdays = maskToDays(weekdayMask),
        untilDate = repeatUntilEpochDay?.let { LocalDate.ofEpochDay(it) },
        count = repeatCount,
    ),
    alertOffsetsMinutes = alertOffsets
        .split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .take(com.momento.app.domain.MAX_ALERTS),
    isPaused = isPaused,
    status = ReminderStatus.valueOf(status),
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun Reminder.toEntity(): ReminderEntity = ReminderEntity(
    id = id,
    title = title,
    description = description,
    notes = notes,
    categoryId = categoryId,
    colorArgb = colorArgb,
    priority = priority.name,
    isFavorite = isFavorite,
    isAllDay = isAllDay,
    startEpochDay = startDate.toEpochDay(),
    timeMinutes = time.hour * 60 + time.minute,
    repeatType = recurrence.type.name,
    repeatInterval = recurrence.interval.coerceAtLeast(1),
    weekdayMask = daysToMask(recurrence.weekdays),
    repeatUntilEpochDay = recurrence.untilDate?.toEpochDay(),
    repeatCount = recurrence.count,
    alertOffsets = alertOffsetsMinutes.joinToString(","),
    isPaused = isPaused,
    status = status.name,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    nameKey = nameKey,
    colorArgb = colorArgb,
    sortOrder = sortOrder,
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    name = name,
    nameKey = nameKey,
    colorArgb = colorArgb,
    sortOrder = sortOrder,
)

/** Bit 0 is Monday, bit 6 is Sunday. */
fun daysToMask(days: Set<DayOfWeek>): Int =
    days.fold(0) { mask, day -> mask or (1 shl (day.value - 1)) }

fun maskToDays(mask: Int): Set<DayOfWeek> =
    DayOfWeek.values().filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()
