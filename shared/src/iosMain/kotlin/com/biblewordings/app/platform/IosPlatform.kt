package com.biblewordings.app.platform

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.cinterop.ExperimentalForeignApi
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import platform.Foundation.NSBundle
import platform.Foundation.NSURL
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import kotlin.math.min

/** iPhone implementation of the platform services. Stage 2: core pieces; the rest arrives in stage 3. */
@OptIn(ExperimentalForeignApi::class)
class IosPlatform : PlatformServices {
    override val isIos = true
    override val appVersion: String
        get() = (NSBundle.mainBundle.infoDictionary?.get("CFBundleShortVersionString") as? String) ?: ""

    private fun topController(): UIViewController? {
        val scene = UIApplication.sharedApplication.connectedScenes.firstOrNull { it is UIWindowScene } as? UIWindowScene
        val window = scene?.windows?.firstOrNull { (it as UIWindow).isKeyWindow() } as? UIWindow
            ?: scene?.windows?.firstOrNull() as? UIWindow
        var vc = window?.rootViewController
        while (vc?.presentedViewController != null) vc = vc.presentedViewController
        return vc
    }

    private fun present(items: List<Any>) {
        val vc = topController() ?: return
        val sheet = UIActivityViewController(activityItems = items, applicationActivities = null)
        vc.presentViewController(sheet, animated = true, completion = null)
    }

    override fun shareText(text: String) = present(listOf(text))

    override fun shareFile(path: String, mime: String, text: String?) {
        val url = NSURL.fileURLWithPath(path)
        present(if (text != null) listOf(url, text) else listOf(url))
    }

    override fun openUrl(url: String) {
        val u = NSURL.URLWithString(url) ?: return
        UIApplication.sharedApplication.openURL(u, options = emptyMap<Any?, Any>(), completionHandler = null)
    }

    override fun toast(message: String) { println("[toast] $message") }

    override fun syncReminders() {}
    override fun updateWidget() {}

    override fun canUseAppLock() = false
    override fun authenticate(title: String, subtitle: String, onResult: (Boolean) -> Unit) = onResult(true)

    override fun addToCalendar(title: String, location: String, beginMillis: Long, weeklyDays: List<Int>) {}
    override fun requestLocation(onResult: (Double?, Double?) -> Unit) = onResult(null, null)
    override fun pickImage(onResult: (ByteArray?) -> Unit) = onResult(null)
    override fun takePhoto(onResult: (ByteArray?) -> Unit) = onResult(null)
    override fun saveFile(suggestedName: String, mime: String, bytes: ByteArray, onDone: (Boolean) -> Unit) = onDone(false)
    override fun openFile(onResult: (ByteArray?) -> Unit) = onResult(null)

    override fun encodePng(image: ImageBitmap): ByteArray =
        Image.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes ?: ByteArray(0)

    override fun decodeImage(bytes: ByteArray): ImageBitmap? =
        runCatching { Image.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()

    override fun squareJpeg(bytes: ByteArray, size: Int): ByteArray? = runCatching {
        val img = Image.makeFromEncoded(bytes)
        val side = min(img.width, img.height).toFloat()
        val src = Rect.makeXYWH((img.width - side) / 2f, (img.height - side) / 2f, side, side)
        val surface = Surface.makeRasterN32Premul(size, size)
        surface.canvas.drawImageRect(img, src, Rect.makeWH(size.toFloat(), size.toFloat()))
        surface.makeImageSnapshot().encodeToData(EncodedImageFormat.JPEG, 88)?.bytes
    }.getOrNull()

    override fun writeNotesPdf(path: String, title: String, entries: List<PdfEntry>) = false

    override fun exitApp() {}

    @Composable
    override fun VideoPlayer(id: String, modifier: Modifier, onError: () -> Unit) {
        // Stage 3 adds the in-app player; for now the screen offers "Watch on YouTube".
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
        // In-app calls on iPhone come with the iPhone release; meeting links already work.
        androidx.compose.foundation.layout.Column(
            Modifier.background(Color.Black).padding(24.dp),
        ) {
            androidx.compose.material3.Text("Calls inside the app are coming to iPhone soon.", color = Color.White)
            androidx.compose.material3.TextButton(onClick = onLeave) { androidx.compose.material3.Text("Close") }
        }
    }

    @Composable override fun Immersive(on: Boolean) {}
    @Composable override fun BackHandler(enabled: Boolean, onBack: () -> Unit) {}
}
