package com.office212.liveglobe.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.reflect.KProperty

/** Settings kept between launches, as the website's S object in localStorage. */
class Settings(ctx: Context, profile: String = "") {
    private val p = ctx.getSharedPreferences(if (profile.isEmpty()) "settings" else "settings-$profile", Context.MODE_PRIVATE)

    private val prefsAll = ArrayList<Pref<*>>()
    private inner class Pref<T>(val key: String, private val def: T) {
        init { prefsAll += this }
        fun reset() { v = def }
        @Suppress("UNCHECKED_CAST")
        private var v by mutableStateOf(when (def) {
            is Boolean -> p.getBoolean(key, def) as T; is Float -> p.getFloat(key, def) as T
            is Int -> p.getInt(key, def) as T; else -> (p.getString(key, def as String) ?: def) as T
        })
        operator fun getValue(r: Any?, prop: KProperty<*>): T = v
        operator fun setValue(r: Any?, prop: KProperty<*>, value: T) {
            v = value
            p.edit().apply { when (value) { is Boolean -> putBoolean(key, value); is Float -> putFloat(key, value); is Int -> putInt(key, value); else -> putString(key, value as String) } }.apply()
        }
    }

    // TV, as tvplus.js defaults
    var tvFit by Pref("tvFit", "contain")          // contain | cover | fill
    var tvAutoHide by Pref("tvAutoHide", true)
    var tvAlt by Pref("tvAlt", true)
    var wake by Pref("wake", true)
    var orient by Pref("orient", true)
    var autoPip by Pref("autoPip", true)           // on a phone, leaving the app while watching is the usual way into PiP
    var tvBright by Pref("tvBright", 1f)
    var tvContrast by Pref("tvContrast", 1f)
    var tvSat by Pref("tvSat", 1f)
    var tvNight by Pref("tvNight", false)
    var miniSize by Pref("miniSize", "m")         // s | m | l   (floating TV window)
    var miniCorner by Pref("miniCorner", "bl")    // tl | tr | bl | br
    var tvSkipDead by Pref("tvSkipDead", false)
    var hideGeo by Pref("hideGeo", false)
    var tvLogos by Pref("tvLogos", true)
    var hiddenTvCats by Pref("hiddenTvCats", "")  // comma-separated iptv-org category ids

    // look, as the site's Settings page
    var theme by Pref("theme", "night")           // night | black | purple | forest | sunset | light | auto
    var accent by Pref("accent", "amber")         // one of the 8 swatches, or "custom"
    var accentCustom by Pref("accentCustom", "#ffb547") // the free colour picker (the site's accentCustom)
    var stationAccent by Pref("stationAccent", false)
    var cards by Pref("cards", "normal")          // compact | normal | large
    var radioShape by Pref("radioShape", "square")// square | circle
    var radius by Pref("radius", "round")         // round | sharp
    var font by Pref("font", "normal")            // small | normal | big | huge
    var contrast by Pref("contrast", false)
    var motion by Pref("motion", "auto")          // auto | on | off

    // globe
    var spin by Pref("spin", true)
    var spinSpeed by Pref("spinSpeed", "normal")  // slow | normal | fast
    var dayNight by Pref("dayNight", true)
    var sunMark by Pref("sunMark", true)
    var skin by Pref("skin", "night")             // night | ocean | mono | neon | paper  (globe.js SKINS)
    var graticule by Pref("graticule", false)
    var stars by Pref("stars", true)
    var labels by Pref("labels", true)
    var lights by Pref("lights", true)
    var arc by Pref("arc", true)
    var colouring by Pref("colouring", "plain")   // plain | heat | visited
    var homeCc by Pref("homeCc", "")
    var startMode by Pref("startMode", "last")    // last | fixed
    var startCc by Pref("startCc", "")
    var lastCc by Pref("lastCc", "")

    // playback
    var skipDead by Pref("skipDead", true)
    var reconnect by Pref("reconnect", true)
    var altSource by Pref("altSource", true)
    var fadeIn by Pref("fadeIn", true)
    var fadeSleep by Pref("fadeSleep", true)
    var tune by Pref("tune", true)
    var volPer by Pref("volPer", false)
    var autoplay by Pref("autoplay", false)
    var resumeLast by Pref("resumeLast", false)
    var stillListening by Pref("stillListening", 0) // hours: 0 never | 2 | 4
    var volume by Pref("volume", 1f)

    // home and country panel
    var countryPanel by Pref("countryPanel", true)
    var weather by Pref("weather", true)
    var heroPhoto by Pref("heroPhoto", true)
    var picks by Pref("picks", true)
    var homeRows by Pref("homeRows", "mine,country,pins,followed,time,world,hebrew,tvcats,genres")
    var tourPace by Pref("tourPace", 45)
    var byCategory by Pref("byCategory", false)    // stations and channels under category headings instead of one list
    var allRows by Pref("allRows", false)          // "להציג את כל N השורות", remembered as on the site
    var filter by Pref("filter", "all")           // all | radio | tv  (the site's top chips)
    var tips by Pref("tips", true)
    var haptics by Pref("haptics", false)
    var shake by Pref("shake", false)

    // modes
    var saver by Pref("saver", false)
    var kids by Pref("kids", false)
    var pin by Pref("pin", "")
    var tvScreen by Pref("tvScreen", false)

    // equaliser and sound
    var fx by Pref("fx", false)
    var eq by Pref("eq", "0,0,0,0,0")
    var eqPreset by Pref("eqPreset", "flat")
    var boost by Pref("boost", 1f)
    var pan by Pref("pan", 0f)
    var mono by Pref("mono", false)
    var viz by Pref("viz", "bars")
    var noise by Pref("noise", "")
    var noiseVol by Pref("noiseVol", 0.35f)

    var onboarded by Pref("onboarded", "")
    var listView by Pref("listView", "cards")     // cards | list | large

    /**
     * The settings as the website's S object, under the site's keys and value types (app.js DEF and each module's defaults()),
     * so a backup moves between the site and the app both ways. Keys the app does not have are left out.
     */
    fun toWeb(): org.json.JSONObject = org.json.JSONObject().apply {
        put("accent", accent); put("accentCustom", accentCustom); put("accentDyn", stationAccent); put("theme", theme); put("cards", cards)
        put("shape", radioShape); put("radius", radius); put("font", font); put("contrast", contrast); put("motion", motion)
        put("listView", if (listView == "cards") "grid" else listView); put("homeAll", allRows)
        put("skin", skin); put("mapMode", when (colouring) { "heat", "visited" -> colouring; else -> "none" })
        put("spin", spin); put("spinSpeed", when (spinSpeed) { "slow" -> 1; "fast" -> 3; else -> 2 }); put("terminator", dayNight); put("sun", sunMark)
        put("grat", graticule); put("stars", stars); put("labels", labels); put("dots", lights); put("home", homeCc); put("arc", arc)
        put("resume", resumeLast); put("autoskipRadio", skipDead); put("autoskipTv", tvSkipDead); put("hideGeo", hideGeo); put("logos", tvLogos)
        put("start", startMode); if (startCc.isNotEmpty()) put("startCc", startCc); put("volume", volume.toDouble())
        // discover.js
        put("cInfo", countryPanel); put("heroPhoto", heroPhoto); put("weather", weather); put("spot", picks); put("tourSec", tourPace)
        val shown = homeRows.split(',').toSet()
        put("hideGroups", org.json.JSONArray(GROUPS.filter { (app, _) -> app !in shown }.map { it.second }))
        // fx.js
        put("fx", fx); put("eq", org.json.JSONArray(eq.split(',').map { it.toDoubleOrNull() ?: 0.0 })); put("eqPreset", eqPreset); put("boost", boost.toDouble())
        put("pan", pan.toDouble()); put("mono", mono); put("viz", viz); put("tune", tune); put("fadeIn", fadeIn); put("fadeSleep", fadeSleep)
        put("reconnect", reconnect); put("altAuto", altSource); put("noise", noise); put("noiseVol", noiseVol.toDouble()); put("volPer", volPer)
        put("stillHours", stillListening); put("autoplay", autoplay)
        // modes.js
        put("kids", kids); put("pin", pin); put("hideCats", org.json.JSONArray(hiddenTvCats.split(',').filter { it.isNotEmpty() })); put("saver", saver)
        put("tvMode", tvScreen); put("haptic", haptics); put("shake", shake); put("tips", tips)
        // tvplus.js
        put("tvFit", tvFit); put("tvBright", tvBright.toDouble()); put("tvContrast", tvContrast.toDouble()); put("tvSat", tvSat.toDouble()); put("tvNight", tvNight)
        put("tvAutoHide", tvAutoHide); put("wake", wake); put("orient", orient); put("miniSize", miniSize); put("miniCorner", miniCorner); put("tvAlt", tvAlt); put("autoPip", autoPip)
    }

    /** A backup's settings, from the site or from the app: each known key is taken only when its type and value make sense (the site's restore()). */
    fun fromWeb(o: org.json.JSONObject) {
        fun str(k: String, ok: (String) -> Boolean = { true }, set: (String) -> Unit) { (o.opt(k) as? String)?.takeIf(ok)?.let(set) }
        fun bool(k: String, set: (Boolean) -> Unit) { (o.opt(k) as? Boolean)?.let(set) }
        fun num(k: String, set: (Double) -> Unit) { (o.opt(k) as? Number)?.toDouble()?.takeIf { !it.isNaN() }?.let(set) }
        str("accent", { it == "custom" || it in ACCENTS }) { accent = it }
        str("accentCustom", { Regex("^#[0-9a-fA-F]{6}$").matches(it) }) { accentCustom = it }
        bool("accentDyn") { stationAccent = it }
        str("theme", { it in listOf("night", "black", "purple", "forest", "sunset", "light", "auto") }) { theme = it }
        str("cards", { it in listOf("compact", "normal", "large") }) { cards = it }
        str("shape", { it in listOf("square", "circle") }) { radioShape = it }
        str("radius", { it in listOf("round", "sharp") }) { radius = it }
        str("font", { it in listOf("small", "normal", "big", "huge") }) { font = it }
        bool("contrast") { contrast = it }
        str("motion", { it in listOf("auto", "on", "off") }) { motion = it }
        str("listView", { it in listOf("grid", "list", "large", "cards") }) { listView = if (it == "grid") "cards" else it }
        bool("homeAll") { allRows = it }
        str("skin", { it in listOf("night", "ocean", "mono", "neon", "paper") }) { skin = it }
        str("mapMode", { it in listOf("none", "heat", "visited") }) { colouring = if (it == "none") "plain" else it }
        bool("spin") { spin = it }
        num("spinSpeed") { spinSpeed = when (it.toInt()) { 1 -> "slow"; 3 -> "fast"; else -> "normal" } }
        bool("terminator") { dayNight = it }; bool("sun") { sunMark = it }; bool("grat") { graticule = it }; bool("stars") { stars = it }
        bool("labels") { labels = it }; bool("dots") { lights = it }; bool("arc") { arc = it }
        str("home", { it.isEmpty() || Regex("^[A-Z]{2}$").matches(it) }) { homeCc = it }
        bool("resume") { resumeLast = it }; bool("autoskipRadio") { skipDead = it }; bool("autoskipTv") { tvSkipDead = it }
        bool("hideGeo") { hideGeo = it }; bool("logos") { tvLogos = it }
        str("start", { it == "last" || it == "fixed" }) { startMode = it }
        str("startCc", { Regex("^[A-Z]{2}$").matches(it) }) { startCc = it }
        num("volume") { volume = it.toFloat().coerceIn(0f, 1f) }
        bool("cInfo") { countryPanel = it }; bool("heroPhoto") { heroPhoto = it }; bool("weather") { weather = it }; bool("spot") { picks = it }
        num("tourSec") { tourPace = it.toInt().coerceIn(20, 180) }
        (o.opt("hideGroups") as? org.json.JSONArray)?.let { a -> val hide = List(a.length()) { a.optString(it) }.toSet()
            homeRows = GROUPS.filter { it.second !in hide }.joinToString(",") { it.first } }
        bool("fx") { fx = it }
        (o.opt("eq") as? org.json.JSONArray)?.takeIf { it.length() == 5 }?.let { a -> eq = List(5) { (a.optDouble(it, 0.0)).coerceIn(-12.0, 12.0) }.joinToString(",") { v -> if (v == Math.floor(v)) v.toInt().toString() else v.toString() } }
        str("eqPreset") { eqPreset = it }
        num("boost") { boost = it.toFloat().coerceIn(0.5f, 2f) }; num("pan") { pan = it.toFloat().coerceIn(-1f, 1f) }
        bool("mono") { mono = it }; str("viz") { viz = it }; bool("tune") { tune = it }; bool("fadeIn") { fadeIn = it }; bool("fadeSleep") { fadeSleep = it }
        bool("reconnect") { reconnect = it }; bool("altAuto") { altSource = it }; str("noise") { noise = it }
        num("noiseVol") { noiseVol = it.toFloat().coerceIn(0f, 1f) }; bool("volPer") { volPer = it }
        num("stillHours") { stillListening = it.toInt().let { h -> if (h in listOf(0, 2, 4)) h else 0 } }; bool("autoplay") { autoplay = it }
        bool("kids") { kids = it }; str("pin", { it.isEmpty() || Regex("^\\d{4}$").matches(it) }) { pin = it }
        (o.opt("hideCats") as? org.json.JSONArray)?.let { a -> hiddenTvCats = List(a.length()) { a.optString(it) }.filter { it.isNotEmpty() }.joinToString(",") }
        bool("saver") { saver = it }; bool("tvMode") { tvScreen = it }; bool("haptic") { haptics = it }; bool("shake") { shake = it }; bool("tips") { tips = it }
        str("tvFit", { it in listOf("contain", "cover", "fill") }) { tvFit = it }
        num("tvBright") { tvBright = it.toFloat().coerceIn(.5f, 1.5f) }; num("tvContrast") { tvContrast = it.toFloat().coerceIn(.5f, 1.5f) }; num("tvSat") { tvSat = it.toFloat().coerceIn(0f, 2f) }
        bool("tvNight") { tvNight = it }; bool("tvAutoHide") { tvAutoHide = it }; bool("wake") { wake = it }; bool("orient") { orient = it }
        str("miniSize", { it in listOf("s", "m", "l") }) { miniSize = it }; str("miniCorner", { it in listOf("tl", "tr", "bl", "br") }) { miniCorner = it }
        bool("tvAlt") { tvAlt = it }; bool("autoPip") { autoPip = it }
    }

    companion object {
        /** the app's home row groups and the site's names for them (discover.js GROUPS) */
        val GROUPS = listOf("mine" to "mine", "country" to "country", "pins" to "pinned", "followed" to "follow", "time" to "now",
            "world" to "world", "hebrew" to "hebrew", "tvcats" to "tv", "genres" to "genres")
        val ACCENTS = listOf("amber", "red", "teal", "violet", "green", "pink", "orange", "blue")
    }

    /**
     * Back to the defaults, at once and without restarting; favourites and history stay (the site's "איפוס"). What the site keeps
     * outside its settings stays too: the last country, the radio/TV choice and that the welcome was already shown.
     */
    fun reset() {
        val keep = setOf("lastCc", "filter", "onboarded")
        p.edit().apply { for (x in prefsAll) if (x.key !in keep) remove(x.key) }.apply()
        for (x in prefsAll) if (x.key !in keep) x.reset()
    }
}
