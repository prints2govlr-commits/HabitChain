package com.habitchain.tracker.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.habitchain.tracker.data.Entry
import com.habitchain.tracker.data.GoalType
import com.habitchain.tracker.data.Habit
import com.habitchain.tracker.data.goal
import com.habitchain.tracker.data.stageLabel
import com.habitchain.tracker.domain.DayMap
import com.habitchain.tracker.domain.Stats
import com.habitchain.tracker.domain.Timeframe
import com.habitchain.tracker.domain.stage
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

object Exporter {

    private val fileDate = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val niceDate = DateTimeFormatter.ofPattern("d MMM yyyy")

    private fun dir(ctx: Context) = File(ctx.cacheDir, "exports").apply { mkdirs() }
    private fun uriFor(ctx: Context, f: File): Uri =
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)

    private fun index(entries: List<Entry>): Map<Long, DayMap> =
        entries.groupBy { it.habitId }.mapValues { (_, v) -> v.associateBy { it.epochDay } }

    private fun esc(s: String?): String = "\"" + (s ?: "").replace("\"", "\"\"") + "\""

    private fun goalText(h: Habit): String = when (h.goal) {
        GoalType.CONTINUOUS -> "Ongoing"
        GoalType.CHALLENGE -> "${h.targetDays}-day challenge"
        GoalType.PERSON -> "With ${h.personName.orEmpty()}"
    }

    /** Full day-by-day log, including missed days, ready for Excel / Google Sheets. */
    fun csv(ctx: Context, habits: List<Habit>, entries: List<Entry>): Uri {
        val idx = index(entries)
        val today = Stats.today()
        val sb = StringBuilder("Date,Habit,Goal,Person,Stage,Percent,Status,Stage meaning,Note\n")
        for (h in habits) {
            val days = idx[h.id] ?: emptyMap()
            val end = Stats.endDay(h, today)
            var d = end
            while (d >= h.startEpochDay) {
                val e = days[d]
                val st = e?.stage ?: 0
                if (!(d == today && st == 0 && e?.note.isNullOrBlank())) {
                    val status = when {
                        st >= 3 -> "Completed"
                        st > 0 -> "Partial"
                        else -> "Missed"
                    }
                    sb.append(LocalDate.ofEpochDay(d)).append(',')
                        .append(esc(h.name)).append(',')
                        .append(esc(goalText(h))).append(',')
                        .append(esc(h.personName)).append(',')
                        .append(st).append(',')
                        .append((st * 100f / 3f).roundToInt()).append(',')
                        .append(status).append(',')
                        .append(esc(if (st > 0) h.stageLabel(st) else "")).append(',')
                        .append(esc(e?.note)).append('\n')
                }
                d--
            }
        }
        val f = File(dir(ctx), "habitchain_log_${LocalDate.now().format(fileDate)}.csv")
        f.writeText(sb.toString())
        return uriFor(ctx, f)
    }

    /** One-page-per-few-habits PDF summary with a 90-day heatmap strip for each habit. */
    fun pdf(ctx: Context, habits: List<Habit>, entries: List<Entry>): Uri {
        val idx = index(entries)
        val today = Stats.today()
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 40f
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        var canvas = page.canvas
        var y = margin

        val titlePaint = Paint().apply { textSize = 22f; isFakeBoldText = true; color = Color.BLACK; isAntiAlias = true }
        val headPaint = Paint().apply { textSize = 14f; isFakeBoldText = true; color = Color.BLACK; isAntiAlias = true }
        val bodyPaint = Paint().apply { textSize = 10.5f; color = Color.DKGRAY; isAntiAlias = true }
        val fill = Paint().apply { isAntiAlias = true }

        fun newPage() {
            doc.finishPage(page)
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            canvas = page.canvas
            y = margin
        }

        canvas.drawText("HabitChain Report", margin, y + 20f, titlePaint)
        y += 40f
        canvas.drawText("Generated ${LocalDate.now().format(niceDate)} · ${habits.size} habits", margin, y, bodyPaint)
        y += 28f

        for (h in habits) {
            val block = 168f
            if (y + block > pageH - margin) newPage()
            val days = idx[h.id] ?: emptyMap()
            val all = Stats.compute(h, days, today, Timeframe.ALL)
            val m = Stats.compute(h, days, today, Timeframe.MONTHLY)
            val q = Stats.compute(h, days, today, Timeframe.QUARTER)

            fill.color = h.color
            canvas.drawRect(margin, y, margin + 6f, y + block - 22f, fill)
            val x = margin + 16f
            canvas.drawText(h.name, x, y + 14f, headPaint)
            canvas.drawText(
                "${goalText(h)} · since ${LocalDate.ofEpochDay(h.startEpochDay).format(niceDate)}",
                x, y + 30f, bodyPaint
            )
            canvas.drawText(
                "All time: ${all.success} successful (${all.successPct.roundToInt()}%) · " +
                    "${all.partial} partial (${all.partialPct.roundToInt()}%) · " +
                    "${all.missed} missed (${all.missedPct.roundToInt()}%)",
                x, y + 48f, bodyPaint
            )
            canvas.drawText(
                "Current streak ${all.currentStreak} · Best ${all.bestStreak} · Momentum ${all.momentum}/100 · " +
                    "30-day success ${m.successPct.roundToInt()}% · 90-day ${q.successPct.roundToInt()}%",
                x, y + 63f, bodyPaint
            )

            // 90-day heatmap strip: 13 weeks x 7 days
            val cell = 9f
            val gap = 2f
            val top = y + 76f
            val endDay = Stats.endDay(h, today)
            val startDay = endDay - 90 + 1
            val firstSunday = startDay - Stats.weekdayIndex(startDay)
            var d = firstSunday
            while (d <= endDay) {
                val col = ((d - firstSunday) / 7).toInt()
                val row = Stats.weekdayIndex(d)
                if (d >= startDay) {
                    val st = days.stage(d)
                    fill.color = when (st) {
                        0 -> 0xFFEDEDED.toInt()
                        else -> (h.color and 0x00FFFFFF) or (intArrayOf(0, 77, 166, 255)[st] shl 24)
                    }
                    val left = x + col * (cell + gap)
                    val t = top + row * (cell + gap)
                    canvas.drawRect(left, t, left + cell, t + cell, fill)
                }
                d++
            }
            canvas.drawText("Last 90 days", x + 14 * (cell + gap) + 6f, top + 10f, bodyPaint)
            y += block
        }
        doc.finishPage(page)

        val f = File(dir(ctx), "habitchain_report_${LocalDate.now().format(fileDate)}.pdf")
        FileOutputStream(f).use { doc.writeTo(it) }
        doc.close()
        return uriFor(ctx, f)
    }

    fun shareIntent(uri: Uri, mime: String): Intent {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "Share HabitChain export")
    }
}
