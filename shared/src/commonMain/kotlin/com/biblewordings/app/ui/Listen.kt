package com.biblewordings.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Step
import com.biblewordings.app.data.resBytes
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Platform
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/** Bundled sounds copied once to app storage so the phone's player can open them. */
object Sounds {
    suspend fun path(name: String): String? = runCatching {
        val file = "audio/$name"
        if (!AppFiles.exists(file)) AppFiles.writeBytes(file, resBytes("audio/$name"))
        AppFiles.path(file).toString()
    }.getOrNull()
}

/**
 * Reads a chapter aloud, verse by verse, so the reader can follow the highlighted verse.
 * When a chapter ends, [finished] tells the reader to turn the page and carry on.
 */
@kotlinx.serialization.Serializable
private data class ListenPrefs(val rate: Float = 1f, val gender: String = "f", val voiceEn: String = "", val voiceTa: String = "")

object ReadAloud {
    // ---- how it sounds (saved) ----
    private var prefs = runCatching {
        com.biblewordings.app.data.AppJson.decodeFromString(ListenPrefs.serializer(), AppFiles.read("listen.json") ?: "{}")
    }.getOrDefault(ListenPrefs())
        set(v) { field = v; rate = v.rate; gender = v.gender; voiceVersion++
            runCatching { AppFiles.write("listen.json", com.biblewordings.app.data.AppJson.encodeToString(ListenPrefs.serializer(), v)) } }
    var rate by mutableStateOf(prefs.rate); private set
    var gender by mutableStateOf(prefs.gender); private set
    var voiceVersion by mutableIntStateOf(0); private set
    private val voiceCache = mutableMapOf<String, List<com.biblewordings.app.platform.VoiceInfo>>()

    val speeds = listOf(0.75f, 1f, 1.25f, 1.5f)
    fun nextSpeed() { changeRate(speeds[(speeds.indexOf(rate).takeIf { it >= 0 } ?: 1).let { (it + 1) % speeds.size }]) }
    fun changeRate(r: Float) { prefs = prefs.copy(rate = r); restartVerse() }
    fun changeGender(g: String) { prefs = prefs.copy(gender = g, voiceEn = "", voiceTa = ""); restartVerse() }
    fun chosenVoice(l: String) = if (l == "ta") prefs.voiceTa else prefs.voiceEn
    fun setVoice(l: String, v: com.biblewordings.app.platform.VoiceInfo) {
        prefs = if (l == "ta") prefs.copy(voiceTa = v.id, gender = v.gender ?: prefs.gender) else prefs.copy(voiceEn = v.id, gender = v.gender ?: prefs.gender)
        restartVerse()
    }

    fun voices(l: String, onResult: (List<com.biblewordings.app.platform.VoiceInfo>) -> Unit) {
        voiceCache[l]?.let { onResult(it); return }
        Platform.services.voices(l) { list -> if (list.isNotEmpty()) voiceCache[l] = list; onResult(list) }
    }

    /** The voice and pitch to use: an exact pick, else a voice of the chosen gender, else a pitch shift. */
    private fun sound(l: String, use: (voice: String?, pitch: Float) -> Unit) {
        val exact = chosenVoice(l).ifBlank { null }
        if (exact != null) { use(exact, 1f); return }
        voices(l) { list ->
            val match = list.firstOrNull { it.gender == gender && !it.online } ?: list.firstOrNull { it.gender == gender }
            when {
                match != null -> use(match.id, 1f)
                gender == "m" -> use(null, 0.75f)
                else -> use(null, 1.12f)
            }
        }
    }

    fun preview(l: String, voice: com.biblewordings.app.platform.VoiceInfo?) {
        stop()
        val text = if (l == "ta") "கர்த்தர் என் மேய்ப்பராயிருக்கிறார்; நான் தாழ்ச்சியடையேன்." else "The Lord is my shepherd; I shall not want."
        if (voice != null) Platform.services.speak(text, l, rate, 1f, voice.id) {}
        else sound(l) { v, p -> Platform.services.speak(text, l, rate, p, v) {} }
    }

    /** Re-reads the current verse with the new speed/voice straight away (the new utterance replaces the old one). */
    private fun restartVerse() { if (playing) { session++; speakCurrent(session) } }

    /** The reader switched Bible language/version mid-chapter: carry on from the same verse in the new text. */
    fun switchText(b: Int, c: Int, text: List<String>, language: String) {
        if (!playing || b != book || c != chapter) return
        if (text == verses && language == lang) return
        verses = text; lang = language
        restartVerse()
    }

    var book by mutableIntStateOf(0); private set
    var chapter by mutableIntStateOf(0); private set
    var verse by mutableIntStateOf(0); private set
    var playing by mutableStateOf(false); private set
    var noVoice by mutableStateOf<String?>(null)
    var finished by mutableStateOf<Pair<Int, Int>?>(null); private set

    private var verses: List<String> = emptyList()
    private var lang = "en"
    private var session = 0

    fun isOn(b: Int, c: Int) = playing && b == book && c == chapter

    fun start(b: Int, c: Int, text: List<String>, language: String, from: Int = 1) {
        session++
        book = b; chapter = c; verses = text; lang = language; verse = from.coerceAtLeast(1)
        finished = null; playing = true
        Platform.services.keepScreenOn(true)
        speakCurrent(session)
    }

    private fun speakCurrent(s: Int) {
        if (s != session || !playing) return
        while (verse <= verses.size && verses[verse - 1].isBlank()) verse++
        if (verse > verses.size) {
            Joy.chapter(book, chapter)
            finished = book to chapter
            return
        }
        sound(lang) { voice, pitch ->
            if (s != session || !playing) return@sound
            Platform.services.speak(verses[verse - 1], lang, rate, pitch, voice) { ok ->
                if (s != session || !playing) return@speak
                if (!ok) { noVoice = lang; stop(); return@speak }
                verse++
                speakCurrent(s)
            }
        }
    }

    fun stop() {
        session++
        playing = false; finished = null
        Platform.services.stopSpeaking()
        Platform.services.keepScreenOn(false)
    }
}

/** Shown when the phone has no voice for the language (usually Tamil). */
@Composable
fun NoVoiceDialog() {
    val l = ReadAloud.noVoice ?: return
    val platform = LocalPlatform.current
    AlertDialog(
        onDismissRequest = { ReadAloud.noVoice = null },
        title = { Text(if (l == "ta") tr("Tamil voice needed", "தமிழ் குரல் தேவை") else tr("Voice needed", "குரல் தேவை")) },
        text = {
            Text(tr("Your phone has no reading voice for this language yet. Open Text-to-speech settings → Speech Services by Google → Install voice data, and add " +
                if (l == "ta") "Tamil (India)." else "English.",
                "இந்த மொழிக்கான வாசிக்கும் குரல் உங்கள் போனில் இல்லை. Text-to-speech அமைப்புகள் → Speech Services by Google → Install voice data என்பதில் " +
                    if (l == "ta") "தமிழ் (இந்தியா) சேர்க்கவும்." else "ஆங்கிலம் சேர்க்கவும்."))
        },
        confirmButton = { TextButton(onClick = { ReadAloud.noVoice = null; platform.openVoiceSettings() }) { Text(tr("Open settings", "அமைப்புகளைத் திற")) } },
        dismissButton = { TextButton(onClick = { ReadAloud.noVoice = null }) { Text(tr("Later", "பிறகு")) } },
    )
}

// ---------------------------------------------------------------- Quiet prayer time

/** Card on the Pray tab that opens the breathing prayer timer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuietPrayerCard(onStart: (minutes: Int, music: Boolean) -> Unit) {
    var minutes by rememberSaveable { mutableIntStateOf(5) }
    var music by rememberSaveable { mutableStateOf(true) }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Box(Modifier.background(Brush.linearGradient(listOf(Color(0xFF1E2A4A), Color(0xFF3B2F5C), Color(0xFF6A4A6E))))) {
            Column(Modifier.padding(18.dp)) {
                Text("🕯️ " + tr("Quiet time with God", "தேவனோடு அமைதியான நேரம்"), color = Color.White,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr("Breathe slowly, be still and pray. Soft music, a gentle bell at the end.",
                    "மெதுவாக மூச்சுவிட்டு, அமைதியாக ஜெபியுங்கள். மென்மையான இசை, முடிவில் மணியோசை."),
                    color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 5, 10, 15).forEach { m ->
                        FilterChip(minutes == m, { minutes = m }, { Text(trf("{0} min", "{0} நிமி", m)) },
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                                labelColor = Color.White, selectedContainerColor = Color(0xFFFFD86B), selectedLabelColor = Color(0xFF2A1F00)))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🎵 " + tr("Soft music", "மென்மையான இசை"), color = Color.White, modifier = Modifier.weight(1f))
                    Switch(music, { music = it })
                }
                Spacer(Modifier.height(6.dp))
                Button(onClick = { onStart(minutes, music) },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD86B), contentColor = Color(0xFF2A1F00))) {
                    Text(tr("Begin", "தொடங்கு"), fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** Full-screen breathing timer: a glowing circle that grows as you breathe in and settles as you breathe out. */
@Composable
fun QuietPrayerScreen(minutes: Int, music: Boolean, verse: String, lang: Lang, onClose: () -> Unit) {
    val platform = LocalPlatform.current
    var left by remember { mutableIntStateOf(minutes * 60) }
    var done by remember { mutableStateOf(false) }
    platform.BackHandler(true) { onClose() }
    DisposableEffect(Unit) {
        platform.keepScreenOn(true)
        onDispose { platform.keepScreenOn(false); platform.stopSound("music") }
    }
    LaunchedEffect(music) {
        if (music) Sounds.path("ambient.ogg")?.let { platform.playSound(it, "music", loop = true, volume = 0.55f) }
        else platform.stopSound("music")
    }
    LaunchedEffect(Unit) {
        while (left > 0) { delay(1000); left-- }
        done = true
        platform.stopSound("music")
        Sounds.path("bell.ogg")?.let { platform.playSound(it, "bell", loop = false) }
        Joy.mark(Step.PRAY)
    }
    // 4 s in, 2 s hold, 6 s out
    val breath = rememberInfiniteTransition()
    val b by breath.animateFloat(0f, 0f, infiniteRepeatable(keyframes {
        durationMillis = 12000
        0f at 0 using FastOutSlowInEasing
        1f at 4000
        1f at 6000 using FastOutSlowInEasing
        0f at 12000
    }))
    val phase = breath.animateFloat(0f, 1f, infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Restart))
    val swirl = rememberInfiniteTransition().animateFloat(0f, 360f, infiniteRepeatable(tween(40000, easing = LinearEasing)))
    val cue = when {
        done -> tr("Amen 🙏", "ஆமென் 🙏")
        phase.value < 4f / 12 -> tr("Breathe in…", "மூச்சை உள்ளிழுங்கள்…")
        phase.value < 6f / 12 -> tr("Be still…", "அமைதியாக இருங்கள்…")
        else -> tr("Breathe out… pray", "மூச்சை விடுங்கள்… ஜெபியுங்கள்")
    }
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0E1530), Color(0xFF241A3D), Color(0xFF3A2440)))),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * 0.42f)
            val base = size.minDimension * 0.18f
            val r = base * (1f + 0.55f * b)
            drawCircle(Brush.radialGradient(listOf(Color(0x66FFD86B), Color(0x22FFB86B), Color.Transparent), c, r * 2.2f), r * 2.2f, c)
            for (i in 0 until 3) {
                val rr = r * (1.15f + i * 0.22f)
                drawCircle(Color(0xFFFFE6A8).copy(alpha = 0.18f - i * 0.05f), rr, c, style = Stroke(1.5.dp.toPx()))
            }
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF3D0), Color(0xFFFFD86B), Color(0xFFE8A33D)), c, r), r, c)
            // little lights orbiting
            for (i in 0 until 12) {
                val a = (swirl.value + i * 30f) * PI.toFloat() / 180f
                val rr = r * 1.6f + 10f * sin(a * 3)
                drawCircle(Color.White.copy(alpha = 0.5f), 2.dp.toPx(), Offset(c.x + rr * kotlin.math.cos(a), c.y + rr * sin(a)))
            }
        }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onClose) { Text(if (done) tr("Close", "மூடு") else tr("End", "முடி"), color = Color.White) }
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(220.dp))
            Text(cue, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(10.dp))
            Text(if (done) tr("Your quiet time is complete.", "உங்கள் அமைதி நேரம் முடிந்தது.") else "${left / 60}:${(left % 60).toString().padStart(2, '0')}",
                color = Color.White.copy(alpha = 0.75f), fontSize = 18.sp)
            Spacer(Modifier.weight(1f))
            if (verse.isNotBlank()) Text(verse, color = Color(0xFFFFE6A8), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 8.dp))
            Spacer(Modifier.height(16.dp))
            if (done) OutlinedButton(onClick = onClose) { Text(tr("Amen", "ஆமென்"), color = Color.White) }
        }
    }
}

/** Little player under the Bible reader while it reads aloud. Speed and voice are set in Profile. */
@Composable
fun ListenBar(lang: String, bg: Color, ink: Color, accent: Color) {
    if (!ReadAloud.playing) return
    androidx.compose.material3.Surface(color = bg, shadowElevation = 8.dp, shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.IconButton(onClick = { ReadAloud.stop() }) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Stop, tr("Stop", "நிறுத்து"), tint = accent)
            }
            Text("🎧 " + trf("Reading verse {0}", "வசனம் {0} வாசிக்கப்படுகிறது", ReadAloud.verse), color = ink,
                style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text(speedLabel(ReadAloud.rate) + "  " + (if (ReadAloud.gender == "m") "♂" else "♀"), color = ink.copy(alpha = 0.7f),
                style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 8.dp))
        }
    }
}

fun speedLabel(r: Float) = (if (r == r.toInt().toFloat()) "${r.toInt()}" else "$r") + "×"

/** Profile section: speed, female/male, and the exact voice for each language. */
@Composable
fun ReadAloudSettings() {
    var pickFor by remember { mutableStateOf<String?>(null) }
    pickFor?.let { VoicePicker(it) { pickFor = null } }
    Text(tr("Speed", "வேகம்"), style = MaterialTheme.typography.labelLarge)
    FlowRowCompat {
        ReadAloud.speeds.forEach { sp -> FilterChip(ReadAloud.rate == sp, { ReadAloud.changeRate(sp) }, { Text(speedLabel(sp)) }) }
    }
    Text(tr("Voice", "குரல்"), style = MaterialTheme.typography.labelLarge)
    FlowRowCompat {
        FilterChip(ReadAloud.gender == "f", { ReadAloud.changeGender("f") }, { Text("♀ " + tr("Female", "பெண்")) })
        FilterChip(ReadAloud.gender == "m", { ReadAloud.changeGender("m") }, { Text("♂ " + tr("Male", "ஆண்")) })
    }
    listOf("en" to tr("English voice", "ஆங்கிலக் குரல்"), "ta" to tr("Tamil voice", "தமிழ் குரல்")).forEach { (l, label) ->
        ReadAloud.voiceVersion // re-read when changed
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label)
                Text(if (ReadAloud.chosenVoice(l).isBlank()) tr("Automatic (by Female/Male)", "தானியங்கி (பெண்/ஆண் படி)") else tr("Chosen voice", "தேர்ந்தெடுத்த குரல்"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = { ReadAloud.preview(l, null) }) { Text("▶ " + tr("Hear", "கேள்")) }
            TextButton(onClick = { pickFor = l }) { Text(tr("Choose", "தேர்வு")) }
        }
    }
}

@Composable
fun VoicePicker(lang: String, onDismiss: () -> Unit) {
    var list by remember { mutableStateOf<List<com.biblewordings.app.platform.VoiceInfo>?>(null) }
    LaunchedEffect(lang) { ReadAloud.voices(lang) { list = it } }
    val platform = LocalPlatform.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (lang == "ta") tr("Tamil voice", "தமிழ் குரல்") else tr("English voice", "ஆங்கிலக் குரல்")) },
        text = {
            Column(Modifier.androidxVerticalScroll()) {
                val l = list
                when {
                    l == null -> Text("…")
                    l.isEmpty() -> Text(tr("No voices found for this language.", "இந்த மொழிக்கு குரல்கள் இல்லை."))
                    else -> {
                        Spacer(Modifier.height(6.dp))
                        Text(tr("Tap ▶ to hear a voice, then pick it:", "▶ தொட்டுக் கேட்டு, ஒன்றைத் தேர்ந்தெடுங்கள்:"),
                            style = MaterialTheme.typography.bodySmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(ReadAloud.chosenVoice(lang).isBlank(), { ReadAloud.changeGender(ReadAloud.gender) })
                            Text(tr("Automatic (by Female/Male)", "தானியங்கி (பெண்/ஆண் படி)"), Modifier.weight(1f))
                        }
                        l.forEachIndexed { i, v ->
                            val selected = ReadAloud.chosenVoice(lang) == v.id
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.material3.RadioButton(selected, { ReadAloud.setVoice(lang, v) })
                                Column(Modifier.weight(1f)) {
                                    Text(trf("Voice {0}", "குரல் {0}", i + 1) + when (v.gender) { "f" -> " · ♀"; "m" -> " · ♂"; else -> "" })
                                    Text(v.region + if (v.online) " · " + tr("needs internet", "இணையம் தேவை") else "",
                                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                androidx.compose.material3.IconButton(onClick = { ReadAloud.preview(lang, v) }) {
                                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.PlayArrow, tr("Hear", "கேள்"))
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = { platform.openVoiceSettings() }) { Text(tr("Get more voices…", "மேலும் குரல்கள்…")) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done", "சரி")) } },
    )
}

@Composable
private fun Modifier.androidxVerticalScroll() = this.verticalScroll(androidx.compose.foundation.rememberScrollState())

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowCompat(content: @Composable () -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { content() }
