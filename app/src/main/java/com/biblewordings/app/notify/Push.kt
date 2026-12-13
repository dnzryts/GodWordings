package com.biblewordings.app.notify

import android.content.Context
import com.biblewordings.app.community.CommunityHub
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.data.pick
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.ui.Tabs
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Instant notifications through Firebase Cloud Messaging.
 * Each phone joins a "topic" per church and per group it belongs to (announcements, group chat, church calls),
 * and saves its push address on the member record (private messages, prayer requests, private calls).
 * The push service (push-worker/) decides who gets what.
 */
object Push {
    private const val STATE = "push_state.json"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    // The Android app registered in the Firebase project (from google-services.json; these are not secrets).
    private val options = FirebaseOptions.Builder()
        .setApplicationId("1:212917320522:android:23fd4b4161bff01f699fb3")
        .setApiKey("AIzaSyB-vcokPFz7jAqp16pXJolPVTvCxcqBMDY")
        .setProjectId("godwordings-e09ef")
        .setGcmSenderId("212917320522")
        .build()

    fun init(ctx: Context) {
        runCatching { if (FirebaseApp.getApps(ctx).isEmpty()) FirebaseApp.initializeApp(ctx.applicationContext, options) }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnCompleteListener { t -> if (t.isSuccessful) c.resume(t.result) else c.resumeWithException(t.exception ?: IllegalStateException("task failed")) }
    }

    private fun readState(): JSONObject = runCatching { JSONObject(AppFiles.read(STATE) ?: "{}") }.getOrDefault(JSONObject())
    private fun JSONObject.set(key: String, values: Collection<String>) = put(key, JSONArray(values.toList()))
    private fun JSONObject.list(key: String): List<String> = optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()

    /** After the church list loads: save this phone's push address and follow the right topics. */
    fun sync(ctx: Context) {
        init(ctx)
        scope.launch {
            lock.withLock {
                runCatching {
                    val churches = CommunityHub.churches.value ?: return@runCatching
                    val st = readState()
                    val token = FirebaseMessaging.getInstance().token.await()
                    CommunityHub.savePushToken(token)
                    val want = churches.flatMap { mc -> listOf("c_${mc.church.id}") + mc.me.groups.map { "g_${mc.church.id}_$it" } }.toSet()
                    val had = st.list("topics").toSet()
                    val now = had.toMutableSet()
                    for (t in want - had) runCatching { FirebaseMessaging.getInstance().subscribeToTopic(t).await(); now += t }
                    for (t in had - want) runCatching { FirebaseMessaging.getInstance().unsubscribeFromTopic(t).await(); now -= t }
                    st.set("topics", now)
                    st.set("churches", churches.map { it.church.id })
                    st.put("uid", CommunityHub.client?.uid.orEmpty())
                    AppFiles.write(STATE, st.toString())
                }
            }
        }
    }

    /** A new push address (Firebase rotates them now and then). */
    fun onNewToken(ctx: Context) {
        if (AppFiles.dir.isEmpty()) AppFiles.dir = ctx.filesDir.absolutePath
        scope.launch { runCatching { CommunityHub.init(); CommunityHub.refresh() }; sync(ctx) }
    }

    /** Pushes for a church you no longer belong to, or after signing out, are ignored. */
    fun accepts(cid: String, from: String): Boolean {
        if (!AppFiles.exists("community_session.json")) return false
        val st = readState()
        return cid in st.list("churches") && from != st.optString("uid")
    }

    private fun key(cid: String, kind: String, at: String) = "$cid|$kind|$at"

    /** Remember what was shown by push, so the 15-minute background check doesn't show it again. */
    fun markShown(cid: String, kind: String, at: String) {
        val st = readState()
        st.set("shown", (st.list("shown") + key(cid, kind, at)).takeLast(300))
        AppFiles.write(STATE, st.toString())
    }

    fun wasShown(cid: String, kind: String, atSeconds: Long): Boolean = key(cid, kind, atSeconds.toString()) in readState().list("shown")

    fun prefix(kind: String, lang: Lang): String = when (kind) {
        "ANNOUNCEMENT" -> "📢 "
        "GROUP" -> "💬 "
        "REQUEST" -> "🙏 " + pick(lang, "Prayer request", "ஜெப விண்ணப்பம்") + " · "
        "REPLY" -> "🙏 " + pick(lang, "Your pastor replied", "போதகர் பதில் அளித்தார்") + " · "
        "DIRECT" -> "✉️ "
        "ACTIVATION" -> "⭐ Church Plus request · "
        "MEETING" -> "📅 " + pick(lang, "Prayer meeting", "ஜெபக் கூட்டம்") + " · "
        else -> ""
    }
}

/** Receives pushes from Firebase, even when the app is closed. */
class PushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) = Push.onNewToken(applicationContext)

    override fun onMessageReceived(message: RemoteMessage) {
        if (AppFiles.dir.isEmpty()) AppFiles.dir = filesDir.absolutePath
        val d = message.data
        val kind = d["kind"].orEmpty()
        val cid = d["cid"].orEmpty()
        val at = d["at"].orEmpty()
        if (kind.isEmpty() || !Push.accepts(cid, d["from"].orEmpty())) return
        if (kind == "SYNC") { ChurchSyncWorker.run(applicationContext); return }
        Push.markShown(cid, kind, at)
        // Runs on Firebase's background thread, so a short blocking read of the settings is fine.
        val lang = runCatching { kotlinx.coroutines.runBlocking { Prefs().current().lang } }.getOrNull() ?: Lang.EN
        val title = d["title"].orEmpty()
        val text = d["text"].orEmpty()
        val id = 8000 + ((cid + kind + at).hashCode() and 0x7ff)
        if (kind == "CALL") {
            val video = d["video"] == "1"
            val who = title.ifBlank { d["church"].orEmpty() }
            Notifications.showCall(
                applicationContext, id,
                (if (video) "🎥 " else "📞 ") + pick(lang, "$who is calling", "$who அழைக்கிறார்"),
                listOf(text, d["church"].orEmpty()).filter { it.isNotBlank() }.joinToString(" · "),
            )
        } else {
            Notifications.show(applicationContext, id, Notifications.CH_COMMUNITY, Push.prefix(kind, lang) + title, text, Tabs.SERMONS)
        }
    }
}

/** Fetches church settings (service times, channels, verse of the day) after the pastor changes them. */
class ChurchSyncWorker(ctx: Context, params: androidx.work.WorkerParameters) : androidx.work.CoroutineWorker(ctx, params) {
    override suspend fun doWork(): androidx.work.ListenableWorker.Result {
        if (AppFiles.dir.isEmpty()) AppFiles.dir = applicationContext.filesDir.absolutePath
        return runCatching {
            com.biblewordings.app.data.AppData.load()
            CommunityHub.init()
            CommunityHub.refresh()   // applies the church settings on this phone (ChurchSync)
            kotlinx.coroutines.delay(3000)  // let the settings finish applying before the work ends
            androidx.work.ListenableWorker.Result.success()
        }.getOrElse { androidx.work.ListenableWorker.Result.retry() }
    }

    companion object {
        fun run(ctx: Context) {
            val req = androidx.work.OneTimeWorkRequestBuilder<ChurchSyncWorker>()
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
                .build()
            androidx.work.WorkManager.getInstance(ctx).enqueueUniqueWork("church_sync", androidx.work.ExistingWorkPolicy.REPLACE, req)
        }
    }
}
