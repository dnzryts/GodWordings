package com.biblewordings.shared

import androidx.compose.ui.window.ComposeUIViewController
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.IosPlatform
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.platform.fileSystem
import com.biblewordings.app.ui.AppLock
import com.biblewordings.app.ui.BibleWordingsApp
import okio.Path.Companion.toPath
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask

private val platformServices by lazy {
    val base = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String
    val dir = "$base/BibleWordings"
    fileSystem.createDirectories(dir.toPath())
    AppFiles.dir = dir
    IosPlatform().also { Platform.services = it }
}

/** Entry point the iPhone app's SwiftUI shell hosts. */
fun MainViewController() = ComposeUIViewController { BibleWordingsApp(platformServices) }

/** Called by the iPhone app when it goes to / returns from the background (for the app lock). */
fun appDidEnterBackground() = AppLock.onStop()
fun appWillEnterForeground() = AppLock.onStart()
