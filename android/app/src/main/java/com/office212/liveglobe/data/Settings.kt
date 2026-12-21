package com.office212.liveglobe.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.reflect.KProperty

/** Settings kept between launches, as the website's S object in localStorage. */
class Settings(ctx: Context, profile: String = "") {
    private val p = ctx.getSharedPreferences(if (profile.isEmpty()) "settings" else "settings-$profile", Context.MODE_PRIVATE)

    private inner class Pref<T>(private val key: String, private val def: T) {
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
    var accent by Pref("accent", "amber")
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

    /** Back to the defaults; favourites and history stay (the site's "איפוס"). */
    fun reset() { p.edit().clear().apply() }
}
