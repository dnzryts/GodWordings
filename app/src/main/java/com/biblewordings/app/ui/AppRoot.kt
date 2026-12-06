package com.biblewordings.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.School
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Note
import com.biblewordings.app.data.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(initialTab: Int) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { AppState(ctx.applicationContext, scope) }
    val s by state.prefs.settings.collectAsState(initial = null)
    val settings: Settings = s ?: return   // wait for first load (very fast)

    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) { tab = initialTab }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    var openVerseId by rememberSaveable { mutableStateOf<Int?>(null) }
    var learnVerseId by rememberSaveable { mutableStateOf<Int?>(null) }
    var editing by remember { mutableStateOf<Note?>(null) }

    CompositionLocalProvider(LocalLang provides settings.lang) {
        when {
            showProfile -> { ProfileScreen(state, settings) { showProfile = false }; return@CompositionLocalProvider }
            editing != null -> { NoteEditor(editing!!, state) { editing = null }; return@CompositionLocalProvider }
            openVerseId != null -> {
                VerseDetail(state, settings, openVerseId!!,
                    onBack = { openVerseId = null },
                    onLearn = { learnVerseId = it; openVerseId = null; tab = Tabs.LEARN })
                return@CompositionLocalProvider
            }
        }

        val titles = listOf(
            tr("Bible Wordings", "வேத வசனங்கள்"), tr("Verses", "வசனங்கள்"),
            tr("Learn", "கற்றல்"), tr("Prayer", "ஜெபம்"), tr("My Notes", "என் குறிப்புகள்"),
        )
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = { Text(titles[tab], fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        TextButton(onClick = { state.setLang(if (settings.lang == Lang.EN) Lang.TA else Lang.EN) }) {
                            Text(if (settings.lang == Lang.EN) "தமிழ்" else "EN")
                        }
                    },
                    actions = {
                        IconButton(onClick = { showProfile = true }) { Icon(Icons.Filled.AccountCircle, tr("Profile", "சுயவிவரம்")) }
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    val items = listOf(
                        Icons.Filled.Today to tr("Today", "இன்று"),
                        Icons.AutoMirrored.Filled.MenuBook to tr("Verses", "வசனங்கள்"),
                        Icons.Filled.School to tr("Learn", "கற்றல்"),
                        Icons.Filled.VolunteerActivism to tr("Pray", "ஜெபம்"),
                        Icons.Filled.EditNote to tr("Notes", "குறிப்புகள்"),
                    )
                    items.forEachIndexed { i, (icon, label) ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = { Icon(icon, null) }, label = { Text(label, maxLines = 1) },
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad).fillMaxSize()) {
                when (tab) {
                    Tabs.TODAY -> TodayScreen(state, settings,
                        onLearn = { learnVerseId = null; tab = Tabs.LEARN }, onPray = { tab = Tabs.PRAY })
                    Tabs.VERSES -> VersesScreen(state, settings) { openVerseId = it }
                    Tabs.LEARN -> LearnScreen(state, settings, learnVerseId)
                    Tabs.PRAY -> PrayScreen(state, settings)
                    Tabs.NOTES -> NotesScreen(state, settings) { editing = it }
                }
            }
        }
        BackHandler(enabled = tab != Tabs.TODAY) { tab = Tabs.TODAY }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VerseDetail(state: AppState, s: Settings, id: Int, onBack: () -> Unit, onLearn: (Int) -> Unit) {
    val ctx = LocalContext.current
    val v = state.verses.byId(id) ?: run { onBack(); return }
    BackHandler(onBack = onBack)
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
                onShare = { shareVerse(ctx, v, s.lang, s.showBoth) },
                minHeight = 480.dp)
        }
    }
}
