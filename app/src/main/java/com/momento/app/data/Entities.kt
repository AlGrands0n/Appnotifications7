package com.momento.app.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val nameKey: String?,
    val colorArgb: Int,
    val sortOrder: Int,
)

/**
 * Reminder rows. Dates and times are stored as wall-clock values:
 * [startEpochDay] + [timeMinutes] (minutes since local midnight).
 * Enum values are stored by name.
 */
@Entity(
    tableName = "reminders",
    indices = [Index("categoryId"), Index("status")],
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val description: String,
    val notes: String,
    val categoryId: Long,
    val colorArgb: Int,
    val priority: String,
    val isFavorite: Boolean,
    val isAllDay: Boolean,
    val startEpochDay: Long,
    val timeMinutes: Int,
    val repeatType: String,
    val repeatInterval: Int,
    val weekdayMask: Int,
    val repeatUntilEpochDay: Long?,
    val repeatCount: Int?,
    val alertOffsets: String,
    val isPaused: Boolean,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    /** Added in schema version 2. Null means the default alarm sound. */
    val audioId: Long? = null,
)

/** An imported audio file. Added in schema version 2. */
@Entity(tableName = "audio_assets")
data class AudioAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val displayName: String,
    val uri: String,
    val mimeType: String,
    val durationMs: Long,
    val category: String,
    val createdAt: Long,
)

/** A completed occurrence, identified by the reminder and the occurrence's epoch day. */
@Entity(
    tableName = "completions",
    primaryKeys = ["reminderId", "epochDay"],
    foreignKeys = [
        ForeignKey(
            entity = ReminderEntity::class,
            parentColumns = ["id"],
            childColumns = ["reminderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reminderId")],
)
data class CompletionEntity(
    val reminderId: Long,
    val epochDay: Long,
    val completedAt: Long,
)

/** An occurrence removed from a recurring series ("skip this occurrence"). */
@Entity(
    tableName = "exclusions",
    primaryKeys = ["reminderId", "epochDay"],
    foreignKeys = [
        ForeignKey(
            entity = ReminderEntity::class,
            parentColumns = ["id"],
            childColumns = ["reminderId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("reminderId")],
)
data class ExclusionEntity(
    val reminderId: Long,
    val epochDay: Long,
)
