package com.momento.app.data

import com.momento.app.alarm.AlarmScheduler
import com.momento.app.alarm.Notifier
import com.momento.app.domain.Category
import com.momento.app.domain.Reminder
import com.momento.app.domain.ReminderStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Single entry point for reminder data. Every write that can change when a
 * reminder fires goes through [reschedule], so alarms always match the database.
 */
class ReminderRepository(
    private val dao: MomentoDao,
    private val scheduler: AlarmScheduler,
    private val notifier: Notifier,
) {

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
}
