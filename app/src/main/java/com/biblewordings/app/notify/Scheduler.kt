package com.biblewordings.app.notify

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.biblewordings.app.data.Settings
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Schedules one repeating daily job per reminder (daily verse + each prayer time).
 * WorkManager survives reboots; delivery may shift by a few minutes when the phone is in battery-saving mode.
 */
object Scheduler {
    private const val VERSE_WORK = "daily_verse"
    private const val PRAYER_PREFIX = "prayer_"
    private const val TAG_PRAYER = "prayer_reminder"

    fun syncAll(context: Context, s: Settings) {
        val wm = WorkManager.getInstance(context)
        if (s.dailyEnabled) scheduleDaily(context, VERSE_WORK, s.dailyTime, ReminderWorker.KIND_VERSE, null)
        else wm.cancelUniqueWork(VERSE_WORK)

        // Replace all prayer reminders with the current list.
        wm.cancelAllWorkByTag(TAG_PRAYER)
        s.prayerTimes.forEach { t ->
            scheduleDaily(context, PRAYER_PREFIX + t, t, ReminderWorker.KIND_PRAYER, TAG_PRAYER)
        }
    }

    private fun scheduleDaily(context: Context, name: String, hhmm: String, kind: String, tag: String?) {
        val time = parse(hhmm) ?: return
        val now = LocalDateTime.now()
        var next = now.toLocalDate().atTime(time)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMillis()

        val req = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_KIND to kind, ReminderWorker.KEY_TIME to hhmm))
            .apply { if (tag != null) addTag(tag) }
            .build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, req)
    }

    fun parse(hhmm: String): LocalTime? = runCatching {
        val (h, m) = hhmm.split(":").map { it.toInt() }
        LocalTime.of(h, m)
    }.getOrNull()

    fun format(h: Int, m: Int) = "%02d:%02d".format(h, m)
}
