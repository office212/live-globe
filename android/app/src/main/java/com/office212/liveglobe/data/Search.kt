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

    fun countries(cat: Catalog, q: String): List<Country> {
        val nq = Text.norm(q); if (nq.length < 2) return emptyList()
        return cat.countries.map { c -> c to maxOf(score(Text.norm(c.he), nq), score(Text.norm(c.en), nq)) }
            .filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }.take(6)
    }

    /** 3 = name is the query, 2 = starts with it, 1 = contains it */
    fun score(name: String, nq: String) = when { name == nq -> 3; name.startsWith(nq) -> 2; nq.length >= 2 && name.contains(nq) -> 1; else -> 0 }

    fun stations(list: Collection<Station>, q: String): List<Station> {
        val nq = Text.norm(q); if (nq.length < 2) return emptyList()
        return list.map { it to score(Text.norm(it.name), nq) }.filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<Station, Int>> { it.second }.thenBy { it.first.canonOrder }.thenByDescending { it.first.clicks })
            .map { it.first }
    }
}
