package com.momento.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.momento.app.MomentoApp
import com.momento.app.data.ImportSummary
import com.momento.app.data.ReminderRepository
import com.momento.app.domain.AudioAsset
import com.momento.app.domain.AudioCategory
import com.momento.app.domain.BackupCodec
import com.momento.app.domain.BackupData
import com.momento.app.domain.BackupParseResult
import com.momento.app.domain.Category
import com.momento.app.domain.Dashboard
import com.momento.app.domain.DayEntry
import com.momento.app.domain.IcsExporter
import com.momento.app.domain.PinHasher
import com.momento.app.domain.Planner
import com.momento.app.domain.Reminder
import com.momento.app.domain.ReminderItem
import com.momento.app.domain.ReminderStatus
import com.momento.app.settings.AppPrefs
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the screens need, computed once per change or every 30 seconds. */
data class Snapshot(
    val now: Instant,
    val reminders: List<Reminder>,
    val completions: Map<Long, Set<Long>>,
    val exclusions: Map<Long, Set<Long>>,
    val items: List<ReminderItem>,
) {
    companion object {
        val EMPTY = Snapshot(Instant.EPOCH, emptyList(), emptyMap(), emptyMap(), emptyList())
    }
}

class MomentoViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as MomentoApp).container
    private val repo: ReminderRepository = container.repository
    private val zone: ZoneId = ZoneId.systemDefault()

    val settings: StateFlow<AppPrefs> = container.settings.flow

    private val ticks: Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(30_000L)
        }
    }

    val snapshot: StateFlow<Snapshot> = combine(
        repo.reminders,
        repo.completions,
        repo.exclusions,
        ticks,
    ) { reminders, completions, exclusions, _ ->
        val now = Instant.now()
        Snapshot(
            now = now,
            reminders = reminders,
            completions = completions,
            exclusions = exclusions,
            items = Planner.items(reminders, completions, exclusions, now, zone),
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, Snapshot.EMPTY)

    val categories: StateFlow<List<Category>> =
        repo.categories.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val audio: StateFlow<List<AudioAsset>> =
        repo.audio.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dashboard: StateFlow<Dashboard> = snapshot
        .map { s -> Planner.dashboard(s.items, s.now, zone) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, Planner.dashboard(emptyList(), Instant.EPOCH, zone))

    /** True while the app lock is showing. Only ever true when a PIN is set. */
    val locked: StateFlow<Boolean> = container.locked.asStateFlow()

    suspend fun entriesBetween(from: LocalDate, to: LocalDate): Map<LocalDate, List<DayEntry>> =
        withContext(Dispatchers.Default) {
            Planner.entriesBetween(snapshot.value.items, from, to, zone)
        }

    suspend fun loadReminder(id: Long): Reminder? = repo.loadReminder(id)

    /** Builds the calendar export: occurrences from 30 days ago to one year ahead of today. */
    suspend fun exportIcs(): String {
        val reminders = repo.reminders.first()
        val exclusions = repo.exclusions.first()
        val today = LocalDate.now(zone)
        return withContext(Dispatchers.Default) {
            IcsExporter.export(
                reminders = reminders,
                exclusions = exclusions,
                from = today.minusDays(30),
                to = today.plusYears(1),
                zone = zone,
                now = Instant.now(),
            )
        }
    }

    /** The full backup file contents for everything in the database. */
    suspend fun createBackupText(): String {
        val data = repo.createBackup(exportedAt = System.currentTimeMillis())
        return withContext(Dispatchers.Default) { BackupCodec.encode(data) }
    }

    /** Validates a backup file's text. Changes nothing. */
    suspend fun parseBackup(text: String): BackupParseResult =
        withContext(Dispatchers.Default) { BackupCodec.decode(text) }

    /** Replaces all data with the backup. Only call after the user has confirmed. */
    suspend fun restoreBackup(data: BackupData) {
        repo.replaceAll(data)
    }

    /** Adds the backup's reminders next to existing data. Only call after the user has confirmed. */
    suspend fun importBackup(data: BackupData): ImportSummary = repo.importAsNew(data)

    fun saveReminder(reminder: Reminder, onSaved: () -> Unit) {
        viewModelScope.launch {
            repo.save(reminder)
            onSaved()
        }
    }

    fun complete(id: Long, epochDay: Long) {
        viewModelScope.launch { repo.complete(id, epochDay) }
    }

    fun undoCompletion(id: Long, epochDay: Long) {
        viewModelScope.launch { repo.undoCompletion(id, epochDay) }
    }

    fun skipOccurrence(id: Long, epochDay: Long) {
        viewModelScope.launch { repo.skipOccurrence(id, epochDay) }
    }

    fun snooze(id: Long, epochDay: Long) {
        repo.snooze(id, epochDay, settings.value.snoozeMinutes)
    }

    fun toggleFavorite(id: Long) {
        viewModelScope.launch { repo.toggleFavorite(id) }
    }

    fun setPaused(id: Long, paused: Boolean) {
        viewModelScope.launch { repo.setPaused(id, paused) }
    }

    fun setStatus(id: Long, status: ReminderStatus) {
        viewModelScope.launch { repo.setStatus(id, status) }
    }

    /** Bulk action: completes each (reminder, day) pair. */
    fun completeAll(occurrences: List<Pair<Long, Long>>) {
        viewModelScope.launch { occurrences.forEach { (id, day) -> repo.complete(id, day) } }
    }

    /** Bulk action: moves every reminder in [ids] to [status] (archive, trash or restore). */
    fun setStatusAll(ids: Set<Long>, status: ReminderStatus) {
        viewModelScope.launch { ids.forEach { repo.setStatus(it, status) } }
    }

    fun deleteForever(id: Long) {
        viewModelScope.launch { repo.permanentlyDelete(id) }
    }

    fun saveCategory(category: Category) {
        viewModelScope.launch { repo.saveCategory(category) }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch { repo.deleteCategory(id) }
    }

    // Audio library

    /** Stores a sound the user picked. The caller has already persisted its read permission. */
    suspend fun importAudio(asset: AudioAsset): Long = repo.importAudio(asset)

    fun renameAudio(id: Long, name: String) {
        viewModelScope.launch { repo.renameAudio(id, name) }
    }

    fun setAudioCategory(id: Long, category: AudioCategory) {
        viewModelScope.launch { repo.setAudioCategory(id, category) }
    }

    fun deleteAudio(id: Long) {
        viewModelScope.launch { repo.deleteAudio(id) }
    }

    // App lock and PIN

    /** Locks the app when a PIN is set. Called when the app goes to the background. */
    fun lockIfPinSet() {
        if (settings.value.isPinSet) container.locked.value = true
    }

    fun unlock() {
        container.locked.value = false
    }

    suspend fun verifyPin(pin: String): Boolean = withContext(Dispatchers.Default) {
        PinHasher.verify(pin, settings.value.pinHash)
    }

    /** Stores a new PIN. The PIN must already pass [PinHasher.isValidPin]. */
    suspend fun setPin(pin: String) {
        val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin) }
        updateSettings { it.copy(pinHash = hash) }
    }

    fun clearPin() {
        updateSettings { it.copy(pinHash = "", biometricUnlock = false) }
        container.locked.value = false
    }

    fun updateSettings(transform: (AppPrefs) -> AppPrefs) {
        container.settings.update(transform)
        container.dailySummary.sync(container.settings.current())
    }
}
