package com.biblewordings.app.ui

import androidx.compose.foundation.layout.Box

import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.Time

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.PrayerGuide
import com.biblewordings.app.data.Settings

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun PrayScreen(state: AppState, s: Settings, onQuiet: (Int, Boolean) -> Unit = { _, _ -> }, onChurch: () -> Unit = {}) {
    val platform = LocalPlatform.current
    var pickTime by remember { mutableStateOf(false) }
    if (pickTime) TimePickDialog(6, 0, onPicked = { h, m -> pickTime = false; state.addPrayerTime(Time.hm(h, m)) }, onDismiss = { pickTime = false })
    val lang = s.lang
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Box(Modifier.enterUp(0)) { QuietPrayerCard(onQuiet) }
        Spacer(Modifier.height(20.dp))

        // ---- Prayer times ----
        SectionTitle("⏰ " + tr("My prayer times", "என் ஜெப நேரங்கள்"))
        Text(
            tr("You'll get a reminder every day at these times.", "இந்த நேரங்களில் தினமும் நினைவூட்டல் வரும்."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            s.prayerTimes.forEach { t ->
                InputChip(
                    selected = true, onClick = {},
                    label = { Text(label12(t)) },
                    leadingIcon = { Icon(Icons.Filled.Alarm, null) },
                    trailingIcon = {
                        Icon(Icons.Filled.Close, tr("Remove", "நீக்கு"),
                            Modifier.clickable { state.removePrayerTime(t) })
                    },
                )
            }
            AssistChip(
                onClick = { pickTime = true },
                label = { Text(tr("Add time", "நேரம் சேர்")) },
                leadingIcon = { Icon(Icons.Filled.Add, null) },
            )
        }
        if (s.prayerTimes.isEmpty()) {
            Spacer(Modifier.height(4.dp))
            // Quick-add suggestions; they wrap onto the next line instead of squeezing.
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("06:00" to tr("Morning", "காலை"), "12:00" to tr("Noon", "மதியம்"), "21:00" to tr("Night", "இரவு"))
                    .forEach { (t, l) ->
                        OutlinedButton(onClick = { state.addPrayerTime(t) }) { Text("$l ${label12(t)}", maxLines = 1, softWrap = false) }
                    }
            }
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onChurch, modifier = Modifier.fillMaxWidth()) {
            Text("⛪ " + tr("Church service timings", "ஆலய ஆராதனை நேரங்கள்"))
        }

        // ---- Guided prayer ----
        Spacer(Modifier.height(20.dp))
        SectionTitle("🙏 " + tr("Guided prayer (A.C.T.S.)", "வழிகாட்டும் ஜெபம் (A.C.T.S.)"))
        GuidedPrayer(lang, s.profile.pastor) { Joy.mark(com.biblewordings.app.data.Step.PRAY) }

        // ---- Lord's prayer ----
        Spacer(Modifier.height(20.dp))
        var open by rememberSaveable { mutableStateOf(false) }
        Card(Modifier.fillMaxWidth().animateContentSize().clickable { open = !open }) {
            Column(Modifier.padding(16.dp)) {
                Row {
                    Text(tr("The Lord's Prayer", "கர்த்தருடைய ஜெபம்"), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
                }
                if (open) {
                    Spacer(Modifier.height(8.dp))
                    // English and Tamil use the familiar wording; other languages read Matthew 6:9-13 from their Bible.
                    val bibleText by androidx.compose.runtime.produceState("", lang) {
                        if (lang != Lang.EN && lang != Lang.TA) {
                            val t = s.bibleFor(lang)
                            value = (9..13).map { v -> com.biblewordings.app.data.BibleRepository.verse(t, 40, 6, v) }.joinToString("\n")
                        }
                    }
                    Text(when (lang) {
                        Lang.TA -> PrayerGuide.LORDS_PRAYER_TA
                        Lang.EN -> PrayerGuide.LORDS_PRAYER_EN
                        else -> bibleText
                    })
                    Spacer(Modifier.height(6.dp))
                    Text("— " + when (lang) {
                        Lang.TA -> PrayerGuide.LORDS_PRAYER_REF_TA
                        Lang.EN -> PrayerGuide.LORDS_PRAYER_REF_EN
                        else -> com.biblewordings.app.data.BibleRepository.book(40).name(lang) + " 6:9-13"
                    }, fontWeight = FontWeight.Bold)
                }
            }
        }

        // ---- Tips ----
        Spacer(Modifier.height(20.dp))
        SectionTitle(tr("Tips for a prayer life", "ஜெப வாழ்க்கைக்கான குறிப்புகள்"))
        Text(tr(
            "• Choose a quiet place and the same time each day.\n• Read a verse first, then pray it back.\n• Keep a list of prayer requests in Notes and mark answers.\n• Pray for your pastor, church, family and nation.\n• End with thanksgiving.",
            "• அமைதியான இடத்தையும் தினமும் ஒரே நேரத்தையும் தேர்ந்தெடுங்கள்.\n• முதலில் ஒரு வசனத்தை வாசித்து, அதையே ஜெபமாக்குங்கள்.\n• குறிப்புகளில் ஜெப விண்ணப்பங்களை எழுதி, பதில்களைக் குறியுங்கள்.\n• உங்கள் போதகர், சபை, குடும்பம், தேசத்துக்காக ஜெபியுங்கள்.\n• நன்றியுடன் முடியுங்கள்."
        ))
    }
}

@Composable
private fun GuidedPrayer(lang: Lang, pastor: String, onFinished: () -> Unit) {
    val steps = PrayerGuide.steps
    var step by rememberSaveable { mutableIntStateOf(-1) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(16.dp).animateContentSize()) {
            if (step < 0) {
                Text(tr("Walk through 4 simple steps. Take a minute or two on each.",
                        "4 எளிய படிகளில் ஜெபியுங்கள். ஒவ்வொன்றிலும் ஓரிரு நிமிடங்கள் செலவிடுங்கள்."))
                Spacer(Modifier.height(10.dp))
                steps.forEachIndexed { i, st -> Text("${i + 1}. " + st.title(lang)) }
                Spacer(Modifier.height(12.dp))
                Button(onClick = { step = 0 }) { Text(tr("Start praying", "ஜெபிக்கத் தொடங்கு")) }
            } else if (step < steps.size) {
                val st = steps[step]
                LinearProgressIndicator(progress = { (step + 1f) / steps.size }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text("${step + 1}/${steps.size} · " + st.title(lang), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(st.desc(lang))
                Spacer(Modifier.height(8.dp))
                st.prompts(lang).forEach { Text("“$it”", fontWeight = FontWeight.Medium) }
                if (step == 3 && pastor.isNotBlank()) {
                    Text(trf("Remember to pray for {0}.", "{0} அவர்களுக்காக ஜெபிக்க மறவாதீர்கள்.", pastor),
                        color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(6.dp))
                Text("📖 " + st.ref(lang), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(12.dp))
                Row {
                    if (step > 0) OutlinedButton(onClick = { step-- }) { Text(tr("Back", "பின்")) }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { if (step == steps.size - 1) onFinished(); step++ }) {
                        Text(if (step == steps.size - 1) tr("Finish", "முடி") else tr("Next", "அடுத்து"))
                    }
                }
            } else {
                Text("🙌 " + tr("Amen! God hears you.", "ஆமென்! தேவன் உங்கள் ஜெபத்தைக் கேட்கிறார்."),
                    style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { step = -1 }) { Text(tr("Done", "சரி")) }
            }
        }
    }
}

/** "21:00" -> "9:00 PM" */
fun label12(hhmm: String): String = Time.label12(hhmm)
