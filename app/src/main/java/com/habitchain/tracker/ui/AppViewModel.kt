package com.habitchain.tracker.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.habitchain.tracker.HabitApp
import com.habitchain.tracker.data.Backup
import com.habitchain.tracker.data.Habit
import com.habitchain.tracker.domain.DayMap
import com.habitchain.tracker.domain.Samples
import com.habitchain.tracker.domain.Stats
import com.habitchain.tracker.export.Exporter
import com.habitchain.tracker.notify.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Person filter values: null = everyone, "" = personal habits only, otherwise a person's name. */
const val FILTER_PERSONAL = ""

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = (app as HabitApp).repository

    val habits: StateFlow<List<Habit>> =
        repo.habits.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** habitId -> (epochDay -> entry) */
    val index: StateFlow<Map<Long, DayMap>> =
        repo.entries
            .map { list -> list.groupBy { it.habitId }.mapValues { (_, v) -> v.associateBy { it.epochDay } } }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val personFilter = MutableStateFlow<String?>(null)

    fun setFilter(value: String?) {
        personFilter.value = value
    }

    fun filtered(list: List<Habit>, filter: String?): List<Habit> = when (filter) {
        null -> list
        FILTER_PERSONAL -> list.filter { it.personName.isNullOrBlank() }
        else -> list.filter { it.personName == filter }
    }

    fun cycle(habitId: Long, day: Long) {
        if (day > Stats.today()) return
        viewModelScope.launch { repo.cycleStage(habitId, day) }
    }

    fun setEntry(habitId: Long, day: Long, stage: Int, note: String?) {
        viewModelScope.launch { repo.setEntry(habitId, day, stage, note) }
    }

    suspend fun getHabit(id: Long): Habit? = repo.getHabit(id)

    /** Creates or updates a habit; [edit] receives the stored habit (or a blank new one). */
    fun saveHabit(id: Long, edit: (Habit) -> Habit, onDone: () -> Unit) {
        viewModelScope.launch {
            val base = if (id > 0) repo.getHabit(id) ?: return@launch
            else Habit(name = "", color = 0, startEpochDay = Stats.today())
            val habit = edit(base)
            val newId = repo.save(habit)
            ReminderScheduler.schedule(getApplication<Application>(), habit.copy(id = newId))
            onDone()
        }
    }

    fun deleteHabit(id: Long, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.getHabit(id)?.let {
                ReminderScheduler.cancel(getApplication<Application>(), it.id)
                repo.delete(it)
            }
            onDone()
        }
    }

    fun addSamples(withHistory: Boolean) {
        viewModelScope.launch {
            val today = Stats.today()
            Samples.habits(today, withHistory).forEachIndexed { i, h ->
                val id = repo.save(h)
                if (withHistory) {
                    val chance = floatArrayOf(0.72f, 0.55f, 0.62f, 0.8f)[i]
                    repo.insertEntries(Samples.history(id, h.startEpochDay, today - 1, chance, seed = 42 + i))
                }
            }
        }
    }

    /** Writes a full backup to the file the user picked (phone storage, Google Drive, …). */
    fun backupTo(uri: Uri, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    val habits = repo.allHabits()
                    val json = Backup.toJson(habits, repo.allEntries())
                    val out = ctx.contentResolver.openOutputStream(uri) ?: error("no stream")
                    out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                    "Backup saved: ${habits.size} habit${if (habits.size == 1) "" else "s"}"
                }.getOrElse { "Couldn't save the backup. Try another location." }
            }
            onDone(message)
        }
    }

    /** Reads and checks a backup file without changing anything yet. */
    fun readBackup(uri: Uri, onResult: (Backup.Contents?, String?) -> Unit) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val text = ctx.contentResolver.openInputStream(uri)?.use {
                        it.readBytes().toString(Charsets.UTF_8)
                    } ?: error("no stream")
                    Backup.parse(text)
                }
            }
            result.fold(
                onSuccess = { onResult(it, null) },
                onFailure = { e ->
                    onResult(null, (e as? IllegalArgumentException)?.message ?: "Couldn't read that file.")
                }
            )
        }
    }

    /** Replaces all current data with the backup and re-arms its reminders. */
    fun restore(contents: Backup.Contents, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            repo.allHabits().forEach { ReminderScheduler.cancel(ctx, it.id) }
            repo.replaceAll(contents.habits, contents.entries)
            contents.habits.forEach { ReminderScheduler.schedule(ctx, it) }
            onDone("Restored ${contents.habits.size} habits and ${contents.entries.size} tracked days")
        }
    }

    /** Builds the export file off the main thread, then hands back a shareable Uri. */
    fun export(pdf: Boolean, onReady: (Uri, String) -> Unit) {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                val habits = repo.allHabits()
                val entries = repo.allEntries()
                if (pdf) Exporter.pdf(ctx, habits, entries) to "application/pdf"
                else Exporter.csv(ctx, habits, entries) to "text/csv"
            }
            onReady(result.first, result.second)
        }
    }
}
