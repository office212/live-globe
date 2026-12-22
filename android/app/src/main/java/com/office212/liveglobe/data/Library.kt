package com.office212.liveglobe.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

/** Favourites and recently played stations, kept on the phone only. No account, nothing leaves the device. */
class Library(ctx: Context, profile: String = "") {
    /** each profile has its own library, as the site keeps a key prefix per profile */
    private val prefs = ctx.getSharedPreferences(if (profile.isEmpty()) "library" else "library-$profile", Context.MODE_PRIVATE)
    val favorites = mutableStateListOf<Station>().apply { addAll(read("fav")) }
    val recent = mutableStateListOf<Station>().apply { addAll(read("recent")) }

    /** stations the person chose not to see again (the site's "הסתרה") */
    val hidden = mutableStateListOf<Station>().apply { addAll(read("hidden")) }
    fun hide(s: Station) { if (hidden.none { it.id == s.id }) { hidden.add(0, s); write("hidden", hidden) } }
    fun unhide(s: Station) { hidden.removeAll { it.id == s.id }; write("hidden", hidden) }
    fun clearRecent() { recent.clear(); times.clear(); write("recent", recent); writeMap("times", times) }

    fun isFavorite(id: String?) = id != null && favorites.any { it.id == id }

    fun toggleFavorite(s: Station) {
        val i = favorites.indexOfFirst { it.id == s.id }
        if (i >= 0) { favorites.removeAt(i); if (pinnedFavs.remove(s.id)) writeStrings("pinnedFavs", pinnedFavs) } else favorites.add(0, s)
        write("fav", favorites)
    }
    /** "ביטול" after a removal: the list exactly as it was, order and pins included */
    fun restoreFavorites(list: List<Station>, pins: List<String>) {
        favorites.clear(); favorites.addAll(list); write("fav", favorites)
        pinnedFavs.clear(); pinnedFavs.addAll(pins); writeStrings("pinnedFavs", pinnedFavs)
    }

    /** puts the favourites back as they were (undo) */
    fun setFavorites(l: List<Station>) { favorites.clear(); favorites.addAll(l); write("fav", favorites) }

    fun played(s: Station) {
        recent.removeAll { it.id == s.id }
        recent.add(0, s)
        while (recent.size > 120) times.remove(recent.removeAt(recent.size - 1).id)
        write("recent", recent)
        times[s.id] = System.currentTimeMillis(); writeMap("times", times)
    }
    fun forget(s: Station) { recent.removeAll { it.id == s.id }; times.remove(s.id); write("recent", recent); writeMap("times", times) }
    /** when each item was last played, for the history page grouped by day */
    val times = androidx.compose.runtime.mutableStateMapOf<String, Long>().apply { putAll(readMap("times").mapValues { it.value.toLong() }) }

    // ---- favourites: pin to top, reorder, personal note and name (the site's details page) ----
    val pinnedFavs = androidx.compose.runtime.mutableStateListOf<String>().apply { addAll(readStrings("pinnedFavs")) }
    fun togglePin(s: Station) { if (!pinnedFavs.remove(s.id)) pinnedFavs.add(s.id); writeStrings("pinnedFavs", pinnedFavs) }
    fun moveFavorite(s: Station, by: Int) {
        val i = favorites.indexOfFirst { it.id == s.id }; val j = i + by
        if (i < 0 || j !in favorites.indices) return
        favorites.removeAt(i); favorites.add(j, s); write("fav", favorites)
    }
    fun sortFavorites(by: String, countryName: (String) -> String) {
        val l = when (by) { "name" -> favorites.sortedBy { (aliases[it.id] ?: it.name).lowercase() }; "country" -> favorites.sortedBy { countryName(it.cc) }; else -> favorites.sortedBy { if (it.isTv) 1 else 0 } }
        favorites.clear(); favorites.addAll(l); write("fav", favorites)
    }
    fun orderedFavorites(): List<Station> = favorites.sortedBy { if (it.id in pinnedFavs) 0 else 1 }
    fun removeFavorites(ids: Set<String>) { favorites.removeAll { it.id in ids }; write("fav", favorites); if (pinnedFavs.removeAll { it in ids }) writeStrings("pinnedFavs", pinnedFavs) }
    val notes = androidx.compose.runtime.mutableStateMapOf<String, String>().apply { putAll(readMap("notes")) }
    val aliases = androidx.compose.runtime.mutableStateMapOf<String, String>().apply { putAll(readMap("aliases")) }
    fun setNote(s: Station, t: String) { if (t.isBlank()) notes.remove(s.id) else { notes[s.id] = t.trim(); if (!isFavorite(s.id)) toggleFavorite(s) }; writeMap("notes", notes) }
    /** like the note, a name of your own makes the station a favourite, so it travels in backups (library.js editFav) */
    fun setAlias(s: Station, t: String) { if (t.isBlank()) aliases.remove(s.id) else { aliases[s.id] = t.trim().take(60); if (!isFavorite(s.id)) toggleFavorite(s) }; writeMap("aliases", aliases) }
    fun nameOf(s: Station) = aliases[s.id] ?: s.name

    // ---- collections ----
    class Collection(val id: String, val name: String, val items: List<Station>)
    val collections = androidx.compose.runtime.mutableStateListOf<Collection>().apply { addAll(readCollections()) }
    fun newCollection(name: String, items: List<Station> = emptyList()): Collection {
        val c = Collection(colId(), name.trim().take(40).ifEmpty { "אוסף" }, items.take(300)); collections.add(c); writeCollections(); return c
    }
    /** never the same twice, also for two collections made in the same millisecond */
    private fun colId() = "col" + java.util.UUID.randomUUID().toString().replace("-", "").take(10)
    fun renameCollection(c: Collection, name: String) { replace(c, Collection(c.id, name.trim().take(40), c.items)) }
    fun deleteCollection(c: Collection) { collections.removeAll { it.id == c.id }; writeCollections() }
    fun toggleIn(c: Collection, s: Station) = replace(c, Collection(c.id, c.name, if (c.items.any { it.id == s.id }) c.items.filter { it.id != s.id } else c.items + s))
    fun removeFrom(c: Collection, s: Station) = replace(c, Collection(c.id, c.name, c.items.filter { it.id != s.id }))
    private fun replace(c: Collection, n: Collection) { val i = collections.indexOfFirst { it.id == c.id }; if (i >= 0) collections[i] = n; writeCollections() }
    private fun readCollections(): List<Collection> = try {
        val a = JSONArray(prefs.getString("cols", "[]"))
        List(a.length()) { i -> a.getJSONObject(i).let { o -> val it2 = o.getJSONArray("items"); Collection(o.getString("id"), o.getString("name"), List(it2.length()) { fromJson(it2.getJSONObject(it)) }) } }
    } catch (e: Exception) { emptyList() }
    private fun writeCollections() { prefs.edit().putString("cols", JSONArray(collections.map { c -> JSONObject().put("id", c.id).put("name", c.name).put("items", JSONArray(c.items.map { toJson(it) })) }).toString()).apply() }

    // ---- own stations and channels ----
    val custom = mutableStateListOf<Station>().apply { addAll(read("custom")) }
    fun saveCustom(s: Station) { val i = custom.indexOfFirst { it.id == s.id }; if (i >= 0) custom[i] = s else custom.add(0, s); write("custom", custom) }
    fun deleteCustom(s: Station) { custom.removeAll { it.id == s.id }; write("custom", custom) }

    // ---- pinned lists (home rows), followed and visited countries, recent searches ----
    val pins = mutableStateListOf<ListDef>().apply { addAll(readStrings("pins").mapNotNull { runCatching { ListDef.fromJson(JSONObject(it)) }.getOrNull() }) }
    fun isPinned(d: ListDef) = pins.any { it.k == d.k && it.v == d.v }
    fun togglePinList(d: ListDef): Boolean { val had = pins.removeAll { it.k == d.k && it.v == d.v }; if (!had) { pins.add(d); while (pins.size > 30) pins.removeAt(0) }; writeStrings("pins", pins.map { it.toJson().toString() }); return !had }
    fun movePin(d: ListDef, by: Int) { val i = pins.indexOfFirst { it.k == d.k && it.v == d.v }; val j = i + by; if (i < 0 || j !in pins.indices) return; pins.add(j, pins.removeAt(i)); writeStrings("pins", pins.map { it.toJson().toString() }) }
    val followed = mutableStateListOf<String>().apply { addAll(readStrings("followC")) }
    fun toggleFollow(cc: String): Boolean { val had = followed.remove(cc); if (!had && followed.size < 12) followed.add(0, cc); writeStrings("followC", followed); return !had }
    val visited = mutableStateListOf<String>().apply { addAll(readStrings("visited")) }
    fun visit(cc: String) { visited.remove(cc); visited.add(0, cc); while (visited.size > 8) visited.removeAt(visited.size - 1); writeStrings("visited", visited) }
    val searches = mutableStateListOf<String>().apply { addAll(readStrings("searches")) }
    fun searched(q: String) { val t = q.trim(); if (t.length < 2) return; searches.remove(t); searches.add(0, t); while (searches.size > 10) searches.removeAt(searches.size - 1); writeStrings("searches", searches) }
    fun clearSearches() { searches.clear(); writeStrings("searches", searches) }

    /** everything, for backup and transfer (the site's JSON backup) */
    fun backup(): JSONObject = JSONObject().put("app", "live-globe").put("v", 1)
        .put("favs", JSONArray(favorites.map { toJson(it) })).put("custom", JSONArray(custom.map { toJson(it) }))
        .put("cols", JSONArray(collections.map { c -> JSONObject().put("id", c.id).put("name", c.name).put("items", JSONArray(c.items.map { toJson(it) })) }))
        .put("pins", JSONArray(pins.map { it.toJson() })).put("followC", JSONArray(followed)).put("notes", JSONObject(notes as Map<*, *>)).put("aliases", JSONObject(aliases as Map<*, *>))
    /** merges a backup in; returns how many items came in */
    fun restore(o: JSONObject): Int {
        var n = 0
        fun arr(k: String) = o.optJSONArray(k)?.let { a -> List(a.length()) { fromJson(a.getJSONObject(it)) } } ?: emptyList()
        for (s in arr("favs")) if (!isFavorite(s.id)) { favorites.add(s); n++ }
        for (s in arr("custom")) if (custom.none { it.id == s.id }) { custom.add(s); n++ }
        o.optJSONArray("cols")?.let { a -> for (i in 0 until a.length()) { val c = a.getJSONObject(i); val it2 = c.getJSONArray("items"); val items = List(it2.length()) { fromJson(it2.getJSONObject(it)) }
            if (collections.none { it.id == c.getString("id") }) { collections.add(Collection(c.getString("id"), c.getString("name"), items)); n += items.size } } }
        o.optJSONArray("pins")?.let { a -> for (i in 0 until a.length()) { val d = ListDef.fromJson(a.getJSONObject(i)); if (!isPinned(d)) pins.add(d) } }
        o.optJSONArray("followC")?.let { a -> for (i in 0 until a.length()) { val c = a.getString(i); if (c !in followed) followed.add(c) } }
        o.optJSONObject("notes")?.let { m -> m.keys().forEach { notes[it] = m.getString(it) } }
        o.optJSONObject("aliases")?.let { m -> m.keys().forEach { aliases[it] = m.getString(it) } }
        write("fav", favorites); write("custom", custom); writeCollections(); writeStrings("pins", pins.map { it.toJson().toString() }); writeStrings("followC", followed)
        writeMap("notes", notes); writeMap("aliases", aliases)
        return n
    }

    // ---- added for the library pages: import, health check, hidden ----
    /** the health check's moved addresses; which stations are silent is a mark of this session only (AppState.deadNow), as on the site */
    fun applyHealth(newUrls: Map<String, String>) {
        for ((id, u) in newUrls) { val i = favorites.indexOfFirst { it.id == id }; if (i >= 0) favorites[i] = favorites[i].copy(url = u) }
        write("fav", favorites)
    }
    fun clearHidden() { hidden.clear(); write("hidden", hidden) }
    /** a playlist file or link becomes a new collection, up to 2,000 items as on the site */
    fun importCollection(name: String, items: List<Station>): Collection {
        val c = Collection(colId(), name.trim().take(40).ifEmpty { "פלייליסט מיובא" }, items.distinctBy { it.id }.take(2000)); collections.add(c); writeCollections(); return c
    }
    /**
     * Merges a backup from the website (version 3) or the app: favourites with their name, note and pin, own stations,
     * collections (same name: items added), pinned lists and followed countries. Returns how many items came in.
     * Throws when the JSON is not a Live Globe backup.
     */
    fun mergeBackup(o: JSONObject): Int {
        if (o.optString("app") != "live-globe") throw IllegalArgumentException("not a Live Globe backup")
        var n = 0
        fun items(a: JSONArray?) = a?.let { x -> (0 until x.length()).mapNotNull { x.optJSONObject(it) } } ?: emptyList()
        for (j in items(o.optJSONArray("favs"))) { val s = ImportExport.fromWeb(j) ?: continue
            if (!isFavorite(s.id)) { favorites.add(s); n++ }
            (j.opt("alias") as? String)?.takeIf { it.isNotEmpty() }?.let { aliases[s.id] = it.take(60) }
            (j.opt("note") as? String)?.takeIf { it.isNotEmpty() }?.let { notes[s.id] = it }
            if (j.optBoolean("pin") && s.id !in pinnedFavs) pinnedFavs.add(s.id) }
        for (j in items(o.optJSONArray("custom"))) { val s = ImportExport.fromWeb(j) ?: continue; if (custom.none { it.id == s.id }) { custom.add(s); n++ } }
        for (c in items(o.optJSONArray("cols"))) {
            val name = c.optString("name"); if (name.isEmpty()) continue
            val got = items(c.optJSONArray("items")).mapNotNull { ImportExport.fromWeb(it) }
            val i = collections.indexOfFirst { it.name == name }
            if (i >= 0) { val mine = collections[i]; val add = got.filter { g -> mine.items.none { it.id == g.id } }; collections[i] = Collection(mine.id, mine.name, mine.items + add); n += add.size }
            else { collections.add(Collection(colId(), name.take(40), got.distinctBy { it.id })); n += got.size }
        }
        for (p in items(o.optJSONArray("pins"))) { val d = runCatching { ListDef.fromJson(p) }.getOrNull() ?: continue; if (d.k.isNotEmpty() && !isPinned(d) && pins.size < 30) pins.add(d) }
        o.optJSONArray("followC")?.let { a -> for (i in 0 until a.length()) { val c = a.optString(i); if (c.length == 2 && c !in followed) followed.add(c) } }
        // the app's own first backups kept names and notes in maps
        o.optJSONObject("notes")?.let { m -> m.keys().forEach { notes[it] = m.getString(it) } }
        o.optJSONObject("aliases")?.let { m -> m.keys().forEach { aliases[it] = m.getString(it) } }
        write("fav", favorites); write("custom", custom); writeCollections(); writeStrings("pins", pins.map { it.toJson().toString() }); writeStrings("followC", followed)
        writeStrings("pinnedFavs", pinnedFavs); writeMap("notes", notes); writeMap("aliases", aliases)
        return n
    }

    private fun readStrings(k: String): List<String> = try { JSONArray(prefs.getString(k, "[]")).let { a -> List(a.length()) { a.getString(it) } } } catch (e: Exception) { emptyList() }
    private fun writeStrings(k: String, l: List<String>) { prefs.edit().putString(k, JSONArray(l).toString()).apply() }
    private fun readMap(k: String): Map<String, String> = try { JSONObject(prefs.getString(k, "{}")).let { o -> o.keys().asSequence().associateWith { o.get(it).toString() } } } catch (e: Exception) { emptyMap() }
    private fun writeMap(k: String, m: Map<String, Any>) { prefs.edit().putString(k, JSONObject(m as Map<*, *>).toString()).apply() }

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
            // what the details page shows (W320): website, region, language, place and the directory's numbers
            if (s.home.isNotEmpty()) put("home", s.home); if (s.region.isNotEmpty()) put("region", s.region); if (s.language.isNotEmpty()) put("lang", s.language)
            if (s.lat != null && s.lng != null) { put("lat", s.lat); put("lng", s.lng) }
            if (s.votes > 0) put("votes", s.votes); if (s.clicks > 0) put("clicks", s.clicks); if (s.trend != 0) put("trend", s.trend)
        }
        fun fromJson(o: JSONObject): Station {
            fun arr(k: String) = o.optJSONArray(k)?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
            return Station(o.getString("id"), o.getString("name"), o.getString("url"), arr("alts"), o.optString("logo"),
                o.optString("cc"), arr("tags"), o.optString("codec"), o.optInt("bitrate"),
                if (o.has("lat")) o.optDouble("lat") else null, if (o.has("lng")) o.optDouble("lng") else null, o.optInt("clicks"), o.optInt("votes"),
                o.optString("canon").ifEmpty { null }, o.optInt("order", Int.MAX_VALUE),
                kind = o.optString("kind", "radio"), quality = o.optString("quality"), ch = o.optString("ch"), group = o.optString("group"), geoBlocked = o.optBoolean("geo"),
                home = o.optString("home"), language = o.optString("lang"), region = o.optString("region"), trend = o.optInt("trend"))
        }
    }
}
