package com.biblewordings.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.pick
import com.biblewordings.app.data.fmt
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.data.BibleRepository
import com.biblewordings.app.data.DailyVerses
import com.biblewordings.app.data.Plans
import com.biblewordings.app.data.ProgressRepository
import com.biblewordings.app.widget.VerseWidget
import com.biblewordings.app.ui.Tabs

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        Reminders.fire(applicationContext, inputData.getString(KEY_KIND), inputData.getString(KEY_TIME).orEmpty(), inputData.getLong(KEY_ID, 0), emptyMap())
        return Result.success()
    }

    companion object {
        const val KEY_KIND = "kind"
        const val KEY_TIME = "time"
        const val KIND_VERSE = "verse"
        const val KIND_PRAYER = "prayer"
        const val KIND_CHURCH = "church"
        const val KIND_VIDEOS = "videos"
        const val KIND_CHURCH_VERSE = "church_verse"
        const val KEY_ID = "id"
    }
}

/** Shows a reminder. Called by exact alarms (AlarmScheduler) and by the background worker. */
object Reminders {
    suspend fun fire(ctx: Context, kind: String?, time: String, id: Long, extras: Map<String, String>) {
        if (com.biblewordings.app.platform.AppFiles.dir.isEmpty()) com.biblewordings.app.platform.AppFiles.dir = ctx.filesDir.absolutePath
        com.biblewordings.app.data.AppData.load()
        val s = Prefs().current()
        val verse = DailyVerses.verse(s)
        val name = s.profile.name.ifBlank { null }

        when (kind) {
            ReminderWorker.KIND_VERSE -> {
                val title = pick(s.lang, "Today's verse", "இன்றைய வசனம்") + " • " + verse.ref(s.lang)
                // Add today's reading for any active plan.
                val bible = BibleRepository
                val readings = ProgressRepository.state.value.plans.values.mapNotNull { st ->
                    val plan = Plans.byId(bible, st.planId) ?: return@mapNotNull null
                    val day = st.today(plan.days.size)
                    if (day in st.done) null else Plans.label(bible, plan.days[day - 1], s.lang)
                }
                val extra = if (readings.isEmpty()) "" else
                    "\n\n📖 " + pick(s.lang, "Today's reading", "இன்றைய வாசிப்பு") + ": " + readings.joinToString("; ")
                Notifications.show(ctx, 1000, Notifications.CH_VERSE, title, verse.text(s.lang) + extra, Tabs.TODAY)
                VerseWidget.update(ctx)
            }
            ReminderWorker.KIND_VIDEOS -> {
                val repo = com.biblewordings.app.video.VideoRepository
                repo.refresh()
                val fresh = repo.takeNewSinceLastCheck().take(3)
                fresh.forEachIndexed { i, v ->
                    Notifications.show(ctx, 5000 + i, Notifications.CH_VIDEOS,
                        "▶ " + pick(s.lang, "New video", "புதிய வீடியோ") + " · " + v.channelTitle,
                        v.title, Tabs.SERMONS)
                }
            }
            ReminderWorker.KIND_CHURCH -> {
                val sv = com.biblewordings.app.data.ChurchRepository.services.value.firstOrNull { it.id == id }
                    ?: return
                val lg = s.lang
                val at = com.biblewordings.app.platform.Time.label12(sv.time)
                val title = "⛪ " + sv.title + " — $at"
                val whenText = when (sv.remind) {
                    0 -> pick(lg, "Starting now", "இப்போது தொடங்குகிறது")
                    in 1..59 -> fmt(pick(lg, "In {0} minutes", "{0} நிமிடங்களில்"), sv.remind)
                    else -> fmt(pick(lg, if (sv.remind >= 120) "In {0} hours" else "In {0} hour", "{0} மணி நேரத்தில்"), sv.remind / 60)
                }
                val place = listOf(sv.church, sv.address).filter { it.isNotBlank() }.joinToString(", ")
                Notifications.show(ctx, 4000 + (id % 1000).toInt(), Notifications.CH_CHURCH, title,
                    whenText + if (place.isNotBlank()) " · $place" else "", Tabs.TODAY)
            }
            ReminderWorker.KIND_PRAYER -> {
                val title = "🙏 " + pick(s.lang, "Time to pray", "ஜெப நேரம்") + (name?.let { ", $it" } ?: "")
                val text = pick(s.lang, "Spend a few minutes with the Lord. Tap to open guided prayer.",
                    "சில நிமிடங்கள் ஆண்டவரோடு செலவிடுங்கள். வழிகாட்டும் ஜெபத்தைத் திறக்கத் தொடவும்.")
                Notifications.show(ctx, 2000 + time.hashCode() % 1000, Notifications.CH_PRAYER, title, text, Tabs.PRAY)
            }
            ReminderWorker.KIND_CHURCH_VERSE -> {
                // The pastor's verse of the day, sent to every member of the church.
                val church = extras["church"].orEmpty()
                val ref = extras["ref"].orEmpty()
                val text = extras["text"].orEmpty()
                val tamil = text.any { it in '\u0B80'..'\u0BFF' }
                Notifications.show(ctx, 1100 + (extras["key"].orEmpty().hashCode() and 0xff), Notifications.CH_VERSE,
                    "📖 " + listOf(church, ref).filter { it.isNotBlank() }.joinToString(" • "),
                    text, Tabs.TODAY,
                    share = com.biblewordings.app.ui.PendingShare.Verse(text, ref, tamil, extras["cid"].orEmpty()),
                    shareLabel = if (s.lang == com.biblewordings.app.data.Lang.TA) "பகிர் / Post" else "Share / Post")
            }
        }
    }

}
