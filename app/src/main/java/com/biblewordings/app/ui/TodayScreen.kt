package com.biblewordings.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.biblewordings.app.data.Settings
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TodayScreen(
    state: AppState, s: Settings,
    onLearn: () -> Unit, onPray: () -> Unit, onVerses: () -> Unit, onStory: (Int) -> Unit, onBible: () -> Unit,
) {
    val ctx = LocalContext.current
    val verse = state.verses.verseFor()
    val topic = state.verses.topicOf(verse)
    val hour = LocalTime.now().hour
    val greet = when {
        hour < 12 -> tr("Good morning", "காலை வணக்கம்")
        hour < 17 -> tr("Good afternoon", "மதிய வணக்கம்")
        else -> tr("Good evening", "மாலை வணக்கம்")
    }
    val name = s.profile.name.ifBlank { null }
    val locale = if (s.lang == com.biblewordings.app.data.Lang.TA) Locale("ta", "IN") else Locale.ENGLISH
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale))

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)
    ) {
        Text(date, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(
            greet + (name?.let { ", $it" } ?: "") + " 🙏",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(4.dp))
        Text(tr("Today's word for you", "இன்று உங்களுக்கான வார்த்தை"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))

        VerseCard(
            verse, topic, s.lang, s.showBoth,
            isFavorite = verse.id in s.favorites,
            onFavorite = { state.toggleFavorite(verse.id) },
            onShare = { shareVerse(ctx, verse, s.lang, s.showBoth) },
            minHeight = 420.dp,
        )

        Spacer(Modifier.height(16.dp))
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(16.dp)) {
                Text("✨ " + tr("Thought for today", "இன்றைய சிந்தனை"), fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(topic.thought(s.lang))
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth()) {
            FilledTonalButton(onClick = onLearn, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.School, null); Spacer(Modifier.width(6.dp))
                Text(tr("Memorize", "மனப்பாடம்"))
            }
            Spacer(Modifier.width(12.dp))
            FilledTonalButton(onClick = onPray, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.VolunteerActivism, null); Spacer(Modifier.width(6.dp))
                Text(tr("Pray now", "இப்போது ஜெபி"))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            FilledTonalButton(onClick = onVerses, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.Favorite, null); Spacer(Modifier.width(6.dp))
                Text(tr("Verse collection", "வசனத் தொகுப்பு"), maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            FilledTonalButton(onClick = onBible, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.MenuBook, null); Spacer(Modifier.width(6.dp))
                Text(tr("Read Bible", "வேதம் வாசி"), maxLines = 1)
            }
        }

        // Story of the day
        val stories = state.stories.stories
        val story = stories[(LocalDate.now().dayOfYear - 1) % stories.size]
        Spacer(Modifier.height(20.dp))
        Text("📜 " + tr("Bible story of the day", "இன்றைய வேதாகமக் கதை"), fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth().clickable { onStory(story.id) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AssetImage("stories/img/" + story.image, story.title(s.lang), Modifier.size(width = 96.dp, height = 120.dp))
                Column(Modifier.padding(12.dp).weight(1f)) {
                    Text(story.title(s.lang), fontWeight = FontWeight.Bold)
                    Text(story.people(s.lang), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    }
}
