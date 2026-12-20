package com.biblewordings.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

/** One entry in an exported notes PDF. */
data class PdfEntry(val heading: String, val body: String)

/**
 * Everything that differs between Android and iPhone. Each platform provides one implementation;
 * the shared screens call it through [LocalPlatform] (UI) or [Platform.services] (background code).
 */
interface PlatformServices {
    val isIos: Boolean
    val appVersion: String

    // Sharing and links
    fun shareText(text: String)
    fun shareFile(path: String, mime: String, text: String? = null)
    fun openUrl(url: String)
    fun toast(message: String)

    // Reminders, widget
    fun syncReminders()

    /** Whether reminders can ring on the exact minute (Android 12+ lets people turn this off). */
    fun exactRemindersAllowed(): Boolean = true
    /** Opens the phone setting that allows exact-time reminders. */
    fun openExactReminderSettings() {}
    fun updateWidget()

    // Device features
    fun canUseAppLock(): Boolean
    fun authenticate(title: String, subtitle: String, onResult: (Boolean) -> Unit)
    fun addToCalendar(title: String, location: String, beginMillis: Long, weeklyDays: List<Int>)
    fun requestLocation(onResult: (lat: Double?, lng: Double?) -> Unit)
    fun pickImage(onResult: (ByteArray?) -> Unit)
    fun takePhoto(onResult: (ByteArray?) -> Unit)
    fun saveFile(suggestedName: String, mime: String, bytes: ByteArray, onDone: (Boolean) -> Unit)
    fun openFile(onResult: (ByteArray?) -> Unit)

    // Images and documents
    fun encodePng(image: ImageBitmap): ByteArray
    fun squareJpeg(bytes: ByteArray, size: Int): ByteArray?

    /** Shrinks a picture to fit inside [maxSide]×[maxSide], keeping its shape (no cropping), as JPEG. */
    fun fitJpeg(bytes: ByteArray, maxSide: Int, quality: Int = 90): ByteArray? = squareJpeg(bytes, maxSide)

    /**
     * Shrinks a picture to fit [maxSide], keeping see-through parts (saved as WebP/PNG).
     * [clearBackground]: a plain background around a logo (e.g. white or cream) becomes see-through.
     */
    fun alphaImage(bytes: ByteArray, maxSide: Int, clearBackground: Boolean = false): ByteArray? = fitJpeg(bytes, maxSide)

    /** Cuts the person/people out of a photo (background removed), or null if this phone can't. */
    suspend fun cutOutPerson(bytes: ByteArray, maxSide: Int): ByteArray? = null

    /** Crops a photo to fill [width]×[height] (centre) and saves it as JPEG at [quality]. */
    fun coverJpeg(bytes: ByteArray, width: Int, height: Int, quality: Int = 82): ByteArray? = squareJpeg(bytes, width)

    /** Shares a file straight to an app (Instagram, WhatsApp); falls back to the normal share menu. */
    fun shareFileTo(path: String, mime: String, text: String?, app: ShareTarget) = shareFile(path, mime, text)
    fun decodeImage(bytes: ByteArray): ImageBitmap?
    fun writeNotesPdf(path: String, title: String, entries: List<PdfEntry>): Boolean

    fun exitApp()

    /** Google sign-in: gives a Google ID token for [webClientId], or null with a reason. */
    fun googleSignIn(webClientId: String, onResult: (idToken: String?, error: String?) -> Unit) =
        onResult(null, "Google sign-in is not available on this device yet")

    /** Asks for the microphone (and camera for video) before a call. */
    fun requestCallPermissions(video: Boolean, onResult: (Boolean) -> Unit) = onResult(false)

    /**
     * The live call itself (video tiles or voice avatars, plus mute / camera / speaker / leave).
     * [participant] is this person's id in the call; [names] maps others' ids to names.
     */
    @Composable
    fun CallView(
        appId: String, channel: String, title: String, participant: Int, video: Boolean,
        names: Map<Int, String>, myName: String, canEndForAll: Boolean,
        onLeave: () -> Unit, onEndForAll: () -> Unit,
        versePicker: @Composable (onPick: (ref: String, text: String) -> Unit, onDismiss: () -> Unit) -> Unit,
    )

    // Audio
    /**
     * Reads [text] aloud in [lang] ("en" / "ta"). [onDone] runs when it finishes (true) or
     * could not speak, e.g. no voice for that language (false).
     */
    fun speak(text: String, lang: String, rate: Float = 1f, pitch: Float = 1f, voice: String? = null, onDone: (Boolean) -> Unit) = onDone(false)
    /** Reading voices installed for [lang] ("en" / "ta"). */
    fun voices(lang: String, onResult: (List<VoiceInfo>) -> Unit) = onResult(emptyList())
    fun stopSpeaking() {}
    /** Opens the phone's text-to-speech settings (to install a Tamil voice). */
    fun openVoiceSettings() {}
    /** Plays an audio file from app storage; [loop] for background music. Replaces any sound playing on [channel]. */
    fun playSound(path: String, channel: String, loop: Boolean, volume: Float = 1f) {}
    fun stopSound(channel: String) {}
    /** Keeps the screen awake (prayer timer, read-aloud). */
    fun keepScreenOn(on: Boolean) {}

    /** Turns background checks for church news on or off. */
    fun syncCommunityChecks(enabled: Boolean) {}

    // UI pieces that must be native
    @Composable fun VideoPlayer(id: String, modifier: Modifier, onError: () -> Unit)
    @Composable fun Immersive(on: Boolean)
    @Composable fun BackHandler(enabled: Boolean, onBack: () -> Unit)
}

val LocalPlatform = staticCompositionLocalOf<PlatformServices> { error("PlatformServices not provided") }

/** For code outside composition (repositories, background jobs). Set at startup. */
object Platform {
    lateinit var services: PlatformServices
}

/** A text-to-speech voice. [gender] is "f", "m" or null when the phone doesn't say. */
data class VoiceInfo(val id: String, val region: String, val gender: String?, val online: Boolean)

/** Apps a verse card can be posted to directly. */
enum class ShareTarget(val androidPackage: String) { INSTAGRAM("com.instagram.android"), WHATSAPP("com.whatsapp"), WHATSAPP_BUSINESS("com.whatsapp.w4b") }
