package com.habitchain.tracker.domain

import com.habitchain.tracker.data.Entry
import com.habitchain.tracker.data.GoalType
import com.habitchain.tracker.data.Habit
import com.habitchain.tracker.ui.theme.HabitPalette
import kotlin.random.Random

/** Starter habits from the brief, optionally with generated history so the charts have data. */
object Samples {

    private fun color(name: String) = HabitPalette.first { it.name == name }.argb

    fun habits(today: Long, withHistory: Boolean): List<Habit> = listOf(
        Habit(
            name = "Read Balance Sheet",
            color = color("Crimson Red"),
            goalType = GoalType.CHALLENGE.name,
            targetDays = 30,
            startEpochDay = if (withHistory) today - 18 else today,
            reflectionPrompt = "What key insight did you learn from today's Balance Sheet?",
            stage1Label = "Assets", stage2Label = "Liabilities", stage3Label = "Ratios done",
            reminderMinutes = 7 * 60,
        ),
        Habit(
            name = "Analyze Cash Flow Statement",
            color = color("Royal Blue"),
            startEpochDay = if (withHistory) today - 75 else today,
            reflectionPrompt = "What caused today's miss, or what did the cash flow reveal?",
            reminderMinutes = 19 * 60,
        ),
        Habit(
            name = "Read Annual Report",
            color = color("Emerald Green"),
            goalType = GoalType.CHALLENGE.name,
            targetDays = 90,
            startEpochDay = if (withHistory) today - 60 else today,
            stage1Label = "10 pages", stage2Label = "20 pages", stage3Label = "30 pages",
        ),
        Habit(
            name = "Daily Book Reading",
            color = color("Amber Yellow"),
            startEpochDay = if (withHistory) today - 75 else today,
            stage1Label = "4 pages", stage2Label = "8 pages", stage3Label = "10 pages",
            reflectionPrompt = "One idea worth remembering from today's reading?",
            reminderMinutes = 21 * 60,
        ),
    )

    /** Plausible random history: mostly completed days with some partials and misses. */
    fun history(habitId: Long, start: Long, end: Long, completeChance: Float, seed: Int): List<Entry> {
        val rnd = Random(seed)
        val out = mutableListOf<Entry>()
        if (start > end) return out
        for (d in start..end) {
            val r = rnd.nextFloat()
            val stage = when {
                r < completeChance -> 3
                r < completeChance + 0.12f -> 2
                r < completeChance + 0.2f -> 1
                else -> 0
            }
            if (stage > 0) out += Entry(habitId, d, stage)
        }
        return out
    }
}
