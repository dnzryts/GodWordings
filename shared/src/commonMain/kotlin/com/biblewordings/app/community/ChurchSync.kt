package com.biblewordings.app.community

import com.biblewordings.app.data.AppJson
import com.biblewordings.app.data.ChurchRepository
import com.biblewordings.app.data.ChurchService
import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Platform
import com.biblewordings.app.video.VideoRepository
import com.biblewordings.app.video.YtChannel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlin.math.abs

/**
 * Applies the settings of the churches a person belongs to on this phone: the church's service times
 * (with reminders) and its YouTube channels. Things the person added themselves are never touched.
 * What came from a church is remembered so it can be updated or taken away when the pastor changes it.
 */
object ChurchSync {
    const val FILE = "church_sync.json"

    @Serializable
    private data class State(
        /** Service ids added from each church. */
        val services: Map<String, List<Long>> = emptyMap(),
        /** Channel keys added from each church. */
        val channels: Map<String, List<String>> = emptyMap(),
        /** Church services / channels the person removed; not added again. */
        val hiddenServices: Set<Long> = emptySet(),
        val hiddenChannels: Set<String> = emptySet(),
    )

    private val lock = Mutex()

    /** The pastor's verse of the day, saved on the phone so the reminder can show it at the set time. */
    @Serializable
    data class ChurchDayVerse(val churchId: String, val church: String, val date: String, val time: String, val ref: String, val text: String)
    private const val VERSES = "church_verses.json"
    private val versesSer = kotlinx.serialization.builtins.ListSerializer(ChurchDayVerse.serializer())

    fun dayVerses(): List<ChurchDayVerse> =
        runCatching { AppJson.decodeFromString(versesSer, AppFiles.read(VERSES) ?: "[]") }.getOrDefault(emptyList())

    /** Local id for a church's service: negative, so it never clashes with services people add (time-based ids). */
    fun localId(churchId: String, serviceId: Long): Long = -(abs("$churchId/$serviceId".hashCode().toLong()) + 1)

    private fun read(): State = runCatching { AppJson.decodeFromString(State.serializer(), AppFiles.read(FILE) ?: "{}") }.getOrDefault(State())
    private fun write(s: State) = AppFiles.write(FILE, AppJson.encodeToString(State.serializer(), s))

    /** Brings this phone in line with [churches] (all the churches the person belongs to). */
    suspend fun apply(churches: List<Church>) = lock.withLock {
        val st = read()
        var changed = false

        // ---- verse of the day from each church's pastor
        val dayVerses = churches.filter { it.info.verseTime.isNotBlank() }.flatMap { c ->
            c.info.verses.map { ChurchDayVerse(c.id, c.name, it.date, c.info.verseTime, it.ref, it.text) }
        }
        if (dayVerses != dayVerses()) { AppFiles.write(VERSES, AppJson.encodeToString(versesSer, dayVerses)); changed = true }

        // ---- service times
        val local = ChurchRepository.services.value
        val byId = local.associateBy { it.id }
        val perChurch = churches.associate { c ->
            c.id to c.info.services.map { sv ->
                val id = localId(c.id, sv.id)
                sv.copy(
                    id = id, fromChurch = c.name,
                    church = sv.church.ifBlank { c.name },
                    address = sv.address.ifBlank { c.info.address },
                    mapUrl = sv.mapUrl.ifBlank { c.info.mapUrl },
                    // keep the reminder the person chose for it
                    remind = byId[id]?.remind ?: sv.remind,
                )
            }.filter { it.id !in st.hiddenServices }
        }
        val wanted = perChurch.values.flatten()
        val wantedIds = wanted.map { it.id }.toSet()
        val ownedBefore = st.services.values.flatten().toSet()
        val kept = local.filter { it.id !in ownedBefore && it.id !in wantedIds }
        val next = kept + wanted
        if (next.toSet() != local.toSet()) { ChurchRepository.setAll(next); changed = true }

        // ---- YouTube channels
        val have = VideoRepository.channels.value.map { it.key }.toSet()
        val prevChannels = st.channels
        val newChannels = mutableMapOf<String, List<String>>()
        val toAdd = mutableListOf<YtChannel>()
        for (c in churches) {
            val mine = mutableListOf<String>()
            for (ch in c.info.channels) {
                if (ch.key in st.hiddenChannels) continue
                val ownedEarlier = prevChannels.values.any { ch.key in it }
                if (ch.key !in have) { toAdd += YtChannel(ch.key, ch.title, ch.url); mine += ch.key }
                else if (ownedEarlier) mine += ch.key      // still ours to manage
                // otherwise the person already followed it themselves: leave it alone
            }
            newChannels[c.id] = mine
        }
        val stillWanted = newChannels.values.flatten().toSet()
        val toRemove = prevChannels.values.flatten().toSet() - stillWanted
        if (toAdd.isNotEmpty()) { VideoRepository.followKnown(toAdd); changed = true }
        for (k in toRemove) if (k in have) { VideoRepository.removeChannel(k); changed = true }

        write(st.copy(
            services = perChurch.mapValues { (_, list) -> list.map { it.id } },
            channels = newChannels,
        ))
        if (changed) {
            runCatching { Platform.services.syncReminders() }
            if (toAdd.isNotEmpty()) runCatching { VideoRepository.refresh() }
        }
        changed
    }

    /** The person removed a service that came from a church: don't bring it back. */
    suspend fun hideService(id: Long) = lock.withLock {
        val st = read()
        if (st.services.values.any { id in it }) write(st.copy(hiddenServices = st.hiddenServices + id))
    }

    /** The person unfollowed a channel that came from a church: don't bring it back. */
    suspend fun hideChannel(key: String) = lock.withLock {
        val st = read()
        if (st.channels.values.any { key in it }) write(st.copy(hiddenChannels = st.hiddenChannels + key))
    }

    /** Lets church items come back (used when the person asks to restore them). */
    suspend fun unhideAll() = lock.withLock { write(read().copy(hiddenServices = emptySet(), hiddenChannels = emptySet())) }
}
