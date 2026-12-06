package com.biblewordings.app.share

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Note
import com.biblewordings.app.data.NoteType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Exports sermon notes and prayer requests as plain text or a simple A4 PDF. */
object NotesExport {
    private fun heading(n: Note, lang: Lang) = buildString {
        append(n.date).append(" · ").append(n.title.ifBlank { if (lang == Lang.TA) "(தலைப்பு இல்லை)" else "(untitled)" })
    }

    private fun details(n: Note, lang: Lang): String = buildString {
        val ta = lang == Lang.TA
        if (n.preacher.isNotBlank()) append(if (ta) "பிரசங்கியார்: " else "Preacher: ").append(n.preacher).append('\n')
        if (n.church.isNotBlank()) append(if (ta) "சபை: " else "Church: ").append(n.church).append('\n')
        if (n.scripture.isNotBlank()) append(if (ta) "வேத பகுதி: " else "Scripture: ").append(n.scripture).append('\n')
        if (n.type == NoteType.PRAYER_REQUEST) append(
            if (n.answered) (if (ta) "✓ பதில் கிடைத்தது" else "✓ Answered") else (if (ta) "ஜெபத்தில்" else "Praying")
        ).append('\n')
        if (n.body.isNotBlank()) append('\n').append(n.body.trim()).append('\n')
    }

    private fun title(type: NoteType, lang: Lang) = when {
        type == NoteType.SERMON && lang == Lang.TA -> "பிரசங்கக் குறிப்புகள்"
        type == NoteType.SERMON -> "Sermon notes"
        lang == Lang.TA -> "ஜெப விண்ணப்பங்கள்"
        else -> "Prayer requests"
    }

    suspend fun text(context: Context, notes: List<Note>, type: NoteType, lang: Lang): Uri = withContext(Dispatchers.IO) {
        val body = buildString {
            append(title(type, lang)).append(" — Bible Wordings\n\n")
            notes.forEach { append(heading(it, lang)).append('\n').append(details(it, lang)).append("\n—————\n\n") }
        }
        val f = File(File(context.cacheDir, "shared").apply { mkdirs() }, "notes.txt")
        f.writeText(body, Charsets.UTF_8)
        ShareImage.uriFor(context, f)
    }

    suspend fun pdf(context: Context, notes: List<Note>, type: NoteType, lang: Lang): Uri = withContext(Dispatchers.IO) {
        val pageW = 595; val pageH = 842; val margin = 48f; val width = (pageW - 2 * margin).toInt()
        val doc = PdfDocument()
        val head = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(27, 111, 168) }
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f; color = Color.rgb(30, 30, 30) }
        val big = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(30, 30, 30) }

        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            y = margin
        }
        /** Draws a block line by line, starting a new page whenever the next line would not fit. */
        fun block(text: String, paint: TextPaint, after: Float) {
            if (text.isEmpty()) return
            val l = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.2f).build()
            for (i in 0 until l.lineCount) {
                val lh = (l.getLineBottom(i) - l.getLineTop(i)).toFloat()
                if (y + lh > pageH - margin) newPage()
                val line = text.substring(l.getLineStart(i), l.getLineEnd(i)).trimEnd('\n')
                page!!.canvas.drawText(line, margin, y - l.getLineTop(i) + l.getLineBaseline(i), paint)
                y += lh
            }
            y += after
        }
        newPage()
        block(title(type, lang), big, 6f)
        block("Bible Wordings · ${notes.size}", body, 18f)
        notes.forEach { n ->
            block(heading(n, lang), head, 4f)
            block(details(n, lang).trimEnd(), body, 16f)
        }
        page?.let { doc.finishPage(it) }
        val f = File(File(context.cacheDir, "shared").apply { mkdirs() }, "notes.pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        ShareImage.uriFor(context, f)
    }
}
