@file:OptIn(ExperimentalMaterial3Api::class)

package com.habitchain.tracker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.habitchain.tracker.data.GoalType
import com.habitchain.tracker.data.Habit
import com.habitchain.tracker.data.goal
import com.habitchain.tracker.domain.DayMap
import com.habitchain.tracker.domain.HabitStats
import com.habitchain.tracker.domain.Stats
import com.habitchain.tracker.domain.Timeframe
import com.habitchain.tracker.domain.stage
import com.habitchain.tracker.ui.AppViewModel
import com.habitchain.tracker.ui.components.DayNoteDialog
import com.habitchain.tracker.ui.components.ExportMenu
import com.habitchain.tracker.ui.components.PersonFilterRow
import com.habitchain.tracker.ui.components.WeekChain
import com.habitchain.tracker.ui.components.rememberBackupActions
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    bottomBar: @Composable () -> Unit,
) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    val index by vm.index.collectAsStateWithLifecycle()
    val filter by vm.personFilter.collectAsStateWithLifecycle()
    val today = Stats.today()
    val persons = remember(habits) {
        habits.mapNotNull { it.personName?.takeIf { p -> p.isNotBlank() } }.distinct().sorted()
    }
    val shown = vm.filtered(habits, filter)
    var noteFor by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    val backups = rememberBackupActions(vm)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("HabitChain", fontWeight = FontWeight.Bold)
                        Text(
                            LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = { ExportMenu(vm) }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) { Icon(Icons.Filled.Add, contentDescription = "Add habit") }
        },
        bottomBar = bottomBar,
        containerColor = MaterialTheme.colorScheme.background
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding() + 4.dp,
                bottom = pad.calculateBottomPadding() + 88.dp
            )
        ) {
            if (habits.isEmpty()) {
                item { EmptyState(onAdd = onAdd, onSamples = vm::addSamples, onRestore = backups.restore) }
            } else {
                item { PersonFilterRow(persons, filter, vm::setFilter) }
                item { TodaySummary(shown, index, today) }
                item {
                    Text(
                        "Tap a circle: 33% → 66% → 100% → reset. Long-press for a note.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
                items(shown, key = { it.id }) { h ->
                    HabitCard(
                        habit = h,
                        days = index[h.id] ?: emptyMap(),
                        today = today,
                        onOpen = { onOpen(h.id) },
                        onEdit = { onEdit(h.id) },
                        onTap = { d -> vm.cycle(h.id, d) },
                        onLongPress = { d -> noteFor = h.id to d },
                    )
                }
            }
        }
    }

    noteFor?.let { (habitId, day) ->
        val habit = habits.firstOrNull { it.id == habitId }
        if (habit != null) {
            DayNoteDialog(
                habit = habit,
                day = day,
                entry = index[habitId]?.get(day),
                onDismiss = { noteFor = null },
                onSave = { s, n -> vm.setEntry(habitId, day, s, n); noteFor = null }
            )
        }
    }
}

@Composable
private fun TodaySummary(habits: List<Habit>, index: Map<Long, DayMap>, today: Long) {
    val active = habits.filter { Stats.isActive(it, today) }
    if (active.isEmpty()) return
    val done = active.count { (index[it.id] ?: emptyMap()).stage(today) >= 3 }
    val effort = active.sumOf { (index[it.id] ?: emptyMap()).stage(today) } / (active.size * 3f)
    Card(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Today", style = MaterialTheme.typography.labelLarge)
                Text(
                    "$done of ${active.size} habits complete",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { effort },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                )
            }
            Spacer(Modifier.width(16.dp))
            Text(
                "${(effort * 100).roundToInt()}%",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

fun habitSubtitle(h: Habit, today: Long, stats: HabitStats): String = when (h.goal) {
    GoalType.CHALLENGE -> {
        val day = (today - h.startEpochDay + 1).toInt()
        if (day > h.targetDays) "🏁 ${h.targetDays}-day challenge finished · ${stats.success}/${h.targetDays} days"
        else "🎯 Day ${day.coerceAtLeast(1)} of ${h.targetDays} · ${h.targetDays - day} days left"
    }
    GoalType.PERSON -> "👤 With ${h.personName.orEmpty()} · best ${stats.bestStreak}"
    GoalType.CONTINUOUS -> "∞ Ongoing · best streak ${stats.bestStreak}"
}

@Composable
private fun HabitCard(
    habit: Habit,
    days: DayMap,
    today: Long,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onTap: (Long) -> Unit,
    onLongPress: (Long) -> Unit,
) {
    val color = Color(habit.color)
    val stats = remember(days, habit, today) { Stats.compute(habit, days, today, Timeframe.ALL) }
    val firstDay = today - 6

    Card(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .drawBehind { drawRect(color, size = Size(6.dp.toPx(), size.height)) }
                .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        habit.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        habitSubtitle(habit, today, stats),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "🔥 ${stats.currentStreak}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = color
                    )
                    Text(
                        "${stats.successPct.roundToInt()}% success",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Filled.Settings, contentDescription = "Edit habit", tint = color)
                }
            }
            Spacer(Modifier.height(6.dp))
            WeekdayLabels(firstDay)
            WeekChain(
                habit = habit,
                days = days,
                firstDay = firstDay,
                today = today,
                circleSize = 34.dp,
                onTap = onTap,
                onLongPress = onLongPress,
            )
            val progress = when {
                habit.goal == GoalType.CHALLENGE && habit.targetDays > 0 ->
                    ((today - habit.startEpochDay + 1).toFloat() / habit.targetDays).coerceIn(0f, 1f)
                else -> stats.successPct / 100f
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = color,
                trackColor = color.copy(alpha = 0.15f),
            )
        }
    }
}

@Composable
private fun WeekdayLabels(firstDay: Long) {
    Row(Modifier.fillMaxWidth()) {
        for (i in 0 until 7) {
            val name = LocalDate.ofEpochDay(firstDay + i).dayOfWeek.name.take(1)
            Text(
                name,
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyState(onAdd: () -> Unit, onSamples: (Boolean) -> Unit, onRestore: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("🔗", style = MaterialTheme.typography.displayMedium)
        Text("Build your first success chain", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "Create a habit, pick its colour, and tap each day up to three times as you make progress.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(onClick = onAdd) { Text("Create a habit") }
        OutlinedButton(onClick = { onSamples(false) }) { Text("Add 4 starter habits (Balance Sheet, Cash Flow…)") }
        TextButton(onClick = { onSamples(true) }) { Text("Explore with demo history") }
        TextButton(onClick = onRestore) { Text("Restore from a backup file") }
    }
}
