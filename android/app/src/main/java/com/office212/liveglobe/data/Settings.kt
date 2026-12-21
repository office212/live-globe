package com.office212.liveglobe.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.reflect.KProperty

/** Settings kept between launches, as the website's S object in localStorage. */
class Settings(ctx: Context) {
    private val p = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)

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
}
