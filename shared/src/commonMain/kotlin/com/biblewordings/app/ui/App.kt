package com.biblewordings.app.ui

import com.biblewordings.app.data.pick
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.biblewordings.app.data.AppData
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.data.Settings
import com.biblewordings.app.platform.LocalPlatform
import com.biblewordings.app.platform.PlatformServices
import com.biblewordings.app.platform.Time

/** App-lock state shared by both platforms. The platform calls [onStop]/[onStart] as the app leaves/returns. */
object AppLock {
    var unlocked by mutableStateOf(false)
    private var stoppedAt = 0L
    fun onStop() { stoppedAt = Time.nowMillis() }
    /** Lock again after a minute in the background. */
    fun onStart() { if (stoppedAt > 0 && Time.nowMillis() - stoppedAt > 60_000) unlocked = false }
}

/** Which tab to show; set by a notification tap. */
object AppNav {
    var openTab by mutableIntStateOf(0)
}

/** The whole app: loads bundled data, plays the opening animation, asks for the app lock, then shows the tabs. */
@Composable
fun BibleWordingsApp(platform: PlatformServices) {
    CompositionLocalProvider(LocalPlatform provides platform) {
        BibleTheme {
            var ready by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { AppData.load(); ready = true }
            var intro by rememberSaveable { mutableStateOf(true) }
            val prefs = remember { Prefs() }
            val s: Settings? by prefs.settings.collectAsState(initial = null)
            Box(Modifier.fillMaxSize()) {
                val settings = s
                if (settings != null && ready) {
                    if (settings.lockEnabled && !AppLock.unlocked) {
                        val lg = settings.lang; val ta = lg == Lang.TA
                        LockScreen(settings.lang, autoPrompt = !intro) {
                            platform.authenticate(
                                pick(lg, "Unlock Bible Wordings", "Bible Wordings-ஐத் திற"),
                                pick(lg, "Fingerprint, face or screen lock", "கைரேகை / முகம் அல்லது திரைப் பூட்டு"),
                            ) { ok -> if (ok) AppLock.unlocked = true }
                        }
                    } else {
                        AppRoot(initialTab = AppNav.openTab)
                        CallHost(settings)
                        // "Share / Post" from the church's verse-of-the-day notification.
                        val pending by PendingShare.verse.collectAsState()
                        pending?.let { v ->
                            ShareVerseDialog(v.text, v.ref, v.tamil, com.biblewordings.app.data.Scene.SUNRISE, v.churchId) { PendingShare.verse.value = null }
                        }
                    }
                }
                if (intro) IntroAnimation(onDone = { intro = false })
            }
        }
    }
}
