package com.biblewordings.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.biblewordings.app.community.Call
import com.biblewordings.app.community.Community
import com.biblewordings.app.community.CommunityHub
import com.biblewordings.app.community.Group
import com.biblewordings.app.community.Meeting
import com.biblewordings.app.community.MyChurch
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Settings
import com.biblewordings.app.data.fmt
import com.biblewordings.app.data.pick
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Time
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes

/** In-app calls work when the Agora App ID is configured. */
internal val callsEnabled: Boolean get() = CommunityHub.config?.agoraAppId.orEmpty().isNotBlank()

/** The call this phone is in right now (church id + call). Shown full-screen by [CallHost]. */
internal object CallSession {
    val current = MutableStateFlow<Pair<String, Call>?>(null)
    val dismissed = mutableSetOf<String>()
    fun join(churchId: String, call: Call) { dismissed += call.id; current.value = churchId to call }
}

/** Starts a call and opens it. */
internal suspend fun startCall(c: Community, churchId: String, title: String, video: Boolean, groupId: String = "", threadUid: String = "") {
    CallSession.join(churchId, c.startCall(churchId, title, video, groupId, threadUid))
}

/** Audio + video call buttons for a top bar. */
@Composable
internal fun CallActions(onCall: (video: Boolean) -> Unit) {
    if (!callsEnabled) return
    IconButton(onClick = { onCall(false) }) { Icon(Icons.Filled.Call, tr("Voice call", "குரல் அழைப்பு")) }
    IconButton(onClick = { onCall(true) }) { Icon(Icons.Filled.Videocam, tr("Video call", "வீடியோ அழைப்பு")) }
}

/** "Prayer call in progress — Join" strip. */
@Composable
internal fun LiveCallBanner(call: Call, onJoin: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(Color(0xFFE53935), RoundedCornerShape(50)))
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(tr("Live now", "இப்போது நேரலையில்"), style = MaterialTheme.typography.labelLarge)
                Text(fmt(tr("{0} started a call", "{0} அழைப்பைத் தொடங்கினார்"), call.startedByName), style = MaterialTheme.typography.bodySmall)
            }
            Button(onClick = onJoin) {
                Icon(if (call.video) Icons.Filled.Videocam else Icons.Filled.Call, null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp)); Text(tr("Join", "சேர்"))
            }
        }
    }
}

/** Watches for a live call matching [match] (group or private thread) and shows a join banner. */
@Composable
internal fun LiveCallFor(c: Community, mc: MyChurch, match: (Call) -> Boolean) {
    if (!callsEnabled) return
    var live by remember { mutableStateOf<Call?>(null) }
    val inCall by CallSession.current.collectAsState()
    LaunchedEffect(mc.church.id) {
        while (true) {
            live = runCatching { c.liveCalls(mc.church.id, mc.me) }.getOrNull()?.firstOrNull(match)
            delay(8_000)
        }
    }
    val l = live
    if (l != null && inCall?.second?.id != l.id) LiveCallBanner(l) { CallSession.join(mc.church.id, l) }
}

// ------------------------------------------------------------------ the call window + incoming calls

/** Lives at the app root: shows the call full-screen and pops up incoming calls. */
@Composable
fun CallHost(s: Settings) {
    val lang = s.lang
    val session by CallSession.current.collectAsState()
    val signedIn by CommunityHub.signedIn.collectAsState()
    val churches by CommunityHub.churches.collectAsState()
    var incoming by remember { mutableStateOf<Pair<String, Call>?>(null) }

    // Connect at start-up (not only when the Church tab opens) so calls can reach you.
    LaunchedEffect(Unit) {
        CommunityHub.init()
        if (CommunityHub.client?.signedIn == true) { CommunityHub.onSignedIn(); runCatching { CommunityHub.refresh() } }
    }

    // Look for calls that were just started for you while the app is open.
    LaunchedEffect(signedIn, churches?.size) {
        val c = CommunityHub.client ?: return@LaunchedEffect
        if (!signedIn || !callsEnabled) return@LaunchedEffect
        while (true) {
            if (CallSession.current.value == null && incoming == null) {
                val now = Clock.System.now()
                for (mc in CommunityHub.churches.value.orEmpty()) {
                    val call = runCatching { c.liveCalls(mc.church.id, mc.me) }.getOrNull()?.firstOrNull { k ->
                        k.startedBy != c.uid && k.id !in CallSession.dismissed &&
                            (k.startedAt ?: Instant.DISTANT_PAST) > now - 5.minutes &&
                            (k.threadUid.isNotEmpty() || k.groupId in mc.me.groups || (k.groupId.isEmpty() && k.threadUid.isEmpty()))
                    }
                    if (call != null) { incoming = mc.church.id to call; break }
                }
            }
            delay(10_000)
        }
    }

    incoming?.let { (cid, call) ->
        AlertDialog(
            onDismissRequest = { CallSession.dismissed += call.id; incoming = null },
            icon = { Icon(if (call.video) Icons.Filled.Videocam else Icons.Filled.Call, null) },
            title = {
                Text(if (call.threadUid.isNotEmpty()) fmt(pick(lang, "{0} is calling", "{0} அழைக்கிறார்"), call.startedByName)
                else fmt(pick(lang, "Prayer call: {0}", "ஜெப அழைப்பு: {0}"), call.title))
            },
            text = { Text(if (call.video) pick(lang, "Video call", "வீடியோ அழைப்பு") else pick(lang, "Voice call", "குரல் அழைப்பு")) },
            confirmButton = { Button(onClick = { incoming = null; CallSession.join(cid, call) }) { Text(pick(lang, "Join", "சேர்")) } },
            dismissButton = { TextButton(onClick = { CallSession.dismissed += call.id; incoming = null }) { Text(pick(lang, "Not now", "இப்போது வேண்டாம்")) } },
        )
    }

    session?.let { (cid, call) -> CallWindow(cid, call, s) { CallSession.current.value = null } }
}

@Composable
private fun CallWindow(churchId: String, call: Call, s: Settings, onClose: () -> Unit) {
    val lang = s.lang
    val c = CommunityHub.client ?: return onClose()
    val platform = LocalPlatform.current
    val scope = rememberCoroutineScope()
    val participant = remember(call.id) { Random.nextInt(1, Int.MAX_VALUE) }
    var names by remember(call.id) { mutableStateOf(call.names) }
    var allowed by remember(call.id) { mutableStateOf<Boolean?>(null) }
    val me = CommunityHub.churches.value.orEmpty().firstOrNull { it.church.id == churchId }?.me
    val canEnd = call.startedBy == c.uid || me?.role?.isLeader == true

    LaunchedEffect(call.id) { platform.requestCallPermissions(call.video) { allowed = it } }
    // Keep the call marked live, publish your name, pick up others' names, and close if it was ended.
    LaunchedEffect(call.id, allowed) {
        if (allowed != true) return@LaunchedEffect
        while (true) {
            runCatching { c.inCall(churchId, call.id, participant) }
            runCatching { c.getCall(churchId, call.id) }.getOrNull()?.let { latest ->
                if (!latest.active) { onClose(); return@LaunchedEffect }
                names = latest.names
            }
            delay(8_000)
        }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Box(Modifier.fillMaxSize().background(Color(0xFF0B1420))) {
            when (allowed) {
                null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                false -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        pick(lang, "Allow the microphone (and camera for video) to join the call.", "அழைப்பில் சேர மைக்ரோஃபோனை (வீடியோவுக்கு கேமராவையும்) அனுமதியுங்கள்."),
                        color = Color.White,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onClose) { Text(pick(lang, "Close", "மூடு")) }
                }
                true -> platform.CallView(
                    appId = CommunityHub.config?.agoraAppId.orEmpty(), channel = call.channel, title = call.title, participant = participant,
                    video = call.video, names = names, myName = c.myName, canEndForAll = canEnd,
                    onLeave = onClose,
                    onEndForAll = { scope.launch { runCatching { c.endCall(churchId, call.id) }; onClose() } },
                    versePicker = { onPick, onDismiss -> VersePicker(s, { onPick(it.ref, it.text) }, onDismiss) },
                )
            }
            if (allowed != true) Text(
                call.title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 16.dp),
            )
        }
    }
}

// ------------------------------------------------------------------ prayer meetings (News page)

private fun meetingTime(m: Meeting, lang: Lang): String {
    val start = m.startsAt ?: return ""
    val dt = start.toLocalDateTime(Time.zone)
    return Time.longDate(dt.date, lang) + " · " + Time.label12(Time.hm(dt.hour, dt.minute))
}

/** Upcoming meetings and live church calls, shown at the top of News. */
@Composable
internal fun MeetingsSection(c: Community, mc: MyChurch, s: Settings, reloadKey: Int) {
    val scope = rememberCoroutineScope()
    val platform = LocalPlatform.current
    var meetings by remember(mc.church.id) { mutableStateOf<List<Meeting>>(emptyList()) }
    var groups by remember(mc.church.id) { mutableStateOf<List<Group>>(emptyList()) }
    var editing by remember { mutableStateOf<Meeting?>(null) }
    var creating by remember { mutableStateOf(false) }
    var startNow by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    val failed = tr("Couldn't connect. Check your internet and try again.", "இணைக்க முடியவில்லை. இணையத்தைச் சரிபார்த்து மீண்டும் முயற்சிக்கவும்.")
    LaunchedEffect(mc.church.id, reload, reloadKey) {
        runCatching { c.upcomingMeetings(mc.church.id, mc.me) }.onSuccess { meetings = it }
        runCatching { c.groups(mc.church.id) }.onSuccess { groups = it }
    }
    val canSchedule = mc.me.role.isLeader || groups.any { it.leaderUid == c.uid }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LiveCallFor(c, mc) { it.threadUid.isEmpty() && (it.groupId.isEmpty() || it.groupId in mc.me.groups) }
        if (meetings.isNotEmpty() || canSchedule) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tr("Prayer meetings", "ஜெபக் கூட்டங்கள்"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (canSchedule) TextButton(onClick = { creating = true }) {
                Icon(Icons.Filled.CalendarMonth, null, Modifier.size(18.dp)); Spacer(Modifier.size(4.dp)); Text(tr("Schedule", "திட்டமிடு"))
            }
        }
        if (mc.me.role.isLeader && callsEnabled && mc.church.isPremium) OutlinedButton(onClick = { startNow = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.Call, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text(tr("Start a prayer call now", "இப்போது ஜெப அழைப்பைத் தொடங்கு"))
        }
        error?.let { ErrorLine(it) }
        meetings.forEach { m ->
            MeetingCard(m, groups.firstOrNull { it.id == m.groupId }?.name, s.lang, inAppReady = callsEnabled && mc.church.isPremium,
                canEdit = mc.me.role.isLeader || m.createdBy == c.uid,
                onJoin = {
                    if (!m.inApp) platform.openUrl(m.link)
                    else scope.launch { runCatching { c.meetingCall(mc.church.id, m) }.onSuccess { CallSession.join(mc.church.id, it) }.onFailure { error = failed } }
                },
                onCalendar = { m.startsAt?.let { platform.addToCalendar(m.title, if (m.inApp) "Bible Wordings app" else m.link, it.toEpochMilliseconds(), emptyList()) } },
                onShare = {
                    platform.shareText(listOfNotNull(m.title, meetingTime(m, s.lang), m.description.takeIf { it.isNotBlank() },
                        if (m.inApp) "Bible Wordings · ${mc.church.name}" else m.link).joinToString("\n"))
                },
                onEdit = { editing = m },
                onDelete = { scope.launch { runCatching { c.deleteMeeting(mc.church.id, m.id) }; reload++ } },
            )
        }
    }

    if (creating || editing != null) MeetingDialog(editing, groups.filter { mc.me.role.isLeader || it.leaderUid == c.uid }, allowChurchWide = mc.me.role.isLeader,
        allowInApp = callsEnabled && mc.church.isPremium,
        onDismiss = { creating = false; editing = null }) { title, desc, start, dur, link, inApp, video, groupId ->
        scope.launch {
            runCatching { c.saveMeeting(mc.church.id, editing?.id, title, desc, start, dur, link, inApp, video, groupId) }.onFailure { error = failed }
            creating = false; editing = null; reload++
        }
    }
    if (startNow) AlertDialog(
        onDismissRequest = { startNow = false },
        title = { Text(tr("Start a prayer call", "ஜெப அழைப்பைத் தொடங்கு")) },
        text = { Text(tr("Everyone in the church who has the app open will be invited to join.", "செயலியைத் திறந்துள்ள திருச்சபையினர் அனைவரும் சேர அழைக்கப்படுவார்கள்.")) },
        confirmButton = {
            Row {
                TextButton(onClick = { startNow = false; scope.launch { runCatching { startCall(c, mc.church.id, mc.church.name, video = false) }.onFailure { error = failed } } }) {
                    Icon(Icons.Filled.Call, null, Modifier.size(18.dp)); Spacer(Modifier.size(4.dp)); Text(tr("Voice", "குரல்"))
                }
                TextButton(onClick = { startNow = false; scope.launch { runCatching { startCall(c, mc.church.id, mc.church.name, video = true) }.onFailure { error = failed } } }) {
                    Icon(Icons.Filled.Videocam, null, Modifier.size(18.dp)); Spacer(Modifier.size(4.dp)); Text(tr("Video", "வீடியோ"))
                }
            }
        },
        dismissButton = { TextButton(onClick = { startNow = false }) { Text(tr("Cancel", "ரத்து")) } },
    )
}

@Composable
private fun ErrorLine(text: String) = Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)

@Composable
private fun MeetingCard(
    m: Meeting, groupName: String?, lang: Lang, inAppReady: Boolean, canEdit: Boolean,
    onJoin: () -> Unit, onCalendar: () -> Unit, onShare: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val now = Clock.System.now()
    val start = m.startsAt ?: now
    val open = now > start - 15.minutes && now < start + m.durationMin.minutes
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(m.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Schedule, null, Modifier.size(15.dp)); Spacer(Modifier.size(4.dp))
                        Text(meetingTime(m, lang), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (!m.inApp) Icons.Filled.Link else if (m.video) Icons.Filled.Videocam else Icons.Filled.Call, null, Modifier.size(15.dp))
                        Spacer(Modifier.size(4.dp))
                        Text(
                            (if (!m.inApp) pick(lang, "Online meeting link", "இணையக் கூட்ட இணைப்பு")
                            else if (m.video) pick(lang, "Video call in the app", "செயலியில் வீடியோ அழைப்பு")
                            else pick(lang, "Voice call in the app", "செயலியில் குரல் அழைப்பு")) +
                                (groupName?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) { Icon(Icons.Filled.MoreVert, null) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text(pick(lang, "Share", "பகிர்")) }, onClick = { menu = false; onShare() })
                        if (canEdit) {
                            DropdownMenuItem(text = { Text(pick(lang, "Edit", "திருத்து")) }, onClick = { menu = false; onEdit() })
                            DropdownMenuItem(text = { Text(pick(lang, "Delete", "நீக்கு"), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
                        }
                    }
                }
            }
            if (m.description.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(m.description, style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onJoin, enabled = open && (!m.inApp || inAppReady)) {
                    Text(if (open) pick(lang, "Join", "சேர்") else pick(lang, "Opens 15 min before", "15 நிமிடம் முன் திறக்கும்"))
                }
                OutlinedButton(onClick = onCalendar) {
                    Icon(Icons.Filled.EventAvailable, null, Modifier.size(16.dp)); Spacer(Modifier.size(4.dp)); Text(pick(lang, "Calendar", "நாட்காட்டி"))
                }
            }
        }
    }
}

@Composable
private fun MeetingDialog(
    initial: Meeting?, groups: List<Group>, allowChurchWide: Boolean, allowInApp: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, desc: String, start: Instant, durationMin: Int, link: String, inApp: Boolean, video: Boolean, groupId: String) -> Unit,
) {
    val lang = LocalLang.current
    val startInit = initial?.startsAt?.toLocalDateTime(Time.zone)
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    var date by remember { mutableStateOf(startInit?.date ?: Time.today()) }
    var time by remember { mutableStateOf(startInit?.let { Time.hm(it.hour, it.minute) } ?: "19:30") }
    var duration by remember { mutableIntStateOf(initial?.durationMin ?: 60) }
    var inApp by remember { mutableStateOf(initial?.inApp ?: allowInApp) }
    var video by remember { mutableStateOf(initial?.video ?: true) }
    var link by remember { mutableStateOf(initial?.link ?: "") }
    var groupId by remember { mutableStateOf(initial?.groupId ?: if (allowChurchWide) "" else groups.firstOrNull()?.id ?: "") }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var groupMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("Schedule a prayer meeting", "ஜெபக் கூட்டத்தைத் திட்டமிடு") else tr("Edit meeting", "கூட்டத்தைத் திருத்து")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(tr("Title", "தலைப்பு")) }, singleLine = true)
                OutlinedTextField(desc, { desc = it }, label = { Text(tr("Details (optional)", "விவரங்கள் (விருப்பம்)")) }, minLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickDate = true }) { Text(Time.shortDate(date, lang)) }
                    OutlinedButton(onClick = { pickTime = true }) { Text(Time.label12(time)) }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 45, 60, 90, 120).forEach { d -> FilterChip(duration == d, { duration = d }, { Text(fmt(tr("{0} min", "{0} நிமி"), d)) }) }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(inApp, { inApp = true }, SegmentedButtonDefaults.itemShape(0, 2), enabled = allowInApp) { Text(tr("In the app", "செயலியில்")) }
                    SegmentedButton(!inApp, { inApp = false }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(tr("Link", "இணைப்பு")) }
                }
                if (!allowInApp) Text(
                    if (!callsEnabled) tr("In-app calls are not set up in this version of the app yet. Use a meeting link for now.", "செயலியில் அழைப்புகள் இந்தப் பதிப்பில் இன்னும் அமைக்கப்படவில்லை. இப்போதைக்கு கூட்ட இணைப்பைப் பயன்படுத்தவும்.")
                    else tr("In-app meetings need Church Plus or the free trial. Use a meeting link for now.", "செயலியில் கூட்டங்களுக்கு Church Plus அல்லது இலவச சோதனை தேவை. இப்போதைக்கு கூட்ட இணைப்பைப் பயன்படுத்தவும்."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (inApp) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(video, { video = true }, { Text(tr("Video", "வீடியோ")) }, leadingIcon = { Icon(Icons.Filled.Videocam, null, Modifier.size(16.dp)) })
                    FilterChip(!video, { video = false }, { Text(tr("Voice only", "குரல் மட்டும்")) }, leadingIcon = { Icon(Icons.Filled.Call, null, Modifier.size(16.dp)) })
                }
                else OutlinedTextField(link, { link = it }, label = { Text(tr("Google Meet / Zoom / WhatsApp link", "Google Meet / Zoom / WhatsApp இணைப்பு")) }, singleLine = true)
                Box {
                    OutlinedButton(onClick = { groupMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(fmt(tr("For: {0}", "யாருக்கு: {0}"),
                            if (groupId.isEmpty()) tr("Whole church", "முழு திருச்சபை") else groups.firstOrNull { it.id == groupId }?.name ?: "—"))
                    }
                    DropdownMenu(groupMenu, { groupMenu = false }) {
                        if (allowChurchWide) DropdownMenuItem(text = { Text(tr("Whole church", "முழு திருச்சபை")) }, onClick = { groupId = ""; groupMenu = false })
                        groups.forEach { g -> DropdownMenuItem(text = { Text(g.name) }, onClick = { groupId = g.id; groupMenu = false }) }
                    }
                }
                Text(tr("Members get a notification and can add it to their calendar.", "உறுப்பினர்களுக்கு அறிவிப்பு செல்லும்; நாட்காட்டியில் சேர்க்கலாம்."), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val t = Time.parseHm(time) ?: LocalTime(19, 30)
                    onSave(title, desc, Time.at(date, t).toInstant(Time.zone), duration, link, inApp, video, groupId)
                },
                enabled = title.isNotBlank() && (inApp || link.startsWith("http")) && (allowChurchWide || groupId.isNotEmpty()),
            ) { Text(tr("Save", "சேமி")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ரத்து")) } },
    )
    if (pickDate) DatePickDialog(date, onPicked = { d: LocalDate -> date = d; pickDate = false }, onDismiss = { pickDate = false })
    if (pickTime) {
        val t = Time.parseHm(time)
        TimePickDialog(t?.hour ?: 19, t?.minute ?: 30, onPicked = { h, m -> time = Time.hm(h, m); pickTime = false }, onDismiss = { pickTime = false })
    }
}
