package com.habitchain.tracker.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class HabitRepository(private val db: AppDatabase) {

    private val dao = db.dao()

    val habits: Flow<List<Habit>> = dao.observeHabits()
    val entries: Flow<List<Entry>> = dao.observeEntries()

    /** Serialises taps so rapid 1-2-3 taps never lose a step. */
    private val tapLock = Mutex()

    suspend fun getHabit(id: Long): Habit? = dao.getHabit(id)
    suspend fun allHabits(): List<Habit> = dao.allHabits()
    suspend fun allEntries(): List<Entry> = dao.allEntries()

    suspend fun save(habit: Habit): Long =
        if (habit.id == 0L) {
            dao.insert(habit.copy(sortOrder = dao.maxSort() + 1))
        } else {
            dao.update(habit); habit.id
        }

    suspend fun delete(habit: Habit) {
        dao.deleteEntriesFor(habit.id)
        dao.delete(habit)
    }

    /** One tap: 0 -> 33 % -> 66 % -> 100 % -> back to 0. Notes are kept. */
    suspend fun cycleStage(habitId: Long, day: Long) = tapLock.withLock {
        val current = dao.entry(habitId, day)
        val next = ((current?.stage ?: 0) + 1) % 4
        dao.upsert(Entry(habitId, day, next, current?.note))
        extendStartIfNeeded(habitId, day)
    }

    suspend fun setEntry(habitId: Long, day: Long, stage: Int, note: String?) = tapLock.withLock {
        dao.upsert(Entry(habitId, day, stage.coerceIn(0, 3), note?.trim()?.takeIf { it.isNotEmpty() }))
        extendStartIfNeeded(habitId, day)
    }

    suspend fun insertEntries(entries: List<Entry>) = dao.upsertAll(entries)

    /** Replaces everything with a backup in one transaction: all of it lands, or none of it. */
    suspend fun replaceAll(habits: List<Habit>, entries: List<Entry>) = tapLock.withLock {
        db.withTransaction {
            dao.deleteAllEntries()
            dao.deleteAllHabits()
            dao.insertHabits(habits)
            dao.upsertAll(entries)
        }
    }

    /** Back-filling a day before the habit's start date moves the start date back. */
    private suspend fun extendStartIfNeeded(habitId: Long, day: Long) {
        val h = dao.getHabit(habitId) ?: return
        if (day < h.startEpochDay) dao.update(h.copy(startEpochDay = day))
    }
}
