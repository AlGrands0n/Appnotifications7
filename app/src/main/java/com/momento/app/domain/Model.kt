package com.momento.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Maximum number of alerts per reminder (one alarm slot each). */
const val MAX_ALERTS = 5

enum class Priority { LOW, NORMAL, HIGH, URGENT }

enum class ReminderStatus { ACTIVE, ARCHIVED, DELETED }

enum class RepeatType {
    NONE,
    DAILY,
    WEEKDAYS,
    WEEKENDS,
    WEEKLY,
    SELECTED_WEEKDAYS,
    BIWEEKLY,
    MONTHLY,
    YEARLY,
    EVERY_N_DAYS,
    EVERY_N_WEEKS,
    EVERY_N_MONTHS,
}

data class Recurrence(
    val type: RepeatType = RepeatType.NONE,
    val interval: Int = 1,
    val weekdays: Set<DayOfWeek> = emptySet(),
    val untilDate: LocalDate? = null,
    val count: Int? = null,
) {
    val isRepeating: Boolean get() = type != RepeatType.NONE
}

/**
 * A reminder. Times are stored as wall-clock values (date + local time) and
 * converted to instants in the device zone, so reminders keep their wall-clock
 * time across daylight-saving changes and time-zone changes.
 */
data class Reminder(
    val id: Long = 0L,
    val title: String,
    val description: String = "",
    val notes: String = "",
    val categoryId: Long,
    val colorArgb: Int,
    val priority: Priority = Priority.NORMAL,
    val isFavorite: Boolean = false,
    val isAllDay: Boolean = false,
    val startDate: LocalDate,
    val time: LocalTime,
    val recurrence: Recurrence = Recurrence(),
    val alertOffsetsMinutes: List<Int> = listOf(0),
    val isPaused: Boolean = false,
    val status: ReminderStatus = ReminderStatus.ACTIVE,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    /** The imported audio asset to play when the alarm fires, or null for the default sound. */
    val audioId: Long? = null,
)

data class Category(
    val id: Long = 0L,
    val name: String,
    val nameKey: String? = null,
    val colorArgb: Int,
    val sortOrder: Int = 0,
)

/**
 * Library categories for imported sounds. The app ships no audio files of its
 * own, so these group the sounds the user imports.
 */
enum class AudioCategory {
    CLASSICAL,
    RELAXING,
    NATURE,
    ELECTRONIC,
    MOTIVATIONAL,
    TRADITIONAL,
    GENTLE,
    CUSTOM,
}

/**
 * An audio file the user imported. [uri] is a persistable content URI; the
 * app never stores a temporary file path.
 */
data class AudioAsset(
    val id: Long = 0L,
    val displayName: String,
    val uri: String,
    val mimeType: String,
    val durationMs: Long,
    val category: AudioCategory = AudioCategory.CUSTOM,
    val createdAt: Long = 0L,
)
