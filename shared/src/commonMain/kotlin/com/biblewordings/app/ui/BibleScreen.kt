package com.biblewordings.app.ui

import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import com.biblewordings.app.share.ShareCards
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.Time

import kotlinx.coroutines.flow.drop
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Stop
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.collectAsState
import com.biblewordings.app.data.Mark
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.launch
import kotlin.math.abs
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
import androidx.compose.material3.LocalContentColor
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
data class BibleTarget(val book: Int, val chapter: Int, val verse: Int, val page: Int = PAGE_READ)

const val PAGE_READ = 0
const val PAGE_PLANS = 1
const val PAGE_MARKS = 2

/** Highlight colours 1..4: yellow, green, blue, pink. */
val HIGHLIGHTS = listOf(Color(0xFFFFE066), Color(0xFF8FD694), Color(0xFF8EC5FF), Color(0xFFFF9EC4))

private const val MODE_READ = 0
private const val MODE_BOOKS = 1
private const val MODE_CHAPTERS = 2
private const val MODE_SEARCH = 3
private const val MODE_PLANS = 4
private const val MODE_PLAN = 5
private const val MODE_MARKS = 6

/**
 * Full Bible: Old & New Testament book list, chapter picker, reader and search.
 * English uses the KJV; Tamil uses the Union Version or IRV (switchable).
 */
@Composable
fun BibleScreen(
    state: AppState, s: Settings, target: BibleTarget?, onTargetUsed: () -> Unit,
    immersive: Boolean, onImmersive: (Boolean) -> Unit,
) {
    var mode by rememberSaveable { mutableIntStateOf(MODE_READ) }
    // The reader's position lives here (and is saved in the background), so a jump from a story,
    // plan or search can never be overwritten by an older saved position.
    val startAt = target?.takeIf { it.page == PAGE_READ && it.book in 1..66 }
    var posBook by rememberSaveable { mutableIntStateOf(startAt?.book ?: s.readBook) }
    var posChapter by rememberSaveable { mutableIntStateOf(startAt?.chapter ?: s.readChapter) }
    fun goTo(book: Int, chapter: Int) {
        if (book !in 1..66) return
        posBook = book
        posChapter = chapter.coerceIn(1, state.bible.book(book).chapters)
        state.setReadPos(posBook, posChapter)
    }
    var pickBook by rememberSaveable { mutableIntStateOf(posBook) }
    var highlight by rememberSaveable { mutableIntStateOf(0) }
    var planId by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(target) {
        if (target != null) {
            when (target.page) {
                PAGE_PLANS -> mode = MODE_PLANS
                PAGE_MARKS -> mode = MODE_MARKS
                else -> {
                    goTo(target.book, target.chapter)
                    highlight = target.verse
                    mode = MODE_READ
                }
            }
            onTargetUsed()
        }
    }
    PlatformBackHandler(enabled = mode != MODE_READ) {
        mode = when (mode) {
            MODE_CHAPTERS -> MODE_BOOKS
            MODE_PLAN -> MODE_PLANS
            else -> MODE_READ
        }
    }
    PlatformBackHandler(enabled = mode == MODE_READ && immersive) { onImmersive(false) }

    fun open(book: Int, chapter: Int, verse: Int = 0) {
        goTo(book, chapter); highlight = verse; mode = MODE_READ
    }

    if (mode != MODE_READ && immersive) LaunchedEffect(Unit) { onImmersive(false) }
    when (mode) {
        MODE_BOOKS -> BookList(state, s, onPick = { pickBook = it; mode = MODE_CHAPTERS }, onBack = { mode = MODE_READ })
        MODE_CHAPTERS -> ChapterGrid(state, s, pickBook, onPick = { open(pickBook, it) }, onBack = { mode = MODE_BOOKS })
        MODE_SEARCH -> SearchPane(state, s, onOpen = { open(it.book, it.chapter, it.verse) }, onBack = { mode = MODE_READ })
        MODE_PLANS -> PlansPane(state, s, onOpenPlan = { planId = it; mode = MODE_PLAN }, onBack = { mode = MODE_READ })
        MODE_PLAN -> PlanDetailPane(state, s, planId, onRead = { b, c -> open(b, c) }, onBack = { mode = MODE_PLANS })
        MODE_MARKS -> MarksPane(state, s, onOpen = { b, c, v -> open(b, c, v) }, onBack = { mode = MODE_READ })
        else -> Reader(state, s, posBook, posChapter, { b, c -> if (b != posBook || c != posChapter) goTo(b, c) },
            highlight, immersive, onImmersive,
            onBooks = { mode = MODE_BOOKS },
            onChapters = { pickBook = posBook; mode = MODE_CHAPTERS },
            onSearch = { mode = MODE_SEARCH },
            onPlans = { mode = MODE_PLANS },
            onMarks = { mode = MODE_MARKS })
    }
}

@Composable
private fun TranslationPicker(state: AppState, s: Settings, tint: Color = Color.Unspecified) {
    var open by remember { mutableStateOf(false) }
    val choices = Translation.forLang(s.lang)
    Box {
        // Compact so the reader's toolbar keeps room for listen, search, reading mode and the menu.
        androidx.compose.material3.OutlinedButton(
            onClick = { if (choices.size > 1) open = true },
            contentPadding = PaddingValues(start = 10.dp, end = if (choices.size > 1) 2.dp else 10.dp),
            modifier = Modifier.height(32.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, (if (tint == Color.Unspecified) LocalContentColor.current else tint).copy(alpha = 0.4f)),
        ) {
            Text(s.bible.short, color = tint, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            if (choices.size > 1) Icon(Icons.Filled.ArrowDropDown, null, tint = if (tint == Color.Unspecified) LocalContentColor.current else tint)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { t ->
                DropdownMenuItem(
                    text = { Text(t.native + if (t == s.bible) "  ✓" else "") },
                    onClick = { state.setBible(t); open = false },
                )
            }
        }
    }
}

private data class PaperTheme(val bg: Color, val text: Color, val sub: Color, val accent: Color, val selected: Color, val mark: Color)

private val PAPER = listOf(
    PaperTheme(Color(0xFFFFFDF8), Color(0xFF1F1B16), Color(0xFF6B6359), Color(0xFF1B6FA8), Color(0xFFDDEFFC), Color(0xFFFFF0CC)),
    PaperTheme(Color(0xFFF4ECD8), Color(0xFF433422), Color(0xFF7A6A55), Color(0xFF8B5A2B), Color(0xFFE8D9B8), Color(0xFFEBD9A8)),
    PaperTheme(Color(0xFF141414), Color(0xFFD9D4CA), Color(0xFF8E887E), Color(0xFF9FD3F5), Color(0xFF1A3446), Color(0xFF3A3220)),
)

/** Page colours to use: the chosen one, or (auto) paper by day and night colours when the phone is in dark mode. */
@Composable
private fun paperIndex(s: Settings): Int =
    if (s.readerTheme == 3) (if (androidx.compose.foundation.isSystemInDarkTheme()) 2 else 0) else s.readerTheme.coerceIn(0, 2)

/** Hides the status & navigation bars and keeps the screen on while reading (per platform). */
@Composable
internal fun ImmersiveEffect(on: Boolean) = LocalPlatform.current.Immersive(on)

/**
 * Book-style reader: one chapter per page, swipe left/right to turn pages (with a 3-D page-turn
 * animation) through the whole Bible. Reading mode hides all bars; tap the page to show controls.
 */
@Composable
private fun Reader(
    state: AppState, s: Settings, posBook: Int, posChapter: Int, onSettled: (Int, Int) -> Unit,
    highlight: Int, immersive: Boolean, onImmersive: (Boolean) -> Unit,
    onBooks: () -> Unit, onChapters: () -> Unit, onSearch: () -> Unit, onPlans: () -> Unit, onMarks: () -> Unit,
) {
    val pages = state.bible.pages
    val startPage = remember { state.bible.pageOf(posBook, posChapter) }
    val pager = rememberPagerState(initialPage = startPage) { pages.size }
    val scope = rememberCoroutineScope()
    val paper = PAPER[paperIndex(s)]
    var controls by remember { mutableStateOf(true) }

    ImmersiveEffect(immersive)
    LaunchedEffect(immersive) { controls = !immersive }

    // Follow position changes from outside (book list, stories, search)…
    LaunchedEffect(posBook, posChapter) {
        val target = state.bible.pageOf(posBook, posChapter)
        if (pager.currentPage != target) pager.scrollToPage(target)
    }
    // …and save where the reader settles.
    LaunchedEffect(pager) {
        // Only pages the reader actually swiped to: skip the first value (the page we opened on).
        snapshotFlow { pager.settledPage }.drop(1).collect { p ->
            val (b, c) = pages[p]
            onSettled(b, c)
        }
    }

    // Count a reading day for the streak after 20 seconds on a chapter.
    LaunchedEffect(pager.settledPage) {
        kotlinx.coroutines.delay(20_000)
        val (rb, rc) = pages[pager.settledPage]
        Joy.chapter(rb, rc)
    }

    val (curBook, curChapter) = pages[pager.currentPage]
    val book = state.bible.book(curBook)

    // Read-aloud: when a chapter ends, turn the page and keep reading.
    val finished = ReadAloud.finished
    LaunchedEffect(finished) {
        val (fb, fc) = finished ?: return@LaunchedEffect
        val next = state.bible.pageOf(fb, fc) + 1
        if (next >= pages.size) { ReadAloud.stop(); return@LaunchedEffect }
        pager.animateScrollToPage(next)
        val (nb, nc) = pages[next]
        val text = state.bible.chapter(s.bible, nb, nc)
        ReadAloud.start(nb, nc, text, if (s.bible.lang == Lang.TA) "ta" else "en")
    }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { ReadAloud.stop() } }
    // Language / version switched while listening: keep reading the same verse in the new text and voice.
    LaunchedEffect(s.bible) {
        if (!ReadAloud.playing) return@LaunchedEffect
        val b = ReadAloud.book; val c = ReadAloud.chapter
        val text = state.bible.chapter(s.bible, b, c)
        ReadAloud.switchText(b, c, text, if (s.bible.lang == Lang.TA) "ta" else "en")
    }

    Box(Modifier.fillMaxSize().background(paper.bg)) {
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(visible = !immersive || controls) {
                ReaderToolbar(state, s, book.name(s.lang), curChapter, paper, immersive,
                    onBooks, onChapters, onSearch, onImmersive, onPlans, onMarks,
                    listening = ReadAloud.playing,
                    onListen = {
                        if (ReadAloud.playing) ReadAloud.stop()
                        else scope.launch {
                            val text = state.bible.chapter(s.bible, curBook, curChapter)
                            ReadAloud.start(curBook, curChapter, text, if (s.bible.lang == Lang.TA) "ta" else "en")
                        }
                    })
            }
            HorizontalPager(
                state = pager,
                beyondViewportPageCount = 1,
                key = { it },
                modifier = Modifier.weight(1f),
            ) { page ->
                val (b, c) = pages[page]
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        // Page-turn: pages rotate around their spine and dim slightly as they move.
                        val o = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        val a = abs(o).coerceIn(0f, 1f)
                        cameraDistance = 14f * density
                        transformOrigin = TransformOrigin(if (o > 0) 1f else 0f, 0.5f)
                        rotationY = o.coerceIn(-1f, 1f) * -35f
                        scaleX = 1f - 0.08f * a; scaleY = 1f - 0.08f * a
                        alpha = 1f - 0.35f * a
                    }.background(paper.bg)
                ) {
                    ChapterPage(state, s, b, c, if (b == posBook && c == posChapter) highlight else 0, paper,
                        onTap = { if (immersive) controls = !controls })
                }
            }
            ListenBar(if (s.bible.lang == Lang.TA) "ta" else "en", paper.bg, paper.text, paper.accent)
            AnimatedVisibility(visible = immersive && controls && !ReadAloud.playing) {
                ReaderBottomBar(s, paper,
                    onPrev = { scope.launch { pager.animateScrollToPage((pager.currentPage - 1).coerceAtLeast(0)) } },
                    onNext = { scope.launch { pager.animateScrollToPage((pager.currentPage + 1).coerceAtMost(pages.size - 1)) } },
                    onFont = { state.setReaderFont(s.readerFontSp + it) },
                    // Auto → Paper → Sepia → Night → Auto
                    onTheme = { state.setReaderTheme(when (s.readerTheme) { 3 -> 0; 0 -> 1; 1 -> 2; else -> 3 }) })
            }
        }
        if (immersive && !controls) {
            IconButton(
                onClick = { controls = true },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)
                    .clip(CircleShape).background(paper.sub.copy(alpha = 0.18f)),
            ) { Icon(Icons.Filled.MoreHoriz, tr("Show controls", "கட்டுப்பாடுகளைக் காட்டு"), tint = paper.text) }
        }
    }
}

@Composable
private fun ReaderToolbar(
    state: AppState, s: Settings, bookName: String, chapter: Int, paper: PaperTheme, immersive: Boolean,
    onBooks: () -> Unit, onChapters: () -> Unit, onSearch: () -> Unit, onImmersive: (Boolean) -> Unit,
    onPlans: () -> Unit, onMarks: () -> Unit, listening: Boolean = false, onListen: () -> Unit = {},
) {
    var menu by remember { mutableStateOf(false) }
    Column(Modifier.background(paper.bg)) {
        Row(
            Modifier.fillMaxWidth().then(if (immersive) Modifier.statusBarsPadding() else Modifier).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (immersive) IconButton(onClick = { onImmersive(false) }) { Icon(Icons.Filled.Close, tr("Exit reading mode", "வாசிப்பு முறையிலிருந்து வெளியேறு"), tint = paper.text) }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBooks, modifier = Modifier.weight(1f, fill = false), contentPadding = PaddingValues(start = 8.dp, end = 0.dp)) {
                    Text(bookName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = paper.text, modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.Filled.ArrowDropDown, null, tint = paper.text)
                }
                TextButton(onClick = onChapters, contentPadding = PaddingValues(start = 4.dp, end = 0.dp)) {
                    Text("$chapter", fontWeight = FontWeight.Bold, color = paper.text); Icon(Icons.Filled.ArrowDropDown, null, tint = paper.text)
                }
            }
            TranslationPicker(state, s, paper.text)
            IconButton(onClick = onListen, modifier = Modifier.size(40.dp)) {
                Icon(if (listening) Icons.Filled.Stop else Icons.Filled.Headphones,
                    if (listening) tr("Stop reading aloud", "வாசிப்பதை நிறுத்து") else tr("Listen", "கேளுங்கள்"),
                    tint = if (listening) paper.accent else paper.text)
            }
            IconButton(onClick = onSearch, modifier = Modifier.size(40.dp)) { Icon(Icons.Filled.Search, tr("Search", "தேடு"), tint = paper.text) }
            if (!immersive) IconButton(onClick = { onImmersive(true) }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Fullscreen, tr("Reading mode", "வாசிப்பு முறை"), tint = paper.accent)
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(40.dp)) { Icon(Icons.Filled.MoreVert, tr("More", "மேலும்"), tint = paper.text) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(tr("Reading plans", "வாசிப்புத் திட்டங்கள்")) },
                        leadingIcon = { Icon(Icons.Filled.EventNote, null) }, onClick = { menu = false; onPlans() })
                    DropdownMenuItem(text = { Text(tr("Highlights & bookmarks", "குறியீடுகள் & புத்தகக்குறிகள்")) },
                        leadingIcon = { Icon(Icons.Filled.Bookmarks, null) }, onClick = { menu = false; onMarks() })
                }
            }
        }
        HorizontalDivider(color = paper.sub.copy(alpha = 0.2f))
    }
}

@Composable
private fun ReaderBottomBar(s: Settings, paper: PaperTheme, onPrev: () -> Unit, onNext: () -> Unit, onFont: (Int) -> Unit, onTheme: () -> Unit) {
    Column(Modifier.background(paper.bg).navigationBarsPadding()) {
        HorizontalDivider(color = paper.sub.copy(alpha = 0.2f))
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, tr("Previous", "முந்தைய"), tint = paper.text) }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onFont(-2) }) { Icon(Icons.Filled.TextDecrease, "A-", tint = paper.text) }
            Text("${s.readerFontSp}", color = paper.sub)
            IconButton(onClick = { onFont(2) }) { Icon(Icons.Filled.TextIncrease, "A+", tint = paper.text) }
            IconButton(onClick = onTheme) { Icon(Icons.Filled.Contrast, tr("Page colour", "பக்க நிறம்"), tint = paper.text) }
            Text(
                when (s.readerTheme) {
                    3 -> tr("Auto", "தானியங்கி"); 0 -> tr("Paper", "வெள்ளை"); 1 -> tr("Sepia", "பழுப்பு"); else -> tr("Night", "இரவு")
                }, color = paper.sub, style = MaterialTheme.typography.labelMedium,
            )
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, tr("Next", "அடுத்த"), tint = paper.text) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChapterPage(
    state: AppState, s: Settings, bookN: Int, chapter: Int, highlight: Int, paper: PaperTheme, onTap: () -> Unit,
) {
    val platform = LocalPlatform.current
    val tm = rememberTextMeasurer()
    var imageShare by remember { mutableStateOf<Pair<PendingShare.Verse, com.biblewordings.app.data.Scene>?>(null) }
    imageShare?.let { (v, sc) -> ShareVerseDialog(v.text, v.ref, v.tamil, sc) { imageShare = null } }
    val clipboard = LocalClipboardManager.current
    val book = state.bible.book(bookN)
    val other = s.bibleFor(s.second)
    val verses by produceState<List<String>?>(null, s.bible, bookN, chapter) {
        value = state.bible.chapter(s.bible, bookN, chapter)
    }
    val parallel by produceState<List<String>>(emptyList(), other, bookN, chapter, s.showBoth) {
        value = if (s.showBoth) state.bible.chapter(other, bookN, chapter) else emptyList()
    }
    var selected by remember { mutableIntStateOf(0) }
    var noteFor by remember { mutableIntStateOf(0) }
    val marks by state.marks.marks.collectAsState()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    LaunchedEffect(verses != null, highlight) {
        if (verses != null && highlight > 0) listState.scrollToItem(highlight)
    }
    val aloud = if (ReadAloud.isOn(bookN, chapter)) ReadAloud.verse else 0
    LaunchedEffect(aloud) { if (aloud > 0 && verses != null) listState.animateScrollToItem(aloud, -120) }
    val serif = if (s.lang == Lang.EN) FontFamily.Serif else FontFamily.Default
    val fs = s.readerFontSp

    val vs = verses
    if (vs == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = paper.accent) }
        return
    }
    if (noteFor > 0) {
        val n = noteFor
        var draft by remember(n) { mutableStateOf(state.marks.get(bookN, chapter, n).note) }
        AlertDialog(
            onDismissRequest = { noteFor = 0 },
            title = { Text(book.name(s.lang) + " $chapter:$n") },
            text = {
                OutlinedTextField(draft, { draft = it }, Modifier.fillMaxWidth().height(160.dp),
                    placeholder = { Text(tr("What is God saying to you in this verse?", "இந்த வசனத்தின் மூலம் தேவன் உங்களுக்குச் சொல்வது என்ன?")) })
            },
            confirmButton = { TextButton(onClick = { state.setVerseNote(bookN, chapter, n, draft); if (draft.isNotBlank()) Joy.mark(com.biblewordings.app.data.Step.REFLECT); noteFor = 0; selected = 0 }) { Text(tr("Save", "சேமி")) } },
            dismissButton = { TextButton(onClick = { noteFor = 0 }) { Text(tr("Cancel", "ரத்து")) } },
        )
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 48.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Column(Modifier.fillMaxWidth().clickable { onTap() }.padding(bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(book.name(s.lang).uppercase(), color = paper.sub, letterSpacing = 2.sp, fontSize = 13.sp)
                Text("$chapter", color = paper.accent, fontSize = 44.sp, fontFamily = serif, fontWeight = FontWeight.Light)
            }
        }
        itemsIndexed(vs) { i, text ->
            val n = i + 1
            if (text.isBlank()) return@itemsIndexed // verse joined with the previous one in this translation
            val isSel = selected == n
            val mark = marks[Mark.keyOf(bookN, chapter, n)]
            val bg = when {
                isSel -> paper.selected
                ReadAloud.isOn(bookN, chapter) && ReadAloud.verse == n -> paper.accent.copy(alpha = 0.16f)
                mark != null && mark.color > 0 -> HIGHLIGHTS[mark.color - 1].copy(alpha = if (paperIndex(s) == 2) 0.28f else 0.42f)
                highlight == n -> paper.mark
                else -> Color.Transparent
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(bg)
                    .combinedClickable(
                        onClick = { selected = if (isSel) 0 else n },
                        onLongClick = { selected = if (isSel) 0 else n },
                    )
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            ) {
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontSize = (fs * 0.62f).sp, fontWeight = FontWeight.Bold,
                            color = paper.accent, baselineShift = BaselineShift.Superscript)) { append("$n ") }
                        if (mark?.bookmark == true) withStyle(SpanStyle(color = paper.accent)) { append("🔖 ") }
                        append(text)
                    },
                    color = paper.text, fontFamily = serif,
                    fontSize = fs.sp, lineHeight = (fs * 1.65f).sp,
                )
                val p = parallel.getOrNull(i)
                if (!p.isNullOrBlank()) {
                    Text(p, fontSize = (fs - 3).sp, lineHeight = ((fs - 3) * 1.55f).sp,
                        fontStyle = FontStyle.Italic, color = paper.sub, modifier = Modifier.padding(top = 2.dp))
                }
                if (mark != null && mark.note.isNotBlank()) {
                    Text("📝 " + mark.note, fontSize = (fs - 4).sp, color = paper.sub, fontStyle = FontStyle.Italic,
                        modifier = Modifier.padding(top = 2.dp).clickable { noteFor = n })
                }
                if (isSel) {
                    val ref = book.name(s.lang) + " $chapter:$n"
                    VerseActions(
                        paper = paper, mark = mark ?: Mark(bookN, chapter, n),
                        onColor = { c -> state.setColor(bookN, chapter, n, c) },
                        onBookmark = { state.toggleBookmark(bookN, chapter, n) },
                        onNote = { noteFor = n },
                        onShare = { shareText("“$text”\n— $ref (${s.bible.short})\n\n📖 Bible Wordings"); Joy.mark(com.biblewordings.app.data.Step.SHARE); selected = 0 },
                        onImage = {
                            selected = 0
                            // Same share card as Today: church logo/name and backgrounds, Instagram / WhatsApp.
                            imageShare = PendingShare.Verse(text, ref, s.bible.lang == Lang.TA) to com.biblewordings.app.data.Scene.entries[(bookN + chapter) % 5]
                        },
                        onCopy = { clipboard.setText(AnnotatedString("“$text” — $ref")); platform.toast("✓"); selected = 0 },
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
        item {
            Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("❦", color = paper.sub, fontSize = 20.sp)
                Spacer(Modifier.height(6.dp))
                Text(tr("Swipe ← for the next chapter", "அடுத்த அதிகாரத்துக்கு ← தள்ளவும்"), color = paper.sub, fontSize = 13.sp)
                Text(tr("Tap a verse to highlight, bookmark, share or copy", "வண்ணமிட, புத்தகக்குறியிட, பகிர அல்லது நகலெடுக்க வசனத்தைத் தொடவும்"), color = paper.sub, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Text(sourceNote(s.bible), color = paper.sub, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun VerseActions(
    paper: PaperTheme, mark: Mark,
    onColor: (Int) -> Unit, onBookmark: () -> Unit, onNote: () -> Unit,
    onShare: () -> Unit, onImage: () -> Unit, onCopy: () -> Unit,
) {
    Column(Modifier.padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HIGHLIGHTS.forEachIndexed { i, c ->
                val on = mark.color == i + 1
                Box(
                    Modifier.padding(end = 10.dp).size(30.dp).clip(CircleShape).background(c)
                        .border(if (on) 3.dp else 1.dp, if (on) paper.text else paper.sub.copy(alpha = 0.4f), CircleShape)
                        .clickable { onColor(if (on) 0 else i + 1) }
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onBookmark) {
                Icon(if (mark.bookmark) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, tr("Bookmark", "புத்தகக்குறி"), tint = paper.accent)
            }
            IconButton(onClick = onNote) { Icon(Icons.Filled.EditNote, tr("Note", "குறிப்பு"), tint = paper.accent) }
        }
        Row {
            TextButton(onClick = onShare) { Icon(Icons.Filled.Share, null, tint = paper.accent); Text(" " + tr("Share", "பகிர்"), color = paper.accent) }
            TextButton(onClick = onImage) { Icon(Icons.Filled.Image, null, tint = paper.accent); Text(" " + tr("Image", "படம்"), color = paper.accent) }
            TextButton(onClick = onCopy) { Icon(Icons.Filled.ContentCopy, null, tint = paper.accent); Text(" " + tr("Copy", "நகல்"), color = paper.accent) }
        }
    }
}

private fun sourceNote(t: Translation) = t.credit


@Composable
internal fun PaneHeader(title: String, onBack: () -> Unit) {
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
                    if (s.lang != Lang.EN) Text(b.en + "  ", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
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
                        trf("{0} verses", "{0} வசனங்கள்", results.size) + if (results.size >= 300) "+" else "",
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
