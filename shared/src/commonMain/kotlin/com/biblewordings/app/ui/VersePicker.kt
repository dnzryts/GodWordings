package com.biblewordings.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.biblewordings.app.data.BibleRepository
import com.biblewordings.app.data.DailyVerses
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.MarksRepository
import com.biblewordings.app.data.Settings
import kotlinx.coroutines.delay

/** A verse to share: its reference ("John 3:16") and text. */
data class PickedVerse(val ref: String, val text: String)

private fun refLabel(book: Int, chapter: Int, v1: Int, v2: Int, lang: Lang): String =
    BibleRepository.book(book).name(lang) + " $chapter:$v1" + if (v2 > v1) "-$v2" else ""

/** Finds a book by the start of its name in any language ("jn" won't work, "john", "1 cor", "யோவான்" do). */
private fun findBook(name: String): Int? {
    val q = name.trim().lowercase().replace(".", "").replace("  ", " ")
    if (q.isEmpty()) return null
    val all = (1..66).map { n -> n to BibleRepository.book(n).names.values.map { it.lowercase().replace(".", "") } }
    return all.firstOrNull { (_, names) -> names.any { it == q } }?.first
        ?: all.firstOrNull { (_, names) -> names.any { it.startsWith(q) } }?.first
        ?: all.firstOrNull { (_, names) -> names.any { it.replace(" ", "").startsWith(q.replace(" ", "")) } }?.first
}

private val refPattern = Regex("""^(.+?)\s*(\d+)\s*(?::\s*(\d+)\s*(?:-\s*(\d+))?)?$""")

/** "John 3:16", "Psalm 23", "1 Cor 13:4-7" → the passage, in the reader's Bible. */
private suspend fun lookUpRef(q: String, s: Settings): PickedVerse? {
    val m = refPattern.find(q.trim()) ?: return null
    val book = findBook(m.groupValues[1]) ?: return null
    val ch = m.groupValues[2].toIntOrNull() ?: return null
    if (ch < 1 || ch > BibleRepository.book(book).chapters) return null
    val t = s.bibleFor(s.lang)
    val verses = BibleRepository.chapter(t, book, ch).ifEmpty { BibleRepository.fallbackOf(t)?.let { BibleRepository.chapter(it, book, ch) }.orEmpty() }
    if (verses.isEmpty()) return null
    val v1 = (m.groupValues[3].toIntOrNull() ?: 1).coerceIn(1, verses.size)
    val v2 = (m.groupValues[4].toIntOrNull() ?: if (m.groupValues[3].isEmpty()) minOf(verses.size, v1 + 5) else v1).coerceIn(v1, minOf(verses.size, v1 + 9))
    val text = (v1..v2).joinToString(" ") { verses[it - 1] }
    return PickedVerse(refLabel(book, ch, v1, v2, s.lang), text)
}

/** Choose a verse to share: type a reference or words, or pick today's verse or one you saved. */
@Composable
fun VersePicker(s: Settings, onPick: (PickedVerse) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var today by remember { mutableStateOf<PickedVerse?>(null) }
    var saved by remember { mutableStateOf<List<PickedVerse>>(emptyList()) }
    var direct by remember { mutableStateOf<PickedVerse?>(null) }
    var hits by remember { mutableStateOf<List<PickedVerse>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    val t = s.bibleFor(s.lang)

    LaunchedEffect(Unit) {
        runCatching { DailyVerses.verse(s) }.getOrNull()?.let { v -> today = PickedVerse(v.ref(s.lang), v.text(s.lang)) }
        val marks = MarksRepository.marks.value.values.filter { it.bookmark || it.color != 0 }.sortedByDescending { it.updated }.take(30)
        saved = marks.mapNotNull { mk ->
            val text = runCatching { BibleRepository.verse(t, mk.book, mk.chapter, mk.verse) }.getOrDefault("")
            if (text.isBlank()) null else PickedVerse(refLabel(mk.book, mk.chapter, mk.verse, mk.verse, s.lang), text)
        }
    }
    LaunchedEffect(query) {
        direct = null; hits = emptyList()
        val q = query.trim()
        if (q.length < 2) return@LaunchedEffect
        delay(350)
        searching = true
        direct = runCatching { lookUpRef(q, s) }.getOrNull()
        if (direct == null && q.length >= 3) hits = runCatching { BibleRepository.search(t, q, limit = 40) }.getOrDefault(emptyList())
            .map { h -> PickedVerse(refLabel(h.book, h.chapter, h.verse, h.verse, s.lang), h.text) }
        searching = false
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.86f), shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Share a verse", "வசனம் பகிர்"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, tr("Close", "மூடு")) }
                }
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    placeholder = { Text(tr("John 3:16, Psalm 23 or words", "யோவான் 3:16, சங்கீதம் 23 அல்லது சொற்கள்")) })
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (query.trim().length >= 2) {
                        direct?.let { item { VerseRow(it, highlight = true) { onPick(it) } } }
                        items(hits) { VerseRow(it) { onPick(it) } }
                        if (!searching && direct == null && hits.isEmpty()) item {
                            Text(tr("Nothing found. Try a reference like John 3:16.", "எதுவும் கிடைக்கவில்லை. யோவான் 3:16 போன்று முயலவும்."),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        today?.let {
                            item { SectionLabel(tr("Today's verse", "இன்றைய வசனம்")) }
                            item { VerseRow(it, highlight = true) { onPick(it) } }
                        }
                        if (saved.isNotEmpty()) {
                            item { SectionLabel(tr("Your saved verses", "நீங்கள் சேமித்த வசனங்கள்")) }
                            items(saved) { VerseRow(it) { onPick(it) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun VerseRow(v: PickedVerse, highlight: Boolean = false, onClick: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = if (highlight) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(v.ref, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            Text(v.text, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
    }
}
