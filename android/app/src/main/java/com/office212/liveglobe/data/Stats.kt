package com.office212.liveglobe.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.util.Calendar

/**
 * Listening statistics, the passport and achievements, as the site keeps them (lg.stats, lg.badges):
 * every 15 seconds of playback adds time to the item, its country, its genre or category, the hour and the day.
 */
class Stats(ctx: Context, profile: String = "") {
    private val p = ctx.getSharedPreferences(if (profile.isEmpty()) "stats" else "stats-$profile", Context.MODE_PRIVATE)
    val items = mutableStateMapOf<String, Long>()          // seconds per item id
    val names = HashMap<String, String>()
    val countries = mutableStateMapOf<String, Long>()
    val genres = mutableStateMapOf<String, Long>()
    val hours = mutableStateListOf<Long>().apply { repeat(24) { add(0L) } }
    val days = mutableStateMapOf<String, Long>()          // yyyy-MM-dd -> seconds
    val passport = mutableStateMapOf<String, Long>()      // country -> first stamp time (after 30 s)
    val badges = mutableStateMapOf<String, Long>()
    var version by mutableIntStateOf(0)
    var onBadge: (String) -> Unit = {}

    private var allSec by androidx.compose.runtime.mutableLongStateOf(0L)
    private var tvSec by androidx.compose.runtime.mutableLongStateOf(0L)

    init { load() }

    /** kept apart from the items, so dropping the least played ones (below) never lowers the total; TV by kind, as the site counts it */
    val total get() = maxOf(allSec, items.values.sum())
    val tv get() = maxOf(tvSec, items.filterKeys { it.startsWith("t:") }.values.sum())

    fun totalLabel(he: Boolean): String {
        val m = total / 60
        return if (m < 60) (if (he) "$m דקות" else "$m min") else (if (he) "%.1f שעות".format(m / 60.0) else "%.1f h".format(m / 60.0))
    }

    fun add(s: Station, seconds: Long) {
        allSec = total + seconds; if (s.isTv) tvSec = tv + seconds
        items[s.id] = (items[s.id] ?: 0) + seconds; names[s.id] = s.name
        // library.js trim(): past 400 items the least played go, down to 300
        if (items.size > 400) for (id in items.entries.sortedBy { it.value }.take(items.size - 300).map { it.key }) { items.remove(id); names.remove(id) }
        if (s.cc.isNotEmpty()) {
            countries[s.cc] = (countries[s.cc] ?: 0) + seconds
            if ((countries[s.cc] ?: 0) >= 30 && !passport.containsKey(s.cc)) passport[s.cc] = System.currentTimeMillis()
        }
        // the first genre the site knows by name, not whatever tag comes first
        (if (s.isTv) s.group else s.tags.firstOrNull { Browse.tags.containsKey(it) })?.takeIf { it.isNotEmpty() }?.let { g -> val k = (if (s.isTv) "tv:" else "r:") + g; genres[k] = (genres[k] ?: 0) + seconds }
        val c = Calendar.getInstance(); hours[c.get(Calendar.HOUR_OF_DAY)] += seconds
        val d = day(c); days[d] = (days[d] ?: 0) + seconds
        while (days.size > 120) days.remove(days.keys.minOrNull())
        checkBadges(); version++; save()
    }

    private fun day(c: Calendar) = "%04d-%02d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))

    /** consecutive days, back from today, with at least a minute of listening */
    val streak: Int get() {
        val c = Calendar.getInstance(); var n = 0
        while ((days[day(c)] ?: 0) >= 60) { n++; c.add(Calendar.DAY_OF_YEAR, -1) }
        return n
    }
    fun lastDays(n: Int): List<Pair<Calendar, Long>> = (n - 1 downTo 0).map { i -> val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -i) }; c to (days[day(c)] ?: 0) }

    /** the site's 14 achievements (js/library.js BADGES), same names and conditions */
    class Badge(val id: String, val he: String, val en: String, val heDesc: String, val enDesc: String)
    val all = listOf(
        Badge("first", "האזנה ראשונה", "First listen", "ניגנתם שידור ראשון", "Played a first broadcast"),
        Badge("h1", "שעה באוויר", "An hour on air", "שעת האזנה מצטברת", "One hour of listening in total"),
        Badge("h10", "עשר שעות", "Ten hours", "10 שעות האזנה", "10 hours of listening"),
        Badge("h100", "מאה שעות", "A hundred hours", "100 שעות האזנה", "100 hours of listening"),
        Badge("c5", "תייר", "Tourist", "5 מדינות בדרכון", "5 countries in the passport"),
        Badge("c20", "גלובטרוטר", "Globetrotter", "20 מדינות בדרכון", "20 countries in the passport"),
        Badge("c50", "אזרח העולם", "World citizen", "50 מדינות בדרכון", "50 countries in the passport"),
        Badge("cont", "שש יבשות", "Six continents", "האזנה מכל יבשת", "Listening from every continent"),
        Badge("owl", "ינשוף לילה", "Night owl", "שעה של האזנה אחרי חצות", "An hour of listening after midnight"),
        Badge("bird", "ציפור מוקדמת", "Early bird", "שעה של האזנה לפני שמונה בבוקר", "An hour of listening before 8 a.m."),
        Badge("streak7", "שבוע רצוף", "A week running", "7 ימים ברצף", "7 days in a row"),
        Badge("fav10", "אספן", "Collector", "10 מועדפים", "10 favourites"),
        Badge("tv1", "מול המסך", "In front of the screen", "שעת צפייה בטלוויזיה", "An hour of TV"),
        Badge("genres", "טעם רחב", "Broad taste", "8 ז'אנרים שונים", "8 different genres"),
    )
    var continentOf: (String) -> String = { "" }
    var favoritesCount: () -> Int = { 0 }
    private fun checkBadges() {
        val t = total; val pc = passport.size
        val tvSeconds = tv
        val conts = passport.keys.map(continentOf).toSet()
        val earn = mapOf("first" to (t >= 30), "h1" to (t >= 3600), "h10" to (t >= 36000), "h100" to (t >= 360000), "c5" to (pc >= 5), "c20" to (pc >= 20),
            "c50" to (pc >= 50), "cont" to listOf("EU", "AS", "NA", "SA", "AF", "OC").all { it in conts },
            "owl" to (hours.subList(0, 5).sum() >= 3600), "bird" to (hours.subList(5, 8).sum() >= 3600), "streak7" to (streak >= 7),
            "fav10" to (favoritesCount() >= 10), "tv1" to (tvSeconds >= 3600), "genres" to (genres.size >= 8))
        for ((k, ok) in earn) if (ok && !badges.containsKey(k)) { badges[k] = System.currentTimeMillis(); onBadge(k) }
    }

    fun reset() { allSec = 0; tvSec = 0; items.clear(); names.clear(); countries.clear(); genres.clear(); for (i in 0 until 24) hours[i] = 0; days.clear(); passport.clear(); badges.clear(); version++; save() }

    private fun save() {
        val o = JSONObject().put("total", total).put("tv", tv).put("items", JSONObject(items as Map<*, *>)).put("names", JSONObject(names as Map<*, *>)).put("countries", JSONObject(countries as Map<*, *>))
            .put("genres", JSONObject(genres as Map<*, *>)).put("hours", org.json.JSONArray(hours.toList())).put("days", JSONObject(days as Map<*, *>))
            .put("passport", JSONObject(passport as Map<*, *>)).put("badges", JSONObject(badges as Map<*, *>))
        p.edit().putString("s", o.toString()).apply()
    }
    private fun load() {
        val o = try { JSONObject(p.getString("s", "{}")!!) } catch (e: Exception) { JSONObject() }
        fun m(k: String, into: MutableMap<String, Long>) = o.optJSONObject(k)?.let { x -> x.keys().forEach { into[it] = x.getLong(it) } }
        m("items", items); m("countries", countries); m("genres", genres); m("days", days); m("passport", passport); m("badges", badges)
        allSec = o.optLong("total"); tvSec = o.optLong("tv")
        o.optJSONObject("names")?.let { x -> x.keys().forEach { names[it] = x.getString(it) } }
        o.optJSONArray("hours")?.let { a -> for (i in 0 until minOf(24, a.length())) hours[i] = a.getLong(i) }
    }
}
