package com.biblewordings.app.data

/** Gentle milestones on the spiritual journey, worked out from [Progress] (nothing extra is stored). */
object Badges {
    data class Badge(val id: String, val emoji: String, val en: String, val ta: String, val enHow: String, val taHow: String, val earned: Boolean, val progress: Float)

    private fun bookChapters(p: Progress, books: IntRange, chaptersOf: (Int) -> Int): Pair<Int, Int> {
        val total = books.sumOf { chaptersOf(it) }
        val read = p.chapters.count { k -> k.substringBefore(':').toIntOrNull()?.let { it in books } == true }
        return read to total
    }

    fun all(p: Progress, chaptersOf: (Int) -> Int): List<Badge> {
        val streak = p.streak
        val best = bestStreak(p.activeDays)
        fun ratio(a: Int, b: Int) = if (b == 0) 0f else (a.toFloat() / b).coerceIn(0f, 1f)
        val (gos, gosT) = bookChapters(p, 40..43, chaptersOf)
        val (ps, psT) = bookChapters(p, 19..19, chaptersOf)
        val (nt, ntT) = bookChapters(p, 40..66, chaptersOf)
        val (all, allT) = bookChapters(p, 1..66, chaptersOf)
        val prayDays = p.days(Step.PRAY).size
        val fullDays = p.days(Step.READ).intersect(p.days(Step.PRAY)).intersect(p.days(Step.REFLECT)).intersect(p.days(Step.SHARE)).size
        return listOf(
            Badge("first", "🌱", "First steps", "முதல் அடி", "Read or pray on your first day", "முதல் நாளில் வாசியுங்கள் அல்லது ஜெபியுங்கள்", p.activeDays.isNotEmpty(), if (p.activeDays.isNotEmpty()) 1f else 0f),
            Badge("week", "🔥", "7 days in the Word", "வசனத்தில் 7 நாட்கள்", "A 7-day streak", "7 நாள் தொடர்ச்சி", best >= 7, ratio(maxOf(streak, best), 7)),
            Badge("month", "🌟", "30-day streak", "30 நாள் தொடர்ச்சி", "30 days in a row", "தொடர்ந்து 30 நாட்கள்", best >= 30, ratio(maxOf(streak, best), 30)),
            Badge("journey", "🕊️", "A full day with God", "தேவனோடு முழு நாள்", "Read, reflect, pray and share in one day", "ஒரே நாளில் வாசி, சிந்தி, ஜெபி, பகிர்", fullDays >= 1, if (fullDays >= 1) 1f else 0f),
            Badge("prayer", "🙏", "Prayer warrior", "ஜெப வீரர்", "Pray on 30 days", "30 நாட்கள் ஜெபியுங்கள்", prayDays >= 30, ratio(prayDays, 30)),
            Badge("share", "💌", "Encourager", "உற்சாகப்படுத்துபவர்", "Share 10 verses", "10 வசனங்களைப் பகிருங்கள்", p.shares >= 10, ratio(p.shares, 10)),
            Badge("gospels", "✝️", "The Gospels", "சுவிசேஷங்கள்", "Read Matthew, Mark, Luke and John", "மத்தேயு, மாற்கு, லூக்கா, யோவான் வாசியுங்கள்", gos >= gosT && gosT > 0, ratio(gos, gosT)),
            Badge("psalms", "🎵", "Psalms", "சங்கீதங்கள்", "Read all 150 Psalms", "150 சங்கீதங்களையும் வாசியுங்கள்", ps >= psT && psT > 0, ratio(ps, psT)),
            Badge("nt", "📜", "New Testament", "புதிய ஏற்பாடு", "Read the whole New Testament", "முழு புதிய ஏற்பாட்டையும் வாசியுங்கள்", nt >= ntT && ntT > 0, ratio(nt, ntT)),
            Badge("bible", "👑", "Whole Bible", "முழு வேதாகமம்", "Read every chapter of the Bible", "வேதாகமத்தின் எல்லா அதிகாரங்களையும் வாசியுங்கள்", all >= allT && allT > 0, ratio(all, allT)),
        )
    }

    /** Longest run of consecutive active days. */
    fun bestStreak(days: Set<String>): Int {
        val sorted = days.mapNotNull { runCatching { kotlinx.datetime.LocalDate.parse(it) }.getOrNull() }.sorted()
        var best = 0; var run = 0; var prev: kotlinx.datetime.LocalDate? = null
        for (d in sorted) {
            run = if (prev != null && prev.toEpochDays() + 1 == d.toEpochDays()) run + 1 else 1
            if (run > best) best = run
            prev = d
        }
        return best
    }
}
