package com.biblewordings.app.community

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

// Features that help a church pray, read and give thanks together:
// prayer chain, verse reflections, a church reading plan and a testimony wall.

/** A member's response to the pastor's verse of the day: an "Amen" and/or a short reflection. */
data class Reflection(val uid: String, val name: String, val text: String, val amen: Boolean, val at: Instant?)

/** A testimony or answered prayer. Others see it once a pastor or leader approves it. */
data class Testimony(
    val id: String, val uid: String, val name: String, val text: String,
    val approved: Boolean, val createdAt: Instant?, val approvedAt: Instant?, val praises: Int,
)

/** One member's progress in the church reading plan: the plan days they've read. */
data class PlanProgress(val uid: String, val name: String, val planId: String, val start: String, val done: Set<Int>, val at: Instant?)

/** A day's reading: chapters (book number, chapter) in order. */
data class PlanDay(val index: Int, val chapters: List<Pair<Int, Int>>)

/** Reading plans a pastor can choose for the church. */
object ReadingPlans {
    data class Plan(val id: String, val en: String, val ta: String, val firstBook: Int, val lastBook: Int, val days: Int)

    val all = listOf(
        Plan("gospels30", "The Gospels in 30 days", "சுவிசேஷங்கள் 30 நாட்களில்", 40, 43, 30),
        Plan("nt90", "New Testament in 90 days", "புதிய ஏற்பாடு 90 நாட்களில்", 40, 66, 90),
        Plan("psalms30", "Psalms in 30 days", "சங்கீதம் 30 நாட்களில்", 19, 19, 30),
        Plan("proverbs31", "Proverbs in 31 days", "நீதிமொழிகள் 31 நாட்களில்", 20, 20, 31),
        Plan("acts28", "Acts in 28 days", "அப்போஸ்தலர் 28 நாட்களில்", 44, 44, 28),
        Plan("bible365", "Whole Bible in a year", "முழு வேதாகமம் ஒரு வருடத்தில்", 1, 66, 365),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id }

    /** Splits the plan's chapters evenly over its days, in Bible order. [chaptersOf] gives each book's chapter count. */
    fun days(plan: Plan, chaptersOf: (Int) -> Int): List<PlanDay> {
        val chapters = (plan.firstBook..plan.lastBook).flatMap { b -> (1..chaptersOf(b)).map { b to it } }
        if (chapters.isEmpty()) return emptyList()
        return (0 until plan.days).map { d ->
            val from = chapters.size * d / plan.days
            val to = chapters.size * (d + 1) / plan.days
            PlanDay(d, chapters.subList(from, maxOf(to, from + 1).coerceAtMost(chapters.size)))
        }
    }

    /** Which plan day [today] is (0-based), or null before the start / after the end. */
    fun dayIndex(plan: Plan, start: String, today: LocalDate): Int? {
        val s = runCatching { LocalDate.parse(start) }.getOrNull() ?: return null
        val i = s.daysUntil(today)
        return if (i in 0 until plan.days) i else null
    }

    /** Days in a row read up to today (or yesterday, if today isn't read yet). */
    fun streak(done: Set<Int>, todayIndex: Int): Int {
        var i = if (todayIndex in done) todayIndex else todayIndex - 1
        var n = 0
        while (i >= 0 && i in done) { n++; i-- }
        return n
    }
}
