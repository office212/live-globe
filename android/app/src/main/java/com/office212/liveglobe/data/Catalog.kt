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

/**
 * The shared curated layer: data/catalog.json in the repository, the same file the website reads.
 * Countries with their coordinates and Hebrew names, the dictionary of known stations and channels,
 * fixed stream addresses and ordering. The app ships with a copy, keeps the last downloaded copy,
 * and refreshes it in the background, so it opens instantly and still works on a slow network.
 */
data class Country(
    val num: String, val a2: String, val he: String, val en: String,
    val continent: String, val lat: Double, val lng: Double, val tz: String,
) {
    fun name(hebrew: Boolean) = if (hebrew) he else en
}

data class Alias(
    val id: String, val kind: String, val he: String, val aka: List<String>,
    val url: Regex?, val name: Regex?, val ch: String?, val cc: String,
    val stream: String?, val order: Int,
)

class Catalog(
    val version: Int, val updated: String, val source: Source,
    val countries: List<Country>, val aliases: List<Alias>,
    /** the dictionary's Hebrew-to-Latin search rewrites ("בי בי סי" → BBC) */
    val queries: List<Alias> = emptyList(),
    /** tells whether a downloaded copy differs from the one in use */
    val fingerprint: Int = 0,
) {
    enum class Source { BUNDLED, CACHED, NETWORK }
    val byA2: Map<String, Country> = countries.associateBy { it.a2 }
    val byNum: Map<String, Country> = countries.associateBy { it.num }
    val radioAliases = aliases.filter { it.kind == "radio" }

    companion object {
        fun parse(text: String, source: Source): Catalog {
            val o = JSONObject(text)
            val cs = o.getJSONObject("countries")
            val countries = ArrayList<Country>(cs.length())
            for (num in cs.keys()) {
                val a = cs.getJSONArray(num)
                countries += Country(num, a.getString(0), a.getString(1), a.getString(3), a.getString(2),
                    a.getDouble(4), a.getDouble(5), a.optString(6))
            }
            val al = o.getJSONArray("aliases")
            val aliases = ArrayList<Alias>(); val queries = ArrayList<Alias>()
            var order = 0
            for (i in 0 until al.length()) {
                val a = al.getJSONObject(i)
                if (!a.has("id")) {
                    if (a.has("q")) queries += Alias(a.getString("q"), "q", a.getString("he"), a.optJSONArray("aka").strings(), null, null, null, "", null, queries.size)
                    continue
                }
                aliases += Alias(
                    id = a.getString("id"), kind = a.getString("kind"), he = a.getString("he"),
                    aka = a.optJSONArray("aka").strings(),
                    url = a.optString("url").rx(), name = a.optString("name").rx(),
                    ch = a.optString("ch").ifEmpty { null }, cc = a.optString("cc").ifEmpty { "IL" },
                    stream = a.optString("stream").ifEmpty { null }, order = order++,
                )
            }
            require(countries.size > 100) { "catalog has too few countries" }
            return Catalog(o.optInt("version", 1), o.optString("updated"), source, countries, aliases, queries, text.hashCode())
        }

        private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else List(length()) { getString(it) }
        private fun String.rx(): Regex? = if (isEmpty()) null else try {
            Regex(this, setOf(RegexOption.IGNORE_CASE))
        } catch (e: Exception) { null }
    }
}

object CatalogRepo {
    /** GitHub Pages serves the website and this file from the main branch. */
    const val REMOTE = "https://office212.github.io/live-globe/data/catalog.json"
    private const val TAG = "LiveGlobe"

    private fun cacheFile(ctx: Context) = File(ctx.filesDir, "catalog.json")

    /** Instant: the last downloaded copy if there is one, otherwise the copy built into the APK. */
    fun loadLocal(ctx: Context): Catalog {
        val f = cacheFile(ctx)
        if (f.exists()) try {
            val cached = Catalog.parse(f.readText(), Catalog.Source.CACHED)
            val bundled = bundled(ctx)
            // a newer APK can carry a newer list than an old saved copy
            return if (bundled != null && bundled.updated > cached.updated) bundled else cached
        } catch (e: Exception) { Log.w(TAG, "cached catalog unreadable", e) }
        return bundled(ctx) ?: error("catalog missing from the APK")
    }

    private fun bundled(ctx: Context): Catalog? = try {
        Catalog.parse(ctx.assets.open("catalog.json").bufferedReader().use { it.readText() }, Catalog.Source.BUNDLED)
    } catch (e: Exception) { Log.e(TAG, "bundled catalog unreadable", e); null }

    /** Background refresh. Returns the new catalog when the server copy is valid, null otherwise. */
    suspend fun refresh(ctx: Context, url: String = REMOTE): Catalog? = withContext(Dispatchers.IO) {
        try {
            val c = (URL("$url?t=${System.currentTimeMillis() / 60000}").openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000; readTimeout = 15000
                setRequestProperty("Cache-Control", "no-cache")
            }
            val text = c.inputStream.bufferedReader().use { it.readText() }
            val cat = Catalog.parse(text, Catalog.Source.NETWORK)
            val tmp = File(ctx.filesDir, "catalog.json.tmp")
            tmp.writeText(text); tmp.renameTo(cacheFile(ctx))
            Log.i(TAG, "catalog refreshed: version ${cat.version}, updated ${cat.updated}, ${cat.aliases.size} aliases")
            cat
        } catch (e: Exception) {
            Log.w(TAG, "catalog refresh failed: ${e.message}")
            null
        }
    }
}
