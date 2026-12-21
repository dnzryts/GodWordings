package com.biblewordings.web

import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.PdfEntry
import com.biblewordings.app.platform.PlatformServices
import com.biblewordings.app.platform.VoiceInfo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.io.encoding.Base64
import kotlinx.datetime.toLocalDateTime
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The browser version of the platform services. Phone-only features say so politely. */
class WebPlatform : PlatformServices {
    override val isIos = false
    override val appVersion: String = "web"

    override fun shareText(text: String) {
        if (!jsShareText(text)) toast("Copied — paste it anywhere")
    }

    override fun shareFile(path: String, mime: String, text: String?) {
        val bytes = AppFiles.readPath(path) ?: return toast("Nothing to share")
        jsShareFile(Base64.encode(bytes), path.substringAfterLast('/'), mime, text)
    }

    override fun openUrl(url: String) = jsOpen(url)
    override fun toast(message: String) = jsToast(message)

    override fun syncReminders() {}
    override fun updateWidget() {}

    override fun canUseAppLock() = false
    override fun authenticate(title: String, subtitle: String, onResult: (Boolean) -> Unit) = onResult(true)

    /** Opens Google Calendar with the event filled in (weekly when days are given). */
    override fun addToCalendar(title: String, location: String, beginMillis: Long, weeklyDays: List<Int>) {
        fun stamp(ms: Long): String {
            val t = kotlinx.datetime.Instant.fromEpochMilliseconds(ms).toLocalDateTime(kotlinx.datetime.TimeZone.UTC)
            fun p(n: Int) = n.toString().padStart(2, '0')
            return "${t.year}${p(t.monthNumber)}${p(t.dayOfMonth)}T${p(t.hour)}${p(t.minute)}00Z"
        }
        val days = listOf("SU", "MO", "TU", "WE", "TH", "FR", "SA")
        val rule = if (weeklyDays.isEmpty()) "" else "&recur=" + enc("RRULE:FREQ=WEEKLY;BYDAY=" + weeklyDays.mapNotNull { days.getOrNull((it - 1).mod(7)) }.joinToString(","))
        jsOpen("https://calendar.google.com/calendar/render?action=TEMPLATE&text=${enc(title)}&location=${enc(location)}" +
            "&dates=${stamp(beginMillis)}/${stamp(beginMillis + 90 * 60_000)}$rule")
    }

    private fun enc(s: String) = buildString {
        s.encodeToByteArray().forEach { b ->
            val c = b.toInt().toChar()
            if (c.isLetterOrDigit() && b >= 0 || c in "-_.~") append(c) else append('%').append((b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'))
        }
    }

    override fun requestLocation(onResult: (Double?, Double?) -> Unit) =
        jsLocation { lat, lng, ok -> if (ok) onResult(lat, lng) else onResult(null, null) }

    override fun pickImage(onResult: (ByteArray?) -> Unit) = jsPickFile("image/*", false) { b -> onResult(b?.let { Base64.decode(it) }) }
    override fun takePhoto(onResult: (ByteArray?) -> Unit) = jsPickFile("image/*", true) { b -> onResult(b?.let { Base64.decode(it) }) }
    override fun openFile(onResult: (ByteArray?) -> Unit) = jsPickFile("*/*", false) { b -> onResult(b?.let { Base64.decode(it) }) }

    override fun saveFile(suggestedName: String, mime: String, bytes: ByteArray, onDone: (Boolean) -> Unit) {
        jsDownload(Base64.encode(bytes), suggestedName, mime)
        onDone(true)
    }

    // ---- Pictures (Skia, same as the iPhone) ----
    override fun encodePng(image: ImageBitmap): ByteArray =
        Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes ?: ByteArray(0)

    override fun decodeImage(bytes: ByteArray): ImageBitmap? =
        runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()

    private fun draw(img: Image, src: Rect, w: Int, h: Int, format: EncodedImageFormat, quality: Int): ByteArray? {
        val surface = Surface.makeRasterN32Premul(w, h)
        surface.canvas.drawImageRect(img, src, Rect.makeWH(w.toFloat(), h.toFloat()))
        return surface.makeImageSnapshot().encodeToData(format, quality)?.bytes
    }

    override fun squareJpeg(bytes: ByteArray, size: Int): ByteArray? = runCatching {
        val img = Image.makeFromEncoded(bytes)
        val side = min(img.width, img.height).toFloat()
        draw(img, Rect.makeXYWH((img.width - side) / 2f, (img.height - side) / 2f, side, side), size, size, EncodedImageFormat.JPEG, 88)
    }.getOrNull()

    override fun fitJpeg(bytes: ByteArray, maxSide: Int, quality: Int): ByteArray? = runCatching {
        val img = Image.makeFromEncoded(bytes)
        val scale = min(1f, maxSide.toFloat() / max(img.width, img.height))
        draw(img, Rect.makeWH(img.width.toFloat(), img.height.toFloat()), (img.width * scale).roundToInt().coerceAtLeast(1),
            (img.height * scale).roundToInt().coerceAtLeast(1), EncodedImageFormat.JPEG, quality)
    }.getOrNull()

    /** Keeps transparency (PNG) for logos. */
    override fun alphaImage(bytes: ByteArray, maxSide: Int, clearBackground: Boolean): ByteArray? = runCatching {
        val img = Image.makeFromEncoded(bytes)
        val scale = min(1f, maxSide.toFloat() / max(img.width, img.height))
        draw(img, Rect.makeWH(img.width.toFloat(), img.height.toFloat()), (img.width * scale).roundToInt().coerceAtLeast(1),
            (img.height * scale).roundToInt().coerceAtLeast(1), EncodedImageFormat.PNG, 100)
    }.getOrNull()

    override fun coverJpeg(bytes: ByteArray, width: Int, height: Int, quality: Int): ByteArray? = runCatching {
        val img = Image.makeFromEncoded(bytes)
        val want = width.toFloat() / height
        val have = img.width.toFloat() / img.height
        val src = if (have > want) {
            val w = img.height * want; Rect.makeXYWH((img.width - w) / 2f, 0f, w, img.height.toFloat())
        } else {
            val h = img.width / want; Rect.makeXYWH(0f, (img.height - h) / 2f, img.width.toFloat(), h)
        }
        draw(img, src, width, height, EncodedImageFormat.JPEG, quality)
    }.getOrNull()

    override fun writeNotesPdf(path: String, title: String, entries: List<PdfEntry>) = false
    override fun exitApp() {}

    // ---- Sign-in ----
    override fun googleSignIn(webClientId: String, onResult: (idToken: String?, error: String?) -> Unit) =
        jsGoogleSignIn(webClientId) { token, error -> onResult(token?.let { "access:$it" }, error) }

    // ---- Audio ----
    override fun speak(text: String, lang: String, rate: Float, pitch: Float, voice: String?, onDone: (Boolean) -> Unit) =
        jsSpeak(text, lang, rate.toDouble(), pitch.toDouble(), voice, onDone)

    override fun voices(lang: String, onResult: (List<VoiceInfo>) -> Unit) = jsVoices(lang) { lines ->
        onResult(lines.lines().filter { it.isNotBlank() }.mapNotNull { l ->
            val p = l.split('|')
            if (p.size < 4) null else VoiceInfo(p[0], p[1], p[2].ifBlank { null }, p[3] == "1")
        })
    }

    override fun stopSpeaking() = jsStopSpeaking()
    override fun openVoiceSettings() = toast("Voices come from your browser and computer settings")

    override fun playSound(path: String, channel: String, loop: Boolean, volume: Float) {
        val bytes = AppFiles.readPath(path) ?: return
        jsPlay(Base64.encode(bytes), if (path.endsWith(".ogg")) "audio/ogg" else "audio/mpeg", channel, loop, volume.toDouble())
    }

    override fun stopSound(channel: String) = jsStop(channel)
    override fun keepScreenOn(on: Boolean) = jsWakeLock(on)

    // ---- Phone-only ----
    @Composable
    override fun VideoPlayer(id: String, modifier: Modifier, onError: () -> Unit) {
        // The sermon screen then offers "Watch on YouTube".
        LaunchedEffect(id) { onError() }
        Box(modifier.background(Color.Black))
    }

    @Composable
    override fun CallView(
        appId: String, channel: String, title: String, participant: Int, video: Boolean,
        names: Map<Int, String>, myName: String, canEndForAll: Boolean,
        onLeave: () -> Unit, onEndForAll: () -> Unit,
        versePicker: @Composable (onPick: (ref: String, text: String) -> Unit, onDismiss: () -> Unit) -> Unit,
    ) {
        Column(Modifier.fillMaxSize().background(Color(0xFF101418)).padding(24.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Calls are available in the phone app.", color = Color.White, textAlign = TextAlign.Center)
            TextButton(onClick = onLeave) { Text("Close") }
        }
    }

    @Composable override fun Immersive(on: Boolean) {}
    @Composable override fun BackHandler(enabled: Boolean, onBack: () -> Unit) {}
}
