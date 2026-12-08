package com.biblewordings.app.platform

import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

/** Small date/time helpers on top of kotlinx-datetime. */
object Time {
    val zone: TimeZone get() = TimeZone.currentSystemDefault()
    fun nowMillis(): Long = Clock.System.now().toEpochMilliseconds()
    fun today(): LocalDate = Clock.System.todayIn(zone)
    fun now(): LocalDateTime = Clock.System.now().toLocalDateTime(zone)
    fun hour(): Int = now().hour

    fun plusDays(d: LocalDate, n: Int): LocalDate = d.plus(DatePeriod(days = n))
    fun at(d: LocalDate, t: LocalTime): LocalDateTime = d.atTime(t)

    fun parseHm(hhmm: String): LocalTime? = runCatching {
        val (h, m) = hhmm.split(":").map { it.trim().toInt() }
        LocalTime(h, m)
    }.getOrNull()

    fun hm(h: Int, m: Int) = h.toString().padStart(2, '0') + ":" + m.toString().padStart(2, '0')

    /** "21:00" -> "9:00 PM" */
    fun label12(hhmm: String): String {
        val t = parseHm(hhmm) ?: return hhmm
        val h = if (t.hour % 12 == 0) 12 else t.hour % 12
        return "$h:" + t.minute.toString().padStart(2, '0') + if (t.hour < 12) " AM" else " PM"
    }

    private val MONTHS_EN = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    private val MONTHS_TA = listOf("ஜனவரி", "பிப்ரவரி", "மார்ச்", "ஏப்ரல்", "மே", "ஜூன்", "ஜூலை", "ஆகஸ்ட்", "செப்டம்பர்", "அக்டோபர்", "நவம்பர்", "டிசம்பர்")
    private val DAYS_EN = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    private val DAYS_TA = listOf("திங்கள்", "செவ்வாய்", "புதன்", "வியாழன்", "வெள்ளி", "சனி", "ஞாயிறு")

    fun monthName(m: Int, tamil: Boolean) = (if (tamil) MONTHS_TA else MONTHS_EN)[m - 1]
    fun dayName(isoDay: Int, tamil: Boolean) = (if (tamil) DAYS_TA else DAYS_EN)[isoDay - 1]

    /** "Monday, 7 December" */
    fun longDate(d: LocalDate, tamil: Boolean) =
        dayName(d.dayOfWeek.ordinal + 1, tamil) + ", ${d.dayOfMonth} " + monthName(d.monthNumber, tamil)

    /** "7 Dec 2026" */
    fun shortDate(d: LocalDate, tamil: Boolean) =
        "${d.dayOfMonth} " + monthName(d.monthNumber, tamil).let { if (tamil) it else it.take(3) } + " ${d.year}"

    /** "December 2026" */
    fun monthYear(d: LocalDate, tamil: Boolean) = monthName(d.monthNumber, tamil) + " ${d.year}"
}

/** Percent-encodes a string for use in a URL query. */
fun urlEncode(s: String): String = buildString {
    s.encodeToByteArray().forEach { b ->
        val c = b.toInt() and 0xff
        val ch = c.toChar()
        if (ch.isLetterOrDigit() && c < 128 || ch in "-_.~") append(ch)
        else append('%').append(c.toString(16).uppercase().padStart(2, '0'))
    }
}

/** Decodes %XX escapes (and + as space). */
fun urlDecode(s: String): String {
    val out = ArrayList<Byte>()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '%' && i + 2 < s.length) {
            val v = s.substring(i + 1, i + 3).toIntOrNull(16)
            if (v != null) { out.add(v.toByte()); i += 3; continue }
        }
        if (c == '+') out.add(' '.code.toByte()) else c.toString().encodeToByteArray().forEach { out.add(it) }
        i++
    }
    return out.toByteArray().decodeToString()
}

/** "12.34567" with [decimals] digits, without String.format. */
fun Double.fixed(decimals: Int): String {
    var f = 1.0; repeat(decimals) { f *= 10 }
    val r = kotlin.math.round(this * f) / f
    val s = r.toString()
    val dot = s.indexOf('.')
    return if (dot < 0) s + "." + "0".repeat(decimals) else s.padEnd(dot + 1 + decimals, '0').take(dot + 1 + decimals)
}
