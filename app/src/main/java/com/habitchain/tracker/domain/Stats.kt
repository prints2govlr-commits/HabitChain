package com.habitchain.tracker.domain

import com.habitchain.tracker.data.Entry
import com.habitchain.tracker.data.GoalType
import com.habitchain.tracker.data.Habit
import com.habitchain.tracker.data.goal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min

/** All entries of one habit, keyed by epoch day. */
typealias DayMap = Map<Long, Entry>

fun DayMap.stage(day: Long): Int = this[day]?.stage ?: 0
fun DayMap.effort(day: Long): Float = stage(day) / 3f

/** Report windows offered on the detail and stats screens. */
enum class Timeframe(val label: String, val days: Int) {
    DAILY("Daily · 14d", 14),
    MONTHLY("Monthly", 30),
    QUARTER("90-Day", 90),
    ALL("All time", 0),
}

data class HabitStats(
    val trackedDays: Int,
    val success: Int,
    val partial: Int,
    val missed: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val momentum: Int,
) {
    val successPct: Float get() = pct(success)
    val partialPct: Float get() = pct(partial)
    val missedPct: Float get() = pct(missed)
    private fun pct(n: Int) = if (trackedDays == 0) 0f else n * 100f / trackedDays
}

data class Candle(
    val label: String,
    val open: Float,
    val close: Float,
    val high: Float,
    val low: Float,
) {
    val up: Boolean get() = close >= open
}

object Stats {

    private val shortDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")

    fun today(): Long = LocalDate.now().toEpochDay()

    fun label(day: Long): String = LocalDate.ofEpochDay(day).format(shortDate)

    /** Sunday = 0 … Saturday = 6 */
    fun weekdayIndex(day: Long): Int = LocalDate.ofEpochDay(day).dayOfWeek.value % 7

    /** Last day that counts: today, or the final day of a finished challenge. */
    fun endDay(h: Habit, today: Long): Long =
        if (h.goal == GoalType.CHALLENGE && h.targetDays > 0)
            min(today, h.startEpochDay + h.targetDays - 1)
        else today

    fun isActive(h: Habit, today: Long): Boolean =
        !h.archived && today >= h.startEpochDay &&
            (h.goal != GoalType.CHALLENGE || h.targetDays <= 0 || today <= h.startEpochDay + h.targetDays - 1)

    fun rangeStart(h: Habit, tf: Timeframe, today: Long): Long =
        if (tf.days == 0) h.startEpochDay else max(h.startEpochDay, endDay(h, today) - tf.days + 1)

    fun compute(h: Habit, days: DayMap, today: Long, tf: Timeframe = Timeframe.ALL): HabitStats {
        val start = rangeStart(h, tf, today)
        val end = endDay(h, today)
        var success = 0
        var partial = 0
        var missed = 0
        var d = start
        while (d <= end) {
            val s = days.stage(d)
            when {
                s >= 3 -> success++
                s > 0 -> partial++
                d < today -> missed++
                // today with no taps yet is "pending", not missed
            }
            d++
        }
        return HabitStats(
            trackedDays = success + partial + missed,
            success = success,
            partial = partial,
            missed = missed,
            currentStreak = currentStreak(days, today),
            bestStreak = bestStreak(days),
            momentum = momentum(h, days, today),
        )
    }

    /** Consecutive 100 % days ending today (or yesterday, if today isn't finished yet). */
    fun currentStreak(days: DayMap, today: Long): Int {
        var d = if (days.stage(today) >= 3) today else today - 1
        var n = 0
        while (days.stage(d) >= 3) {
            n++; d--
        }
        return n
    }

    fun bestStreak(days: DayMap): Int {
        val done = days.values.filter { it.stage >= 3 }.map { it.epochDay }.sorted()
        var best = 0
        var run = 0
        var prev = Long.MIN_VALUE
        for (d in done) {
            run = if (d == prev + 1) run + 1 else 1
            best = max(best, run)
            prev = d
        }
        return best
    }

    /**
     * Consistency Momentum Score, 0–100:
     *   50 % — average effort over the last 30 days (partial taps count partially)
     *   30 % — current streak, maxing out at 21 days
     *   20 % — share of the last 7 days with any progress at all
     */
    fun momentum(h: Habit, days: DayMap, today: Long): Int {
        val end = endDay(h, today)
        val start30 = max(h.startEpochDay, end - 29)
        if (start30 > end) return 0
        var sum = 0f
        var n = 0
        for (d in start30..end) {
            if (d == today && days.stage(d) == 0) continue
            sum += days.effort(d); n++
        }
        val effort = if (n == 0) 0f else sum / n

        val start7 = max(h.startEpochDay, end - 6)
        var active = 0
        var n7 = 0
        for (d in start7..end) {
            if (d == today && days.stage(d) == 0) continue
            n7++
            if (days.stage(d) > 0) active++
        }
        val consistency = if (n7 == 0) 0f else active.toFloat() / n7
        val streak = min(currentStreak(days, today) / 21f, 1f)
        return ((effort * 0.5f + streak * 0.3f + consistency * 0.2f) * 100f).toInt().coerceIn(0, 100)
    }

    /** Effort (0..1) per day, smoothed with a rolling window. window = 1 gives raw daily values. */
    fun trend(days: DayMap, habitStart: Long, start: Long, end: Long, window: Int): List<Float> {
        if (start > end) return emptyList()
        return (start..end).map { d ->
            var sum = 0f
            var n = 0
            for (k in 0 until window) {
                val day = d - k
                if (day < habitStart) break
                sum += days.effort(day); n++
            }
            if (n == 0) 0f else sum / n
        }
    }

    /** Average effort per weekday, Sunday first. */
    fun dayOfWeek(days: DayMap, start: Long, end: Long, today: Long): FloatArray {
        val sum = FloatArray(7)
        val cnt = IntArray(7)
        if (start <= end) {
            for (d in start..end) {
                if (d == today && days.stage(d) == 0) continue
                val i = weekdayIndex(d)
                sum[i] += days.effort(d); cnt[i]++
            }
        }
        return FloatArray(7) { if (cnt[it] == 0) 0f else sum[it] / cnt[it] }
    }

    /**
     * Daily candles: open = yesterday's effort (the baseline to beat), close = today's
     * final status, wicks = highest / lowest effort over the last 3 days.
     */
    fun dailyCandles(days: DayMap, start: Long, end: Long): List<Candle> {
        if (start > end) return emptyList()
        return (start..end).map { d ->
            val a = days.effort(d - 2) * 100f
            val b = days.effort(d - 1) * 100f
            val c = days.effort(d) * 100f
            Candle(label(d), open = b, close = c, high = maxOf(a, b, c), low = minOf(a, b, c))
        }
    }

    /**
     * Weekly candles: open = previous week's average (baseline), close = this week's
     * average, high = best day (peak effort), low = weakest day.
     */
    fun weeklyCandles(days: DayMap, start: Long, end: Long): List<Candle> {
        val out = mutableListOf<Candle>()
        var ws = start
        var prevAvg: Float? = null
        while (ws <= end) {
            val we = min(end, ws + (6 - weekdayIndex(ws)))
            val vals = (ws..we).map { days.effort(it) * 100f }
            val avg = vals.average().toFloat()
            val open = prevAvg ?: vals.first()
            out += Candle(
                label(ws),
                open = open,
                close = avg,
                high = maxOf(vals.max(), open, avg),
                low = minOf(vals.min(), open, avg),
            )
            prevAvg = avg
            ws = we + 1
        }
        return out
    }

    /** Average effort across all habits that were running on each day. */
    fun overallTrend(habits: List<Habit>, index: Map<Long, DayMap>, start: Long, end: Long): List<Float> {
        if (start > end) return emptyList()
        return (start..end).map { d ->
            var sum = 0f
            var n = 0
            for (h in habits) {
                if (d < h.startEpochDay || d > endDay(h, end)) continue
                sum += (index[h.id] ?: emptyMap()).effort(d); n++
            }
            if (n == 0) 0f else sum / n
        }
    }
}
