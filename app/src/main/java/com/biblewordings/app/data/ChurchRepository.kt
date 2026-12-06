package com.biblewordings.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** A church service: weekly on some days, or once on a date; with place and an optional reminder. */
data class ChurchService(
    val id: Long,
    val title: String,
    val days: Set<Int> = emptySet(),   // ISO day of week: 1 = Monday … 7 = Sunday
    val oneDate: String = "",          // yyyy-MM-dd for a one-time service, else blank
    val time: String = "09:00",        // HH:mm
    val church: String = "",
    val address: String = "",
    val mapUrl: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val remind: Int = 30,              // minutes before; 0 = at start; -1 = no reminder
) {
    val weekly: Boolean get() = oneDate.isBlank()
    val hasPlace: Boolean get() = lat != null || mapUrl.isNotBlank() || church.isNotBlank() || address.isNotBlank()

    fun localTime(): LocalTime = runCatching {
        val (h, m) = time.split(":").map { it.toInt() }; LocalTime.of(h, m)
    }.getOrDefault(LocalTime.of(9, 0))

    /** Next start after [now], or null for a one-time service already past. */
    fun nextAt(now: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        val t = localTime()
        if (!weekly) return runCatching { LocalDate.parse(oneDate).atTime(t) }.getOrNull()?.takeIf { it.isAfter(now) }
        for (i in 0..7) {
            val d = now.toLocalDate().plusDays(i.toLong())
            if (d.dayOfWeek.value in days) {
                val dt = d.atTime(t)
                if (dt.isAfter(now)) return dt
            }
        }
        return null
    }

    /** Google Maps directions to the church (opens the Maps app when installed). */
    fun directionsUri(): Uri = when {
        lat != null && lng != null -> Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
        mapUrl.isNotBlank() -> Uri.parse(mapUrl)
        else -> Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(listOf(church, address).filter { it.isNotBlank() }.joinToString(", ")))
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
                val m = p.find(Uri.decode(link)) ?: continue
                val la = m.groupValues[1].toDoubleOrNull(); val lo = m.groupValues[2].toDoubleOrNull()
                if (la != null && lo != null && la in -90.0..90.0 && lo in -180.0..180.0) return la to lo
            }
            return null
        }
    }
}

class ChurchRepository private constructor(private val file: File) {
    private val _services = MutableStateFlow(read())
    val services: StateFlow<List<ChurchService>> = _services

    suspend fun upsert(s: ChurchService) = save(
        if (_services.value.any { it.id == s.id }) _services.value.map { if (it.id == s.id) s else it } else _services.value + s
    )

    suspend fun delete(id: Long) = save(_services.value.filterNot { it.id == id })

    fun reload() { _services.value = read() }

    private suspend fun save(list: List<ChurchService>) {
        _services.value = list
        withContext(Dispatchers.IO) { JsonFiles.write(file, toJson(list).toString()) }
    }

    private fun read(): List<ChurchService> {
        val text = JsonFiles.read(file) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(text)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val d = o.optJSONArray("days") ?: JSONArray()
                ChurchService(
                    id = o.getLong("id"), title = o.optString("title"),
                    days = (0 until d.length()).map { d.getInt(it) }.toSet(),
                    oneDate = o.optString("date"), time = o.optString("time", "09:00"),
                    church = o.optString("church"), address = o.optString("address"), mapUrl = o.optString("map"),
                    lat = if (o.has("lat")) o.getDouble("lat") else null, lng = if (o.has("lng")) o.getDouble("lng") else null,
                    remind = o.optInt("remind", 30),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun toJson(list: List<ChurchService>) = JSONArray().apply {
        list.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id); put("title", s.title); put("days", JSONArray(s.days.sorted())); put("date", s.oneDate)
                put("time", s.time); put("church", s.church); put("address", s.address); put("map", s.mapUrl)
                s.lat?.let { put("lat", it) }; s.lng?.let { put("lng", it) }; put("remind", s.remind)
            })
        }
    }

    companion object {
        const val FILE = "church.json"
        @Volatile private var instance: ChurchRepository? = null
        fun get(context: Context): ChurchRepository = instance ?: synchronized(this) {
            instance ?: ChurchRepository(File(context.applicationContext.filesDir, FILE)).also { instance = it }
        }
    }
}
