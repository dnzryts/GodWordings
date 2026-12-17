package com.biblewordings.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.biblewordings.app.community.ChurchSync
import com.biblewordings.app.data.ChurchService
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.data.Settings
import com.biblewordings.app.platform.AppFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toJavaLocalTime
import kotlinx.datetime.toKotlinLocalDateTime
import org.json.JSONArray
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Reminders on the exact minute, using Android's alarm system (like an alarm clock app):
 * the daily verse, each prayer time, church service reminders and the pastor's verse of the day.
 * Each alarm shows its notification and then sets the next one. Alarms are set again after a restart
 * or a time-zone change (AlarmReceiver). If the phone doesn't allow exact alarms, they still come,
 * but Android may shift them by a few minutes.
 */
object Scheduler {
    private const val KEYS_FILE = "alarm_keys.json"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private data class Alarm(val key: String, val at: LocalDateTime, val kind: String, val time: String = "", val id: Long = 0, val extras: Map<String, String> = emptyMap())

    fun syncAll(context: Context, s: Settings) {
        if (AppFiles.dir.isEmpty()) AppFiles.dir = context.filesDir.absolutePath
        retireOldJobs(context)
        val now = LocalDateTime.now()
        val alarms = buildList {
            if (s.dailyEnabled) daily(s.dailyTime, now)?.let { add(Alarm("verse", it, ReminderWorker.KIND_VERSE, s.dailyTime)) }
            s.prayerTimes.forEach { t -> daily(t, now)?.let { add(Alarm("prayer_$t", it, ReminderWorker.KIND_PRAYER, t)) } }
            addAll(churchAlarms(com.biblewordings.app.data.ChurchRepository.services.value, now))
            addAll(churchVerseAlarms(now))
        }
        setAlarms(context, alarms)
        syncVideos(context, s.videoAlerts && com.biblewordings.app.video.VideoRepository.channels.value.isNotEmpty())
    }

    /** Can this phone ring reminders on the exact minute? (Android 12+ asks the person.) */
    fun exactAllowed(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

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

    /** Earlier versions used background jobs for these reminders; remove them so nothing comes twice. */
    private fun retireOldJobs(context: Context) {
        val wm = WorkManager.getInstance(context)
        wm.cancelUniqueWork("daily_verse")
        wm.cancelAllWorkByTag("prayer_reminder")
        wm.cancelAllWorkByTag("church_reminder")
    }

    private fun daily(hhmm: String, now: LocalDateTime): LocalDateTime? {
        val time = parse(hhmm) ?: return null
        var next = now.toLocalDate().atTime(time)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return next
    }

    /** Service reminders: `remind` minutes before each weekly service day, or before a one-time service. */
    private fun churchAlarms(services: List<ChurchService>, now: LocalDateTime): List<Alarm> = services.filter { it.remind >= 0 }.flatMap { sv ->
        if (sv.weekly) sv.days.map { day ->
            var start = now.toLocalDate().atTime(sv.localTime().toJavaLocalTime())
            while (start.dayOfWeek.value != day) start = start.plusDays(1)
            var fire = start.minusMinutes(sv.remind.toLong())
            while (!fire.isAfter(now)) fire = fire.plusWeeks(1)
            Alarm("church_${sv.id}_$day", fire, ReminderWorker.KIND_CHURCH, sv.time, sv.id)
        } else {
            val start = sv.nextAt(now.toKotlinLocalDateTime())?.toJavaLocalDateTime()
            val fire = start?.minusMinutes(sv.remind.toLong())
            if (fire == null || !fire.isAfter(now)) emptyList() else listOf(Alarm("church_${sv.id}", fire, ReminderWorker.KIND_CHURCH, sv.time, sv.id))
        }
    }

    /** The pastor's verse of the day for each upcoming date (next two weeks). */
    private fun churchVerseAlarms(now: LocalDateTime): List<Alarm> = ChurchSync.dayVerses().mapNotNull { v ->
        val date = runCatching { LocalDate.parse(v.date) }.getOrNull() ?: return@mapNotNull null
        val time = parse(v.time) ?: return@mapNotNull null
        val at = date.atTime(time)
        if (!at.isAfter(now) || at.isAfter(now.plusDays(14))) return@mapNotNull null
        val key = "cverse_${v.churchId}_${v.date}"
        Alarm(key, at, ReminderWorker.KIND_CHURCH_VERSE, v.time, 0, mapOf("church" to v.church, "ref" to v.ref, "text" to v.text, "key" to key, "cid" to v.churchId))
    }

    private fun pending(context: Context, key: String, a: Alarm?, flags: Int): PendingIntent? {
        val i = Intent(context, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_FIRE)
            .setData(Uri.parse("bw-alarm://$key"))
        if (a != null) {
            i.putExtra("kind", a.kind).putExtra("time", a.time).putExtra("id", a.id)
            a.extras.forEach { (k, v) -> i.putExtra("x_$k", v) }
        }
        return PendingIntent.getBroadcast(context, 0, i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun setAlarms(context: Context, alarms: List<Alarm>) {
        val am = context.getSystemService(AlarmManager::class.java)
        val before = runCatching { JSONArray(AppFiles.read(KEYS_FILE) ?: "[]").let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrDefault(emptyList())
        val now = alarms.map { it.key }.toSet()
        for (k in before) if (k !in now) pending(context, k, null, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
        val exact = exactAllowed(context)
        for (a in alarms) {
            val pi = pending(context, a.key, a, PendingIntent.FLAG_UPDATE_CURRENT) ?: continue
            val ms = a.at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            runCatching {
                if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            }
        }
        AppFiles.write(KEYS_FILE, JSONArray(now.toList()).toString())
    }

    /** After an alarm, after a restart, or when the time changes: set everything again from the saved settings. */
    fun resyncFromDisk(context: Context, first: suspend () -> Unit = {}, finished: () -> Unit = {}) {
        scope.launch {
            try {
                if (AppFiles.dir.isEmpty()) AppFiles.dir = context.filesDir.absolutePath
                runCatching { com.biblewordings.app.data.AppData.load() }
                runCatching { first() }
                runCatching { syncAll(context, Prefs().current()) }
            } finally { finished() }
        }
    }

    fun parse(hhmm: String): LocalTime? = runCatching {
        val (h, m) = hhmm.split(":").map { it.toInt() }
        LocalTime.of(h, m)
    }.getOrNull()

    fun format(h: Int, m: Int) = "%02d:%02d".format(h, m)
}

/** Shows a reminder when its alarm goes off, then sets the next one; also re-sets alarms after a restart. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val done = goAsync()
        when (intent.action) {
            ACTION_FIRE -> {
                val extras = intent.extras?.keySet().orEmpty().filter { it.startsWith("x_") }
                    .associate { it.removePrefix("x_") to intent.getStringExtra(it).orEmpty() }
                Scheduler.resyncFromDisk(app, first = {
                    Reminders.fire(app, intent.getStringExtra("kind"), intent.getStringExtra("time").orEmpty(), intent.getLongExtra("id", 0), extras)
                }, finished = { done.finish() })
            }
            else -> Scheduler.resyncFromDisk(app, finished = { done.finish() })
        }
    }

    companion object { const val ACTION_FIRE = "com.biblewordings.app.REMINDER" }
}
