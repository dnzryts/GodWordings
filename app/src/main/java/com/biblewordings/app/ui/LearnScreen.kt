package com.biblewordings.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Settings

/**
 * Memorization practice: progressively hide words; tap a hidden word to peek.
 * Level 0 = read, 1 = every 3rd word hidden, 2 = two of every 3 hidden, 3 = first letters only.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearnScreen(state: AppState, s: Settings, startVerseId: Int?) {
    val all = state.verses.verses
    val startIndex = remember(startVerseId) {
        all.indexOfFirst { it.id == (startVerseId ?: state.verses.verseFor().id) }.coerceAtLeast(0)
    }
    var index by rememberSaveable(startIndex) { mutableIntStateOf(startIndex) }
    var level by rememberSaveable { mutableIntStateOf(1) }
    var revealed by remember(index, level) { mutableStateOf(setOf<Int>()) }

    val verse = all[index]
    val words = verse.text(s.lang).split(" ").filter { it.isNotBlank() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(tr("Hide the words, then say the verse from memory.",
                "வார்த்தைகளை மறைத்து, வசனத்தை மனப்பாடமாகச் சொல்லுங்கள்."),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(12.dp))

        val labels = listOf(tr("Read", "வாசி"), tr("Easy", "எளிது"), tr("Hard", "கடினம்"), tr("Master", "முழுமை"))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, l ->
                SegmentedButton(
                    selected = level == i, onClick = { level = i },
                    shape = SegmentedButtonDefaults.itemShape(i, labels.size),
                ) { Text(l, maxLines = 1) }
            }
        }
        Spacer(Modifier.height(16.dp))

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text(verse.ref(s.lang), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    words.forEachIndexed { i, w ->
                        val hidden = isHidden(i, level) && i !in revealed
                        if (hidden) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.clickable { revealed = revealed + i },
                            ) {
                                Text(
                                    mask(w, level), fontSize = 18.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        } else {
                            Text(w, fontSize = 18.sp, modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row {
            TextButton(onClick = { revealed = words.indices.toSet() }) { Text(tr("Show all", "எல்லாம் காட்டு")) }
            TextButton(onClick = { revealed = emptySet() }) { Text(tr("Hide again", "மீண்டும் மறை")) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(onClick = { index = (index - 1 + all.size) % all.size }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null); Text(" " + tr("Previous", "முந்தையது"))
            }
            OutlinedButton(onClick = { index = (index + 1) % all.size }) {
                Text(tr("Next", "அடுத்தது") + " "); Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
        }
        Spacer(Modifier.height(20.dp))
        SectionTitle(tr("Tips for memorizing", "மனப்பாடம் செய்ய குறிப்புகள்"))
        Text(tr(
            "• Read it aloud 3 times with the reference.\n• Move up one level each day.\n• Write it on a card and pray it back to God.\n• Review your favourites every Sunday.",
            "• குறிப்புடன் சேர்த்து மூன்று முறை சத்தமாக வாசியுங்கள்.\n• ஒவ்வொரு நாளும் ஒரு நிலை மேலே செல்லுங்கள்.\n• ஒரு அட்டையில் எழுதி, அதையே ஜெபமாக்குங்கள்.\n• ஒவ்வொரு ஞாயிறும் பிடித்த வசனங்களை மீண்டும் பாருங்கள்."
        ))
    }
}

private fun isHidden(i: Int, level: Int) = when (level) {
    0 -> false
    1 -> i % 3 == 1
    2 -> i % 3 != 0
    else -> true
}

/** Keeps the first letter (incl. Tamil vowel signs / virama) at the top level, otherwise blanks. */
private fun mask(word: String, level: Int): String {
    val core = word.trimEnd(',', ';', ':', '.', '!', '?', '”', '"')
    val punct = word.substring(core.length)
    if (level < 3 || core.isEmpty()) return "_".repeat(core.length.coerceIn(3, 8)) + punct
    var end = 1
    while (end < core.length && core[end].code in 0x0BBE..0x0BCD) end++
    return core.substring(0, end) + "_".repeat((core.length - end).coerceIn(2, 6)) + punct
}
