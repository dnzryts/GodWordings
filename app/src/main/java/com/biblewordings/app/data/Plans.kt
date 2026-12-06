package com.biblewordings.app.data

/** A Bible reading plan: each day is a list of (book, chapter). */
data class ReadingPlan(
    val id: String,
    val nameEn: String, val nameTa: String,
    val descEn: String, val descTa: String,
    val days: List<List<Pair<Int, Int>>>,
) {
    fun name(l: Lang) = if (l == Lang.TA) nameTa else nameEn
    fun desc(l: Lang) = if (l == Lang.TA) descTa else descEn
}

object Plans {
    @Volatile private var cache: List<ReadingPlan>? = null

    fun all(bible: BibleRepository): List<ReadingPlan> = cache ?: synchronized(this) {
        cache ?: build(bible).also { cache = it }
    }

    fun byId(bible: BibleRepository, id: String) = all(bible).firstOrNull { it.id == id }

    private fun spread(chapters: List<Pair<Int, Int>>, days: Int): List<List<Pair<Int, Int>>> =
        (0 until days).map { d -> chapters.subList(d * chapters.size / days, (d + 1) * chapters.size / days) }

    private fun build(bible: BibleRepository): List<ReadingPlan> {
        val all = bible.pages
        val nt = all.filter { it.first >= 40 }
        val gospels = all.filter { it.first in 40..43 }
        val pp = (1..31).map { d ->
            val ps = if (d <= 30) ((d - 1) * 5 + 1..d * 5).map { 19 to it } else emptyList()
            listOf(20 to d) + ps
        }
        return listOf(
            ReadingPlan("gospels30", "Gospels in 30 days", "30 நாட்களில் சுவிசேஷங்கள்",
                "Matthew, Mark, Luke and John — about 3 chapters a day.",
                "மத்தேயு, மாற்கு, லூக்கா, யோவான் — தினமும் சுமார் 3 அதிகாரங்கள்.", spread(gospels, 30)),
            ReadingPlan("pp31", "Psalms & Proverbs in 31 days", "31 நாட்களில் சங்கீதம் & நீதிமொழிகள்",
                "One chapter of Proverbs and five Psalms each day.",
                "தினமும் நீதிமொழிகளில் ஒரு அதிகாரமும் ஐந்து சங்கீதங்களும்.", pp),
            ReadingPlan("nt90", "New Testament in 90 days", "90 நாட்களில் புதிய ஏற்பாடு",
                "All 260 chapters of the New Testament, about 3 a day.",
                "புதிய ஏற்பாட்டின் 260 அதிகாரங்கள், தினமும் சுமார் 3.", spread(nt, 90)),
            ReadingPlan("year", "Bible in a year", "ஒரு வருடத்தில் வேதாகமம்",
                "Genesis to Revelation, 1,189 chapters in 365 days.",
                "ஆதியாகமம் முதல் வெளிப்படுத்தல் வரை, 365 நாட்களில் 1,189 அதிகாரங்கள்.", spread(all, 365)),
        )
    }

    /** "Genesis 1-3, Exodus 1" */
    fun label(bible: BibleRepository, day: List<Pair<Int, Int>>, lang: Lang): String =
        day.groupBy { it.first }.entries.joinToString(", ") { (b, chs) ->
            val name = bible.book(b).name(lang)
            val first = chs.first().second; val last = chs.last().second
            if (first == last) "$name $first" else "$name $first-$last"
        }
}
