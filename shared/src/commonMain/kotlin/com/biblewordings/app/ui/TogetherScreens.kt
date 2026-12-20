package com.biblewordings.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biblewordings.app.community.Community
import com.biblewordings.app.community.MyChurch
import com.biblewordings.app.community.PlanProgress
import com.biblewordings.app.community.PrayerRequest
import com.biblewordings.app.community.ReadingPlans
import com.biblewordings.app.community.Reflection
import com.biblewordings.app.community.Testimony
import com.biblewordings.app.data.BibleRepository
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Settings
import com.biblewordings.app.data.fmt
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

private fun today() = Clock.System.todayIn(TimeZone.currentSystemDefault())

/** "Together": the church reading plan, the prayer wall (prayer chain) and testimonies. */
@Composable
internal fun TogetherPage(c: Community, mc: MyChurch, s: Settings, onBibleAt: (Int, Int) -> Unit) {
    val cid = mc.church.id
    val leader = mc.me.role.isLeader
    val scope = rememberCoroutineScope()
    var wall by remember(cid) { mutableStateOf<List<PrayerRequest>?>(null) }
    var testimonies by remember(cid) { mutableStateOf<List<Testimony>>(emptyList()) }
    var pending by remember(cid) { mutableStateOf<List<Testimony>>(emptyList()) }
    var progress by remember(cid) { mutableStateOf<List<PlanProgress>>(emptyList()) }
    var prayedNow by remember(cid) { mutableStateOf(setOf<String>()) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var asking by remember { mutableStateOf(false) }
    var testifying by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(cid, reload) {
        runCatching {
            wall = runCatching { c.prayerWall(cid) }.getOrDefault(emptyList())
            testimonies = c.testimonies(cid)
            pending = c.pendingTestimonies(cid, leader)
            progress = c.planProgress(cid)
        }.onFailure { error = it }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ErrorText(error?.let { friendly(it) }) }

        // ---- reading plan
        item { ReadingPlanCard(c, mc, s, progress, onBibleAt) { progress = it } }

        // ---- prayer wall
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(tr("Prayer wall", "ஜெபச் சுவர்"), Modifier.weight(1f))
                if (mc.church.isPremium) TextButton(onClick = { asking = true }) { Text(tr("Ask for prayer", "ஜெபம் கேள்")) }
            }
            Text(tr("Pray for one another. Tap \"I prayed\" so they know the church is praying.",
                "ஒருவருக்காக ஒருவர் ஜெபியுங்கள். சபை ஜெபிக்கிறது என்று அவர்கள் அறிய \"ஜெபித்தேன்\" என்பதைத் தொடவும்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!mc.church.isPremium) item { PaidFeatureCard(c, mc, scrollable = false) }
        val requests = wall
        if (requests == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        else if (requests.isEmpty() && mc.church.isPremium) item {
            Text(tr("No prayer requests yet.", "இன்னும் ஜெப விண்ணப்பங்கள் இல்லை."), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(requests.orEmpty(), key = { "w" + it.id }) { r ->
            PrayerWallCard(c, cid, r, s.lang, prayed = r.id in prayedNow, mine = r.uid == c.uid) {
                prayedNow = prayedNow + r.id
                scope.launch { runCatching { c.prayFor(cid, r.id) }.onFailure { error = it }.onSuccess { Joy.mark(com.biblewordings.app.data.Step.PRAY) }; reload++ }
            }
        }

        // ---- testimonies
        item {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(tr("Testimonies", "சாட்சிகள்"), Modifier.weight(1f))
                TextButton(onClick = { testifying = true }) { Text(tr("Share yours", "உங்களுடையதைப் பகிருங்கள்")) }
            }
            Text(tr("Answered prayers and what God has done. A pastor or leader checks each one before everyone sees it.",
                "பதில் கிடைத்த ஜெபங்களும் தேவன் செய்தவைகளும். எல்லோரும் பார்க்கும் முன் போதகர் அல்லது தலைவர் ஒவ்வொன்றையும் சரிபார்ப்பார்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(pending, key = { "p" + it.id }) { t ->
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Column(Modifier.padding(14.dp)) {
                    Text(if (leader) tr("Waiting for your approval", "உங்கள் ஒப்புதலுக்காகக் காத்திருக்கிறது") else tr("Waiting for approval", "ஒப்புதலுக்காகக் காத்திருக்கிறது"),
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(t.name, fontWeight = FontWeight.Bold)
                    Text(t.text)
                    Row {
                        if (leader) Button(onClick = { scope.launch { runCatching { c.approveTestimony(cid, t.id) }.onFailure { error = it }; reload++ } }) {
                            Icon(Icons.Filled.Check, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Approve", "ஒப்புதல்"))
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { scope.launch { runCatching { c.deleteTestimony(cid, t.id) }.onFailure { error = it }; reload++ } }) {
                            Icon(Icons.Filled.Delete, tr("Delete", "நீக்கு"))
                        }
                    }
                }
            }
        }
        if (testimonies.isEmpty() && pending.isEmpty()) item {
            Text(tr("No testimonies yet. Be the first to share what God has done!", "இன்னும் சாட்சிகள் இல்லை. தேவன் செய்ததை முதலில் பகிருங்கள்!"),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(testimonies, key = { "t" + it.id }) { t ->
            var praised by remember { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🙌 " + t.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(ago(t.approvedAt ?: t.createdAt, s.lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(t.text, Modifier.padding(vertical = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalButton(onClick = {
                            praised = true
                            scope.launch { runCatching { c.praise(cid, t.id) }.onFailure { error = it }; reload++ }
                        }, enabled = !praised) {
                            Text(tr("Praise God", "தேவனுக்கு ஸ்தோத்திரம்") + " · ${t.praises + if (praised) 1 else 0}")
                        }
                        Spacer(Modifier.weight(1f))
                        if (leader || t.uid == c.uid) IconButton(onClick = { scope.launch { runCatching { c.deleteTestimony(cid, t.id) }.onFailure { error = it }; reload++ } }) {
                            Icon(Icons.Filled.Delete, tr("Delete", "நீக்கு"))
                        }
                    }
                }
            }
        }
    }

    if (asking) TextEntryDialog(
        title = tr("Ask the church to pray", "சபையை ஜெபிக்கக் கேளுங்கள்"),
        hint = tr("Everyone in the church will see this and can pray. For something private, use Pastor instead.",
            "சபையில் எல்லோரும் இதைப் பார்த்து ஜெபிக்கலாம். தனிப்பட்டதற்கு ‘போதகர்’ பகுதியைப் பயன்படுத்தவும்."),
        onDismiss = { asking = false },
    ) { text ->
        asking = false
        scope.launch { runCatching { c.postRequest(cid, text, pastorOnly = false, public = true) }.onFailure { error = it }; reload++ }
    }
    if (testifying) TextEntryDialog(
        title = tr("Share a testimony", "சாட்சியைப் பகிருங்கள்"),
        hint = tr("What has God done? Your pastor will check it before the church sees it.",
            "தேவன் என்ன செய்தார்? சபை பார்க்கும் முன் உங்கள் போதகர் சரிபார்ப்பார்."),
        onDismiss = { testifying = false },
    ) { text ->
        testifying = false
        scope.launch { runCatching { c.shareTestimony(cid, text) }.onFailure { error = it }; reload++ }
    }
}

@Composable
private fun PrayerWallCard(c: Community, cid: String, r: PrayerRequest, lang: Lang, prayed: Boolean, mine: Boolean, onPray: () -> Unit) {
    var names by remember(r.id) { mutableStateOf<List<String>?>(null) }
    val scope = rememberCoroutineScope()
    val count = r.prayedCount
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🙏 " + r.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(ago(r.createdAt, lang), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(r.text, Modifier.padding(vertical = 6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!mine) FilledTonalButton(onClick = onPray, enabled = !prayed) {
                    Text(if (prayed) tr("✓ I prayed", "✓ ஜெபித்தேன்") else tr("🙏 I prayed", "🙏 ஜெபித்தேன்"))
                }
                Spacer(Modifier.width(10.dp))
                if (count > 0) Text(
                    fmt(tr("{0} praying", "{0} பேர் ஜெபிக்கிறார்கள்"), count),
                    style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { scope.launch { names = runCatching { c.prayedBy(cid, r.id) }.getOrNull() } },
                )
            }
            names?.let { if (it.isNotEmpty()) Text(it.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** The church's reading plan: today's chapters, "Mark as read", my streak and how many read today. */
@Composable
private fun ReadingPlanCard(c: Community, mc: MyChurch, s: Settings, progress: List<PlanProgress>, onBibleAt: (Int, Int) -> Unit, onChange: (List<PlanProgress>) -> Unit) {
    val info = mc.church.info
    val plan = ReadingPlans.byId(info.planId) ?: return
    val scope = rememberCoroutineScope()
    val days = remember(plan.id) { ReadingPlans.days(plan) { BibleRepository.book(it).chapters } }
    val day = ReadingPlans.dayIndex(plan, info.planStart, today())
    val current = progress.filter { it.planId == plan.id && it.start == info.planStart }
    val mine = current.firstOrNull { it.uid == c.uid }?.done.orEmpty()
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("📖 " + (if (s.lang == Lang.TA) plan.ta else plan.en), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (day == null) {
                Text(tr("This plan hasn't started yet, or it has finished.", "இந்தத் திட்டம் இன்னும் தொடங்கவில்லை அல்லது முடிந்துவிட்டது."))
                return@Column
            }
            val today = days[day]
            Text(fmt(tr("Day {0} of {1}", "நாள் {0} / {1}"), day + 1, plan.days), style = MaterialTheme.typography.labelLarge)
            Text(chaptersLabel(today.chapters, s.lang), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { today.chapters.firstOrNull()?.let { (b, ch) -> onBibleAt(b, ch) } }) {
                    Icon(Icons.AutoMirrored.Filled.MenuBook, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Read", "வாசி"))
                }
                val read = day in mine
                Button(onClick = {
                    scope.launch {
                        runCatching { c.markPlanDay(mc.church.id, plan.id, info.planStart, day, !read, mine) }
                        onChange(runCatching { c.planProgress(mc.church.id) }.getOrDefault(progress))
                    }
                }) { Text(if (read) tr("✓ Read", "✓ வாசித்தேன்") else tr("Mark as read", "வாசித்ததாகக் குறி")) }
            }
            LinearProgressIndicator(progress = { mine.size.toFloat() / plan.days }, modifier = Modifier.fillMaxWidth())
            val streak = ReadingPlans.streak(mine, day)
            val readToday = current.count { day in it.done }
            Text(
                (if (streak > 0) "🔥 " + fmt(tr("{0}-day streak", "{0} நாள் தொடர்ச்சி"), streak) + " · " else "") +
                    fmt(tr("{0} of {1} days", "{0} / {1} நாட்கள்"), mine.size, plan.days) + " · " +
                    fmt(tr("{0} read today in the church", "இன்று சபையில் {0} பேர் வாசித்தனர்"), readToday),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** "Matthew 1–3" or "Matthew 28 – Mark 2". */
private fun chaptersLabel(chapters: List<Pair<Int, Int>>, lang: Lang): String {
    if (chapters.isEmpty()) return ""
    val (b1, c1) = chapters.first(); val (b2, c2) = chapters.last()
    val n1 = BibleRepository.book(b1).name(lang); val n2 = BibleRepository.book(b2).name(lang)
    return when {
        chapters.size == 1 -> "$n1 $c1"
        b1 == b2 -> "$n1 $c1–$c2"
        else -> "$n1 $c1 – $n2 $c2"
    }
}

/** The pastor's verse of the day on the News page, with Amen, reflections and sharing. */
@Composable
internal fun DayVerseCard(c: Community, mc: MyChurch, s: Settings) {
    val date = today().toString()
    val verse = mc.church.info.verses.firstOrNull { it.date == date } ?: return
    val cid = mc.church.id
    val scope = rememberCoroutineScope()
    var reflections by remember(cid, date) { mutableStateOf<List<Reflection>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(cid, date, reload) { reflections = runCatching { c.reflections(cid, date) }.getOrDefault(emptyList()) }
    val mine = reflections.firstOrNull { it.uid == c.uid }
    val amens = reflections.count { it.amen }
    val notes = reflections.filter { it.text.isNotBlank() }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChurchLogo(mc.church, 26.dp)
                Spacer(Modifier.width(8.dp))
                Text(tr("Today's verse from the pastor", "போதகரின் இன்றைய வசனம்"), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { sharing = true }) { Icon(Icons.Filled.Share, tr("Share", "பகிர்")) }
            }
            Text("“${verse.text}”", style = MaterialTheme.typography.bodyLarge)
            Text("— " + verse.ref, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = {
                    scope.launch { runCatching { c.reflect(cid, date, null, amen = !(mine?.amen ?: false)) }; reload++ }
                }) { Text((if (mine?.amen == true) "✓ " else "🙏 ") + tr("Amen", "ஆமென்") + if (amens > 0) " · $amens" else "") }
            }
            (if (showAll) notes else notes.take(3)).forEach { r ->
                Column {
                    Text(r.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text(r.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (notes.size > 3 && !showAll) TextButton(onClick = { showAll = true }) { Text(fmt(tr("See all {0} reflections", "அனைத்து {0} சிந்தனைகளையும் காண்க"), notes.size)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(draft, { draft = it.take(500) }, Modifier.weight(1f).keyboardPadding(),
                    placeholder = { Text(tr("What does this verse say to you?", "இந்த வசனம் உங்களுக்கு என்ன சொல்கிறது?")) }, maxLines = 4)
                IconButton(enabled = draft.isNotBlank(), onClick = {
                    val t = draft; draft = ""
                    scope.launch { runCatching { c.reflect(cid, date, t, amen = true) }.onSuccess { Joy.mark(com.biblewordings.app.data.Step.REFLECT) }; reload++ }
                }) { Icon(Icons.AutoMirrored.Filled.Send, tr("Send", "அனுப்பு")) }
            }
        }
    }
    if (sharing) ShareVerseDialog(verse.text, verse.ref, verse.text.any { it in '\u0B80'..'\u0BFF' }, com.biblewordings.app.data.Scene.SUNRISE, cid) { sharing = false }
}

/** A dialog with one text box and Send. */
@Composable
private fun TextEntryDialog(title: String, hint: String, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(hint, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(text, { text = it.take(3000) }, Modifier.fillMaxWidth().heightIn(min = 120.dp))
            }
        },
        confirmButton = { TextButton(enabled = text.isNotBlank(), onClick = { onSend(text) }) { Text(tr("Send", "அனுப்பு")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ரத்து")) } },
    )
}
