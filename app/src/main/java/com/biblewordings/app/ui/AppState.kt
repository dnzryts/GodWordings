package com.biblewordings.app.ui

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

    private fun resync() = scope.launch { Scheduler.syncAll(context, prefs.current()) }

    fun setLang(l: Lang) = scope.launch { prefs.setLang(l) }
    fun setShowBoth(v: Boolean) = scope.launch { prefs.setShowBoth(v) }
    fun toggleFavorite(id: Int) = scope.launch { prefs.toggleFavorite(id) }
    fun saveProfile(p: Profile) = scope.launch { prefs.saveProfile(p) }

    fun setDaily(enabled: Boolean, time: String) = scope.launch { prefs.setDaily(enabled, time); resync() }
    fun addPrayerTime(t: String) = scope.launch { prefs.addPrayerTime(t); resync() }
    fun removePrayerTime(t: String) = scope.launch { prefs.removePrayerTime(t); resync() }

    fun setTamilBible(t: Translation) = scope.launch { prefs.setTamilBible(t) }
    fun setReadPos(book: Int, chapter: Int) = scope.launch { prefs.setReadPos(book, chapter) }
    fun setReaderFont(sp: Int) = scope.launch { prefs.setReaderFont(sp) }

    fun setReaderTheme(t: Int) = scope.launch { prefs.setReaderTheme(t) }

    fun saveNote(n: Note) = scope.launch { notes.upsert(n) }
    fun deleteNote(id: Long) = scope.launch { notes.delete(id) }
}
