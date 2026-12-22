package com.office212.liveglobe.data

/**
 * Search the way the website does it (js/search.js and app.js searchFind): the Hebrew dictionary first ("הכי מתאים"),
 * then the country lists, the directory's answers and the world TV list, in the site's order (ParityTvSearchTest compares them).
 * Quotes, hyphens, spaces and final letters never matter.
 */
object Search {
    private val keyCache = java.util.Collections.synchronizedMap(java.util.IdentityHashMap<Alias, List<Pair<String, String>>>())
    private fun keys(a: Alias) = keyCache.getOrPut(a) { (listOf(a.he) + a.aka).map { Text.norm(it) to " " + Text.words(it) + " " }.filter { it.first.isNotEmpty() } }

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
    private val RX_TWICE = Regex("(.)\\1+")
    private fun squeeze(s: String) = s.replace(RX_TWICE, "$1")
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

    /** A station's names, folded once: the world TV list is ten thousand of them, on every keystroke. */
    private class Keyed(val s: Station, alias: String?) {
        val names = listOfNotNull(s.name, s.orig.ifEmpty { null }, alias)
        val norms = names.map { Text.norm(it) }
        val skeletons by lazy(LazyThreadSafetyMode.NONE) { names.filter { !isHe(it) }.map { skeleton(it) } }
    }
    private class Query(q: String) { val n = Text.norm(q); val sk = if (isHe(q)) skeleton(q) else emptyList() }
    private fun score(k: Keyed, q: Query): Int = when {
        q.n.length < 2 -> 0
        k.norms.any { it == q.n } -> 4
        k.norms.any { it.startsWith(q.n) } -> 3
        k.norms.any { it.contains(q.n) } -> 2
        q.sk.isNotEmpty() && k.skeletons.any { skelMatch(q.sk, it) } -> 1
        else -> 0
    }
    private fun match(list: List<Keyed>, q: Query, min: Int): List<Station> =
        list.mapNotNull { k -> score(k, q).takeIf { it >= min }?.let { k.s to it } }.sortedByDescending { it.second }.map { it.first } // a stable sort: ties keep the list's order

    /** 4 = the name is the query, 3 = starts with it, 2 = contains it, 1 = sounds like it (Hebrew query, Latin name) */
    fun scoreItem(s: Station, q: String, alias: String? = null): Int = score(Keyed(s, alias), Query(q))
    /** the same for many stations and one query */
    fun scorer(q: String): (Station, String?) -> Int { val x = Query(q); return { s, alias -> score(Keyed(s, alias), x) } }
    fun matchList(list: Collection<Station>, q: String, min: Int = 1): List<Station> = match(list.map { Keyed(it, null) }, Query(q), min)

    // ---------------------------------------------------------------- the search page (app.js searchFind)

    /** What is asked: the text and the page's filters. [here] is the country in view, whose lists are searched too. */
    data class Ask(val q: String, val kind: String = "", val cc: String = "", val lang: String = "", val hq: String = "", val tvCat: String = "", val here: String = "IL") {
        val short get() = Text.norm(q).length < 2
    }
    class Found(val ask: Ask, val best: List<Station> = emptyList(), val radio: List<Station> = emptyList(), val tv: List<Station> = emptyList(), val popular: List<Station> = emptyList())

    private fun hits(cat: Catalog, a: Ask) = aliases(cat, a.q, a.kind.ifEmpty { null }).filter { a.cc.isEmpty() || it.cc == a.cc }.take(8)
    /** the countries whose whole lists are searched: Israel for a Hebrew query or a dictionary hit, the hits' own, and the chosen (or current) one */
    fun pools(cat: Catalog, a: Ask): List<String> {
        val h = hits(cat, a)
        return ((if (isHe(a.q) || h.isNotEmpty()) listOf("IL") else emptyList()) + h.map { it.cc } + a.cc.ifEmpty { a.here }).distinct().filter { cat.byA2[it] != null }
    }

    /**
     * Every section of the results, ranked as the site ranks them. Runs away from the main thread; keeps the folded names of the lists
     * it has seen, so the next keystroke only compares.
     */
    class Engine(private val cat: Catalog, private val dedupe: (List<Station>) -> List<Station>, private val visible: (List<Station>) -> List<Station>) {
        private val seen = java.util.IdentityHashMap<List<Station>, List<Keyed>>()
        private fun keyed(l: List<Station>): List<Keyed> { if (seen.size > 24) seen.clear(); return seen.getOrPut(l) { l.map { Keyed(it, null) } } }

        /** [radio], [tv]: the country lists by country code; [remote]: the directory's answers for the text; [index]: the world TV list, null when it is not here */
        @Synchronized
        fun find(a: Ask, radio: Map<String, List<Station>>, tv: Map<String, List<Station>>, remote: List<Station>, index: List<Station>?): Found {
            if (a.short) return Found(a)
            val q = Query(a.q); val he = isHe(a.q)
            val wantR = a.kind != "tv"; val wantT = a.kind != "radio"
            val passR = { s: Station -> (a.cc.isEmpty() || s.cc == a.cc) && (a.hq.isEmpty() || s.bitrate >= a.hq.toInt()) && (a.lang.isEmpty() || s.language.contains(a.lang, true)) }
            val passT = { s: Station -> (a.cc.isEmpty() || s.cc == a.cc) && (a.tvCat.isEmpty() || s.group == a.tvCat) }
            val pools = pools(cat, a)
            // the directory's own order, most played first, as the site keeps its lists
            val rPool = if (!wantR) emptyList() else pools.flatMap { cc -> radio[cc]?.let { l -> keyed(l) }.orEmpty() }.filter { passR(it.s) }.sortedBy { it.s.rank }
            val tPool = if (!wantT) emptyList() else pools.flatMap { cc -> tv[cc]?.let { l -> keyed(l) }.orEmpty() }.filter { passT(it.s) }
            // 1. the dictionary's own answer; a station with a fixed address is known even before its country's list is here
            val best = hits(cat, a).mapNotNull { h ->
                (if (h.kind == "tv") tPool else rPool).firstOrNull { it.s.canon == h.id }?.s
                    ?: if (h.kind != "tv" && wantR && radio[h.cc] == null) h.stream?.let { Station("a:" + h.id, h.he, it, emptyList(), "", h.cc, emptyList(), "", 0, null, null, 0, 0, h.id, h.order) }?.takeIf(passR) else null
            }.distinctBy { it.id }
            val taken = best.map { it.id }.toHashSet(); val canons = best.mapNotNull { it.canon }.toSet()
            fun rest(l: List<Station>): List<Station> { val got = HashSet(taken); return l.filter { (it.canon == null || it.canon !in canons) && got.add(it.id) } }
            // 2. close matches from the country lists, then what the directory returns for the text itself, then what sounds like it
            val api = if (!wantR) emptyList() else dedupe(remote.filter(passR))
            val close = match(keyed(api), q, 2).let { m -> val got = m.map { it.id }.toHashSet(); m + api.filter { it.id !in got } }
            val radioRes = rest(match(rPool, q, 2) + close + (if (he) match(rPool.filter { it.s.cc == "IL" }, q, 1) else emptyList())).distinctBy { Text.urlKey(it.url) }
            val world = if (!wantT) emptyList() else index?.let { l -> keyed(l) }?.filter { passT(it.s) } ?: tPool
            val tvRes = rest(match(tPool, q, 2) + match(world, q, 2) + (if (wantT) aliasQueries(cat, a.q).flatMap { match(world, Query(it), 2) } else emptyList()) +
                (if (he) match(tPool.filter { it.s.cc == "IL" }, q, 1) else emptyList()))
            return Found(a, visible(best), visible(radioRes), visible(tvRes), visible(rPool.filter { it.s.cc == "IL" }.map { it.s }).take(8))
        }
    }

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
}
