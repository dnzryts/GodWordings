package com.biblewordings.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.view.View
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.location.LocationManagerCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.notify.Scheduler
import com.biblewordings.app.platform.PdfEntry
import com.biblewordings.app.platform.PlatformServices
import com.biblewordings.app.widget.VerseWidget
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.FullscreenListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.ref.WeakReference
import kotlin.math.max
import kotlin.math.min

/** Android implementation of everything the shared code needs from the phone. */
class AndroidPlatform(private val app: Context) : PlatformServices {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    var activityRef: WeakReference<MainActivity>? = null
    private val activity: MainActivity? get() = activityRef?.get()

    override val isIos = false
    override val appVersion: String
        get() = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "" }.getOrDefault("")

    private fun start(i: Intent) {
        try { (activity ?: app).startActivity(if (activity == null) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) else i) }
        catch (_: ActivityNotFoundException) { toast("No app found for this") }
    }

    override fun shareText(text: String) =
        start(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))

    private fun decodeArgb(bytes: ByteArray, maxSide: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
            inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888
        })
        val scale = minOf(1f, maxSide.toFloat() / max(src.width, src.height))
        val out = if (scale < 1f) Bitmap.createScaledBitmap(src, (src.width * scale).toInt().coerceAtLeast(1), (src.height * scale).toInt().coerceAtLeast(1), true) else src
        return if (out.config == Bitmap.Config.ARGB_8888 && out.isMutable) out else out.copy(Bitmap.Config.ARGB_8888, true)
    }

    /** WebP keeps transparency and is small; PNG on older phones. */
    private fun encodeAlpha(b: Bitmap): ByteArray = ByteArrayOutputStream().use {
        if (Build.VERSION.SDK_INT >= 30) b.compress(Bitmap.CompressFormat.WEBP_LOSSY, 88, it) else b.compress(Bitmap.CompressFormat.PNG, 100, it)
        it.toByteArray()
    }

    /** Trims see-through margins around a cut-out. */
    private fun trim(b: Bitmap): Bitmap {
        var l = b.width; var t = b.height; var r = -1; var btm = -1
        val row = IntArray(b.width)
        for (y in 0 until b.height) {
            b.getPixels(row, 0, b.width, 0, y, b.width, 1)
            for (x in row.indices) if ((row[x] ushr 24) > 12) { if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; btm = y }
        }
        return if (r < 0) b else Bitmap.createBitmap(b, l, t, r - l + 1, btm - t + 1)
    }

    override fun alphaImage(bytes: ByteArray, maxSide: Int, clearBackground: Boolean): ByteArray? = runCatching {
        val b = decodeArgb(bytes, maxSide)
        if (clearBackground) {
            val w = b.width; val h = b.height
            val corners = listOf(b.getPixel(0, 0), b.getPixel(w - 1, 0), b.getPixel(0, h - 1), b.getPixel(w - 1, h - 1))
            fun ch(c: Int, s: Int) = (c shr s) and 0xff
            val opaque = corners.all { (it ushr 24) > 240 }
            val spread = listOf(16, 8, 0).maxOf { s -> corners.maxOf { ch(it, s) } - corners.minOf { ch(it, s) } }
            if (opaque && spread < 40) {
                // A plain background: make pixels close to it see-through, with soft edges.
                val bg = listOf(16, 8, 0).map { s -> corners.sumOf { ch(it, s) } / 4 }
                val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
                for (i in px.indices) {
                    val c = px[i]
                    val d = kotlin.math.sqrt(listOf(16, 8, 0).mapIndexed { k, s -> (ch(c, s) - bg[k]).let { it * it } }.sum().toDouble())
                    val a = (((d - 18) / 70.0).coerceIn(0.0, 1.0) * 255).toInt()
                    px[i] = (a shl 24) or (c and 0xffffff)
                }
                b.setPixels(px, 0, w, 0, 0, w, h)
                return@runCatching encodeAlpha(trim(b))
            }
        }
        encodeAlpha(b)
    }.getOrNull()

    private suspend fun <T> com.google.android.gms.tasks.Task<T>.await(): T =
        kotlinx.coroutines.suspendCancellableCoroutine { cont ->
            addOnSuccessListener { cont.resumeWith(Result.success(it)) }
            addOnFailureListener { cont.resumeWith(Result.failure(it)) }
        }

    override suspend fun cutOutPerson(bytes: ByteArray, maxSide: Int): ByteArray? {
        val b = decodeArgb(bytes, maxSide)
        val seg = com.google.mlkit.vision.segmentation.subject.SubjectSegmentation.getClient(
            com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
        // The background remover is a Google Play services module downloaded on first use (apps installed outside
        // the Play Store don't get it at install time). Ask for it and wait until it's ready.
        val installer = com.google.android.gms.common.moduleinstall.ModuleInstall.getClient(app)
        val ready = runCatching { installer.areModulesAvailable(seg).await().areModulesAvailable() }.getOrDefault(false)
        if (!ready) {
            val req = com.google.android.gms.common.moduleinstall.ModuleInstallRequest.newBuilder().addApi(seg).build()
            installer.installModules(req).await()
            // Wait (up to ~2 minutes) for the download to finish.
            var tries = 0
            while (tries++ < 60 && !runCatching { installer.areModulesAvailable(seg).await().areModulesAvailable() }.getOrDefault(false)) {
                kotlinx.coroutines.delay(2000)
            }
        }
        val result = seg.process(com.google.mlkit.vision.common.InputImage.fromBitmap(b, 0)).await()
        val fg = result.foregroundBitmap ?: return null
        return encodeAlpha(trim(fg))
    }

    override fun fitJpeg(bytes: ByteArray, maxSide: Int, quality: Int): ByteArray? = runCatching {
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val scale = minOf(1f, maxSide.toFloat() / max(src.width, src.height))
        val out = if (scale < 1f) Bitmap.createScaledBitmap(src, (src.width * scale).toInt().coerceAtLeast(1), (src.height * scale).toInt().coerceAtLeast(1), true) else src
        // Logos with see-through parts: put them on white so JPEG doesn't turn them black.
        val flat = Bitmap.createBitmap(out.width, out.height, Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(flat).apply { drawColor(android.graphics.Color.WHITE); drawBitmap(out, 0f, 0f, null) }
        ByteArrayOutputStream().use { flat.compress(Bitmap.CompressFormat.JPEG, quality, it); it.toByteArray() }
    }.getOrNull()

    override fun coverJpeg(bytes: ByteArray, width: Int, height: Int, quality: Int): ByteArray? = runCatching {
        val bmp = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                val longest = max(info.size.width, info.size.height)
                if (longest > width * 3) decoder.setTargetSampleSize(longest / (width * 2))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        // Crop the centre to the target shape, then scale.
        val target = width.toFloat() / height
        val (cw, ch) = if (bmp.width.toFloat() / bmp.height > target) ((bmp.height * target).toInt() to bmp.height) else (bmp.width to (bmp.width / target).toInt())
        val crop = Bitmap.createBitmap(bmp, (bmp.width - cw) / 2, (bmp.height - ch) / 2, cw, ch)
        val scaled = Bitmap.createScaledBitmap(crop, width, height, true)
        ByteArrayOutputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, quality, it); it.toByteArray() }
    }.getOrNull()

    override fun shareFileTo(path: String, mime: String, text: String?, app: com.biblewordings.app.platform.ShareTarget) {
        val uri = FileProvider.getUriForFile(this.app, this.app.packageName + ".files", File(path))
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .setPackage(app.androidPackage)
        if (text != null) send.putExtra(Intent.EXTRA_TEXT, text)
        // Not installed: use the normal share menu instead.
        if (send.resolveActivity(this.app.packageManager) != null) start(send) else shareFile(path, mime, text)
    }

    override fun shareFile(path: String, mime: String, text: String?) {
        val uri = FileProvider.getUriForFile(app, app.packageName + ".files", File(path))
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (text != null) send.putExtra(Intent.EXTRA_TEXT, text)
        start(Intent.createChooser(send, null))
    }

    override fun openUrl(url: String) = start(Intent(if (url.startsWith("mailto:")) Intent.ACTION_SENDTO else Intent.ACTION_VIEW, Uri.parse(url)))

    override fun toast(message: String) {
        scope.launch(Dispatchers.Main) { Toast.makeText(app, message, Toast.LENGTH_SHORT).show() }
    }

    override fun syncReminders() { scope.launch { Scheduler.syncAll(app, Prefs().current()) } }
    override fun exactRemindersAllowed(): Boolean = Scheduler.exactAllowed(app)
    override fun openExactReminderSettings() {
        if (android.os.Build.VERSION.SDK_INT >= 31) runCatching {
            app.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + app.packageName))
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    override fun updateWidget() = VerseWidget.updateAsync(app)

    // ---- lock ----
    override fun canUseAppLock(): Boolean =
        BiometricManager.from(app).canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL) == BiometricManager.BIOMETRIC_SUCCESS

    override fun authenticate(title: String, subtitle: String, onResult: (Boolean) -> Unit) {
        val act = activity ?: return onResult(false)
        val prompt = BiometricPrompt(act, ContextCompat.getMainExecutor(act), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true)
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // The phone no longer has a fingerprint or screen lock: don't lock the user out of their own app.
                if (errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS || errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT ||
                    errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE || errorCode == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL
                ) { toast(errString.toString()); onResult(true) }
            }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle(subtitle)
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL).build())
    }

    // ---- calendar & location ----
    private val rruleDays = listOf("MO", "TU", "WE", "TH", "FR", "SA", "SU")
    override fun addToCalendar(title: String, location: String, beginMillis: Long, weeklyDays: List<Int>) {
        val i = Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, beginMillis)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, beginMillis + 90 * 60_000L)
            .putExtra(CalendarContract.Events.TITLE, title)
            .putExtra(CalendarContract.Events.EVENT_LOCATION, location)
        if (weeklyDays.isNotEmpty()) i.putExtra(CalendarContract.Events.RRULE, "FREQ=WEEKLY;BYDAY=" + weeklyDays.joinToString(",") { rruleDays[it - 1] })
        start(i)
    }

    override fun requestLocation(onResult: (Double?, Double?) -> Unit) {
        val granted = ContextCompat.checkSelfPermission(app, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (granted) fetchLocation(onResult)
        else activity?.askLocation { ok -> if (ok) fetchLocation(onResult) else onResult(null, null) } ?: onResult(null, null)
    }

    @SuppressLint("MissingPermission")
    private fun fetchLocation(onResult: (Double?, Double?) -> Unit) {
        val lm = app.getSystemService(LocationManager::class.java)
        val provider = when {
            lm == null -> null
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            else -> null
        }
        if (lm == null || provider == null) return onResult(null, null)
        LocationManagerCompat.getCurrentLocation(lm, provider, android.os.CancellationSignal(), ContextCompat.getMainExecutor(app)) { loc ->
            onResult(loc?.latitude, loc?.longitude)
        }
    }

    // ---- files & pictures (activity launchers) ----
    override fun pickImage(onResult: (ByteArray?) -> Unit) { activity?.pickImage(onResult) ?: onResult(null) }
    override fun takePhoto(onResult: (ByteArray?) -> Unit) { activity?.takePhoto(onResult) ?: onResult(null) }
    override fun saveFile(suggestedName: String, mime: String, bytes: ByteArray, onDone: (Boolean) -> Unit) {
        activity?.saveFile(suggestedName, mime, bytes, onDone) ?: onDone(false)
    }
    override fun openFile(onResult: (ByteArray?) -> Unit) { activity?.openFile(onResult) ?: onResult(null) }

    override fun encodePng(image: ImageBitmap): ByteArray =
        ByteArrayOutputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it); it.toByteArray() }

    override fun decodeImage(bytes: ByteArray): ImageBitmap? =
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull()

    override fun squareJpeg(bytes: ByteArray, size: Int): ByteArray? = runCatching {
        val bmp = if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(bytes))) { decoder, info, _ ->
                val longest = max(info.size.width, info.size.height)
                if (longest > size * 3) decoder.setTargetSampleSize(longest / (size * 2))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val side = min(bmp.width, bmp.height)
        val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, size, size, true)
        ByteArrayOutputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it); it.toByteArray() }
    }.getOrNull()

    /** A4 PDF, drawn line by line with a new page whenever the next line would not fit. */
    override fun writeNotesPdf(path: String, title: String, entries: List<PdfEntry>): Boolean = runCatching {
        val pageW = 595; val pageH = 842; val margin = 48f; val width = (pageW - 2 * margin).toInt()
        val doc = PdfDocument()
        val head = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 13f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(27, 111, 168) }
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f; color = Color.rgb(30, 30, 30) }
        val big = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(30, 30, 30) }
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        fun newPage() {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            y = margin
        }
        fun block(text: String, paint: TextPaint, after: Float) {
            if (text.isEmpty()) return
            val l = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.2f).build()
            for (i in 0 until l.lineCount) {
                val lh = (l.getLineBottom(i) - l.getLineTop(i)).toFloat()
                if (y + lh > pageH - margin) newPage()
                val line = text.substring(l.getLineStart(i), l.getLineEnd(i)).trimEnd('\n')
                page!!.canvas.drawText(line, margin, y - l.getLineTop(i) + l.getLineBaseline(i), paint)
                y += lh
            }
            y += after
        }
        newPage()
        block(title, big, 6f)
        block("Bible Wordings · ${entries.size}", body, 18f)
        entries.forEach { e -> block(e.heading, head, 4f); block(e.body, body, 16f) }
        page?.let { doc.finishPage(it) }
        File(path).outputStream().use { doc.writeTo(it) }
        doc.close()
        true
    }.getOrDefault(false)

    override fun exitApp() { activity?.finish() }

    // ---- Audio: read aloud + soft music ----
    private var tts: android.speech.tts.TextToSpeech? = null
    private var ttsReady = false
    private val ttsQueue = mutableListOf<() -> Unit>()
    private val ttsDone = java.util.concurrent.ConcurrentHashMap<String, (Boolean) -> Unit>()
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    private fun withTts(block: () -> Unit) {
        if (ttsReady) { block(); return }
        ttsQueue += block
        if (tts != null) return
        tts = android.speech.tts.TextToSpeech(app) { status ->
            main.post {
                if (status != android.speech.tts.TextToSpeech.SUCCESS) { tts = null; ttsQueue.clear(); return@post }
                ttsReady = true
                tts?.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { id?.let { ttsDone.remove(it) }?.let { cb -> main.post { cb(true) } } }
                    @Deprecated("old API") override fun onError(id: String?) { id?.let { ttsDone.remove(it) }?.let { cb -> main.post { cb(false) } } }
                    override fun onStop(id: String?, interrupted: Boolean) { id?.let { ttsDone.remove(it) } }
                })
                ttsQueue.toList().also { ttsQueue.clear() }.forEach { it() }
            }
        }
    }

    override fun speak(text: String, lang: String, rate: Float, pitch: Float, voice: String?, onDone: (Boolean) -> Unit) {
        withTts {
            val t = tts ?: return@withTts onDone(false)
            val chosen = voice?.let { id -> runCatching { t.voices?.firstOrNull { it.name == id } }.getOrNull() }
            if (chosen != null && runCatching { t.setVoice(chosen) }.getOrDefault(-1) == android.speech.tts.TextToSpeech.SUCCESS) {
                // voice set
            } else {
                val locale = if (lang == "ta") java.util.Locale("ta", "IN") else java.util.Locale.getDefault().takeIf { it.language == "en" } ?: java.util.Locale.US
                val ok = t.setLanguage(locale)
                if (ok == android.speech.tts.TextToSpeech.LANG_MISSING_DATA || ok == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) {
                    onDone(false); return@withTts
                }
                // A voice picked earlier can stick; go back to this language's own default voice.
                runCatching {
                    val def = t.defaultVoice?.takeIf { it.locale.language == locale.language }
                    if (def != null) t.setVoice(def)
                    else {
                        t.voices?.filter { it.locale.language == locale.language && !it.isNetworkConnectionRequired }
                            ?.minByOrNull { if (it.locale.country == locale.country) 0 else 1 }?.let { t.setVoice(it) }
                    }
                }
            }
            t.setSpeechRate((if (lang == "ta") 0.9f else 0.95f) * rate)
            t.setPitch(pitch)
            val id = "u" + System.nanoTime()
            ttsDone[id] = onDone
            t.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, id)
        }
        if (tts == null && !ttsReady && ttsQueue.isEmpty()) onDone(false)
    }

    override fun stopSpeaking() { ttsDone.clear(); tts?.stop() }

    override fun voices(lang: String, onResult: (List<com.biblewordings.app.platform.VoiceInfo>) -> Unit) {
        withTts {
            val list = runCatching { tts?.voices.orEmpty() }.getOrDefault(emptySet())
                .filter { v ->
                    v.locale.language == lang && !v.features.orEmpty().contains(android.speech.tts.TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) &&
                        (lang == "ta" || v.locale.country in setOf("IN", "US", "GB", "AU", "SG"))
                }
                .sortedWith(compareBy({ it.isNetworkConnectionRequired }, { it.locale.country != "IN" }, { it.name }))
                .map { v ->
                    com.biblewordings.app.platform.VoiceInfo(v.name, v.locale.displayCountry.ifBlank { v.locale.country }, guessGender(v), v.isNetworkConnectionRequired)
                }
            onResult(list)
        }
    }

    /** Phones rarely say a voice's gender; these are the known names of Google and Samsung voices. */
    private fun guessGender(v: android.speech.tts.Voice): String? {
        val n = v.name.lowercase()
        v.features.orEmpty().forEach { f -> if (f.contains("female")) return "f" else if (f.contains("male")) return "m" }
        if ("female" in n) return "f"
        if ("male" in n) return "m"
        Regex("smt([fm])\\d").find(n)?.let { return it.groupValues[1] }
        val code = Regex("-x-([a-z]{3})").find(n)?.groupValues?.get(1) ?: return null
        val female = setOf("iob", "iog", "sfg", "tpc", "tpf", "gba", "gbc", "gbg", "ahp", "cxx", "ene", "aua", "auc")
        val male = setOf("iol", "iom", "tpd", "gbb", "gbd", "rjs", "mym", "aub", "aud")
        return when (code) { in female -> "f"; in male -> "m"; else -> null }
    }

    override fun openVoiceSettings() {
        runCatching { app.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { runCatching { app.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    }

    private val players = mutableMapOf<String, android.media.MediaPlayer>()

    override fun playSound(path: String, channel: String, loop: Boolean, volume: Float) {
        main.post {
            stopSoundNow(channel)
            runCatching {
                val p = android.media.MediaPlayer()
                p.setAudioAttributes(android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
                p.setDataSource(path)
                p.isLooping = loop
                p.setVolume(volume, volume)
                p.setOnCompletionListener { if (!loop) { it.release(); if (players[channel] === it) players.remove(channel) } }
                p.prepare()
                p.start()
                players[channel] = p
            }
        }
    }

    private fun stopSoundNow(channel: String) {
        players.remove(channel)?.let { runCatching { it.stop() }; it.release() }
    }

    override fun stopSound(channel: String) { main.post { stopSoundNow(channel) } }

    override fun keepScreenOn(on: Boolean) {
        val w = activity?.window ?: return
        main.post {
            if (on) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    override fun requestCallPermissions(video: Boolean, onResult: (Boolean) -> Unit) {
        val need = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (video) add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        val missing = need.filter { ContextCompat.checkSelfPermission(app, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) return onResult(true)
        val act = activity ?: return onResult(false)
        act.askPermissions(missing.toTypedArray()) {
            // Bluetooth is optional (headsets); the call needs the microphone, and the camera for video.
            onResult(need.filter { it != Manifest.permission.BLUETOOTH_CONNECT }
                .all { p -> ContextCompat.checkSelfPermission(app, p) == PackageManager.PERMISSION_GRANTED })
        }
    }

    @Composable
    override fun CallView(
        appId: String, channel: String, title: String, participant: Int, video: Boolean,
        names: Map<Int, String>, myName: String, canEndForAll: Boolean,
        onLeave: () -> Unit, onEndForAll: () -> Unit,
        versePicker: @Composable (onPick: (ref: String, text: String) -> Unit, onDismiss: () -> Unit) -> Unit,
    ) = com.biblewordings.app.call.AgoraCallScreen(appId, channel, title, participant, video, names, myName, canEndForAll, onLeave, onEndForAll, versePicker)

    override fun syncCommunityChecks(enabled: Boolean) {
        com.biblewordings.app.notify.CommunityWorker.schedule(app, enabled)
        if (enabled) com.biblewordings.app.notify.Push.sync(app)
    }

    /** Google sign-in through Android's Credential Manager; returns a Google ID token. */
    override fun googleSignIn(webClientId: String, onResult: (String?, String?) -> Unit) {
        val act = activity ?: return onResult(null, null)
        val request = androidx.credentials.GetCredentialRequest.Builder()
            .addCredentialOption(com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption.Builder(webClientId).build())
            .build()
        scope.launch(Dispatchers.Main) {
            try {
                val cred = androidx.credentials.CredentialManager.create(act).getCredential(act, request).credential
                if (cred is androidx.credentials.CustomCredential &&
                    cred.type == com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) onResult(com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.createFrom(cred.data).idToken, null)
                else onResult(null, "Google sign-in returned an unexpected account type")
            } catch (_: androidx.credentials.exceptions.GetCredentialCancellationException) {
                onResult(null, null)
            } catch (e: androidx.credentials.exceptions.GetCredentialException) {
                onResult(null, e.message ?: "Google sign-in failed")
            }
        }
    }

    // ---- native UI pieces ----
    @Composable
    override fun BackHandler(enabled: Boolean, onBack: () -> Unit) = androidx.activity.compose.BackHandler(enabled, onBack)

    @Composable
    override fun Immersive(on: Boolean) {
        val view = LocalView.current
        DisposableEffect(on) {
            val window = (view.parent as? DialogWindowProvider)?.window ?: (view.context as? Activity)?.window ?: activity?.window
            val ctrl = window?.let { WindowCompat.getInsetsController(it, view) }
            if (on) {
                ctrl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                ctrl?.hide(WindowInsetsCompat.Type.systemBars())
            } else ctrl?.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = on
            onDispose { ctrl?.show(WindowInsetsCompat.Type.systemBars()); view.keepScreenOn = false }
        }
    }

    /** YouTube's official IFrame player (android-youtube-player 13); fullscreen opens in a landscape dialog. */
    @Composable
    override fun VideoPlayer(id: String, modifier: Modifier, onError: () -> Unit) {
        val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
        var fsView by remember { mutableStateOf<View?>(null) }
        var fsExit by remember { mutableStateOf<(() -> Unit)?>(null) }
        AndroidView(
            factory = { ctx ->
                YouTubePlayerView(ctx).apply {
                    enableAutomaticInitialization = false
                    lifecycleOwner.lifecycle.addObserver(this)
                    addFullscreenListener(object : FullscreenListener {
                        override fun onEnterFullscreen(fullscreenView: View, exitFullscreen: () -> Unit) { fsView = fullscreenView; fsExit = exitFullscreen }
                        override fun onExitFullscreen() { fsView = null; fsExit = null }
                    })
                    val options = IFramePlayerOptions.Builder(ctx).controls(1).fullscreen(1).rel(0).ivLoadPolicy(3).build()
                    initialize(object : AbstractYouTubePlayerListener() {
                        override fun onReady(youTubePlayer: YouTubePlayer) { youTubePlayer.loadVideo(id, 0f) }
                        override fun onError(youTubePlayer: YouTubePlayer, error: PlayerConstants.PlayerError) { onError() }
                    }, options)
                }
            },
            onRelease = { v -> lifecycleOwner.lifecycle.removeObserver(v); v.release() },
            modifier = modifier,
        )
        val full = fsView
        if (full != null) {
            Dialog(
                onDismissRequest = { fsExit?.invoke() },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
            ) {
                Immersive(true)
                DisposableEffect(full) {
                    val act = activity
                    act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    onDispose { act?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
                }
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
                    key(full) { AndroidView(factory = { (full.parent as? android.view.ViewGroup)?.removeView(full); full }, modifier = Modifier.fillMaxSize()) }
                }
            }
        }
    }
}
