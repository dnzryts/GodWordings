package com.biblewordings.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biblewordings.app.data.Mark
import com.biblewordings.app.data.Plans
import com.biblewordings.app.data.Settings

/** List of reading plans with start / continue / progress. */
@Composable
fun PlansPane(state: AppState, s: Settings, onOpenPlan: (String) -> Unit, onBack: () -> Unit) {
    val progress by state.progress.state.collectAsState()
    var confirmStop by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize()) {
        PaneHeader(tr("Reading plans", "வாசிப்புத் திட்டங்கள்"), onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(Plans.all(state.bible), key = { it.id }) { plan ->
                val st = progress.plans[plan.id]
                Card(
                    Modifier.fillMaxWidth().clickable(enabled = st != null) { onOpenPlan(plan.id) },
                    colors = if (st != null) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    else CardDefaults.cardColors(),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(plan.name(s.lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(plan.desc(s.lang), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        if (st == null) {
                            Button(onClick = { state.startPlan(plan.id); onOpenPlan(plan.id) }) { Text(tr("Start today", "இன்று தொடங்கு")) }
                        } else {
                            val day = st.today(plan.days.size)
                            Text(tr("Day $day of ${plan.days.size} · ${st.done.size} done", "நாள் $day / ${plan.days.size} · ${st.done.size} முடிந்தது"),
                                style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(progress = { st.done.size / plan.days.size.toFloat() }, modifier = Modifier.fillMaxWidth())
                            Row {
                                TextButton(onClick = { onOpenPlan(plan.id) }) { Text(tr("Continue", "தொடர்")) }
                                TextButton(onClick = { confirmStop = plan.id }) { Text(tr("Stop plan", "நிறுத்து")) }
                            }
                        }
                    }
                }
            }
        }
    }
    confirmStop?.let { id ->
        AlertDialog(
            onDismissRequest = { confirmStop = null },
            title = { Text(tr("Stop this plan?", "இந்தத் திட்டத்தை நிறுத்தவா?")) },
            text = { Text(tr("Your progress in this plan will be cleared.", "இந்தத் திட்டத்தின் முன்னேற்றம் அழிக்கப்படும்.")) },
            confirmButton = { TextButton(onClick = { state.stopPlan(id); confirmStop = null }) { Text(tr("Stop", "நிறுத்து")) } },
            dismissButton = { TextButton(onClick = { confirmStop = null }) { Text(tr("Cancel", "ரத்து")) } },
        )
    }
}

/** One plan, day by day: tick days off, tap a chapter to read it. */
@Composable
fun PlanDetailPane(state: AppState, s: Settings, planId: String, onRead: (Int, Int) -> Unit, onBack: () -> Unit) {
    val plan = Plans.byId(state.bible, planId) ?: run { onBack(); return }
    val progress by state.progress.state.collectAsState()
    val st = progress.plans[planId]
    val today = st?.today(plan.days.size) ?: 1
    val list = rememberLazyListState()
    LaunchedEffect(planId) { list.scrollToItem((today - 2).coerceAtLeast(0)) }
    Column(Modifier.fillMaxSize()) {
        PaneHeader(plan.name(s.lang), onBack)
        if (st == null) {
            Button(onClick = { state.startPlan(planId) }, modifier = Modifier.padding(16.dp)) { Text(tr("Start today", "இன்று தொடங்கு")) }
        }
        LazyColumn(state = list, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            items(plan.days.indices.toList()) { i ->
                val day = i + 1
                val done = st != null && day in st.done
                val isToday = st != null && day == today
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                        .background(if (isToday) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(done, { if (st != null) state.setPlanDay(planId, day, it) }, enabled = st != null)
                    Column(Modifier.weight(1f)) {
                        Text(tr("Day $day", "நாள் $day") + if (isToday) tr(" · today", " · இன்று") else "",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Text(Plans.label(state.bible, plan.days[i], s.lang),
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal)
                    }
                    TextButton(onClick = { val (b, c) = plan.days[i].first(); onRead(b, c) }) { Text(tr("Read", "வாசி")) }
                }
            }
        }
    }
}

private const val F_ALL = 0
private const val F_HIGHLIGHT = 1
private const val F_BOOKMARK = 2
private const val F_NOTE = 3

/** Every highlighted, bookmarked or annotated verse, newest first. */
@Composable
fun MarksPane(state: AppState, s: Settings, onOpen: (Int, Int, Int) -> Unit, onBack: () -> Unit) {
    val marks by state.marks.marks.collectAsState()
    var filter by rememberSaveable { mutableStateOf(F_ALL) }
    val list = marks.values.filter {
        when (filter) {
            F_HIGHLIGHT -> it.color > 0
            F_BOOKMARK -> it.bookmark
            F_NOTE -> it.note.isNotBlank()
            else -> true
        }
    }.sortedByDescending { it.updated }
    Column(Modifier.fillMaxSize()) {
        PaneHeader(tr("Highlights & bookmarks", "குறியீடுகள் & புத்தகக்குறிகள்"), onBack)
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { FilterChip(filter == F_ALL, { filter = F_ALL }, { Text(tr("All (${marks.size})", "அனைத்தும் (${marks.size})")) }) }
            item { FilterChip(filter == F_HIGHLIGHT, { filter = F_HIGHLIGHT }, { Text(tr("Highlights", "குறியீடுகள்")) }) }
            item { FilterChip(filter == F_BOOKMARK, { filter = F_BOOKMARK }, { Text(tr("Bookmarks", "புத்தகக்குறிகள்")) }) }
            item { FilterChip(filter == F_NOTE, { filter = F_NOTE }, { Text(tr("Notes", "குறிப்புகள்")) }) }
        }
        if (list.isEmpty()) {
            EmptyState(tr("Long-press any verse in the Bible to highlight it, bookmark it or add a note.",
                "வேதாகமத்தில் எந்த வசனத்தையும் நீண்ட நேரம் அழுத்தி, வண்ணமிடலாம், புத்தகக்குறியிடலாம், குறிப்பு எழுதலாம்."))
            return
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.key }) { m -> MarkRow(state, s, m, onOpen) }
        }
    }
}

@Composable
private fun MarkRow(state: AppState, s: Settings, m: Mark, onOpen: (Int, Int, Int) -> Unit) {
    val text by produceState("", m.key, s.bible) {
        value = state.bible.chapter(s.bible, m.book, m.chapter).getOrNull(m.verse - 1) ?: ""
    }
    var confirm by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable { onOpen(m.book, m.chapter, m.verse) }) {
        Row(Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.padding(top = 4.dp).size(14.dp).clip(CircleShape)
                    .background(if (m.color > 0) HIGHLIGHTS[m.color - 1] else MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(state.bible.book(m.book).name(s.lang) + " ${m.chapter}:${m.verse}",
                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    if (m.bookmark) Icon(Icons.Filled.Bookmark, null, Modifier.padding(start = 6.dp).size(16.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Text(text, maxLines = 3, overflow = TextOverflow.Ellipsis)
                if (m.note.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text("📝 " + m.note, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            IconButton(onClick = { confirm = true }) { Icon(Icons.Filled.Delete, tr("Remove", "நீக்கு")) }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(tr("Remove highlight, bookmark and note?", "குறியீடு, புத்தகக்குறி, குறிப்பை நீக்கவா?")) },
            confirmButton = { TextButton(onClick = { state.clearMark(m.book, m.chapter, m.verse); confirm = false }) { Text(tr("Remove", "நீக்கு")) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(tr("Cancel", "ரத்து")) } },
        )
    }
}
