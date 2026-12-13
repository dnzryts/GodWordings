package com.biblewordings.app

import android.app.Application
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.notify.Notifications
import com.biblewordings.app.notify.Scheduler
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BibleApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        // Same folder the app always used, so existing notes, highlights and settings carry over.
        AppFiles.dir = filesDir.absolutePath
        Platform.services = AndroidPlatform(this)
        Notifications.createChannels(this)
        com.biblewordings.app.notify.Push.init(this)
        appScope.launch { Scheduler.syncAll(this@BibleApp, Prefs().current()) }
        com.biblewordings.app.widget.VerseWidget.updateAsync(this)
        // Keep checking for church news if you're signed in to the Church tab.
        if (AppFiles.exists("community_session.json")) com.biblewordings.app.notify.CommunityWorker.schedule(this, true)
    }
}
