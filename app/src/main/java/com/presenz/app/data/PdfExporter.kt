package com.presenz.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds a formatted A4 attendance report with Android's PdfDocument (no extra library) and shares it. */
object PdfExporter {

    private const val W = 595
    private const val H = 842
    private const val M = 40f

    private const val BAND = 0xFF084C75.toInt()
    private const val ACCENT = 0xFF5AB4E6.toInt()
    private const val BRAND = 0xFF0B6CA3.toInt()
    private const val INK = 0xFF0E2A3F.toInt()
    private const val MUTED = 0xFF65809A.toInt()
    private const val ZEBRA = 0xFFEEF6FC.toInt()
    private const val BARGREY = 0xFFD3E4F1.toInt()
    private const val GOOD = 0xFF1E9E60.toInt()
    private const val WARN = 0xFFC98100.toInt()
    private const val BAD = 0xFFD94452.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    private const val X_NO = M
    private const val X_NAME = M + 30f
    private const val X_ID = 250f
    private const val X_TIME = 345f
    private const val X_STATUS = 445f
    private const val X_SIG = 522f

    private data class Row(val name: String, val id: String, val time: String, val status: String, val rssi: Int?)

    /**
     * title    e.g. "CS204 · Data Structures"
     * subtitle e.g. "Session 12 · 21 Oct 2026"
     * absent   (SR-code, name) pairs from the class list who did not check in
     * rosterSize 0 = no class list was loaded, so "absent" is unknown
     */
    fun share(
        context: Context, title: String, subtitle: String,
        records: List<AttendanceRecord>, absent: List<Pair<String, String>>, rosterSize: Int
    ) {
        val file = build(context, title, subtitle, records, absent, rosterSize)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Share attendance report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun paint(color: Int, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            textAlign = align
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

    private fun fill(color: Int) = Paint().apply { this.color = color; style = Paint.Style.FILL }

    private fun fit(text: String, p: TextPaint, maxWidth: Float) =
        TextUtils.ellipsize(text, p, maxWidth, TextUtils.TruncateAt.END).toString()

    private fun statusColor(s: String) = when (s) { "PRESENT" -> GOOD; "LATE" -> WARN; else -> BAD }
    private fun statusLabel(s: String) = when (s) { "PRESENT" -> "Present"; "LATE" -> "Late"; else -> "Absent" }

    private fun build(
        context: Context, title: String, subtitle: String,
        records: List<AttendanceRecord>, absent: List<Pair<String, String>>, rosterSize: Int
    ): File {
        val now = Date()
        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
        val stampFmt = SimpleDateFormat("MMM d, yyyy hh:mm a", Locale.getDefault())

        val rows = records.sortedBy { it.timestamp }
            .map { Row(it.studentName, it.studentId, timeFmt.format(Date(it.timestamp)), it.status, it.rssi) } +
            absent.map { Row(it.second, it.first, "—", "ABSENT", null) }

        // ---- pagination ----
        val firstTableY = 262f
        val nextTableY = 64f
        val headerH = 28f
        val rowH = 26f
        val bottom = H - 56f
        val firstCap = ((bottom - firstTableY - headerH) / rowH).toInt()
        val nextCap = ((bottom - nextTableY - headerH) / rowH).toInt()
        val chunks = mutableListOf<List<Row>>()
        var idx = 0
        var cap = firstCap
        do {
            val end = minOf(idx + cap, rows.size)
            chunks += rows.subList(idx, end)
            idx = end
            cap = nextCap
        } while (idx < rows.size)

        val doc = PdfDocument()
        var number = 1

        chunks.forEachIndexed { i, pageRows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, i + 1).create())
            val c = page.canvas
            var y: Float

            if (i == 0) {
                drawCover(c, title, subtitle, records, absent.size, rosterSize, now)
                y = firstTableY
            } else {
                c.drawRect(0f, 0f, W.toFloat(), 40f, fill(BAND))
                c.drawText("Presenz  ·  " + fit(title, paint(WHITE, 11f), 380f), M, 25f, paint(WHITE, 11f, true))
                y = nextTableY
            }

            drawTableHeader(c, y)
            y += headerH

            if (pageRows.isEmpty()) {
                c.drawText("No students checked in during this session.", M, y + 30f, paint(MUTED, 12f))
            }
            pageRows.forEachIndexed { r, row ->
                if (r % 2 == 0) c.drawRect(M, y, W - M, y + rowH, fill(ZEBRA))
                val text = paint(INK, 11f)
                c.drawText(number.toString(), X_NO + 4f, y + 17f, paint(MUTED, 10.5f))
                c.drawText(fit(row.name, paint(INK, 11f, true), X_ID - X_NAME - 8f), X_NAME, y + 17f, paint(INK, 11f, true))
                c.drawText(fit(row.id, text, X_TIME - X_ID - 8f), X_ID, y + 17f, text)
                c.drawText(row.time, X_TIME, y + 17f, text)
                c.drawText(statusLabel(row.status), X_STATUS, y + 17f, paint(statusColor(row.status), 11f, true))
                row.rssi?.let { drawSignal(c, X_SIG, y, rowH, it) }
                number++
                y += rowH
            }

            c.drawLine(M, H - 44f, W - M, H - 44f, Paint().apply { color = BARGREY; strokeWidth = 1.5f })
            c.drawText("Generated by Presenz on ${stampFmt.format(now)}", M, H - 28f, paint(MUTED, 9f))
            c.drawText("Page ${i + 1} of ${chunks.size}", W - M, H - 28f, paint(MUTED, 9f, align = Paint.Align.RIGHT))
            doc.finishPage(page)
        }

        val safe = title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(30).ifBlank { "class" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(now)
        val file = File(context.cacheDir, "Presenz_Attendance_${safe}_$stamp.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun drawCover(
        c: Canvas, title: String, subtitle: String, records: List<AttendanceRecord>,
        absentCount: Int, rosterSize: Int, now: Date
    ) {
        val dateFmt = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        c.drawRect(0f, 0f, W.toFloat(), 104f, fill(BAND))
        c.drawRect(0f, 104f, W.toFloat(), 108f, fill(ACCENT))
        c.drawCircle(M + 14f, 52f, 14f, fill(ACCENT))
        c.drawCircle(M + 14f, 52f, 5f, fill(BAND))
        c.drawText("Presenz", M + 38f, 51f, paint(WHITE, 26f, true))
        c.drawText("Attendance Report", M + 38f, 72f, paint(ACCENT, 12f, true))
        c.drawText(dateFmt.format(now), W - M, 52f, paint(WHITE, 11f, align = Paint.Align.RIGHT))

        c.drawText(fit(title, paint(INK, 22f, true), W - 2 * M), M, 148f, paint(INK, 22f, true))
        c.drawText(fit(subtitle, paint(MUTED, 11f), W - 2 * M), M, 170f, paint(MUTED, 11f))

        val gap = 12f
        val cardW = (W - 2 * M - 2 * gap) / 3f
        val stats = listOf(
            Triple("PRESENT", records.count { it.status == "PRESENT" }.toString(), GOOD),
            Triple("LATE", records.count { it.status == "LATE" }.toString(), WARN),
            Triple("ABSENT", if (rosterSize > 0) absentCount.toString() else "—", BAD)
        )
        stats.forEachIndexed { i, (label, value, color) ->
            val left = M + i * (cardW + gap)
            c.drawRoundRect(RectF(left, 190f, left + cardW, 242f), 10f, 10f, fill(ZEBRA))
            c.drawRect(left, 200f, left + 3f, 232f, fill(color))
            c.drawText(label, left + 14f, 208f, paint(MUTED, 8.5f, true))
            c.drawText(value, left + 14f, 230f, paint(INK, 18f, true))
        }
    }

    private fun drawTableHeader(c: Canvas, y: Float) {
        c.drawRect(M, y, W - M, y + 28f, fill(BAND))
        val p = paint(WHITE, 9.5f, true)
        c.drawText("#", X_NO + 4f, y + 18f, p)
        c.drawText("NAME", X_NAME, y + 18f, p)
        c.drawText("SR-CODE", X_ID, y + 18f, p)
        c.drawText("TIME IN", X_TIME, y + 18f, p)
        c.drawText("STATUS", X_STATUS, y + 18f, p)
        c.drawText("SIGNAL", X_SIG, y + 18f, p)
    }

    private fun drawSignal(c: Canvas, x: Float, rowTop: Float, rowH: Float, rssi: Int) {
        val level = when {
            rssi > -55 -> 4
            rssi > -65 -> 3
            rssi > -75 -> 2
            else -> 1
        }
        val base = rowTop + rowH - 7f
        for (i in 1..4) {
            val h = 4f + i * 3f
            val left = x + (i - 1) * 7f
            c.drawRect(left, base - h, left + 4f, base, fill(if (i <= level) BRAND else BARGREY))
        }
    }
}
