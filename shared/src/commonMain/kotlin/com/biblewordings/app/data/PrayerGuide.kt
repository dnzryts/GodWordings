package com.biblewordings.app.data

/** Bilingual guided-prayer content (A.C.T.S. pattern) and the Lord's Prayer. */
data class PrayerStep(
    val titleEn: String, val titleTa: String,
    val descEn: String, val descTa: String,
    val promptsEn: List<String>, val promptsTa: List<String>,
    val verseRefEn: String, val verseRefTa: String,
) {
    fun title(l: Lang) = if (l == Lang.TA) titleTa else titleEn
    fun desc(l: Lang) = if (l == Lang.TA) descTa else descEn
    fun prompts(l: Lang) = if (l == Lang.TA) promptsTa else promptsEn
    fun ref(l: Lang) = if (l == Lang.TA) verseRefTa else verseRefEn
}

object PrayerGuide {
    val steps = listOf(
        PrayerStep(
            "Adoration — Praise God", "துதித்தல் — தேவனைப் போற்றுதல்",
            "Begin by worshipping God for who He is: holy, loving, faithful.",
            "தேவன் யார் என்பதற்காக — பரிசுத்தர், அன்புள்ளவர், உண்மையுள்ளவர் — அவரைத் துதித்துத் தொடங்குங்கள்.",
            listOf("Lord, You are worthy of all praise…", "Thank You for being my Shepherd…"),
            listOf("ஆண்டவரே, நீர் எல்லாத் துதிக்கும் பாத்திரர்…", "என் மேய்ப்பராயிருப்பதற்காக நன்றி…"),
            "Psalm 150:6", "சங்கீதம் 150:6",
        ),
        PrayerStep(
            "Confession — Open your heart", "அறிக்கையிடுதல் — இருதயத்தைத் திறத்தல்",
            "Quietly bring your mistakes to Him and receive His forgiveness.",
            "உங்கள் தவறுகளை அமைதியாக அவரிடம் அறிக்கையிட்டு, அவருடைய மன்னிப்பைப் பெற்றுக்கொள்ளுங்கள்.",
            listOf("Search my heart, O God…", "Forgive me for…"),
            listOf("தேவனே, என் இருதயத்தை ஆராய்ந்து பாரும்…", "என்னை மன்னியும்…"),
            "1 John 1:9", "1 யோவான் 1:9",
        ),
        PrayerStep(
            "Thanksgiving — Count blessings", "நன்றி செலுத்துதல் — ஆசீர்வாதங்களை எண்ணுதல்",
            "Thank Him for specific blessings — family, health, provision, answered prayers.",
            "குடும்பம், சுகம், தேவைகள் சந்திக்கப்பட்டது, பதில் கிடைத்த ஜெபங்கள் — குறிப்பாக நன்றி சொல்லுங்கள்.",
            listOf("Thank You for my family…", "Thank You for answering…"),
            listOf("என் குடும்பத்துக்காக நன்றி…", "என் ஜெபத்துக்குப் பதில் தந்ததற்காக நன்றி…"),
            "1 Thessalonians 5:18", "1 தெசலோனிக்கேயர் 5:18",
        ),
        PrayerStep(
            "Supplication — Ask & intercede", "வேண்டுதல் — கேட்டல் & பரிந்து பேசுதல்",
            "Bring your needs and pray for others: family, church, pastor, nation, the sick.",
            "உங்கள் தேவைகளையும், குடும்பம், சபை, போதகர், தேசம், வியாதியஸ்தர் ஆகியோருக்காகவும் ஜெபியுங்கள்.",
            listOf("Lord, I bring before You…", "Bless my pastor and church…", "Heal and comfort…"),
            listOf("ஆண்டவரே, இதை உம் சமுகத்தில் கொண்டு வருகிறேன்…", "என் போதகரையும் சபையையும் ஆசீர்வதியும்…", "சுகமும் ஆறுதலும் தாரும்…"),
            "Philippians 4:6", "பிலிப்பியர் 4:6",
        ),
    )

    const val LORDS_PRAYER_REF_EN = "Matthew 6:9-13"
    const val LORDS_PRAYER_REF_TA = "மத்தேயு 6:9-13"

    const val LORDS_PRAYER_EN =
        "Our Father which art in heaven, Hallowed be thy name. Thy kingdom come, Thy will be done in earth, as it is in heaven. " +
        "Give us this day our daily bread. And forgive us our debts, as we forgive our debtors. " +
        "And lead us not into temptation, but deliver us from evil: For thine is the kingdom, and the power, and the glory, for ever. Amen."

    const val LORDS_PRAYER_TA =
        "பரமண்டலங்களிலிருக்கிற எங்கள் பிதாவே, உம்முடைய நாமம் பரிசுத்தப்படுவதாக; உம்முடைய ராஜ்யம் வருவதாக; " +
        "உம்முடைய சித்தம் பரமண்டலத்திலே செய்யப்படுகிறதுபோல பூமியிலேயும் செய்யப்படுவதாக. " +
        "எங்களுக்கு வேண்டிய ஆகாரத்தை இன்று எங்களுக்குத் தாரும். எங்கள் கடனாளிகளுக்கு நாங்கள் மன்னிக்கிறதுபோல எங்கள் கடன்களை எங்களுக்கு மன்னியும். " +
        "எங்களைச் சோதனைக்குட்படப்பண்ணாமல், தீமையினின்று எங்களை இரட்சித்துக்கொள்ளும்; ராஜ்யமும், வல்லமையும், மகிமையும் என்றென்றைக்கும் உம்முடையவைகளே, ஆமென்."
}
