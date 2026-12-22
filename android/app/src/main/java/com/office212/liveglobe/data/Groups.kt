package com.office212.liveglobe.data

/**
 * Stations and channels by category, each in one category only, so a list can be read as "news, music, sports…".
 * Channels carry the playlist's category. Radio has only the directory's free tags, and about a third of the stations have none or
 * tags that say nothing ("ilstations"), so the known stations are placed by hand and the rest by what their tags and name say.
 */
object Groups {
    const val OTHER = "other"

    class Section(val key: String, val items: List<Station>)

    /** radio categories in the order they are shown */
    private val radio = linkedMapOf(
        "news" to ("חדשות ואקטואליה" to "News and talk"),
        "hits" to ("להיטים ומוזיקה" to "Hits and music"),
        "israeli" to ("ישראלית ומזרחית" to "Israeli and Mizrahi"),
        "religious" to ("דת ומסורת" to "Religious"),
        "local" to ("תחנות אזוריות" to "Local stations"),
        "rock" to ("רוק ואלטרנטיב" to "Rock and alternative"),
        "electronic" to ("אלקטרונית ודאנס" to "Electronic and dance"),
        "hiphop" to ("היפ הופ ו־R&B" to "Hip hop and R&B"),
        "jazz" to ("ג'אז, בלוז וסול" to "Jazz, blues and soul"),
        "classical" to ("קלאסית" to "Classical"),
        "oldies" to ("נוסטלגיה" to "Oldies"),
        "calm" to ("רגוע ורומנטי" to "Calm and romantic"),
        "country" to ("קאנטרי ופולק" to "Country and folk"),
        "world" to ("מוזיקת עולם" to "World music"),
        "kids" to ("ילדים" to "Kids"),
        "sports" to ("ספורט" to "Sports"),
        "culture" to ("תרבות וספרות" to "Culture and spoken word"))

    /** the dictionary's stations (data/catalog.json), by what they broadcast */
    private val known = mapOf(
        "galatz" to "news", "kan-bet" to "news", "103fm" to "news", "galei-israel" to "news",
        "glglz" to "hits", "kan-88" to "hits", "radios" to "hits", "eco99" to "hits",
        "kan-gimel" to "israeli", "lev-hamedina" to "israeli",
        "kol-barama" to "religious", "kol-chai" to "religious", "kol-chai-music" to "religious",
        "jerusalem-101" to "local", "tlv-102" to "local", "haifa-1075" to "local", "kol-rega" to "local", "darom-97" to "local", "darom-1015" to "local",
        "90fm" to "local", "tzafon-1045" to "local", "ashams" to "local", "kol-hagalil" to "local",
        "hakatze" to "rock", "kan-musica" to "classical", "radius-nostalgia" to "oldies", "kan-tarbut" to "culture", "kan-reka" to "culture")

    /** the dictionary's channels: the playlist leaves some without a category and calls ONE "general" */
    private val knownTv = mapOf(
        "kan-11" to "general", "keshet-12" to "general", "reshet-13" to "general", "now-14" to "general", "makan-33" to "general", "channel-9" to "general", "channel-24" to "general",
        "i24-he" to "news", "i24-fr" to "news", "i24-ar" to "news", "sport5" to "sports", "sport5-plus" to "sports", "sport5-live" to "sports", "sport5-gold" to "sports",
        "sport5-stars" to "sports", "sport5-max" to "sports", "sport5-4k" to "sports", "one" to "sports", "one2" to "sports", "knesset" to "legislative",
        "kan-edu" to "kids", "yeladim" to "kids", "kochavim" to "kids", "junior" to "kids", "logi" to "kids", "yoyo" to "kids", "yalduti" to "kids",
        "hidabroot" to "religious", "kabbalah-tv" to "religious", "eretz" to "entertainment", "comedy" to "comedy", "teva" to "documentary", "economy" to "business", "savri" to "cooking")

    private val words = listOf(
        "kids" to "\\b(kids|children|disney|lullab(y|ies)|bedtime)\\b|ילדים|детск",
        "religious" to "\\b(jewish|judaism|torah|breslev|chabad|hasidic|yehudi|kol hai|christian\\w*|gospel|catholic|church|bible|biblia|worship|prayer|islam\\w*|quran|relig\\w*|spiritual)\\b|kabbal|דתי|תורה|תפיל|קבלה|ברסלב|חסיד|יהוד|христ|мессиан",
        "sports" to "\\b(sports?|football|soccer|baseball)\\b|ספורט",
        "classical" to "\\b(classical|classic music|opera|baroque|orchestral|symphon\\w*|chamber)\\b|קלאסית",
        "israeli" to "\\b(israeli( \\w+)?|mizra\\w+|oriental)\\b|מזרחי|ים.תיכוני|ישראלית|מוזיקה עברית|שירים עבריים",
        "jazz" to "\\b(jazz|blues|soul|funk|swing|big band|motown)\\b|ג'אז|בלוז",
        "hiphop" to "\\b(hip.?hop|rap|trap|r&b\\w*|rnb|urban)\\b|היפ הופ",
        "rock" to "\\b(\\w* ?rock|metal|punk|indie|indy|alternative|grunge|britpop|ska)\\b|רוק(?![א-ת])",
        "electronic" to "\\b(electro\\w*|edm|house|techno|trance|psytrance|dance|eurodance|club|dubstep|drum (and|&) bass|idm|synthwave|disco)\\b|טראנס|דאנס",
        "country" to "\\b(country|folk|bluegrass|americana)\\b",
        "oldies" to "\\b(oldies|nostalgia|retro|vintage|classic hits|(19)?[5-9]0'?s)\\b|נוסטלג",
        "calm" to "\\b(chill\\w*|ambient|lounge|relax\\w*|easy listening|sleep|meditation|love( songs)?|romantic|new age|downtempo|spa|soft)\\b|רגוע|רומנטי",
        "world" to "\\b(world( music)?|latin\\w*|reggae\\w*|salsa|k-?pop|bollywood|greek( music)?|arabic|turkish|flamenco|ethnic|international)\\b",
        "news" to "\\b(news|talk|politic\\w*|current affairs|information|business)\\b|חדשות|אקטואליה|новост",
        "culture" to "\\b(cultur\\w*|literature|literary|audiobooks?|books|comedy|old time radio|otr|drama|education\\w*|science|poetry)\\b|תרבות|ספרות",
        "hits" to "\\b(hits?|top.?40|pop|adult contemporary|variety|covers|legends|movies|soundtrack|eurovision)\\b|להיטים",
        "local" to "\\b(local( \\w+)?|regional|community|college)\\b|אזורי").map { it.first to Regex(it.second) }
    private val plainMusic = Regex("\\bmusic\\b|מוזיקה|מוסיקה|музык")

    /** a channel without a category whose name says it */
    private val tvWords = listOf("kids" to "\\b(baby|kids|junior|cartoons?)\\b", "sports" to "\\bsports?\\b", "comedy" to "\\bcomedy\\b", "music" to "\\bmusic\\b", "series" to "\\b(drama|series)\\b",
        "documentary" to "\\b(doco|docu\\w*)\\b", "cooking" to "\\b(food|cooking|kitchen)\\b", "movies" to "\\b(movies?|cinema|films?)\\b", "news" to "\\bnews\\b").map { it.first to Regex(it.second) }

    fun of(s: Station): String = if (s.isTv) knownTv[s.canon] ?: s.group.ifEmpty { val n = s.name.lowercase(); tvWords.firstOrNull { it.second.containsMatchIn(n) }?.first ?: OTHER }
        else known[s.canon] ?: byWords(s)

    /** The category most of the tags point at; the name counts for more than a tag, since a station names itself after what it plays. */
    private fun byWords(s: Station): String {
        val name = s.name.lowercase(); val tags = s.tags.map { it.lowercase() }
        var best = ""; var top = 0
        for ((k, rx) in words) {
            val n = (if (rx.containsMatchIn(name)) 3 else 0) + tags.count { rx.containsMatchIn(it) }
            if (n > top) { top = n; best = k }
        }
        return best.ifEmpty { if (plainMusic.containsMatchIn(name) || tags.any { plainMusic.containsMatchIn(it) }) "hits" else OTHER }
    }

    /** The list as categories, in a steady order with "more" last; inside each, the list's own order with the known stations first. */
    fun sections(list: List<Station>): List<Section> {
        if (list.isEmpty()) return emptyList()
        val by = list.groupBy { (if (it.isTv) "tv:" else "r:") + of(it) }
        val order = listOf("tv:general") + Browse.tvCats.keys.map { "tv:$it" } + "tv:$OTHER" + radio.keys.map { "r:$it" } + "r:$OTHER"
        return (order.distinct().filter { it in by } + (by.keys - order.toSet())).map { k -> Section(k, by[k]!!.sortedBy { it.canonOrder }) }
    }

    fun name(key: String, he: Boolean): String {
        val k = key.substringAfter(':')
        return if (key.startsWith("tv:")) { if (k == OTHER) (if (he) "עוד ערוצים" else "More channels") else Browse.tvCatName(k, he) }
        else radio[k]?.let { if (he) it.first else it.second } ?: if (he) "עוד תחנות" else "More stations"
    }
}
