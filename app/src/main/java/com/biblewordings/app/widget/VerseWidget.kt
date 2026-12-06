package com.biblewordings.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.biblewordings.app.MainActivity
import com.biblewordings.app.R
import com.biblewordings.app.data.DailyVerses
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Prefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Home-screen widget showing today's verse in the app's language. */
class VerseWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        scope.launch {
            try { update(context) } finally { pending.finish() }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

        /** Refreshes every placed widget. Safe to call when none are placed. */
        suspend fun update(context: Context) {
            val ctx = context.applicationContext
            val manager = AppWidgetManager.getInstance(ctx)
            val ids = manager.getAppWidgetIds(ComponentName(ctx, VerseWidget::class.java))
            if (ids.isEmpty()) return
            val s = Prefs(ctx).current()
            val v = DailyVerses.verse(ctx, s.tamilBible)
            val views = RemoteViews(ctx.packageName, R.layout.widget_verse).apply {
                setTextViewText(R.id.widget_label, if (s.lang == Lang.TA) "இன்றைய வசனம்" else "Today's verse")
                setTextViewText(R.id.widget_text, "“" + v.text(s.lang) + "”")
                setTextViewText(R.id.widget_ref, "— " + v.ref(s.lang))
                val open = PendingIntent.getActivity(
                    ctx, 3000, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                setOnClickPendingIntent(R.id.widget_root, open)
            }
            manager.updateAppWidget(ids, views)
        }

        fun updateAsync(context: Context) { scope.launch { runCatching { update(context) } } }
    }
}
