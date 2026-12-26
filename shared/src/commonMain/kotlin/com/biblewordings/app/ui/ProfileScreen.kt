package com.biblewordings.app.ui

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material.icons.filled.Edit
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.CardDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.FlowRow
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.Time

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.PhotoCamera
import com.biblewordings.app.data.AvatarStore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import com.biblewordings.app.data.Backup
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.NoteType
import com.biblewordings.app.data.Settings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(state: AppState, s: Settings, onClose: () -> Unit) {
    val platform = LocalPlatform.current
    var p by remember(s.profile) { mutableStateOf(s.profile) }
    // Shows the profile; the form only while editing (straight away when there's no name yet).
    var editing by rememberSaveable { mutableStateOf(s.profile.name.isBlank()) }
    val notes by state.notes.notes.collectAsState()
    val scope = rememberCoroutineScope()
    var picker by remember { mutableStateOf(false) }
    fun gotPhoto(bytes: ByteArray?) {
        if (bytes == null) return
        scope.launch {
            if (AvatarStore.saveFromImage(bytes)) state.setAvatar("photo:" + Time.nowMillis()) else platform.toast("✗")
        }
    }
    if (picker) AvatarPicker(
        current = s.avatar,
        onGallery = { picker = false; platform.pickImage { gotPhoto(it) } },
        onCamera = { picker = false; platform.takePhoto { gotPhoto(it) } },
        onSymbol = { state.setAvatar(it) },
        onRemove = { picker = false; AvatarStore.delete(); state.setAvatar("") },
        onDismiss = { picker = false },
    )
    var confirmRestore by remember { mutableStateOf<ByteArray?>(null) }
    var pickDaily by remember { mutableStateOf(false) }
    if (pickDaily) {
        val t = Time.parseHm(s.dailyTime)
        TimePickDialog(t?.hour ?: 7, t?.minute ?: 0,
            onPicked = { h, m -> pickDaily = false; state.setDaily(true, Time.hm(h, m)) }, onDismiss = { pickDaily = false })
    }

    fun close() { if (editing) state.saveProfile(p); onClose() }
    val savedMsg = tr("Profile saved", "சுயவிவரம் சேமிக்கப்பட்டது")
    fun saveEdits() { state.saveProfile(p); editing = false; platform.toast(savedMsg) }
    PlatformBackHandler { close() }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(tr("Profile & settings", "சுயவிவரம் & அமைப்புகள்")) },
            navigationIcon = { IconButton(onClick = { close() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = {
                if (editing) TextButton(onClick = { saveEdits() }) { Text(tr("Save", "சேமி"), fontWeight = FontWeight.Bold) }
                else TextButton(onClick = { editing = true }) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(tr("Edit", "திருத்து"))
                }
            },
        )
    }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (editing) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clickable { picker = true }) {
                        AvatarView(s.avatar, p.name, 72.dp)
                        Box(
                            Modifier.align(Alignment.BottomEnd).size(24.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.PhotoCamera, tr("Change picture", "படத்தை மாற்று"), Modifier.size(14.dp), tint = Color.White) }
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(tr("Edit your profile", "உங்கள் சுயவிவரத்தைத் திருத்துங்கள்"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                SectionTitle(tr("About me", "என்னைப் பற்றி"))
                OutlinedTextField(p.name, { p = p.copy(name = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr("Name", "பெயர்")) })
                OutlinedTextField(p.church, { p = p.copy(church = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr("Church / Parish", "சபை / பங்கு")) })
                OutlinedTextField(p.pastor, { p = p.copy(pastor = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr("Pastor / Father", "போதகர் / குருவானவர்")) })
                OutlinedTextField(p.baptismDate, { p = p.copy(baptismDate = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr("Baptism date (optional)", "ஞானஸ்நான தேதி (விருப்பம்)")) })
                OutlinedTextField(p.lifeVerse, { p = p.copy(lifeVerse = it) }, Modifier.fillMaxWidth(),
                    label = { Text(tr("My life verse (optional)", "என் வாழ்க்கை வசனம் (விருப்பம்)")) })
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = { saveEdits() }, enabled = p.name.isNotBlank()) { Text(tr("Save profile", "சுயவிவரத்தைச் சேமி")) }
                    if (s.profile.name.isNotBlank()) OutlinedButton(onClick = { p = s.profile; editing = false }) { Text(tr("Cancel", "ரத்து")) }
                }
            } else {
                ProfileView(s, p, notes.count { it.type == NoteType.SERMON }, notes.count { it.type == NoteType.PRAYER_REQUEST && it.answered },
                    onPhoto = { picker = true }, onEdit = { editing = true })
            }

            HorizontalDivider()
            SectionTitle(tr("Language", "மொழி"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Lang.entries.forEach { l ->
                    FilterChip(s.lang == l, { state.setLang(l) }, { Text(l.label) })
                }
            }
            SettingSwitch(tr("Show both languages (verses & Bible)", "இரு மொழிகளிலும் காட்டு (வசனம் & வேதம்)"), s.showBoth) { state.setShowBoth(it) }
            Text(tr("Second language", "இரண்டாம் மொழி"), style = MaterialTheme.typography.labelLarge)
            Text(tr("Shown with “show both” and on the back of the verse card.", "“இரு மொழிகளிலும்” மற்றும் வசன அட்டையின் பின்புறம் காட்டப்படும்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Lang.entries.filter { it != s.lang }.forEach { l ->
                    FilterChip(s.second == l, { state.setSecondLang(l) }, { Text(l.label) })
                }
            }
            val versions = com.biblewordings.app.data.Translation.forLang(s.lang)
            if (versions.size > 1) {
                Text(tr("Bible version", "வேதாகமப் பதிப்பு"), style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    versions.forEachIndexed { i, t ->
                        SegmentedButton(s.bible == t, { state.setBible(t) }, SegmentedButtonDefaults.itemShape(i, versions.size)) {
                            Text(t.short)
                        }
                    }
                }
            }

            HorizontalDivider()
            SectionTitle("🎧 " + tr("Reading aloud", "சத்தமாக வாசித்தல்"))
            ReadAloudSettings()

            HorizontalDivider()
            SectionTitle(tr("Daily verse notification", "தினசரி வசன அறிவிப்பு"))
            SettingSwitch(tr("Send me today's verse", "இன்றைய வசனத்தை அனுப்பு"), s.dailyEnabled) { state.setDaily(it, s.dailyTime) }
            if (s.dailyEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Time", "நேரம்") + ": " + label12(s.dailyTime), Modifier.weight(1f))
                    TextButton(onClick = { pickDaily = true }) { Text(tr("Change", "மாற்று")) }
                }
            }
            Text(tr("Prayer reminder times are set in the Pray tab.", "ஜெப நினைவூட்டல் நேரங்களை ‘ஜெபம்’ பகுதியில் அமைக்கலாம்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ExactReminderNotice()
            HorizontalDivider()
            SectionTitle(tr("About", "பற்றி"))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(tr("Bible Wordings", "வேத வசனங்கள்"), fontWeight = FontWeight.Bold)
                    Text(tr("Version", "பதிப்பு") + " " + platform.appVersion, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Text(tr("Developed by", "உருவாக்கியவர்") + " " + com.biblewordings.app.AppInfo.DEVELOPER_NAME,
                        fontWeight = FontWeight.Medium)
                    if (com.biblewordings.app.AppInfo.DEVELOPER_EMAIL.isNotBlank()) {
                        TextButton(onClick = { platform.openUrl("mailto:" + com.biblewordings.app.AppInfo.DEVELOPER_EMAIL + "?subject=Bible%20Wordings%20feedback") }) { Text("✉ " + com.biblewordings.app.AppInfo.DEVELOPER_EMAIL) }
                    }
                }
            }
            HorizontalDivider()
            SectionTitle(tr("Privacy", "தனியுரிமை"))
            val canLock = remember { platform.canUseAppLock() }
            SettingSwitch(tr("App lock (fingerprint)", "செயலிப் பூட்டு (கைரேகை)"), s.lockEnabled) { on ->
                if (on && !canLock) {
                    platform.toast(tr0(s, "Set up a fingerprint or screen lock in your phone's Settings first.",
                        "முதலில் ஃபோன் அமைப்புகளில் கைரேகை அல்லது திரைப் பூட்டை அமைக்கவும்."))
                } else state.setLock(on)
            }
            Text(tr("Asks for your fingerprint (or phone PIN/pattern) when the app opens and after a minute away.",
                    "செயலியைத் திறக்கும்போதும், ஒரு நிமிடம் கழித்துத் திரும்பும்போதும் கைரேகை (அல்லது PIN/பேட்டர்ன்) கேட்கும்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            EncryptionSetting()

            HorizontalDivider()
            SectionTitle(tr("Backup & restore", "காப்புப் பிரதி & மீட்டமைப்பு"))
            Text(tr("Saves your profile, settings, sermon notes, prayer requests, highlights, reading plans and streak to one file. Choose Google Drive or Downloads to keep it safe.",
                    "உங்கள் சுயவிவரம், அமைப்புகள், பிரசங்கக் குறிப்புகள், ஜெப விண்ணப்பங்கள், குறியீடுகள், வாசிப்புத் திட்டங்கள் அனைத்தையும் ஒரே கோப்பில் சேமிக்கும். Google Drive அல்லது Downloads-ஐத் தேர்ந்தெடுங்கள்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = {
                    scope.launch {
                        val bytes = Backup.export()
                        platform.saveFile("GodWordings-backup-${Time.today()}.json", "application/json", bytes) { ok -> platform.toast(if (ok) "✓" else "✗") }
                    }
                }) {
                    Text(tr("Back up now", "காப்புப் பிரதி எடு"))
                }
                OutlinedButton(onClick = { platform.openFile { bytes -> if (bytes != null) confirmRestore = bytes } }) {
                    Text(tr("Restore", "மீட்டமை"))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                tr("Bible texts", "வேத பதிப்புகள்") + ":\n" +
                    com.biblewordings.app.data.Translation.entries.joinToString("\n") { "• " + it.credit } + "\n" +
                    tr("Story pictures — Gustave Doré engravings (1866, public domain).", "கதைப் படங்கள் — குஸ்டாவ் டோரே (1866)."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    confirmRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmRestore = null },
            title = { Text(tr("Restore from backup?", "காப்புப் பிரதியிலிருந்து மீட்டமைக்கவா?")) },
            text = { Text(tr("Everything in the app now will be replaced by the backup.", "தற்போதுள்ள அனைத்தும் காப்புப் பிரதியால் மாற்றப்படும்.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRestore = null
                    scope.launch {
                        val ok = runCatching { Backup.restore(uri) }.getOrDefault(false)
                        platform.toast(if (ok) tr0(s, "Restored ✓", "மீட்டமைக்கப்பட்டது ✓") else tr0(s, "Not a Bible Wordings backup", "இது சரியான காப்புப் பிரதி அல்ல"))
                        if (ok) onClose()
                    }
                }) { Text(tr("Restore", "மீட்டமை")) }
            },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text(tr("Cancel", "ரத்து")) } },
        )
    }
}

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onChange)
    }
}


private fun tr0(s: Settings, en: String, ta: String) = com.biblewordings.app.data.pick(s.lang, en, ta)


/** Profile switch for end-to-end encryption of church chats and prayer requests. */
/** Shown when the phone doesn't let reminders ring on the exact minute (Android 12+ setting). */
@Composable
private fun ExactReminderNotice() {
    val platform = LocalPlatform.current
    var allowed by remember { mutableStateOf(platform.exactRemindersAllowed()) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1500); allowed = platform.exactRemindersAllowed() } }
    if (allowed) return
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(14.dp)) {
            Text(tr("Reminders may come a few minutes late", "நினைவூட்டல்கள் சில நிமிடங்கள் தாமதமாகலாம்"), fontWeight = FontWeight.Bold)
            Text(tr("Allow \"Alarms & reminders\" for Bible Wordings so the daily verse and prayer reminders arrive on the exact minute.",
                "தினசரி வசனமும் ஜெப நினைவூட்டல்களும் சரியான நிமிடத்தில் வர, Bible Wordings-க்கு \"அலாரங்கள் & நினைவூட்டல்கள்\" அனுமதியை இயக்கவும்."),
                style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { platform.openExactReminderSettings() }) { Text(tr("Allow", "அனுமதி")) }
        }
    }
}

@Composable
private fun EncryptionSetting() {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var client by remember { mutableStateOf<com.biblewordings.app.community.Community?>(null) }
    LaunchedEffect(Unit) { client = com.biblewordings.app.community.CommunityHub.init() }
    val signedIn by com.biblewordings.app.community.CommunityHub.signedIn.collectAsState()
    val c = client
    var on by remember(c, signedIn) { mutableStateOf(c?.e2eEnabled == true) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val usable = c != null && signedIn && c.e2eSupported
    Spacer(Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(tr("End-to-end encryption", "முழு மறையாக்கம் (End-to-end)"), Modifier.weight(1f))
        Switch(on, { want ->
            val cl = c ?: return@Switch
            busy = true
            scope.launch {
                runCatching { cl.setE2E(want) }.onSuccess { on = want; failed = false }.onFailure { failed = true }
                busy = false
            }
        }, enabled = usable && !busy)
    }
    Text(
        when {
            c == null || !signedIn -> tr("Sign in on the Church tab to use encryption.", "மறையாக்கத்தைப் பயன்படுத்த சபை தாவலில் உள்நுழையவும்.")
            !c.e2eSupported -> tr("Not available on this device yet.", "இந்தச் சாதனத்தில் இன்னும் கிடைக்கவில்லை.")
            else -> tr(
                "Your church chats, prayer requests and pastor messages are locked so only the people in the conversation can read them, not even the server. A message is encrypted when everyone in that conversation has this on. Your key stays on this phone; make a backup to keep it when you change phones.",
                "உங்கள் சபை அரட்டைகள், ஜெப விண்ணப்பங்கள், போதகர் செய்திகள் உரையாடலில் உள்ளவர்கள் மட்டுமே படிக்கும்படி பூட்டப்படும் — சேவையகம் கூட படிக்க முடியாது. உரையாடலில் அனைவரும் இதை இயக்கியிருந்தால் மட்டுமே செய்தி மறையாக்கப்படும். உங்கள் சாவி இந்த ஃபோனில் மட்டுமே இருக்கும்; ஃபோன் மாற்றும்போது காப்புப் பிரதி எடுக்கவும்.",
            )
        },
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (failed) Text(tr("Couldn't connect. Check your internet and try again.", "இணைக்க முடியவில்லை. இணையத்தைச் சரிபார்த்து மீண்டும் முயற்சிக்கவும்."),
        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}


/** The saved profile, shown like a card rather than a form. */
@Composable
private fun ProfileView(s: Settings, p: com.biblewordings.app.data.Profile, sermons: Int, answered: Int, onPhoto: () -> Unit, onEdit: () -> Unit) {
    val progress by com.biblewordings.app.data.ProgressRepository.state.collectAsState()
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Box(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF1B2550), Color(0xFF4B3F7A), Color(0xFFC77D4A))))) {
            Column(Modifier.fillMaxWidth().padding(vertical = 22.dp, horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.clickable(onClick = onPhoto)) {
                    Box(Modifier.border(3.dp, Color(0xFFFFD86B), CircleShape).padding(3.dp)) { AvatarView(s.avatar, p.name, 92.dp) }
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(28.dp).background(Color(0xFFFFD86B), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.PhotoCamera, tr("Change picture", "படத்தை மாற்று"), Modifier.size(16.dp), tint = Color(0xFF3A2A00)) }
                }
                Spacer(Modifier.height(12.dp))
                Text(p.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
                if (p.church.isNotBlank()) Text("⛪ " + p.church, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    HeroStat("🔥 ${progress.streak}", tr("Day streak", "நாள் தொடர்"))
                    HeroStat("${s.favorites.size}", tr("Saved verses", "சேமித்த வசனங்கள்"))
                    HeroStat("$sermons", tr("Sermons", "பிரசங்கங்கள்"))
                    HeroStat("$answered", tr("Answered", "பதில்கள்"))
                }
            }
        }
    }
    if (p.lifeVerse.isNotBlank()) {
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(18.dp)) {
                Text(tr("MY LIFE VERSE", "என் வாழ்க்கை வசனம்"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary, letterSpacing = 1.5.sp)
                Spacer(Modifier.height(6.dp))
                Text("“" + p.lifeVerse.trim().trim('“', '”', '"') + "”", style = MaterialTheme.typography.titleMedium, fontStyle = FontStyle.Italic, lineHeight = 26.sp)
            }
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 6.dp)) {
            ProfileRow("⛪", tr("Church / Parish", "சபை / பங்கு"), p.church)
            ProfileRow("🙏", tr("Pastor / Father", "போதகர் / குருவானவர்"), p.pastor)
            ProfileRow("💧", tr("Baptised", "ஞானஸ்நானம்"), p.baptismDate)
        }
    }
    OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(tr("Edit profile", "சுயவிவரத்தைத் திருத்து"))
    }
}

@Composable
private fun HeroStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color(0xFFFFE6A8), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
        Text(label, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ProfileRow(icon: String, label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(38.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) { Text(icon, fontSize = 18.sp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value.ifBlank { tr("Not added", "சேர்க்கவில்லை") }, style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (value.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                color = if (value.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        }
    }
}
