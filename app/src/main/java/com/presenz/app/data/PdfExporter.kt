package com.presenz.app.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.presenz.app.R
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Builds a formal A4 attendance report with Android's PdfDocument (no extra library) and shares it.
 * Uses the Presenz logo, the faded CICS building, and the Inter font so it matches the app.
 */
object PdfExporter {

    // ---- Edit these two lines to change the institution shown in the report header ----
    private const val COLLEGE = "College of Informatics and Computing Sciences"
    private const val UNIVERSITY = "Batangas State University · The National Engineering University · Alangilan Campus"

    private const val W = 595
    private const val H = 842
    private const val M = 44f

    private const val HEADER_H = 150f
    private const val TABLE_HEAD_H = 26f
    private const val ROW_H = 27f
    private const val FIRST_TABLE_Y = 346f
    private const val NEXT_TABLE_Y = 72f
    private const val BOTTOM = H - 64f
    private const val SIGN_H = 124f

    // brand palette (same as the app)
    private const val LOGO_BLUE = 0xFF0092F9.toInt()
    private const val BRAND = 0xFF0B6CA3.toInt()
    private const val BRAND_DARK = 0xFF084C75.toInt()
    private const val INK = 0xFF0E2A3F.toInt()
    private const val MUTED = 0xFF65809A.toInt()
    private const val LINE = 0xFFD3E4F1.toInt()
    private const val TILE = 0xFFE0F2FE.toInt()
    private const val PAPER = 0xFFF6FAFD.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val GOOD = 0xFF1E9E60.toInt()
    private const val WARN = 0xFFC98100.toInt()
    private const val BAD = 0xFFD94452.toInt()
    private const val GOOD_TINT = 0xFFE3F4EC.toInt()
    private const val WARN_TINT = 0xFFFCF1DC.toInt()
    private const val BAD_TINT = 0xFFFBE6E8.toInt()

    // table columns
    private const val X_NO = M + 8f
    private const val X_NAME = M + 36f
    private const val X_ID = 262f
    private const val X_TIME = 346f
    private const val X_STATUS = 428f
    private const val X_SIG = 508f
    private const val PILL_W = 54f

    private data class Row(val name: String, val id: String, val time: String, val status: String, val rssi: Int?)
    private data class Stat(val label: String, val value: String, val caption: String, val color: Int)

    private enum class Wt { REGULAR, MEDIUM, SEMIBOLD, BOLD }
    private class Fonts(val regular: Typeface, val medium: Typeface, val semibold: Typeface, val bold: Typeface)

    private var fonts = Fonts(Typeface.DEFAULT, Typeface.DEFAULT, Typeface.DEFAULT_BOLD, Typeface.DEFAULT_BOLD)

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

    // ---------- drawing helpers ----------

    private fun loadFonts(context: Context) {
        fonts = try {
            Fonts(
                context.resources.getFont(R.font.inter_regular),
                context.resources.getFont(R.font.inter_medium),
                context.resources.getFont(R.font.inter_semibold),
                context.resources.getFont(R.font.inter_bold)
            )
        } catch (e: Exception) {
            fonts
        }
    }

    private fun paint(
        color: Int, size: Float, weight: Wt = Wt.REGULAR,
        align: Paint.Align = Paint.Align.LEFT, spacing: Float = 0f
    ) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        textAlign = align
        letterSpacing = spacing
        typeface = when (weight) {
            Wt.REGULAR -> fonts.regular
            Wt.MEDIUM -> fonts.medium
            Wt.SEMIBOLD -> fonts.semibold
            Wt.BOLD -> fonts.bold
        }
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }

    private fun stroke(color: Int, width: Float) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = width }

    private fun fit(text: String, p: TextPaint, maxWidth: Float) =
        TextUtils.ellipsize(text, p, maxWidth, TextUtils.TruncateAt.END).toString()

    private fun statusColor(s: String) = when (s) { "PRESENT" -> GOOD; "LATE" -> WARN; else -> BAD }
    private fun statusTint(s: String) = when (s) { "PRESENT" -> GOOD_TINT; "LATE" -> WARN_TINT; else -> BAD_TINT }
    private fun statusLabel(s: String) = when (s) { "PRESENT" -> "PRESENT"; "LATE" -> "LATE"; else -> "ABSENT" }

    private fun drawLogo(c: Canvas, logo: Bitmap?, left: Float, top: Float, width: Float) {
        if (logo == null) {
            c.drawText("Presenz", left, top + width * 0.3f, paint(LOGO_BLUE, width * 0.28f, Wt.BOLD))
            return
        }
        val h = width * logo.height / logo.width
        c.drawBitmap(logo, null, RectF(left, top, left + width, top + h), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    /** The CICS building, washed out so it reads as a soft backdrop (fades to white on the left and bottom). */
    private fun headerArt(context: Context): Bitmap? {
        val photo = BitmapFactory.decodeResource(context.resources, R.drawable.cics_building) ?: return null
        val scale = 2
        val out = Bitmap.createBitmap(W * scale, (HEADER_H * scale).toInt(), Bitmap.Config.ARGB_8888)
        val cv = Canvas(out)
        cv.drawColor(WHITE)

        val srcH = (photo.width * HEADER_H / W).toInt()
        val srcTop = ((photo.height - srcH) * 0.30f).toInt().coerceAtLeast(0)
        val photoPaint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 105 }
        cv.drawBitmap(photo, Rect(0, srcTop, photo.width, srcTop + srcH), Rect(0, 0, out.width, out.height), photoPaint)

        // left side fades to white so the logo stays crisp
        val left = Paint().apply {
            shader = LinearGradient(0f, 0f, out.width * 0.72f, 0f, 0xF5FFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
        }
        cv.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), left)

        // bottom fades to white so the header melts into the page
        val bottom = Paint().apply {
            shader = LinearGradient(0f, out.height * 0.35f, 0f, out.height.toFloat(), 0x00FFFFFF, WHITE, Shader.TileMode.CLAMP)
        }
        cv.drawRect(0f, 0f, out.width.toFloat(), out.height.toFloat(), bottom)

        photo.recycle()
        return out
    }

    // ---------- document ----------

    private fun build(
        context: Context, title: String, subtitle: String,
        records: List<AttendanceRecord>, absent: List<Pair<String, String>>, rosterSize: Int
    ): File {
        loadFonts(context)
        val logo = BitmapFactory.decodeResource(context.resources, R.drawable.presenz_logo)
        val art = headerArt(context)

        val now = Date()
        val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
        val rows = records.sortedBy { it.timestamp }
            .map { Row(it.studentName, it.studentId, timeFmt.format(Date(it.timestamp)), it.status, it.rssi) } +
            absent.map { Row(it.second, it.first, "—", "ABSENT", null) }

        // ---- pagination ----
        val firstCap = ((BOTTOM - FIRST_TABLE_Y - TABLE_HEAD_H) / ROW_H).toInt()
        val nextCap = ((BOTTOM - NEXT_TABLE_Y - TABLE_HEAD_H) / ROW_H).toInt()
        val chunks = mutableListOf<List<Row>>()
        var idx = 0
        var cap = firstCap
        do {
            val end = minOf(idx + cap, rows.size)
            chunks += rows.subList(idx, end)
            idx = end
            cap = nextCap
        } while (idx < rows.size)

        // does the sign-off block still fit under the last table? if not, it gets its own page
        val lastStart = if (chunks.size == 1) FIRST_TABLE_Y else NEXT_TABLE_Y
        val lastUsed = lastStart + TABLE_HEAD_H + (if (chunks.last().isEmpty()) 44f else chunks.last().size * ROW_H)
        val signOnOwnPage = lastUsed + SIGN_H > BOTTOM
        val pages = chunks.size + if (signOnOwnPage) 1 else 0

        val doc = PdfDocument()
        var number = 1

        for (i in 0 until pages) {
            val pageRows = chunks.getOrElse(i) { emptyList() }
            val signOnly = i >= chunks.size
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, i + 1).create())
            val c = page.canvas
            c.drawColor(WHITE)

            var y: Float
            if (i == 0) {
                drawCover(c, logo, art, title, subtitle, records, absent.size, rosterSize, now)
                y = FIRST_TABLE_Y
            } else {
                drawRunningHeader(c, logo, title)
                y = NEXT_TABLE_Y
            }

            if (!signOnly) {
                drawTableHeader(c, y)
                y += TABLE_HEAD_H
                if (pageRows.isEmpty()) {
                    c.drawText("No students checked in during this session.", X_NO, y + 28f, paint(MUTED, 10.5f, Wt.MEDIUM))
                    y += 44f
                }
                pageRows.forEach { row ->
                    drawRow(c, y, number, row)
                    number++
                    y += ROW_H
                }
            }

            if (i == pages - 1) drawSignOff(c, if (signOnly) y + 8f else y + 28f)
            drawFooter(c, logo, now, i + 1, pages)
            doc.finishPage(page)
        }

        val safe = title.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').take(30).ifBlank { "class" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(now)
        val file = File(context.cacheDir, "Presenz_Attendance_${safe}_$stamp.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        logo?.recycle()
        art?.recycle()
        return file
    }

    // ---------- page 1 header, title and summary ----------

    private fun drawCover(
        c: Canvas, logo: Bitmap?, art: Bitmap?, title: String, subtitle: String,
        records: List<AttendanceRecord>, absentCount: Int, rosterSize: Int, now: Date
    ) {
        if (art != null) c.drawBitmap(art, null, RectF(0f, 0f, W.toFloat(), HEADER_H), Paint(Paint.FILTER_BITMAP_FLAG))

        drawLogo(c, logo, M, 36f, 172f)
        c.drawText(COLLEGE, M, 116f, paint(INK, 9.5f, Wt.SEMIBOLD))
        c.drawText(fit(UNIVERSITY, paint(MUTED, 7.5f, Wt.MEDIUM), W - 2 * M), M, 129f, paint(MUTED, 7.5f, Wt.MEDIUM))

        val ref = "PRZ-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(now)
        c.drawText("ATTENDANCE REPORT", W - M, 56f, paint(BRAND, 9f, Wt.BOLD, Paint.Align.RIGHT, 0.16f))
        c.drawText(SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(now), W - M, 75f, paint(INK, 11f, Wt.SEMIBOLD, Paint.Align.RIGHT))
        c.drawText("Ref. $ref", W - M, 90f, paint(MUTED, 8f, Wt.MEDIUM, Paint.Align.RIGHT))

        c.drawLine(M, HEADER_H, W - M, HEADER_H, stroke(LINE, 1f))
        c.drawRect(M, HEADER_H - 1.25f, M + 48f, HEADER_H + 1.25f, fill(LOGO_BLUE))

        c.drawText("COURSE AND SESSION", M, 186f, paint(BRAND, 8f, Wt.BOLD, spacing = 0.16f))
        val titlePaint = paint(INK, 22f, Wt.BOLD)
        c.drawText(fit(title, titlePaint, W - 2 * M), M, 212f, titlePaint)
        val subPaint = paint(MUTED, 11f, Wt.MEDIUM)
        c.drawText(fit(subtitle, subPaint, W - 2 * M), M, 232f, subPaint)

        val present = records.count { it.status == "PRESENT" }
        val late = records.count { it.status == "LATE" }
        val known = rosterSize > 0
        fun pct(n: Int) = if (known) "${(n * 100f / rosterSize).roundToInt()}% of $rosterSize enrolled" else "No class list loaded"
        val stats = listOf(
            Stat("PRESENT", present.toString(), pct(present), GOOD),
            Stat("LATE", late.toString(), pct(late), WARN),
            Stat("ABSENT", if (known) absentCount.toString() else "—", pct(absentCount), BAD),
            Stat(
                "ATTENDANCE",
                if (known) "${((present + late) * 100f / rosterSize).roundToInt()}%" else "—",
                if (known) "Present + late" else "Needs a class list", LOGO_BLUE
            )
        )

        val gap = 10f
        val cardW = (W - 2 * M - 3 * gap) / 4f
        val top = 256f
        stats.forEachIndexed { i, s ->
            val left = M + i * (cardW + gap)
            val r = RectF(left, top, left + cardW, top + 68f)
            c.drawRoundRect(r, 9f, 9f, fill(PAPER))
            c.drawRoundRect(r, 9f, 9f, stroke(LINE, 1f))
            c.drawCircle(left + 15f, top + 18f, 3.5f, fill(s.color))
            c.drawText(s.label, left + 25f, top + 21f, paint(MUTED, 7.5f, Wt.BOLD, spacing = 0.12f))
            c.drawText(s.value, left + 15f, top + 47f, paint(if (i == 3) BRAND else INK, 24f, Wt.BOLD))
            val cap = paint(MUTED, 7.5f, Wt.MEDIUM)
            c.drawText(fit(s.caption, cap, cardW - 30f), left + 15f, top + 60f, cap)
        }
    }

    private fun drawRunningHeader(c: Canvas, logo: Bitmap?, title: String) {
        drawLogo(c, logo, M, 26f, 62f)
        val p = paint(MUTED, 9f, Wt.SEMIBOLD, Paint.Align.RIGHT)
        c.drawText(fit(title, p, 320f), W - M, 40f, p)
        c.drawLine(M, 54f, W - M, 54f, stroke(LINE, 1f))
        c.drawRect(M, 52.75f, M + 48f, 55.25f, fill(LOGO_BLUE))
    }

    // ---------- table ----------

    private fun drawTableHeader(c: Canvas, y: Float) {
        c.drawRoundRect(RectF(M, y, W - M, y + TABLE_HEAD_H), 6f, 6f, fill(TILE))
        val p = paint(BRAND_DARK, 7.5f, Wt.BOLD, spacing = 0.14f)
        val base = y + 16.5f
        c.drawText("#", X_NO, base, p)
        c.drawText("NAME", X_NAME, base, p)
        c.drawText("SR-CODE", X_ID, base, p)
        c.drawText("TIME IN", X_TIME, base, p)
        c.drawText("STATUS", X_STATUS, base, p)
        c.drawText("SIGNAL", X_SIG, base, p)
    }

    private fun drawRow(c: Canvas, y: Float, n: Int, row: Row) {
        val base = y + 17.5f
        c.drawLine(M, y + ROW_H, W - M, y + ROW_H, stroke(LINE, 0.75f))

        c.drawText(n.toString(), X_NO, base, paint(MUTED, 9f, Wt.MEDIUM))
        val nameP = paint(INK, 10.5f, Wt.SEMIBOLD)
        c.drawText(fit(row.name, nameP, X_ID - X_NAME - 12f), X_NAME, base, nameP)
        val idP = paint(INK, 10f)
        c.drawText(fit(row.id, idP, X_TIME - X_ID - 10f), X_ID, base, idP)
        c.drawText(row.time, X_TIME, base, paint(if (row.time == "—") MUTED else INK, 10f))

        c.drawRoundRect(RectF(X_STATUS, y + 5.5f, X_STATUS + PILL_W, y + 21.5f), 8f, 8f, fill(statusTint(row.status)))
        c.drawText(
            statusLabel(row.status), X_STATUS + PILL_W / 2f, y + 16.2f,
            paint(statusColor(row.status), 7.5f, Wt.BOLD, Paint.Align.CENTER, 0.08f)
        )

        if (row.rssi != null) drawSignal(c, X_SIG, y, row.rssi) else c.drawText("—", X_SIG, base, paint(MUTED, 10f))
    }

    private fun drawSignal(c: Canvas, x: Float, rowTop: Float, rssi: Int) {
        val level = when {
            rssi > -55 -> 4
            rssi > -65 -> 3
            rssi > -75 -> 2
            else -> 1
        }
        val base = rowTop + ROW_H - 8f
        for (i in 1..4) {
            val h = 4f + i * 3f
            val left = x + (i - 1) * 7f
            c.drawRoundRect(RectF(left, base - h, left + 4f, base), 1.2f, 1.2f, fill(if (i <= level) BRAND else LINE))
        }
    }

    // ---------- sign-off and footer ----------

    private fun drawSignOff(c: Canvas, y: Float) {
        val box = RectF(M, y, W - M, y + 38f)
        c.drawRoundRect(box, 8f, 8f, fill(PAPER))
        c.drawRoundRect(box, 8f, 8f, stroke(LINE, 1f))
        c.drawRect(M, y + 8f, M + 3f, y + 30f, fill(LOGO_BLUE))
        c.drawText("HOW THESE CHECK-INS WERE VERIFIED", M + 16f, y + 15f, paint(BRAND_DARK, 7f, Wt.BOLD, spacing = 0.12f))
        val note = paint(MUTED, 8f, Wt.MEDIUM)
        c.drawText(
            fit("Accepted only after a Bluetooth proximity check, a rotating one-time code, and a registered-phone match.", note, W - 2 * M - 32f),
            M + 16f, y + 28f, note
        )

        val lineY = y + 38f + 46f
        val lp = stroke(INK, 0.8f)
        c.drawLine(M, lineY, M + 210f, lineY, lp)
        c.drawLine(W - M - 150f, lineY, W - M, lineY, lp)
        val label = paint(MUTED, 7.5f, Wt.MEDIUM)
        c.drawText("Instructor’s signature over printed name", M, lineY + 12f, label)
        c.drawText("Date", W - M - 150f, lineY + 12f, label)
    }

    private fun drawFooter(c: Canvas, logo: Bitmap?, now: Date, page: Int, pages: Int) {
        val stamp = SimpleDateFormat("MMMM d, yyyy 'at' h:mm a", Locale.getDefault()).format(now)
        c.drawLine(M, H - 50f, W - M, H - 50f, stroke(LINE, 1f))
        drawLogo(c, logo, M, H - 41f, 46f)
        c.drawText("Attendance, made simple.", M + 54f, H - 30f, paint(MUTED, 7.5f, Wt.MEDIUM))
        c.drawText("Generated by Presenz on $stamp", M, H - 14f, paint(MUTED, 7.5f))
        c.drawText("Page $page of $pages", W - M, H - 30f, paint(INK, 8f, Wt.SEMIBOLD, Paint.Align.RIGHT))
    }
}
