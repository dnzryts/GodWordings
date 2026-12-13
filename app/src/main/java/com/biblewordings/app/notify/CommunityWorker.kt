package com.biblewordings.app.notify

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.biblewordings.app.community.Alert
import com.biblewordings.app.community.CommunityHub
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.data.pick
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.ui.Tabs
import java.util.concurrent.TimeUnit

/** Every ~15 minutes: checks your churches for new announcements, messages and prayer requests. */
class CommunityWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (AppFiles.dir.isEmpty()) AppFiles.dir = ctx.filesDir.absolutePath
        // Also picks up church settings (service times, verse of the day) in case a quiet push was missed.
        runCatching { CommunityHub.refresh() }
        val alerts = runCatching { CommunityHub.newAlerts() }.getOrElse { return Result.retry() }
            // already shown instantly by push
            .filterNot { Push.wasShown(it.churchId, it.kind.name, it.at.epochSeconds) }
        if (alerts.isEmpty()) return Result.success()
        val lang = runCatching { Prefs().current().lang }.getOrNull() ?: com.biblewordings.app.data.Lang.EN
        alerts.takeLast(5).forEachIndexed { i, a ->
            val prefix = when (a.kind) {
                Alert.Kind.ANNOUNCEMENT -> "📢 "
                Alert.Kind.GROUP -> "💬 "
                Alert.Kind.REQUEST -> "🙏 " + pick(lang, "Prayer request", "ஜெப விண்ணப்பம்") + " · "
                Alert.Kind.REPLY -> "🙏 " + pick(lang, "Your pastor replied", "போதகர் பதில் அளித்தார்") + " · "
                Alert.Kind.DIRECT -> "✉️ "
                Alert.Kind.ACTIVATION -> "⭐ Church Plus request · "
                Alert.Kind.MEETING -> "📅 " + pick(lang, "Prayer meeting", "ஜெபக் கூட்டம்") + " · "
            }
            Notifications.show(ctx, NOTIFY_BASE + (i + a.at.epochSeconds.toInt()) % 1000, Notifications.CH_COMMUNITY,
                prefix + a.title, a.text, Tabs.SERMONS)
        }
        if (alerts.size > 5) Notifications.show(ctx, NOTIFY_BASE + 999, Notifications.CH_COMMUNITY,
            pick(lang, "Church", "சபை"), "+" + (alerts.size - 5), Tabs.SERMONS)
        return Result.success()
    }

    companion object {
        private const val NAME = "community_check"
        private const val NOTIFY_BASE = 7000

        fun schedule(ctx: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(ctx)
            if (!enabled) { wm.cancelUniqueWork(NAME); return }
            val req = PeriodicWorkRequestBuilder<CommunityWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            wm.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
