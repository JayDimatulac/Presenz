package com.presenz.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextUtils
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Builds a formatted A4 attendance report (no extra libraries, uses Android's PdfDocument) and shares it. */
object PdfExporter {

    private const val W = 595            // A4 width in points
    private const val H = 842            // A4 height in points
    private const val M = 40f            // page margin

    private const val NIGHT = 0xFF0A0E22.toInt()
    private const val AURORA = 0xFF2DE2C4.toInt()
    private const val TEAL_DARK = 0xFF12B8A0.toInt()
    private const val INK = 0xFF1B1F3B.toInt()
    private const val MUTED = 0xFF6B7194.toInt()
    private const val ZEBRA = 0xFFF3F6FB.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()

    // table column x positions
    private const val X_NO = M
    private const val X_NAME = M + 32f
    private const val X_ID = 262f
    private const val X_TIME = 372f
    private const val X_SIGNAL = 492f

    fun share(context: Context, subject: String, records: List<AttendanceRecord>) {
        val file = build(context, subject, records)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(send, "Share attendance report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun paint(color: Int, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = size
            textAlign = align
            typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

    private fun fit(text: String, p: Paint, maxWidth: Float) =
        TextUtils.ellipsize(text, android.text.TextPaint(p), maxWidth, TextUtils.TruncateAt.END).toString()

    private fun build(context: Context, subject: String, records: List<AttendanceRecord>): File {
        val sorted = records.sortedBy { it.timestamp }
        val now = Date()
        val dateFmt = SimpleDateFormat("MMMM d, yyyy", Locale.getDefault())
        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
        val shortTime = SimpleDateFormat("hh:mm a", Locale.getDefault())
        val stampFmt = SimpleDateFormat("MMM d, yyyy hh:mm a", Locale.getDefault())

        // ---- pagination ----
        val firstTableY = 262f
        val nextTableY = 64f
        val headerH = 28f
        val rowH = 26f
        val bottom = H - 56f
        val firstCap = ((bottom - firstTableY - headerH) / rowH).toInt()
        val nextCap = ((bottom - nextTableY - headerH) / rowH).toInt()
        val chunks = mutableListOf<List<AttendanceRecord>>()
        var idx = 0
        var cap = firstCap
        do {
            val end = minOf(idx + cap, sorted.size)
            chunks += sorted.subList(idx, end)
            idx = end
            cap = nextCap
        } while (idx < sorted.size)

        val doc = PdfDocument()
        var number = 1

        chunks.forEachIndexed { i, rows ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, i + 1).create())
            val c = page.canvas
            var y: Float

            if (i == 0) {
                drawCover(c, subject, sorted, now, dateFmt, shortTime)
                y = firstTableY
            } else {
                c.drawRect(0f, 0f, W.toFloat(), 40f, paint(NIGHT, 1f).apply { style = Paint.Style.FILL })
                c.drawText("Presenz  ·  " + fit(subject, paint(WHITE, 11f), 380f), M, 25f, paint(WHITE, 11f, true))
                y = nextTableY
            }

            drawTableHeader(c, y)
            y += headerH

            if (rows.isEmpty()) {
                c.drawText("No students checked in during this session.", M, y + 30f, paint(MUTED, 12f))
            }
            rows.forEachIndexed { r, rec ->
                if (r % 2 == 0) {
                    c.drawRect(M, y, W - M, y + rowH, paint(ZEBRA, 1f).apply { style = Paint.Style.FILL })
                }
                val text = paint(INK, 11f)
                c.drawText(number.toString(), X_NO + 4f, y + 17f, paint(MUTED, 10.5f))
                c.drawText(fit(rec.studentName, text, X_ID - X_NAME - 10f), X_NAME, y + 17f, paint(INK, 11f, true))
                c.drawText(fit(rec.studentId, text, X_TIME - X_ID - 10f), X_ID, y + 17f, text)
                c.drawText(timeFmt.format(Date(rec.timestamp)), X_TIME, y + 17f, text)
                drawSignal(c, X_SIGNAL, y, rowH, rec.rssi)
                number++
                y += rowH
            }

            // footer
            c.drawLine(M, H - 44f, W - M, H - 44f, paint(ZEBRA, 1f).apply { strokeWidth = 1.5f })
            c.drawText("Generated by Presenz on ${stampFmt.format(now)}", M, H - 28f, paint(MUTED, 9f))
            c.drawText("Page ${i + 1} of ${chunks.size}", W - M, H - 28f, paint(MUTED, 9f, align = Paint.Align.RIGHT))

            doc.finishPage(page)
        }

        val safe = subject.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(30).ifBlank { "class" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(now)
        val file = File(context.cacheDir, "Presenz_Attendance_${safe}_$stamp.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun drawCover(
        c: Canvas, subject: String, sorted: List<AttendanceRecord>, now: Date,
        dateFmt: SimpleDateFormat, shortTime: SimpleDateFormat
    ) {
        // header band
        c.drawRect(0f, 0f, W.toFloat(), 104f, paint(NIGHT, 1f).apply { style = Paint.Style.FILL })
        c.drawRect(0f, 104f, W.toFloat(), 108f, paint(AURORA, 1f).apply { style = Paint.Style.FILL })
        // logo mark: ring + dot
        c.drawCircle(M + 14f, 52f, 14f, paint(AURORA, 1f).apply { style = Paint.Style.FILL })
        c.drawCircle(M + 14f, 52f, 5f, paint(NIGHT, 1f).apply { style = Paint.Style.FILL })
        c.drawText("Presenz", M + 38f, 51f, paint(WHITE, 26f, true))
        c.drawText("Attendance Report", M + 38f, 72f, paint(AURORA, 12f, true))
        c.drawText(dateFmt.format(now), W - M, 52f, paint(WHITE, 11f, align = Paint.Align.RIGHT))

        // subject
        c.drawText(fit(subject.ifBlank { "Untitled class" }, paint(INK, 22f, true), W - 2 * M), M, 148f, paint(INK, 22f, true))
        c.drawText("Date: ${dateFmt.format(now)}", M, 170f, paint(MUTED, 11f))

        // stat cards
        val gap = 12f
        val cardW = (W - 2 * M - 2 * gap) / 3f
        val stats = listOf(
            "STUDENTS PRESENT" to sorted.size.toString(),
            "FIRST CHECK-IN" to (sorted.firstOrNull()?.let { shortTime.format(Date(it.timestamp)) } ?: "—"),
            "LAST CHECK-IN" to (sorted.lastOrNull()?.let { shortTime.format(Date(it.timestamp)) } ?: "—")
        )
        stats.forEachIndexed { i, (label, value) ->
            val left = M + i * (cardW + gap)
            c.drawRoundRect(RectF(left, 190f, left + cardW, 242f), 10f, 10f, paint(ZEBRA, 1f).apply { style = Paint.Style.FILL })
            c.drawRect(left, 200f, left + 3f, 232f, paint(TEAL_DARK, 1f).apply { style = Paint.Style.FILL })
            c.drawText(label, left + 14f, 208f, paint(MUTED, 8.5f, true))
            c.drawText(value, left + 14f, 230f, paint(INK, 18f, true))
        }
    }

    private fun drawTableHeader(c: Canvas, y: Float) {
        c.drawRect(M, y, W - M, y + 28f, paint(NIGHT, 1f).apply { style = Paint.Style.FILL })
        val p = paint(WHITE, 9.5f, true)
        c.drawText("#", X_NO + 4f, y + 18f, p)
        c.drawText("STUDENT NAME", X_NAME, y + 18f, p)
        c.drawText("STUDENT ID", X_ID, y + 18f, p)
        c.drawText("CHECK-IN TIME", X_TIME, y + 18f, p)
        c.drawText("SIGNAL", X_SIGNAL, y + 18f, p)
    }

    /** Four little bars, same idea as the app's signal indicator. */
    private fun drawSignal(c: Canvas, x: Float, rowTop: Float, rowH: Float, rssi: Int) {
        val level = when {
            rssi > -55 -> 4
            rssi > -65 -> 3
            rssi > -75 -> 2
            else -> 1
        }
        val base = rowTop + rowH - 7f
        for (i in 1..4) {
            val p = paint(if (i <= level) TEAL_DARK else 0xFFD5DAE8.toInt(), 1f).apply { style = Paint.Style.FILL }
            val h = 4f + i * 3f
            val left = x + (i - 1) * 7f
            c.drawRect(left, base - h, left + 4f, base, p)
        }
    }
}
