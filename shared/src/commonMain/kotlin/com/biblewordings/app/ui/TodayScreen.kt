package com.biblewordings.app.ui

import androidx.compose.ui.text.rememberTextMeasurer
import com.biblewordings.app.share.ShareCards
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.Time

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.biblewordings.app.data.DailyVerses
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Plans
import com.biblewordings.app.data.Settings
import com.biblewordings.app.data.Verse
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    state: AppState, s: Settings,
    onLearn: () -> Unit, onPray: () -> Unit, onVerses: () -> Unit, onStory: (Int) -> Unit,
    onBible: () -> Unit, onBibleAt: (Int, Int) -> Unit, onPlans: () -> Unit, onMarks: () -> Unit,
    onChurch: () -> Unit, onVideo: (String) -> Unit, onVideos: () -> Unit, onJourney: () -> Unit = {},
) {
    val platform = LocalPlatform.current
    val scope = rememberCoroutineScope()
    val ref = state.daily.refFor()
    val topic = state.verses.topics[ref.topic] ?: state.verses.topics.values.first()
    val marks by state.marks.marks.collectAsState()
    val progress by state.progress.state.collectAsState()

    val hour = Time.hour()
    val greet = when {
        hour < 12 -> tr("Good morning", "காலை வணக்கம்")
        hour < 17 -> tr("Good afternoon", "மதிய வணக்கம்")
        else -> tr("Good evening", "மாலை வணக்கம்")
    }
    val name = s.profile.name.ifBlank { null }
    val date = Time.longDate(Time.today(), s.lang)
    val tm = rememberTextMeasurer()

    var sharing by remember { mutableStateOf<Pair<PendingShare.Verse, com.biblewordings.app.data.Scene>?>(null) }
    sharing?.let { (v, sc) -> ShareVerseDialog(v.text, v.ref, v.tamil, sc) { sharing = null } }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        var reflecting by remember { mutableStateOf<Verse?>(null) }
        SkyHeader(date, greet + (name?.let { ", $it" } ?: ""), progress.streak, progress,
            onStep = { st ->
                val r0 = state.daily.refFor()
                when (st) {
                    com.biblewordings.app.data.Step.READ -> onBibleAt(r0.book, r0.chapter)
                    com.biblewordings.app.data.Step.PRAY -> onPray()
                    com.biblewordings.app.data.Step.REFLECT -> scope.launch { reflecting = DailyVerses.verse(s) }
                    com.biblewordings.app.data.Step.SHARE -> scope.launch {
                        val v = DailyVerses.verse(s)
                        sharing = PendingShare.Verse(v.text(s.lang), v.ref(s.lang), s.lang == Lang.TA) to topic.scene
                    }
                }
            },
            onJourney = onJourney)
        reflecting?.let { v ->
            val r0 = state.daily.refFor()
            ReflectDialog(v.ref(s.lang), v.text(s.lang), state.marks.get(r0.book, r0.chapter, r0.v1).note,
                onSave = { txt -> state.setVerseNote(r0.book, r0.chapter, r0.v1, txt); Joy.mark(com.biblewordings.app.data.Step.REFLECT); reflecting = null },
                onDismiss = { reflecting = null })
        }
        Spacer(Modifier.height(16.dp))

        val today = Time.today()
        fun dateAt(page: Int) = Time.plusDays(today, -page)
        fun refAt(page: Int) = state.daily.refFor(dateAt(page))
        val loaded = remember(s.lang, s.second, s.bible, s.bibleFor(s.second)) { androidx.compose.runtime.mutableStateMapOf<Int, Verse>() }
        suspend fun verseAt(page: Int): Verse =
            loaded[page] ?: DailyVerses.verse(s, dateAt(page)).also { loaded[page] = it }
        val copied = tr("Verse copied", "வசனம் நகலெடுக்கப்பட்டது")
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        DailyVerseDeck(
            days = 7, lang = s.lang, second = s.second, showBoth = s.showBoth, minHeight = 420.dp,
            dayLabel = { page ->
                when (page) {
                    0 -> tr("Today", "இன்று")
                    1 -> tr("Yesterday", "நேற்று")
                    else -> Time.shortDate(dateAt(page), s.lang)
                }
            },
            load = { page ->
                val r = refAt(page)
                val v by produceState<Verse?>(loaded[page], loaded, page) { value = verseAt(page) }
                v?.let {
                    DeckVerse(
                        it, state.verses.topics[r.topic] ?: state.verses.topics.values.first(),
                        marks[com.biblewordings.app.data.Mark.keyOf(r.book, r.chapter, r.v1)]?.bookmark == true,
                    )
                }
            },
            onFavorite = { page -> val r = refAt(page); state.toggleBookmark(r.book, r.chapter, r.v1) },
            onShare = { page, lg ->
                scope.launch {
                    val v = verseAt(page)
                    val sc = (state.verses.topics[refAt(page).topic] ?: state.verses.topics.values.first()).scene
                    sharing = PendingShare.Verse(v.text(lg), v.ref(lg), lg == Lang.TA) to sc
                }
            },
            onOpen = { page -> val r = refAt(page); onBibleAt(r.book, r.chapter) },
            onCopy = { page, lg ->
                scope.launch {
                    val v = verseAt(page)
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString("“${v.text(lg)}” — ${v.ref(lg)}"))
                    platform.toast(copied)
                }
            },
        )
        Spacer(Modifier.height(16.dp))
        Card(Modifier.enterUp(2), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(16.dp)) {
                Text("✨ " + tr("Thought for today", "இன்றைய சிந்தனை"), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(topic.thought(s.lang))
            }
        }

        // Next church service
        val services by state.church.services.collectAsState()
        val next = services.mapNotNull { sv -> sv.nextAt()?.let { sv to it } }.minByOrNull { it.second }?.first
        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth().enterUp(3).bouncyClick { onChurch() }) {
            Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("⛪ " + tr("Next church service", "அடுத்த ஆராதனை"), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary)
                    if (next == null) {
                        Text(tr("Add your church timings", "உங்கள் ஆலய நேரங்களைச் சேர்க்கவும்"), fontWeight = FontWeight.Medium)
                    } else {
                        Text(next.title, fontWeight = FontWeight.Bold)
                        Text(whenLabel(next, s.lang), style = MaterialTheme.typography.bodySmall)
                        if (next.church.isNotBlank()) Text(next.church, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (next != null && next.hasPlace) TextButton(onClick = { platform.openUrl(next.directionsUrl()) }) {
                    Text(tr("Directions", "வழி"))
                }
            }
        }

        // Latest video from followed channels
        val videos by state.videos.videos.collectAsState()
        val channels by state.videos.channels.collectAsState()
        val latest = videos.firstOrNull()
        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth().enterUp(4).bouncyClick { if (latest != null) onVideo(latest.id) else onVideos() }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (latest != null) {
                    coil3.compose.AsyncImage(latest.thumb, null, Modifier.size(width = 128.dp, height = 72.dp),
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                }
                Column(Modifier.padding(12.dp).weight(1f)) {
                    Text("▶ " + tr("Latest sermon video", "சமீபத்திய பிரசங்க வீடியோ"), style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary)
                    if (latest != null) {
                        Text(latest.title, fontWeight = FontWeight.Medium, maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Text(latest.channelTitle + " · " + relativeTime(latest, s.lang), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    } else {
                        Text(if (channels.isEmpty()) tr("Add your church's YouTube channel", "உங்கள் சபையின் YouTube சேனலைச் சேர்க்கவும்")
                            else tr("Open Sermons to load videos", "வீடியோக்களை ஏற்ற பிரசங்கம் பகுதியைத் திறக்கவும்"), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Today's reading for each active plan
        val active = progress.plans.values.toList()
        if (active.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Text("📅 " + tr("Today's reading", "இன்றைய வாசிப்பு"), fontWeight = FontWeight.SemiBold)
            active.forEach { st ->
                val plan = Plans.byId(state.bible, st.planId) ?: return@forEach
                val day = st.today(plan.days.size)
                val reading = plan.days[day - 1]
                Spacer(Modifier.height(8.dp))
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
                        Text(plan.name(s.lang) + " · " + trf("Day {0} of {1}", "நாள் {0} / {1}", day, plan.days.size),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(Plans.label(state.bible, reading, s.lang), Modifier.weight(1f), fontWeight = FontWeight.Medium)
                            Checkbox(day in st.done, { state.setPlanDay(plan.id, day, it) })
                        }
                        LinearProgressIndicator(progress = { st.done.size / plan.days.size.toFloat() }, modifier = Modifier.fillMaxWidth().padding(end = 8.dp))
                        TextButton(onClick = { onBibleAt(reading.first().first, reading.first().second) }) {
                            Text(tr("Start reading", "வாசிக்கத் தொடங்கு"))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth()) {
            FilledTonalButton(onClick = onLearn, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.School, null); Spacer(Modifier.width(6.dp)); Text(tr("Memorize", "மனப்பாடம்"), maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            FilledTonalButton(onClick = onPray, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.VolunteerActivism, null); Spacer(Modifier.width(6.dp)); Text(tr("Pray now", "இப்போது ஜெபி"), maxLines = 1)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            FilledTonalButton(onClick = onPlans, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.EventNote, null); Spacer(Modifier.width(6.dp)); Text(tr("Reading plans", "வாசிப்புத் திட்டம்"), maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            FilledTonalButton(onClick = onMarks, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Bookmarks, null); Spacer(Modifier.width(6.dp)); Text(tr("My highlights", "என் குறிப்புகள்"), maxLines = 1)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            FilledTonalButton(onClick = onVerses, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Favorite, null); Spacer(Modifier.width(6.dp)); Text(tr("Verse collection", "வசனத் தொகுப்பு"), maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            FilledTonalButton(onClick = onBible, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, null); Spacer(Modifier.width(6.dp)); Text(tr("Read Bible", "வேதம் வாசி"), maxLines = 1)
            }
        }

        // Story of the day
        val stories = state.stories.stories
        val story = stories[(Time.today().dayOfYear - 1) % stories.size]
        Spacer(Modifier.height(20.dp))
        Text("📜 " + tr("Bible story of the day", "இன்றைய வேதாகமக் கதை"), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth().enterUp(5).bouncyClick { onStory(story.id) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssetImage("stories/img/" + story.image, story.title(s.lang), Modifier.size(width = 96.dp, height = 120.dp))
                Column(Modifier.padding(12.dp).weight(1f)) {
                    Text(story.title(s.lang), fontWeight = FontWeight.Bold)
                    Text(story.people(s.lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(story.lesson(s.lang), style = MaterialTheme.typography.bodySmall, maxLines = 2)
                }
            }
        }

        if (s.profile.lifeVerse.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            Text(tr("My life verse", "என் வாழ்க்கை வசனம்"), style = MaterialTheme.typography.labelLarge)
            Text(s.profile.lifeVerse, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(16.dp))
    }
}
