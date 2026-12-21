package com.office212.liveglobe.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Television from iptv-org, as the website reads it (app.js parseM3U): the same lists, the same skipped entries,
 * the dictionary's Hebrew names (כאן 11, קשת 12…) and its order first. Unlike the website, duplicate entries of one
 * channel are merged: the best one plays and the rest become its fallback addresses.
 */
object TvCategories {
    val byId: Map<String, Pair<String, String>> get() = Browse.tvCats
    fun name(id: String, he: Boolean) = Browse.tvCatName(id, he)
}

class TvRepo(private val ctx: Context) {
    private val base = "https://iptv-org.github.io/iptv/"
    private val dir = File(ctx.cacheDir, "tv").apply { mkdirs() }
    private val fame = Regex("\\b(kan ?11|kan ?educational|keshet|channel 1[1234]|reshet|i24 ?news|knesset|bbc|cnn|al ?jazeera|dw|france ?24|euronews|sky news|nasa|bloomberg|abc news|cbs news|nbc news|cnbc|red bull)\\b", RegexOption.IGNORE_CASE)

    private fun path(cc: String) = "countries/${if (cc == "GB") "uk" else cc.lowercase()}.m3u"

    fun cachedCountry(cat: Catalog, cc: String): List<Station>? = read("cc-$cc")?.let { parse(cat, it) }
    suspend fun country(cat: Catalog, cc: String): List<Station> = load(cat, path(cc), "cc-$cc")
    fun cachedCategory(cat: Catalog, id: String): List<Station>? = read("cat-$id")?.let { parse(cat, it) }
    suspend fun category(cat: Catalog, id: String): List<Station> = load(cat, "categories/$id.m3u", "cat-$id")
    suspend fun language(cat: Catalog, code: String): List<Station> = load(cat, "languages/$code.m3u", "lang-$code")
    /** every channel of every country (large: about 10,000 entries); kept for a day */
    suspend fun index(cat: Catalog): List<Station> = load(cat, "index.m3u", "index")

    /** iptv-org's logo list, channel id → best logo (app.js loadLogos): fills channels whose playlist entry has none; kept a week */
    @Volatile var logos: Map<String, String> = emptyMap(); private set
    suspend fun loadLogos(): Boolean = withContext(Dispatchers.IO) {
        val f = File(dir, "logos-v1.json")
        try {
            val text = if (f.exists() && System.currentTimeMillis() - f.lastModified() < 7 * 86_400_000L) f.readText() else {
                val c = (URL("https://iptv-org.github.io/api/logos.json").openConnection() as HttpURLConnection).apply { connectTimeout = 10000; readTimeout = 60000 }
                val map = try { parseLogos(c.inputStream.bufferedReader()) } finally { c.disconnect() }
                map.toString().also { f.writeText(it) }
            }
            val o = org.json.JSONObject(text); val m = HashMap<String, String>(o.length())
            for (k in o.keys()) m[k] = o.getString(k)
            logos = m; true
        } catch (e: Exception) { false } // cards keep their lettered tiles
    }
    /** about 6 MB: read as a stream, never held whole, so it costs little memory while the globe is moving */
    fun parseLogos(reader: java.io.Reader): org.json.JSONObject {
        val best = HashMap<String, Double>(); val map = org.json.JSONObject()
        android.util.JsonReader(reader).use { r ->
            fun str() = if (r.peek() == android.util.JsonToken.STRING || r.peek() == android.util.JsonToken.NUMBER) r.nextString() else { r.skipValue(); "" }
            r.beginArray()
            while (r.hasNext()) {
                var ch = ""; var url = ""; var feed = ""; var format = ""; var width = 300.0; var used = true
                r.beginObject()
                while (r.hasNext()) when (r.nextName()) {
                    "channel" -> ch = str(); "url" -> url = str(); "feed" -> feed = str(); "format" -> format = str()
                    "width" -> width = str().toDoubleOrNull() ?: 300.0
                    "in_use" -> if (r.peek() == android.util.JsonToken.BOOLEAN) used = r.nextBoolean() else r.skipValue()
                    else -> r.skipValue()
                }
                r.endObject()
                if (ch.isEmpty() || !url.startsWith("https:")) continue
                val fmt = format.lowercase()
                val score = (if (used) 0.0 else -5.0) + (if (feed.isNotEmpty()) -1.0 else 0.0) + (if ("svg" in fmt || "png" in fmt || "webp" in fmt) 1.0 else 0.0) - Math.abs(width - 400) / 1000
                val b = best[ch]; if (b == null || score > b) { best[ch] = score; map.put(ch, url) }
            }
            r.endArray()
        }
        return map
    }
    /** a list loaded before the logo list arrived, with the logos filled in */
    fun withLogos(list: List<Station>): List<Station> = if (logos.isEmpty()) list else list.map { s -> if (s.logo.isEmpty() && s.ch.isNotEmpty()) logos[s.ch.substringBefore('@')]?.let { s.copy(logo = it) } ?: s else s }

    private fun read(key: String): String? = File(dir, "$key.m3u").takeIf { it.exists() }?.readText()

    private suspend fun load(cat: Catalog, path: String, key: String): List<Station> = withContext(Dispatchers.IO) {
        val c = (URL(base + path).openConnection() as HttpURLConnection).apply { connectTimeout = 10000; readTimeout = 30000 }
        val text = try {
            when (c.responseCode) { 404 -> ""; in 200..299 -> c.inputStream.bufferedReader().use { it.readText() }; else -> throw java.io.IOException("HTTP ${c.responseCode}") }
        } finally { c.disconnect() }
        File(dir, "$key.m3u").writeText(text)
        parse(cat, text)
    }

    /** One entry per channel: the dictionary's channels first, region-locked ones last, then known names, then picture size. */
    fun parse(cat: Catalog, text: String, strict: Boolean = true): List<Station> {
        val tvAliases = cat.aliases.filter { it.kind == "tv" && it.ch != null }.associateBy { it.ch!!.lowercase() }
        val raw = ArrayList<Station>()
        var attrs: Map<String, String> = emptyMap(); var name = ""; var blocked = false; var have = false
        val seen = HashSet<String>()
        for (rawLine in text.lineSequence()) {
            val ln = rawLine.trim(); if (ln.isEmpty()) continue
            if (ln.startsWith("#EXTINF")) {
                val m = HashMap<String, String>(); var last = 0
                for (x in Regex("([\\w-]+)=\"([^\"]*)\"").findAll(ln)) { m[x.groupValues[1]] = x.groupValues[2]; last = x.range.last + 1 }
                val comma = ln.indexOf(',', last)
                attrs = m; name = if (comma >= 0) ln.substring(comma + 1).trim() else ""; blocked = false; have = true
            } else if (ln.startsWith("#EXTVLCOPT") || ln.startsWith("#KODIPROP")) {
                blocked = true // the stream needs special headers or DRM
            } else if (!ln.startsWith("#")) {
                val url = ln; val a = if (have) attrs else emptyMap(); val nm = if (have) name else ""; have = false
                if ((blocked && strict) || !url.startsWith("http") || Regex("\\.mpd(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(url) || !seen.add(url)) continue
                val groups = (a["group-title"] ?: "").lowercase().split(';').map { it.trim() }.filter { it.isNotEmpty() }
                if ("xxx" in groups) continue
                val tid = a["tvg-id"] ?: ""; val ch = tid.substringBefore('@')
                var cc = Regex("\\.([a-z]{2})(?:@|$)", RegexOption.IGNORE_CASE).find(tid)?.groupValues?.get(1)?.uppercase() ?: ""
                if (cc == "UK") cc = "GB"
                val quality = Regex("\\((\\d{3,4}p)\\)").find(nm)?.groupValues?.get(1) ?: ""
                val geo = Regex("\\[Geo-blocked\\]", RegexOption.IGNORE_CASE).containsMatchIn(nm)
                val clean = Text.cleanName(nm.replace(Regex("\\s*\\(\\d{3,4}p\\)"), "").replace(Regex("\\s*\\[[^\\]]*\\]"), ""))
                    .ifEmpty { Text.cleanName(a["tvg-name"]) }.ifEmpty { "ערוץ ללא שם" }
                val known = tvAliases[ch.lowercase()]
                val group = groups.firstOrNull { it in TvCategories.byId } ?: ""
                raw += Station(
                    id = "t:" + (if (ch.isNotEmpty()) ch else url), name = known?.he ?: clean, url = url, alts = emptyList(),
                    logo = a["tvg-logo"]?.takeIf { it.startsWith("https") } ?: logos[(a["tvg-id"] ?: "").substringBefore('@')] ?: "", cc = cc, tags = listOfNotNull(group.ifEmpty { null }),
                    codec = "", bitrate = 0, lat = null, lng = null,
                    clicks = if (known != null) 2 else if (fame.containsMatchIn(clean)) 1 else 0, votes = 0,
                    canon = known?.id, canonOrder = known?.order ?: Int.MAX_VALUE,
                    kind = "tv", quality = quality, ch = ch, group = group, geoBlocked = geo,
                )
            }
        }
        // the same channel listed several times becomes one entry with fallbacks, best picture first
        val merged = raw.groupBy { if (it.ch.isNotEmpty()) "c:" + it.ch.lowercase() else "u:" + it.url }.values.map { g ->
            val sorted = g.sortedWith(compareBy<Station> { it.geoBlocked }.thenByDescending { q(it.quality).coerceAtMost(1080) })
            sorted[0].copy(alts = sorted.drop(1).map { it.url }.take(4))
        }
        return merged.sortedWith(compareBy<Station> { it.geoBlocked }.thenByDescending { it.clicks }.thenBy { it.canonOrder }.thenByDescending { q(it.quality).coerceAtMost(1080) })
    }

    private fun q(s: String) = s.removeSuffix("p").toIntOrNull() ?: 0
}
