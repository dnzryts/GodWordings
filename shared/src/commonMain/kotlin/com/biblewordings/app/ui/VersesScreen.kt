package com.biblewordings.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biblewordings.app.data.Settings

private const val ALL = "_all"
private const val FAV = "_fav"

@Composable
fun VersesScreen(state: AppState, s: Settings, onOpen: (Int) -> Unit) {
    var filter by rememberSaveable { mutableStateOf(ALL) }
    val list = state.verses.verses.filter {
        when (filter) {
            ALL -> true
            FAV -> it.id in s.favorites
            else -> it.topic == filter
        }
    }
    Column(Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { FilterChip(filter == ALL, { filter = ALL }, { Text(tr("All", "அனைத்தும்")) }) }
            item {
                FilterChip(filter == FAV, { filter = FAV }, { Text(tr("Favourites", "பிடித்தவை")) },
                    leadingIcon = { Icon(Icons.Filled.Favorite, null, Modifier.size(16.dp)) })
            }
            items(state.verses.topics.values.toList()) { t ->
                FilterChip(filter == t.key, { filter = t.key }, { Text(t.name(s.lang)) })
            }
        }
        if (list.isEmpty()) {
            EmptyState(tr("Tap ♥ on any verse to save it here.", "எந்த வசனத்திலும் ♥ தொட்டு இங்கே சேமிக்கவும்."))
            return
        }
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(list, key = { it.id }) { v ->
                val topic = state.verses.topicOf(v)
                Card(Modifier.fillMaxWidth().clickable { onOpen(v.id) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(84.dp).clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))) {
                            SceneBackground(topic.scene, Modifier.matchParentSize(), dim = false)
                        }
                        Column(Modifier.padding(12.dp).weight(1f)) {
                            Text(v.ref(s.lang), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(v.text(s.lang), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        if (v.id in s.favorites) {
                            Icon(Icons.Filled.Favorite, null, tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(end = 12.dp).size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
