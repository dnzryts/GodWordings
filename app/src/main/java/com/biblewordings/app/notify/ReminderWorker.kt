package com.biblewordings.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.data.BibleRepository
import com.biblewordings.app.data.DailyVerses
import com.biblewordings.app.data.Plans
import com.biblewordings.app.data.ProgressRepository
import com.biblewordings.app.widget.VerseWidget
import com.biblewordings.app.ui.Tabs

class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val s = Prefs(ctx).current()
        val verse = DailyVerses.verse(ctx, s.tamilBible)
        val name = s.profile.name.ifBlank { null }

        when (inputData.getString(KEY_KIND)) {
            KIND_VERSE -> {
                val title = if (s.lang == Lang.TA) "இன்றைய வசனம் • ${verse.refTa}" else "Today's verse • ${verse.refEn}"
                // Add today's reading for any active plan.
                val bible = BibleRepository.get(ctx)
                val readings = ProgressRepository.get(ctx).state.value.plans.values.mapNotNull { st ->
                    val plan = Plans.byId(bible, st.planId) ?: return@mapNotNull null
                    val day = st.today(plan.days.size)
                    if (day in st.done) null else Plans.label(bible, plan.days[day - 1], s.lang)
                }
                val extra = if (readings.isEmpty()) "" else
                    "\n\n📖 " + (if (s.lang == Lang.TA) "இன்றைய வாசிப்பு: " else "Today's reading: ") + readings.joinToString("; ")
                Notifications.show(ctx, 1000, Notifications.CH_VERSE, title, verse.text(s.lang) + extra, Tabs.TODAY)
                VerseWidget.update(ctx)
            }
            KIND_PRAYER -> {
                val time = inputData.getString(KEY_TIME) ?: ""
                val title = if (s.lang == Lang.TA) {
                    "🙏 ஜெப நேரம்" + (name?.let { ", $it" } ?: "")
                } else {
                    "🙏 Time to pray" + (name?.let { ", $it" } ?: "")
                }
                val text = if (s.lang == Lang.TA)
                    "சில நிமிடங்கள் ஆண்டவரோடு செலவிடுங்கள். வழிகாட்டும் ஜெபத்தைத் திறக்கத் தொடவும்."
                else
                    "Spend a few minutes with the Lord. Tap to open guided prayer."
                Notifications.show(ctx, 2000 + time.hashCode() % 1000, Notifications.CH_PRAYER, title, text, Tabs.PRAY)
            }
        }
        return Result.success()
    }

    companion object {
        const val KEY_KIND = "kind"
        const val KEY_TIME = "time"
        const val KIND_VERSE = "verse"
        const val KIND_PRAYER = "prayer"
    }
}
