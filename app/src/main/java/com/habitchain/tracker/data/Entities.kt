package com.habitchain.tracker.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** The three goal types a habit can have. */
enum class GoalType { CONTINUOUS, CHALLENGE, PERSON }

/**
 * One habit. Dates are stored as epoch days (LocalDate.toEpochDay()) so the
 * database is time-zone safe and day arithmetic is just +1 / -1.
 */
@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** ARGB colour chosen in the colour picker. Drives accent bar, rings, chains and charts. */
    val color: Int,
    val goalType: String = GoalType.CONTINUOUS.name,
    /** Only for CHALLENGE habits: 25, 30, 40, 90 ... days. */
    val targetDays: Int = 0,
    /** Only for PERSON habits: who the habit is done with / for. */
    val personName: String? = null,
    val startEpochDay: Long,
    /** Daily check-in question, e.g. "What key insight did you learn today?" */
    val reflectionPrompt: String? = null,
    /** Optional meaning of each tap, e.g. "4 pages", "8 pages", "10 pages". */
    val stage1Label: String? = null,
    val stage2Label: String? = null,
    val stage3Label: String? = null,
    val reminderEnabled: Boolean = false,
    /** Reminder time as minutes after midnight (20:00 = 1200). */
    val reminderMinutes: Int = 20 * 60,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
)

val Habit.goal: GoalType
    get() = runCatching { GoalType.valueOf(goalType) }.getOrDefault(GoalType.CONTINUOUS)

fun Habit.stageLabel(stage: Int): String = when (stage) {
    1 -> stage1Label?.takeIf { it.isNotBlank() } ?: "33%"
    2 -> stage2Label?.takeIf { it.isNotBlank() } ?: "66%"
    3 -> stage3Label?.takeIf { it.isNotBlank() } ?: "100%"
    else -> "Not done"
}

/**
 * One day of one habit. stage: 0 = not done, 1 = 33 %, 2 = 66 %, 3 = 100 % (completed).
 */
@Entity(
    tableName = "entries",
    primaryKeys = ["habitId", "epochDay"],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId")]
)
data class Entry(
    val habitId: Long,
    val epochDay: Long,
    val stage: Int = 0,
    val note: String? = null,
)
