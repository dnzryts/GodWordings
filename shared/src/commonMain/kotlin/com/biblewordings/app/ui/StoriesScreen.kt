package com.biblewordings.app.ui

import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.Time

import kotlinx.coroutines.launch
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.background
import com.biblewordings.app.data.Settings
import com.biblewordings.app.data.Story

private fun storyRef(state: AppState, st: Story, s: Settings) =
    state.bible.book(st.book).name(s.lang) + " " + st.chapters

/** Grid of Bible stories with Doré engravings. */
@Composable
fun StoriesScreen(state: AppState, s: Settings, onOpen: (Int) -> Unit) {
    var filter by rememberSaveable { mutableStateOf(0) } // 0 all, 1 OT, 2 NT
    val list = state.stories.stories.filter {
        filter == 0 || (filter == 1 && !it.newTestament) || (filter == 2 && it.newTestament)
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(160.dp),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(filter == 0, { filter = 0 }, { Text(tr("All", "அனைத்தும்")) })
                FilterChip(filter == 1, { filter = 1 }, { Text(tr("Old Testament", "பழைய ஏற்பாடு")) })
                FilterChip(filter == 2, { filter = 2 }, { Text(tr("New Testament", "புதிய ஏற்பாடு")) })
            }
        }
        items(list, key = { it.id }) { st ->
            Box(
                Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(16.dp)).clickable { onOpen(st.id) }
            ) {
                AssetImage("stories/img/" + st.image, st.title(s.lang), Modifier.matchParentSize())
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f))
                    )
                )
                Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                    Text(st.title(s.lang), color = Color.White, fontWeight = FontWeight.Bold,
                        fontSize = 15.sp, lineHeight = 19.sp)
                    Text(storyRef(state, st, s), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryDetail(state: AppState, s: Settings, id: Int, onBack: () -> Unit, onReadInBible: (Int, Int, Int) -> Unit) {
    val platform = LocalPlatform.current
    val st = state.stories.byId(id) ?: run { onBack(); return }
    PlatformBackHandler(onBack = onBack)
    val keyText by produceState("", st.id, s.bible) {
        value = state.bible.verse(s.bible, st.keyBook, st.keyChapter, st.keyVerse)
    }
    val keyRef = state.bible.book(st.keyBook).name(s.lang) + " ${st.keyChapter}:${st.keyVerse}"
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val tm = androidx.compose.ui.text.rememberTextMeasurer()

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(st.title(s.lang), maxLines = 1) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                IconButton(onClick = {
                    scope.launch {
                        val path = com.biblewordings.app.share.ShareCards.storyCard(tm, "stories/img/" + st.image, st.title(s.lang),
                            keyText, keyRef, s.lang == com.biblewordings.app.data.Lang.TA)
                        platform.shareFile(path, "image/png",
                            st.title(s.lang) + "\n" + storyRef(state, st, s) + "\n\n" + st.story(s.lang) + "\n\n📖 Bible Wordings")
                    }
                }) { Icon(Icons.Filled.Share, "Share") }
            },
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            AssetImage("stories/img/" + st.image, st.title(s.lang),
                Modifier.fillMaxWidth().aspectRatio(0.78f), contentScale = ContentScale.Crop)
            Text(tr("Engraving by Gustave Doré (1866)", "ஓவியம்: குஸ்டாவ் டோரே (1866)"),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            Column(Modifier.padding(16.dp)) {
                Text(st.title(s.lang), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("📖 " + storyRef(state, st, s), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text("👤 " + st.people(s.lang), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Text(st.story(s.lang), fontSize = 17.sp, lineHeight = 27.sp)
                Spacer(Modifier.height(16.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(tr("Key verse", "முக்கிய வசனம்"), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                        Text("“$keyText”", fontStyle = FontStyle.Italic, fontSize = 16.sp, lineHeight = 24.sp)
                        Text("— $keyRef (${s.bible.short})", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("✨ " + tr("Lesson for life", "வாழ்க்கைப் பாடம்"), fontWeight = FontWeight.SemiBold)
                        Text(st.lesson(s.lang))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(onClick = { onReadInBible(st.book, st.firstChapter, if (st.keyBook == st.book && st.keyChapter == st.firstChapter) st.keyVerse else 0) },
                    modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, null); Spacer(Modifier.width(8.dp))
                    Text(tr("Read the full story in the Bible", "முழு வரலாற்றை வேதாகமத்தில் வாசி"))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
