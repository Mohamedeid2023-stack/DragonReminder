package com.dragon.reminder.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.dragon.reminder.R
import com.dragon.reminder.data.Client
import com.dragon.reminder.domain.Money
import com.dragon.reminder.domain.Statement
import java.io.File
import java.time.LocalDate

/**
 * Renders a client's account statement as an A4 PDF (Arabic, right-to-left).
 * StaticLayout is used for every text so Arabic letters join and bidi is correct.
 */
object StatementPdf {
    private const val W = 595
    private const val H = 842
    private const val M = 36f
    private val GREEN = Color.rgb(0x0B, 0x2E, 0x21)
    private val GOLD = Color.rgb(0xB8, 0x92, 0x1E)
    private val ROW_ALT = Color.rgb(0xF3, 0xF7, 0xF4)
    private val GREY = Color.rgb(0x66, 0x66, 0x66)
    private val RED = Color.rgb(0xC6, 0x28, 0x28)

    private class Cursor(var page: PdfDocument.Page, var canvas: Canvas, var y: Float, var number: Int)

    fun create(context: Context, client: Client, st: Statement): File {
        val doc = PdfDocument()
        val cur = startPage(doc, 1)
        drawHeader(context, cur, client)
        drawSummary(cur, st)

        val contentW = W - 2 * M
        // Columns from the right (RTL): date | description | due | collected
        val wDate = 92f
        val wDue = 95f
        val wColl = 95f
        val wDesc = contentW - wDate - wDue - wColl
        val xDate = W - M - wDate
        val xDesc = xDate - wDesc
        val xDue = xDesc - wDue
        val xColl = xDue - wColl

        fun tableHeader() {
            cur.canvas.drawRect(M, cur.y, W - M, cur.y + 24f, Paint().apply { color = GREEN })
            val p = paint(10.5f, Color.WHITE, bold = true)
            text(cur.canvas, "التاريخ", xDate, cur.y + 5f, wDate, p, Layout.Alignment.ALIGN_CENTER)
            text(cur.canvas, "البيان", xDesc, cur.y + 5f, wDesc, p, Layout.Alignment.ALIGN_NORMAL, pad = 6f)
            text(cur.canvas, "المستحق", xDue, cur.y + 5f, wDue, p, Layout.Alignment.ALIGN_CENTER)
            text(cur.canvas, "المُحصَّل", xColl, cur.y + 5f, wColl, p, Layout.Alignment.ALIGN_CENTER)
            cur.y += 24f
        }

        tableHeader()
        if (st.lines.isEmpty()) {
            text(cur.canvas, "لا توجد مبالغ مسجلة لهذا العميل.", M, cur.y + 10f, contentW, paint(11f, GREY), Layout.Alignment.ALIGN_CENTER)
            cur.y += 34f
        }
        val body = paint(10f, Color.BLACK)
        st.lines.forEachIndexed { i, line ->
            val title = line.title + if (line.pending) "  (مستحق)" else ""
            val descLayout = layout(title, wDesc - 12f, body, Layout.Alignment.ALIGN_NORMAL)
            val rowH = maxOf(22f, descLayout.height + 10f)
            if (cur.y + rowH > H - 70f) {
                finishPage(doc, cur)
                val next = startPage(doc, cur.number + 1)
                cur.page = next.page; cur.canvas = next.canvas; cur.y = next.y; cur.number = next.number
                tableHeader()
            }
            if (i % 2 == 1) cur.canvas.drawRect(M, cur.y, W - M, cur.y + rowH, Paint().apply { color = ROW_ALT })
            val date = java.time.Instant.ofEpochMilli(line.at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
            text(cur.canvas, date.toString(), xDate, cur.y + 5f, wDate, body, Layout.Alignment.ALIGN_CENTER)
            cur.canvas.save()
            cur.canvas.translate(xDesc + 6f, cur.y + 5f)
            descLayout.draw(cur.canvas)
            cur.canvas.restore()
            text(cur.canvas, line.due?.let { Money.format(it) } ?: "—", xDue, cur.y + 5f, wDue,
                paint(10f, if (line.pending) RED else Color.BLACK), Layout.Alignment.ALIGN_CENTER)
            text(cur.canvas, line.collected?.let { Money.format(it) } ?: "—", xColl, cur.y + 5f, wColl,
                paint(10f, GREEN, bold = line.collected != null), Layout.Alignment.ALIGN_CENTER)
            cur.y += rowH
            cur.canvas.drawLine(M, cur.y, W - M, cur.y, Paint().apply { color = Color.rgb(0xDD, 0xDD, 0xDD) })
        }
        finishPage(doc, cur)

        val dir = File(context.cacheDir, "statements").apply { mkdirs() }
        val safeName = client.name.replace(Regex("[\\\\/:*?\"<>|]"), "_").take(40)
        val file = File(dir, "كشف-حساب-$safeName-${LocalDate.now()}.pdf")
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /** Share sheet (WhatsApp, Gmail, Drive…) with the PDF attached. */
    fun shareIntent(context: Context, file: File, client: Client): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "كشف حساب ${client.name}")
            .putExtra(Intent.EXTRA_TEXT, "السلام عليكم أستاذ ${client.name}، مرفق كشف الحساب. شكراً لحضرتك.")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, "إرسال كشف الحساب").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    // ---------------- drawing helpers ----------------

    private fun startPage(doc: PdfDocument, number: Int): Cursor {
        val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, number).create())
        return Cursor(page, page.canvas, M, number)
    }

    private fun finishPage(doc: PdfDocument, cur: Cursor) {
        val p = paint(8.5f, GREY)
        cur.canvas.drawLine(M, H - 44f, W - M, H - 44f, Paint().apply { color = GOLD; strokeWidth = 1f })
        text(
            cur.canvas,
            "أُنشئ بواسطة تطبيق DRAGON REMINDER • ${LocalDate.now()} • صفحة ${cur.number}",
            M, H - 38f, W - 2 * M, p, Layout.Alignment.ALIGN_CENTER,
        )
        doc.finishPage(cur.page)
    }

    private fun drawHeader(context: Context, cur: Cursor, client: Client) {
        val c = cur.canvas
        c.drawRect(0f, 0f, W.toFloat(), 92f, Paint().apply { color = GREEN })
        ContextCompat.getDrawable(context, R.drawable.ic_dragon_logo)?.let { d ->
            d.setBounds((M).toInt(), 14, (M + 64).toInt(), 78)
            d.draw(c)
        }
        text(c, "كشف حساب عميل", M + 70f, 20f, W - 2 * M - 70f, paint(20f, Color.WHITE, bold = true), Layout.Alignment.ALIGN_NORMAL)
        text(c, "DRAGON REMINDER", M + 70f, 54f, W - 2 * M - 70f, paint(10f, Color.rgb(0xF1, 0xD2, 0x7A), bold = true), Layout.Alignment.ALIGN_NORMAL)
        cur.y = 110f

        text(c, "العميل: ${client.name}", M, cur.y, W - 2 * M, paint(14f, Color.BLACK, bold = true), Layout.Alignment.ALIGN_NORMAL)
        cur.y += 22f
        val info = buildList {
            client.phone?.let { add("الهاتف: $it") }
            add("تاريخ الكشف: ${LocalDate.now()}")
        }.joinToString("    ")
        text(c, info, M, cur.y, W - 2 * M, paint(10.5f, GREY), Layout.Alignment.ALIGN_NORMAL)
        cur.y += 18f
        if (client.notes.isNotBlank()) {
            val h = text(c, client.notes, M, cur.y, W - 2 * M, paint(10f, GREY), Layout.Alignment.ALIGN_NORMAL)
            cur.y += h + 4f
        }
        cur.y += 8f
    }

    private fun drawSummary(cur: Cursor, st: Statement) {
        val c = cur.canvas
        val boxW = (W - 2 * M - 16f) / 3f
        val items = listOf(
            Triple("إجمالي المستحق", st.totalDue, Color.BLACK),
            Triple("إجمالي المُحصَّل", st.totalCollected, GREEN),
            Triple("المتبقي", st.remaining, if (st.remaining > 0) RED else GREEN),
        )
        items.forEachIndexed { i, (label, value, color) ->
            // RTL: first box on the right.
            val x = W - M - (i + 1) * boxW - i * 8f
            c.drawRoundRect(x, cur.y, x + boxW, cur.y + 54f, 8f, 8f,
                Paint().apply { this.color = GOLD; style = Paint.Style.STROKE; strokeWidth = 1.2f })
            text(c, label, x, cur.y + 7f, boxW, paint(10f, GREY), Layout.Alignment.ALIGN_CENTER)
            text(c, Money.format(value), x, cur.y + 24f, boxW, paint(14f, color, bold = true), Layout.Alignment.ALIGN_CENTER)
        }
        cur.y += 70f
    }

    private fun paint(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private fun layout(text: String, width: Float, paint: TextPaint, align: Layout.Alignment): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(10))
            .setAlignment(align)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()

    /** Draws wrapped text in a box of [width] at ([x], [y]); returns its height. */
    private fun text(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint,
        align: Layout.Alignment,
        pad: Float = 0f,
    ): Float {
        val l = layout(text, width - 2 * pad, paint, align)
        canvas.save()
        canvas.translate(x + pad, y)
        l.draw(canvas)
        canvas.restore()
        return l.height.toFloat()
    }
}
