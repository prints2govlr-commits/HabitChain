package com.habitchain.tracker.ui.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.habitchain.tracker.domain.Candle
import com.habitchain.tracker.domain.DayMap
import com.habitchain.tracker.domain.stage
import com.habitchain.tracker.ui.theme.MissRed
import com.habitchain.tracker.ui.theme.PartialAmber
import com.habitchain.tracker.ui.theme.SuccessGreen
import com.habitchain.tracker.ui.theme.stageFill
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)

@Composable
private fun AxisLabels(top: String, mid: String, bottom: String) {
    Column(
        Modifier
            .fillMaxHeight()
            .width(36.dp)
            .padding(end = 4.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End
    ) {
        val style = MaterialTheme.typography.labelSmall
        val c = MaterialTheme.colorScheme.onSurfaceVariant
        Text(top, style = style, color = c)
        Text(mid, style = style, color = c)
        Text(bottom, style = style, color = c)
    }
}

// ---------------------------------------------------------------------------
// 1. Trend line
// ---------------------------------------------------------------------------
@Composable
fun TrendLineChart(
    values: List<Float>,
    color: Color,
    startLabel: String,
    endLabel: String,
    modifier: Modifier = Modifier,
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
        ) {
            AxisLabels("100%", "50%", "0%")
            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val w = size.width
                val h = size.height
                listOf(0f, 0.5f, 1f).forEach { f ->
                    val y = h * (1f - f)
                    drawLine(grid, Offset(0f, y), Offset(w, y), 1.dp.toPx(), pathEffect = dash)
                }
                if (values.isEmpty()) return@Canvas
                if (values.size == 1) {
                    drawCircle(color, 4.dp.toPx(), Offset(w / 2f, h * (1f - values[0])))
                    return@Canvas
                }
                val step = w / (values.size - 1)
                val line = Path()
                val area = Path()
                values.forEachIndexed { i, v ->
                    val x = i * step
                    val y = h * (1f - v.coerceIn(0f, 1f))
                    if (i == 0) {
                        line.moveTo(x, y); area.moveTo(x, h); area.lineTo(x, y)
                    } else {
                        line.lineTo(x, y); area.lineTo(x, y)
                    }
                }
                area.lineTo(w, h)
                area.close()
                drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0f))))
                drawPath(
                    line, color,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawCircle(color, 4.dp.toPx(), Offset(w, h * (1f - values.last().coerceIn(0f, 1f))))
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 36.dp, top = 4.dp)
        ) {
            Text(startLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            Text(endLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Donut
// ---------------------------------------------------------------------------
data class Slice(val label: String, val value: Int, val color: Color)

@Composable
fun DonutChart(slices: List<Slice>, centerTop: String, centerBottom: String, modifier: Modifier = Modifier) {
    val total = slices.sumOf { it.value }
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 22.dp.toPx()
                val tl = Offset(stroke / 2f, stroke / 2f)
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(empty, 0f, 360f, false, topLeft = tl, size = arc, style = Stroke(stroke))
                if (total > 0) {
                    var start = -90f
                    slices.forEach { s ->
                        val sweep = 360f * s.value / total
                        if (sweep > 0f) {
                            drawArc(s.color, start, sweep, false, topLeft = tl, size = arc, style = Stroke(stroke))
                        }
                        start += sweep
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(centerTop, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(centerBottom, style = MaterialTheme.typography.labelSmall)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            slices.forEach { s ->
                val pct = if (total == 0) 0 else (s.value * 100f / total).roundToInt()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(s.color)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(s.label, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${s.value} days · $pct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 3. Candlestick (habit momentum, stock-chart style)
// ---------------------------------------------------------------------------
@Composable
fun CandlestickChart(candles: List<Candle>, modifier: Modifier = Modifier) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            AxisLabels("100%", "50%", "0%")
            Canvas(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val w = size.width
                val h = size.height
                fun y(v: Float) = h - (v.coerceIn(0f, 100f) / 100f) * h
                drawLine(grid, Offset(0f, y(50f)), Offset(w, y(50f)), 1.dp.toPx(), pathEffect = dash)
                drawLine(grid, Offset(0f, h), Offset(w, h), 1.dp.toPx())
                // Target baseline = 100 % completion
                drawLine(PartialAmber, Offset(0f, 1.dp.toPx()), Offset(w, 1.dp.toPx()), 1.5.dp.toPx(), pathEffect = dash)
                if (candles.isEmpty()) return@Canvas
                val slot = w / candles.size
                val bodyW = min(slot * 0.6f, 18.dp.toPx())
                val minBody = 2.dp.toPx()
                candles.forEachIndexed { i, c ->
                    val cx = slot * i + slot / 2f
                    val col = if (c.up) SuccessGreen else MissRed
                    drawLine(col, Offset(cx, y(c.high)), Offset(cx, y(c.low)), 1.5.dp.toPx())
                    val top = y(max(c.open, c.close))
                    val bottom = y(min(c.open, c.close))
                    val bodyH = max(bottom - top, minBody)
                    val bodyTop = if (bottom - top < minBody) top - minBody / 2f else top
                    drawRect(col, Offset(cx - bodyW / 2f, bodyTop), Size(bodyW, bodyH))
                }
            }
        }
        if (candles.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 36.dp, top = 4.dp)
            ) {
                Text(candles.first().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(candles.last().label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot(SuccessGreen, "Up: closed ≥ baseline")
            LegendDot(MissRed, "Down: closed below")
        }
        LegendDot(PartialAmber, "Dashed line: 100% target")
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
        Box(
            Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ---------------------------------------------------------------------------
// 4. Contribution heatmap (GitHub style)
// ---------------------------------------------------------------------------
@Composable
fun ContributionHeatmap(
    days: DayMap,
    color: Color,
    endDay: Long,
    totalDays: Int,
    modifier: Modifier = Modifier,
) {
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val startDay = endDay - totalDays + 1
    val startDate = LocalDate.ofEpochDay(startDay)
    val firstSunday = startDay - (startDate.dayOfWeek.value % 7)
    val weeks = ((endDay - firstSunday) / 7 + 1).toInt()

    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val gap = 2.dp
            val labelW = 16.dp
            val cell = ((maxWidth - labelW - gap * (weeks - 1)) / weeks).coerceIn(3.dp, 18.dp)
            Row {
                Column(Modifier.width(labelW)) {
                    listOf("S", "M", "T", "W", "T", "F", "S").forEachIndexed { i, l ->
                        Box(Modifier.height(cell + if (i < 6) gap else 0.dp), contentAlignment = Alignment.CenterStart) {
                            if (cell >= 9.dp && i % 2 == 1) {
                                Text(l, fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                Canvas(
                    Modifier
                        .width(cell * weeks + gap * (weeks - 1))
                        .height(cell * 7 + gap * 6)
                ) {
                    val c = cell.toPx()
                    val g = gap.toPx()
                    for (wk in 0 until weeks) {
                        for (dw in 0 until 7) {
                            val d = firstSunday + wk * 7 + dw
                            if (d < startDay || d > endDay) continue
                            val st = days.stage(d)
                            drawRoundRect(
                                color = if (st == 0) empty else stageFill(color, st),
                                topLeft = Offset(wk * (c + g), dw * (c + g)),
                                size = Size(c, c),
                                cornerRadius = CornerRadius(c * 0.22f)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            (0..3).forEach { s ->
                Box(
                    Modifier
                        .padding(horizontal = 2.dp)
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (s == 0) empty else stageFill(color, s))
                )
            }
            Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------------------
// 5. Day-of-week performance bars
// ---------------------------------------------------------------------------
@Composable
fun DayOfWeekBars(rates: FloatArray, color: Color, modifier: Modifier = Modifier) {
    val names = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val hasData = rates.any { it > 0f }
    val best = rates.indices.maxByOrNull { rates[it] } ?: 0
    val worst = rates.indices.minByOrNull { rates[it] } ?: 0
    val distinct = hasData && rates[best] > rates[worst]
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(170.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            rates.forEachIndexed { i, r ->
                val barColor = when {
                    distinct && i == best -> color
                    distinct && i == worst -> MissRed.copy(alpha = 0.85f)
                    else -> color.copy(alpha = 0.5f)
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "${(r * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (distinct && i == best) FontWeight.Bold else FontWeight.Normal
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.6f)
                                .fillMaxHeight(r.coerceIn(0.02f, 1f))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(barColor)
                        )
                    }
                    Text(names[i], style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                }
            }
        }
        if (distinct) {
            Spacer(Modifier.height(8.dp))
            Text(
                "Strongest: ${names[best]} (${(rates[best] * 100).roundToInt()}%) · " +
                    "Weakest: ${names[worst]} (${(rates[worst] * 100).roundToInt()}%)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 6. Consistency Momentum gauge
// ---------------------------------------------------------------------------
fun momentumLabel(score: Int): String = when {
    score >= 90 -> "Unstoppable"
    score >= 70 -> "Strong momentum"
    score >= 40 -> "Building"
    score > 0 -> "Rebuilding"
    else -> "Not started"
}

fun momentumColor(score: Int): Color = when {
    score >= 70 -> SuccessGreen
    score >= 40 -> PartialAmber
    else -> MissRed
}

@Composable
fun MomentumGauge(score: Int, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val col = momentumColor(score)
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .width(240.dp)
                .height(132.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 20.dp.toPx()
                val d = min(size.width, size.height * 2f) - stroke
                val tl = Offset((size.width - d) / 2f, stroke / 2f)
                val arc = Size(d, d)
                // faint zone bands: red 0-40, amber 40-70, green 70-100
                drawArc(track, 180f, 180f, false, topLeft = tl, size = arc, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(MissRed.copy(alpha = 0.15f), 180f, 72f, false, topLeft = tl, size = arc, style = Stroke(stroke))
                drawArc(PartialAmber.copy(alpha = 0.15f), 252f, 54f, false, topLeft = tl, size = arc, style = Stroke(stroke))
                drawArc(SuccessGreen.copy(alpha = 0.15f), 306f, 54f, false, topLeft = tl, size = arc, style = Stroke(stroke))
                if (score > 0) {
                    drawArc(
                        col, 180f, 180f * score / 100f, false,
                        topLeft = tl, size = arc, style = Stroke(stroke, cap = StrokeCap.Round)
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 4.dp)) {
                Text("$score", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = col)
                Text("/ 100", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(momentumLabel(score), style = MaterialTheme.typography.titleSmall, color = col, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(
            "Blend of 30-day effort (50%), current streak up to 21 days (30%) and 7-day consistency (20%).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

/** Horizontal bar used on the overview ("Percent Successful Days"). */
@Composable
fun PercentBar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(color.copy(alpha = 0.12f))
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(5.dp))
                .background(color)
        )
    }
}
