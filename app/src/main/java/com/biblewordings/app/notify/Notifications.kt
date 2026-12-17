package com.biblewordings.app.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.biblewordings.app.MainActivity
import com.biblewordings.app.R

object Notifications {
    const val CH_VERSE = "daily_verse"
    const val CH_PRAYER = "prayer_time"
    const val CH_CHURCH = "church_service"
    const val CH_VIDEOS = "new_videos"
    const val CH_COMMUNITY = "church_community"
    const val CH_RING = "incoming_calls"
    const val EXTRA_OPEN_TAB = "open_tab"

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CH_VERSE, "Daily verse / தினசரி வசனம்", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_PRAYER, "Prayer reminders / ஜெப நினைவூட்டல்", NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_CHURCH, "Church services / ஆலய ஆராதனை", NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_VIDEOS, "New videos / புதிய வீடியோக்கள்", NotificationManager.IMPORTANCE_DEFAULT)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_COMMUNITY, "Church news & messages / சபை செய்திகள்", NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_RING, "Incoming calls / வரும் அழைப்புகள்", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE),
                    android.media.AudioAttributes.Builder()
                        .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 800, 600, 800, 600, 800)
            }
        )
    }

    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    const val EXTRA_SHARE_TEXT = "share_text"
    const val EXTRA_SHARE_REF = "share_ref"
    const val EXTRA_SHARE_CHURCH = "share_church"
    const val EXTRA_SHARE_TAMIL = "share_tamil"

    /** [share]: a verse (text, ref, church id, tamil) to offer a "Share" button for — opens the share dialog. */
    fun show(context: Context, id: Int, channel: String, title: String, text: String, openTab: Int,
             share: com.biblewordings.app.ui.PendingShare.Verse? = null, shareLabel: String = "Share") {
        if (!canPost(context)) return
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_TAB, openTab)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
        if (share != null) {
            val si = Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_TAB, openTab)
                .putExtra(EXTRA_SHARE_TEXT, share.text).putExtra(EXTRA_SHARE_REF, share.ref)
                .putExtra(EXTRA_SHARE_CHURCH, share.churchId).putExtra(EXTRA_SHARE_TAMIL, share.tamil)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val spi = PendingIntent.getActivity(context, id + 50_000, si, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            b.addAction(0, shareLabel, spi)
        }
        val n = b.build()
        try {
            NotificationManagerCompat.from(context).notify(id, n)
        } catch (_: SecurityException) { }
    }

    /** A ringing call notification: rings and opens the call screen; disappears after 45 seconds. */
    fun showCall(context: Context, id: Int, title: String, text: String) {
        if (!canPost(context)) return
        val intent = Intent(context, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_TAB, com.biblewordings.app.ui.Tabs.SERMONS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CH_RING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(pi)
            .setFullScreenIntent(pi, true)
            .setTimeoutAfter(45_000)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(context).notify(id, n) } catch (_: SecurityException) { }
    }
}
