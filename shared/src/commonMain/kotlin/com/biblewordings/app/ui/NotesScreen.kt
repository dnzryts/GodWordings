package com.biblewordings.app.ui

import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.Time

import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biblewordings.app.data.Note
import com.biblewordings.app.data.NoteType
import com.biblewordings.app.data.Settings

/** Sermon notes (messages from pastors / fathers) and prayer requests. */
@Composable
fun NotesScreen(state: AppState, s: Settings, onEdit: (Note) -> Unit) {
    val notes by state.notes.notes.collectAsState()
    var type by rememberSaveable { mutableStateOf(NoteType.SERMON) }
    var query by rememberSaveable { mutableStateOf("") }
    var exportMenu by remember { mutableStateOf(false) }
    val platform = LocalPlatform.current
    val scope = rememberCoroutineScope()
    val ofType = notes.filter { it.type == type }
    val q = query.trim()
    val list = if (q.isEmpty()) ofType else ofType.filter { n ->
        listOf(n.title, n.body, n.preacher, n.church, n.scripture, n.date).any { it.contains(q, ignoreCase = true) }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            val labels = listOf(tr("Sermons", "பிரசங்கங்கள்") to NoteType.SERMON,
                                tr("Prayer requests", "ஜெப விண்ணப்பங்கள்") to NoteType.PRAYER_REQUEST)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                labels.forEachIndexed { i, (l, t) ->
                    SegmentedButton(type == t, { type = t }, SegmentedButtonDefaults.itemShape(i, labels.size)) { Text(l) }
                }
            }
            if (ofType.isNotEmpty()) Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    query, { query = it }, Modifier.weight(1f), singleLine = true,
                    placeholder = { Text(tr("Search notes", "குறிப்புகளில் தேடு")) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, null) } },
                )
                Box {
                    IconButton(onClick = { exportMenu = true }) { Icon(Icons.Filled.IosShare, tr("Export", "ஏற்றுமதி")) }
                    DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                        DropdownMenuItem(text = { Text(tr("Export as PDF", "PDF ஆக ஏற்றுமதி")) }, onClick = {
                            exportMenu = false
                            scope.launch {
                                val path = com.biblewordings.app.share.NotesExport.pdf(list, type, s.lang)
                                if (path != null) platform.shareFile(path, "application/pdf") else platform.toast("✗")
                            }
                        })
                        DropdownMenuItem(text = { Text(tr("Export as text", "உரையாக ஏற்றுமதி")) }, onClick = {
                            exportMenu = false
                            scope.launch {
                                val path = com.biblewordings.app.share.NotesExport.text(list, type, s.lang)
                                platform.shareFile(path, "text/plain")
                            }
                        })
                    }
                }
            }
            if (list.isEmpty() && q.isNotEmpty()) {
                EmptyState(tr("No notes match \"$q\".", "\"$q\" உடன் பொருந்தும் குறிப்புகள் இல்லை."))
            } else if (list.isEmpty()) {
                EmptyState(
                    if (type == NoteType.SERMON)
                        tr("Write down the message from Sunday service — preacher, scripture and key points.",
                           "ஞாயிறு ஆராதனையின் செய்தியை எழுதுங்கள் — பிரசங்கியார், வேத பகுதி, முக்கிய குறிப்புகள்.")
                    else tr("Add things you are praying for, and mark them when God answers.",
                            "நீங்கள் ஜெபிக்கும் காரியங்களைச் சேர்த்து, தேவன் பதில் தரும்போது குறியுங்கள்.")
                )
            } else {
                val answered = list.count { it.answered }
                if (type == NoteType.PRAYER_REQUEST) {
                    Text(
                        tr("$answered of ${list.size} answered 🙌", "${list.size}-ல் $answered பதில் கிடைத்தது 🙌"),
                        modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.primary,
                    )
                }
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(list, key = { it.id }) { n -> NoteRow(n, state, onEdit) }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                onEdit(Note(id = Time.nowMillis(), type = type, date = Time.today().toString(),
                    title = "", church = if (type == NoteType.SERMON) s.profile.church else "",
                    preacher = if (type == NoteType.SERMON) s.profile.pastor else ""))
            },
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text(if (type == NoteType.SERMON) tr("New sermon note", "புதிய குறிப்பு") else tr("New request", "புதிய விண்ணப்பம்")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun NoteRow(n: Note, state: AppState, onEdit: (Note) -> Unit) {
    Card(Modifier.fillMaxWidth().clickable { onEdit(n) }) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (n.type == NoteType.PRAYER_REQUEST) {
                Checkbox(n.answered, { state.saveNote(n.copy(answered = it)) })
            }
            Column(Modifier.weight(1f)) {
                Text(n.date, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    n.title.ifBlank { tr("(untitled)", "(தலைப்பு இல்லை)") }, fontWeight = FontWeight.SemiBold,
                    textDecoration = if (n.answered) TextDecoration.LineThrough else null,
                )
                val sub = listOf(n.preacher, n.scripture).filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall)
                if (n.body.isNotBlank()) Text(n.body, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (n.answered) Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditor(initial: Note, state: AppState, onClose: () -> Unit) {
    val platform = LocalPlatform.current
    var n by remember { mutableStateOf(initial) }
    var confirmDelete by remember { mutableStateOf(false) }
    val sermon = n.type == NoteType.SERMON
    val isNew = state.notes.notes.value.none { it.id == initial.id }

    fun save() { if (n.title.isNotBlank() || n.body.isNotBlank()) state.saveNote(n); onClose() }
    PlatformBackHandler { save() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (sermon) tr("Sermon note", "பிரசங்கக் குறிப்பு") else tr("Prayer request", "ஜெப விண்ணப்பம்")) },
                navigationIcon = { IconButton(onClick = { save() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    IconButton(onClick = {
                        shareText(buildString {
                            append(n.title).append('\n')
                            if (n.preacher.isNotBlank()) append(n.preacher).append('\n')
                            if (n.scripture.isNotBlank()) append("📖 ").append(n.scripture).append('\n')
                            append(n.date).append("\n\n").append(n.body)
                        })
                    }) { Icon(Icons.Filled.Share, "Share") }
                    if (!isNew) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, "Delete") }
                    TextButton(onClick = { save() }) { Text(tr("Save", "சேமி")) }
                },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val cap = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences)
            OutlinedTextField(n.title, { n = n.copy(title = it) }, Modifier.fillMaxWidth(),
                label = { Text(if (sermon) tr("Message title", "செய்தியின் தலைப்பு") else tr("I am praying for…", "நான் ஜெபிப்பது…")) },
                keyboardOptions = cap)
            OutlinedTextField(n.date, { n = n.copy(date = it) }, Modifier.fillMaxWidth(),
                label = { Text(tr("Date (YYYY-MM-DD)", "தேதி (YYYY-MM-DD)")) }, singleLine = true)
            if (sermon) {
                OutlinedTextField(n.preacher, { n = n.copy(preacher = it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("Preacher (Pastor / Father)", "பிரசங்கியார் (போதகர் / குருவானவர்)")) }, singleLine = true)
                OutlinedTextField(n.church, { n = n.copy(church = it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("Church", "சபை / ஆலயம்")) }, singleLine = true)
                OutlinedTextField(n.scripture, { n = n.copy(scripture = it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("Scripture (e.g. John 15:1-8)", "வேத பகுதி (உ.தா. யோவான் 15:1-8)")) }, singleLine = true)
            } else {
                OutlinedTextField(n.scripture, { n = n.copy(scripture = it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("Promise verse (optional)", "வாக்குத்தத்த வசனம் (விருப்பம்)")) }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(n.answered, { n = n.copy(answered = it) })
                    Text(tr("God answered this prayer", "தேவன் இந்த ஜெபத்துக்குப் பதில் தந்தார்"))
                }
            }
            OutlinedTextField(n.body, { n = n.copy(body = it) }, Modifier.fillMaxWidth().height(260.dp),
                label = { Text(if (sermon) tr("Key points / what God spoke to me", "முக்கிய குறிப்புகள் / தேவன் என்னோடு பேசியது")
                               else tr("Details", "விவரங்கள்")) },
                keyboardOptions = cap)
            if (sermon) {
                Text(tr("Tip: note 3 key points, 1 verse to remember, and 1 thing to apply this week.",
                        "குறிப்பு: 3 முக்கியக் கருத்துகள், நினைவில் வைக்க 1 வசனம், இந்த வாரம் கடைப்பிடிக்க 1 காரியம் எழுதுங்கள்."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(tr("Delete this note?", "இந்தக் குறிப்பை நீக்கவா?")) },
            confirmButton = { TextButton(onClick = { state.deleteNote(n.id); confirmDelete = false; onClose() }) { Text(tr("Delete", "நீக்கு")) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel", "ரத்து")) } },
        )
    }
}
