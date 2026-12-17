package com.biblewordings.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biblewordings.app.community.Announcement
import com.biblewordings.app.community.Community
import com.biblewordings.app.community.CommunityHub
import com.biblewordings.app.community.FirebaseException
import com.biblewordings.app.community.Group
import com.biblewordings.app.community.Member
import com.biblewordings.app.community.Message
import com.biblewordings.app.community.MyChurch
import com.biblewordings.app.community.PrayerRequest
import com.biblewordings.app.community.RequestStatus
import com.biblewordings.app.community.Role
import com.biblewordings.app.community.Thread
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Settings
import com.biblewordings.app.data.fmt
import com.biblewordings.app.data.pick
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Time
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.plus
import kotlinx.datetime.DatePeriod

/** The Church tab: news, groups, the pastor, sermon videos and sermon notes. */
@Composable
fun ChurchTabScreen(
    state: AppState, s: Settings, onOpenVideo: (String) -> Unit, onEditNote: (com.biblewordings.app.data.Note) -> Unit,
    onBibleAt: (Int, Int) -> Unit = { _, _ -> },
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val pages = listOf(
        tr("News", "செய்திகள்"),
        tr("Together", "ஒன்றாக"),
        tr("Groups", "குழுக்கள்"),
        tr("Pastor", "போதகர்"),
        tr("Sermons", "பிரசங்கம்"),
        tr("My notes", "என் குறிப்புகள்"),
    )
    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = page, edgePadding = 8.dp) {
            pages.forEachIndexed { i, label -> Tab(page == i, { page = i }, text = { Text(label, maxLines = 1) }) }
        }
        Box(Modifier.weight(1f)) {
            when (page) {
                0 -> CommunityGate(s) { c, mc -> NewsPage(c, mc, s) }
                1 -> CommunityGate(s) { c, mc -> TogetherPage(c, mc, s, onBibleAt) }
                2 -> CommunityGate(s) { c, mc -> GroupsPage(c, mc, s) }
                3 -> CommunityGate(s) { c, mc -> PastorPage(c, mc, s) }
                4 -> VideosScreen(state, s, onOpenVideo)
                else -> NotesScreen(state, s, onEditNote)
            }
        }
    }
}

// ------------------------------------------------------------------ shared bits

/** Runs a network action, showing a friendly message on failure. */
private class Busy {
    var working by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

@Composable
internal fun friendly(e: Throwable): String {
    val code = (e as? FirebaseException)?.code ?: ""
    val msg = e.message ?: ""
    return when {
        "EMAIL_EXISTS" in msg -> tr("An account with this email already exists. Sign in instead.", "இந்த மின்னஞ்சலுக்கு ஏற்கனவே கணக்கு உள்ளது. உள்நுழையவும்.")
        "INVALID_LOGIN_CREDENTIALS" in msg || "INVALID_PASSWORD" in msg || "EMAIL_NOT_FOUND" in msg ->
            tr("Wrong email or password.", "மின்னஞ்சல் அல்லது கடவுச்சொல் தவறு.")
        "WEAK_PASSWORD" in msg -> tr("Use a password of at least 6 characters.", "குறைந்தது 6 எழுத்துகள் கொண்ட கடவுச்சொல்லைப் பயன்படுத்துங்கள்.")
        "INVALID_EMAIL" in msg -> tr("That email address doesn't look right.", "மின்னஞ்சல் முகவரி சரியாக இல்லை.")
        "TOO_MANY_ATTEMPTS" in msg -> tr("Too many tries. Please wait a few minutes.", "பல முயற்சிகள். சில நிமிடங்கள் காத்திருங்கள்.")
        (e as? FirebaseException)?.permissionDenied == true || code == "PERMISSION_DENIED" ->
            tr("You don't have permission for this.", "இதற்கு உங்களுக்கு அனுமதி இல்லை.")
        else -> tr("Couldn't connect. Check your internet and try again.", "இணைக்க முடியவில்லை. இணையத்தைச் சரிபார்த்து மீண்டும் முயற்சிக்கவும்.")
    }
}

@Composable
private fun rememberBusy() = remember { Busy() }

@Composable
internal fun ErrorText(text: String?) {
    if (text != null) Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

@Composable
internal fun ago(i: Instant?, lang: Lang): String {
    i ?: return ""
    val mins = (Clock.System.now() - i).inWholeMinutes
    return when {
        mins < 1 -> pick(lang, "just now", "இப்போது")
        mins < 60 -> fmt(pick(lang, "{0}m ago", "{0} நிமி முன்"), mins)
        mins < 24 * 60 -> fmt(pick(lang, "{0}h ago", "{0} மணி முன்"), mins / 60)
        mins < 7 * 24 * 60 -> fmt(pick(lang, "{0}d ago", "{0} நாள் முன்"), mins / (24 * 60))
        else -> Time.shortDate(i.toLocalDateTime(Time.zone).date, lang)
    }
}

/** "Wed, Sun · 7:30 PM" */
private fun scheduleText(g: Group, lang: Lang): String =
    listOfNotNull(
        g.days.takeIf { it.isNotEmpty() }?.joinToString(", ") { Time.dayShort(it, lang) },
        g.time.takeIf { it.isNotBlank() }?.let { Time.label12(it) },
    ).joinToString(" · ")

@Composable
private fun EmptyNote(text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

/** A full-screen page on top of the Church tab with its own back arrow. */
@Composable
internal fun Overlay(title: String, subtitle: String? = null, onBack: () -> Unit, actions: @Composable () -> Unit = {}, content: @Composable () -> Unit) {
    PlatformBackHandler(true, onBack)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                actions()
            }
            HorizontalDivider()
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

// ------------------------------------------------------------------ gate: setup → sign in → church

@Composable
private fun CommunityGate(s: Settings, content: @Composable (Community, MyChurch) -> Unit) {
    var ready by remember { mutableStateOf(false) }
    var client by remember { mutableStateOf<Community?>(null) }
    LaunchedEffect(Unit) { client = CommunityHub.init(); ready = true }
    val signedIn by CommunityHub.signedIn.collectAsState()
    val churches by CommunityHub.churches.collectAsState()
    val current by CommunityHub.current.collectAsState()
    var loadError by remember { mutableStateOf<Throwable?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    val platform = LocalPlatform.current

    LaunchedEffect(signedIn, reload, ready) {
        if (ready && signedIn && client != null) {
            loadError = null
            runCatching { CommunityHub.refresh() }.onFailure { loadError = it }
            platform.syncCommunityChecks(true)
        }
    }

    val c = client
    when {
        !ready -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        c == null -> NotSetUp()
        !signedIn -> SignInPage(c, s)
        loadError != null && churches == null -> Column(
            Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(friendly(loadError!!), style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { reload++ }) { Text(tr("Try again", "மீண்டும் முயற்சிக்கவும்")) }
        }
        churches == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        churches!!.isEmpty() || current == null -> JoinOrCreatePage(c, s)
        else -> Box(Modifier.fillMaxSize()) {
            var adminOpen by remember { mutableStateOf(false) }
            Column(Modifier.fillMaxSize()) {
                AdminRequestsBanner(c) { adminOpen = true }
                ChurchHeader(c, current!!, churches!!, s)
                Box(Modifier.weight(1f)) { content(c, current!!) }
            }
            if (adminOpen) AdminScreen(c) { adminOpen = false }
        }
    }
}

@Composable
private fun NotSetUp() {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Groups, null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(tr("Church community is coming soon", "திருச்சபை சமூகம் விரைவில் வருகிறது"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            tr("Announcements, groups, cell schedules, prayer requests and chat with your pastor will appear here once the online service is connected.",
                "இணைய சேவை இணைக்கப்பட்டதும் அறிவிப்புகள், குழுக்கள், செல் அட்டவணை, ஜெப விண்ணப்பங்கள் மற்றும் போதகருடன் அரட்டை இங்கே வரும்."),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SignInPage(c: Community, s: Settings) {
    val platform = LocalPlatform.current
    val scope = rememberCoroutineScope()
    val busy = rememberBusy()
    var create by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf(s.profile.name) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var info by remember { mutableStateOf<String?>(null) }
    val resetSent = tr("We sent a password reset link to your email.", "கடவுச்சொல் மாற்றும் இணைப்பை உங்கள் மின்னஞ்சலுக்கு அனுப்பினோம்.")
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    val errorText = errorCause?.let { friendly(it) }
    val webClientId = CommunityHub.config?.webClientId.orEmpty()

    fun after(newName: String) = scope.launch {
        runCatching { c.saveProfile(newName.ifBlank { c.myName }) }
        CommunityHub.onSignedIn()
    }

    Column(
        Modifier.fillMaxSize().keyboardPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Filled.Groups, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text(tr("Join your church online", "உங்கள் திருச்சபையுடன் இணையுங்கள்"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            tr("Get announcements, join cell groups, send prayer requests and chat privately with your pastor.",
                "அறிவிப்புகளைப் பெறுங்கள், செல் குழுக்களில் சேருங்கள், ஜெப விண்ணப்பங்களை அனுப்புங்கள், போதகருடன் தனிப்பட்ட முறையில் பேசுங்கள்."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (webClientId.isNotBlank()) {
            Button(
                onClick = {
                    errorCause = null
                    busy.working = true
                    platform.googleSignIn(webClientId) { token, err ->
                        if (token == null) {
                            busy.working = false
                            if (err != null) info = err
                        } else scope.launch {
                            runCatching { c.auth.signInWithGoogle(token) }
                                .onSuccess { after(it.name.ifBlank { name }) }
                                .onFailure { errorCause = it }
                            busy.working = false
                        }
                    }
                },
                enabled = !busy.working, modifier = Modifier.fillMaxWidth().height(48.dp),
            ) { Text("G  " + tr("Continue with Google", "Google மூலம் தொடரவும்")) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(Modifier.weight(1f))
                Text("  " + tr("or with email", "அல்லது மின்னஞ்சல் மூலம்") + "  ", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(Modifier.weight(1f))
            }
        }
        if (create) OutlinedTextField(name, { name = it }, label = { Text(tr("Your name", "உங்கள் பெயர்")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            email, { email = it }, label = { Text(tr("Email", "மின்னஞ்சல்")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            password, { password = it }, label = { Text(tr("Password", "கடவுச்சொல்")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        )
        ErrorText(errorText)
        if (info != null) Text(info!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        Button(
            onClick = {
                errorCause = null; info = null; busy.working = true
                scope.launch {
                    runCatching {
                        if (create) c.auth.signUp(email, password, name) else c.auth.signIn(email, password)
                    }.onSuccess { after(if (create) name else it.name) }.onFailure { errorCause = it }
                    busy.working = false
                }
            },
            enabled = !busy.working && email.contains('@') && password.length >= 6 && (!create || name.isNotBlank()),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            if (busy.working) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            else Text(if (create) tr("Create account", "கணக்கை உருவாக்கு") else tr("Sign in", "உள்நுழை"))
        }
        Row {
            TextButton(onClick = { create = !create; errorCause = null }) {
                Text(if (create) tr("I already have an account", "எனக்கு ஏற்கனவே கணக்கு உள்ளது") else tr("New here? Create an account", "புதியவரா? கணக்கை உருவாக்குங்கள்"))
            }
            Spacer(Modifier.weight(1f))
            if (!create) TextButton(
                onClick = { scope.launch { runCatching { c.auth.sendPasswordReset(email) }.onSuccess { info = resetSent }.onFailure { errorCause = it } } },
                enabled = email.contains('@'),
            ) { Text(tr("Forgot password?", "கடவுச்சொல் மறந்ததா?")) }
        }
        Text(
            tr("Your name and messages are shared only with the churches you join.", "உங்கள் பெயரும் செய்திகளும் நீங்கள் சேரும் திருச்சபைகளுடன் மட்டுமே பகிரப்படும்."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun JoinOrCreatePage(c: Community, s: Settings) {
    val scope = rememberCoroutineScope()
    var code by rememberSaveable { mutableStateOf("") }
    var found by remember { mutableStateOf<com.biblewordings.app.community.Church?>(null) }
    var notFound by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    var working by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(fmt(tr("Welcome, {0}!", "வரவேற்கிறோம், {0}!"), c.myName), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(tr("Ask your pastor or church office for your church's 6-letter code.", "உங்கள் திருச்சபையின் 6 எழுத்துக் குறியீட்டை போதகரிடம் அல்லது அலுவலகத்திடம் கேளுங்கள்."))
        OutlinedTextField(
            code, { code = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6); notFound = false },
            label = { Text(tr("Church code", "திருச்சபை குறியீடு")) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        if (notFound) ErrorText(tr("No church found with this code.", "இந்தக் குறியீட்டில் திருச்சபை இல்லை."))
        ErrorText(errorCause?.let { friendly(it) })
        Button(
            onClick = {
                working = true; errorCause = null
                scope.launch {
                    runCatching { c.findChurch(code) }.onSuccess { found = it; notFound = it == null }.onFailure { errorCause = it }
                    working = false
                }
            },
            enabled = code.length == 6 && !working, modifier = Modifier.fillMaxWidth().height(48.dp),
        ) { Text(tr("Find my church", "என் திருச்சபையைத் தேடு")) }
        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Text(tr("Are you a pastor or church leader?", "நீங்கள் போதகரா அல்லது திருச்சபைத் தலைவரா?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(tr("Start your church here. You'll get a code to share with your members.", "உங்கள் திருச்சபையை இங்கே தொடங்குங்கள். உறுப்பினர்களுடன் பகிர ஒரு குறியீடு கிடைக்கும்."))
        OutlinedButton(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text(tr("Start a church community", "திருச்சபை சமூகத்தைத் தொடங்கு")) }
        TextButton(onClick = { CommunityHub.signOut() }) { Text(fmt(tr("Not {0}? Sign out", "{0} இல்லையா? வெளியேறு"), c.myName)) }
    }

    found?.let { ch ->
        AlertDialog(
            onDismissRequest = { found = null },
            title = { Text(ch.name) },
            text = { Text(listOf(ch.city, tr("Join this church?", "இந்தத் திருச்சபையில் சேரவா?")).filter { it.isNotBlank() }.joinToString("\n")) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { runCatching { c.join(ch) }.onSuccess { CommunityHub.added(it) }.onFailure { errorCause = it }; found = null }
                }) { Text(tr("Join", "சேர்")) }
            },
            dismissButton = { TextButton(onClick = { found = null }) { Text(tr("Cancel", "ரத்து")) } },
        )
    }
    if (creating) ChurchEditDialog(null, onDismiss = { creating = false }) { name, city ->
        scope.launch { runCatching { c.createChurch(name, city) }.onSuccess { CommunityHub.added(it) }.onFailure { errorCause = it }; creating = false }
    }
}

@Composable
private fun ChurchEditDialog(initial: com.biblewordings.app.community.Church?, onDismiss: () -> Unit, onSave: (String, String) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var city by remember { mutableStateOf(initial?.city ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("Start a church community", "திருச்சபை சமூகத்தைத் தொடங்கு") else tr("Church details", "திருச்சபை விவரங்கள்")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(tr("Church name", "திருச்சபையின் பெயர்")) }, singleLine = true)
                OutlinedTextField(city, { city = it }, label = { Text(tr("City / area", "நகரம் / பகுதி")) }, singleLine = true)
                if (initial == null) Text(
                    tr("You'll be the pastor (admin) and can make others leaders.", "நீங்கள் போதகராக (நிர்வாகி) இருப்பீர்கள்; மற்றவர்களைத் தலைவர்களாக்கலாம்."),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, city) }, enabled = name.isNotBlank()) { Text(tr("Save", "சேமி")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ரத்து")) } },
    )
}

@Composable
private fun ChurchHeader(c: Community, mc: MyChurch, all: List<MyChurch>, s: Settings) {
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var addMore by remember { mutableStateOf(false) }
    var showId by remember { mutableStateOf(false) }
    var churchSettings by remember { mutableStateOf(false) }
    var admin by remember { mutableStateOf(false) }
    var isAdmin by remember { mutableStateOf(false) }
    LaunchedEffect(c.uid) { isAdmin = c.isAdmin() }
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable { menu = true }.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                ChurchLogo(mc.church, 30.dp)
                Spacer(Modifier.size(8.dp))
                Column(Modifier.weight(1f, fill = false)) {
                    Text(mc.church.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(roleLabel(mc.me.role, s.lang) + (if (mc.church.city.isNotBlank()) " · " + mc.church.city else ""),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Icon(Icons.Filled.ArrowDropDown, null)
            }
            DropdownMenu(menu, { menu = false }) {
                all.forEach { o ->
                    DropdownMenuItem(text = { Text(o.church.name + if (o.church.id == mc.church.id) "  ✓" else "") }, onClick = { CommunityHub.select(o); menu = false })
                }
                HorizontalDivider()
                DropdownMenuItem(text = { Text(tr("Join or start another church", "மற்றொரு திருச்சபையில் சேர் / தொடங்கு")) }, onClick = { addMore = true; menu = false })
                if (mc.me.role == Role.PASTOR) DropdownMenuItem(text = { Text(tr("Church settings", "திருச்சபை அமைப்புகள்")) }, onClick = { churchSettings = true; menu = false })
                DropdownMenuItem(text = { Text(tr("My account ID", "என் கணக்கு ID")) }, onClick = { showId = true; menu = false })
                if (isAdmin) DropdownMenuItem(text = { Text(tr("Church Plus activations", "சபை பிளஸ் செயல்படுத்தல்")) }, onClick = { admin = true; menu = false })
                DropdownMenuItem(text = { Text(tr("Sign out", "வெளியேறு")) }, onClick = { CommunityHub.signOut(); menu = false })
            }
        }
        IconButton(onClick = { settings = !settings }) { Icon(Icons.Filled.People, tr("Members", "உறுப்பினர்கள்")) }
    }
    if (showId) AccountIdDialog(c) { showId = false }
    if (settings || churchSettings || addMore || admin) Box(Modifier.fillMaxSize()) {
    if (settings) MembersOverlay(c, mc, s) { settings = false }
    if (churchSettings) ChurchSettingsOverlay(c, mc, s) { churchSettings = false }
    if (admin) AdminScreen(c) { admin = false; scope.launch { runCatching { CommunityHub.refresh() } } }
    if (addMore) Overlay(tr("Add a church", "திருச்சபையைச் சேர்"), onBack = { addMore = false }) {
        val before = all.size
        val now by CommunityHub.churches.collectAsState()
        LaunchedEffect(now?.size) { if ((now?.size ?: 0) > before) addMore = false }
        JoinOrCreatePage(c, s)
    }
    }
}

@Composable
private fun roleLabel(r: Role, lang: Lang) = when (r) {
    Role.PASTOR -> pick(lang, "Pastor", "போதகர்")
    Role.LEADER -> pick(lang, "Leader", "தலைவர்")
    Role.MEMBER -> pick(lang, "Member", "உறுப்பினர்")
}

// ------------------------------------------------------------------ members & church settings

@Composable
private fun MembersOverlay(c: Community, mc: MyChurch, s: Settings, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val platform = LocalPlatform.current
    var members by remember { mutableStateOf<List<Member>?>(null) }
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    var editChurch by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload) { runCatching { c.members(mc.church.id) }.onSuccess { members = it }.onFailure { errorCause = it } }
    val isPastor = mc.me.role == Role.PASTOR
    val invite = fmt(
        tr("Join {0} on the Bible Wordings app. Church code: {1}", "Bible Wordings செயலியில் {0} திருச்சபையில் சேருங்கள். குறியீடு: {1}"),
        mc.church.name, mc.church.code,
    )

    Box(Modifier.fillMaxSize()) {
    Overlay(mc.church.name, tr("Members", "உறுப்பினர்கள்"), onBack = onClose, actions = {
        if (isPastor) IconButton(onClick = { editChurch = true }) { Icon(Icons.Filled.Edit, tr("Edit", "திருத்து")) }
    }) {
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(tr("Church code", "திருச்சபை குறியீடு"), style = MaterialTheme.typography.labelLarge)
                        Text(mc.church.code, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(tr("Members enter this code in the app to join.", "சேர உறுப்பினர்கள் இந்தக் குறியீட்டைச் செயலியில் உள்ளிடுவார்கள்."), style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { platform.shareText(invite) }) {
                            Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text(tr("Invite members", "உறுப்பினர்களை அழை"))
                        }
                    }
                }
            }
            if (mc.me.role.isLeader) item { PlanStatus(mc.church) }
            item { ErrorText(errorCause?.let { friendly(it) }) }
            val list = members
            if (list == null) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else items(list, key = { it.uid }) { m ->
                MemberRow(m, mc, s) { action ->
                    scope.launch {
                        runCatching {
                            when (action) {
                                is Role -> c.setRole(mc.church.id, m.uid, action)
                                else -> c.removeMember(mc.church.id, m.uid)
                            }
                        }.onFailure { errorCause = it }
                        reload++
                    }
                }
            }
            item {
                Spacer(Modifier.height(16.dp))
                if (mc.church.ownerUid != c.uid) TextButton(onClick = { confirmLeave = true }) {
                    Text(tr("Leave this church", "இந்தத் திருச்சபையை விட்டு விலகு"), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (editChurch) ChurchSettingsOverlay(c, mc, s) { editChurch = false }
    }
    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false },
        title = { Text(tr("Leave this church?", "இந்தத் திருச்சபையை விட்டு விலகவா?")) },
        text = { Text(tr("You'll stop seeing its announcements, groups and messages. You can join again with the code.", "அதன் அறிவிப்புகள், குழுக்கள், செய்திகள் இனி தெரியாது. குறியீட்டைக் கொண்டு மீண்டும் சேரலாம்.")) },
        confirmButton = {
            TextButton(onClick = {
                scope.launch { runCatching { c.leave(mc.church.id) }; CommunityHub.refresh(); confirmLeave = false; onClose() }
            }) { Text(tr("Leave", "விலகு"), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text(tr("Cancel", "ரத்து")) } },
    )
}

@Composable
private fun MemberRow(m: Member, mc: MyChurch, s: Settings, onAction: (Any) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val canManage = mc.me.role == Role.PASTOR && m.uid != mc.me.uid
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Text(m.name.take(1).uppercase(), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(m.name.ifBlank { "—" } + if (m.uid == mc.me.uid) " " + tr("(you)", "(நீங்கள்)") else "", fontWeight = FontWeight.Medium)
            Text(roleLabel(m.role, s.lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (canManage) Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, null) }
            DropdownMenu(menu, { menu = false }) {
                Role.entries.filter { it != m.role }.forEach { r ->
                    DropdownMenuItem(text = { Text(fmt(tr("Make {0}", "{0} ஆக்கு"), roleLabel(r, s.lang))) }, onClick = { menu = false; onAction(r) })
                }
                DropdownMenuItem(text = { Text(tr("Remove from church", "திருச்சபையிலிருந்து நீக்கு"), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onAction(Unit) })
            }
        }
    }
}

// ------------------------------------------------------------------ news

@Composable
private fun NewsPage(c: Community, mc: MyChurch, s: Settings) {
    val scope = rememberCoroutineScope()
    var items by remember(mc.church.id) { mutableStateOf<List<Announcement>?>(null) }
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var writing by remember { mutableStateOf(false) }
    val platform = LocalPlatform.current
    LaunchedEffect(mc.church.id, reload) {
        errorCause = null
        runCatching { c.announcements(mc.church.id) }.onSuccess { items = it }.onFailure { errorCause = it }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { TrialReminder(c, mc) }
            item { ChurchInfoCard(mc, s) }
            item { DayVerseCard(c, mc, s) }
            item { MeetingsSection(c, mc, s, reload) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Announcements", "அறிவிப்புகள்"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { reload++ }) { Icon(Icons.Filled.Refresh, tr("Refresh", "புதுப்பி")) }
                }
                ErrorText(errorCause?.let { friendly(it) })
            }
            val list = items
            if (list == null && errorCause == null) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (list != null && list.isEmpty()) item {
                EmptyNote(if (mc.me.role.isLeader) tr("Post the first announcement for your church.", "உங்கள் திருச்சபைக்கு முதல் அறிவிப்பை இடுங்கள்.")
                else tr("No announcements yet.", "இன்னும் அறிவிப்புகள் இல்லை."))
            }
            else if (list != null) items(list, key = { it.id }) { a ->
                AnnouncementCard(a, mc, s,
                    onPin = { scope.launch { runCatching { c.setPinned(mc.church.id, a.id, !a.pinned) }; reload++ } },
                    onDelete = { scope.launch { runCatching { c.deleteAnnouncement(mc.church.id, a.id) }; reload++ } },
                    onShare = { platform.shareText(a.title + "\n\n" + a.body + "\n— " + mc.church.name) },
                )
            }
        }
        if (mc.me.role.isLeader) ExtendedFloatingActionButton(
            onClick = { writing = true }, icon = { Icon(Icons.Filled.Campaign, null) },
            text = { Text(tr("Announce", "அறிவி")) }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    if (writing) AnnouncementDialog(onDismiss = { writing = false }) { title, body, pinned ->
        scope.launch {
            runCatching { c.postAnnouncement(mc.church.id, title, body, pinned) }.onFailure { errorCause = it }
            writing = false; reload++
        }
    }
}

@Composable
private fun AnnouncementCard(a: Announcement, mc: MyChurch, s: Settings, onPin: () -> Unit, onDelete: () -> Unit, onShare: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = if (a.pinned) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                if (a.pinned) { Icon(Icons.Filled.PushPin, null, Modifier.size(18.dp).padding(top = 2.dp)); Spacer(Modifier.size(6.dp)) }
                Text(a.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(28.dp)) { Icon(Icons.Filled.MoreVert, null) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem(text = { Text(tr("Share", "பகிர்")) }, onClick = { menu = false; onShare() })
                        if (mc.me.role.isLeader) {
                            DropdownMenuItem(text = { Text(if (a.pinned) tr("Unpin", "பின் நீக்கு") else tr("Pin to top", "மேலே பின் செய்")) }, onClick = { menu = false; onPin() })
                            DropdownMenuItem(text = { Text(tr("Delete", "நீக்கு"), color = MaterialTheme.colorScheme.error) }, onClick = { menu = false; onDelete() })
                        }
                    }
                }
            }
            if (a.body.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(a.body) }
            Spacer(Modifier.height(8.dp))
            Text(a.name + " · " + ago(a.createdAt, s.lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AnnouncementDialog(onDismiss: () -> Unit, onPost: (String, String, Boolean) -> Unit) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var pinned by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("New announcement", "புதிய அறிவிப்பு")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text(tr("Title", "தலைப்பு")) }, singleLine = true)
                OutlinedTextField(body, { body = it }, label = { Text(tr("Message", "செய்தி")) }, minLines = 4, modifier = Modifier.heightIn(max = 260.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Pin to top", "மேலே பின் செய்"), Modifier.weight(1f)); Switch(pinned, { pinned = it })
                }
                Text(tr("Members get a notification.", "உறுப்பினர்களுக்கு அறிவிப்பு செல்லும்."), style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onPost(title, body, pinned) }, enabled = title.isNotBlank()) { Text(tr("Post", "இடு")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ரத்து")) } },
    )
}

// ------------------------------------------------------------------ groups & cell schedules

@Composable
private fun GroupsPage(c: Community, mc: MyChurch, s: Settings) {
    val scope = rememberCoroutineScope()
    var groups by remember(mc.church.id) { mutableStateOf<List<Group>?>(null) }
    var mine by remember(mc.church.id) { mutableStateOf(mc.me.groups.toSet()) }
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Group?>(null) }
    var creating by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Group?>(null) }
    LaunchedEffect(mc.church.id, reload) {
        errorCause = null
        runCatching { c.groups(mc.church.id) }.onSuccess { groups = it }.onFailure { errorCause = it }
        runCatching { c.myChurches().firstOrNull { it.church.id == mc.church.id }?.me?.groups?.toSet() }.getOrNull()?.let { mine = it }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Groups & cells", "குழுக்கள் & செல்கள்"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { reload++ }) { Icon(Icons.Filled.Refresh, tr("Refresh", "புதுப்பி")) }
                }
                ErrorText(errorCause?.let { friendly(it) })
            }
            val list = groups
            if (list == null && errorCause == null) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (list != null && list.isEmpty()) item {
                EmptyNote(if (mc.me.role.isLeader) tr("Create cell groups with their meeting day, time and place.", "செல் குழுக்களை அவற்றின் கூடும் நாள், நேரம், இடத்துடன் உருவாக்குங்கள்.")
                else tr("No groups yet.", "இன்னும் குழுக்கள் இல்லை."))
            }
            else if (list != null) {
                val (joined, others) = list.partition { it.id in mine }
                if (joined.isNotEmpty()) item { SectionTitle(tr("My groups", "என் குழுக்கள்")) }
                items(joined, key = { "j" + it.id }) { g -> GroupCard(g, true, s) { open = g } }
                if (others.isNotEmpty()) item { SectionTitle(tr("Other groups", "மற்ற குழுக்கள்")) }
                items(others, key = { "o" + it.id }) { g -> GroupCard(g, false, s) { open = g } }
            }
        }
        if (mc.me.role.isLeader) ExtendedFloatingActionButton(
            onClick = { creating = true }, icon = { Icon(Icons.Filled.Add, null) },
            text = { Text(tr("New group", "புதிய குழு")) }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    if (creating || editing != null) GroupEditDialog(editing, onDismiss = { creating = false; editing = null }) { name, desc, days, time, place ->
        scope.launch {
            runCatching {
                val e = editing
                if (e == null) c.saveGroup(mc.church.id, null, name, desc, days, time, place)
                else c.saveGroup(mc.church.id, e.id, name, desc, days, time, place, e.leaderUid, e.leaderName)
            }.onSuccess { g -> if (open?.id == g.id) open = g }.onFailure { errorCause = it }
            creating = false; editing = null; reload++
        }
    }
    open?.let { g ->
        GroupOverlay(c, mc, g, joined = g.id in mine, s,
            onBack = { open = null; reload++ },
            onEdit = { editing = g },
            onJoined = { yes -> mine = if (yes) mine + g.id else mine - g.id },
            onDeleted = { open = null; reload++ },
        )
    }
}

@Composable
private fun GroupCard(g: Group, joined: Boolean, s: Settings, onOpen: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(g.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (joined) AssistChip(onClick = onOpen, label = { Text(tr("Joined", "சேர்ந்துள்ளீர்")) }, leadingIcon = { Icon(Icons.Filled.ChatBubbleOutline, null, Modifier.size(16.dp)) })
            }
            if (g.description.isNotBlank()) Text(g.description, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sched = scheduleText(g, s.lang)
            if (sched.isNotBlank()) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Schedule, null, Modifier.size(16.dp)); Spacer(Modifier.size(6.dp)); Text(sched, style = MaterialTheme.typography.bodySmall)
            }
            if (g.place.isNotBlank()) Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Place, null, Modifier.size(16.dp)); Spacer(Modifier.size(6.dp)); Text(g.place, style = MaterialTheme.typography.bodySmall)
            }
            if (g.leaderName.isNotBlank()) Text(fmt(tr("Leader: {0}", "தலைவர்: {0}"), g.leaderName), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun GroupEditDialog(initial: Group?, onDismiss: () -> Unit, onSave: (String, String, List<Int>, String, String) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var desc by remember { mutableStateOf(initial?.description ?: "") }
    val days = remember { mutableStateListOf<Int>().also { it.addAll(initial?.days ?: emptyList()) } }
    var time by remember { mutableStateOf(initial?.time ?: "19:30") }
    var place by remember { mutableStateOf(initial?.place ?: "") }
    var pickTime by remember { mutableStateOf(false) }
    val lang = LocalLang.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) tr("New group", "புதிய குழு") else tr("Edit group", "குழுவைத் திருத்து")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(tr("Group name (e.g. North cell)", "குழுவின் பெயர் (எ.கா. வடக்கு செல்)")) }, singleLine = true)
                OutlinedTextField(desc, { desc = it }, label = { Text(tr("About this group", "இந்தக் குழுவைப் பற்றி")) }, minLines = 2)
                Text(tr("Meets on", "கூடும் நாட்கள்"), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(7, 1, 2, 3, 4, 5, 6).forEach { d ->
                        FilterChip(d in days, { if (d in days) days.remove(d) else days.add(d) }, { Text(Time.dayShort(d, lang)) })
                    }
                }
                OutlinedButton(onClick = { pickTime = true }) { Icon(Icons.Filled.Schedule, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text(Time.label12(time)) }
                OutlinedTextField(place, { place = it }, label = { Text(tr("Place / address", "இடம் / முகவரி")) }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, desc, days.toList(), time, place) }, enabled = name.isNotBlank()) { Text(tr("Save", "சேமி")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ரத்து")) } },
    )
    if (pickTime) {
        val t = Time.parseHm(time)
        TimePickDialog(t?.hour ?: 19, t?.minute ?: 30, onPicked = { h, m -> time = Time.hm(h, m); pickTime = false }, onDismiss = { pickTime = false })
    }
}

/** Next meeting time of a weekly group, for "Add to calendar". */
private fun nextMeeting(g: Group): Long? {
    val t = Time.parseHm(g.time) ?: return null
    val today = Time.today()
    val now = Time.now()
    for (i in 0..7) {
        val d: LocalDate = today.plus(DatePeriod(days = i))
        val iso = d.dayOfWeek.ordinal + 1
        if (g.days.isNotEmpty() && iso !in g.days) continue
        val at = Time.at(d, t)
        if (at > now) return at.toInstant(Time.zone).toEpochMilliseconds()
    }
    return null
}

@Composable
private fun GroupOverlay(
    c: Community, mc: MyChurch, g: Group, joined: Boolean, s: Settings,
    onBack: () -> Unit, onEdit: () -> Unit, onJoined: (Boolean) -> Unit, onDeleted: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val platform = LocalPlatform.current
    var members by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var isIn by remember { mutableStateOf(joined) }
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showMembers by remember { mutableStateOf(false) }
    val canEdit = mc.me.role.isLeader || g.leaderUid == c.uid
    LaunchedEffect(g.id, isIn) { runCatching { c.groupMembers(mc.church.id, g.id) }.onSuccess { members = it } }

    Overlay(g.name, scheduleText(g, s.lang), onBack = onBack, actions = {
        if ((isIn || mc.me.role.isLeader) && mc.church.isPremium) CallActions { video ->
            scope.launch { runCatching { startCall(c, mc.church.id, g.name, video, groupId = g.id) }.onFailure { errorCause = it } }
        }
        if (canEdit) {
            IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, tr("Edit", "திருத்து")) }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Delete", "நீக்கு")) }
        }
    }) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (g.description.isNotBlank()) Text(g.description)
                if (g.place.isNotBlank()) Row(
                    Modifier.clickable { platform.openUrl("https://www.google.com/maps/search/?api=1&query=" + com.biblewordings.app.platform.urlEncode(g.place)) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Place, null, Modifier.size(16.dp)); Spacer(Modifier.size(6.dp))
                    Text(g.place, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(onClick = { showMembers = true }, label = { Text(fmt(tr("{0} members", "{0} உறுப்பினர்கள்"), members.size)) },
                        leadingIcon = { Icon(Icons.Filled.People, null, Modifier.size(16.dp)) })
                    if (g.days.isNotEmpty() && g.time.isNotBlank()) AssistChip(
                        onClick = { nextMeeting(g)?.let { platform.addToCalendar(g.name, g.place, it, g.days) } },
                        label = { Text(tr("Calendar", "நாட்காட்டி")) }, leadingIcon = { Icon(Icons.Filled.EventAvailable, null, Modifier.size(16.dp)) },
                    )
                    Spacer(Modifier.weight(1f))
                    if (isIn) TextButton(onClick = {
                        scope.launch { runCatching { c.leaveGroup(mc.church.id, g.id) }.onSuccess { isIn = false; onJoined(false) }.onFailure { errorCause = it } }
                    }) { Text(tr("Leave", "விலகு")) }
                }
                ErrorText(errorCause?.let { friendly(it) })
            }
            HorizontalDivider()
            if (isIn || mc.me.role.isLeader) LiveCallFor(c, mc) { it.groupId == g.id }
            if ((isIn || mc.me.role.isLeader) && !mc.church.isPremium) {
                PaidFeatureCard(c, mc)
            } else if (isIn || mc.me.role.isLeader) {
                ChatView(c, s, parent = c.groupChat(mc.church.id, g.id), emptyText = tr("Say hello to your group 👋", "உங்கள் குழுவுக்கு வணக்கம் சொல்லுங்கள் 👋"))
            } else Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(tr("Join this group to see its chat and get updates.", "இந்தக் குழுவின் அரட்டையைப் பார்க்கவும் புதுப்பிப்புகளைப் பெறவும் சேருங்கள்."))
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    scope.launch { runCatching { c.joinGroup(mc.church.id, g.id) }.onSuccess { isIn = true; onJoined(true) }.onFailure { errorCause = it } }
                }) { Text(tr("Join group", "குழுவில் சேர்")) }
            }
        }
    }
    if (showMembers) AlertDialog(
        onDismissRequest = { showMembers = false },
        title = { Text(g.name) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { members.forEach { Text("• " + it.second + if (it.first == g.leaderUid) "  (" + tr("Leader", "தலைவர்") + ")" else "") } } },
        confirmButton = { TextButton(onClick = { showMembers = false }) { Text(tr("Close", "மூடு")) } },
    )
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(fmt(tr("Delete \"{0}\"?", "\"{0}\" நீக்கவா?"), g.name)) },
        confirmButton = {
            TextButton(onClick = { scope.launch { runCatching { c.deleteGroup(mc.church.id, g.id) }; confirmDelete = false; onDeleted() } }) {
                Text(tr("Delete", "நீக்கு"), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel", "ரத்து")) } },
    )
}

// ------------------------------------------------------------------ chat

/**
 * Messages in [parent]/[collection], checked for new ones every few seconds while open.
 * [onSend] defaults to posting a plain message.
 */
@Composable
private fun ChatView(
    c: Community, s: Settings, parent: String, collection: String = "messages", emptyText: String = "",
    header: (@Composable () -> Unit)? = null,
    onSend: (suspend (String) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val messages = remember(parent) { mutableStateListOf<Message>() }
    var loaded by remember(parent) { mutableStateOf(false) }
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    var text by rememberSaveable(parent) { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    suspend fun pull() {
        val since = messages.lastOrNull()?.createdAt
        runCatching { c.messages(parent, since, collection) }.onSuccess { new ->
            val known = messages.map { it.id }.toSet()
            messages.addAll(new.filter { it.id !in known })
            errorCause = null
        }.onFailure { if (!loaded) errorCause = it }
        loaded = true
    }
    LaunchedEffect(parent) { while (true) { pull(); delay(4_000) } }
    var e2e by remember(parent) { mutableStateOf<com.biblewordings.app.community.E2EStatus?>(null) }
    LaunchedEffect(parent, messages.size) { e2e = runCatching { c.e2eStatus(parent) }.getOrNull() }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1 + if (header != null) 1 else 0) }

    Column(Modifier.fillMaxSize().keyboardPadding()) {
        e2e?.let { st ->
            if (st.encrypted) Text("🔒 " + tr("End-to-end encrypted", "முழுமையாக மறையாக்கப்பட்டது"),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            else if (st.youEnabled && st.missing.isNotEmpty()) Text(
                fmt(tr("Not encrypted: {0} hasn't turned on encryption", "மறையாக்கம் இல்லை: {0} இன்னும் இயக்கவில்லை"), st.missing.take(3).joinToString(", ")),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 12.dp, end = 12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = listState, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (header != null) item { header() }
            if (!loaded) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (messages.isEmpty() && emptyText.isNotBlank()) item { EmptyNote(emptyText) }
            items(messages, key = { it.id }) { m -> Bubble(m, mine = m.uid == c.uid, s) }
            item { ErrorText(errorCause?.let { friendly(it) }) }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.Bottom) {
            OutlinedTextField(
                text, { text = it }, placeholder = { Text(tr("Write a message", "செய்தி எழுதுங்கள்")) },
                modifier = Modifier.weight(1f), maxLines = 5, shape = RoundedCornerShape(24.dp),
            )
            IconButton(
                onClick = {
                    val t = text.trim(); if (t.isEmpty()) return@IconButton
                    sending = true
                    scope.launch {
                        runCatching { if (onSend != null) onSend(t) else c.send(parent, t, collection) }
                            .onSuccess { text = ""; pull() }.onFailure { errorCause = it }
                        sending = false
                    }
                },
                enabled = text.isNotBlank() && !sending,
            ) { Icon(Icons.AutoMirrored.Filled.Send, tr("Send", "அனுப்பு"), tint = MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
private fun Bubble(m: Message, mine: Boolean, s: Settings) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        if (!mine) Text(m.name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp))
        Surface(
            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp, 16.dp, if (mine) 4.dp else 16.dp, if (mine) 16.dp else 4.dp),
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (m.unreadable) Text("🔒 " + tr("Encrypted message — can't be read on this phone", "மறையாக்கப்பட்ட செய்தி — இந்த ஃபோனில் படிக்க முடியாது"),
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else Text(m.text)
                Text((if (m.encrypted) "🔒 " else "") + (m.createdAt?.toLocalDateTime(Time.zone)?.let { Time.label12(Time.hm(it.hour, it.minute)) } ?: ""),
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.End))
            }
        }
    }
}

// ------------------------------------------------------------------ pastor: requests & private chat

@Composable
private fun PastorPage(c: Community, mc: MyChurch, s: Settings) {
    if (!mc.church.isPremium) PaidFeatureCard(c, mc, Modifier.fillMaxSize())
    else if (mc.me.role.isLeader) LeaderInbox(c, mc, s) else MemberPastorPage(c, mc, s)
}

@Composable
private fun statusLabel(st: RequestStatus) = when (st) {
    RequestStatus.OPEN -> tr("New", "புதியது")
    RequestStatus.PRAYING -> tr("Praying", "ஜெபிக்கப்படுகிறது")
    RequestStatus.ANSWERED -> tr("Answered", "பதில் கிடைத்தது")
}

@Composable
private fun MemberPastorPage(c: Community, mc: MyChurch, s: Settings) {
    val scope = rememberCoroutineScope()
    var requests by remember(mc.church.id) { mutableStateOf<List<PrayerRequest>?>(null) }
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var writing by remember { mutableStateOf(false) }
    var openRequest by remember { mutableStateOf<PrayerRequest?>(null) }
    var chat by remember { mutableStateOf(false) }
    LaunchedEffect(mc.church.id, reload) {
        runCatching { c.myRequests(mc.church.id) }.onSuccess { requests = it; errorCause = null }.onFailure { errorCause = it }
    }
    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(Modifier.fillMaxWidth().clickable { chat = true }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.ChatBubbleOutline, null)
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tr("Message your pastor", "போதகருக்குச் செய்தி அனுப்புங்கள்"), fontWeight = FontWeight.Bold)
                            Text(tr("A private conversation with the pastoral team.", "போதக குழுவுடன் தனிப்பட்ட உரையாடல்."), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("My prayer requests", "என் ஜெப விண்ணப்பங்கள்"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { reload++ }) { Icon(Icons.Filled.Refresh, tr("Refresh", "புதுப்பி")) }
                }
                ErrorText(errorCause?.let { friendly(it) })
            }
            val list = requests
            if (list == null && errorCause == null) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (list != null && list.isEmpty()) item { EmptyNote(tr("Send a prayer request — your pastor will pray and can reply to you.", "ஜெப விண்ணப்பம் அனுப்புங்கள் — போதகர் ஜெபித்து உங்களுக்குப் பதில் அளிக்கலாம்.")) }
            else if (list != null) items(list, key = { it.id }) { r -> RequestCard(r, s, showName = false) { openRequest = r } }
        }
        ExtendedFloatingActionButton(
            onClick = { writing = true }, icon = { Icon(Icons.Filled.VolunteerActivism, null) },
            text = { Text(tr("Prayer request", "ஜெப விண்ணப்பம்")) }, modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    if (writing) RequestDialog(onDismiss = { writing = false }) { text, pastorOnly ->
        scope.launch { runCatching { c.postRequest(mc.church.id, text, pastorOnly) }.onFailure { errorCause = it }; writing = false; reload++ }
    }
    openRequest?.let { r -> RequestOverlay(c, mc, r, s, onBack = { openRequest = null; reload++ }) }
    if (chat) Overlay(tr("Pastor", "போதகர்"), mc.church.name, onBack = { chat = false }, actions = {
        CallActions { video -> scope.launch { runCatching { startCall(c, mc.church.id, c.myName, video, threadUid = c.uid) }.onFailure { errorCause = it } } }
    }) {
        Column(Modifier.fillMaxSize()) {
        LiveCallFor(c, mc) { it.threadUid == c.uid }
        ChatView(c, s, parent = c.threadPath(mc.church.id, c.uid),
            emptyText = tr("Write to your pastor. Only the pastor and church leaders can read this.", "உங்கள் போதகருக்கு எழுதுங்கள். போதகரும் திருச்சபைத் தலைவர்களும் மட்டுமே இதைப் படிக்க முடியும்."),
            onSend = { t -> c.sendDirect(mc.church.id, c.uid, t) })
        }
    }
}

@Composable
private fun RequestCard(r: PrayerRequest, s: Settings, showName: Boolean, onOpen: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (showName) Text(r.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                if (r.pastorOnly) { Icon(Icons.Filled.Lock, tr("Pastor only", "போதகர் மட்டும்"), Modifier.size(14.dp)); Spacer(Modifier.size(6.dp)) }
                Surface(
                    color = when (r.status) {
                        RequestStatus.OPEN -> MaterialTheme.colorScheme.tertiaryContainer
                        RequestStatus.PRAYING -> MaterialTheme.colorScheme.secondaryContainer
                        RequestStatus.ANSWERED -> MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(50),
                ) { Text(statusLabel(r.status), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) }
            }
            Spacer(Modifier.height(6.dp))
            Text(if (r.unreadable) "🔒 " + tr("Encrypted prayer request", "மறையாக்கப்பட்ட ஜெப விண்ணப்பம்") else (if (r.encrypted) "🔒 " else "") + r.text,
                maxLines = 4, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Text(ago(r.createdAt, s.lang) + if (r.lastReplyAt != null) " · " + tr("replied", "பதில் உள்ளது") else "",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun RequestDialog(onDismiss: () -> Unit, onSend: (String, Boolean) -> Unit) {
    var text by remember { mutableStateOf("") }
    var pastorOnly by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Prayer request", "ஜெப விண்ணப்பம்")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(text, { text = it }, label = { Text(tr("What can we pray for?", "எதற்காக ஜெபிக்கலாம்?")) }, minLines = 4, modifier = Modifier.heightIn(max = 260.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Pastor only", "போதகர் மட்டும்"))
                        Text(
                            if (pastorOnly) tr("Only the pastor can see this.", "போதகர் மட்டுமே பார்க்க முடியும்.")
                            else tr("Church leaders can also see and pray.", "திருச்சபைத் தலைவர்களும் பார்த்து ஜெபிக்கலாம்."),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(pastorOnly, { pastorOnly = it })
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSend(text, pastorOnly) }, enabled = text.isNotBlank()) { Text(tr("Send", "அனுப்பு")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel", "ரத்து")) } },
    )
}

@Composable
private fun RequestOverlay(c: Community, mc: MyChurch, r: PrayerRequest, s: Settings, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(r.status) }
    var confirmDelete by remember { mutableStateOf(false) }
    val mine = r.uid == c.uid
    Overlay(if (mine) tr("My prayer request", "என் ஜெப விண்ணப்பம்") else r.name, ago(r.createdAt, s.lang), onBack = onBack, actions = {
        if (mine || mc.me.role == Role.PASTOR) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, tr("Delete", "நீக்கு")) }
    }) {
        ChatView(
            c, s, parent = c.requestPath(mc.church.id, r.id), collection = "replies",
            header = {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        if (r.pastorOnly) Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, null, Modifier.size(14.dp)); Spacer(Modifier.size(4.dp))
                            Text(tr("Pastor only", "போதகர் மட்டும்"), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(if (r.unreadable) "🔒 " + tr("Encrypted prayer request — can't be read on this phone", "மறையாக்கப்பட்ட ஜெப விண்ணப்பம் — இந்த ஃபோனில் படிக்க முடியாது") else r.text,
                            style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(8.dp))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            RequestStatus.entries.forEachIndexed { i, st ->
                                SegmentedButton(status == st, {
                                    status = st
                                    scope.launch { runCatching { c.setStatus(mc.church.id, r.id, st) } }
                                }, SegmentedButtonDefaults.itemShape(i, RequestStatus.entries.size)) { Text(statusLabel(st), maxLines = 1) }
                            }
                        }
                    }
                }
            },
            onSend = { t -> c.reply(mc.church.id, r.id, t) },
        )
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(tr("Delete this prayer request?", "இந்த ஜெப விண்ணப்பத்தை நீக்கவா?")) },
        confirmButton = {
            TextButton(onClick = { scope.launch { runCatching { c.deleteRequest(mc.church.id, r.id) }; confirmDelete = false; onBack() } }) {
                Text(tr("Delete", "நீக்கு"), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Cancel", "ரத்து")) } },
    )
}

@Composable
private fun LeaderInbox(c: Community, mc: MyChurch, s: Settings) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var requests by remember(mc.church.id) { mutableStateOf<List<PrayerRequest>?>(null) }
    var threads by remember(mc.church.id) { mutableStateOf<List<Thread>?>(null) }
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf<String?>(RequestStatus.OPEN.code) }
    var openRequest by remember { mutableStateOf<PrayerRequest?>(null) }
    var openThread by remember { mutableStateOf<Thread?>(null) }
    LaunchedEffect(mc.church.id, reload, page) {
        errorCause = null
        if (page == 0) runCatching { c.allRequests(mc.church.id, mc.me.role) }.onSuccess { requests = it }.onFailure { errorCause = it }
        else runCatching { c.threads(mc.church.id) }.onSuccess { threads = it }.onFailure { errorCause = it }
    }
    Column(Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            SegmentedButton(page == 0, { page = 0 }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(tr("Prayer requests", "ஜெப விண்ணப்பங்கள்")) }
            SegmentedButton(page == 1, { page = 1 }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(tr("Messages", "செய்திகள்")) }
        }
        ErrorText(errorCause?.let { friendly(it) })
        if (page == 0) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(filter == null, { filter = null }, { Text(tr("All", "அனைத்தும்")) })
                RequestStatus.entries.forEach { st -> FilterChip(filter == st.code, { filter = st.code }, { Text(statusLabel(st)) }) }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { reload++ }) { Icon(Icons.Filled.Refresh, tr("Refresh", "புதுப்பி")) }
            }
            val list = requests?.filter { filter == null || it.status.code == filter }
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (list == null) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                else if (list.isEmpty()) item { EmptyNote(tr("No prayer requests here.", "இங்கே ஜெப விண்ணப்பங்கள் இல்லை.")) }
                else items(list, key = { it.id }) { r -> RequestCard(r, s, showName = true) { openRequest = r } }
            }
        } else {
            val list = threads
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(tr("Private messages from members", "உறுப்பினர்களின் தனிப்பட்ட செய்திகள்"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { reload++ }) { Icon(Icons.Filled.Refresh, tr("Refresh", "புதுப்பி")) }
                    }
                }
                if (list == null) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                else if (list.isEmpty()) item { EmptyNote(tr("No messages yet.", "இன்னும் செய்திகள் இல்லை.")) }
                else items(list, key = { it.memberUid }) { t ->
                    val unread = t.lastFrom == t.memberUid
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { openThread = t }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                            Text(t.memberName.take(1).uppercase(), fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.memberName, fontWeight = if (unread) FontWeight.Bold else FontWeight.Medium)
                            Text(if (t.lastText == "🔒") "🔒 " + tr("Encrypted message", "மறையாக்கப்பட்ட செய்தி") else t.lastText,
                                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(ago(t.lastAt, s.lang), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    openRequest?.let { r -> RequestOverlay(c, mc, r, s, onBack = { openRequest = null; reload++ }) }
    openThread?.let { t ->
        val scope = rememberCoroutineScope()
        Overlay(t.memberName, tr("Private chat", "தனிப்பட்ட அரட்டை"), onBack = { openThread = null; reload++ }, actions = {
            CallActions { video -> scope.launch { runCatching { startCall(c, mc.church.id, t.memberName, video, threadUid = t.memberUid) }.onFailure { errorCause = it } } }
        }) {
            Column(Modifier.fillMaxSize()) {
                LiveCallFor(c, mc) { it.threadUid == t.memberUid }
                ChatView(c, s, parent = c.threadPath(mc.church.id, t.memberUid), onSend = { msg -> c.sendDirect(mc.church.id, t.memberUid, msg, t.memberName) })
            }
        }
    }
}
