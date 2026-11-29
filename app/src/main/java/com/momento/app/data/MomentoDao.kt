package com.momento.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MomentoDao {

    // Reminders

    @Query("SELECT * FROM reminders")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders")
    suspend fun allReminders(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun getReminder(id: Long): ReminderEntity?

    @Insert
    suspend fun insertReminder(entity: ReminderEntity): Long

    @Update
    suspend fun updateReminder(entity: ReminderEntity)

    @Query("UPDATE reminders SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun setStatus(id: Long, status: String, now: Long)

    @Query("UPDATE reminders SET isPaused = :paused, updatedAt = :now WHERE id = :id")
    suspend fun setPaused(id: Long, paused: Boolean, now: Long)

    @Query("UPDATE reminders SET isFavorite = NOT isFavorite, updatedAt = :now WHERE id = :id")
    suspend fun toggleFavorite(id: Long, now: Long)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminder(id: Long)

    // Completions

    @Query("SELECT * FROM completions")
    fun observeCompletions(): Flow<List<CompletionEntity>>

    @Query("SELECT * FROM completions")
    suspend fun allCompletions(): List<CompletionEntity>

    @Query("SELECT * FROM completions WHERE reminderId = :id")
    suspend fun completionsFor(id: Long): List<CompletionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCompletion(entity: CompletionEntity)

    @Query("DELETE FROM completions WHERE reminderId = :id AND epochDay = :day")
    suspend fun deleteCompletion(id: Long, day: Long)

    @Query("DELETE FROM completions WHERE reminderId = :id")
    suspend fun deleteCompletionsFor(id: Long)

    // Exclusions

    @Query("SELECT * FROM exclusions")
    fun observeExclusions(): Flow<List<ExclusionEntity>>

    @Query("SELECT * FROM exclusions")
    suspend fun allExclusions(): List<ExclusionEntity>

    @Query("SELECT * FROM exclusions WHERE reminderId = :id")
    suspend fun exclusionsFor(id: Long): List<ExclusionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExclusion(entity: ExclusionEntity)

    @Query("DELETE FROM exclusions WHERE reminderId = :id")
    suspend fun deleteExclusionsFor(id: Long)

    // Categories

    @Query("SELECT * FROM categories ORDER BY sortOrder, id")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY sortOrder, id")
    suspend fun allCategories(): List<CategoryEntity>

    @Insert
    suspend fun insertCategory(entity: CategoryEntity): Long

    @Update
    suspend fun updateCategory(entity: CategoryEntity)

    @Query("UPDATE reminders SET categoryId = :toId WHERE categoryId = :fromId")
    suspend fun moveReminders(fromId: Long, toId: Long)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: Long)

    // Bulk deletes used by backup restore; always run inside one transaction.

    @Query("DELETE FROM completions")
    suspend fun deleteAllCompletions()

    @Query("DELETE FROM exclusions")
    suspend fun deleteAllExclusions()

    @Query("DELETE FROM reminders")
    suspend fun deleteAllReminders()

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()
}
