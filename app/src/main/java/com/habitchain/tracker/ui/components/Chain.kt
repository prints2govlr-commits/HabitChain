package com.habitchain.tracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habitchain.tracker.data.Habit
import com.habitchain.tracker.domain.DayMap
import com.habitchain.tracker.domain.Stats
import com.habitchain.tracker.domain.stage
import com.habitchain.tracker.ui.theme.MissRed
import com.habitchain.tracker.ui.theme.PartialAmber
import com.habitchain.tracker.ui.theme.stageFill
import com.habitchain.tracker.ui.theme.textOn
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.min

val WeekdayShort = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")

/**
 * One day circle. 0 taps = grey outline (soft red if missed), 1 tap = 30 % tint,
 * 2 taps = 65 % shade, 3 taps = solid colour. Completed neighbours are joined by a
 * line in the habit's colour, forming the success chain.
 */
@Composable
fun ChainDay(
    label: String,
    stage: Int,
    color: Color,
    chainLeft: Boolean,
    chainRight: Boolean,
    modifier: Modifier = Modifier,
    isToday: Boolean = false,
    isFuture: Boolean = false,
    isMissed: Boolean = false,
    hasNote: Boolean = false,
    circleSize: Dp = 40.dp,
    onTap: () -> Unit = {},
    onLongPress: () -> Unit = {},
) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    val futureFill = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)

    Box(
        modifier = modifier
            .height(circleSize + 8.dp)
            .pointerInput(isFuture) {
                if (!isFuture) detectTapGestures(onTap = { tap() }, onLongPress = { longPress() })
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.matchParentSize()) {
            val r = min(circleSize.toPx(), size.width - 4.dp.toPx()) / 2f
            val c = center
            val chainStroke = 3.dp.toPx()
            if (chainLeft) drawLine(color, Offset(0f, c.y), Offset(c.x - r, c.y), chainStroke)
            if (chainRight) drawLine(color, Offset(c.x + r, c.y), Offset(size.width, c.y), chainStroke)
            when {
                isFuture -> drawCircle(futureFill, r, c)
                stage == 0 && isMissed -> drawCircle(MissRed.copy(alpha = 0.16f), r, c)
                stage == 0 -> drawCircle(outline, r - 1.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
                else -> {
                    drawCircle(stageFill(color, stage), r, c)
                    drawCircle(color, r - 1.dp.toPx(), c, style = Stroke(2.dp.toPx()))
                }
            }
            if (isToday) drawCircle(color, r + 3.dp.toPx(), c, style = Stroke(1.2.dp.toPx()))
            if (hasNote) {
                val p = Offset(c.x + r * 0.72f, c.y - r * 0.72f)
                drawCircle(Color.White, 4.5.dp.toPx(), p)
                drawCircle(PartialAmber, 3.dp.toPx(), p)
            }
        }
        Text(
            text = label,
            fontSize = if (circleSize < 36.dp) 11.sp else 13.sp,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = when {
                isFuture -> onSurface.copy(alpha = 0.35f)
                stage == 0 && isMissed -> MissRed
                else -> textOn(color, stage, onSurface)
            }
        )
    }
}

@Composable
fun WeekdayHeader(modifier: Modifier = Modifier, short: Boolean = false) {
    Row(modifier.fillMaxWidth()) {
        WeekdayShort.forEach {
            Text(
                if (short) it.take(1) else it,
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** HabitBull-style month grid with the success chain in the habit's own colour. */
@Composable
fun MonthCalendar(
    habit: Habit,
    days: DayMap,
    month: YearMonth,
    today: Long,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onTap: (Long) -> Unit,
    onLongPress: (Long) -> Unit,
) {
    val color = Color(habit.color)
    val end = Stats.endDay(habit, today)
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value % 7
    val len = month.lengthOfMonth()
    val rows = (offset + len + 6) / 7

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
            }
            Text(
                month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium
            )
            IconButton(onClick = onNext) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
            }
        }
        WeekdayHeader(Modifier.padding(bottom = 4.dp))
        for (r in 0 until rows) {
            Row(Modifier.fillMaxWidth()) {
                for (c in 0 until 7) {
                    val dayNum = r * 7 + c - offset + 1
                    if (dayNum in 1..len) {
                        val d = first.plusDays((dayNum - 1).toLong()).toEpochDay()
                        val st = days.stage(d)
                        ChainDay(
                            label = "$dayNum",
                            stage = st,
                            color = color,
                            chainLeft = st >= 3 && days.stage(d - 1) >= 3,
                            chainRight = st >= 3 && days.stage(d + 1) >= 3,
                            modifier = Modifier.weight(1f),
                            isToday = d == today,
                            isFuture = d > today,
                            isMissed = st == 0 && d < today && d >= habit.startEpochDay && d <= end,
                            hasNote = !days[d]?.note.isNullOrBlank(),
                            onTap = { onTap(d) },
                            onLongPress = { onLongPress(d) },
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** A row of 7 linked days (used on the home cards and the weekly grid). */
@Composable
fun WeekChain(
    habit: Habit,
    days: DayMap,
    firstDay: Long,
    today: Long,
    circleSize: Dp,
    onTap: (Long) -> Unit,
    onLongPress: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = Color(habit.color)
    val end = Stats.endDay(habit, today)
    Row(modifier.fillMaxWidth()) {
        for (i in 0 until 7) {
            val d = firstDay + i
            val st = days.stage(d)
            ChainDay(
                label = LocalDate.ofEpochDay(d).dayOfMonth.toString(),
                stage = st,
                color = color,
                chainLeft = st >= 3 && days.stage(d - 1) >= 3,
                chainRight = st >= 3 && days.stage(d + 1) >= 3,
                modifier = Modifier.weight(1f),
                isToday = d == today,
                isFuture = d > today,
                isMissed = st == 0 && d < today && d >= habit.startEpochDay && d <= end,
                hasNote = !days[d]?.note.isNullOrBlank(),
                circleSize = circleSize,
                onTap = { onTap(d) },
                onLongPress = { onLongPress(d) },
            )
        }
    }
}
