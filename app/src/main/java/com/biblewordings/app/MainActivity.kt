package com.biblewordings.app

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.biblewordings.app.notify.Notifications
import com.biblewordings.app.ui.AppRoot
import com.biblewordings.app.ui.BibleTheme

class MainActivity : ComponentActivity() {
    private var openTab by mutableIntStateOf(0)

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* reminders work once granted */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openTab = intent.getIntExtra(Notifications.EXTRA_OPEN_TAB, 0)
        if (Build.VERSION.SDK_INT >= 33 && !Notifications.canPost(this)) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { BibleTheme { AppRoot(initialTab = openTab) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openTab = intent.getIntExtra(Notifications.EXTRA_OPEN_TAB, openTab)
    }
}
