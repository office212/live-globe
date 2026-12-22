package com.office212.liveglobe

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.office212.liveglobe.data.ImportExport
import com.office212.liveglobe.data.Library
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.ui.*
import kotlinx.coroutines.MainScope
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The library pages (tabs, a collection, the add form, transfer) in Hebrew and English, and the library's formats round-tripping. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class LibraryScreensTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createComposeRule()

    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun setup(he: Boolean): Triple<AppState, Radio, Actions> {
        VideoPreview.stillFrames = true
        LG.palette = Palettes.night; LG.accentColor = androidx.compose.ui.graphics.Color(0xFFFFB547); LG.accentInkColor = androidx.compose.ui.graphics.Color(0xFF241500)
        val state = AppState(ctx, MainScope(), Geo.load(ctx.assets))
        state.homeOverride = "IL"; state.hebrew = he; state.focus = state.home
        state.stations["IL"] = state.radio.build(state.catalog, "IL", JSONArray(javaClass.classLoader!!.getResource("il.json").readText()))
        state.tvStations["IL"] = state.tv.parse(state.catalog, javaClass.classLoader!!.getResource("il.m3u").readText())
        val radio = Radio(ctx)
        val act = Actions({ state.select(it) }, { state.select(null) }, { radio.preview(it, Radio.Status.LIVE) }, {}, {}, {}, {}, tv = TvUi(false, false, {}, {}, {}, {}))
        return Triple(state, radio, act)
    }

    /** a library with a bit of everything, as someone who has used the app for a week */
    private fun fill(s: AppState) {
        val lib = s.library
        val radios = s.stations["IL"]!!; val tv = s.tvStations["IL"]!!
        val kan11 = tv.first { it.canon == "kan-11" }
        val pick = listOf(radios.first { it.canon == "kol-barama" }, kan11) + radios.filter { it.canon != null && it.canon != "kol-barama" }.take(4)
        pick.reversed().forEach { if (!lib.isFavorite(it.id)) lib.toggleFavorite(it) }
        lib.togglePin(kan11); lib.setNote(pick[2], "חדשות בבוקר"); lib.setAlias(pick[3], "הרדיו של אבא")
        lib.newCollection("בוקר", pick.take(3)); lib.newCollection("נסיעות", radios.take(5)); lib.newCollection("ילדים", emptyList())
        val now = System.currentTimeMillis()
        (radios.take(3) + tv.take(2)).forEachIndexed { i, st -> lib.played(st); lib.times[st.id] = now - i * 5 * 3600_000L }
        lib.saveCustom(Station("c:https://example.com/live.m3u8", "הערוץ של השכונה", "https://example.com/live.m3u8", emptyList(), "", "IL", emptyList(), "", 0, null, null, 0, 0, null, Int.MAX_VALUE, kind = "tv"))
        lib.saveCustom(Station("c:https://example.com/radio.mp3", "רדיו הבית", "https://example.com/radio.mp3", emptyList(), "", "", emptyList(), "", 0, null, null, 0, 0, null, Int.MAX_VALUE))
        lib.hide(radios[8]); lib.hide(tv[5])
    }

    private fun shot(name: String, he: Boolean, page: (AppState) -> Page, prep: (AppState, Radio) -> Unit = { s, _ -> fill(s) }, click: String? = null) {
        val (state, radio, act) = setup(he)
        state.open(page(state))
        prep(state, radio)
        compose.setContent {
            CompositionLocalProvider(LocalHebrew provides he, LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme(primary = LG.Accent, background = LG.Night, surface = LG.Surface)) {
                    MainScreen(state, radio, null, "", act)
                }
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        if (click != null) { compose.onNodeWithContentDescription(click).performClick(); compose.mainClock.advanceTimeBy(800) }
        compose.onRoot().captureRoboImage("build/screens/lib-${if (he) "he" else "en"}-$name.png")
    }

    @Test fun heFavs() = shot("1-favourites", true, { Page.Library(0) }, { s, r -> fill(s); r.preview(s.library.favorites[1], Radio.Status.LIVE) })
    @Test fun enFavs() = shot("1-favourites", false, { Page.Library(0) })
    @Test fun heCols() = shot("2-collections", true, { Page.Library(1) })
    @Test fun enCols() = shot("2-collections", false, { Page.Library(1) })
    @Test fun heHistory() = shot("3-history", true, { Page.Library(2) })
    @Test fun enHistory() = shot("3-history", false, { Page.Library(2) })
    @Test fun heMine() = shot("4-mine", true, { Page.Library(3) })
    @Test fun enMine() = shot("4-mine", false, { Page.Library(3) })
    @Test fun heHidden() = shot("5-hidden", true, { Page.Library(4) })
    @Test fun enHidden() = shot("5-hidden", false, { Page.Library(4) })
    @Test fun heEmpty() = shot("6-empty", true, { Page.Library(0) }, { _, _ -> })
    @Test fun heCollection() = shot("7-collection", true, { s -> fill(s); Page.Collection(s.library.collections.first().id) }, { _, _ -> })
    @Test fun enCollection() = shot("7-collection", false, { s -> fill(s); Page.Collection(s.library.collections.first().id) }, { _, _ -> })
    @Test fun heAdd() = shot("8-add", true, { Page.AddStation() })
    @Test fun enAdd() = shot("8-add", false, { Page.AddStation() })
    @Test fun heEdit() = shot("9-edit", true, { s -> fill(s); Page.AddStation(s.library.custom.first()) }, { _, _ -> })
    @Test fun heTransfer() = shot("10-transfer", true, { Page.Transfer })
    @Test fun enTransfer() = shot("10-transfer-small", false, { Page.Transfer }, { s, _ ->
        val r = s.stations["IL"]!!.filter { it.canon != null }; r.take(3).forEach { s.library.toggleFavorite(it) }; s.library.newCollection("Morning", r.take(2)) })
    @Test fun heMenu() = shot("11-menu", true, { Page.Library(0) }, click = "עוד פעולות")
    @Test fun enMenu() = shot("11-menu", false, { Page.Library(0) }, click = "More actions")
    @Test fun heLight() = shot("12-light", true, { Page.Library(0) }, { s, _ -> fill(s); LG.palette = Palettes.light; LG.accentColor = androidx.compose.ui.graphics.Color(0xFFA85800); LG.accentInkColor = androidx.compose.ui.graphics.Color.White })
    @Test fun heImportAsk() = shot("13-import-ask", true, { Page.Library(0) }, { s, _ ->
        val other = Library(ctx, "other"); other.toggleFavorite(s.stations["IL"]!![0]); other.newCollection("ערב", s.stations["IL"]!!.take(4))
        handleImportLink(s, ImportExport.link(ImportExport.backup(other)))
    })

    // ---------------- formats ----------------

    @Test fun exportImportRoundTrip() {
        val (s, _, _) = setup(true)
        fill(s)
        val text = ImportExport.export("json", emptyList()) { fullBackup(s) }
        val fresh = Library(ctx, "roundtrip")
        val r = ImportExport.importText(fresh, text, "live-globe.json")
        assertTrue(r is ImportExport.Result.Backup)
        assertEquals(s.library.favorites.map { it.id }, fresh.favorites.map { it.id })
        assertEquals(s.library.custom.map { it.id }.toSet(), fresh.custom.map { it.id }.toSet())
        assertEquals(s.library.collections.map { it.name to it.items.map { i -> i.id } }, fresh.collections.map { it.name to it.items.map { i -> i.id } })
        assertEquals(s.library.notes.toMap(), fresh.notes.toMap()); assertEquals(s.library.aliases.toMap(), fresh.aliases.toMap())
        assertEquals(s.library.pinnedFavs.toSet(), fresh.pinnedFavs.toSet())
        // a second import adds nothing
        assertEquals(ImportExport.Result.Backup(0), ImportExport.importText(fresh, text, null))
        // M3U out and back in as a collection
        val m3u = ImportExport.export("m3u", s.library.favorites.toList()) { JSONObject() }
        val pl = ImportExport.importText(fresh, m3u, "favorites.m3u")
        assertEquals(ImportExport.Result.Playlist("favorites", s.library.favorites.count { it.url.startsWith("https") }), pl)
        assertEquals(s.library.favorites.filter { it.url.startsWith("https") }.map { it.url }, fresh.collections.last().items.map { it.url })
    }

    @Test fun websiteLinkRoundTrip() {
        // exactly what js/library.js pack() makes: gzip, base64 with - and _, no padding, a "z" in front
        val site = JSONObject("""{"app":"live-globe","version":3,"favs":[{"id":"r:9617a958-0601-11e8-ae97-52543be04c81","kind":"radio","uuid":"9617a958-0601-11e8-ae97-52543be04c81","name":"גלגלצ","url":"https://glzwizzlv.bynetcdn.com/glglz_mp3","logo":"","cc":"IL","tags":["pop"],"group":"","hls":false,"alias":"גלגלצ שלי","note":"בבוקר","pin":true},{"id":"t:https://kan11.media.kan.org.il/hls/live/2024514/2024514/master.m3u8","kind":"tv","ch":"Kan11.il","name":"כאן 11","url":"https://kan11.media.kan.org.il/hls/live/2024514/2024514/master.m3u8","logo":"","cc":"IL","group":"general","hls":true},{"id":"bad","kind":"radio","name":"x","url":"ftp://nope"}],"custom":[],"cols":[{"id":"colabc","name":"בוקר","items":[{"id":"r:1","kind":"radio","name":"אחת","url":"https://a.example/1"},{"id":"r:2","kind":"radio","name":"שתיים","url":"https://a.example/2"}]}],"hidden":[],"pins":[{"k":"tag","v":"jazz","title":""}],"followC":["IL","FR"],"settings":{"theme":"light","accent":"teal"}}""")
        val bo = java.io.ByteArrayOutputStream(); java.util.zip.GZIPOutputStream(bo).use { it.write(site.toString().toByteArray()) }
        val packed = "z" + java.util.Base64.getEncoder().encodeToString(bo.toByteArray()).replace('+', '-').replace('/', '_').trimEnd('=')
        val url = "https://office212.github.io/live-globe/#import=$packed"
        assertEquals(packed, ImportExport.importPart(url))
        val d = ImportExport.unpack(ImportExport.importPart(url)!!)
        assertEquals(3 + 2, ImportExport.count(d))
        val lib = Library(ctx, "fromsite")
        assertEquals(4, lib.mergeBackup(d))  // two good favourites + two collection items; the ftp one is dropped
        // the site names a channel by its address, the app by its iptv-org id: once here it is the app's own channel, star and all
        assertEquals(listOf("r:9617a958-0601-11e8-ae97-52543be04c81", "t:Kan11.il"), lib.favorites.map { it.id })
        assertEquals("גלגלצ שלי", lib.aliases["r:9617a958-0601-11e8-ae97-52543be04c81"]); assertEquals("בבוקר", lib.notes["r:9617a958-0601-11e8-ae97-52543be04c81"])
        assertTrue("r:9617a958-0601-11e8-ae97-52543be04c81" in lib.pinnedFavs)
        assertTrue(lib.favorites[1].isTv)
        assertEquals(listOf("r:1", "r:2"), lib.collections.single().items.map { it.id })
        assertTrue(lib.followed.containsAll(listOf("IL", "FR"))); assertTrue(lib.pins.any { it.k == "tag" && it.v == "jazz" })

        // and back: the app's link, opened the website's way (base64url → gunzip → JSON), keeps every item and the site's field names
        val back = ImportExport.link(ImportExport.backup(lib))
        assertTrue(back.startsWith("https://office212.github.io/live-globe/#import=z"))
        val b64 = back.substringAfter("#import=").substring(1).replace('-', '+').replace('_', '/')
        val raw = java.util.zip.GZIPInputStream(java.util.Base64.getDecoder().decode(b64 + "=".repeat((4 - b64.length % 4) % 4)).inputStream()).readBytes()
        val o = JSONObject(String(raw))
        assertEquals("live-globe", o.getString("app")); assertEquals(3, o.getInt("version"))
        val favs = o.getJSONArray("favs")
        assertEquals(2, favs.length())
        assertEquals("9617a958-0601-11e8-ae97-52543be04c81", favs.getJSONObject(0).getString("uuid"))
        assertEquals("גלגלצ שלי", favs.getJSONObject(0).getString("alias")); assertTrue(favs.getJSONObject(0).getBoolean("pin"))
        assertEquals("and gets the site's form on the way back", "t:https://kan11.media.kan.org.il/hls/live/2024514/2024514/master.m3u8", favs.getJSONObject(1).getString("id"))
        assertEquals("tv", favs.getJSONObject(1).getString("kind")); assertTrue(favs.getJSONObject(1).getBoolean("hls"))
        assertEquals(2, o.getJSONArray("cols").getJSONObject(0).getJSONArray("items").length())
        // and into a third phone
        val third = Library(ctx, "third")
        assertEquals(4, third.mergeBackup(ImportExport.unpack(ImportExport.importPart(back)!!)))
        assertEquals(lib.favorites.map { it.id }, third.favorites.map { it.id })
    }
}
