package com.office212.liveglobe.data

/**
 * Search the way the website does it (js/search.js): the Hebrew dictionary first ("הכי מתאים"),
 * then countries, then stations by name in the lists already on the phone. Radio Browser is asked
 * for anything else by the caller. Quotes, hyphens, spaces and final letters never matter.
 */
object Search {
    private fun keys(a: Alias) = (listOf(a.he) + a.aka).map { Text.norm(it) to " " + Text.words(it) + " " }.filter { it.first.isNotEmpty() }

    private fun keyScore(keys: List<Pair<String, String>>, nq: String, wq: String): Int {
        var best = 0
        for ((n, w) in keys) {
            val s = when {
                n == nq -> 100
                n.startsWith(nq) -> 80 - minOf(15, n.length - nq.length)
                nq.length >= 3 && n.contains(nq) -> 55
                n.length >= 2 && wq.contains(w) -> 40 + minOf(10, n.length)
                else -> 0
            }
            if (s > best) best = s
        }
        return best
    }

    /** Dictionary entries that answer the query, best first; weak matches drop out when a strong one exists. */
    fun aliases(cat: Catalog, q: String, kind: String? = "radio"): List<Alias> {
        val nq = Text.norm(q); if (nq.length < 2) return emptyList()
        val wq = " " + Text.words(q) + " "
        val hits = cat.aliases.filter { kind == null || it.kind == kind }
            .map { it to keyScore(keys(it), nq, wq) }.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Alias, Int>> { it.second }.thenBy { it.first.order })
        if (hits.isEmpty()) return emptyList()
        val top = hits[0].second
        return hits.filter { it.second >= top - 30 }.map { it.first }
    }

    fun isHe(s: String?) = s != null && s.any { it in '\u05d0'..'\u05ea' }

    // ---- consonant skeleton (the site's search.js): "קול ברמה" and "Kol Barama" both become "kl brm" ----
    private val HE = mapOf('א' to "", 'ב' to "b", 'ג' to "g", 'ד' to "d", 'ה' to "h", 'ו' to "", 'ז' to "z", 'ח' to "h", 'ט' to "t", 'י' to "", 'כ' to "k", 'ל' to "l", 'מ' to "m", 'נ' to "n", 'ס' to "s", 'ע' to "", 'פ' to "p", 'צ' to "z", 'ק' to "k", 'ר' to "r", 'ש' to "s", 'ת' to "t")
    private fun squeeze(s: String) = s.replace(Regex("(.)\\1+"), "$1")
    private fun skelWord(w0: String): String {
        if (w0.all { it.isDigit() }) return w0
        val out = if (isHe(w0)) {
            val w = w0.removeSuffix("ה")
            w.mapIndexed { i, c -> if (c == 'ו' && i == 0 && w.length > 1) "b" else HE[c] ?: if (c in 'a'..'z' || c.isDigit()) c.toString() else "" }.joinToString("")
        } else w0.replace(Regex("sch|sh"), "s").replace("tch", "c").replace(Regex("ch|kh"), "h").replace(Regex("tz|ts"), "z").replace("ph", "p").replace("th", "t")
            .replace(Regex("ck|q|c"), "k").replace("x", "ks").replace(Regex("[fp]"), "p").replace(Regex("[vw]"), "b").replace(Regex("[aeiouyj]"), "").replace(Regex("h$"), "")
        return squeeze(out)
    }
    fun skeleton(s: String?): List<String> = Text.words(s).replace(".", "").split(' ').map { skelWord(it) }.filter { it.isNotEmpty() }
    fun skelMatch(qs: List<String>, ns: List<String>) = qs.isNotEmpty() && qs.joinToString("").length >= 2 &&
        qs.all { q -> ns.any { n -> n == q || (q.length >= 3 && n.startsWith(q)) } }

    /** 4 = the name is the query, 3 = starts with it, 2 = contains it, 1 = sounds like it (Hebrew query, Latin name) */
    fun scoreItem(name: String, q: String, alias: String? = null): Int {
        val nq = Text.norm(q); if (nq.length < 2) return 0
        val names = listOfNotNull(name, alias)
        if (names.any { Text.norm(it) == nq }) return 4
        if (names.any { Text.norm(it).startsWith(nq) }) return 3
        if (names.any { Text.norm(it).contains(nq) }) return 2
        if (isHe(q)) { val qs = skeleton(q); if (names.any { !isHe(it) && skelMatch(qs, skeleton(it)) }) return 1 }
        return 0
    }
    fun matchList(list: Collection<Station>, q: String, min: Int = 1): List<Station> =
        list.mapIndexed { i, s -> Triple(s, scoreItem(s.name, q), i) }.filter { it.second >= min }.sortedWith(compareByDescending<Triple<Station, Int, Int>> { it.second }.thenBy { it.third }).map { it.first }

    /** Latin searches to run in place of a Hebrew name ("בי בי סי" → "BBC") */
    fun aliasQueries(cat: Catalog, q: String): List<String> {
        val nq = Text.norm(q); if (nq.length < 2) return emptyList()
        val wq = " " + Text.words(q) + " "
        return cat.queries.map { it to keyScore(keys(it), nq, wq) }.filter { it.second >= 70 }.sortedByDescending { it.second }.map { it.first.id }
    }
    private fun lev(a: String, b: String): Int {
        if (Math.abs(a.length - b.length) > 2) return 9
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) { val cur = IntArray(b.length + 1); cur[0] = i
            for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1); prev = cur }
        return prev[b.length]
    }
    /** "אולי התכוונתם ל…": dictionary names within a typo or two of the query */
    fun aliasNear(cat: Catalog, q: String, max: Int = 6): List<String> {
        val nq = Text.norm(q); if (nq.length < 2) return emptyList()
        val qs = skeleton(q).joinToString("")
        return (cat.aliases + cat.queries).mapNotNull { a ->
            var best = keys(a).minOfOrNull { lev(nq, it.first) } ?: 9
            if (qs.length >= 3 && (listOf(a.he) + a.aka).any { skeleton(it).joinToString("") == qs }) best = minOf(best, 1)
            if (best <= (if (nq.length <= 5) 1 else 2)) a to best else null
        }.sortedWith(compareBy<Pair<Alias, Int>> { it.second }.thenBy { it.first.order }).map { it.first.he }.distinct().take(max)
    }

    fun countries(cat: Catalog, q: String): List<Country> {
        val nq = Text.norm(q); if (nq.length < 2) return emptyList()
        return cat.countries.map { c -> c to maxOf(score(Text.norm(c.he), nq), score(Text.norm(c.en), nq)) }
            .filter { it.second > 0 && it.first.a2 != "AQ" }.sortedByDescending { it.second }.map { it.first }.take(6)
    }

    /** 3 = name is the query, 2 = starts with it, 1 = contains it */
    fun score(name: String, nq: String) = when { name == nq -> 3; name.startsWith(nq) -> 2; nq.length >= 2 && name.contains(nq) -> 1; else -> 0 }

    fun stations(list: Collection<Station>, q: String): List<Station> {
        val nq = Text.norm(q); if (nq.length < 2) return emptyList()
        return list.map { it to maxOf(score(Text.norm(it.name), nq), if (isHe(q) && skelMatch(skeleton(q), skeleton(it.name)) && !isHe(it.name)) 1 else 0) }.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Station, Int>> { it.second }.thenBy { it.first.canonOrder }.thenByDescending { it.first.clicks })
            .map { it.first }
    }
}
