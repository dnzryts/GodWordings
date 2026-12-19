package com.biblewordings.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.biblewordings.app.community.ActivationRequest
import com.biblewordings.app.community.Church
import com.biblewordings.app.community.Community
import com.biblewordings.app.community.CommunityHub
import com.biblewordings.app.community.MyChurch
import com.biblewordings.app.community.Role
import com.biblewordings.app.data.fmt
import com.biblewordings.app.platform.Time
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration.Companion.days

@Composable
private fun Feature(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Shown in place of a paid feature until the church is activated. Pastors can request
 * activation; the app owner switches it on after payment.
 */
@Composable
/** [scrollable] = false when the card sits inside a list that already scrolls (scrolling inside scrolling crashes). */
internal fun PaidFeatureCard(c: Community, mc: MyChurch, modifier: Modifier = Modifier, scrollable: Boolean = true) {
    val scope = rememberCoroutineScope()
    var request by remember(mc.church.id) { mutableStateOf<ActivationRequest?>(null) }
    var trialDays by remember { mutableIntStateOf(14) }
    var startingTrial by remember { mutableStateOf(false) }
    var loaded by remember(mc.church.id) { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val isPastor = mc.me.role == Role.PASTOR
    LaunchedEffect(mc.church.id) {
        if (isPastor) request = runCatching { c.activationRequest(mc.church.id) }.getOrNull()
        trialDays = runCatching { c.trialDays() }.getOrDefault(14)
        loaded = true
    }
    Column(modifier.fillMaxWidth().then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(16.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WorkspacePremium, null, Modifier.size(28.dp))
                    Spacer(Modifier.size(10.dp))
                    Text(tr("Church Plus", "சபை பிளஸ்"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                Text(tr("These features are part of the paid plan for churches:", "இந்த வசதிகள் திருச்சபைகளுக்கான கட்டணத் திட்டத்தில் உள்ளன:"))
                Spacer(Modifier.height(8.dp))
                Feature(Icons.Filled.ChatBubbleOutline, tr("Group and cell chat", "குழு மற்றும் செல் அரட்டை"))
                Feature(Icons.Filled.VolunteerActivism, tr("Prayer requests to the pastor", "போதகருக்கு ஜெப விண்ணப்பங்கள்"))
                Feature(Icons.Filled.Groups, tr("Private chat with the pastor", "போதகருடன் தனிப்பட்ட அரட்டை"))
                Feature(Icons.Filled.Call, tr("Voice and video prayer calls in the app", "செயலியில் குரல் மற்றும் வீடியோ ஜெப அழைப்புகள்"))
                Spacer(Modifier.height(12.dp))
                when {
                    !isPastor -> Text(
                        tr("Ask your pastor to activate Church Plus for your church.", "உங்கள் திருச்சபைக்கு சபை பிளஸை இயக்க உங்கள் போதகரிடம் கேளுங்கள்."),
                        fontWeight = FontWeight.Medium,
                    )
                    !loaded -> CircularProgressIndicator(Modifier.size(24.dp))
                    !mc.church.trialUsed && request == null -> {
                        Button(
                            onClick = {
                                startingTrial = true
                                scope.launch {
                                    runCatching { c.startTrial(mc.church.id) }.onSuccess { failed = false; CommunityHub.refresh() }.onFailure { failed = true }
                                    startingTrial = false
                                }
                            },
                            enabled = !startingTrial, modifier = Modifier.fillMaxWidth(),
                        ) { Text(fmt(tr("Start {0}-day free trial", "{0} நாள் இலவச சோதனையைத் தொடங்கு"), trialDays)) }
                        Text(
                            tr("Try everything free. When the trial ends, these features stop until Church Plus is activated.",
                                "எல்லாவற்றையும் இலவசமாகப் பயன்படுத்துங்கள். சோதனை முடிந்ததும், சபை பிளஸ் இயக்கப்படும் வரை இந்த வசதிகள் நிற்கும்."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { asking = true }) { Text(tr("Or request activation now", "அல்லது இப்போதே செயல்படுத்தக் கோருங்கள்")) }
                    }
                    request != null -> {
                        Text(tr("Activation requested ✓", "செயல்படுத்தக் கோரப்பட்டது ✓"), fontWeight = FontWeight.Bold)
                        Text(
                            tr("We'll contact you about payment. Features switch on as soon as it's activated.",
                                "கட்டணம் குறித்து உங்களைத் தொடர்புகொள்வோம். இயக்கப்பட்டதும் வசதிகள் உடனே வேலை செய்யும்."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        TextButton(onClick = { asking = true }) { Text(tr("Update my contact details", "என் தொடர்பு விவரங்களைப் புதுப்பி")) }
                    }
                    else -> {
                        if (mc.church.trialUsed) Text(tr("Your free trial has ended.", "உங்கள் இலவசச் சோதனை முடிந்தது."), fontWeight = FontWeight.Bold)
                        Button(onClick = { asking = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(tr("Request activation", "செயல்படுத்தக் கோரு"))
                        }
                    }
                }
                if (failed) Text(tr("Couldn't connect. Check your internet and try again.", "இணைக்க முடியவில்லை. இணையத்தைச் சரிபார்த்து மீண்டும் முயற்சிக்கவும்."),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (asking) {
        var contact by remember { mutableStateOf(request?.contact ?: "") }
        var note by remember { mutableStateOf(request?.note ?: "") }
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(tr("Request Church Plus", "சபை பிளஸ் கோரிக்கை")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(fmt(tr("For {0}", "{0} க்காக"), mc.church.name), fontWeight = FontWeight.Bold)
                    OutlinedTextField(contact, { contact = it }, label = { Text(tr("Phone / WhatsApp", "தொலைபேசி / WhatsApp")) }, singleLine = true)
                    OutlinedTextField(note, { note = it }, label = { Text(tr("Message (optional)", "செய்தி (விருப்பம்)")) }, minLines = 2)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { c.requestActivation(mc.church, contact, note) }
                            .onSuccess { failed = false; request = c.activationRequest(mc.church.id) }.onFailure { failed = true }
                        asking = false
                    }
                }, enabled = contact.isNotBlank()) { Text(tr("Send", "அனுப்பு")) }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(tr("Cancel", "ரத்து")) } },
        )
    }
}

/** Small "Church Plus · active until …" line for pastors in the members screen. */
@Composable
internal fun PlanStatus(church: Church) {
    val until = church.premiumUntil
    val lang = LocalLang.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.WorkspacePremium, null, Modifier.size(18.dp))
        Spacer(Modifier.size(6.dp))
        Text(
            if (church.isPaid && until != null) fmt(tr("Church Plus · active until {0}", "சபை பிளஸ் · {0} வரை"), Time.shortDate(until.toLocalDateTime(Time.zone).date, lang))
            else if (church.inTrial) fmt(tr("Free trial · {0} days left", "இலவசச் சோதனை · {0} நாட்கள் மீதம்"), church.trialDaysLeft)
            else if (church.trialUsed) tr("Free trial ended · not active", "இலவசச் சோதனை முடிந்தது · இயக்கப்படவில்லை")
            else tr("Church Plus · not active", "சபை பிளஸ் · இயக்கப்படவில்லை"),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Your account id, needed once to make yourself the app owner (admin). */
@Composable
internal fun AccountIdDialog(c: Community, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("My account ID", "என் கணக்கு ID")) },
        text = {
            Column {
                Text(c.auth.session?.email ?: "", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(6.dp))
                Text(c.uid, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = { TextButton(onClick = { clipboard.setText(AnnotatedString(c.uid)); onDismiss() }) { Text(tr("Copy", "நகல்")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Close", "மூடு")) } },
    )
}

// ------------------------------------------------------------------ app owner: activate churches

@Composable
internal fun AdminScreen(c: Community, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var requests by remember { mutableStateOf<List<ActivationRequest>?>(null) }
    var churches by remember { mutableStateOf<List<Church>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var activating by remember { mutableStateOf<Church?>(null) }
    var error by remember { mutableStateOf(false) }
    var trialDays by remember { mutableIntStateOf(14) }
    LaunchedEffect(reload) {
        runCatching { requests = c.activationRequests(); churches = c.allChurches(); trialDays = c.trialDays(); error = false }.onFailure { error = true }
    }
    val lang = LocalLang.current
    val now = Clock.System.now()
    Overlay(tr("Church Plus activations", "சபை பிளஸ் செயல்படுத்தல்"), tr("App owner", "செயலி உரிமையாளர்"), onBack = onBack) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (error) item { Text(tr("Couldn't load. Check your internet.", "ஏற்ற முடியவில்லை. இணையத்தைச் சரிபார்க்கவும்."), color = MaterialTheme.colorScheme.error) }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(tr("Free trial length", "இலவசச் சோதனைக் காலம்"), fontWeight = FontWeight.Bold)
                        Text(fmt(tr("New trials: {0} days", "புதிய சோதனைகள்: {0} நாட்கள்"), trialDays), style = MaterialTheme.typography.bodySmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(7, 14, 30).forEach { d ->
                                androidx.compose.material3.FilterChip(trialDays == d, {
                                    scope.launch { runCatching { c.setTrialDays(d) }.onSuccess { trialDays = d } }
                                }, { Text(fmt(tr("{0} days", "{0} நாட்கள்"), d)) })
                            }
                        }
                    }
                }
            }
            item { Text(tr("Requests", "கோரிக்கைகள்"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            val reqs = requests
            if (reqs == null) item { CircularProgressIndicator() }
            else if (reqs.isEmpty()) item { Text(tr("No new requests.", "புதிய கோரிக்கைகள் இல்லை."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else items(reqs, key = { "r" + it.churchId }) { r ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(r.churchName + if (r.city.isNotBlank()) " · " + r.city else "", fontWeight = FontWeight.Bold)
                        Text("${r.name} · ${r.email}", style = MaterialTheme.typography.bodySmall)
                        if (r.contact.isNotBlank()) Text("☎ " + r.contact, style = MaterialTheme.typography.bodyMedium)
                        if (r.note.isNotBlank()) Text(r.note, style = MaterialTheme.typography.bodySmall)
                        r.requestedAt?.let { Text(Time.shortDate(it.toLocalDateTime(Time.zone).date, lang), style = MaterialTheme.typography.labelSmall) }
                        Row {
                            TextButton(onClick = { activating = churches.firstOrNull { it.id == r.churchId } ?: Church(r.churchId, r.churchName, r.city, "", "") }) {
                                Text(tr("Activate", "இயக்கு"))
                            }
                            TextButton(onClick = { scope.launch { runCatching { c.closeActivationRequest(r.churchId) }; reload++ } }) {
                                Text(tr("Dismiss", "நிராகரி"))
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(8.dp)); HorizontalDivider() }
            item { Text(fmt(tr("All churches ({0})", "அனைத்து திருச்சபைகள் ({0})"), churches.size), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            items(churches, key = { "c" + it.id }) { ch ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ch.name, fontWeight = FontWeight.Bold)
                            Text(listOf(ch.city, ch.code).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                            PlanStatus(ch)
                        }
                        TextButton(onClick = { activating = ch }) { Text(if (ch.isPremium) tr("Change", "மாற்று") else tr("Activate", "இயக்கு")) }
                    }
                }
            }
        }
    }
    activating?.let { ch ->
        AlertDialog(
            onDismissRequest = { activating = null },
            title = { Text(ch.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlanStatus(ch)
                    Text(tr("Activate Church Plus for:", "சபை பிளஸை இயக்கும் காலம்:"))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(30 to tr("1 month", "1 மாதம்"), 90 to tr("3 months", "3 மாதங்கள்"), 182 to tr("6 months", "6 மாதங்கள்"), 365 to tr("1 year", "1 ஆண்டு"))
                            .forEach { (days, label) ->
                                AssistChip(onClick = {
                                    // Extends from the current end date if it's still active.
                                    val from = ch.premiumUntil?.takeIf { it > now } ?: now
                                    scope.launch {
                                        runCatching { c.setPremium(ch.id, from + days.days, "${days}d") }
                                        runCatching { c.closeActivationRequest(ch.id) }
                                        activating = null; reload++
                                    }
                                }, label = { Text("+ $label") })
                            }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { activating = null }) { Text(tr("Close", "மூடு")) } },
            dismissButton = {
                if (ch.isPremium) TextButton(onClick = {
                    scope.launch { runCatching { c.setPremium(ch.id, null, "") }; activating = null; reload++ }
                }) { Text(tr("Turn off", "நிறுத்து"), color = MaterialTheme.colorScheme.error) }
            },
        )
    }
}


/** Reminds the pastor when the trial is about to end. */
@Composable
internal fun TrialReminder(c: Community, mc: MyChurch) {
    if (mc.me.role != Role.PASTOR || !mc.church.inTrial || mc.church.trialDaysLeft > 3) return
    var open by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.WorkspacePremium, null)
            Spacer(Modifier.size(10.dp))
            Text(
                if (mc.church.trialDaysLeft == 0) tr("Your free trial ends today.", "உங்கள் இலவசச் சோதனை இன்று முடிகிறது.")
                else fmt(tr("Your free trial ends in {0} days.", "உங்கள் இலவசச் சோதனை {0} நாட்களில் முடிகிறது."), mc.church.trialDaysLeft),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { open = true }) { Text(tr("Keep it", "தொடர")) }
        }
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        confirmButton = { TextButton(onClick = { open = false }) { Text(tr("Close", "மூடு")) } },
        text = { Column(Modifier.fillMaxWidth()) { PaidFeatureCard(c, mc) } },
    )
}

/** For the app owner: "2 Church Plus requests" at the top of the Church tab. */
@Composable
internal fun AdminRequestsBanner(c: Community, onOpen: () -> Unit) {
    var count by remember { mutableIntStateOf(0) }
    LaunchedEffect(c.uid) { if (c.isAdmin()) count = runCatching { c.activationRequests().size }.getOrDefault(0) }
    if (count == 0) return
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        onClick = onOpen,
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.WorkspacePremium, null)
            Spacer(Modifier.size(10.dp))
            Text(fmt(tr("{0} new Church Plus request(s)", "{0} புதிய சபை பிளஸ் கோரிக்கை(கள்)"), count), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(tr("Open", "திற"), color = MaterialTheme.colorScheme.primary)
        }
    }
}
