package com.biblewordings.app.ui

import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.PhotoCamera
import com.biblewordings.app.data.AvatarStore
import androidx.biometric.BiometricManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import com.biblewordings.app.data.Backup
import kotlinx.coroutines.launch
import android.app.TimePickerDialog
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.NoteType
import com.biblewordings.app.data.Settings
import com.biblewordings.app.notify.Scheduler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(state: AppState, s: Settings, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var p by remember(s.profile) { mutableStateOf(s.profile) }
    val notes by state.notes.notes.collectAsState()
    val scope = rememberCoroutineScope()
    var picker by remember { mutableStateOf(false) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            if (AvatarStore.saveFromUri(ctx, uri)) state.setAvatar("photo:" + System.currentTimeMillis())
            else Toast.makeText(ctx, "✗", Toast.LENGTH_SHORT).show()
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        if (bmp != null) scope.launch { AvatarStore.save(ctx, bmp); state.setAvatar("photo:" + System.currentTimeMillis()) }
    }
    if (picker) AvatarPicker(
        current = s.avatar,
        onGallery = { picker = false; gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onCamera = {
            picker = false
            try { camera.launch(null) } catch (_: android.content.ActivityNotFoundException) {
                Toast.makeText(ctx, "No camera app", Toast.LENGTH_SHORT).show()
            }
        },
        onSymbol = { state.setAvatar(it) },
        onRemove = { picker = false; AvatarStore.delete(ctx); state.setAvatar("") },
        onDismiss = { picker = false },
    )
    var confirmRestore by remember { mutableStateOf<android.net.Uri?>(null) }
    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching {
                ctx.contentResolver.openOutputStream(uri)?.let { Backup.export(ctx, it) } != null
            }.getOrDefault(false)
            Toast.makeText(ctx, if (ok) "✓" else "✗", Toast.LENGTH_SHORT).show()
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmRestore = uri
    }

    fun close() { state.saveProfile(p); onClose() }
    androidx.activity.compose.BackHandler { close() }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text(tr("Profile & settings", "சுயவிவரம் & அமைப்புகள்")) },
            navigationIcon = { IconButton(onClick = { close() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
            actions = { TextButton(onClick = { close() }) { Text(tr("Save", "சேமி")) } },
        )
    }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Avatar + stats
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clickable { picker = true }) {
                    AvatarView(s.avatar, p.name, 72.dp)
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(24.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Filled.PhotoCamera, tr("Change picture", "படத்தை மாற்று"), Modifier.size(14.dp), tint = Color.White) }
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(p.name.ifBlank { tr("Your name", "உங்கள் பெயர்") }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (p.church.isNotBlank()) Text(p.church, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat(s.favorites.size.toString(), tr("Saved verses", "சேமித்த வசனங்கள்"))
                    Stat(notes.count { it.type == NoteType.SERMON }.toString(), tr("Sermons", "பிரசங்கங்கள்"))
                    Stat(notes.count { it.type == NoteType.PRAYER_REQUEST && it.answered }.toString(), tr("Answered", "பதில்கள்"))
                }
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

            HorizontalDivider()
            SectionTitle(tr("Language", "மொழி"))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(s.lang == Lang.EN, { state.setLang(Lang.EN) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("English") }
                SegmentedButton(s.lang == Lang.TA, { state.setLang(Lang.TA) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("தமிழ்") }
            }
            SettingSwitch(tr("Show both languages (verses & Bible)", "இரு மொழிகளிலும் காட்டு (வசனம் & வேதம்)"), s.showBoth) { state.setShowBoth(it) }
            Text(tr("Tamil Bible version", "தமிழ் வேதாகமப் பதிப்பு"), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(com.biblewordings.app.data.Translation.TA_UV, com.biblewordings.app.data.Translation.TA_IRV).forEachIndexed { i, t ->
                    SegmentedButton(s.tamilBible == t, { state.setTamilBible(t) }, SegmentedButtonDefaults.itemShape(i, 2)) {
                        Text(if (i == 0) "Union (UV)" else "IRV")
                    }
                }
            }

            HorizontalDivider()
            SectionTitle(tr("Daily verse notification", "தினசரி வசன அறிவிப்பு"))
            SettingSwitch(tr("Send me today's verse", "இன்றைய வசனத்தை அனுப்பு"), s.dailyEnabled) { state.setDaily(it, s.dailyTime) }
            if (s.dailyEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Time", "நேரம்") + ": " + label12(s.dailyTime), Modifier.weight(1f))
                    TextButton(onClick = {
                        val t = Scheduler.parse(s.dailyTime)
                        TimePickerDialog(ctx, { _, h, m -> state.setDaily(true, Scheduler.format(h, m)) },
                            t?.hour ?: 7, t?.minute ?: 0, false).show()
                    }) { Text(tr("Change", "மாற்று")) }
                }
            }
            Text(tr("Prayer reminder times are set in the Pray tab.", "ஜெப நினைவூட்டல் நேரங்களை ‘ஜெபம்’ பகுதியில் அமைக்கலாம்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider()
            SectionTitle(tr("About", "பற்றி"))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(tr("Bible Wordings", "வேத வசனங்கள்"), fontWeight = FontWeight.Bold)
                    Text(tr("Version", "பதிப்பு") + " " + appVersion(ctx), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Text(tr("Developed by", "உருவாக்கியவர்") + " " + com.biblewordings.app.AppInfo.DEVELOPER_NAME,
                        fontWeight = FontWeight.Medium)
                    if (com.biblewordings.app.AppInfo.DEVELOPER_EMAIL.isNotBlank()) {
                        TextButton(onClick = {
                            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO,
                                android.net.Uri.parse("mailto:" + com.biblewordings.app.AppInfo.DEVELOPER_EMAIL))
                                .putExtra(android.content.Intent.EXTRA_SUBJECT, "Bible Wordings feedback"))
                        }) { Text("✉ " + com.biblewordings.app.AppInfo.DEVELOPER_EMAIL) }
                    }
                }
            }
            HorizontalDivider()
            SectionTitle(tr("Privacy", "தனியுரிமை"))
            val canLock = remember {
                BiometricManager.from(ctx).canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                ) == BiometricManager.BIOMETRIC_SUCCESS
            }
            SettingSwitch(tr("App lock (fingerprint)", "செயலிப் பூட்டு (கைரேகை)"), s.lockEnabled) { on ->
                if (on && !canLock) {
                    Toast.makeText(ctx, tr0(s, "Set up a fingerprint or screen lock in your phone's Settings first.",
                        "முதலில் ஃபோன் அமைப்புகளில் கைரேகை அல்லது திரைப் பூட்டை அமைக்கவும்."), Toast.LENGTH_LONG).show()
                } else state.setLock(on)
            }
            Text(tr("Asks for your fingerprint (or phone PIN/pattern) when the app opens and after a minute away.",
                    "செயலியைத் திறக்கும்போதும், ஒரு நிமிடம் கழித்துத் திரும்பும்போதும் கைரேகை (அல்லது PIN/பேட்டர்ன்) கேட்கும்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            HorizontalDivider()
            SectionTitle(tr("Backup & restore", "காப்புப் பிரதி & மீட்டமைப்பு"))
            Text(tr("Saves your profile, settings, sermon notes, prayer requests, highlights, reading plans and streak to one file. Choose Google Drive or Downloads to keep it safe.",
                    "உங்கள் சுயவிவரம், அமைப்புகள், பிரசங்கக் குறிப்புகள், ஜெப விண்ணப்பங்கள், குறியீடுகள், வாசிப்புத் திட்டங்கள் அனைத்தையும் ஒரே கோப்பில் சேமிக்கும். Google Drive அல்லது Downloads-ஐத் தேர்ந்தெடுங்கள்."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { backupLauncher.launch("GodWordings-backup-${java.time.LocalDate.now()}.json") }) {
                    Text(tr("Back up now", "காப்புப் பிரதி எடு"))
                }
                OutlinedButton(onClick = { restoreLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) {
                    Text(tr("Restore", "மீட்டமை"))
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                tr("Scripture: English — King James Version (public domain). Tamil — Union Version (© Bible Society of India) and Indian Revised Version (CC BY-SA 4.0, freebiblesindia.in). Story pictures — Gustave Doré engravings (1866, public domain).",
                   "வேதம்: ஆங்கிலம் — கிங் ஜேம்ஸ் பதிப்பு. தமிழ் — யூனியன் பதிப்பு (© இந்திய வேதாகமச் சங்கம்), இந்திய திருத்திய பதிப்பு (CC BY-SA 4.0, freebiblesindia.in). கதைப் படங்கள் — குஸ்டாவ் டோரே (1866)."),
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
                        val ok = runCatching { ctx.contentResolver.openInputStream(uri)?.let { Backup.restore(ctx, it) } ?: false }.getOrDefault(false)
                        Toast.makeText(ctx, if (ok) tr0(s, "Restored ✓", "மீட்டமைக்கப்பட்டது ✓") else tr0(s, "Not a Bible Wordings backup", "இது சரியான காப்புப் பிரதி அல்ல"), Toast.LENGTH_LONG).show()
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

private fun appVersion(ctx: android.content.Context): String = runCatching {
    ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
}.getOrDefault("")

private fun tr0(s: Settings, en: String, ta: String) = if (s.lang == com.biblewordings.app.data.Lang.TA) ta else en
