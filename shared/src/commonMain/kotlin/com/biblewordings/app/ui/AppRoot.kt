package com.biblewordings.app.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Translate
import kotlinx.datetime.toLocalDateTime
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.Time

import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material.icons.filled.Church
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Note
import com.biblewordings.app.data.Settings

private const val SUB_NONE = 0
private const val SUB_VERSES = 1
private const val SUB_LEARN = 2
private const val SUB_CHURCH = 3
private const val SUB_JOURNEY = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(initialTab: Int) {
    val platform = LocalPlatform.current
    val scope = rememberCoroutineScope()
    val state = remember { AppState(scope) }
    val s by state.prefs.settings.collectAsState(initial = null)
    val settings: Settings = s ?: return   // wait for first load (very fast)

    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) { tab = initialTab }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    var sub by rememberSaveable { mutableIntStateOf(SUB_NONE) }
    var openVerseId by rememberSaveable { mutableStateOf<Int?>(null) }
    var openStoryId by rememberSaveable { mutableStateOf<Int?>(null) }
    var openVideoId by rememberSaveable { mutableStateOf<String?>(null) }
    var learnVerseId by rememberSaveable { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<Note?>(null) }
    var bibleTarget by remember { mutableStateOf<BibleTarget?>(null) }
    var readingMode by rememberSaveable { mutableStateOf(false) }
    var quiet by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }

    Box(Modifier.fillMaxSize()) {
    CompositionLocalProvider(LocalLang provides settings.lang) {
        NoVoiceDialog()
        quiet?.let { (m, music) ->
            val v by androidx.compose.runtime.produceState("", settings.lang) {
                value = runCatching { com.biblewordings.app.data.DailyVerses.verse(settings).let { "“${it.text(settings.lang)}”\n— ${it.ref(settings.lang)}" } }.getOrDefault("")
            }
            QuietPrayerScreen(m, music, v, settings.lang) { quiet = null }
            return@CompositionLocalProvider
        }
        // ---- full-screen pages on top of the tabs ----
        when {
            showProfile -> { ProfileScreen(state, settings) { showProfile = false }; return@CompositionLocalProvider }
            editing != null -> { NoteEditor(editing!!, state) { editing = null }; return@CompositionLocalProvider }
            openStoryId != null -> {
                StoryDetail(state, settings, openStoryId!!,
                    onBack = { openStoryId = null },
                    onReadInBible = { b, c, v -> bibleTarget = BibleTarget(b, c, v); openStoryId = null; sub = SUB_NONE; tab = Tabs.BIBLE })
                return@CompositionLocalProvider
            }
            openVerseId != null -> {
                VerseDetail(state, settings, openVerseId!!,
                    onBack = { openVerseId = null },
                    onLearn = { learnVerseId = it; openVerseId = null; sub = SUB_LEARN })
                return@CompositionLocalProvider
            }
            sub == SUB_VERSES -> {
                SubPage(tr("Verse collection", "வசனத் தொகுப்பு"), { sub = SUB_NONE }) {
                    VersesScreen(state, settings) { openVerseId = it }
                }
                return@CompositionLocalProvider
            }
            sub == SUB_CHURCH -> {
                SubPage(tr("Church timings", "ஆலய நேரங்கள்"), { sub = SUB_NONE }) {
                    ChurchScreen(state, settings)
                }
                return@CompositionLocalProvider
            }
            sub == SUB_JOURNEY -> {
                SubPage(tr("My journey", "என் பயணம்"), { sub = SUB_NONE }) {
                    JourneyScreen(state, settings)
                }
                return@CompositionLocalProvider
            }
            sub == SUB_LEARN -> {
                SubPage(tr("Memorize", "மனப்பாடம்"), { sub = SUB_NONE }) {
                    LearnScreen(state, settings, learnVerseId)
                }
                return@CompositionLocalProvider
            }
        }

        // Registered before the tab content so the Bible tab's own back handling wins.
        PlatformBackHandler(enabled = tab != Tabs.TODAY) { tab = Tabs.TODAY }
        var askExit by remember { mutableStateOf(false) }
        PlatformBackHandler(enabled = tab == Tabs.TODAY) { askExit = true }
        if (askExit) {
            AlertDialog(
                onDismissRequest = { askExit = false },
                icon = { Text("✝", fontSize = 28.sp) },
                title = { Text(tr("Exit Bible Wordings?", "Bible Wordings-ஐ விட்டு வெளியேறவா?")) },
                text = { Text(tr("May God bless your day. 🙏", "தேவன் உங்கள் நாளை ஆசீர்வதிப்பாராக. 🙏")) },
                confirmButton = { TextButton(onClick = { askExit = false; platform.exitApp() }) { Text(tr("Exit", "வெளியேறு")) } },
                dismissButton = { TextButton(onClick = { askExit = false }) { Text(tr("Stay", "இங்கேயே இரு")) } },
            )
        }

        val titles = listOf(
            tr("Bible Wordings", "வேத வசனங்கள்"), tr("Holy Bible", "பரிசுத்த வேதாகமம்"),
            tr("Bible Stories", "வேதாகமக் கதைகள்"), tr("Prayer", "ஜெபம்"), tr("My church", "என் திருச்சபை"),
        )
        val fullScreen = readingMode && tab == Tabs.BIBLE
        Scaffold(
            topBar = {
                if (!fullScreen) CenterAlignedTopAppBar(
                    title = { Text(titles[tab], fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        LanguageButton(settings.lang) { state.setLang(it) }
                    },
                    actions = {
                        IconButton(onClick = { showProfile = true }) { AvatarView(settings.avatar, settings.profile.name, 30.dp) }
                    },
                )
            },
            bottomBar = {
                // Floating, narrower menu; hidden while typing so the keyboard has room.
                if (!fullScreen && WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) == 0) FloatingNavBar(
                    items = listOf(
                        Icons.Filled.Today to tr("Today", "இன்று"),
                        Icons.AutoMirrored.Filled.MenuBook to tr("Bible", "வேதாகமம்"),
                        Icons.Filled.AutoStories to tr("Stories", "கதைகள்"),
                        Icons.Filled.VolunteerActivism to tr("Pray", "ஜெபம்"),
                        Icons.Filled.Church to tr("Church", "சபை"),
                    ),
                    selected = tab, onSelect = { tab = it },
                )
            },
        ) { pad ->
            Box(Modifier.padding(if (fullScreen) androidx.compose.foundation.layout.PaddingValues(0.dp) else pad).fillMaxSize()) {
                androidx.compose.animation.AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260)) +
                            androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(300)) { it / 12 * dir }) togetherWith
                            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160))
                    },
                    label = "tabs",
                ) { shown ->
                when (shown) {
                    Tabs.TODAY -> TodayScreen(state, settings,
                        onLearn = { learnVerseId = null; sub = SUB_LEARN },
                        onPray = { tab = Tabs.PRAY },
                        onVerses = { sub = SUB_VERSES },
                        onStory = { openStoryId = it },
                        onBible = { tab = Tabs.BIBLE },
                        onBibleAt = { b, c -> bibleTarget = BibleTarget(b, c, 0); tab = Tabs.BIBLE },
                        onPlans = { bibleTarget = BibleTarget(0, 0, 0, PAGE_PLANS); tab = Tabs.BIBLE },
                        onMarks = { bibleTarget = BibleTarget(0, 0, 0, PAGE_MARKS); tab = Tabs.BIBLE },
                        onChurch = { sub = SUB_CHURCH },
                        onVideo = { openVideoId = it },
                        onVideos = { tab = Tabs.SERMONS },
                        onJourney = { sub = SUB_JOURNEY })
                    Tabs.BIBLE -> BibleScreen(state, settings, bibleTarget, { bibleTarget = null },
                        immersive = readingMode, onImmersive = { readingMode = it })
                    Tabs.STORIES -> StoriesScreen(state, settings) { openStoryId = it }
                    Tabs.PRAY -> PrayScreen(state, settings, onQuiet = { m, music -> quiet = m to music }) { sub = SUB_CHURCH }
                    Tabs.SERMONS -> ChurchTabScreen(state, settings, onOpenVideo = { openVideoId = it }, onEditNote = { editing = it },
                        onBibleAt = { b, c -> bibleTarget = BibleTarget(b, c, 0); tab = Tabs.BIBLE })
                }
                }
            }
        }

        // Video player sits on top of the tabs, so sliding it down shows the app underneath.
        if (openVideoId != null) {
                VideoPlayerScreen(state, settings, openVideoId!!,
                    onBack = { openVideoId = null },
                    onOpen = { openVideoId = it },
                    onTakeNotes = { v ->
                        val date = v.publishedAt?.let { kotlinx.datetime.TimeZone.currentSystemDefault().let { z -> it.toLocalDateTime(z).date } } ?: Time.today()
                        editing = Note(
                            id = Time.nowMillis(), type = com.biblewordings.app.data.NoteType.SERMON, date = date.toString(),
                            title = v.title, preacher = v.channelTitle, church = settings.profile.church,
                            body = "▶ " + v.watchUrl + "\n\n",
                        )
                    })
        }
    }
    CelebrationOverlay(settings.lang)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    PlatformBackHandler(onBack = onBack)
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        )
    }) { pad -> Box(Modifier.padding(pad).fillMaxSize()) { content() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VerseDetail(state: AppState, s: Settings, id: Int, onBack: () -> Unit, onLearn: (Int) -> Unit) {
    val platform = LocalPlatform.current
    val v = state.verses.byId(id) ?: run { onBack(); return }
    PlatformBackHandler(onBack = onBack)
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(v.ref(s.lang)) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = { TextButton(onClick = { onLearn(v.id) }) { Text(tr("Memorize", "மனப்பாடம்")) } },
        )
    }) { pad ->
        Box(Modifier.padding(pad).padding(16.dp)) {
            VerseCard(v, state.verses.topicOf(v), s.lang, s.showBoth,
                isFavorite = v.id in s.favorites,
                onFavorite = { state.toggleFavorite(v.id) },
                onShare = { shareVerse(v, s.lang, s.showBoth, s.second) },
                second = s.second,
                minHeight = 480.dp)
        }
    }
}


/** Top-bar language switch: shows the current language, opens a list of all five. */
@Composable
fun LanguageButton(current: Lang, onPick: (Lang) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { open = true }) {
            Icon(Icons.Filled.Translate, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text(current.short)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            Lang.entries.forEach { l ->
                DropdownMenuItem(
                    text = { Text(l.label, fontWeight = if (l == current) FontWeight.Bold else FontWeight.Normal) },
                    trailingIcon = { if (l == current) Icon(Icons.Filled.Check, null) },
                    onClick = { open = false; onPick(l) },
                )
            }
        }
    }
}
