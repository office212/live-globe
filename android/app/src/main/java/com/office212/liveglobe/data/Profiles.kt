package com.office212.liveglobe.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/**
 * "מי מאזין?" (modes.js profiles): the main profile ("") and extra profiles, each with its own library, settings and statistics.
 * Library, Settings and Stats take the profile id and keep their data in their own preference files ("library-<id>" etc.).
 * Kept in the app-wide "profiles" file, never inside a profile.
 */
class Profiles(private val ctx: Context) {
    class Profile(val id: String, val name: String, val color: Long, val kid: Boolean)

    private val p = ctx.getSharedPreferences("profiles", Context.MODE_PRIVATE)
    val list = mutableStateListOf<Profile>().apply { addAll(read()) }
    /** the profile in use: "" is the main one */
    var current by mutableStateOf(p.getString("current", "") ?: "")
        private set
    var askAtOpen by mutableStateOf(p.getBoolean("ask", false))
        private set

    fun setAsk(on: Boolean) { askAtOpen = on; p.edit().putBoolean("ask", on).apply() }

    fun byId(id: String) = list.firstOrNull { it.id == id }

    /** a new profile, name up to 20 characters; the colours rotate as on the site; a kid profile starts in kids mode */
    fun create(name: String, kid: Boolean): Profile {
        val pr = Profile("p" + System.currentTimeMillis().toString(36), name.trim().take(20), COLORS[list.size % COLORS.size], kid)
        list.add(pr); write()
        if (kid) Settings(ctx, pr.id).kids = true
        return pr
    }
    fun rename(id: String, name: String) = replace(id) { Profile(it.id, name.trim().take(20), it.color, it.kid) }
    fun nextColor(id: String) = replace(id) { Profile(it.id, it.name, COLORS[(COLORS.indexOf(it.color) + 1).mod(COLORS.size)], it.kid) }
    /** deletes the profile and everything kept in it; the main profile takes over */
    fun delete(id: String) {
        if (id.isEmpty()) return
        list.removeAll { it.id == id }; write()
        for (f in listOf("library", "settings", "stats", "game", "lg", "volFor")) {
            ctx.getSharedPreferences("$f-$id", Context.MODE_PRIVATE).edit().clear().commit()
            runCatching { ctx.deleteSharedPreferences("$f-$id") }
        }
        if (current == id) switchTo("")
    }
    /** chooses the profile; the activity has to be rebuilt to load its data (the site reloads the page) */
    fun switchTo(id: String) { current = id; p.edit().putString("current", id).commit(); askedThisRun = true }

    /** the site asks once per browser session; here once per app process */
    fun shouldAsk(): Boolean = askAtOpen && list.isNotEmpty() && !askedThisRun

    private fun replace(id: String, f: (Profile) -> Profile) { val i = list.indexOfFirst { it.id == id }; if (i >= 0) { list[i] = f(list[i]); write() } }
    private fun read(): List<Profile> = try {
        val a = JSONArray(p.getString("list", "[]"))
        List(a.length()) { i -> a.getJSONObject(i).let { Profile(it.getString("id"), it.getString("name"), it.optLong("color", COLORS[0]), it.optBoolean("kid")) } }
    } catch (e: Exception) { emptyList() }
    private fun write() { p.edit().putString("list", JSONArray(list.map { JSONObject().put("id", it.id).put("name", it.name).put("color", it.color).put("kid", it.kid) }).toString()).apply() }

    companion object {
        /** modes.js COLORS */
        val COLORS = listOf(0xFFFFB547, 0xFFFF6B6B, 0xFF3DDBD9, 0xFFB9A2FF, 0xFF86E08A, 0xFFFF8AC4, 0xFF6FA8FF)
        @Volatile var askedThisRun = false
        /** the profile to build the app's state with */
        /** a preference file of the profile in use: "settings" for the main one, "settings-<id>" for the others */
        fun file(ctx: Context, name: String): String = current(ctx).let { if (it.isEmpty()) name else "$name-$it" }
        fun current(ctx: Context): String = ctx.getSharedPreferences("profiles", Context.MODE_PRIVATE).getString("current", "") ?: ""
    }
}
