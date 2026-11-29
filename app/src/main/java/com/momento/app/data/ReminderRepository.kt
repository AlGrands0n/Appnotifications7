package com.momento.app.data

import androidx.room.withTransaction
import com.momento.app.alarm.AlarmScheduler
import com.momento.app.alarm.Notifier
import com.momento.app.domain.AudioAsset
import com.momento.app.domain.AudioCategory
import com.momento.app.domain.BackupData
import com.momento.app.domain.Category
import com.momento.app.domain.CompletionRecord
import com.momento.app.domain.ExclusionRecord
import com.momento.app.domain.Reminder
import com.momento.app.domain.ReminderStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Single entry point for reminder data. Every write that can change when a
 * reminder fires goes through [reschedule], so alarms always match the database.
 */
class ReminderRepository(
    private val database: MomentoDatabase,
    private val scheduler: AlarmScheduler,
    private val notifier: Notifier,
) {
    private val dao: MomentoDao = database.dao()

    val reminders: Flow<List<Reminder>> =
        dao.observeReminders().map { rows -> rows.map { it.toDomain() } }

    /** reminderId -> completed epoch days. */
    val completions: Flow<Map<Long, Set<Long>>> =
        dao.observeCompletions().map { rows ->
            rows.groupBy({ it.reminderId }, { it.epochDay }).mapValues { (_, days) -> days.toSet() }
        }

    /** reminderId -> excluded epoch days. */
    val exclusions: Flow<Map<Long, Set<Long>>> =
        dao.observeExclusions().map { rows ->
            rows.groupBy({ it.reminderId }, { it.epochDay }).mapValues { (_, days) -> days.toSet() }
        }

    val categories: Flow<List<Category>> =
        dao.observeCategories().map { rows -> rows.map { it.toDomain() } }

    suspend fun loadReminder(id: Long): Reminder? = dao.getReminder(id)?.toDomain()

    suspend fun save(reminder: Reminder): Long {
        val now = System.currentTimeMillis()
        val id = if (reminder.id == 0L) {
            dao.insertReminder(reminder.copy(createdAt = now, updatedAt = now).toEntity())
        } else {
            dao.updateReminder(reminder.copy(updatedAt = now).toEntity())
            reminder.id
        }
        reschedule(id)
        return id
    }

    suspend fun setStatus(id: Long, status: ReminderStatus) {
        dao.setStatus(id, status.name, System.currentTimeMillis())
        reschedule(id)
    }

    suspend fun setPaused(id: Long, paused: Boolean) {
        dao.setPaused(id, paused, System.currentTimeMillis())
        reschedule(id)
    }

    suspend fun toggleFavorite(id: Long) {
        dao.toggleFavorite(id, System.currentTimeMillis())
    }

    suspend fun complete(id: Long, epochDay: Long) {
        dao.insertCompletion(
            com.momento.app.data.CompletionEntity(
                reminderId = id,
                epochDay = epochDay,
                completedAt = System.currentTimeMillis(),
            ),
        )
        notifier.cancel(id, epochDay)
        scheduler.cancelSnooze(id)
        reschedule(id)
    }

    suspend fun undoCompletion(id: Long, epochDay: Long) {
        dao.deleteCompletion(id, epochDay)
        reschedule(id)
    }

    /** Removes one occurrence from a recurring series. */
    suspend fun skipOccurrence(id: Long, epochDay: Long) {
        dao.insertExclusion(com.momento.app.data.ExclusionEntity(reminderId = id, epochDay = epochDay))
        notifier.cancel(id, epochDay)
        scheduler.cancelSnooze(id)
        reschedule(id)
    }

    fun snooze(id: Long, epochDay: Long, minutes: Int) {
        notifier.cancel(id, epochDay)
        scheduler.scheduleSnooze(id, epochDay, minutes)
    }

    fun dismiss(id: Long, epochDay: Long) {
        notifier.cancel(id, epochDay)
    }

    suspend fun permanentlyDelete(id: Long) {
        scheduler.cancelAll(id)
        dao.deleteCompletionsFor(id)
        dao.deleteExclusionsFor(id)
        dao.deleteReminder(id)
    }

    suspend fun reschedule(id: Long) {
        val entity = dao.getReminder(id)
        if (entity == null) {
            scheduler.cancelAll(id)
            return
        }
        val completed = dao.completionsFor(id).map { it.epochDay }.toSet()
        val excluded = dao.exclusionsFor(id).map { it.epochDay }.toSet()
        scheduler.apply(entity.toDomain(), completed, excluded)
    }

    suspend fun rescheduleAll() {
        val completions = dao.allCompletions().groupBy({ it.reminderId }, { it.epochDay })
        val exclusions = dao.allExclusions().groupBy({ it.reminderId }, { it.epochDay })
        dao.allReminders().forEach { entity ->
            val reminder = entity.toDomain()
            scheduler.apply(
                reminder,
                completions[reminder.id].orEmpty().toSet(),
                exclusions[reminder.id].orEmpty().toSet(),
            )
        }
    }

    /**
     * Called when an alarm fires. Posts the notification only if the occurrence
     * is still due, then queues the next alert for this reminder.
     */
    suspend fun onAlarmFired(id: Long, epochDay: Long, kind: String, snoozeMinutes: Int) {
        val reminder = loadReminder(id) ?: return
        val completed = dao.completionsFor(id).map { it.epochDay }.toSet()
        val excluded = dao.exclusionsFor(id).map { it.epochDay }.toSet()
        val stillDue = reminder.status == ReminderStatus.ACTIVE &&
            !reminder.isPaused &&
            epochDay !in completed &&
            epochDay !in excluded
        if (stillDue) {
            notifier.showReminder(reminder, epochDay, kind, snoozeMinutes)
        }
        if (kind == AlarmScheduler.KIND_ALERT) {
            scheduler.apply(reminder, completed, excluded)
        }
    }

    suspend fun saveCategory(category: Category) {
        if (category.id == 0L) {
            val nextOrder = (dao.allCategories().maxOfOrNull { it.sortOrder } ?: 0) + 1
            dao.insertCategory(
                com.momento.app.data.CategoryEntity(
                    name = category.name,
                    nameKey = null,
                    colorArgb = category.colorArgb,
                    sortOrder = nextOrder,
                ),
            )
        } else {
            dao.updateCategory(
                com.momento.app.data.CategoryEntity(
                    id = category.id,
                    name = category.name,
                    nameKey = category.nameKey,
                    colorArgb = category.colorArgb,
                    sortOrder = category.sortOrder,
                ),
            )
        }
    }

    /** Deletes a custom category; its reminders move to the default "personal" category. */
    suspend fun deleteCategory(id: Long) {
        val fallback = dao.allCategories().firstOrNull { it.nameKey == "personal" }?.id ?: return
        if (fallback == id) return
        dao.moveReminders(fromId = id, toId = fallback)
        dao.deleteCategory(id)
    }

    // Audio library

    val audio: Flow<List<AudioAsset>> =
        dao.observeAudio().map { rows -> rows.map { it.toDomain() } }

    suspend fun loadAudio(id: Long): AudioAsset? = dao.getAudio(id)?.toDomain()

    /** Stores a sound the user picked. The URI must already hold a persisted read permission. */
    suspend fun importAudio(asset: AudioAsset): Long =
        dao.insertAudio(asset.copy(id = 0L, createdAt = System.currentTimeMillis()).toEntity())

    suspend fun renameAudio(id: Long, name: String) {
        dao.renameAudio(id, name.trim())
    }

    suspend fun setAudioCategory(id: Long, category: AudioCategory) {
        dao.setAudioCategory(id, category.name)
    }

    /** Deletes a sound and removes it from every reminder that used it, in one transaction. */
    suspend fun deleteAudio(id: Long) {
        database.withTransaction {
            dao.detachAudio(id, System.currentTimeMillis())
            dao.deleteAudio(id)
        }
    }

    /** Reads everything a backup contains in one consistent snapshot. */
    suspend fun createBackup(exportedAt: Long): BackupData = database.withTransaction {
        BackupData(
            exportedAt = exportedAt,
            categories = dao.allCategories().map { it.toDomain() },
            reminders = dao.allReminders().map { it.toDomain() },
            completions = dao.allCompletions().map {
                CompletionRecord(reminderId = it.reminderId, epochDay = it.epochDay, completedAt = it.completedAt)
            },
            audioAssets = dao.allAudio().map { it.toDomain() },
            exclusions = dao.allExclusions().map {
                ExclusionRecord(reminderId = it.reminderId, epochDay = it.epochDay)
            },
        )
    }

    /**
     * Replaces all reminders, categories, completions and skipped occurrences with
     * the backup's content. Ids come from the backup so references stay valid.
     * Callers must have shown the user a confirmation first.
     */
    suspend fun replaceAll(backup: BackupData) {
        dao.allReminders().forEach { scheduler.cancelAll(it.id) }
        database.withTransaction {
            dao.deleteAllCompletions()
            dao.deleteAllExclusions()
            dao.deleteAllReminders()
            dao.deleteAllAudio()
            dao.deleteAllCategories()
            backup.audioAssets.forEach { dao.insertAudio(it.toEntity()) }
            backup.categories.forEach { dao.insertCategory(it.toEntity()) }
            backup.reminders.forEach { dao.insertReminder(it.toEntity()) }
            backup.completions.forEach {
                dao.insertCompletion(CompletionEntity(reminderId = it.reminderId, epochDay = it.epochDay, completedAt = it.completedAt))
            }
            backup.exclusions.forEach {
                dao.insertExclusion(ExclusionEntity(reminderId = it.reminderId, epochDay = it.epochDay))
            }
        }
        rescheduleAll()
    }

    /**
     * Adds the backup's reminders as new items next to the existing data. Reminder
     * ids are reassigned. Categories are matched by key or name and created when
     * missing. Nothing that already exists is changed or removed.
     */
    suspend fun importAsNew(backup: BackupData): ImportSummary {
        val (summary, newReminderIds) = database.withTransaction {
            // Audio is matched by URI, so importing the same file twice stores it once.
            val knownAudio = dao.allAudio().toMutableList()
            val audioIds = HashMap<Long, Long>()
            backup.audioAssets.forEach { incoming ->
                val existing = knownAudio.firstOrNull { it.uri == incoming.uri }
                audioIds[incoming.id] = existing?.id
                    ?: dao.insertAudio(incoming.copy(id = 0L).toEntity()).also { newId ->
                        knownAudio += incoming.copy(id = newId).toEntity()
                    }
            }

            val known = dao.allCategories().toMutableList()
            var nextOrder = (known.maxOfOrNull { it.sortOrder } ?: 0) + 1
            var categoriesCreated = 0
            val categoryIds = HashMap<Long, Long>()
            backup.categories.forEach { incoming ->
                val match = known.firstOrNull { existing ->
                    if (incoming.nameKey != null) {
                        existing.nameKey == incoming.nameKey
                    } else {
                        existing.name == incoming.name
                    }
                }
                if (match != null) {
                    categoryIds[incoming.id] = match.id
                } else {
                    val entity = CategoryEntity(
                        name = incoming.name,
                        nameKey = incoming.nameKey,
                        colorArgb = incoming.colorArgb,
                        sortOrder = nextOrder++,
                    )
                    val newId = dao.insertCategory(entity)
                    known += entity.copy(id = newId)
                    categoryIds[incoming.id] = newId
                    categoriesCreated++
                }
            }

            val reminderIds = HashMap<Long, Long>()
            backup.reminders.forEach { incoming ->
                // Validation guarantees every reminder names a category in the backup.
                val categoryId = checkNotNull(categoryIds[incoming.categoryId])
                val audioId = incoming.audioId?.let { audioIds[it] }
                reminderIds[incoming.id] = dao.insertReminder(
                    incoming.copy(id = 0L, categoryId = categoryId, audioId = audioId).toEntity(),
                )
            }
            val completions = backup.completions.filter { reminderIds.containsKey(it.reminderId) }
            completions.forEach {
                dao.insertCompletion(
                    CompletionEntity(reminderId = checkNotNull(reminderIds[it.reminderId]), epochDay = it.epochDay, completedAt = it.completedAt),
                )
            }
            val exclusions = backup.exclusions.filter { reminderIds.containsKey(it.reminderId) }
            exclusions.forEach {
                dao.insertExclusion(
                    ExclusionEntity(reminderId = checkNotNull(reminderIds[it.reminderId]), epochDay = it.epochDay),
                )
            }

            ImportSummary(
                reminders = reminderIds.size,
                categoriesCreated = categoriesCreated,
                completions = completions.size,
                exclusions = exclusions.size,
            ) to reminderIds.values.toList()
        }
        newReminderIds.forEach { reschedule(it) }
        return summary
    }
}

/** What an import added to the database. */
data class ImportSummary(
    val reminders: Int,
    val categoriesCreated: Int,
    val completions: Int,
    val exclusions: Int,
)
