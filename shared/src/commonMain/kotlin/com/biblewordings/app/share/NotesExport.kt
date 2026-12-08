package com.biblewordings.app.share

import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Note
import com.biblewordings.app.data.NoteType
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.PdfEntry

/** Exports sermon notes and prayer requests as plain text or a simple A4 PDF. */
object NotesExport {
    private fun heading(n: Note, lang: Lang) =
        n.date + " · " + n.title.ifBlank { if (lang == Lang.TA) "(தலைப்பு இல்லை)" else "(untitled)" }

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

    fun title(type: NoteType, lang: Lang) = when {
        type == NoteType.SERMON && lang == Lang.TA -> "பிரசங்கக் குறிப்புகள்"
        type == NoteType.SERMON -> "Sermon notes"
        lang == Lang.TA -> "ஜெப விண்ணப்பங்கள்"
        else -> "Prayer requests"
    }

    /** Writes notes.txt and returns its path. */
    fun text(notes: List<Note>, type: NoteType, lang: Lang): String {
        val body = buildString {
            append(title(type, lang)).append(" — Bible Wordings\n\n")
            notes.forEach { append(heading(it, lang)).append('\n').append(details(it, lang)).append("\n—————\n\n") }
        }
        val path = AppFiles.cachePath("notes.txt")
        AppFiles.write(path.removePrefix(AppFiles.dir + "/"), body)
        return path
    }

    /** Writes notes.pdf via the platform and returns its path, or null if it failed. */
    fun pdf(notes: List<Note>, type: NoteType, lang: Lang): String? {
        val path = AppFiles.cachePath("notes.pdf")
        val ok = Platform.services.writeNotesPdf(path, title(type, lang), notes.map { PdfEntry(heading(it, lang), details(it, lang).trimEnd()) })
        return if (ok) path else null
    }
}
