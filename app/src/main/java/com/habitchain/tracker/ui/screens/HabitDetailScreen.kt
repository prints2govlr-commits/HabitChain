@file:OptIn(ExperimentalMaterial3Api::class)

package com.habitchain.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.habitchain.tracker.data.GoalType
import com.habitchain.tracker.data.Habit
import com.habitchain.tracker.data.goal
import com.habitchain.tracker.data.stageLabel
import com.habitchain.tracker.domain.Stats
import com.habitchain.tracker.domain.Timeframe
import com.habitchain.tracker.ui.AppViewModel
import com.habitchain.tracker.ui.charts.CandlestickChart
import com.habitchain.tracker.ui.charts.ContributionHeatmap
import com.habitchain.tracker.ui.charts.DayOfWeekBars
import com.habitchain.tracker.ui.charts.DonutChart
import com.habitchain.tracker.ui.charts.MomentumGauge
import com.habitchain.tracker.ui.charts.Slice
import com.habitchain.tracker.ui.charts.TrendLineChart
import com.habitchain.tracker.ui.components.DayNoteDialog
import com.habitchain.tracker.ui.components.MonthCalendar
import com.habitchain.tracker.ui.components.SectionCard
import com.habitchain.tracker.ui.components.StatTile
import com.habitchain.tracker.ui.theme.MissRed
import com.habitchain.tracker.ui.theme.PartialAmber
import com.habitchain.tracker.ui.theme.SuccessGreen
import com.habitchain.tracker.ui.theme.stageFill
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private data class LogRow(val day: Long, val stage: Int, val note: String?)

@Composable
fun HabitDetailScreen(
    vm: AppViewModel,
    habitId: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    val index by vm.index.collectAsStateWithLifecycle()
    val habit = habits.firstOrNull { it.id == habitId }

    if (habit == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Habit not found")
                TextButton(onClick = onBack) { Text("Go back") }
            }
        }
        return
    }

    val days = index[habitId] ?: emptyMap()
    val today = Stats.today()
    val color = Color(habit.color)
    var month by remember { mutableStateOf(YearMonth.now()) }
    var tf by rememberSaveable { mutableStateOf(Timeframe.MONTHLY) }
    var heatYear by rememberSaveable { mutableStateOf(false) }
    var noteDay by remember { mutableStateOf<Long?>(null) }

    val all = remember(days, habit, today) { Stats.compute(habit, days, today, Timeframe.ALL) }
    val st = remember(days, habit, today, tf) { Stats.compute(habit, days, today, tf) }
    val start = Stats.rangeStart(habit, tf, today)
    val end = Stats.endDay(habit, today)

    val trend = remember(days, habit, tf, today) {
        Stats.trend(days, habit.startEpochDay, start, end, if (tf == Timeframe.DAILY) 1 else 7)
    }
    val candles = remember(days, habit, tf, today) {
        if (tf == Timeframe.DAILY) Stats.dailyCandles(days, start, end) else Stats.weeklyCandles(days, start, end)
    }
    val dow = remember(days, habit, tf, today) { Stats.dayOfWeek(days, start, end, today) }
    val log = remember(days, habit, tf, today) {
        val rows = mutableListOf<LogRow>()
        var d = end
        while (d >= start) {
            val e = days[d]
            val s = e?.stage ?: 0
            if (!(d == today && s == 0 && e?.note.isNullOrBlank())) rows += LogRow(d, s, e?.note)
            d--
        }
        rows
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(habit.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Edit") }
                }
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding(),
                bottom = pad.calculateBottomPadding() + 24.dp
            )
        ) {
            item { HeaderCard(habit, today, all.currentStreak, all.bestStreak, all.momentum, all.successPct) }

            item {
                SectionCard("Success chain", subtitle = "Tap: 33% → 66% → 100% → reset · Long-press: note") {
                    MonthCalendar(
                        habit = habit,
                        days = days,
                        month = month,
                        today = today,
                        onPrev = { month = month.minusMonths(1) },
                        onNext = { month = month.plusMonths(1) },
                        onTap = { d -> vm.cycle(habit.id, d) },
                        onLongPress = { d -> noteDay = d },
                    )
                    Spacer(Modifier.height(10.dp))
                    StageLegend(habit, color)
                    if (!habit.reflectionPrompt.isNullOrBlank()) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = { noteDay = today }, modifier = Modifier.fillMaxWidth()) {
                            Text("📝 Today's check-in")
                        }
                    }
                }
            }

            item {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Timeframe.entries.forEach { t ->
                        FilterChip(selected = tf == t, onClick = { tf = t }, label = { Text(t.label) })
                    }
                }
            }

            item {
                Column {
                    Row(Modifier.fillMaxWidth()) {
                        StatTile("Successful", "${st.success}", "${st.successPct.roundToInt()}% of days", SuccessGreen, Modifier.weight(1f))
                        StatTile("Partial", "${st.partial}", "${st.partialPct.roundToInt()}% · 33–66%", PartialAmber, Modifier.weight(1f))
                        StatTile("Missed", "${st.missed}", "${st.missedPct.roundToInt()}% of days", MissRed, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth()) {
                        StatTile("Current streak", "${all.currentStreak}", "days in a row", color, Modifier.weight(1f))
                        StatTile("Best streak", "${all.bestStreak}", "days", color, Modifier.weight(1f))
                        StatTile("Tracked", "${st.trackedDays}", tf.label, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                    }
                }
            }

            item {
                SectionCard("1 · Consistency trend", subtitle = if (tf == Timeframe.DAILY) "Daily effort" else "7-day rolling average effort") {
                    if (trend.isEmpty()) EmptyChart() else
                        TrendLineChart(trend, color, Stats.label(start), Stats.label(end))
                }
            }

            item {
                SectionCard("2 · Success vs partial vs missed", subtitle = tf.label) {
                    DonutChart(
                        slices = listOf(
                            Slice("Successful (100%)", st.success, SuccessGreen),
                            Slice("Partial (33–66%)", st.partial, PartialAmber),
                            Slice("Missed", st.missed, MissRed),
                        ),
                        centerTop = "${st.successPct.roundToInt()}%",
                        centerBottom = "success"
                    )
                }
            }

            item {
                SectionCard(
                    "3 · Momentum candlesticks",
                    subtitle = if (tf == Timeframe.DAILY)
                        "Each candle = 1 day. Open = yesterday's effort, close = today's final status, wicks = 3-day peak/low."
                    else
                        "Each candle = 1 week. Open = last week's average (baseline), close = this week's average, wick top = peak day."
                ) {
                    if (candles.isEmpty()) EmptyChart() else CandlestickChart(candles)
                }
            }

            item {
                SectionCard("4 · Effort heatmap", subtitle = if (heatYear) "Last 12 months" else "Last 90 days") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!heatYear, { heatYear = false }, { Text("90 days") })
                        FilterChip(heatYear, { heatYear = true }, { Text("1 year") })
                    }
                    Spacer(Modifier.height(10.dp))
                    ContributionHeatmap(days, color, end, if (heatYear) 364 else 90)
                }
            }

            item {
                SectionCard("5 · Day-of-week performance", subtitle = "Average effort per weekday · ${tf.label}") {
                    DayOfWeekBars(dow, color)
                }
            }

            item {
                SectionCard("6 · Consistency Momentum Score") {
                    MomentumGauge(all.momentum)
                }
            }

            item {
                Text(
                    "History · ${tf.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 12.dp, bottom = 6.dp)
                )
            }
            items(log, key = { it.day }) { row ->
                LogItem(habit, row, color) { noteDay = row.day }
            }
            if (log.isEmpty()) {
                item { Text("No days in this range yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }

    noteDay?.let { day ->
        DayNoteDialog(
            habit = habit,
            day = day,
            entry = days[day],
            onDismiss = { noteDay = null },
            onSave = { s, n -> vm.setEntry(habit.id, day, s, n); noteDay = null }
        )
    }
}

@Composable
private fun HeaderCard(habit: Habit, today: Long, streak: Int, best: Int, momentum: Int, successPct: Float) {
    val color = Color(habit.color)
    Card(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            Modifier
                .background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.7f))))
                .padding(18.dp)
        ) {
            val subtitle = when (habit.goal) {
                GoalType.CHALLENGE -> "${habit.targetDays}-day challenge"
                GoalType.PERSON -> "With ${habit.personName.orEmpty()}"
                GoalType.CONTINUOUS -> "Ongoing habit"
            }
            Text(subtitle, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelLarge)
            Text(
                "Since ${LocalDate.ofEpochDay(habit.startEpochDay).format(DateTimeFormatter.ofPattern("d MMM yyyy"))}",
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                HeaderStat("🔥 $streak", "current streak", Modifier.weight(1f))
                HeaderStat("$best", "best streak", Modifier.weight(1f))
                HeaderStat("${successPct.roundToInt()}%", "success", Modifier.weight(1f))
                HeaderStat("$momentum", "momentum", Modifier.weight(1f))
            }
            if (habit.goal == GoalType.CHALLENGE && habit.targetDays > 0) {
                val day = (today - habit.startEpochDay + 1).toInt().coerceIn(0, habit.targetDays)
                val left = (habit.targetDays - day).coerceAtLeast(0)
                Spacer(Modifier.height(14.dp))
                Text(
                    if (left == 0) "Challenge complete · day ${habit.targetDays} of ${habit.targetDays}"
                    else "Day $day of ${habit.targetDays} · $left days to go",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { day.toFloat() / habit.targetDays },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.3f),
                )
            }
        }
    }
}

@Composable
private fun HeaderStat(value: String, label: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun StageLegend(habit: Habit, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        (1..3).forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(stageFill(color, s))
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    "${s * 33 + if (s == 3) 1 else 0}%: ${habit.stageLabel(s)}",
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun LogItem(habit: Habit, row: LogRow, color: Color, onClick: () -> Unit) {
    val (status, statusColor) = when {
        row.stage >= 3 -> "Completed" to SuccessGreen
        row.stage > 0 -> "Partial · ${habit.stageLabel(row.stage)}" to PartialAmber
        else -> "Missed" to MissRed
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            Modifier
                .padding(top = 2.dp)
                .size(18.dp)
                .clip(CircleShape)
                .background(if (row.stage == 0) MissRed.copy(alpha = 0.2f) else stageFill(color, row.stage))
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row {
                Text(
                    LocalDate.ofEpochDay(row.day).format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy")),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(status, style = MaterialTheme.typography.labelMedium, color = statusColor)
            }
            if (!row.note.isNullOrBlank()) {
                Text(
                    "“${row.note}”",
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyChart() {
    Text(
        "Not enough data yet. Keep tapping your days!",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
