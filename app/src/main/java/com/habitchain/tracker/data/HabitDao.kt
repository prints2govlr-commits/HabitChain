package com.habitchain.tracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {

    // ---- Habits ----
    @Query("SELECT * FROM habits WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits ORDER BY sortOrder, id")
    suspend fun allHabits(): List<Habit>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getHabit(id: Long): Habit?

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM habits")
    suspend fun maxSort(): Int

    @Insert
    suspend fun insert(habit: Habit): Long

    @Update
    suspend fun update(habit: Habit)

    @Delete
    suspend fun delete(habit: Habit)

    // ---- Daily entries ----
    @Query("SELECT * FROM entries")
    fun observeEntries(): Flow<List<Entry>>

    @Query("SELECT * FROM entries")
    suspend fun allEntries(): List<Entry>

    @Query("SELECT * FROM entries WHERE habitId = :habitId")
    suspend fun entriesFor(habitId: Long): List<Entry>

    @Query("SELECT * FROM entries WHERE habitId = :habitId AND epochDay = :day")
    suspend fun entry(habitId: Long, day: Long): Entry?

    @Upsert
    suspend fun upsert(entry: Entry)

    @Upsert
    suspend fun upsertAll(entries: List<Entry>)

    @Query("DELETE FROM entries WHERE habitId = :habitId")
    suspend fun deleteEntriesFor(habitId: Long)

    // ---- Restore from backup ----
    @Query("DELETE FROM entries")
    suspend fun deleteAllEntries()

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()

    @Insert
    suspend fun insertHabits(habits: List<Habit>)
}
