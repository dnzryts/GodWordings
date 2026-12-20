package com.biblewordings.app.ui

import com.biblewordings.app.res.greatvibes
import com.biblewordings.app.res.cormorant
import com.biblewordings.app.res.cormorant_italic
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.biblewordings.app.community.ChurchMedia
import com.biblewordings.app.community.CommunityHub
import com.biblewordings.app.community.rememberChurchImage
import com.biblewordings.app.data.Scene
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.ShareTarget
import com.biblewordings.app.share.ShareCards
import kotlinx.coroutines.launch

/** A verse waiting to be shared from outside a screen (e.g. tapping the church's verse-of-the-day notification). */
object PendingShare {
    data class Verse(val text: String, val ref: String, val tamil: Boolean, val churchId: String = "")
    val verse = kotlinx.coroutines.flow.MutableStateFlow<Verse?>(null)
}

/**
 * Share a verse as a picture: plain, or as the church's branded card (pastor's background photo, logo, name),
 * as a feed post (4:5) or a story (9:16), straight to Instagram or WhatsApp, or any other app.
 */
@Composable
fun ShareVerseDialog(text: String, ref: String, tamil: Boolean, scene: Scene, churchId: String = "", onDismiss: () -> Unit) {
    val platform = LocalPlatform.current
    val tm = rememberTextMeasurer()
    val scope = rememberCoroutineScope()
    val churches by CommunityHub.churches.collectAsState()
    val current by CommunityHub.current.collectAsState()
    val church = churches.orEmpty().firstOrNull { it.church.id == churchId }?.church ?: current?.church
    val backgrounds = church?.info?.backgrounds.orEmpty()
    val hasBrand = church != null && (church.info.logoAt > 0 || backgrounds.isNotEmpty() || church.info.pastorAt > 0)
    val hasPastor = church != null && church.info.pastorAt > 0 && church.info.card.photo != "none"
    var withPastor by remember(church?.id) { mutableStateOf(hasPastor) }
    val pastorImg = if (hasPastor) rememberChurchImage(church!!.id, ChurchMedia.PASTOR, church.info.pastorAt) else null
    val fonts = rememberCardFonts()

    // "" = the app's own picture; otherwise a background id of the church.
    // Starts on the first picture: the same one as the verse card on the Today page.
    var bg by remember(church?.id) { mutableStateOf("") }
    var brand by remember(church?.id) { mutableStateOf(hasBrand) }
    var story by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    val logo = if (church != null && church.info.logoAt > 0) rememberChurchImage(church.id, ChurchMedia.LOGO, church.info.logoAt) else null

    fun share(target: ShareTarget?) {
        if (working) return
        working = true
        scope.launch {
            runCatching {
                val photo = if (church != null && bg.isNotBlank()) ChurchMedia.image(church.id, bg) else null
                val path = ShareCards.verseCard(
                    tm, text, ref, scene, tamil,
                    background = photo,
                    logo = if (brand) logo else null,
                    church = if (brand && church != null) church.name else "",
                    story = story,
                    pastor = if (brand && withPastor) pastorImg else null,
                    design = church?.info?.card ?: com.biblewordings.app.community.CardDesign(),
                    fonts = fonts,
                )
                val caption = "“$text” — $ref" + (if (brand && church != null) "\n\n${church.name}" else "")
                if (target == null) platform.shareFile(path, "image/png", caption) else platform.shareFileTo(path, "image/png", caption, target)
                Joy.mark(com.biblewordings.app.data.Step.SHARE)
            }
            working = false
            onDismiss()
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f), shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Share verse", "வசனம் பகிர்"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(ref, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)

                if (church != null && backgrounds.isNotEmpty()) {
                    Text(tr("Background", "பின்னணி"), style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Thumb(selected = bg.isBlank(), onClick = { bg = "" }) {
                            SceneBackground(scene, Modifier.fillMaxSize())
                        }
                        for (id in backgrounds) {
                            val img = rememberChurchImage(church.id, id)
                            Thumb(selected = bg == id, onClick = { bg = id }) {
                                if (img != null) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                else Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
                            }
                        }
                    }
                }
                if (church != null && hasBrand) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Church logo & name", "சபை சின்னம் & பெயர்"), Modifier.weight(1f))
                    Switch(brand, { brand = it })
                }
                if (brand && hasPastor) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Pastor's photo", "போதகரின் படம்"), Modifier.weight(1f))
                    Switch(withPastor, { withPastor = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(!story, { story = false }, label = { Text(tr("Post (4:5)", "பதிவு (4:5)")) })
                    FilterChip(story, { story = true }, label = { Text(tr("Story / Status (9:16)", "ஸ்டோரி / ஸ்டேட்டஸ் (9:16)")) })
                }
                if (working) LinearProgressIndicator(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { share(ShareTarget.INSTAGRAM) }, enabled = !working, modifier = Modifier.weight(1f)) {
                        Text("Instagram", maxLines = 1)
                    }
                    FilledTonalButton(onClick = { share(ShareTarget.WHATSAPP) }, enabled = !working, modifier = Modifier.weight(1f)) {
                        Text("WhatsApp", maxLines = 1)
                    }
                }
                Button(onClick = { share(null) }, enabled = !working, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Share, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                    Text(tr("More apps…", "மற்ற செயலிகள்…"))
                }
                Text(
                    tr("Tip: in WhatsApp choose your Channel or \"My status\"; in Instagram choose Post or Story.",
                        "குறிப்பு: WhatsApp-இல் உங்கள் சேனல் அல்லது \"My status\"-ஐத் தேர்ந்தெடுக்கவும்; Instagram-இல் Post அல்லது Story-ஐத் தேர்ந்தெடுக்கவும்."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Thumb(selected: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(64.dp, 80.dp).clip(RoundedCornerShape(10.dp))
            .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        content()
        if (selected) Icon(Icons.Filled.Check, null, tint = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp).background(MaterialTheme.colorScheme.primary, CircleShape).padding(2.dp))
    }
}

/** The card's lettering: Great Vibes (script) and Cormorant Garamond (serif), OFL fonts bundled with the app. */
@Composable
internal fun rememberCardFonts(): ShareCards.CardFonts = ShareCards.CardFonts(
    script = androidx.compose.ui.text.font.FontFamily(org.jetbrains.compose.resources.Font(com.biblewordings.app.res.Res.font.greatvibes)),
    serif = androidx.compose.ui.text.font.FontFamily(
        org.jetbrains.compose.resources.Font(com.biblewordings.app.res.Res.font.cormorant, androidx.compose.ui.text.font.FontWeight.Normal),
        org.jetbrains.compose.resources.Font(com.biblewordings.app.res.Res.font.cormorant, androidx.compose.ui.text.font.FontWeight.SemiBold),
        org.jetbrains.compose.resources.Font(com.biblewordings.app.res.Res.font.cormorant, androidx.compose.ui.text.font.FontWeight.Bold)),
    serifItalic = androidx.compose.ui.text.font.FontFamily(
        org.jetbrains.compose.resources.Font(com.biblewordings.app.res.Res.font.cormorant_italic, androidx.compose.ui.text.font.FontWeight.Medium,
            androidx.compose.ui.text.font.FontStyle.Italic),
        org.jetbrains.compose.resources.Font(com.biblewordings.app.res.Res.font.cormorant_italic, androidx.compose.ui.text.font.FontWeight.SemiBold,
            androidx.compose.ui.text.font.FontStyle.Italic)),
)
