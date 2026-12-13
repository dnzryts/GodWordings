package com.biblewordings.app.ui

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
