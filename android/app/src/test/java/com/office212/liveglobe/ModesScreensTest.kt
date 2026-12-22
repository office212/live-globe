package com.office212.liveglobe

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.office212.liveglobe.data.Alarms
import com.office212.liveglobe.data.Profiles
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.ui.*
import kotlinx.coroutines.MainScope
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Calendar

/** Statistics, passport, games, car mode, night clock, alarms and profiles, in Hebrew and English (PNG files in app/build/screens). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class ModesScreensTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun setup(he: Boolean): Triple<AppState, Radio, Actions> {
        VideoPreview.stillFrames = true
        val state = AppState(ctx, MainScope(), Geo.load(ctx.assets))
        state.homeOverride = "IL"; state.hebrew = he
        state.focus = state.home
        state.stations["IL"] = state.radio.build(state.catalog, "IL", JSONArray(javaClass.classLoader!!.getResource("il.json").readText()))
        state.tvStations["IL"] = state.tv.parse(state.catalog, javaClass.classLoader!!.getResource("il.m3u").readText())
        val radio = Radio(ctx)
        val act = Actions({ state.select(it) }, { state.select(null) }, { radio.preview(it, Radio.Status.LIVE) }, {}, {}, {}, {}, tv = TvUi(false, false, {}, {}, {}, {}))
        return Triple(state, radio, act)
    }

    private fun il(s: AppState) = s.stations["IL"]!!
    private fun kan11(s: AppState) = s.tvStations["IL"]!!.first { it.canon == "kan-11" }

    /** a listener of a few weeks: Israeli radio, some TV, a handful of countries */
    private fun sampleStats(s: AppState) {
        val st = s.stats
        val list = il(s).take(5)
        val secs = listOf(41_000L, 22_000L, 9_000L, 4_200L, 1_500L)
        list.forEachIndexed { i, x -> st.items[x.id] = secs[i]; st.names[x.id] = x.name }
        st.items[kan11(s).id] = 5_400; st.names[kan11(s).id] = kan11(s).name
        mapOf("IL" to 80_000L, "GB" to 6_000L, "FR" to 3_100L, "US" to 2_400L, "JP" to 900L, "BR" to 300L, "DE" to 120L).forEach { (k, v) -> st.countries[k] = v; st.passport[k] = 1L }
        mapOf("r:news" to 30_000L, "r:pop" to 21_000L, "r:jazz" to 8_000L, "tv:news" to 5_400L, "r:classical" to 3_000L, "r:rock" to 1_200L).forEach { (k, v) -> st.genres[k] = v }
        val h = listOf(0, 0, 0, 0, 0, 120, 900, 3600, 5400, 4000, 2000, 1500, 1800, 2400, 1200, 900, 1500, 3000, 4800, 6000, 7200, 5400, 3000, 600)
        h.forEachIndexed { i, v -> st.hours[i] = v.toLong() }
        val c = Calendar.getInstance()
        repeat(9) { i -> st.days["%04d-%02d-%02d".format(c.get(1), c.get(2) + 1, c.get(5))] = listOf(3600L, 5400, 1200, 7200, 600, 2400, 4800, 900, 3000)[i]; c.add(Calendar.DAY_OF_YEAR, -1) }
        listOf("first", "h1", "h10", "c5", "tv1").forEach { st.badges[it] = 1L }
    }

    private fun shot(name: String, he: Boolean, light: Boolean = false, prep: (AppState, Radio) -> Unit) {
        val (state, radio, act) = setup(he)
        val before = LG.palette
        if (light) { LG.palette = Palettes.light; LG.accentColor = androidx.compose.ui.graphics.Color(0xFFA85800); LG.accentInkColor = androidx.compose.ui.graphics.Color.White }
        try {
            prep(state, radio)
            compose.setContent {
                CompositionLocalProvider(LocalHebrew provides he, LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme(primary = LG.Accent, background = LG.Night, surface = LG.Surface)) {
                        MainScreen(state, radio, null, "", act)
                    }
                }
            }
            compose.mainClock.advanceTimeBy(1500)
            compose.onRoot().captureRoboImage("build/screens/${if (he) "he" else "en"}-$name.png")
        } finally { LG.palette = before; LG.accentColor = androidx.compose.ui.graphics.Color(0xFFFFB547); LG.accentInkColor = androidx.compose.ui.graphics.Color(0xFF241500) }
    }

    private fun stats(he: Boolean, light: Boolean = false) = shot(if (light) "m1-stats-light" else "m1-stats", he, light) { s, _ -> sampleStats(s); s.open(Page.Stats) }
    @Test fun heStats() = stats(true)
    @Test fun enStats() = stats(false)
    @Test fun heStatsLight() = stats(true, light = true)
    @Test fun heStatsEmpty() = shot("m1-stats-empty", true) { s, _ -> s.open(Page.Stats) }

    private fun passport(he: Boolean) = shot("m2-passport", he) { s, _ -> sampleStats(s); s.open(Page.Passport) }
    @Test fun hePassport() = passport(true)
    @Test fun enPassport() = passport(false)

    private fun game(he: Boolean, mode: String) = shot("m3-game-$mode", he) { s, r ->
        val st = il(s).first { it.canon == "kol-barama" }
        testRound = if (mode == "country") GameRound(st, listOf("GR", "IL", "BR", "JP"), "IL") else GameRound(st, listOf("ara", "heb", "rus", "eng"), "heb")
        s.gameMode = mode
        r.preview(st.copy(id = "g:" + st.id, name = if (he) "תחנה מסתורית" else "Mystery station", logo = "", cc = ""), Radio.Status.LIVE)
        s.open(Page.Game)
    }.also { testRound = null }
    @Test fun heGame() = game(true, "country")
    @Test fun enGame() = game(false, "country")
    @Test fun heGameLang() = game(true, "lang")
    @Test fun enGameLang() = game(false, "lang")

    private fun car(he: Boolean, light: Boolean = false) = shot(if (light) "m4-car-light" else "m4-car", he, light) { s, r ->
        il(s).take(8).reversed().forEach { s.library.toggleFavorite(it) }
        r.preview(il(s).first(), Radio.Status.LIVE); s.open(Page.Car)
    }
    @Test fun heCar() = car(true)
    @Test fun enCar() = car(false)
    @Test fun heCarLight() = car(true, light = true)
    @Test fun heCarEmpty() = shot("m4-car-empty", true) { s, _ -> s.open(Page.Car) }

    private fun clock(he: Boolean) = shot("m5-clock", he) { s, r ->
        clockNow = Calendar.getInstance().apply { set(2026, 11, 21, 23, 42) }.timeInMillis
        r.preview(il(s).first(), Radio.Status.LIVE); s.open(Page.NightClock)
    }.also { clockNow = null }
    @Test fun heClock() = clock(true)
    @Test fun enClock() = clock(false)

    private fun alarms(he: Boolean, editor: String? = null, light: Boolean = false) = shot("m6-alarms${editor?.let { "-$it" } ?: ""}${if (light) "-light" else ""}", he, light) { s, r ->
        val a = Alarms(ctx)
        a.list.toList().forEach { a.delete(it) }
        a.add("07:00", il(s).first(), "", true)
        a.add("13:00", il(s)[1], if (he) "החדשות בכאן ב" else "The news on Kan Bet", false)
        val off = a.add("06:15", il(s)[2], "", true); a.toggle(off)
        r.preview(il(s).first(), Radio.Status.LIVE)
        alarmEditorOpen = editor
        s.open(Page.Alarms)
    }.also { alarmEditorOpen = null }
    @Test fun heAlarms() = alarms(true)
    @Test fun enAlarms() = alarms(false)
    @Test fun heAlarmsLight() = alarms(true, light = true)
    @Test fun heAlarmNew() = alarms(true, "alarm")
    @Test fun heReminderNew() = alarms(true, "reminder")
    @Test fun enReminderNew() = alarms(false, "reminder")

    private fun profiles(he: Boolean) = shot("m7-profiles", he) { s, _ ->
        val p = Profiles(ctx)
        p.create(if (he) "נועה" else "Noa", true); val dad = p.create(if (he) "אבא" else "Dad", false); p.create(if (he) "סלון" else "Living room", false)
        p.switchTo(dad.id)
        s.open(Page.Profiles)
    }
    @Test fun heProfiles() = profiles(true)
    @Test fun enProfiles() = profiles(false)

    @Test fun summaryImage() {
        val (state, _, _) = setup(true)
        sampleStats(state)
        val b = summaryBitmap(ctx, state, true)
        assertEquals(1080, b.width); assertEquals(1080, b.height)
        java.io.File("build/screens").mkdirs()
        java.io.FileOutputStream("build/screens/he-m8-summary.png").use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        java.io.FileOutputStream("build/screens/en-m8-summary.png").use { summaryBitmap(ctx, state, false).compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun alarmTimes() {
        val a = Alarms.Alarm(1, "07:00", null, "", true, true)
        val now = Calendar.getInstance().apply { set(2026, 11, 21, 8, 0, 0) }.timeInMillis
        val next = Calendar.getInstance().apply { timeInMillis = Alarms.nextTime(a, now) }
        assertEquals(22, next.get(Calendar.DAY_OF_MONTH)); assertEquals(7, next.get(Calendar.HOUR_OF_DAY))
        val early = Calendar.getInstance().apply { set(2026, 11, 21, 6, 59, 0) }.timeInMillis
        assertEquals(21, Calendar.getInstance().apply { timeInMillis = Alarms.nextTime(a, early) }.get(Calendar.DAY_OF_MONTH))
        // stored and read back with its station
        val (state, _, _) = setup(true)
        val store = Alarms(ctx); val st: Station = il(state).first()
        store.add("06:30", st, "", true)
        assertTrue(Alarms.load(ctx).any { it.time == "06:30" && it.station?.id == st.id })
    }

    @Test fun profileData() {
        val p = Profiles(ctx)
        val kid = p.create("abcdefghijklmnopqrstuvwxyz", true)
        assertEquals(20, kid.name.length)
        assertTrue(com.office212.liveglobe.data.Settings(ctx, kid.id).kids)
        p.switchTo(kid.id); assertEquals(kid.id, Profiles.current(ctx))
        p.delete(kid.id); assertEquals("", Profiles.current(ctx))
    }
}
