@file:OptIn(ExperimentalMaterial3Api::class)

package com.habitchain.tracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.habitchain.tracker.domain.Stats
import com.habitchain.tracker.domain.effort
import com.habitchain.tracker.ui.AppViewModel
import com.habitchain.tracker.ui.components.DayNoteDialog
import com.habitchain.tracker.ui.components.PersonFilterRow
import com.habitchain.tracker.ui.components.WeekChain
import com.habitchain.tracker.ui.components.WeekdayHeader
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Multi-habit week grid: every habit's chain in its own colour, stacked for comparison. */
@Composable
fun WeeklyScreen(vm: AppViewModel, onOpen: (Long) -> Unit, bottomBar: @Composable () -> Unit) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    val index by vm.index.collectAsStateWithLifecycle()
    val filter by vm.personFilter.collectAsStateWithLifecycle()
    var weekOffset by rememberSaveable { mutableStateOf(0) }
    var noteFor by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    val todayDate = LocalDate.now()
    val today = todayDate.toEpochDay()
    val weekStartDate = todayDate.minusDays((todayDate.dayOfWeek.value % 7).toLong()).plusWeeks(weekOffset.toLong())
    val weekStart = weekStartDate.toEpochDay()
    val shown = vm.filtered(habits, filter)
    val persons = habits.mapNotNull { it.personName?.takeIf { p -> p.isNotBlank() } }.distinct().sorted()

    // Overall % for the week: average effort across habits and the days that have happened.
    var sum = 0f
    var n = 0
    for (h in shown) {
        val days = index[h.id] ?: emptyMap()
        for (i in 0 until 7) {
            val d = weekStart + i
            if (d > today || d < h.startEpochDay || d > Stats.endDay(h, today)) continue
            sum += days.effort(d); n++
        }
    }
    val weekPct = if (n == 0) 0 else (sum / n * 100).roundToInt()
    val fmt = DateTimeFormatter.ofPattern("d MMM")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("All habits", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text("$weekPct%", fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = bottomBar,
        containerColor = MaterialTheme.colorScheme.background
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp,
                top = pad.calculateTopPadding() + 4.dp,
                bottom = pad.calculateBottomPadding() + 16.dp
            )
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { weekOffset-- }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous week")
                    }
                    Text(
                        "${weekStartDate.format(fmt)} – ${weekStartDate.plusDays(6).format(fmt)} ${weekStartDate.plusDays(6).year}",
                        Modifier
                            .weight(1f)
                            .clickable { weekOffset = 0 },
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium
                    )
                    IconButton(onClick = { weekOffset++ }, enabled = weekOffset < 0) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week")
                    }
                }
            }
            item { PersonFilterRow(persons, filter, vm::setFilter) }
            item { WeekdayHeader(Modifier.padding(vertical = 4.dp)) }
            items(shown, key = { it.id }) { h ->
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(
                        h.name,
                        color = Color(h.color),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(h.id) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    WeekChain(
                        habit = h,
                        days = index[h.id] ?: emptyMap(),
                        firstDay = weekStart,
                        today = today,
                        circleSize = 40.dp,
                        onTap = { d -> vm.cycle(h.id, d) },
                        onLongPress = { d -> noteFor = h.id to d },
                    )
                }
            }
            if (shown.isEmpty()) {
                item {
                    Text(
                        "No habits yet. Add one from the Habits tab.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                onSave = { s, note -> vm.setEntry(habitId, day, s, note); noteFor = null }
            )
        }
    }
}
