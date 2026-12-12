package com.biblewordings.app.ui

import com.biblewordings.app.data.pick
import com.biblewordings.app.data.fmt
import com.biblewordings.app.platform.fixed
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toInstant
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.Time

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.biblewordings.app.data.ChurchService
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Settings

private val DAY_EN = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val DAY_TA = listOf("திங்கள்", "செவ்வாய்", "புதன்", "வியாழன்", "வெள்ளி", "சனி", "ஞாயிறு")
private val DAY_RRULE = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")
private val DAY_ORDER = listOf(7, 1, 2, 3, 4, 5, 6) // show Sunday first

private val PRESETS = listOf(
    "Sunday worship" to "ஞாயிறு ஆராதனை", "Holy Mass" to "திருப்பலி", "Prayer meeting" to "ஜெபக் கூட்டம்",
    "Bible study" to "வேதபாட வகுப்பு", "Fasting prayer" to "உபவாச ஜெபம்", "Youth meeting" to "வாலிபர் கூட்டம்",
    "Sunday school" to "ஞாயிறு பள்ளி", "Women's fellowship" to "பெண்கள் ஐக்கியம்",
)

fun dayNames(days: Set<Int>, lang: Lang): String {
    return DAY_ORDER.filter { it in days }.joinToString(", ") { Time.dayShort(it, lang) }
}

/** "Sunday · 9:00 AM" or "25 Dec · 6:00 AM", plus "today / tomorrow / in 3 days". */
fun whenLabel(sv: ChurchService, lang: Lang): String {
    val lg = lang; val ta = lg == Lang.TA
    val next = sv.nextAt()
    val time = label12(sv.time)
    val base = if (sv.weekly) dayNames(sv.days, lang) + " · " + time
    else runCatching { Time.shortDate(LocalDate.parse(sv.oneDate), lang) }.getOrDefault(sv.oneDate) + " · " + time
    if (next == null) return base + pick(lg, " (past)", " (முடிந்தது)")
    val days = Time.today().daysUntil(next.date)
    val rel = when (days) {
        0 -> pick(lg, "today", "இன்று")
        1 -> pick(lg, "tomorrow", "நாளை")
        else -> fmt(pick(lg, "in {0} days", "{0} நாட்களில்"), days)
    }
    return "$base ($rel)"
}

fun openDirections(sv: ChurchService) = Platform.services.openUrl(sv.directionsUrl())

private fun addToCalendar(sv: ChurchService) {
    val start = sv.nextAt() ?: Time.now()
    val begin = start.toInstant(Time.zone).toEpochMilliseconds()
    Platform.services.addToCalendar(
        sv.title, listOf(sv.church, sv.address).filter { it.isNotBlank() }.joinToString(", "), begin,
        if (sv.weekly) sv.days.sorted() else emptyList(),
    )
}

/** Church service timings: weekly services and one-time events, with place, directions and reminders. */
@Composable
fun ChurchScreen(state: AppState, s: Settings) {
    val platform = LocalPlatform.current
    val services by state.church.services.collectAsState()
    var editing by remember { mutableStateOf<ChurchService?>(null) }
    var confirmDelete by remember { mutableStateOf<ChurchService?>(null) }

    editing?.let { e ->
        ServiceEditor(e, s, onSave = { state.saveService(it); editing = null }, onCancel = { editing = null })
        return
    }

    val sorted = services.sortedBy { it.nextAt()?.toString() ?: "~" }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
        if (sorted.isEmpty()) {
            EmptyState(tr("Add your church's service times — Sunday worship, Mass, prayer meetings — and get a reminder before each one.",
                "உங்கள் ஆலய ஆராதனை நேரங்களைச் சேர்க்கவும் — ஞாயிறு ஆராதனை, திருப்பலி, ஜெபக் கூட்டம் — ஒவ்வொன்றுக்கும் முன் நினைவூட்டல் வரும்."))
        } else {
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(sorted, key = { it.id }) { sv ->
                    Card(Modifier.fillMaxWidth().clickable { editing = sv }) {
                        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 4.dp, bottom = 4.dp)) {
                            Text("⛪ " + sv.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(whenLabel(sv, s.lang), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                            if (sv.fromChurch.isNotBlank()) Text(trf("From {0}", "{0} வழங்கியது", sv.fromChurch), style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val place = listOf(sv.church, sv.address).filter { it.isNotBlank() }.joinToString(", ")
                            if (place.isNotBlank()) Text("📍 $place", style = MaterialTheme.typography.bodySmall)
                            Text(reminderLabel(sv.remind, s.lang), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (sv.hasPlace) TextButton(onClick = { openDirections(sv) }) {
                                    Icon(Icons.Filled.Directions, null); Text(" " + tr("Directions", "வழி"))
                                }
                                TextButton(onClick = { addToCalendar(sv) }) {
                                    Icon(Icons.Filled.EditCalendar, null); Text(" " + tr("Calendar", "நாட்காட்டி"))
                                }
                                Spacer(Modifier.weight(1f))
                                IconButton(onClick = { editing = sv }) { Icon(Icons.Filled.Edit, tr("Edit", "திருத்து")) }
                                IconButton(onClick = { confirmDelete = sv }) { Icon(Icons.Filled.Delete, tr("Delete", "நீக்கு")) }
                            }
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = {
                editing = ChurchService(id = Time.nowMillis(), title = pick(s.lang, PRESETS[0].first, PRESETS[0].second),
                    days = setOf(7), church = s.profile.church)
            },
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text(tr("Add service", "ஆராதனை சேர்")) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
    confirmDelete?.let { sv ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(trf("Delete \"{0}\"?", "\"{0}\" நீக்கவா?", sv.title)) },
            confirmButton = { TextButton(onClick = { state.deleteService(sv.id); confirmDelete = null }) { Text(tr("Delete", "நீக்கு")) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(tr("Cancel", "ரத்து")) } },
        )
    }
}

fun reminderLabel(remind: Int, lang: Lang): String {
    val lg = lang; val ta = lg == Lang.TA
    return "🔔 " + when {
        remind < 0 -> pick(lg, "No reminder", "நினைவூட்டல் இல்லை")
        remind == 0 -> pick(lg, "At start time", "தொடங்கும் நேரத்தில்")
        remind < 60 -> fmt(pick(lg, "{0} min before", "{0} நிமிடம் முன்"), remind)
        else -> fmt(pick(lg, if (remind >= 120) "{0} hours before" else "{0} hour before", "{0} மணி நேரம் முன்"), remind / 60)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ServiceEditor(initial: ChurchService, s: Settings, onSave: (ChurchService) -> Unit, onCancel: () -> Unit) {
    val platform = LocalPlatform.current
    val lg = s.lang; val ta = lg == Lang.TA
    var sv by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf("") }
    var locating by remember { mutableStateOf(false) }
    PlatformBackHandler(onBack = onCancel)

    fun fetch() {
        locating = true
        platform.requestLocation { la, lo ->
            locating = false
            if (la != null && lo != null) sv = sv.copy(lat = la, lng = lo)
            else platform.toast(pick(lg, "Couldn't get your location. Turn on Location, allow access and try again.", "இருப்பிடம் கிடைக்கவில்லை. Location-ஐ இயக்கி அனுமதி தந்து மீண்டும் முயலவும்."))
        }
    }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    if (pickDate) DatePickDialog(runCatching { LocalDate.parse(sv.oneDate) }.getOrDefault(Time.today()),
        onPicked = { d -> pickDate = false; sv = sv.copy(oneDate = d.toString()) }, onDismiss = { pickDate = false })
    if (pickTime) { val t = sv.localTime()
        TimePickDialog(t.hour, t.minute, onPicked = { h, m -> pickTime = false; sv = sv.copy(time = Time.hm(h, m)) }, onDismiss = { pickTime = false }) }

    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(tr("Service", "ஆராதனை"), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PRESETS.forEach { (en, tam) ->
                val name = pick(lg, en, tam)
                FilterChip(sv.title == name, { sv = sv.copy(title = name) }, { Text(name) })
            }
        }
        OutlinedTextField(sv.title, { sv = sv.copy(title = it) }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(tr("Name", "பெயர்")) })

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(sv.weekly, { sv = sv.copy(oneDate = "") }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(tr("Every week", "ஒவ்வொரு வாரமும்")) }
            SegmentedButton(!sv.weekly, {
                if (sv.weekly) sv = sv.copy(oneDate = Time.plusDays(Time.today(), 1).toString())
            }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(tr("One time", "ஒரு முறை")) }
        }
        if (sv.weekly) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DAY_ORDER.forEach { d ->
                    FilterChip(d in sv.days, {
                        sv = sv.copy(days = if (d in sv.days) sv.days - d else sv.days + d)
                    }, { Text(Time.dayShort(d, lg)) })
                }
            }
        } else {
            OutlinedButton(onClick = { pickDate = true }) { Text("📅 " + sv.oneDate) }
        }
        OutlinedButton(onClick = { pickTime = true }) { Text("🕘 " + label12(sv.time)) }

        Text(tr("Place", "இடம்"), style = MaterialTheme.typography.labelLarge)
        OutlinedTextField(sv.church, { sv = sv.copy(church = it) }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(tr("Church name", "ஆலயத்தின் பெயர்")) })
        OutlinedTextField(sv.address, { sv = sv.copy(address = it) }, Modifier.fillMaxWidth(), minLines = 2,
            label = { Text(tr("Address", "முகவரி")) })
        OutlinedTextField(sv.mapUrl, { link ->
            val c = ChurchService.coordsFromLink(link)
            sv = if (c != null) sv.copy(mapUrl = link, lat = c.first, lng = c.second) else sv.copy(mapUrl = link)
        }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(tr("Google Maps link (optional)", "Google Maps இணைப்பு (விருப்பம்)")) },
            placeholder = { Text("https://maps.app.goo.gl/…") })
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { fetch() }, enabled = !locating) {
                Icon(Icons.Filled.MyLocation, null); Spacer(Modifier.width(6.dp))
                Text(if (locating) tr("Finding…", "தேடுகிறது…") else tr("I'm at the church now", "நான் இப்போது ஆலயத்தில்"))
            }
        }
        if (sv.lat != null && sv.lng != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("📍 " + (sv.lat ?: 0.0).fixed(5) + ", " + (sv.lng ?: 0.0).fixed(5), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { openDirections(sv) }) { Text(tr("Check on map", "வரைபடத்தில் பார்")) }
                TextButton(onClick = { sv = sv.copy(lat = null, lng = null) }) { Text(tr("Clear", "அழி")) }
            }
        }
        Text(tr("Your location is saved only on this phone.", "உங்கள் இருப்பிடம் இந்த ஃபோனில் மட்டுமே சேமிக்கப்படும்."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text(tr("Reminder", "நினைவூட்டல்"), style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(-1, 0, 15, 30, 60, 120).forEach { r ->
                FilterChip(sv.remind == r, { sv = sv.copy(remind = r) }, { Text(reminderLabel(r, s.lang).removePrefix("🔔 ")) })
            }
        }

        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Row {
            OutlinedButton(onClick = onCancel) { Text(tr("Cancel", "ரத்து")) }
            Spacer(Modifier.width(12.dp))
            Button(onClick = {
                error = when {
                    sv.title.isBlank() -> pick(lg, "Enter a name", "பெயரை உள்ளிடவும்")
                    sv.weekly && sv.days.isEmpty() -> pick(lg, "Pick at least one day", "குறைந்தது ஒரு நாளைத் தேர்ந்தெடுக்கவும்")
                    else -> ""
                }
                if (error.isEmpty()) onSave(sv.copy(title = sv.title.trim(), church = sv.church.trim(), address = sv.address.trim(), mapUrl = sv.mapUrl.trim()))
            }) { Text(tr("Save", "சேமி")) }
        }
        Spacer(Modifier.height(24.dp))
    }
}
