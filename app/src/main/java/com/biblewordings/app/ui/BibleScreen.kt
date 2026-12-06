package com.biblewordings.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.SearchHit
import com.biblewordings.app.data.Settings
import com.biblewordings.app.data.Translation

/** A place to open in the reader (verse 0 = no highlight). */
data class BibleTarget(val book: Int, val chapter: Int, val verse: Int)

private const val MODE_READ = 0
private const val MODE_BOOKS = 1
private const val MODE_CHAPTERS = 2
private const val MODE_SEARCH = 3

/**
 * Full Bible: Old & New Testament book list, chapter picker, reader and search.
 * English uses the KJV; Tamil uses the Union Version or IRV (switchable).
 */
@Composable
fun BibleScreen(state: AppState, s: Settings, target: BibleTarget?, onTargetUsed: () -> Unit) {
    var mode by rememberSaveable { mutableIntStateOf(MODE_READ) }
    var pickBook by rememberSaveable { mutableIntStateOf(s.readBook) }
    var highlight by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(target) {
        if (target != null) {
            state.setReadPos(target.book, target.chapter)
            highlight = target.verse
            mode = MODE_READ
            onTargetUsed()
        }
    }
    BackHandler(enabled = mode != MODE_READ) {
        mode = if (mode == MODE_CHAPTERS) MODE_BOOKS else MODE_READ
    }

    fun open(book: Int, chapter: Int, verse: Int = 0) {
        state.setReadPos(book, chapter); highlight = verse; mode = MODE_READ
    }

    when (mode) {
        MODE_BOOKS -> BookList(state, s, onPick = { pickBook = it; mode = MODE_CHAPTERS }, onBack = { mode = MODE_READ })
        MODE_CHAPTERS -> ChapterGrid(state, s, pickBook, onPick = { open(pickBook, it) }, onBack = { mode = MODE_BOOKS })
        MODE_SEARCH -> SearchPane(state, s, onOpen = { open(it.book, it.chapter, it.verse) }, onBack = { mode = MODE_READ })
        else -> Reader(state, s, highlight,
            onBooks = { mode = MODE_BOOKS },
            onChapters = { pickBook = s.readBook; mode = MODE_CHAPTERS },
            onSearch = { mode = MODE_SEARCH },
            onNavigate = { b, c -> open(b, c) })
    }
}

@Composable
private fun TranslationPicker(state: AppState, s: Settings) {
    var open by remember { mutableStateOf(false) }
    Box {
        AssistChip(
            onClick = { if (s.lang == Lang.TA) open = true },
            label = { Text(s.bible.short) },
            trailingIcon = { if (s.lang == Lang.TA) Icon(Icons.Filled.ArrowDropDown, null) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            listOf(Translation.TA_UV, Translation.TA_IRV).forEach { t ->
                DropdownMenuItem(
                    text = { Text(t.nameTa + if (t == s.tamilBible) "  ✓" else "") },
                    onClick = { state.setTamilBible(t); open = false },
                )
            }
        }
    }
}

@Composable
private fun Reader(
    state: AppState, s: Settings, highlight: Int,
    onBooks: () -> Unit, onChapters: () -> Unit, onSearch: () -> Unit, onNavigate: (Int, Int) -> Unit,
) {
    val ctx = LocalContext.current
    val book = state.bible.book(s.readBook)
    val chapter = s.readChapter.coerceIn(1, book.chapters)
    val other = if (s.lang == Lang.EN) s.tamilBible else Translation.KJV
    val verses by produceState<List<String>?>(null, s.bible, book.n, chapter) {
        value = state.bible.chapter(s.bible, book.n, chapter)
    }
    val parallel by produceState<List<String>>(emptyList(), other, book.n, chapter, s.showBoth) {
        value = if (s.showBoth) state.bible.chapter(other, book.n, chapter) else emptyList()
    }
    var selected by remember(book.n, chapter) { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    LaunchedEffect(book.n, chapter, verses != null) {
        if (verses != null) listState.scrollToItem(if (highlight > 0) highlight else 0)
    }

    fun prev() {
        if (chapter > 1) onNavigate(book.n, chapter - 1)
        else if (book.n > 1) onNavigate(book.n - 1, state.bible.book(book.n - 1).chapters)
    }
    fun next() {
        if (chapter < book.chapters) onNavigate(book.n, chapter + 1)
        else if (book.n < 66) onNavigate(book.n + 1, 1)
    }

    Column(Modifier.fillMaxSize()) {
        // Toolbar: book / chapter / translation / font / search
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBooks) {
                Text(book.name(s.lang), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Filled.ArrowDropDown, null)
            }
            TextButton(onClick = onChapters) { Text("$chapter", fontWeight = FontWeight.Bold); Icon(Icons.Filled.ArrowDropDown, null) }
            Spacer(Modifier.weight(1f))
            TranslationPicker(state, s)
            IconButton(onClick = { state.setReaderFont(s.readerFontSp - 2) }) { Icon(Icons.Filled.TextDecrease, "Smaller") }
            IconButton(onClick = { state.setReaderFont(s.readerFontSp + 2) }) { Icon(Icons.Filled.TextIncrease, "Larger") }
            IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, tr("Search", "தேடு")) }
        }
        HorizontalDivider()

        val vs = verses
        if (vs == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Column
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(16.dp), modifier = Modifier.weight(1f)) {
            item {
                Text(book.name(s.lang) + " " + chapter, style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
            }
            itemsIndexed(vs) { i, text ->
                val n = i + 1
                if (text.isBlank()) return@itemsIndexed // verse joined with the previous one in this translation
                val isSel = selected == n
                val bg = when {
                    isSel -> MaterialTheme.colorScheme.primaryContainer
                    highlight == n -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.surface
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(bg)
                        .clickable { selected = if (isSel) 0 else n }.padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        buildAnnotatedString {
                            withStyle(SpanStyle(fontSize = (s.readerFontSp * 0.65f).sp, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary, baselineShift = BaselineShift.Superscript)) { append("$n ") }
                            append(text)
                        },
                        fontSize = s.readerFontSp.sp, lineHeight = (s.readerFontSp * 1.55f).sp,
                    )
                    val p = parallel.getOrNull(i)
                    if (!p.isNullOrBlank()) {
                        Text(p, fontSize = (s.readerFontSp - 3).sp, lineHeight = ((s.readerFontSp - 3) * 1.5f).sp,
                            fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp))
                    }
                    if (isSel) {
                        val ref = book.name(s.lang) + " $chapter:$n"
                        Row {
                            TextButton(onClick = { shareText(ctx, "“$text”\n— $ref (${s.bible.short})\n\n📖 Bible Wordings") }) {
                                Icon(Icons.Filled.Share, null); Text(" " + tr("Share", "பகிர்"))
                            }
                            TextButton(onClick = { copy(ctx, "“$text” — $ref") }) {
                                Icon(Icons.Filled.ContentCopy, null); Text(" " + tr("Copy", "நகல்"))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    OutlinedButton(onClick = { prev() }, enabled = !(book.n == 1 && chapter == 1)) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, null); Text(tr("Previous", "முந்தைய"))
                    }
                    OutlinedButton(onClick = { next() }, enabled = !(book.n == 66 && chapter == book.chapters)) {
                        Text(tr("Next", "அடுத்த")); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(sourceNote(s.bible), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun sourceNote(t: Translation) = when (t) {
    Translation.KJV -> "King James Version (public domain)"
    Translation.TA_UV -> "தமிழ் யூனியன் பதிப்பு — © Bible Society of India"
    Translation.TA_IRV -> "Indian Revised Version (Tamil) — CC BY-SA 4.0, freebiblesindia.in"
}

private fun copy(ctx: Context, text: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    cm?.setPrimaryClip(ClipData.newPlainText("verse", text))
    Toast.makeText(ctx, "✓", Toast.LENGTH_SHORT).show()
}

@Composable
private fun PaneHeader(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BookList(state: AppState, s: Settings, onPick: (Int) -> Unit, onBack: () -> Unit) {
    var nt by rememberSaveable { mutableStateOf(state.bible.book(s.readBook).newTestament) }
    Column(Modifier.fillMaxSize()) {
        PaneHeader(tr("Books of the Bible", "வேதாகமப் புத்தகங்கள்"), onBack)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            SegmentedButton(!nt, { nt = false }, SegmentedButtonDefaults.itemShape(0, 2)) {
                Text(tr("Old Testament (39)", "பழைய ஏற்பாடு (39)"), maxLines = 1)
            }
            SegmentedButton(nt, { nt = true }, SegmentedButtonDefaults.itemShape(1, 2)) {
                Text(tr("New Testament (27)", "புதிய ஏற்பாடு (27)"), maxLines = 1)
            }
        }
        val cur = state.bible.book(s.readBook)
        Card(
            Modifier.fillMaxWidth().padding(16.dp).clickable { onBack() },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        ) {
            Text("▶ " + tr("Continue reading", "தொடர்ந்து வாசி") + ": " + cur.name(s.lang) + " " + s.readChapter,
                Modifier.padding(14.dp), fontWeight = FontWeight.SemiBold)
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            items(state.bible.books.filter { it.newTestament == nt }, key = { it.n }) { b ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(b.n) }.padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(b.name(s.lang), Modifier.weight(1f), fontSize = 17.sp,
                        fontWeight = if (b.n == s.readBook) FontWeight.Bold else FontWeight.Normal)
                    if (s.lang == Lang.TA) Text(b.en + "  ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text("${b.chapters}", Modifier.padding(horizontal = 10.dp, vertical = 2.dp), fontSize = 12.sp)
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun ChapterGrid(state: AppState, s: Settings, bookN: Int, onPick: (Int) -> Unit, onBack: () -> Unit) {
    val b = state.bible.book(bookN)
    Column(Modifier.fillMaxSize()) {
        PaneHeader(b.name(s.lang) + " — " + tr("chapters", "அதிகாரங்கள்"), onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(56.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items((1..b.chapters).toList()) { c ->
                val current = bookN == s.readBook && c == s.readChapter
                Surface(
                    onClick = { onPick(c) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.aspectRatio(1f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("$c", fontWeight = FontWeight.SemiBold,
                            color = if (current) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPane(state: AppState, s: Settings, onOpen: (SearchHit) -> Unit, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableIntStateOf(0) } // 0 all, 1 OT, 2 NT
    var loading by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SearchHit>>(emptyList()) }

    LaunchedEffect(submitted, scope, s.bible) {
        if (submitted.isBlank()) { results = emptyList(); return@LaunchedEffect }
        loading = true
        results = state.bible.search(s.bible, submitted, when (scope) { 1 -> false; 2 -> true; else -> null })
        loading = false
    }

    Column(Modifier.fillMaxSize()) {
        PaneHeader(tr("Search the Bible", "வேதாகமத்தில் தேடு") + " (${s.bible.short})", onBack)
        OutlinedTextField(
            query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text(tr("e.g. shepherd, love, faith", "உ.தா. மேய்ப்பர், அன்பு, விசுவாசம்")) },
            singleLine = true,
            trailingIcon = { IconButton(onClick = { submitted = query.trim() }) { Icon(Icons.Filled.Search, null) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submitted = query.trim() }),
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(scope == 0, { scope = 0 }, { Text(tr("Whole Bible", "முழு வேதாகமம்")) })
            FilterChip(scope == 1, { scope = 1 }, { Text(tr("OT", "பழைய")) })
            FilterChip(scope == 2, { scope = 2 }, { Text(tr("NT", "புதிய")) })
        }
        when {
            loading -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            submitted.isNotBlank() && results.isEmpty() -> EmptyState(tr("No verses found.", "வசனங்கள் எதுவும் கிடைக்கவில்லை."))
            else -> {
                if (results.isNotEmpty()) {
                    Text(
                        tr("${results.size} verses", "${results.size} வசனங்கள்") + if (results.size >= 300) "+" else "",
                        Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.primary,
                    )
                }
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(results) { h ->
                        Column(Modifier.fillMaxWidth().clickable { onOpen(h) }) {
                            Text(state.bible.book(h.book).name(s.lang) + " ${h.chapter}:${h.verse}",
                                fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(highlightText(h.text, submitted), maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun highlightText(text: String, q: String) = buildAnnotatedString {
    var start = 0
    val color = MaterialTheme.colorScheme.secondaryContainer
    while (true) {
        val i = text.indexOf(q, start, ignoreCase = true)
        if (i < 0 || q.isEmpty()) { append(text.substring(start)); break }
        append(text.substring(start, i))
        withStyle(SpanStyle(background = color, fontWeight = FontWeight.Bold)) { append(text.substring(i, i + q.length)) }
        start = i + q.length
    }
}
