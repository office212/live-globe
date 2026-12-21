package com.office212.liveglobe.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

/** Favourites and recently played stations, kept on the phone only. No account, nothing leaves the device. */
class Library(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("library", Context.MODE_PRIVATE)
    val favorites = mutableStateListOf<Station>().apply { addAll(read("fav")) }
    val recent = mutableStateListOf<Station>().apply { addAll(read("recent")) }

    /** stations the person chose not to see again (the site's "הסתרה") */
    val hidden = mutableStateListOf<Station>().apply { addAll(read("hidden")) }
    fun hide(s: Station) { if (hidden.none { it.id == s.id }) { hidden.add(0, s); write("hidden", hidden) } }
    fun unhide(s: Station) { hidden.removeAll { it.id == s.id }; write("hidden", hidden) }
    fun clearRecent() { recent.clear(); write("recent", recent) }

    fun isFavorite(id: String?) = id != null && favorites.any { it.id == id }

    fun toggleFavorite(s: Station) {
        val i = favorites.indexOfFirst { it.id == s.id }
        if (i >= 0) favorites.removeAt(i) else favorites.add(0, s)
        write("fav", favorites)
    }

    fun played(s: Station) {
        recent.removeAll { it.id == s.id }
        recent.add(0, s)
        while (recent.size > 30) recent.removeAt(recent.size - 1)
        write("recent", recent)
    }

    private fun read(key: String): List<Station> = try {
        val a = JSONArray(prefs.getString(key, "[]"))
        List(a.length()) { fromJson(a.getJSONObject(it)) }
    } catch (e: Exception) { emptyList() }

    private fun write(key: String, list: List<Station>) {
        prefs.edit().putString(key, JSONArray(list.map { toJson(it) }).toString()).apply()
    }

    companion object {
        fun toJson(s: Station) = JSONObject().apply {
            put("id", s.id); put("name", s.name); put("url", s.url); put("alts", JSONArray(s.alts)); put("logo", s.logo)
            put("cc", s.cc); put("tags", JSONArray(s.tags)); put("codec", s.codec); put("bitrate", s.bitrate)
            put("canon", s.canon ?: ""); put("order", s.canonOrder)
            put("kind", s.kind); put("quality", s.quality); put("ch", s.ch); put("group", s.group); put("geo", s.geoBlocked)
        }
        fun fromJson(o: JSONObject): Station {
            fun arr(k: String) = o.optJSONArray(k)?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
            return Station(o.getString("id"), o.getString("name"), o.getString("url"), arr("alts"), o.optString("logo"),
                o.optString("cc"), arr("tags"), o.optString("codec"), o.optInt("bitrate"), null, null, 0, 0,
                o.optString("canon").ifEmpty { null }, o.optInt("order", Int.MAX_VALUE),
                kind = o.optString("kind", "radio"), quality = o.optString("quality"), ch = o.optString("ch"), group = o.optString("group"), geoBlocked = o.optBoolean("geo"))
        }
    }
}
