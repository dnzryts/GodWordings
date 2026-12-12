package com.biblewordings.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.biblewordings.app.data.BibleRepository
import com.biblewordings.app.data.ChurchRepository
import com.biblewordings.app.data.ChurchService
import com.biblewordings.app.data.DailyVerses
import com.biblewordings.app.data.Lang
import com.biblewordings.app.data.Mark
import com.biblewordings.app.data.MarksRepository
import com.biblewordings.app.data.Note
import com.biblewordings.app.data.NotesRepository
import com.biblewordings.app.data.Prefs
import com.biblewordings.app.data.Profile
import com.biblewordings.app.data.ProgressRepository
import com.biblewordings.app.data.StoryRepository
import com.biblewordings.app.data.Translation
import com.biblewordings.app.data.VerseRepository
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.video.VideoRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Thin layer the screens call; persists changes and keeps reminders and the widget in sync. */
class AppState(private val scope: CoroutineScope) {
    val prefs = Prefs()
    val verses = VerseRepository
    val notes = NotesRepository
    val bible = BibleRepository
    val stories = StoryRepository
    val marks = MarksRepository
    val progress = ProgressRepository
    val daily = DailyVerses
    val church = ChurchRepository
    val videos = VideoRepository

    private fun widget() = Platform.services.updateWidget()
    private fun resync() = Platform.services.syncReminders()

    fun setLang(l: Lang) = scope.launch { prefs.setLang(l); widget() }
    fun setShowBoth(v: Boolean) = scope.launch { prefs.setShowBoth(v) }
    fun toggleFavorite(id: Int) = scope.launch { prefs.toggleFavorite(id) }
    fun saveProfile(p: Profile) = scope.launch { prefs.saveProfile(p) }

    fun setDaily(enabled: Boolean, time: String) = scope.launch { prefs.setDaily(enabled, time); resync() }
    fun addPrayerTime(t: String) = scope.launch { prefs.addPrayerTime(t); resync() }
    fun removePrayerTime(t: String) = scope.launch { prefs.removePrayerTime(t); resync() }

    fun setTamilBible(t: Translation) = setBible(t)
    fun setBible(t: Translation) = scope.launch { prefs.setBible(t); widget(); resync() }
    fun setSecondLang(l: Lang?) = scope.launch { prefs.setSecondLang(l); widget() }
    fun setReadPos(book: Int, chapter: Int) = scope.launch { prefs.setReadPos(book, chapter) }
    fun setReaderFont(sp: Int) = scope.launch { prefs.setReaderFont(sp) }

    fun setAvatar(a: String) = scope.launch { prefs.setAvatar(a) }
    fun setLock(on: Boolean) = scope.launch { prefs.setLock(on) }
    fun setReaderTheme(t: Int) = scope.launch { prefs.setReaderTheme(t) }

    fun setColor(b: Int, c: Int, v: Int, color: Int) = scope.launch { marks.update(b, c, v) { it.copy(color = color) } }
    fun toggleBookmark(b: Int, c: Int, v: Int) = scope.launch { marks.update(b, c, v) { it.copy(bookmark = !it.bookmark) } }
    fun setVerseNote(b: Int, c: Int, v: Int, note: String) = scope.launch { marks.update(b, c, v) { it.copy(note = note.trim()) } }
    fun clearMark(b: Int, c: Int, v: Int) = scope.launch { marks.update(b, c, v) { Mark(b, c, v) } }

    fun startPlan(id: String) = scope.launch { progress.startPlan(id); resync() }
    fun stopPlan(id: String) = scope.launch { progress.stopPlan(id); resync() }
    fun setPlanDay(id: String, day: Int, done: Boolean) = scope.launch { progress.setDayDone(id, day, done) }
    fun markActive() = scope.launch { progress.markActive() }

    fun saveService(sv: ChurchService) = scope.launch { church.upsert(sv); resync() }
    fun deleteService(id: Long) = scope.launch { com.biblewordings.app.community.ChurchSync.hideService(id); church.delete(id); resync() }

    var videosRefreshing by mutableStateOf(false)
        private set
    fun refreshVideos(onErrors: (List<String>) -> Unit = {}) = scope.launch {
        if (videosRefreshing) return@launch
        videosRefreshing = true
        val errors = runCatching { videos.refresh() }.getOrDefault(listOf("YouTube"))
        videosRefreshing = false
        onErrors(errors)
    }
    suspend fun addChannel(input: String) = videos.addChannel(input).also { if (it.isSuccess) resync() }
    fun removeChannel(key: String) = scope.launch { com.biblewordings.app.community.ChurchSync.hideChannel(key); videos.removeChannel(key); resync() }
    fun setVideoAlerts(on: Boolean) = scope.launch { prefs.setVideoAlerts(on); resync() }

    fun saveNote(n: Note) = scope.launch { notes.upsert(n) }
    fun deleteNote(id: Long) = scope.launch { notes.delete(id) }
}
