package com.biblewordings.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.data.Settings
import com.biblewordings.app.notify.Notifications
import com.biblewordings.app.ui.AppRoot
import com.biblewordings.app.ui.BibleTheme
import com.biblewordings.app.ui.IntroAnimation
import com.biblewordings.app.ui.LockScreen

class MainActivity : FragmentActivity() {
    private var openTab by mutableIntStateOf(0)
    private var unlocked by mutableStateOf(false)
    private var stoppedAt = 0L
    private var lang = Lang.EN

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* reminders work once granted */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        unlocked = savedInstanceState?.getBoolean(KEY_UNLOCKED) ?: false
        openTab = intent.getIntExtra(Notifications.EXTRA_OPEN_TAB, 0)
        if (Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(this)) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val prefs = Prefs(applicationContext)
        setContent {
            BibleTheme {
                var intro by rememberSaveable { mutableStateOf(savedInstanceState == null) }
                val s: Settings? by prefs.settings.collectAsState(initial = null)
                Box(Modifier.fillMaxSize()) {
                    val settings = s
                    if (settings != null) {
                        lang = settings.lang
                        if (settings.lockEnabled && !unlocked) LockScreen(settings.lang, autoPrompt = !intro) { authenticate() }
                        else AppRoot(initialTab = openTab)
                    }
                    if (intro) IntroAnimation(onDone = { intro = false })
                }
            }
        }
    }

    private fun authenticate() {
        val ta = lang == Lang.TA
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                unlocked = true
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // The phone no longer has a fingerprint or screen lock: don't lock the user out of their own app.
                if (errorCode == BiometricPrompt.ERROR_NO_BIOMETRICS || errorCode == BiometricPrompt.ERROR_HW_NOT_PRESENT ||
                    errorCode == BiometricPrompt.ERROR_HW_UNAVAILABLE || errorCode == BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL
                ) {
                    unlocked = true
                    Toast.makeText(this@MainActivity, errString, Toast.LENGTH_LONG).show()
                }
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (ta) "Bible Wordings-ஐத் திற" else "Unlock Bible Wordings")
            .setSubtitle(if (ta) "கைரேகை அல்லது திரைப் பூட்டு" else "Fingerprint or screen lock")
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(info)
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    override fun onStart() {
        super.onStart()
        // Lock again after a minute in the background.
        if (stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > LOCK_AFTER_MS) unlocked = false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_UNLOCKED, unlocked)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openTab = intent.getIntExtra(Notifications.EXTRA_OPEN_TAB, openTab)
    }

    companion object {
        private const val KEY_UNLOCKED = "unlocked"
        private const val LOCK_AFTER_MS = 60_000L
    }
}
