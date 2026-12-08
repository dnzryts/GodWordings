package com.biblewordings.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.content.Context
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Note
import com.biblewordings.app.data.NotesRepository
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.data.Profile
import com.biblewordings.app.data.VerseRepository
import com.biblewordings.app.data.BibleRepository
import com.biblewordings.app.data.StoryRepository
import com.biblewordings.app.data.Translation
import com.biblewordings.app.notify.Scheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Thin layer the screens call; persists changes and keeps reminders in sync. */
class AppState(private val context: Context, private val scope: CoroutineScope) {
    val prefs = Prefs(context)
    val verses = VerseRepository.get(context)
    val notes = NotesRepository.get(context)
    val bible = BibleRepository.get(context)
    val stories = StoryRepository.get(context)
    val marks = com.biblewordings.app.data.MarksRepository.get(context)
    val progress = com.biblewordings.app.data.ProgressRepository.get(context)
    val daily = com.biblewordings.app.data.DailyVerses.get(context)
    private fun widget() = com.biblewordings.app.widget.VerseWidget.updateAsync(context)

    private fun resync() = scope.launch { Scheduler.syncAll(context, prefs.current()) }

    fun setLang(l: Lang) = scope.launch { prefs.setLang(l); widget() }
    fun setShowBoth(v: Boolean) = scope.launch { prefs.setShowBoth(v) }
    fun toggleFavorite(id: Int) = scope.launch { prefs.toggleFavorite(id) }
    fun saveProfile(p: Profile) = scope.launch { prefs.saveProfile(p) }

    fun setDaily(enabled: Boolean, time: String) = scope.launch { prefs.setDaily(enabled, time); resync() }
    fun addPrayerTime(t: String) = scope.launch { prefs.addPrayerTime(t); resync() }
    fun removePrayerTime(t: String) = scope.launch { prefs.removePrayerTime(t); resync() }

    fun setTamilBible(t: Translation) = scope.launch { prefs.setTamilBible(t); widget() }
    fun setReadPos(book: Int, chapter: Int) = scope.launch { prefs.setReadPos(book, chapter) }
    fun setReaderFont(sp: Int) = scope.launch { prefs.setReaderFont(sp) }

    fun setAvatar(a: String) = scope.launch { prefs.setAvatar(a) }
    fun setLock(on: Boolean) = scope.launch { prefs.setLock(on) }
    fun setReaderTheme(t: Int) = scope.launch { prefs.setReaderTheme(t) }

    fun setColor(b: Int, c: Int, v: Int, color: Int) = scope.launch { marks.update(b, c, v) { it.copy(color = color) } }
    fun toggleBookmark(b: Int, c: Int, v: Int) = scope.launch { marks.update(b, c, v) { it.copy(bookmark = !it.bookmark) } }
    fun setVerseNote(b: Int, c: Int, v: Int, note: String) = scope.launch { marks.update(b, c, v) { it.copy(note = note.trim()) } }
    fun clearMark(b: Int, c: Int, v: Int) = scope.launch { marks.update(b, c, v) { com.biblewordings.app.data.Mark(b, c, v) } }

    fun startPlan(id: String) = scope.launch { progress.startPlan(id) }
    fun stopPlan(id: String) = scope.launch { progress.stopPlan(id) }
    fun setPlanDay(id: String, day: Int, done: Boolean) = scope.launch { progress.setDayDone(id, day, done) }
    fun markActive() = scope.launch { progress.markActive() }

    val church = com.biblewordings.app.data.ChurchRepository.get(context)
    fun saveService(sv: com.biblewordings.app.data.ChurchService) = scope.launch {
        church.upsert(sv); Scheduler.syncChurch(context, church.services.value)
    }
    fun deleteService(id: Long) = scope.launch {
        church.delete(id); Scheduler.syncChurch(context, church.services.value)
    }

    val videos = com.biblewordings.app.video.VideoRepository.get(context)
    var videosRefreshing by androidx.compose.runtime.mutableStateOf(false)
        private set
    fun refreshVideos(onErrors: (List<String>) -> Unit = {}) = scope.launch {
        if (videosRefreshing) return@launch
        videosRefreshing = true
        val errors = runCatching { videos.refresh() }.getOrDefault(listOf("YouTube"))
        videosRefreshing = false
        onErrors(errors)
    }
    suspend fun addChannel(input: String) = videos.addChannel(input).also {
        if (it.isSuccess) Scheduler.syncVideos(context, prefs.current().videoAlerts)
    }
    fun removeChannel(key: String) = scope.launch {
        videos.removeChannel(key)
        Scheduler.syncVideos(context, prefs.current().videoAlerts && videos.channels.value.isNotEmpty())
    }
    fun setVideoAlerts(on: Boolean) = scope.launch {
        prefs.setVideoAlerts(on)
        Scheduler.syncVideos(context, on && videos.channels.value.isNotEmpty())
    }

    fun saveNote(n: Note) = scope.launch { notes.upsert(n) }
    fun deleteNote(id: Long) = scope.launch { notes.delete(id) }
}
