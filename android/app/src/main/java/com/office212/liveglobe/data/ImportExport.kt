package com.office212.liveglobe.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * The website's library formats (js/library.js), so files and links move both ways between the site and the app:
 * the JSON backup (version 3), M3U, PLS, CSV and OPML exports, M3U/TXT playlists as a new collection,
 * and the transfer link `https://office212.github.io/live-globe/#import=` + "z" + gzip + base64url of the JSON.
 */
object ImportExport {
    const val SITE = "https://office212.github.io/live-globe/"
    const val MAX_PLAYLIST = 2000
    const val QR_LIMIT = 2400

    // ---------- one item, as the site's slim() ----------
    fun webItem(s: Station, alias: String? = null, note: String? = null, pin: Boolean = false, custom: Boolean = false): JSONObject = JSONObject().apply {
        // the site names a channel by its address ("t:https://…"), the app by its iptv-org id ("t:Kan11.il"): each side gets its own form,
        // so an imported favourite shows its star there and is not listed twice
        put("id", if (s.isTv && s.ch.isNotEmpty() && s.id == "t:" + s.ch) "t:" + s.url else s.id); put("kind", if (s.isTv) "tv" else "radio")
        if (s.id.startsWith("r:")) put("uuid", s.id.removePrefix("r:"))
        if (s.ch.isNotEmpty()) put("ch", s.ch)
        put("name", s.name); s.canon?.let { put("canon", it) }
        put("url", s.url); if (s.logo.isNotEmpty()) put("logo", s.logo); put("cc", s.cc)
        // empty fields are left out so the transfer link stays short enough for a QR code; the site reads them as empty
        if (s.tags.isNotEmpty()) put("tags", JSONArray(s.tags)); if (s.group.isNotEmpty()) put("group", s.group)
        if (Regex("\\.m3u8(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(s.url)) put("hls", true)
        if (s.bitrate > 0) put("bitrate", s.bitrate)
        if (s.codec.isNotEmpty()) put("codec", s.codec)
        if (s.home.isNotEmpty()) put("home", s.home)
        if (s.region.isNotEmpty()) put("region", s.region)
        if (s.language.isNotEmpty()) put("lang", s.language)
        if (s.quality.isNotEmpty()) put("quality", s.quality)
        if (s.geoBlocked) put("geo", true)
        // the site's pos is [longitude, latitude]; "הצגה על הגלובוס" needs it on the other side
        if (s.lat != null && s.lng != null) put("pos", JSONArray().put(s.lng).put(s.lat))
        if (custom) put("custom", true)
        if (!alias.isNullOrEmpty()) put("alias", alias)
        if (!note.isNullOrEmpty()) put("note", note)
        if (pin) put("pin", true)
    }

    /** an item from the site or from the app's own backups; null when it is not playable (the site's okItem, http allowed on the phone) */
    fun fromWeb(o: JSONObject): Station? {
        // text only: a JSON null or a number is no name
        fun str(k: String) = o.opt(k) as? String ?: ""
        val name = str("name"); val url = str("url"); val ch = str("ch")
        val kind = str("kind").ifEmpty { "radio" }
        val id = str("id").let { if (kind == "tv" && ch.isNotEmpty() && it.startsWith("t:")) "t:$ch" else it }
        if (id.isEmpty() || name.isEmpty() || !Regex("^https?://\\S+$", RegexOption.IGNORE_CASE).matches(url) || (kind != "radio" && kind != "tv")) return null
        fun arr(k: String) = o.optJSONArray(k)?.let { a -> List(a.length()) { a.optString(it) }.filter { it.isNotEmpty() } } ?: emptyList()
        val pos = o.optJSONArray("pos")
        fun at(i: Int) = pos?.optDouble(i, Double.NaN)?.takeIf { !it.isNaN() }
        return Station(id, name, url, arr("alts"), str("logo"), str("cc"), arr("tags"), str("codec"), o.optInt("bitrate"),
            at(1), at(0), 0, 0, str("canon").ifEmpty { null }, o.optInt("order", Int.MAX_VALUE),
            kind = kind, quality = str("quality"), ch = ch, group = str("group"), geoBlocked = o.optBoolean("geo"),
            home = str("home"), language = str("lang"), region = str("region"))
    }

    // ---------- backup (the site's backup(), version 3) ----------
    fun backup(lib: Library, settings: JSONObject? = null): JSONObject {
        val custom = lib.custom.map { it.id }.toSet()
        return JSONObject().put("app", "live-globe").put("version", 3)
            .put("favs", JSONArray(lib.favorites.map { webItem(it, lib.aliases[it.id], lib.notes[it.id], it.id in lib.pinnedFavs, it.id in custom) }))
            .put("custom", JSONArray(lib.custom.map { webItem(it, custom = true) }))
            .put("cols", JSONArray(lib.collections.map { collectionJson(it) }))
            .put("hidden", JSONArray(lib.hidden.map { it.id }))
            .put("pins", JSONArray(lib.pins.map { it.toJson() }))
            .put("followC", JSONArray(lib.followed))
            .apply { if (settings != null) put("settings", settings) }
    }
    fun collectionJson(c: Library.Collection): JSONObject = JSONObject().put("id", c.id).put("name", c.name).put("items", JSONArray(c.items.map { webItem(it) }))
    /** just one collection, as the site's "שיתוף" inside a collection */
    fun collectionBackup(c: Library.Collection): JSONObject = JSONObject().put("app", "live-globe").put("version", 3).put("cols", JSONArray().put(collectionJson(c)))

    /** how many items an import brings, as the site counts them for its question */
    fun count(d: JSONObject): Int = (d.optJSONArray("favs")?.length() ?: 0) +
        (d.optJSONArray("cols")?.let { a -> (0 until a.length()).sumOf { a.optJSONObject(it)?.optJSONArray("items")?.length() ?: 0 } } ?: 0)

    // ---------- the transfer link ----------
    private val b64e = Base64.getUrlEncoder().withoutPadding()
    fun pack(o: JSONObject): String {
        val bytes = o.toString().toByteArray(Charsets.UTF_8)
        val bo = ByteArrayOutputStream(); GZIPOutputStream(bo).use { it.write(bytes) }
        return "z" + b64e.encodeToString(bo.toByteArray())
    }
    fun unpack(s: String): JSONObject {
        val body = s.substring(1).replace('+', '-').replace('/', '_').trimEnd('=')
        val bytes = Base64.getUrlDecoder().decode(body)
        val out = when (s[0]) { 'z' -> GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }; 'j' -> bytes; else -> throw IllegalArgumentException("unknown packing") }
        return JSONObject(String(out, Charsets.UTF_8))
    }
    fun link(o: JSONObject) = SITE + "#import=" + pack(o)
    /** the packed part of a transfer link (website or app), or null when the text is not one */
    fun importPart(url: String): String? = Regex("#import=([A-Za-z0-9_\\-+/=]+)").find(url.trim())?.groupValues?.get(1)

    // ---------- exports, as the site's EXPORTS ----------
    class Format(val ext: String, val he: String, val en: String, val mime: String)
    val formats = listOf(
        Format("m3u", "M3U לנגנים כמו VLC", "M3U for players like VLC", "audio/x-mpegurl"),
        Format("pls", "PLS", "PLS", "audio/x-scpls"),
        Format("csv", "CSV לגיליון אלקטרוני", "CSV for a spreadsheet", "text/csv"),
        Format("opml", "OPML", "OPML", "text/x-opml"),
        Format("json", "גיבוי מלא (JSON)", "Full backup (JSON)", "application/json"),
    )
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    fun export(ext: String, l: List<Station>, backup: () -> JSONObject): String = when (ext) {
        "m3u" -> "#EXTM3U\n" + l.joinToString("\n") { "#EXTINF:-1 tvg-logo=\"${it.logo}\" group-title=\"${if (it.isTv) "TV" else "Radio"}\",${it.name}\n${it.url}" } + "\n"
        "pls" -> "[playlist]\n" + l.mapIndexed { n, i -> "File${n + 1}=${i.url}\nTitle${n + 1}=${i.name}\nLength${n + 1}=-1" }.joinToString("\n") + "\nNumberOfEntries=${l.size}\nVersion=2\n"
        "csv" -> "\ufeffname,kind,country,url\n" + l.joinToString("\n") { i -> listOf(i.name, i.kind, i.cc, i.url).joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" } } + "\n"
        "opml" -> "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<opml version=\"2.0\"><head><title>Live Globe</title></head><body>\n" +
            l.joinToString("\n") { "<outline type=\"audio\" text=\"${esc(it.name)}\" URL=\"${esc(it.url)}\"/>" } + "\n</body></opml>\n"
        else -> backup().toString(1)
    }
    fun safeName(s: String) = s.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().take(50).ifEmpty { "live-globe" }

    // ---------- playlists (M3U, M3U8, TXT) → a new collection ----------
    private val radioHint = Regex("radio|fm|\\.mp3|\\.aac|\\.ogg|/;|icecast|shoutcast", RegexOption.IGNORE_CASE)
    fun parsePlaylist(text: String): List<Station> {
        val out = ArrayList<Station>(); val seen = HashSet<String>()
        var name = ""; var attrs: Map<String, String> = emptyMap(); var have = false
        for (raw in text.lineSequence()) {
            val ln = raw.trim(); if (ln.isEmpty()) continue
            if (ln.startsWith("#EXTINF")) {
                val m = HashMap<String, String>(); var last = 0
                for (x in Regex("([\\w-]+)=\"([^\"]*)\"").findAll(ln)) { m[x.groupValues[1]] = x.groupValues[2]; last = x.range.last + 1 }
                val comma = ln.indexOf(',', last); attrs = m; name = if (comma >= 0) ln.substring(comma + 1).trim() else ""; have = true
            } else if (!ln.startsWith("#")) {
                val url = ln; val nm = if (have) name else ""; val a = if (have) attrs else emptyMap(); have = false
                if (!url.startsWith("https://", true) || Regex("\\.mpd(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(url) || !seen.add(url)) continue
                if ("xxx" in (a["group-title"] ?: "").lowercase().split(';').map { it.trim() }) continue
                val clean = Text.cleanName(nm.replace(Regex("\\s*\\(\\d{3,4}p\\)"), "").replace(Regex("\\s*\\[[^\\]]*\\]"), "")).ifEmpty { Text.cleanName(a["tvg-name"]) }.ifEmpty { "ערוץ ללא שם" }
                val tid = a["tvg-id"] ?: ""
                var cc = Regex("\\.([a-z]{2})(?:@|$)", RegexOption.IGNORE_CASE).find(tid)?.groupValues?.get(1)?.uppercase() ?: ""; if (cc == "UK") cc = "GB"
                val isRadio = radioHint.containsMatchIn("$clean $url") && !Regex("\\.m3u8", RegexOption.IGNORE_CASE).containsMatchIn(url)
                out += Station("c:$url", clean, url, emptyList(), a["tvg-logo"]?.takeIf { it.startsWith("https") } ?: "", cc, emptyList(), "", 0, null, null, 0, 0, null, Int.MAX_VALUE,
                    kind = if (isRadio) "radio" else "tv", quality = Regex("\\((\\d{3,4}p)\\)").find(nm)?.groupValues?.get(1) ?: "", ch = tid.substringBefore('@'))
            }
        }
        return out
    }

    sealed interface Result { data class Backup(val n: Int) : Result; data class Playlist(val name: String, val n: Int) : Result; data object NotOurs : Result; data object Empty : Result }

    /** a file's text: our JSON backup is merged in, anything else is read as a playlist and becomes a new collection */
    fun importText(lib: Library, raw: String, fileName: String?): Result {
        val text = raw.removePrefix("\ufeff")
        if (text.trimStart().startsWith("{")) return try { Result.Backup(lib.mergeBackup(JSONObject(text))) } catch (e: Exception) { Result.NotOurs }
        val got = parsePlaylist(text)
        if (got.isEmpty()) return Result.Empty
        val name = (fileName ?: "").substringAfterLast('/').replace(Regex("\\.(m3u8?|txt)$", RegexOption.IGNORE_CASE), "").ifBlank { "פלייליסט מיובא" }.take(40)
        lib.importCollection(name, got.take(MAX_PLAYLIST))
        return Result.Playlist(name, minOf(got.size, MAX_PLAYLIST))
    }

    /** blocking; call from Dispatchers.IO */
    fun fetchText(url: String, timeout: Int = 30000, maxBytes: Int = 8 shl 20): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = timeout; readTimeout = timeout; setRequestProperty("User-Agent", "LiveGlobe-Android/1.0") }
        try {
            if (c.responseCode !in 200..299) throw java.io.IOException("HTTP ${c.responseCode}")
            val b = c.inputStream.use { s -> val bo = ByteArrayOutputStream(); val buf = ByteArray(16384); var n = 0
                while (true) { val r = s.read(buf); if (r < 0) break; n += r; if (n > maxBytes) break; bo.write(buf, 0, r) }; bo.toByteArray() }
            return String(b, Charsets.UTF_8)
        } finally { c.disconnect() }
    }

    /** the site's "בדיקת השידור": an m3u8 must start with #EXTM3U; other streams must answer with sound within 10 s. Blocking. */
    enum class Probe { OK, NOT_STREAM, DEAD, TIMEOUT, UNKNOWN }
    fun probe(url: String): Probe {
        val hls = Regex("\\.m3u8(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(url)
        return try {
            val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 10000; readTimeout = 10000; setRequestProperty("User-Agent", "LiveGlobe-Android/1.0"); setRequestProperty("Icy-MetaData", "1") }
            try {
                if (c.responseCode !in 200..299) return Probe.DEAD
                val type = (c.contentType ?: "").lowercase()
                val head = c.inputStream.use { s -> val b = ByteArray(2048); val n = s.read(b); if (n <= 0) ByteArray(0) else b.copyOf(n) }
                val start = String(head, Charsets.ISO_8859_1)
                when {
                    hls || start.trimStart().startsWith("#EXTM3U") -> if (start.trimStart().startsWith("#EXTM3U")) Probe.OK else if (hls) Probe.NOT_STREAM else Probe.OK
                    type.startsWith("text/html") -> Probe.NOT_STREAM
                    head.isEmpty() -> Probe.DEAD
                    else -> Probe.OK
                }
            } finally { c.disconnect() }
        } catch (e: java.net.SocketTimeoutException) { Probe.TIMEOUT } catch (e: Exception) { Probe.DEAD }
    }

    // ---------- health check of radio favourites against Radio Browser ----------
    class Health(val ok: Int, val bad: Int, val moved: Int, val gone: Int, val newUrls: Map<String, String>, val dead: Set<String>, val alive: Set<String>)
    fun checkable(favs: List<Station>) = favs.filter { !it.isTv && it.id.startsWith("r:") }
    /** blocking; checks in chunks of 40 as the site does. Apply the result with Library.applyHealth on the main thread. */
    fun healthCheck(favs: List<Station>): Health {
        val radios = checkable(favs)
        var ok = 0; var bad = 0; var moved = 0; var gone = 0
        val dead = HashSet<String>(); val alive = HashSet<String>(); val newUrls = HashMap<String, String>()
        for (chunk in radios.chunked(40)) {
            val arr = rb("stations/byuuid?uuids=" + chunk.joinToString(",") { it.id.removePrefix("r:") })
            val map = (0 until arr.length()).map { arr.getJSONObject(it) }.associateBy { it.optString("stationuuid") }
            for (f in chunk) {
                val g = map[f.id.removePrefix("r:")] ?: run { gone++; null } ?: continue
                val u = g.optString("url_resolved").ifEmpty { g.optString("url") }
                if (u.isNotEmpty() && u != f.url && u.startsWith("https:")) { newUrls[f.id] = u; moved++ }
                if (g.optInt("lastcheckok") == 1) { ok++; alive += f.id } else { bad++; dead += f.id }
            }
        }
        return Health(ok, bad, moved, gone, newUrls, dead, alive)
    }
    private fun rb(path: String): JSONArray {
        var err: Exception? = null
        for (h in listOf("de1.api.radio-browser.info", "fi1.api.radio-browser.info", "de2.api.radio-browser.info")) {
            try { return JSONArray(fetchText("https://$h/json/$path", 30000)) } catch (e: Exception) { err = e }
        }
        throw err ?: java.io.IOException("no server")
    }
}
