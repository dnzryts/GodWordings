package com.biblewordings.app.platform

import com.biblewordings.app.data.Lang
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

    private val MONTHS = mapOf(
        Lang.EN to listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"),
        Lang.TA to listOf("ஜனவரி", "பிப்ரவரி", "மார்ச்", "ஏப்ரல்", "மே", "ஜூன்", "ஜூலை", "ஆகஸ்ட்", "செப்டம்பர்", "அக்டோபர்", "நவம்பர்", "டிசம்பர்"),
        Lang.ID to listOf("Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember"),
    )
    private val DAYS = mapOf(
        Lang.EN to listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"),
        Lang.TA to listOf("திங்கள்", "செவ்வாய்", "புதன்", "வியாழன்", "வெள்ளி", "சனி", "ஞாயிறு"),
        Lang.ZH to listOf("星期一", "星期二", "星期三", "星期四", "星期五", "星期六", "星期日"),
        Lang.ID to listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"),
        Lang.VI to listOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật"),
    )

    fun monthName(m: Int, l: Lang): String = when (l) {
        Lang.ZH -> "${m}月"
        Lang.VI -> "tháng $m"
        else -> MONTHS.getValue(l)[m - 1]
    }
    fun dayName(isoDay: Int, l: Lang): String = DAYS.getValue(l)[isoDay - 1]

    /** Short weekday label for chips: "Mon", "周一", "Sen", "T2". */
    fun dayShort(isoDay: Int, l: Lang): String = when (l) {
        Lang.ZH -> "周" + "一二三四五六日"[isoDay - 1]
        Lang.VI -> if (isoDay == 7) "CN" else "T${isoDay + 1}"
        Lang.TA -> dayName(isoDay, l)
        else -> dayName(isoDay, l).take(3)
    }

    /** "Monday, 7 December" */
    fun longDate(d: LocalDate, l: Lang): String = when (l) {
        Lang.ZH -> "${d.monthNumber}月${d.dayOfMonth}日 " + dayName(d.dayOfWeek.ordinal + 1, l)
        Lang.VI -> dayName(d.dayOfWeek.ordinal + 1, l) + ", ${d.dayOfMonth} tháng ${d.monthNumber}"
        else -> dayName(d.dayOfWeek.ordinal + 1, l) + ", ${d.dayOfMonth} " + monthName(d.monthNumber, l)
    }

    /** "7 Dec 2026" */
    fun shortDate(d: LocalDate, l: Lang): String = when (l) {
        Lang.ZH -> "${d.year}年${d.monthNumber}月${d.dayOfMonth}日"
        Lang.VI -> "${d.dayOfMonth}/${d.monthNumber}/${d.year}"
        Lang.TA -> "${d.dayOfMonth} " + monthName(d.monthNumber, l) + " ${d.year}"
        else -> "${d.dayOfMonth} " + monthName(d.monthNumber, l).take(3) + " ${d.year}"
    }

    /** "December 2026" */
    fun monthYear(d: LocalDate, l: Lang): String = when (l) {
        Lang.ZH -> "${d.year}年${d.monthNumber}月"
        Lang.VI -> "Tháng ${d.monthNumber}/${d.year}"
        else -> monthName(d.monthNumber, l) + " ${d.year}"
    }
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
