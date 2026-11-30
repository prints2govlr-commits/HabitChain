package com.habitchain.tracker.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.habitchain.tracker.data.AppDatabase
import com.habitchain.tracker.data.GoalType
import com.habitchain.tracker.data.Habit
import com.habitchain.tracker.data.goal
import com.habitchain.tracker.data.stageLabel
import com.habitchain.tracker.domain.Stats
import com.habitchain.tracker.domain.stage

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    companion object {
        const val KEY_HABIT = "habit_id"
        const val GUARD_ID = -1L
        private const val GUARD_NOTIFICATION = 900_000
    }

    override suspend fun doWork(): Result {
        val dao = AppDatabase.get(applicationContext).dao()
        val habitId = inputData.getLong(KEY_HABIT, GUARD_ID)
        val today = Stats.today()

        if (habitId == GUARD_ID) {
            // Evening streak guard: list every habit whose streak breaks at midnight.
            val atRisk = dao.allHabits()
                .filter { Stats.isActive(it, today) }
                .mapNotNull { h ->
                    val days = dao.entriesFor(h.id).associateBy { it.epochDay }
                    val streak = Stats.currentStreak(days, today)
                    if (days.stage(today) < 3 && streak >= 2) h to streak else null
                }
            if (atRisk.isNotEmpty()) {
                val lines = atRisk.joinToString("\n") { (h, s) -> "• ${h.name}: $s-day chain" }
                ReminderScheduler.post(
                    applicationContext, GUARD_NOTIFICATION,
                    "⚠️ Streak at risk tonight",
                    "Finish these before midnight to keep the chain connected:\n$lines",
                    habitId = atRisk.singleOrNull()?.first?.id,
                    color = atRisk.first().first.color
                )
            }
            return Result.success()
        }

        val habit = dao.getHabit(habitId) ?: return Result.success()
        if (!habit.reminderEnabled || !Stats.isActive(habit, today)) return Result.success()
        val days = dao.entriesFor(habit.id).associateBy { it.epochDay }
        val todayStage = days.stage(today)
        if (todayStage >= 3) return Result.success() // already done, no nagging

        val (title, body) = message(habit, todayStage, Stats.currentStreak(days, today), today)
        ReminderScheduler.post(applicationContext, habit.id.toInt(), title, body, habit.id, habit.color)
        return Result.success()
    }

    /** Builds a reminder that adapts to the streak and today's progress. */
    private fun message(h: Habit, todayStage: Int, streak: Int, today: Long): Pair<String, String> {
        val challenge = if (h.goal == GoalType.CHALLENGE && h.targetDays > 0) {
            val day = (today - h.startEpochDay + 1).toInt()
            " (Day $day of ${h.targetDays})"
        } else ""
        val title = when {
            todayStage in 1..2 -> "${h.name}: ${todayStage * 33}% done"
            streak >= 7 -> "🔥 $streak days strong: ${h.name}"
            streak >= 1 -> "🔗 Keep the chain: ${h.name}"
            else -> "⏰ Time for ${h.name}"
        } + challenge
        val main = when {
            todayStage in 1..2 ->
                "You're at ${h.stageLabel(todayStage)}. Reach ${h.stageLabel(3)} to connect today to your chain."
            streak >= 21 -> "$streak days in a row. This is who you are now. Don't break it today."
            streak >= 7 -> "A $streak-day chain is worth protecting. One session keeps it alive."
            streak >= 1 -> "You've done $streak day${if (streak > 1) "s" else ""} in a row. Make it ${streak + 1}."
            else -> "Start small: even ${h.stageLabel(1)} counts as progress today."
        }
        val prompt = h.reflectionPrompt?.takeIf { it.isNotBlank() }?.let { "\n\n📝 $it" } ?: ""
        return title to (main + prompt)
    }
}
