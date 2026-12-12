package com.biblewordings.app.data

import com.biblewordings.app.platform.AppFiles
import com.biblewordings.app.platform.Time
import com.biblewordings.app.platform.urlDecode
import com.biblewordings.app.platform.urlEncode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** A church service: weekly on some days, or once on a date; with place and an optional reminder. */
@Serializable
data class ChurchService(
    val id: Long,
    val title: String = "",
    val days: Set<Int> = emptySet(),   // ISO day of week: 1 = Monday … 7 = Sunday
    @SerialName("date") val oneDate: String = "",   // yyyy-MM-dd for a one-time service, else blank
    val time: String = "09:00",        // HH:mm
    val church: String = "",
    val address: String = "",
    @SerialName("map") val mapUrl: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val remind: Int = 30,              // minutes before; 0 = at start; -1 = no reminder
    /** Name of the church community this service came from ("" when the person added it). */
    val fromChurch: String = "",
) {
    val weekly: Boolean get() = oneDate.isBlank()
    val hasPlace: Boolean get() = lat != null || mapUrl.isNotBlank() || church.isNotBlank() || address.isNotBlank()

    fun localTime(): LocalTime = Time.parseHm(time) ?: LocalTime(9, 0)

    /** Next start after [now], or null for a one-time service already past. */
    fun nextAt(now: LocalDateTime = Time.now()): LocalDateTime? {
        val t = localTime()
        if (!weekly) return runCatching { Time.at(LocalDate.parse(oneDate), t) }.getOrNull()?.takeIf { it > now }
        for (i in 0..7) {
            val d = Time.plusDays(now.date, i)
            if (d.dayOfWeek.ordinal + 1 in days) {
                val dt = Time.at(d, t)
                if (dt > now) return dt
            }
        }
        return null
    }

    /** Google Maps directions to the church (opens the Maps app when installed). */
    fun directionsUrl(): String = when {
        lat != null && lng != null -> "https://www.google.com/maps/dir/?api=1&destination=$lat,$lng"
        mapUrl.isNotBlank() -> mapUrl
        else -> "https://www.google.com/maps/search/?api=1&query=" + urlEncode(listOf(church, address).filter { it.isNotBlank() }.joinToString(", "))
    }

    companion object {
        /** Pulls coordinates out of a pasted Google Maps link when it carries them. */
        fun coordsFromLink(link: String): Pair<Double, Double>? {
            val patterns = listOf(
                Regex("""@(-?\d{1,3}\.\d+),(-?\d{1,3}\.\d+)"""),
                Regex("""[?&](?:q|query|destination|ll|center)=(-?\d{1,3}\.\d+),\s*(-?\d{1,3}\.\d+)"""),
                Regex("""!3d(-?\d{1,3}\.\d+)!4d(-?\d{1,3}\.\d+)"""),
            )
            for (p in patterns) {
                val m = p.find(urlDecode(link)) ?: continue
                val la = m.groupValues[1].toDoubleOrNull(); val lo = m.groupValues[2].toDoubleOrNull()
                if (la != null && lo != null && la in -90.0..90.0 && lo in -180.0..180.0) return la to lo
            }
            return null
        }
    }
}

object ChurchRepository {
    const val FILE = "church.json"
    private val _services = MutableStateFlow<List<ChurchService>>(emptyList())
    private var loaded = false
    val services: StateFlow<List<ChurchService>> get() { ensure(); return _services }

    private fun ensure() { if (!loaded) { loaded = true; _services.value = read() } }

    suspend fun upsert(s: ChurchService) {
        ensure()
        save(if (_services.value.any { it.id == s.id }) _services.value.map { if (it.id == s.id) s else it } else _services.value + s)
    }

    suspend fun delete(id: Long) { ensure(); save(_services.value.filterNot { it.id == id }) }

    /** Replaces the whole list in one write. */
    fun setAll(list: List<ChurchService>) { ensure(); save(list) }

    fun reload() { loaded = true; _services.value = read() }

    private fun save(list: List<ChurchService>) {
        _services.value = list
        AppFiles.write(FILE, AppJson.encodeToString(ListSerializer(ChurchService.serializer()), list))
    }

    private fun read(): List<ChurchService> = runCatching {
        AppJson.decodeFromString(ListSerializer(ChurchService.serializer()), AppFiles.read(FILE) ?: return emptyList())
    }.getOrDefault(emptyList())
}
