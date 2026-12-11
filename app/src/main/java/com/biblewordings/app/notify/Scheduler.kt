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
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toJavaLocalTime
import kotlinx.datetime.toKotlinLocalDateTime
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
        syncChurch(context, com.biblewordings.app.data.ChurchRepository.services.value)
        syncVideos(context, s.videoAlerts && com.biblewordings.app.video.VideoRepository.channels.value.isNotEmpty())
    }

    /** Checks followed YouTube channels for new videos every 6 hours (only on a network). */
    fun syncVideos(context: Context, on: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!on) { wm.cancelUniqueWork("yt_check"); return }
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(6, TimeUnit.HOURS)
            .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
            .setInputData(workDataOf(ReminderWorker.KEY_KIND to ReminderWorker.KIND_VIDEOS))
            .build()
        wm.enqueueUniquePeriodicWork("yt_check", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    private const val TAG_CHURCH = "church_reminder"

    /** One weekly job per service day (or one job for a one-time service), firing `remind` minutes early. */
    fun syncChurch(context: Context, services: List<com.biblewordings.app.data.ChurchService>) {
        val wm = WorkManager.getInstance(context)
        wm.cancelAllWorkByTag(TAG_CHURCH)
        val now = LocalDateTime.now()
        services.filter { it.remind >= 0 }.forEach { sv ->
            val data = workDataOf(
                ReminderWorker.KEY_KIND to ReminderWorker.KIND_CHURCH, ReminderWorker.KEY_ID to sv.id,
                ReminderWorker.KEY_TIME to sv.time,
            )
            if (sv.weekly) {
                sv.days.forEach { day ->
                    var start = now.toLocalDate().atTime(sv.localTime().toJavaLocalTime())
                    while (start.dayOfWeek.value != day) start = start.plusDays(1)
                    var fire = start.minusMinutes(sv.remind.toLong())
                    while (!fire.isAfter(now)) fire = fire.plusWeeks(1)
                    val req = PeriodicWorkRequestBuilder<ReminderWorker>(7, TimeUnit.DAYS)
                        .setInitialDelay(Duration.between(now, fire).toMillis(), TimeUnit.MILLISECONDS)
                        .setInputData(data).addTag(TAG_CHURCH).build()
                    wm.enqueueUniquePeriodicWork("church_${sv.id}_$day", ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE, req)
                }
            } else {
                val start = sv.nextAt(now.toKotlinLocalDateTime())?.toJavaLocalDateTime() ?: return@forEach
                val fire = start.minusMinutes(sv.remind.toLong())
                if (!fire.isAfter(now)) return@forEach
                val req = androidx.work.OneTimeWorkRequestBuilder<ReminderWorker>()
                    .setInitialDelay(Duration.between(now, fire).toMillis(), TimeUnit.MILLISECONDS)
                    .setInputData(data).addTag(TAG_CHURCH).build()
                wm.enqueueUniqueWork("church_${sv.id}", androidx.work.ExistingWorkPolicy.REPLACE, req)
            }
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
