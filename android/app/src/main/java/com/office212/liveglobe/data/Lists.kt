package com.office212.liveglobe.data

import org.json.JSONObject

/**
 * One description for every list the site can open, pin to the home page or save: the same keys as app.js defKinds.
 * k: tag | cat | langr | langt | cr | ct | q | codec | mood | decade | now | top | trend | votes | new | hq | alltv | col | fav | recent | custom | near | tvcatall
 */
data class ListDef(val k: String, val v: String = "", val title: String = "") {
    val isTv get() = k in setOf("cat", "langt", "ct", "alltv")
    val isLocal get() = k in setOf("col", "fav", "recent", "custom")
    val id get() = "d-$k-$v"
    fun toJson() = JSONObject().put("k", k).put("v", v).put("title", title)
    companion object { fun fromJson(o: JSONObject) = ListDef(o.getString("k"), o.optString("v"), o.optString("title")) }

    fun name(cat: Catalog, he: Boolean): String {
        if (title.isNotEmpty()) return title
        fun c() = cat.byA2[v]?.name(he) ?: v
        return when (k) {
            "tag" -> if (v == "news") (if (he) "רדיו חדשות ואקטואליה" else "News radio") else (if (he) "רדיו: " else "Radio: ") + Browse.tagName(v, he)
            "cat" -> (if (he) "טלוויזיה: " else "TV: ") + Browse.tvCatName(v, he)
            "langr" -> Browse.langs.firstOrNull { it.code == v }?.let { if (he) "רדיו ב" + it.he else "Radio in " + it.name(false) } ?: v
            "langt" -> Browse.langs.firstOrNull { it.code == v }?.let { if (he) "טלוויזיה ב" + it.he else "TV in " + it.name(false) } ?: v
            "cr" -> if (he) "רדיו מ" + c() else "Radio from " + c()
            "ct" -> if (he) "טלוויזיה מ" + c() else "TV from " + c()
            "q" -> (if (he) "חיפוש: " else "Search: ") + v
            "codec" -> (if (he) "רדיו בפורמט " else "Radio in ") + v
            "mood" -> Browse.moods.firstOrNull { it.id == v }?.let { if (he) it.he else it.en } ?: v
            "decade" -> Browse.decades.firstOrNull { it.first == v }?.second?.let { if (he) it.first else it.second } ?: v
            "now" -> if (he) "מאזינים להן ממש עכשיו" else "Being played right now"
            "top" -> if (he) "התחנות הכי מושמעות בעולם" else "Most played in the world"
            "trend" -> if (he) "במגמת עלייה" else "Trending"
            "votes" -> if (he) "הכי אהובות על המאזינים" else "Listeners' favourites"
            "new" -> if (he) "חדשות במאגר" else "New in the directory"
            "hq" -> if (he) "איכות גבוהה" else "High quality"
            "alltv" -> if (he) "כל ערוצי הטלוויזיה" else "All TV channels"
            "fav" -> if (he) "המועדפים שלי" else "My favourites"
            "recent" -> if (he) "ממשיכים מאיפה שהפסקתם" else "Pick up where you left off"
            "custom" -> if (he) "התחנות שהוספתי" else "Stations I added"
            "near" -> if (he) "תחנות קרובות אליי" else "Stations near me"
            else -> v
        }
    }
}

/** Loads any list, a page at a time. Radio lists page on the server; TV lists are whole files filtered here. */
class ListRepo(private val radio: RadioBrowser, private val tv: TvRepo) {
    class Page(val items: List<Station>, val more: Boolean)

    suspend fun load(cat: Catalog, d: ListDef, sort: String, offset: Int, saver: Boolean): Page {
        val lim = 90
        fun r(p: Map<String, String>) = p + (if (saver && !p.containsKey("bitrateMin")) mapOf("bitrateMax" to "128") else emptyMap())
        suspend fun q(p: Map<String, String>): Page { val l = radio.query(cat, r(p), sort, offset, lim); return Page(l, l.size >= lim / 2) } // the server page is cut by merged duplicates and dropped names
        return when (d.k) {
            "tag", "decade" -> q(mapOf("tag" to d.v))
            "langr" -> q(mapOf("language" to (Browse.langs.firstOrNull { it.code == d.v }?.rb ?: d.v)))
            "cr" -> q(mapOf("countrycode" to d.v)).let { p -> if (offset == 0) Page(radio.withDictionary(cat, p.items, d.v, sort), p.more) else p }
            "q" -> q(mapOf("name" to d.v))
            "codec" -> q(mapOf("codec" to d.v))
            "hq" -> q(mapOf("bitrateMin" to "256"))
            "mood" -> {
                if (offset > 0) return Page(emptyList(), false)
                val m = Browse.moods.firstOrNull { it.id == d.v } ?: return Page(emptyList(), false)
                val lists = m.tags.map { t -> try { radio.query(cat, r(mapOf("tag" to t)), sort, 0, 40) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { emptyList() } }
                if (lists.all { it.isEmpty() }) throw java.io.IOException("mood")
                val out = ArrayList<Station>(); val seen = HashSet<String>()
                for (i in 0 until 40) for (l in lists) l.getOrNull(i)?.let { if (seen.add(it.id)) out += it }
                Page(out, false)
            }
            // these go on for as long as one scrolls, as on the site
            "top" -> q(emptyMap())
            "trend", "votes" -> { val l = radio.query(cat, r(emptyMap()), d.k, offset, lim); Page(l, l.size >= lim / 2) }
            "now", "new" -> {
                if (offset > 0) return Page(emptyList(), false)
                val path = when (d.k) { "now" -> "lastclick"; else -> "lastchange" }
                val l = radio.endpoint(cat, path, 150)
                Page(l, false)
            }
            "cat" -> tvPage(tv.category(cat, d.v), sort, offset)
            "ct" -> tvPage(tv.country(cat, d.v), sort, offset)
            "langt" -> tvPage(tv.language(cat, d.v), sort, offset)
            "alltv" -> tvPage(tv.index(cat), sort, offset)
            else -> Page(emptyList(), false)
        }
    }

    private fun tvPage(all: List<Station>, sort: String, offset: Int): Page {
        if (offset > 0) return Page(emptyList(), false)
        return Page(tvSort(all, sort), false)
    }

    companion object {
        fun tvSort(l: List<Station>, sort: String): List<Station> = when (sort) {
            "name" -> l.sortedBy { it.name.lowercase() }
            "quality" -> l.sortedByDescending { it.quality.removeSuffix("p").toIntOrNull() ?: 0 }
            "random" -> l.shuffled()
            else -> l
        }
    }
}
