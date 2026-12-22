package com.office212.liveglobe.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.ln

data class Station(
    val id: String,
    val name: String,
    val url: String,
    val alts: List<String>,
    val logo: String,
    val cc: String,
    val tags: List<String>,
    val codec: String,
    val bitrate: Int,
    val lat: Double?,
    val lng: Double?,
    val clicks: Int,
    val votes: Int,
    val canon: String?,
    val canonOrder: Int,
    /** "radio" or "tv" */
    val kind: String = "radio",
    /** TV: the picture size the list promises ("1080p"), the iptv-org channel id, its category, and whether the list marks it region-locked */
    val quality: String = "",
    val ch: String = "",
    val group: String = "",
    val geoBlocked: Boolean = false,
    /** the station's own website, when the directory knows it */
    val home: String = "",
    val language: String = "",
    val region: String = "",
    /** the directory's click trend (clicktrend): plays today against yesterday */
    val trend: Int = 0,
    /** the name the directory or playlist gives, when the dictionary or the clean-up changed it (the site's `orig`: search reads it too) */
    val orig: String = "",
    val hls: Boolean = false,
    /** place in the directory's own answer (most played first); searches break ties by it, as the site does */
    val rank: Int = Int.MAX_VALUE,
) {
    val isTv get() = kind == "tv"
}

/**
 * Radio Browser, fetched live by the app itself (the website does the same).
 * The curated layer from the catalog is applied on top: dictionary names, fixed streams, merged duplicates, order.
 * Each country's list is saved to disk, so a country opens instantly the second time and works offline-ish.
 */
class RadioBrowser(private val ctx: Context) {
    private val tag = "LiveGlobe"
    @Volatile private var hosts = listOf("de1.api.radio-browser.info", "fi1.api.radio-browser.info", "de2.api.radio-browser.info")
    private val dir = File(ctx.cacheDir, "radio").apply { mkdirs() }
    private var hostsLoaded = false
    /** data saver: every radio query asks for 128 kbps at most, as the site's radioSearch */
    var saver: () -> Boolean = { false }

    private fun get(url: String, timeout: Int): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = timeout; readTimeout = timeout + 4000
            setRequestProperty("User-Agent", "LiveGlobe-Android/1.0")
        }
        try {
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    /** tests answer for the directory here */
    internal var fake: ((String) -> String)? = null
    private fun api(path: String, timeout: Int = 9000): String {
        fake?.let { return it(path) }
        if (!hostsLoaded) {
            hostsLoaded = true
            try {
                val list = JSONArray(get("https://all.api.radio-browser.info/json/servers", 5000))
                val names = (0 until list.length()).mapNotNull { list.getJSONObject(it).optString("name").ifEmpty { null } }.distinct()
                if (names.isNotEmpty()) hosts = names.shuffled()
            } catch (e: Exception) { Log.w(tag, "server list: ${e.message}") }
        }
        var err: Exception? = null
        for (h in hosts) {
            try { return get("https://$h/json/$path", timeout) } catch (e: Exception) { err = e }
        }
        throw err ?: java.io.IOException("radio-browser unreachable")
    }

    /** Station counts per country, for marker sizes. Saved copy first, then refreshed. */
    fun cachedCounts(): Map<String, Int> = try { parseCounts(File(dir, "counts.json").readText()) } catch (e: Exception) { emptyMap() }

    suspend fun fetchCounts(): Map<String, Int> = withContext(Dispatchers.IO) {
        val text = api("countrycodes?hidebroken=true", 12000)
        File(dir, "counts.json").writeText(text)
        parseCounts(text)
    }

    private fun parseCounts(text: String): Map<String, Int> {
        val a = JSONArray(text); val m = HashMap<String, Int>()
        for (i in 0 until a.length()) { val o = a.getJSONObject(i); m[o.getString("name").uppercase()] = o.optInt("stationcount") }
        return m
    }

    fun cachedCountry(cat: Catalog, cc: String): List<Station>? = try {
        val f = File(dir, "cc-$cc.json")
        if (f.exists()) build(cat, cc, JSONArray(f.readText())) else null
    } catch (e: Exception) { null }

    suspend fun fetchCountry(cat: Catalog, cc: String): List<Station> = withContext(Dispatchers.IO) {
        val text = api("stations/search?countrycode=${URLEncoder.encode(cc, "UTF-8")}&hidebroken=true&order=clickcount&reverse=true&limit=500", 15000)
        val arr = JSONArray(text)
        File(dir, "cc-$cc.json").writeText(text)
        build(cat, cc, arr)
    }

    /** Raw records to the station list a person sees: dictionary names, junk names dropped, duplicates merged, builtins added. */
    /** Any Radio Browser station query (the site's radioSearch), built into the station list a person sees. */
    suspend fun query(cat: Catalog, params: Map<String, String>, sort: String, offset: Int, limit: Int = 90): List<Station> = page(cat, params, sort, offset, limit).first
    /** the same with the number of raw records in the answer: merged duplicates make the list shorter, so paging counts records (the site's out.raw) */
    suspend fun page(cat: Catalog, params: Map<String, String>, sort: String, offset: Int, limit: Int): Pair<List<Station>, Int> = withContext(Dispatchers.IO) {
        val (order, reverse) = when (sort) { "votes" -> "votes" to true; "trend" -> "clicktrend" to true; "bitrate" -> "bitrate" to true; "name" -> "name" to false; "random" -> "random" to false; else -> "clickcount" to true }
        val q = (mapOf("hidebroken" to "true", "order" to order, "reverse" to reverse.toString(), "limit" to "$limit", "offset" to "$offset") +
            (if (saver() && !params.containsKey("bitrateMin")) mapOf("bitrateMax" to "128") else emptyMap()) + params)
            .entries.joinToString("&") { (k, v) -> k + "=" + URLEncoder.encode(v, "UTF-8") }
        JSONArray(api("stations/search?$q", 12000)).let { grouped(cat, it) to it.length() }
    }
    /** The first page of a country's list with the dictionary's stations that have their own stream (app.js withBuiltins); the known ones lead, as in the country sheet. */
    fun withDictionary(cat: Catalog, list: List<Station>, cc: String, sort: String): List<Station> {
        val have = list.mapNotNull { it.canon }.toSet()
        val all = list + cat.radioAliases.filter { it.cc == cc && it.stream != null && it.id !in have }.map { a -> Station("a:" + a.id, a.he, a.stream!!, emptyList(), "", cc, emptyList(), "", 0, null, null, 0, 0, a.id, a.order) }
        return if (sort.isEmpty()) all.sortedBy { it.canonOrder } else all
    }
    /** The directory's own lists: topclick, topvote, lastclick, lastchange. */
    suspend fun endpoint(cat: Catalog, path: String, limit: Int = 120): List<Station> = withContext(Dispatchers.IO) {
        grouped(cat, JSONArray(api("stations/$path?hidebroken=true&limit=$limit", 12000)))
    }
    /** One station by its Radio Browser id (share links ?s=). */
    suspend fun byUuid(cat: Catalog, uuid: String): Station? = withContext(Dispatchers.IO) {
        grouped(cat, JSONArray(api("stations/byuuid/" + URLEncoder.encode(uuid, "UTF-8"), 9000))).firstOrNull()
    }
    /** Count a play in the directory, as the site does (url/<uuid>). */
    suspend fun click(uuid: String) = withContext(Dispatchers.IO) { try { api("url/" + URLEncoder.encode(uuid, "UTF-8"), 6000) } catch (_: Exception) {} }
    /** Vote for a station (the site allows once per 10 minutes). */
    suspend fun vote(uuid: String): Boolean = withContext(Dispatchers.IO) { try { JSONObject(api("vote/" + URLEncoder.encode(uuid, "UTF-8"), 8000)).optBoolean("ok") } catch (_: Exception) { false } }
    /** Stations around a point (the site's "קרוב אליי", 150 km). */
    suspend fun near(cat: Catalog, lat: Double, lng: Double, metres: Int = 150_000): List<Station> = withContext(Dispatchers.IO) {
        grouped(cat, JSONArray(api("stations/search?hidebroken=true&has_geo_info=true&geo_lat=$lat&geo_long=$lng&geo_distance=$metres&order=clickcount&reverse=true&limit=200", 12000)))
    }
    /** Directory statistics for About. */
    suspend fun stats(): JSONObject = withContext(Dispatchers.IO) { JSONObject(api("stats", 8000)) }

    private fun grouped(cat: Catalog, arr: JSONArray): List<Station> {
        val aliases = cat.radioAliases.groupBy { it.cc }
        return dedupe((0 until arr.length()).mapNotNull { i -> arr.getJSONObject(i).let { o -> val cc = o.optString("countrycode").uppercase(); station(o, cc, aliases[cc].orEmpty(), i) } })
    }

    /** Name search across every country, for searches the dictionary and the saved lists do not answer. */
    suspend fun searchName(cat: Catalog, q: String): List<Station> = withContext(Dispatchers.IO) {
        val arr = JSONArray(api("stations/search?name=${URLEncoder.encode(q, "UTF-8")}&hidebroken=true&order=clickcount&reverse=true&limit=40", 9000))
        val byCc = LinkedHashMap<String, JSONArray>()
        for (i in 0 until arr.length()) { val o = arr.getJSONObject(i); byCc.getOrPut(o.optString("countrycode").uppercase()) { JSONArray() }.put(o) }
        byCc.flatMap { (cc, a) -> build(cat, cc, a, builtins = false) }.sortedByDescending { it.clicks + it.votes }
    }

    fun build(cat: Catalog, cc: String, arr: JSONArray, builtins: Boolean = true): List<Station> {
        val aliases = cat.radioAliases.filter { it.cc == cc }
        val raw = (0 until arr.length()).mapNotNull { station(arr.getJSONObject(it), cc, aliases, it) }
        val merged = dedupe(raw).toMutableList()
        // dictionary stations with their own stream address fill in, or lead with it (Kol Barama: the database lists http only)
        if (builtins) for (a in aliases) {
            val stream = a.stream ?: continue
            val i = merged.indexOfFirst { it.canon == a.id }
            if (i >= 0) {
                val st = merged[i]
                if (st.url != stream) merged[i] = st.copy(url = stream, alts = (listOf(st.url) + st.alts).distinct().take(5))
            } else merged += Station("a:" + a.id, a.he, stream, emptyList(), "", cc, emptyList(), "", 0, null, null, 0, 0, a.id, a.order, hls = ".m3u8" in stream)
        }
        // dictionary stations first in dictionary order, then by popularity
        return merged.sortedWith(compareBy<Station> { it.canonOrder }.thenByDescending { it.clicks + it.votes })
    }

    /** One record as a station; null when it has no address or no readable name (app.js toRadio, canonise). */
    private fun station(s: JSONObject, cc: String, aliases: List<Alias>, index: Int): Station? {
        val url = s.optString("url_resolved").ifEmpty { s.optString("url") }
        if (!url.startsWith("http")) return null
        val orig = s.optString("name").trim()
        val canon = canonOf(aliases, url, orig)
        val name = canon?.he ?: Text.cleanName(orig)
        if (name.isEmpty()) return null
        return Station(
            id = "r:" + s.optString("stationuuid"), name = name, url = url, alts = emptyList(),
            logo = s.optString("favicon").takeIf { it.startsWith("http") } ?: "",
            cc = cc, tags = s.optString("tags").split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.take(6),
            codec = s.optString("codec"), bitrate = s.optInt("bitrate"),
            lat = s.optDoubleOrNull("geo_lat"), lng = s.optDoubleOrNull("geo_long"),
            clicks = s.optInt("clickcount"), votes = s.optInt("votes"),
            canon = canon?.id, canonOrder = canon?.order ?: Int.MAX_VALUE,
            home = s.optString("homepage").takeIf { it.startsWith("http") } ?: "",
            language = s.optString("language").substringBefore(',').trim(), region = s.optString("state").trim(),
            trend = s.optInt("clicktrend"),
            orig = if (name != orig) orig else "", hls = s.optInt("hls") == 1, rank = index,
        )
    }

    private fun canonOf(aliases: List<Alias>, url: String, name: String): Alias? {
        val key = Text.urlKey(url); val nm = Text.words(name)
        return aliases.firstOrNull { a -> (a.url?.containsMatchIn(key) == true) || (a.name?.containsMatchIn(nm) == true) }
    }

    // js/search.js: which of several records of one station plays, and whose name it carries
    private val junk = Regex("\\?{2,}|\ufffd")
    private fun quality(s: Station) = (if (s.logo.isNotEmpty()) 4.0 else 0.0) +
        (if (s.codec.isNotEmpty() && !s.codec.contains("unknown", true) && !s.hls) 1.5 else 0.0) +
        minOf(s.bitrate, 320) / 160.0 + ln(s.clicks + 1.0) / ln(10.0) - (if (isJunk(s.orig.ifEmpty { s.name })) 2 else 0) +
        (if (s.url.startsWith("https")) 0.5 else 0.0) // the site plays only https; here it is a preference
    private fun isJunk(n: String) = junk.containsMatchIn(n) || Text.cleanName(n).isEmpty()
    /** words of the name that are also in the stream's address: "100FM - 100% Workout" on …/100Workout/ beats a bare "Radios 100FM" */
    private fun nameScore(s: Station): Double {
        val own = s.orig.ifEmpty { s.name }
        val path = Text.urlKey(s.url).replace(Regex("^[^/]*"), "")
        val inUrl = Text.words(own).split(' ').distinct().count { w -> w.length >= 3 && w.all { it in 'a'..'z' || it in '0'..'9' } && w in path }
        return inUrl - (if (isJunk(own)) 8.0 else 0.0) - (if (Regex("[^\\p{L}\\p{N}\\s.\\-–'&()+!%]").containsMatchIn(s.name)) 0.5 else 0.0)
    }

    /** same dictionary line, then same stream address, then same name in the same country (js/search.js dedupe) */
    fun dedupe(items: List<Station>): List<Station> {
        class G(val items: MutableList<Station> = mutableListOf(), var canon: String? = null)
        val groupOf = HashMap<String, G>(); val groups = ArrayList<G>()
        for (it in items) {
            val keys = ArrayList<String>(3)
            it.canon?.let { c -> keys += "c:$c" }
            Text.urlKey(it.url).takeIf { k -> k.isNotEmpty() }?.let { k -> keys += "u:$k" }
            val nk = Text.norm(it.orig.ifEmpty { it.name }); if (it.canon == null && nk.length >= 3) keys += "n:$nk|${it.cc}"
            var g = keys.firstNotNullOfOrNull { k -> groupOf[k] }
            if (g != null && it.canon != null && g.canon != null && g.canon != it.canon) g = null
            if (g == null) { g = G(canon = it.canon); groups += g }
            g.items += it; if (g.canon == null) g.canon = it.canon
            for (k in keys) groupOf.putIfAbsent(k, g)
        }
        return groups.map { g ->
            val best = g.items.maxBy { quality(it) }
            if (g.items.size == 1) return@map best
            val top = g.items.maxOf { nameScore(it) }
            val named = if (best.canon != null || nameScore(best) == top) best else g.items.first { nameScore(it) == top }
            val alts = g.items.map { it.url }.filter { it != best.url }.distinct().take(4)
            best.copy(
                name = named.name, orig = if (named.name != best.name) best.orig.ifEmpty { best.name } else best.orig,
                alts = alts,
                clicks = g.items.maxOf { it.clicks }, votes = g.items.maxOf { it.votes },
                logo = best.logo.ifEmpty { g.items.firstOrNull { it.logo.isNotEmpty() }?.logo ?: "" },
                lat = best.lat ?: g.items.firstOrNull { it.lat != null }?.lat,
                lng = best.lng ?: g.items.firstOrNull { it.lng != null }?.lng,
                rank = g.items.minOf { it.rank },
            )
        }
    }

    private fun JSONObject.optDoubleOrNull(k: String): Double? =
        if (isNull(k)) null else optDouble(k).takeIf { !it.isNaN() && it != 0.0 }
}
