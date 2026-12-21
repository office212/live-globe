package com.office212.liveglobe.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/** The rest of a country's row in data/catalog.json (fields 7..11), which [Country] does not carry. */
data class Facts(val borders: List<String>, val currency: String, val phone: String, val langs: List<String>, val capital: String)

data class Capital(val name: String, val lat: Double, val lng: Double, val tz: String)
data class Day(val date: String, val min: Int, val max: Int)
data class Weather(val temp: Int, val code: Int, val sunrise: String, val sunset: String, val days: List<Day>)
data class Wiki(val text: String, val img: String?, val url: String?)

/**
 * The website's country panel data (js/discover.js): capital from the Open-Meteo geocoder (kept forever),
 * weather from Open-Meteo (30 minutes), the Wikipedia lead (a day), all kept as files under cacheDir/info.
 */
object Info {
    /** tests put ready answers here so nothing goes to the network */
    val preset = HashMap<String, Any?>()
    /** a preset answer that never comes, to show the loading state */
    object Pending
    private suspend fun pending(key: String) { if (preset[key] === Pending) kotlinx.coroutines.awaitCancellation() }

    private var facts: Map<String, Facts>? = null
    fun facts(ctx: Context, cc: String): Facts? {
        if (facts == null) facts = try {
            val f = File(ctx.filesDir, "catalog.json")
            val text = if (f.exists()) f.readText() else ctx.assets.open("catalog.json").bufferedReader().use { it.readText() }
            val cs = JSONObject(text).getJSONObject("countries")
            cs.keys().asSequence().associate { k ->
                val a = cs.getJSONArray(k)
                fun s(i: Int) = a.optString(i).takeIf { it != "null" } ?: ""
                fun l(i: Int) = s(i).split(',').filter { it.isNotBlank() }
                s(0) to Facts(l(7), s(8), s(9), l(10), s(11))
            }
        } catch (_: Exception) { emptyMap() }
        return facts!![cc]
    }

    // countries that span several clocks: the capital's zone, until the geocoder confirms it (discover.js CAP_TZ)
    private val CAP_TZ = mapOf("US" to "America/New_York", "RU" to "Europe/Moscow", "CA" to "America/Toronto", "AU" to "Australia/Sydney", "BR" to "America/Sao_Paulo",
        "MX" to "America/Mexico_City", "CN" to "Asia/Shanghai", "ID" to "Asia/Jakarta", "KZ" to "Asia/Almaty", "AR" to "America/Argentina/Buenos_Aires", "CL" to "America/Santiago",
        "ES" to "Europe/Madrid", "PT" to "Europe/Lisbon", "CD" to "Africa/Kinshasa", "MN" to "Asia/Ulaanbaatar", "NZ" to "Pacific/Auckland", "UA" to "Europe/Kyiv",
        "EC" to "America/Guayaquil", "MY" to "Asia/Kuala_Lumpur", "UZ" to "Asia/Tashkent", "GL" to "America/Nuuk", "PG" to "Pacific/Port_Moresby", "FR" to "Europe/Paris",
        "GB" to "Europe/London", "NL" to "Europe/Amsterdam", "DK" to "Europe/Copenhagen", "NO" to "Europe/Oslo", "ZA" to "Africa/Johannesburg", "IL" to "Asia/Jerusalem", "DE" to "Europe/Berlin")

    /** the capital's time zone: the geocoder's answer if we have it, then the known list, then the catalog's */
    fun tzOf(ctx: Context, c: Country): ZoneId {
        val id = cachedCapital(ctx, c.a2, true)?.tz ?: cachedCapital(ctx, c.a2, false)?.tz ?: CAP_TZ[c.a2] ?: c.tz
        return runCatching { ZoneId.of(id) }.getOrElse { runCatching { ZoneId.of(c.tz) }.getOrDefault(ZoneId.systemDefault()) }
    }

    fun timeIn(zone: ZoneId, now: Long = System.currentTimeMillis()): String =
        DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(now).atZone(zone))

    /** hours from the listener's clock, to the half hour */
    fun hoursFromMe(zone: ZoneId, now: Long = System.currentTimeMillis()): Double {
        val there = zone.rules.getOffset(Instant.ofEpochMilli(now)).totalSeconds
        val here = TimeZone.getDefault().getOffset(now) / 1000
        return ((there - here) / 3600.0 * 2).roundToInt() / 2.0
    }

    /** the part of day there: night, morning, afternoon, evening (as discover.js dayPartIn) */
    fun dayPart(zone: ZoneId, he: Boolean, now: Long = System.currentTimeMillis()): String {
        val h = Instant.ofEpochMilli(now).atZone(zone).hour
        return when {
            h < 5 || h >= 21 -> if (he) "לילה" else "night"
            h < 12 -> if (he) "בוקר" else "morning"
            h < 17 -> if (he) "צהריים" else "afternoon"
            else -> if (he) "ערב" else "evening"
        }
    }

    fun diffText(d: Double, he: Boolean): String {
        if (d == 0.0) return if (he) "אותה שעה כמו אצלכם" else "Same time as yours"
        val a = kotlin.math.abs(d); val n = if (a % 1.0 == 0.0) a.toInt().toString() else a.toString()
        return if (he) (if (a == 1.0) "שעה אחת" else "$n שעות") + if (d > 0) " לפניכם" else " אחריכם"
        else (if (a == 1.0) "1 hour" else "$n hours") + if (d > 0) " ahead of you" else " behind you"
    }

    private val WMO_HE = mapOf(0 to "בהיר", 1 to "בהיר ברובו", 2 to "מעונן חלקית", 3 to "מעונן", 45 to "ערפל", 48 to "ערפל", 51 to "טפטוף", 53 to "טפטוף", 55 to "טפטוף",
        61 to "גשם קל", 63 to "גשם", 65 to "גשם חזק", 66 to "גשם קפוא", 67 to "גשם קפוא", 71 to "שלג קל", 73 to "שלג", 75 to "שלג כבד", 77 to "שלג",
        80 to "ממטרים", 81 to "ממטרים", 82 to "ממטרים עזים", 85 to "ממטרי שלג", 86 to "ממטרי שלג", 95 to "סופת רעמים", 96 to "סופת ברד", 99 to "סופת ברד")
    private val WMO_EN = mapOf(0 to "Clear", 1 to "Mostly clear", 2 to "Partly cloudy", 3 to "Cloudy", 45 to "Fog", 48 to "Fog", 51 to "Drizzle", 53 to "Drizzle", 55 to "Drizzle",
        61 to "Light rain", 63 to "Rain", 65 to "Heavy rain", 66 to "Freezing rain", 67 to "Freezing rain", 71 to "Light snow", 73 to "Snow", 75 to "Heavy snow", 77 to "Snow",
        80 to "Showers", 81 to "Showers", 82 to "Heavy showers", 85 to "Snow showers", 86 to "Snow showers", 95 to "Thunderstorm", 96 to "Hailstorm", 99 to "Hailstorm")
    fun condition(code: Int, he: Boolean) = (if (he) WMO_HE else WMO_EN)[code] ?: ""

    fun continent(code: String, he: Boolean) = when (code) {
        "EU" -> if (he) "אירופה" else "Europe"; "AS" -> if (he) "אסיה" else "Asia"
        "NA" -> if (he) "צפון ומרכז אמריקה" else "North & Central America"; "SA" -> if (he) "דרום אמריקה" else "South America"
        "AF" -> if (he) "אפריקה" else "Africa"; "OC" -> if (he) "אוקיאניה" else "Oceania"; else -> ""
    }

    private val L3 = mapOf("heb" to "he", "eng" to "en", "ara" to "ar", "rus" to "ru", "fra" to "fr", "spa" to "es", "deu" to "de", "ita" to "it", "por" to "pt", "tur" to "tr",
        "ell" to "el", "hin" to "hi", "zho" to "zh", "jpn" to "ja", "kor" to "ko", "nld" to "nl", "pol" to "pl", "ukr" to "uk", "ron" to "ro", "hun" to "hu", "swe" to "sv",
        "fas" to "fa", "amh" to "am", "yid" to "yi", "nor" to "no", "dan" to "da", "fin" to "fi", "ces" to "cs", "bul" to "bg", "srp" to "sr", "hrv" to "hr", "tha" to "th",
        "vie" to "vi", "ind" to "id", "msa" to "ms", "ben" to "bn", "urd" to "ur", "swa" to "sw", "cat" to "ca", "gle" to "ga", "isl" to "is", "kat" to "ka", "hye" to "hy",
        "aze" to "az", "kaz" to "kk", "tam" to "ta", "afr" to "af")
    private fun loc(he: Boolean): Locale = if (he) Locale.forLanguageTag("he") else Locale.ENGLISH

    /** up to three languages, named in the app's language; codes without a name are left out, as the site does */
    fun languages(f: Facts, he: Boolean): String = f.langs.mapNotNull { l ->
        val code = L3[l] ?: l
        Locale.forLanguageTag(code).getDisplayLanguage(loc(he)).takeIf { it.isNotBlank() && !it.equals(code, true) && !it.equals(l, true) }
    }.take(3).joinToString(", ")

    fun currency(f: Facts, he: Boolean): String = runCatching { Currency.getInstance(f.currency).getDisplayName(loc(he)) }.getOrNull()
        ?.takeIf { !it.equals(f.currency, true) } ?: ""

    fun weekday(date: String, he: Boolean): String = runCatching { LocalDate.parse(date).dayOfWeek.getDisplayName(TextStyle.SHORT, loc(he)) }.getOrDefault("")

    // ---------- network, with files under cacheDir/info ----------

    private fun dir(ctx: Context) = File(ctx.cacheDir, "info").apply { mkdirs() }
    private fun read(ctx: Context, name: String, maxAgeMs: Long): String? {
        val f = File(dir(ctx), name)
        return if (f.exists() && (maxAgeMs <= 0 || System.currentTimeMillis() - f.lastModified() < maxAgeMs)) runCatching { f.readText() }.getOrNull() else null
    }
    private fun write(ctx: Context, name: String, text: String) { runCatching { val t = File(dir(ctx), "$name.tmp"); t.writeText(text); t.renameTo(File(dir(ctx), name)) } }
    private fun get(url: String): String {
        val c = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 9000; readTimeout = 9000
            setRequestProperty("User-Agent", "LiveGlobe-Android/1.0 (https://office212.github.io/live-globe/)")
        }
        try { if (c.responseCode !in 200..299) error("HTTP ${c.responseCode}"); return c.inputStream.bufferedReader().use { it.readText() } } finally { c.disconnect() }
    }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun capitalJson(o: JSONObject) = Capital(o.getString("name"), o.getDouble("lat"), o.getDouble("lng"), o.optString("tz"))
    fun cachedCapital(ctx: Context, cc: String, he: Boolean): Capital? =
        (preset["cap:$cc:${if (he) "he" else "en"}"] as? Capital) ?: read(ctx, "geo-$cc-${if (he) "he" else "en"}.json", 0)?.let { runCatching { capitalJson(JSONObject(it)) }.getOrNull() }

    /** the capital, named in the app's language (Open-Meteo geocoder); kept forever */
    suspend fun capital(ctx: Context, c: Country, he: Boolean): Capital? = cachedCapital(ctx, c.a2, he) ?: withContext(Dispatchers.IO) {
        if ("cap:${c.a2}:${if (he) "he" else "en"}" in preset) return@withContext null
        val name = facts(ctx, c.a2)?.capital?.takeIf { it.isNotBlank() } ?: return@withContext null
        runCatching {
            val j = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?name=${enc(name)}&count=5&language=${if (he) "he" else "en"}"))
            val rs = j.optJSONArray("results") ?: JSONArray()
            val r = (0 until rs.length()).map { rs.getJSONObject(it) }.let { l -> l.firstOrNull { it.optString("country_code") == c.a2 } ?: l.firstOrNull() } ?: return@runCatching null
            val cap = Capital(r.getString("name"), r.getDouble("latitude"), r.getDouble("longitude"), r.optString("timezone"))
            write(ctx, "geo-${c.a2}-${if (he) "he" else "en"}.json", JSONObject().put("name", cap.name).put("lat", cap.lat).put("lng", cap.lng).put("tz", cap.tz).toString())
            cap
        }.getOrNull()
    }

    fun parseWeather(text: String): Weather? {
        val j = JSONObject(text); val cur = j.optJSONObject("current") ?: return null
        val d = j.optJSONObject("daily")
        fun arr(k: String) = d?.optJSONArray(k)
        val time = arr("time"); val mn = arr("temperature_2m_min"); val mx = arr("temperature_2m_max")
        val days = if (time == null || mn == null || mx == null) emptyList() else (1 until time.length()).map { i -> Day(time.getString(i), mn.getDouble(i).roundToInt(), mx.getDouble(i).roundToInt()) }
        fun hm(k: String) = arr(k)?.optString(0)?.let { if (it.length >= 16) it.substring(11, 16) else "" } ?: ""
        return Weather(cur.getDouble("temperature_2m").roundToInt(), cur.optInt("weather_code"), hm("sunrise"), hm("sunset"), days.take(2))
    }

    /** weather now at the capital (or the country's middle), kept 30 minutes */
    suspend fun weather(ctx: Context, c: Country, he: Boolean): Weather? {
        pending("wx:${c.a2}")
        if ("wx:${c.a2}" in preset) return preset["wx:${c.a2}"] as? Weather
        read(ctx, "wx-${c.a2}.json", 30 * 60_000L)?.let { t -> runCatching { parseWeather(t) }.getOrNull()?.let { return it } }
        val cap = capital(ctx, c, he)
        return withContext(Dispatchers.IO) {
            val text = get("https://api.open-meteo.com/v1/forecast?latitude=${cap?.lat ?: c.lat}&longitude=${cap?.lng ?: c.lng}&current=temperature_2m,weather_code,is_day,wind_speed_10m" +
                "&daily=temperature_2m_max,temperature_2m_min,weather_code,sunrise,sunset&forecast_days=3&timezone=auto")
            val w = parseWeather(text)
            if (w != null) write(ctx, "wx-${c.a2}.json", text)
            w
        }
    }

    private val FOREIGN_PAREN = Regex("\\s*\\([^)]*[\\u3040-\\u30ff\\u4e00-\\u9fff\\u0600-\\u06ff][^)]*\\)")
    fun parseWiki(text: String): Wiki? {
        val pages = JSONObject(text).optJSONObject("query")?.optJSONObject("pages") ?: return null
        val p = pages.keys().asSequence().firstOrNull()?.let { pages.getJSONObject(it) } ?: return null
        val ex = p.optString("extract").takeIf { it.isNotBlank() } ?: return null
        return Wiki(ex.replace(FOREIGN_PAREN, "").trim(), p.optJSONObject("thumbnail")?.optString("source")?.takeIf { it.isNotBlank() }, p.optString("fullurl").takeIf { it.isNotBlank() })
    }

    /** the first three sentences of the country's article, and its lead picture (Hebrew Wikipedia, English in English); kept a day */
    suspend fun wiki(ctx: Context, c: Country, he: Boolean): Wiki? {
        val key = "wiki:${c.a2}:${if (he) "he" else "en"}"
        pending(key)
        if (key in preset) return preset[key] as? Wiki
        val file = "wiki-${c.a2}-${if (he) "he" else "en"}.json"
        read(ctx, file, 24 * 3600_000L)?.let { t -> return runCatching { parseWiki(t) }.getOrNull() }
        return withContext(Dispatchers.IO) {
            val host = if (he) "he" else "en"
            val text = get("https://$host.wikipedia.org/w/api.php?action=query&prop=extracts%7Cpageimages%7Cinfo&inprop=url&exintro=1&explaintext=1&exsentences=3" +
                "&titles=${enc(if (he) c.he else c.en)}&format=json&pithumbsize=1000&redirects=1")
            write(ctx, file, text)
            parseWiki(text)
        }
    }

    /** the lead picture as a local file, fetched once with a proper User-Agent (Wikimedia asks for one) */
    suspend fun photo(ctx: Context, c: Country, he: Boolean): File? {
        (preset["photo:${c.a2}"] as? File)?.let { return it }
        if ("photo:${c.a2}" in preset) return null
        val f = File(dir(ctx), "photo-${c.a2}.img")
        if (f.exists() && f.length() > 0) return f
        // the Hebrew article's picture, as the site; the English one if the Hebrew article has none
        val url = runCatching { wiki(ctx, c, true) }.getOrNull()?.img ?: (if (!he) runCatching { wiki(ctx, c, false) }.getOrNull()?.img else null) ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 9000; readTimeout = 15000; setRequestProperty("User-Agent", "LiveGlobe-Android/1.0 (https://office212.github.io/live-globe/)") }
                try { if (conn.responseCode !in 200..299) return@runCatching null; val t = File(dir(ctx), "photo-${c.a2}.tmp"); conn.inputStream.use { i -> t.outputStream().use { i.copyTo(it) } }; t.renameTo(f); f } finally { conn.disconnect() }
            }.getOrNull()
        }
    }
}
