package com.biblewordings.app

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import com.biblewordings.app.notify.Notifications
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.ui.AppLock
import com.biblewordings.app.ui.AppNav
import com.biblewordings.app.ui.BibleWordingsApp
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference

/** Hosts the shared app and provides the activity-only pieces (pickers, permissions) to [AndroidPlatform]. */
class MainActivity : FragmentActivity() {

    private var onImage: ((ByteArray?) -> Unit)? = null
    private var onPhoto: ((ByteArray?) -> Unit)? = null
    private var onOpen: ((ByteArray?) -> Unit)? = null
    private var onSave: ((Boolean) -> Unit)? = null
    private var pendingSave: ByteArray? = null
    private var onLocation: ((Boolean) -> Unit)? = null

    private fun readUri(uri: Uri?): ByteArray? = uri?.let { u -> runCatching { contentResolver.openInputStream(u)?.use { it.readBytes() } }.getOrNull() }

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        onImage?.invoke(readUri(uri)); onImage = null
    }
    private val takePhotoLauncher = registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bmp ->
        onPhoto?.invoke(bmp?.let { b -> ByteArrayOutputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 92, it); it.toByteArray() } }); onPhoto = null
    }
    private val openFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        onOpen?.invoke(readUri(uri)); onOpen = null
    }
    private val saveFileLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val bytes = pendingSave; pendingSave = null
        val ok = uri != null && bytes != null && runCatching { contentResolver.openOutputStream(uri)?.use { it.write(bytes) } != null }.getOrDefault(false)
        onSave?.invoke(ok); onSave = null
    }
    private val locationLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        onLocation?.invoke(res.values.any { it }); onLocation = null
    }

    private var onPermissions: ((Map<String, Boolean>) -> Unit)? = null
    private val permissionsLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        onPermissions?.invoke(res); onPermissions = null
    }
    fun askPermissions(perms: Array<String>, cb: (Map<String, Boolean>) -> Unit) { onPermissions = cb; permissionsLauncher.launch(perms) }

    fun pickImage(cb: (ByteArray?) -> Unit) { onImage = cb; pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    fun takePhoto(cb: (ByteArray?) -> Unit) {
        onPhoto = cb
        try { takePhotoLauncher.launch(null) } catch (_: android.content.ActivityNotFoundException) { onPhoto = null; cb(null) }
    }
    fun openFile(cb: (ByteArray?) -> Unit) { onOpen = cb; openFileLauncher.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
    fun saveFile(name: String, @Suppress("UNUSED_PARAMETER") mime: String, bytes: ByteArray, cb: (Boolean) -> Unit) {
        onSave = cb; pendingSave = bytes; saveFileLauncher.launch(name)
    }
    fun askLocation(cb: (Boolean) -> Unit) {
        onLocation = cb
        locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val platform = Platform.services as AndroidPlatform
        platform.activityRef = WeakReference(this)
        if (savedInstanceState?.getBoolean(KEY_UNLOCKED) == true) AppLock.unlocked = true
        AppNav.openTab = intent.getIntExtra(Notifications.EXTRA_OPEN_TAB, 0)
        takeShare(intent)
        if (Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(this)) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { BibleWordingsApp(platform) }
    }

    override fun onStop() { super.onStop(); AppLock.onStop() }
    override fun onStart() { super.onStart(); AppLock.onStart() }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_UNLOCKED, AppLock.unlocked)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        AppNav.openTab = intent.getIntExtra(Notifications.EXTRA_OPEN_TAB, AppNav.openTab)
        takeShare(intent)
    }

    companion object { private const val KEY_UNLOCKED = "unlocked" }

    /** "Share" on the church's verse-of-the-day notification: open the share dialog with that verse. */
    private fun takeShare(intent: Intent) {
        val text = intent.getStringExtra(Notifications.EXTRA_SHARE_TEXT) ?: return
        com.biblewordings.app.ui.PendingShare.verse.value = com.biblewordings.app.ui.PendingShare.Verse(
            text, intent.getStringExtra(Notifications.EXTRA_SHARE_REF).orEmpty(),
            intent.getBooleanExtra(Notifications.EXTRA_SHARE_TAMIL, false),
            intent.getStringExtra(Notifications.EXTRA_SHARE_CHURCH).orEmpty(),
        )
        intent.removeExtra(Notifications.EXTRA_SHARE_TEXT)
    }
}
