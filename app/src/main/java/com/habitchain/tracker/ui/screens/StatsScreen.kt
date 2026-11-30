@file:OptIn(ExperimentalMaterial3Api::class)

package com.habitchain.tracker.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.habitchain.tracker.domain.Stats
import com.habitchain.tracker.domain.Timeframe
import com.habitchain.tracker.ui.AppViewModel
import com.habitchain.tracker.ui.charts.PercentBar
import com.habitchain.tracker.ui.charts.TrendLineChart
import com.habitchain.tracker.ui.charts.momentumColor
import com.habitchain.tracker.ui.components.ExportMenu
import com.habitchain.tracker.ui.components.PersonFilterRow
import com.habitchain.tracker.ui.components.SectionCard
import kotlin.math.max
import kotlin.math.roundToInt

/** Overview across all habits, modelled on HabitBull's "Percent Successful Days" screen. */
@Composable
fun StatsScreen(vm: AppViewModel, onOpen: (Long) -> Unit, bottomBar: @Composable () -> Unit) {
    val habits by vm.habits.collectAsStateWithLifecycle()
    val index by vm.index.collectAsStateWithLifecycle()
    val filter by vm.personFilter.collectAsStateWithLifecycle()
    var tf by rememberSaveable { mutableStateOf(Timeframe.MONTHLY) }
    val today = Stats.today()
    val shown = vm.filtered(habits, filter)
    val persons = habits.mapNotNull { it.personName?.takeIf { p -> p.isNotBlank() } }.distinct().sorted()

    val rows = remember(shown, index, tf, today) {
        shown.map { h -> h to Stats.compute(h, index[h.id] ?: emptyMap(), today, tf) }
    }
    val overallDays = if (tf.days == 0) 365 else tf.days
    val overallStart = today - overallDays + 1
    val earliest = shown.minOfOrNull { it.startEpochDay } ?: today
    val trendStart = max(overallStart, earliest)
    val overall = remember(shown, index, tf, today) { Stats.overallTrend(shown, index, trendStart, today) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Statistics", fontWeight = FontWeight.Bold) },
                actions = { ExportMenu(vm) }
            )
        },
        bottomBar = bottomBar,
        containerColor = MaterialTheme.colorScheme.background
    ) { pad ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = pad.calculateTopPadding(),
                bottom = pad.calculateBottomPadding() + 16.dp
            )
        ) {
            item { PersonFilterRow(persons, filter, vm::setFilter) }
            item {
                Row(
                    Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Timeframe.entries.forEach { t ->
                        FilterChip(selected = tf == t, onClick = { tf = t }, label = { Text(t.label) })
                    }
                }
            }

            if (shown.isEmpty()) {
                item {
                    Text(
                        "Add habits to see statistics.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
                return@LazyColumn
            }

            item {
                SectionCard("Percent successful days", subtitle = tf.label) {
                    rows.forEach { (h, s) ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(h.id) }
                                .padding(vertical = 5.dp)
                        ) {
                            Row {
                                Text(
                                    h.name,
                                    color = Color(h.color),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("${s.successPct.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                            }
                            Spacer(Modifier.height(3.dp))
                            PercentBar(s.successPct / 100f, Color(h.color))
                        }
                    }
                }
            }

            item {
                SectionCard("Overall daily score", subtitle = "Average effort across habits (100% = everything fully done)") {
                    TrendLineChart(
                        overall,
                        MaterialTheme.colorScheme.primary,
                        Stats.label(trendStart),
                        Stats.label(today)
                    )
                }
            }

            item {
                SectionCard("Habit table", subtitle = "Tap a habit for its full dashboard") {
                    Row(Modifier.fillMaxWidth()) {
                        HeaderCell("Habit", Modifier.weight(1f), TextAlign.Start)
                        HeaderCell("Streak", Modifier.width(52.dp))
                        HeaderCell("Max", Modifier.width(44.dp))
                        HeaderCell("Success", Modifier.width(60.dp))
                        HeaderCell("Score", Modifier.width(48.dp))
                    }
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    rows.forEach { (h, s) ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onOpen(h.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                h.name,
                                color = Color(h.color),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Cell("${s.currentStreak}", Modifier.width(52.dp))
                            Cell("${s.bestStreak}", Modifier.width(44.dp))
                            Cell("${"%.1f".format(s.successPct)}%", Modifier.width(60.dp))
                            Text(
                                "${s.momentum}",
                                modifier = Modifier.width(48.dp),
                                textAlign = TextAlign.End,
                                color = momentumColor(s.momentum),
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            if (persons.isNotEmpty()) {
                item {
                    SectionCard("People", subtitle = "Habits you do with or for someone") {
                        persons.forEach { p ->
                            val theirs = rows.filter { it.first.personName == p }
                            val all = habits.filter { it.personName == p }
                            val tracked = theirs.sumOf { it.second.trackedDays }
                            val success = theirs.sumOf { it.second.success }
                            val pct = if (tracked == 0) 0 else success * 100 / tracked
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.setFilter(p) }
                                    .padding(vertical = 6.dp)
                            ) {
                                Text("👤 $p", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${all.size} habit${if (all.size == 1) "" else "s"} · $pct% success",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier, align: TextAlign = TextAlign.End) {
    Text(
        text,
        modifier = modifier,
        textAlign = align,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun Cell(text: String, modifier: Modifier) {
    Text(text, modifier = modifier, textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium)
}
