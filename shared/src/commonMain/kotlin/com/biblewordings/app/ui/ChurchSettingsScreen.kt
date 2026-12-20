package com.biblewordings.app.ui

import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.OndemandVideo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.biblewordings.app.community.ChurchInfo
import com.biblewordings.app.community.Community
import com.biblewordings.app.community.CommunityHub
import com.biblewordings.app.community.MyChurch
import com.biblewordings.app.community.SharedChannel
import com.biblewordings.app.data.ChurchService
import com.biblewordings.app.data.Settings
import com.biblewordings.app.data.fmt
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Time
import com.biblewordings.app.video.VideoRepository
import kotlinx.coroutines.launch
import kotlinx.datetime.todayIn
import kotlinx.datetime.plus
import kotlinx.datetime.daysUntil

/**
 * Church settings (pastor): details, service times and YouTube channels.
 * Saved on the church, and every member's app picks them up automatically.
 */
@Composable
internal fun ChurchSettingsOverlay(c: Community, mc: MyChurch, s: Settings, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ch = mc.church
    var name by remember { mutableStateOf(ch.name) }
    var city by remember { mutableStateOf(ch.city) }
    var info by remember { mutableStateOf(ch.info) }
    var editing by remember { mutableStateOf<ChurchService?>(null) }
    var channelInput by remember { mutableStateOf("") }
    var lookingUp by remember { mutableStateOf(false) }
    var channelError by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var errorCause by remember { mutableStateOf<Throwable?>(null) }
    var dirty by remember { mutableStateOf(false) }
    var pickingVerse by remember { mutableStateOf<String?>(null) }
    var uploading by remember { mutableStateOf(false) }
    var removeBg by remember { mutableStateOf(true) }
    var photoNote by remember { mutableStateOf<String?>(null) }
    var previewing by remember { mutableStateOf(false) }
    val cutOutFailed = tr("This phone couldn't remove the background yet (the tool may still be downloading). Try again in a few minutes, or untick \"Remove the background\" and use a photo that already has a plain or see-through background.",
        "இந்தப் போனால் இன்னும் பின்னணியை நீக்க முடியவில்லை (கருவி பதிவிறக்கமாகிக் கொண்டிருக்கலாம்). சில நிமிடங்களில் மீண்டும் முயலவும், அல்லது \"பின்னணியை நீக்கு\" என்பதை நீக்கி, ஏற்கனவே வெற்று பின்னணி உள்ள படத்தைப் பயன்படுத்தவும்.")
    if (previewing) CardPreviewDialog(ch.copy(info = info), s) { previewing = false }
    val platform = LocalPlatform.current
    fun change(i: ChurchInfo) { info = i; dirty = true }

    pickingVerse?.let { date ->
        VersePicker(s, { v ->
            change(info.copy(verses = info.verses.filterNot { it.date == date } + com.biblewordings.app.community.DayVerse(date, v.ref, v.text)))
            pickingVerse = null
        }, { pickingVerse = null })
    }

    editing?.let { e ->
        Overlay(tr("Service time", "ஆராதனை நேரம்"), ch.name, onBack = { editing = null }) {
            ServiceEditor(e, s, onSave = { sv ->
                change(info.copy(services = info.services.filterNot { it.id == sv.id } + sv)); editing = null
            }, onCancel = { editing = null })
        }
        return
    }

    Overlay(tr("Church settings", "திருச்சபை அமைப்புகள்"), ch.name, onBack = onClose, actions = {
        TextButton(enabled = name.isNotBlank() && !saving && (info.verseTime.isBlank() || validTime(info.verseTime)), onClick = {
            saving = true; errorCause = null
            scope.launch {
                runCatching { c.updateChurchSettings(ch.id, name, city, info) }
                    .onSuccess { dirty = false; runCatching { CommunityHub.refresh() }; onClose() }
                    .onFailure { errorCause = it }
                saving = false
            }
        }) { Text(if (saving) tr("Saving…", "சேமிக்கிறது…") else tr("Save", "சேமி"), fontWeight = FontWeight.Bold) }
    }) {
        LazyColumn(Modifier.fillMaxSize().keyboardPadding(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 48.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Text(tr("Everything here goes to all members automatically: service times with reminders, your YouTube channels in Sermons, and the church's contact details. Changes reach them the next time they open the app.",
                        "இங்குள்ள அனைத்தும் எல்லா உறுப்பினர்களுக்கும் தானாகச் சேரும்: நினைவூட்டலுடன் ஆராதனை நேரங்கள், பிரசங்கங்களில் உங்கள் YouTube சேனல்கள், திருச்சபை தொடர்பு விவரங்கள். அடுத்த முறை செயலியைத் திறக்கும்போது மாற்றங்கள் அவர்களுக்குச் சேரும்."),
                        Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
            item { ErrorText(errorCause?.let { friendly(it) }) }

            // ---- logo and pictures for verse cards
            item { SectionTitle(tr("Logo & pictures", "சின்னம் & படங்கள்")) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val logo = if (info.logoAt > 0) com.biblewordings.app.community.rememberChurchImage(ch.id, com.biblewordings.app.community.ChurchMedia.LOGO, info.logoAt) else null
                    Box(Modifier.size(112.dp, 72.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFFFF8EC)).padding(6.dp),
                        contentAlignment = Alignment.Center) {
                        if (logo != null) androidx.compose.foundation.Image(logo, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                        else Text(ch.name.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium)
                    }
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        OutlinedButton(enabled = !uploading, onClick = {
                            platform.pickImage { bytes ->
                                if (bytes != null) { uploading = true; scope.launch {
                                    runCatching { com.biblewordings.app.community.ChurchMedia.uploadLogo(c, ch.id, bytes) }
                                        .onSuccess { v -> if (v != null) change(info.copy(logoAt = v)) }.onFailure { errorCause = it }
                                    uploading = false
                                } }
                            }
                        }) { Text(if (info.logoAt > 0) tr("Change logo", "சின்னத்தை மாற்று") else tr("Add logo", "சின்னம் சேர்")) }
                        if (info.logoAt > 0) TextButton(onClick = { change(info.copy(logoAt = 0)); scope.launch { c.deleteMedia(ch.id, com.biblewordings.app.community.ChurchMedia.LOGO) } }) {
                            Text(tr("Remove", "நீக்கு"))
                        }
                    }
                }
            }
            item {
                Text(tr("Background pictures for verse cards. When members share a verse, they can use these with the church logo and name.",
                    "வசன அட்டைகளுக்கான பின்னணிப் படங்கள். உறுப்பினர்கள் வசனம் பகிரும்போது இவற்றையும் சபை சின்னம், பெயரையும் பயன்படுத்தலாம்."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (id in info.backgrounds) {
                        val img = com.biblewordings.app.community.rememberChurchImage(ch.id, id)
                        Box(Modifier.size(72.dp, 90.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            if (img != null) androidx.compose.foundation.Image(img, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                            IconButton(onClick = {
                                change(info.copy(backgrounds = info.backgrounds - id)); scope.launch { c.deleteMedia(ch.id, id) }
                            }, modifier = Modifier.align(Alignment.TopEnd).size(28.dp).padding(2.dp)
                                .background(Color.Black.copy(alpha = 0.55f), androidx.compose.foundation.shape.CircleShape)) {
                                Icon(Icons.Filled.Close, tr("Remove", "நீக்கு"), tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    if (info.backgrounds.size < 10) Box(
                        Modifier.size(72.dp, 90.dp).clip(RoundedCornerShape(10.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                            .clickable(enabled = !uploading) {
                                platform.pickImage { bytes ->
                                    if (bytes != null) { uploading = true; scope.launch {
                                        runCatching { com.biblewordings.app.community.ChurchMedia.uploadBackground(c, ch.id, bytes) }
                                            .onSuccess { id -> if (id != null) change(info.copy(backgrounds = info.backgrounds + id)) }.onFailure { errorCause = it }
                                        uploading = false
                                    } }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) { if (uploading) CircularProgressIndicator(Modifier.size(24.dp)) else Icon(Icons.Filled.Add, tr("Add picture", "படம் சேர்")) }
                }
            }

            // ---- details
            item { SectionTitle(tr("Church details", "திருச்சபை விவரங்கள்")) }
            item { Field(name, tr("Church name", "திருச்சபையின் பெயர்")) { name = it; dirty = true } }
            item { Field(city, tr("City / area", "நகரம் / பகுதி")) { city = it; dirty = true } }
            item { Field(info.address, tr("Address", "முகவரி"), single = false) { change(info.copy(address = it)) } }
            item { Field(info.mapUrl, tr("Google Maps link (optional)", "Google Maps இணைப்பு (விருப்பம்)"), KeyboardType.Uri) { change(info.copy(mapUrl = it)) } }
            item { Field(info.phone, tr("Phone", "தொலைபேசி"), KeyboardType.Phone) { change(info.copy(phone = it)) } }
            item { Field(info.email, tr("Email", "மின்னஞ்சல்"), KeyboardType.Email) { change(info.copy(email = it)) } }
            item { Field(info.website, tr("Website", "இணையதளம்"), KeyboardType.Uri) { change(info.copy(website = it)) } }
            item { Field(info.about, tr("About the church (optional)", "திருச்சபையைப் பற்றி (விருப்பம்)"), single = false) { change(info.copy(about = it)) } }

            // ---- service times
            item {
                Spacer(Modifier.height(8.dp))
                SectionTitle(tr("Service times", "ஆராதனை நேரங்கள்"))
                Text(tr("Members get these in their Church timings with a reminder. They can change the reminder for themselves.",
                    "உறுப்பினர்களின் ஆலய நேரங்களில் நினைவூட்டலுடன் இவை சேரும். நினைவூட்டலை அவர்கள் தங்களுக்கென மாற்றலாம்."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(info.services, key = { "sv" + it.id }) { sv ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("⛪ " + sv.title, fontWeight = FontWeight.Bold)
                            Text(whenLabel(sv, s.lang), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { editing = sv }) { Icon(Icons.Filled.Edit, tr("Edit", "திருத்து")) }
                        IconButton(onClick = { change(info.copy(services = info.services.filterNot { it.id == sv.id })) }) { Icon(Icons.Filled.Delete, tr("Delete", "நீக்கு")) }
                    }
                }
            }
            item {
                val sunday = tr("Sunday worship", "ஞாயிறு ஆராதனை")
                OutlinedButton(onClick = {
                    editing = ChurchService(id = Time.nowMillis(), title = sunday, days = setOf(7),
                        church = name, address = info.address, mapUrl = info.mapUrl)
                }) { Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp)); Text(tr("Add service time", "ஆராதனை நேரம் சேர்")) }
            }

            // ---- verse of the day from the pastor
            item {
                Spacer(Modifier.height(8.dp))
                SectionTitle(tr("Verse of the day", "இன்றைய வசனம்"))
                Text(tr("Pick verses for the coming days. Every member gets the day's verse as a notification at this time, even without internet.",
                    "வரும் நாட்களுக்கான வசனங்களைத் தேர்ந்தெடுங்கள். ஒவ்வொரு உறுப்பினருக்கும் அந்த நாளின் வசனம் இந்த நேரத்தில் அறிவிப்பாக வரும், இணையம் இல்லாவிட்டாலும்."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (t in listOf("05:30", "06:00", "07:00", "08:00", "20:00")) {
                        FilterChip(selected = info.verseTime == t, onClick = { change(info.copy(verseTime = t)) }, label = { Text(com.biblewordings.app.platform.Time.label12(t)) })
                    }
                }
                OutlinedTextField(info.verseTime, { v -> change(info.copy(verseTime = v.filter { it.isDigit() || it == ':' }.take(5))) },
                    Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text(tr("Time (24-hour, e.g. 06:30)", "நேரம் (24 மணி, உ.தா. 06:30)")) },
                    isError = info.verseTime.isNotBlank() && !validTime(info.verseTime),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            val today = kotlinx.datetime.Clock.System.todayIn(kotlinx.datetime.TimeZone.currentSystemDefault())
            val upcoming = info.verses.filter { it.date >= today.toString() }.sortedBy { it.date }
            items(upcoming, key = { "dv" + it.date }) { dv ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(dayLabel(dv.date, today), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(dv.ref, fontWeight = FontWeight.Bold)
                            Text(dv.text, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { change(info.copy(verses = info.verses.filterNot { it.date == dv.date })) }) { Icon(Icons.Filled.Delete, tr("Remove", "நீக்கு")) }
                    }
                }
            }
            item {
                val nextFree = generateSequence(today) { it.plus(1, kotlinx.datetime.DateTimeUnit.DAY) }
                    .first { d -> info.verses.none { it.date == d.toString() } }
                OutlinedButton(onClick = { pickingVerse = nextFree.toString() }) {
                    Icon(Icons.Filled.Add, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp))
                    Text(tr("Add verse for ", "இந்த நாளுக்கு வசனம் சேர்: ") + dayLabel(nextFree.toString(), today))
                }
            }

            // ---- pastor's photo and verse-card design
            item {
                Spacer(Modifier.height(8.dp))
                SectionTitle(tr("Verse card design", "வசன அட்டை வடிவமைப்பு"))
                Text(tr("Add the pastor's photo and choose how the church's verse cards look. Members' shared verses use this design.",
                    "போதகரின் படத்தைச் சேர்த்து, சபையின் வசன அட்டைகள் எப்படி இருக்க வேண்டும் என்று தேர்ந்தெடுங்கள். உறுப்பினர்கள் பகிரும் வசனங்கள் இந்த வடிவில் இருக்கும்."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val photo = if (info.pastorAt > 0) com.biblewordings.app.community.rememberChurchImage(ch.id, com.biblewordings.app.community.ChurchMedia.PASTOR, info.pastorAt) else null
                    Box(Modifier.size(84.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                        if (photo != null) androidx.compose.foundation.Image(photo, null, Modifier.fillMaxSize().padding(4.dp), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
                        else Text("👤", style = MaterialTheme.typography.headlineMedium)
                    }
                    Spacer(Modifier.size(14.dp))
                    Column(Modifier.weight(1f)) {
                        OutlinedButton(enabled = !uploading, onClick = {
                            platform.pickImage { bytes ->
                                if (bytes != null) { uploading = true; photoNote = null; scope.launch {
                                    runCatching { com.biblewordings.app.community.ChurchMedia.uploadPastor(c, ch.id, bytes, removeBg) }
                                        .onSuccess { v -> change(info.copy(pastorAt = v, card = info.card.copy(frame = if (removeBg) "cutout" else "circle"))) }
                                        .onFailure { e ->
                                            if (e is com.biblewordings.app.community.ChurchMedia.CutOutFailed)
                                                photoNote = cutOutFailed + (e.cause?.message?.let { "\n($it)" } ?: "")
                                            else errorCause = e
                                        }
                                    uploading = false
                                } }
                            }
                        }) { Text(if (info.pastorAt > 0) tr("Change pastor's photo", "போதகர் படத்தை மாற்று") else tr("Add pastor's photo", "போதகர் படம் சேர்")) }
                        if (uploading && removeBg) Text(tr("Removing the background… The first time, the phone downloads the tool, which can take a minute.",
                            "பின்னணி நீக்கப்படுகிறது… முதல் முறை போன் கருவியைப் பதிவிறக்கும்; ஒரு நிமிடம் ஆகலாம்."), style = MaterialTheme.typography.bodySmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(removeBg, { removeBg = it })
                            Text(tr("Remove the background", "பின்னணியை நீக்கு"), style = MaterialTheme.typography.bodySmall)
                        }
                        if (info.pastorAt > 0) TextButton(onClick = { change(info.copy(pastorAt = 0)); scope.launch { c.deleteMedia(ch.id, com.biblewordings.app.community.ChurchMedia.PASTOR) } }) {
                            Text(tr("Remove", "நீக்கு"))
                        }
                    }
                }
                photoNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            item {
                @OptIn(ExperimentalLayoutApi::class)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(tr("Logo", "சின்னம்"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(info.card.logo == "top", { change(info.copy(card = info.card.copy(logo = "top"))) }, label = { Text(tr("Top", "மேலே")) })
                        FilterChip(info.card.logo == "bottom", { change(info.copy(card = info.card.copy(logo = "bottom"))) }, label = { Text(tr("Bottom corner", "கீழ் மூலை")) })
                    }
                    Text(tr("Pastor's photo", "போதகரின் படம்"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(info.card.photo == "left", { change(info.copy(card = info.card.copy(photo = "left"))) }, label = { Text(tr("Bottom left", "கீழ் இடது")) })
                        FilterChip(info.card.photo == "right", { change(info.copy(card = info.card.copy(photo = "right"))) }, label = { Text(tr("Bottom right", "கீழ் வலது")) })
                        FilterChip(info.card.photo == "none", { change(info.copy(card = info.card.copy(photo = "none"))) }, label = { Text(tr("Don't show", "காட்ட வேண்டாம்")) })
                    }
                    Text(tr("Photo style", "படத்தின் வடிவம்"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(info.card.frame == "circle", { change(info.copy(card = info.card.copy(frame = "circle"))) }, label = { Text(tr("Circle", "வட்டம்")) })
                        FilterChip(info.card.frame == "fade", { change(info.copy(card = info.card.copy(frame = "fade"))) }, label = { Text(tr("Soft fade", "மென்மையான ஓரம்")) })
                        FilterChip(info.card.frame == "cutout", { change(info.copy(card = info.card.copy(frame = "cutout"))) }, label = { Text(tr("Cut-out", "பின்னணி இல்லாமல்")) })
                    }
                    Text(tr("Text colour", "எழுத்து நிறம்"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(info.card.ink == "gold", { change(info.copy(card = info.card.copy(ink = "gold"))) }, label = { Text(tr("Gold", "பொன்")) })
                        FilterChip(info.card.ink == "white", { change(info.copy(card = info.card.copy(ink = "white"))) }, label = { Text(tr("White", "வெள்ளை")) })
                        FilterChip(info.card.ink == "auto", { change(info.copy(card = info.card.copy(ink = "auto"))) }, label = { Text(tr("Auto", "தானியங்கி")) })
                        FilterChip(info.card.bold, { change(info.copy(card = info.card.copy(bold = !info.card.bold))) }, label = { Text(tr("Bold", "தடித்த")) })
                    }
                    Text(tr("Lettering", "எழுத்து வடிவம்"), style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(info.card.lettering == "script", { change(info.copy(card = info.card.copy(lettering = "script"))) }, label = { Text(tr("Handwritten", "கையெழுத்து")) })
                        FilterChip(info.card.lettering == "elegant", { change(info.copy(card = info.card.copy(lettering = "elegant"))) }, label = { Text(tr("Elegant", "நேர்த்தியான")) })
                        FilterChip(info.card.lettering == "classic", { change(info.copy(card = info.card.copy(lettering = "classic"))) }, label = { Text(tr("Classic", "வழக்கமான")) })
                    }
                    OutlinedButton(onClick = { previewing = true }) { Text(tr("Preview a card", "அட்டையை முன்னோட்டமிடு")) }
                }
            }

            // ---- church reading plan
            item {
                Spacer(Modifier.height(8.dp))
                SectionTitle(tr("Church reading plan", "சபை வாசிப்புத் திட்டம்"))
                Text(tr("Read the Bible together: members see the day's chapters in the Together tab and tick them off.",
                    "சேர்ந்து வேதம் வாசியுங்கள்: உறுப்பினர்கள் ‘ஒன்றாக’ பகுதியில் அன்றைய அதிகாரங்களைப் பார்த்து குறிக்கலாம்."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                val today = kotlinx.datetime.Clock.System.todayIn(kotlinx.datetime.TimeZone.currentSystemDefault())
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(info.planId.isBlank(), { change(info.copy(planId = "", planStart = "")) }, label = { Text(tr("No plan", "திட்டம் இல்லை")) })
                    for (p in com.biblewordings.app.community.ReadingPlans.all) {
                        FilterChip(info.planId == p.id, {
                            change(info.copy(planId = p.id, planStart = if (info.planId == p.id && info.planStart.isNotBlank()) info.planStart else today.toString()))
                        }, label = { Text(if (s.lang == com.biblewordings.app.data.Lang.TA) p.ta else p.en) })
                    }
                }
                if (info.planId.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Starts ", "தொடக்கம்: ") + dayLabel(info.planStart, today), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { change(info.copy(planStart = today.toString())) }) { Text(tr("Restart today", "இன்று மீண்டும் தொடங்கு")) }
                }
            }

            // ---- YouTube channels
            item {
                Spacer(Modifier.height(8.dp))
                SectionTitle(tr("YouTube channels", "YouTube சேனல்கள்"))
                Text(tr("Your church's sermons and live streams. Members see the new videos under Sermons.",
                    "உங்கள் திருச்சபையின் பிரசங்கங்களும் நேரலைகளும். புதிய வீடியோக்கள் உறுப்பினர்களுக்குப் பிரசங்கங்கள் பகுதியில் தெரியும்."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(info.channels, key = { "ch" + it.key }) { yc ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.OndemandVideo, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.size(10.dp))
                        Text(yc.title.ifBlank { yc.url }, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { change(info.copy(channels = info.channels.filterNot { it.key == yc.key })) }) { Icon(Icons.Filled.Delete, tr("Remove", "நீக்கு")) }
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(channelInput, { channelInput = it; channelError = false }, Modifier.weight(1f), singleLine = true,
                        label = { Text(tr("Channel link or @handle", "சேனல் இணைப்பு அல்லது @பெயர்")) },
                        isError = channelError,
                        supportingText = if (channelError) {{ Text(tr("Couldn't find that channel. Check the link and your internet.", "அந்தச் சேனல் கிடைக்கவில்லை. இணைப்பையும் இணையத்தையும் சரிபார்க்கவும்.")) }} else null)
                    Spacer(Modifier.size(8.dp))
                    FilledTonalButton(enabled = channelInput.isNotBlank() && !lookingUp, onClick = {
                        lookingUp = true
                        scope.launch {
                            VideoRepository.lookUpChannel(channelInput)
                                .onSuccess { y ->
                                    if (info.channels.none { it.key == y.key }) change(info.copy(channels = info.channels + SharedChannel(y.key, y.title, y.url)))
                                    channelInput = ""
                                }
                                .onFailure { channelError = true }
                            lookingUp = false
                        }
                    }) { Text(if (lookingUp) "…" else tr("Add", "சேர்")) }
                }
            }
        }
    }
}

@Composable
private fun Field(value: String, label: String, type: KeyboardType = KeyboardType.Text, single: Boolean = true, onChange: (String) -> Unit) {
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = single,
        minLines = if (single) 1 else 2, keyboardOptions = KeyboardOptions(keyboardType = type))
}

/** The church's details for members, at the top of the News page. */
@Composable
internal fun ChurchInfoCard(mc: MyChurch, s: Settings) {
    val info = mc.church.info
    if (!info.hasContact && info.services.isEmpty()) return
    val platform = LocalPlatform.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(mc.church.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (info.about.isNotBlank()) Text(info.about, style = MaterialTheme.typography.bodyMedium)
            if (info.address.isNotBlank()) Text("📍 " + info.address, style = MaterialTheme.typography.bodySmall)
            val next = info.services.mapNotNull { sv -> sv.nextAt()?.let { sv to it } }.minByOrNull { it.second }?.first
            if (next != null) Text("⛪ " + next.title + " · " + whenLabel(next, s.lang), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (info.address.isNotBlank() || info.mapUrl.isNotBlank()) TextButton(onClick = {
                    platform.openUrl(ChurchService(0, church = mc.church.name, address = info.address, mapUrl = info.mapUrl,
                        lat = ChurchService.coordsFromLink(info.mapUrl)?.first, lng = ChurchService.coordsFromLink(info.mapUrl)?.second).directionsUrl())
                }) { Icon(Icons.Filled.Directions, null, Modifier.size(18.dp)); Text(" " + tr("Directions", "வழி")) }
                if (info.phone.isNotBlank()) TextButton(onClick = { platform.openUrl("tel:" + info.phone.filter { it.isDigit() || it == '+' }) }) {
                    Icon(Icons.Filled.Call, null, Modifier.size(18.dp)); Text(" " + tr("Call", "அழை"))
                }
                if (info.email.isNotBlank()) TextButton(onClick = { platform.openUrl("mailto:" + info.email.trim()) }) {
                    Icon(Icons.Filled.Email, null, Modifier.size(18.dp)); Text(" " + tr("Email", "மின்னஞ்சல்"))
                }
                if (info.website.isNotBlank()) TextButton(onClick = {
                    val w = info.website.trim(); platform.openUrl(if (w.startsWith("http")) w else "https://$w")
                }) { Icon(Icons.Filled.Language, null, Modifier.size(18.dp)); Text(" " + tr("Website", "இணையதளம்")) }
            }
            if (info.services.isNotEmpty() || info.channels.isNotEmpty()) Text(
                fmt(tr("Added to your app: {0} service times, {1} YouTube channels.", "உங்கள் செயலியில் சேர்க்கப்பட்டது: {0} ஆராதனை நேரங்கள், {1} YouTube சேனல்கள்."),
                    info.services.size, info.channels.size),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun validTime(t: String): Boolean = Regex("""^([01]\d|2[0-3]):[0-5]\d$""").matches(t)

@Composable
private fun dayLabel(date: String, today: kotlinx.datetime.LocalDate): String {
    val d = runCatching { kotlinx.datetime.LocalDate.parse(date) }.getOrNull() ?: return date
    val diff = today.daysUntil(d)
    return when (diff) {
        0 -> tr("Today", "இன்று")
        1 -> tr("Tomorrow", "நாளை")
        else -> d.dayOfWeek.name.take(3).lowercase().replaceFirstChar { it.uppercase() } + " " + d.dayOfMonth + " " +
            d.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }
    }
}

/** The church's logo in a circle, or a people icon when it has none. */
@Composable
internal fun ChurchLogo(church: com.biblewordings.app.community.Church, size: androidx.compose.ui.unit.Dp) {
    val logo = if (church.info.logoAt > 0) com.biblewordings.app.community.rememberChurchImage(church.id, com.biblewordings.app.community.ChurchMedia.LOGO, church.info.logoAt) else null
    if (logo != null) {
        val aspect = (logo.width.toFloat() / logo.height).coerceIn(0.5f, 3.5f)
        Box(Modifier.height(size).width(size * aspect).clip(RoundedCornerShape(6.dp)).background(Color(0xFFFFF8EC)).padding(2.dp)) {
            androidx.compose.foundation.Image(logo, church.name, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Fit)
        }
    }
    else Icon(Icons.Filled.Groups, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(size))
}

/** Shows a sample verse card with the church's current (unsaved) design. */
@Composable
private fun CardPreviewDialog(church: com.biblewordings.app.community.Church, s: Settings, onDismiss: () -> Unit) {
    val tm = androidx.compose.ui.text.rememberTextMeasurer()
    val fonts = rememberCardFonts()
    var card by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(church) {
        val m = com.biblewordings.app.community.ChurchMedia
        val bg = church.info.backgrounds.firstOrNull()?.let { m.image(church.id, it) }
        val logo = if (church.info.logoAt > 0) m.image(church.id, m.LOGO, church.info.logoAt) else null
        val pastor = if (church.info.pastorAt > 0) m.image(church.id, m.PASTOR, church.info.pastorAt) else null
        val tamil = s.lang == com.biblewordings.app.data.Lang.TA
        card = com.biblewordings.app.share.ShareCards.verseCardImage(
            tm, if (tamil) "கர்த்தர் என் கன்மலையும், என் இரட்சிப்பும், என் உயர்ந்த அடைக்கலமுமானவர்; நான் அசைக்கப்படுவதில்லை."
                else "He only is my rock and my salvation: he is my defence; I shall not be moved.",
            if (tamil) "சங்கீதம் 62:6" else "Psalm 62:6", com.biblewordings.app.data.Scene.SUNRISE, tamil,
            background = bg, logo = logo, church = church.name, pastor = pastor, design = church.info.card, fonts = fonts,
        )
    }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(Modifier.fillMaxWidth().aspectRatio(1080f / 1350f).clip(RoundedCornerShape(16.dp)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
            val img = card
            if (img == null) CircularProgressIndicator()
            else androidx.compose.foundation.Image(img, tr("Card preview", "அட்டை முன்னோட்டம்"), Modifier.fillMaxSize())
        }
    }
}
