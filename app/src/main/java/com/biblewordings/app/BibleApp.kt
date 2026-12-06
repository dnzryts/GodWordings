package com.biblewordings.app

import android.app.Application
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.notify.Notifications
import com.biblewordings.app.notify.Scheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BibleApp : Application() {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        appScope.launch { Scheduler.syncAll(this@BibleApp, Prefs(this@BibleApp).current()) }
        com.biblewordings.app.widget.VerseWidget.updateAsync(this)
    }
}
