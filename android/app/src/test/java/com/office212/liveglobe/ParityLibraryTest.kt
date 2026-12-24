package com.office212.liveglobe

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.office212.liveglobe.data.*
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.ui.*
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Sections 7–14 of docs/web-inventory.md by behaviour: the control is tapped (or the website's own file is read) and the state is checked.
 * The site-* files were made by the website's own code (tools/interop.js make); what this test writes to build/interop is read back by it (check).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class ParityLibraryTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private fun res(n: String) = javaClass.classLoader!!.getResource(n).readText()
    private lateinit var state: AppState
    private lateinit var radio: Radio
    private lateinit var act: Actions
    private var scope = MainScope()
    /** nothing here may wait for, or change with, what the network answers: every request is refused at once */
    private val proxy = listOf("https.proxyHost" to "127.0.0.1", "https.proxyPort" to "1", "http.proxyHost" to "127.0.0.1", "http.proxyPort" to "1").associate { (k, v) -> k to (System.getProperty(k) to v) }
    private val played = ArrayList<Station>()
    private val ops = ArrayList<String>()

    @Before fun look() { compose.mainClock.autoAdvance = false; VideoPreview.stillFrames = true; testRound = null; onProfileSwitched = {}; proxy.forEach { (k, v) -> System.setProperty(k, v.second) } }
    @After fun lookBack() { applyLook(Settings(ctx, "untouched"), true, null); scope.cancel(); proxy.forEach { (k, v) -> v.first?.let { System.setProperty(k, it) } ?: System.clearProperty(k) } }

    private fun setup(he: Boolean = true) {
        state = AppState(ctx, scope, Geo.load(ctx.assets))
        state.homeOverride = "IL"; state.hebrew = he; state.focus = state.home
        state.stations["IL"] = state.radio.build(state.catalog, "IL", JSONArray(res("il.json")))
        state.tvStations["IL"] = state.tv.parse(state.catalog, res("il.m3u"))
        radio = Radio(ctx)
        act = Actions({ state.select(it) }, { state.select(null) }, { played += it; radio.preview(it, Radio.Status.LIVE) }, {}, {}, {}, {},
            globeOp = { op, _ -> ops += op }, tv = TvUi(false, false, {}, {}, {}, {}))
    }
    private fun show() {
        compose.setContent {
            CompositionLocalProvider(LocalHebrew provides state.hebrew, LocalLayoutDirection provides if (state.hebrew) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                androidx.compose.material3.MaterialTheme { MainScreen(state, radio, null, "", act) }
            }
        }
        tick(1500)
    }
    /** the settings page by itself, and a way to a row of it: the group that holds it scrolled into view */
    private fun showSettings(): (String) -> SemanticsNodeInteraction {
        compose.setContent { CompositionLocalProvider(LocalHebrew provides true, LocalLayoutDirection provides LayoutDirection.Rtl) { SettingsScreen(state, radio, act) {} } }
        tick(); var at = 0
        return { name ->
            var tries = 0
            while (count(hasContentDescription(name)) == 0 && tries++ < 12) { compose.onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollToIndex) { it(at) }; tick(300); if (count(hasContentDescription(name)) == 0) at = (at + 1) % 9 }
            last(hasContentDescription(name))
        }
    }
    private fun tick(ms: Long = 800) { compose.waitForIdle(); compose.mainClock.advanceTimeBy(ms); compose.waitForIdle() }
    /** the semantics action itself: the node may sit under the bars, a finger would scroll it first */
    private fun SemanticsNodeInteraction.press() { performSemanticsAction(SemanticsActions.OnClick); tick() }
    private fun last(m: SemanticsMatcher) = compose.onAllNodes(m).let { it[it.fetchSemanticsNodes().size - 1] }
    private fun count(m: SemanticsMatcher) = compose.onAllNodes(m).fetchSemanticsNodes().size
    private val kan get() = state.tvStations["IL"]!!.first { it.canon == "kan-11" }
    private val radios get() = state.stations["IL"]!!
    private fun items() = state.sheet!!.items.map { it.label }

    // ---------------------------------------------------------------- the website's files, and ours (W329–W335, W465, W467)

    private fun checkSiteLibrary() {
        val lib = state.library; val st = state.settings
        val glglz = "r:9617a958-0601-11e8-ae97-52543be04c81"
        assertEquals(listOf(glglz, "t:Kan11.il", "c:https://example.com/live.m3u8"), lib.favorites.map { it.id })
        assertTrue("the channel from the site is the app's own כאן 11, so its star is on", lib.isFavorite(kan.id))
        assertEquals("הרדיו שלי", lib.aliases[glglz]); assertEquals("בבוקר \"מוקדם\"", lib.notes[glglz]); assertEquals(listOf(glglz), lib.pinnedFavs.toList())
        assertEquals(32.05, lib.favorites[0].lat!!, 0.0); assertEquals(34.75, lib.favorites[0].lng!!, 0.0)
        assertEquals(1, lib.notes.size); assertEquals(1, lib.aliases.size)
        assertEquals(listOf("c:https://example.com/live.m3u8"), lib.custom.map { it.id }); assertTrue(lib.custom[0].isTv)
        assertEquals(listOf("בוקר" to 2, "ריק" to 0), lib.collections.map { it.name to it.items.size })
        assertEquals(listOf("tag:jazz", "cat:kids"), lib.pins.map { it.k + ":" + it.v }); assertEquals(listOf("FR", "JP"), lib.followed.toList())
        assertEquals("light", st.theme); assertEquals("custom", st.accent); assertEquals("#336699", st.accentCustom); assertEquals("neon", st.skin); assertEquals("heat", st.colouring)
        assertTrue(st.allRows); assertEquals("large", st.listView); assertEquals("fast", st.spinSpeed); assertFalse(st.graticule); assertEquals("IL", st.homeCc)
        assertEquals("fixed", st.startMode); assertEquals("FR", st.startCc); assertEquals(.6f, st.volume, .001f); assertEquals("3,0,-2,0,5", st.eq)
        assertEquals("shop,religious", st.hiddenTvCats); assertFalse("world" in st.homeRows.split(',')); assertEquals(2, st.stillListening); assertEquals(60, st.tourPace)
        assertEquals("1234", st.pin); assertEquals("cover", st.tvFit); assertTrue(st.saver)
    }

    @Test fun aBackupFileFromTheWebsite() {
        setup(); importAndTell(state, "\ufeff" + res("site-backup.json"), "live-globe.json")
        assertEquals("הגיבוי נטען", state.toastText); checkSiteLibrary()
        importAndTell(state, res("site-backup.json"), "live-globe.json"); checkSiteLibrary() // twice adds nothing
        importAndTell(state, "{\"app\":\"other\"}", "x.json"); assertEquals("הקובץ הזה אינו גיבוי של גלובוס חי", state.toastText)
    }
    @Test fun aTransferLinkFromTheWebsite() {
        for (f in listOf("site-link.txt", "site-link-plain.txt")) {
            ctx.getSharedPreferences("library", 0).edit().clear().commit(); ctx.getSharedPreferences("settings", 0).edit().clear().commit()
            setup(); assertTrue(handleImportLink(state, res(f)))
            assertEquals("לייבא ספרייה עם 5 פריטים למכשיר הזה?", state.sheet!!.title); assertTrue("nothing before the answer", state.library.favorites.isEmpty())
            state.sheet!!.items[0].run(); checkSiteLibrary()
        }
        assertTrue(handleImportLink(state, "https://office212.github.io/live-globe/#import=zzzz")); assertEquals("קישור הייבוא פגום", state.toastText)
        assertFalse(handleImportLink(state, "https://office212.github.io/live-globe/?c=IL"))
    }
    /** Android opens such a link in the browser unless told otherwise, so it can also be pasted where an address is asked for */
    @Test fun aTransferLinkCanBePasted() {
        setup(); importUrlPrompt(state); state.prompt!!.onOk(res("site-link.txt"))
        assertEquals("לייבא ספרייה עם 5 פריטים למכשיר הזה?", state.sheet!!.title)
    }
    @Test fun aPlaylistIsReadAsTheWebsiteReadsIt() {
        setup(); val want = JSONObject(res("site-playlist.json")); val items = want.getJSONArray("items").let { a -> List(a.length()) { a.getJSONObject(it) } }
        importAndTell(state, res("site-playlist.m3u"), "הרשימה שלי.m3u8")
        val c = state.library.collections.single(); assertEquals(want.getString("name"), c.name)
        fun line(vararg p: Any) = p.joinToString("|")
        assertEquals(items.map { line(it["id"], it["kind"], it["name"], it["url"], it["logo"], it["cc"], it["ch"]) }.sorted(), c.items.map { line(it.id, it.kind, it.name, it.url, it.logo, it.cc, it.ch) }.sorted())
        importAndTell(state, "nothing here", "x.txt"); assertEquals("לא מצאנו בקובץ שידורים בכתובת https", state.toastText)
    }
    private fun params(l: String) = android.net.Uri.parse(l).let { u -> u.queryParameterNames.associateWith { u.getQueryParameter(it) } }
    @Test fun shareLinksAreTheWebsitesOwn() {
        setup(); val site = JSONArray(res("site-share.json")).let { a -> List(a.length()) { a.getString(it) } }
        importAndTell(state, res("site-backup.json"), null)
        assertEquals(site.map(::params), state.library.favorites.map { params(state.shareLinkOf(it)) })
        // a channel without a country cannot be looked up in a country's list: its address travels instead
        assertEquals(setOf("u", "n", "k"), params(state.shareLinkOf(kan.copy(cc = ""))).keys)
    }
    /** written for `node tools/interop.js check`, which reads it with the website's own code */
    @Test fun filesForTheWebsite() {
        setup(); val lib = state.library; val st = state.settings
        val first = radios.first { it.lat != null && it.url.startsWith("https") }; val own = Station("c:https://example.com/a.mp3", "רדיו \"הבית\", שלי", "https://example.com/a.mp3", emptyList(), "", "", emptyList(), "", 0, null, null, 0, 0, null, Int.MAX_VALUE)
        lib.saveCustom(own); for (s in listOf(own, kan, first)) lib.toggleFavorite(s)
        lib.setAlias(first, "השם שלי"); lib.setNote(first, "הערה"); lib.togglePin(first)
        lib.newCollection("בוקר", listOf(kan, first)); lib.togglePinList(ListDef("tag", "jazz")); lib.toggleFollow("FR")
        st.theme = "forest"; st.accent = "teal"; st.skin = "paper"; st.colouring = "visited"; st.allRows = true; st.listView = "list"; st.spinSpeed = "slow"; st.eq = "1,2,3,4,5"; st.hiddenTvCats = "shop"; st.fadeIn = false; st.tourPace = 90; st.tvFit = "fill"; st.stillListening = 4
        val dir = File("build/interop").apply { mkdirs() }
        File(dir, "app-backup.json").writeText(ImportExport.export("json", emptyList()) { fullBackup(state) })
        File(dir, "app-link.txt").writeText(ImportExport.link(fullBackup(state)))
        File(dir, "app-favourites.m3u").writeText(ImportExport.export("m3u", lib.favorites) { JSONObject() })
        File(dir, "app-share.json").writeText(JSONObject().apply { for (s in lib.favorites) put(state.shareLinkOf(s), JSONObject(params(state.shareLinkOf(s)))) }.toString())
        val webTv = "t:" + kan.url
        File(dir, "app-expected.json").writeText(JSONObject().put("favs", JSONArray(listOf(first.id, webTv, own.id))).put("pinned", JSONArray(listOf(first.id))).put("alias", "השם שלי").put("note", "הערה")
            .put("pos", JSONArray(listOf(first.lng, first.lat))).put("custom", JSONArray(listOf(own.id))).put("cols", JSONArray(listOf(JSONArray(listOf("בוקר", JSONArray(listOf(webTv, first.id)))))))
            .put("pins", JSONArray(listOf("tag:jazz"))).put("followC", JSONArray(listOf("FR"))).put("m3u", JSONArray(lib.favorites.map { it.url }))
            .put("settings", JSONObject().put("theme", "forest").put("accent", "teal").put("skin", "paper").put("mapMode", "visited").put("homeAll", true).put("listView", "list").put("spinSpeed", 1)
                .put("eq", JSONArray(listOf(1, 2, 3, 4, 5))).put("hideCats", JSONArray(listOf("shop"))).put("fadeIn", false).put("tourSec", 90).put("tvFit", "fill").put("stillHours", 4)).toString())
    }

    // ---------------------------------------------------------------- favourites, history, collections (W289–W313)

    @Test fun undoPutsAFavouriteBackWhereItWas() {
        setup(); val lib = state.library; radios.take(4).reversed().forEach { lib.toggleFavorite(it) }
        val s = radios[2]; lib.togglePin(s); val order = lib.orderedFavorites().map { it.id }
        val sheet = itemSheet(state, act, s, true); sheet.items.first { it.label == "הסרה מהמועדפים" }.run()
        assertFalse(lib.isFavorite(s.id)); assertEquals("ביטול", state.toastAction!!.first)
        state.toastAction!!.second(); assertEquals(order, lib.orderedFavorites().map { it.id })
        assertEquals("and after a restart", order, Library(ctx).orderedFavorites().map { it.id })
        // removed for good, then added again: not pinned by surprise
        toggleFav(state, s); toggleFav(state, s); assertFalse(s.id in lib.pinnedFavs)
    }
    @Test fun aNameOfYourOwnMakesAFavourite() {
        setup(); state.library.setAlias(radios[0], "שלי"); assertTrue(state.library.isFavorite(radios[0].id))
        assertEquals("שלי", ImportExport.backup(state.library).getJSONArray("favs").getJSONObject(0).getString("alias"))
        state.library.setAlias(radios[0], ""); assertEquals(radios[0].name, state.library.nameOf(radios[0]))
    }
    @Test fun collectionsMadeTogetherStayApart() {
        setup(); val c = List(40) { state.library.newCollection("אוסף $it") }; assertEquals(40, c.map { it.id }.toSet().size)
        state.library.deleteCollection(c[0]); assertEquals(39, state.library.collections.size)
    }
    @Test fun clearingHistoryClearsHistoryOnly() {
        setup(); val lib = state.library; radios.take(3).forEach { lib.played(it); lib.toggleFavorite(it) }; lib.visit("FR"); lib.searched("jazz")
        lib.forget(radios[0]); assertFalse(radios[0].id in lib.times); assertEquals(2, lib.recent.size)
        lib.clearRecent()
        val again = Library(ctx); assertTrue(again.recent.isEmpty()); assertTrue("no trace of when it was played", again.times.isEmpty())
        assertEquals(3, again.favorites.size); assertEquals(listOf("FR"), again.visited.toList()); assertEquals(listOf("jazz"), again.searches.toList())
    }
    @Test fun aFullListOfPinsDropsTheOldest() {
        setup(); repeat(31) { state.library.togglePinList(ListDef("q", "חיפוש $it")) }
        assertEquals(30, state.library.pins.size); assertTrue(state.library.isPinned(ListDef("q", "חיפוש 30"))); assertFalse(state.library.isPinned(ListDef("q", "חיפוש 0")))
    }
    @Test fun similarIsTheGenreNotAnyTag() {
        setup(); val s = radios[0].copy(tags = listOf("estéreo", "jazz"))
        itemSheet(state, act, s, true).items.first { it.label.startsWith("עוד ") }.run()
        assertEquals(ListDef("tag", "jazz"), (state.pages.last() as Page.List).def)
    }
    /** a page left for another and come back to keeps its tab: the site opens these inside the same page */
    @Test fun backFindsTheLibraryAsItWasLeft() {
        setup(); val c = state.library.newCollection("בוקר", radios.take(9)); state.open(Page.Library(0)); show()
        last(hasText("אוספים")).press(); assertEquals(1, count(hasText("9 פריטים")))
        last(hasContentDescription("בוקר")).press(); assertEquals(Page.Collection(c.id), state.pages.last())
        assertTrue("⋯ on every row", count(hasContentDescription("פעולות")) > 0)
        state.back(); tick(); assertEquals("still the collections, not the favourites", 1, count(hasText("9 פריטים")))
        // closed and opened again: from the start
        state.home(); tick(); state.open(Page.Library(0)); tick(); assertEquals(0, count(hasText("9 פריטים")))
    }

    // ---------------------------------------------------------------- statistics (W337–W349)

    @Test fun statisticsCountAsTheWebsite() {
        setup(); val st = state.stats
        st.add(radios[0].copy(tags = listOf("estéreo", "jazz")), 15); st.add(kan.copy(id = "c:https://x.example/a.m3u8", group = "news"), 3600)
        assertEquals(setOf("r:jazz", "tv:news"), st.genres.keys.toSet()); assertEquals(3615, st.total); assertTrue("own channels are TV too", "tv1" in st.badges)
        repeat(420) { st.add(radios[0].copy(id = "r:x$it"), 1) }
        assertTrue("${st.items.size}", st.items.size in 300..400); assertEquals("dropping the least played keeps the total", 4035, st.total)
        val again = Stats(ctx); assertEquals(4035, again.total); assertEquals(st.items.size, again.items.size)
        state.library.toggleFavorite(radios[0]); st.reset()
        val clean = Stats(ctx); assertEquals(0, clean.total); assertTrue(clean.badges.isEmpty() && clean.passport.isEmpty() && clean.names.isEmpty()); assertEquals(1, state.library.favorites.size)
    }

    // ---------------------------------------------------------------- settings (W350–W406)

    @Test fun everySwitchInSettingsSwitches() {
        setup(); val st = state.settings; val row = showSettings()
        val rows: List<Pair<String, () -> Boolean>> = listOf(
            "צבע דגש לפי התחנה" to { st.stationAccent }, "ניגודיות גבוהה" to { st.contrast }, "סיבוב איטי" to { st.spin }, "יום ולילה בזמן אמת" to { st.dayNight }, "קווי אורך ורוחב" to { st.graticule },
            "סימון מיקום השמש" to { st.sunMark }, "שמי כוכבים" to { st.stars }, "שמות מדינות בהתקרבות" to { st.labels }, "אורות של תחנות" to { st.lights }, "קשת מהבית אל התחנה" to { st.arc },
            "להציג בפתיחה את התחנה האחרונה" to { st.resumeLast }, "לדלג על תחנת רדיו שלא עולה" to { st.skipDead }, "לדלג על ערוץ טלוויזיה שלא עולה" to { st.tvSkipDead }, "להסתיר ערוצים שמוגבלים לפי אזור" to { st.hideGeo },
            "לוגואים לערוצי טלוויזיה" to { st.tvLogos }, "צליל כיוונון במעבר תחנות" to { st.tune }, "כניסה הדרגתית" to { st.fadeIn }, "דעיכה לפני כיבוי" to { st.fadeSleep }, "חיבור מחדש אוטומטי" to { st.reconnect },
            "מעבר למקור חלופי" to { st.altSource }, "לזכור עוצמה לכל תחנה" to { st.volPer }, "להתחיל לנגן מיד בפתיחה" to { st.autoplay }, "להסתיר פקדים בזמן צפייה" to { st.tvAutoHide },
            "מקור חלופי לערוץ שלא עולה" to { st.tvAlt }, "לא לכבות את המסך בזמן צפייה" to { st.wake }, "לסובב לרוחב במסך מלא" to { st.orient }, "תמונה בתוך תמונה ביציאה מהאפליקציה" to { st.autoPip },
            "חלונית \"על המדינה\"" to { st.countryPanel }, "מזג אוויר בבירה" to { st.weather }, "תמונת רקע של המדינה" to { st.heroPhoto }, "הבחירות של היום" to { st.picks }, "טיפ יומי בתחתית דף הבית" to { st.tips },
            "חיסכון בנתונים" to { st.saver }, "מצב מסך טלוויזיה" to { st.tvScreen }, "רטט קל בלחיצות" to { st.haptics }, "ניעור להפתעה" to { st.shake })
        // the site's defaults (app.js DEF and each module's defaults()); two are the phone's own, see the table: grat, autoPip
        val off = setOf("צבע דגש לפי התחנה", "ניגודיות גבוהה", "קווי אורך ורוחב", "להציג בפתיחה את התחנה האחרונה", "לדלג על ערוץ טלוויזיה שלא עולה", "להסתיר ערוצים שמוגבלים לפי אזור", "לזכור עוצמה לכל תחנה",
            "להתחיל לנגן מיד בפתיחה", "חיסכון בנתונים", "מצב מסך טלוויזיה", "רטט קל בלחיצות", "ניעור להפתעה")
        for ((name, get) in rows) {
            assertEquals("default of $name", name !in off, get())
            row(name).press()
            assertEquals("a tap on $name", name in off, get())
        }
        val after = rows.map { it.second() }; val again = Settings(ctx)
        assertEquals("kept", listOf(after[0], after[1], after[9], after[33]), listOf(again.stationAccent, again.contrast, again.arc, again.tvScreen))
    }

    @Test fun resetSettingsResetsSettingsOnly() {
        setup(); val st = state.settings
        st.theme = "light"; st.volume = .3f; st.hiddenTvCats = "shop"; st.homeRows = "mine"; st.lastCc = "FR"; st.filter = "tv"; st.onboarded = "1"; state.library.toggleFavorite(radios[0]); state.stats.add(radios[0], 60)
        val row = showSettings()
        row("איפוס הגדרות").press()
        assertEquals("nothing before the answer", "light", st.theme)
        state.sheet!!.items[0].run(); tick()
        for (x in listOf(st, Settings(ctx))) { assertEquals("night", x.theme); assertEquals(1f, x.volume, 0f); assertEquals("", x.hiddenTvCats); assertTrue("world" in x.homeRows); assertEquals("FR", x.lastCc); assertEquals("tv", x.filter); assertEquals("1", x.onboarded) }
        assertEquals(1, state.library.favorites.size); assertEquals(60, state.stats.total); assertEquals("ההגדרות אופסו", state.toastText)
        st.theme = "forest"; assertEquals("a setting still saves after a reset", "forest", Settings(ctx).theme)
    }

    /** The cache goes, its folders stay: without them no country could be saved, and every list failed until a restart. */
    @Test fun clearingTheCacheClearsTheCacheOnly() {
        setup(); state.library.toggleFavorite(radios[0]); state.settings.theme = "forest"
        val f = File(ctx.cacheDir, "radio/cc-IL.json"); f.writeText("[]"); File(ctx.cacheDir, "tv/index.m3u").writeText("x"); val catalog = File(ctx.filesDir, "catalog.json").apply { writeText("keep") }
        storageSheet(state, ctx).items.first { it.label == "ניקוי המטמון" }.run()
        assertFalse(f.exists()); assertFalse(File(ctx.cacheDir, "tv/index.m3u").exists()); assertTrue(catalog.exists()); catalog.delete()
        f.writeText("[]"); File(ctx.cacheDir, "tv/index.m3u").writeText("x")
        assertEquals(1, Library(ctx).favorites.size); assertEquals("forest", Settings(ctx).theme)
    }

    @Test fun hiddenCategoriesAreHiddenEverywhere() {
        setup(); val cat = kan.group; val n = state.tvStations["IL"]!!.count { it.group == cat }; assertTrue("$cat $n", n > 0)
        state.select(state.catalog.byA2["IL"]); show(); assertTrue(count(hasContentDescription(kan.name)) > 0)
        // chosen on the sheet, as a person does; the country's sheet follows at once
        catsSheet(state, true).items.first { it.label == Browse.tvCatName(cat, true) }.run(); assertEquals(cat, state.settings.hiddenTvCats); tick()
        assertEquals("not in the country's sheet", 0, count(hasContentDescription(kan.name)))
        assertTrue(state.visible(state.tvStations["IL"]!!).none { it.group == cat }); assertTrue(state.pinnedTv("IL").none { it.group == cat })
        assertTrue(homeRows(state, true).none { it.def?.k == "cat" && it.def?.v == cat })
        val other = state.tvStations["IL"]!!.first { it.group != cat }; assertTrue("zapping skips them", tvQueue(state, other).none { it.group == cat })
    }
    @Test fun regionLockedChannelsHideAtOnce() {
        setup(); val l = listOf(kan, kan.copy(id = "t:x", geoBlocked = true), radios[0]); assertEquals(3, state.visible(l).size)
        state.settings.hideGeo = true; assertEquals(listOf(kan.id, radios[0].id), state.visible(l).map { it.id })
    }
    @Test fun volumeIsRememberedPerStationWhenAsked() {
        setup(); state.keepVolume("r:1", .4f); assertNull(state.volumeFor("r:1")); assertEquals(.4f, Settings(ctx).volume, 0f)
        state.settings.volPer = true; state.keepVolume("r:1", .2f); state.keepVolume("r:2", .9f)
        assertEquals(.2f, AppState(ctx, scope, state.geo).volumeFor("r:1")!!, 0f)
    }

    // ---------------------------------------------------------------- themes (W350–W352, W357)

    @Test fun everyAccentReadsOnEveryTheme() {
        val st = Settings(ctx, "look"); val bad = ArrayList<String>()
        for (theme in Palettes.all.keys) for (accent in Settings.ACCENTS) for (contrast in listOf(false, true)) {
            st.theme = theme; st.accent = accent; st.contrast = contrast; applyLook(st, true, null)
            fun need(what: String, a: Color, b: Color, min: Float) { val c = contrastOf(a, b); if (c < min) bad += "$theme/$accent $what %.2f".format(c) }
            need("accent on page", LG.Accent, LG.Night, 4f); need("accent on card", LG.Accent, LG.Surface, 4f); need("text on accent", LG.AccentInk, LG.Accent, 4.5f)
            need("text", LG.Text, LG.Raised, 7f); need("muted on page", LG.Muted, LG.Night, 4.5f); need("muted on card", LG.Muted, LG.Surface, 4.5f); need("not broadcasting", LG.Bad, LG.Surface, 4.5f)
        }
        // an accent from the station's name, for many names
        st.stationAccent = true
        for (theme in Palettes.all.keys) for (i in 0 until 360) { st.theme = theme; applyLook(st, true, "תחנה $i"); if (contrastOf(LG.Accent, LG.Night) < 4.4f || contrastOf(LG.AccentInk, LG.Accent) < 4.4f) bad += "$theme station $i" }
        assertTrue(bad.toString(), bad.isEmpty())
    }
    @Test fun automaticThemeFollowsThePhoneWhileOpen() {
        // what Android does when the phone switches: the new configuration goes to every Resources, over which each context lays its own part
        fun phone(dark: Boolean) {
            val cfg = android.content.res.Configuration(ctx.resources.configuration).apply { uiMode = (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or
                (if (dark) android.content.res.Configuration.UI_MODE_NIGHT_YES else android.content.res.Configuration.UI_MODE_NIGHT_NO) }
            val m = Class.forName("android.app.ResourcesManager"); val one = m.getMethod("getInstance").invoke(null)
            m.methods.first { it.name == "applyConfigurationToResources" && it.parameterCount == 2 }.invoke(one, cfg, null)
        }
        fun dark(c: android.content.Context) = c.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES
        phone(false); val c = MainActivity.localized(ctx, "he")
        // the way it was: a full copy of the configuration, which froze light and dark at what they were on opening
        val before = ctx.createConfigurationContext(android.content.res.Configuration(ctx.resources.configuration).apply { setLocale(java.util.Locale("he")) })
        assertTrue(c.resources.configuration.locales[0].language in listOf("he", "iw")); assertEquals(android.view.View.LAYOUT_DIRECTION_RTL, c.resources.configuration.layoutDirection)
        assertFalse(dark(c)); phone(true); assertTrue("the phone went dark while the app was open", dark(c)); assertFalse("the old way did not notice", dark(before)); phone(false); assertFalse(dark(c))
        val st = Settings(ctx, "auto"); st.theme = "auto"
        applyLook(st, true, null); assertEquals(Palettes.night, LG.palette); applyLook(st, false, null); assertEquals(Palettes.light, LG.palette)
    }

    // ---------------------------------------------------------------- kids mode, PIN, profiles (W408–W416)

    private fun childs() = listOf(kan, radios[0]).also { it.forEach { s -> state.library.toggleFavorite(s) }; state.settings.kids = true }

    @Test fun kidsModeOpensOnlyChildrensPages() {
        setup(); childs()
        for (p in listOf(Page.Settings, Page.Search(), Page.Discover, Page.Library(), Page.Countries(), Page.Palette, Page.Transfer, Page.AddStation(), Page.HomeEditor, Page.WhatsNew, Page.About, Page.Shortcuts, Page.Licenses, Page.License("Kotlin"), Page.Alarms,
            Page.Equalizer, Page.Game, Page.WorldClock, Page.NearMe, Page.Explore, Page.Stats, Page.Passport, Page.Details(kan), Page.List(ListDef("alltv")), Page.List(ListDef("tag", "rock")), Page.List(ListDef("cat", "news")), Page.List(ListDef("cr", "IL")))) {
            state.open(p); assertTrue("$p opened in kids mode", state.pages.isEmpty())
        }
        // every "see all" of the children's own rows opens
        for (r in homeRows(state, true)) { state.pages.clear(); state.open(Page.List(r.def!!)); assertEquals(r.title, 1, state.pages.size) }
        assertEquals("the ⋯ of a station leads nowhere else", listOf("ניגון", "הסרה מהמועדפים"), itemSheet(state, act, kan, true, null).items.map { it.label })
        assertTrue(handleImportLink(state, res("site-link.txt"))); assertNull("no import question", state.sheet)
        state.queue = listOf(kan); assertEquals("zapping stays in the children's list", listOf(kan.id), tvQueue(state, kan).map { it.id })
        radio.attach(state) { played += it }; radio.preview(radios[5], Radio.Status.LIVE); radio.step(1); assertTrue("next on the lock screen", played.isEmpty())
    }
    @Test fun kidsModeShowsNoWayOut() {
        setup(); childs(); state.rememberTv(kan); state.settings.filter = "radio"; show()
        fun none(vararg d: String) = d.forEach { assertEquals("$it is on screen", 0, count(hasContentDescription(it)) + count(hasText(it))) }
        none("הגדרות", "חיפוש", "ספרייה", "גלו", "עוד", "עוד אפשרויות לגלובוס", "במה להפתיע?", "בחירת מדינה", "להמשיך לצפות ב${kan.name}")
        last(hasText("תוכן לילדים")).press(); assertTrue(state.feedOpen); none("עריכת דף הבית", "הגדרות", "חיפוש")
        assertTrue("a filter left on radio does not empty the children's TV rows", count(hasText("טלוויזיה: ילדים")) > 0)
        // leaving asks the parent
        state.feedOpen = false; tick(); last(hasContentDescription("יציאה ממצב ילדים")).press(); assertEquals(listOf("kids"), ops)
    }
    @Test fun theParentsQuestionAndPin() {
        setup(); var ok = 0
        val re = Regex("שאלה להורים: כמה זה (\\d+) כפול (\\d+)\\?")
        repeat(30) { parentGate(state) { ok++ }; val (a, b) = re.find(state.prompt!!.title)!!.destructured; assertTrue(a.toInt() in 6..12 && b.toInt() in 4..9); state.prompt!!.onOk("${a.toInt() * b.toInt() + 1}") }
        assertEquals(0, ok); assertEquals("לא מדויק", state.toastText)
        val (a, b) = re.find(state.prompt!!.title)!!.destructured; state.prompt!!.onOk("${a.toInt() * b.toInt()}"); assertEquals(1, ok)
        pinPrompt(state); state.prompt!!.onOk("12"); assertEquals("", state.settings.pin); assertEquals("הקוד צריך להיות 4 ספרות", state.toastText)
        pinPrompt(state); assertTrue(state.prompt!!.secret); state.prompt!!.onOk("4321"); assertEquals("4321", state.settings.pin)
        // with a PIN: only the PIN, for leaving and for changing it
        parentGate(state) { ok++ }; assertEquals("קוד הורים", state.prompt!!.title); state.prompt!!.onOk("1234"); assertEquals(1, ok); assertEquals("הקוד שגוי", state.toastText)
        pinPrompt(state); assertEquals("changing it asks for it", "קוד הורים", state.prompt!!.title); state.prompt!!.onOk("4321"); assertEquals("קוד חדש בן 4 ספרות (ריק מבטל)", state.prompt!!.title)
        state.prompt!!.onOk(""); assertEquals("4321", state.settings.pin); state.sheet!!.items[0].run(); assertEquals("", state.settings.pin)
    }
    /** typed on the sheet itself: masked, and an empty answer is taken where empty means something */
    @Test fun anEmptyAnswerClearsANote() {
        setup(); state.library.setNote(radios[0], "ישן"); state.open(Page.Details(radios[0])); show()
        last(hasText("הערה")).press(); compose.onNode(hasSetTextAction()).performTextClearance(); last(hasText("אישור")).press()
        assertNull(state.library.notes[radios[0].id]); assertNull(state.prompt)
    }

    @Test fun profilesKeepEverythingApart() {
        setup(); val pr = Profiles(ctx)
        state.library.toggleFavorite(radios[0]); state.library.played(radios[0]); state.library.newCollection("שלי"); state.settings.boost = 1.5f; state.settings.eq = "9,0,0,0,0"; state.stats.add(radios[0], 60); state.rememberTv(kan)
        state.settings.volPer = true; state.keepVolume(radios[0].id, .3f)
        assertEquals("settings", Profiles.file(ctx, "settings"))
        val noa = pr.create("נועה", false); pr.switchTo(noa.id)
        val b = AppState(ctx, scope, state.geo)
        assertTrue(b.library.favorites.isEmpty() && b.library.recent.isEmpty() && b.library.collections.isEmpty()); assertEquals(0, b.stats.total); assertNull("not what someone else watched", b.lastTv)
        assertEquals(1f, b.settings.boost, 0f); b.settings.volPer = true; assertNull(b.volumeFor(radios[0].id))
        assertEquals("the sound service reads this profile's settings", "settings-${noa.id}", Profiles.file(ctx, "settings"))
        b.settings.boost = 2f; b.rememberTv(kan); b.library.toggleFavorite(radios[1])
        assertEquals(1.5f, Settings(ctx).boost, 0f); assertEquals(listOf(radios[0].id), Library(ctx).favorites.map { it.id })
        pr.delete(noa.id); assertEquals("", Profiles.current(ctx))
        for (f in listOf("library", "settings", "stats", "lg", "volFor")) assertTrue("$f left behind", ctx.getSharedPreferences("$f-${noa.id}", 0).all.isEmpty())
        assertEquals("the others are untouched", 1, Library(ctx).favorites.size); assertEquals(1.5f, Settings(ctx).boost, 0f)
    }
    /** the service itself: its effect chain follows the profile */
    @Test fun theSoundServiceFollowsTheProfile() {
        setup(); state.settings.boost = 1.5f; val pr = Profiles(ctx); val kid = pr.create("ילד", true); Settings(ctx, kid.id).boost = .8f
        var running: org.robolectric.android.controller.ServiceController<*>? = null
        val svc = org.robolectric.Robolectric.buildService(com.office212.liveglobe.playback.PlaybackService::class.java).create().also { running = it }.get()
        fun boost() = svc.javaClass.getDeclaredField("fx").apply { isAccessible = true }.get(svc).let { (it as com.office212.liveglobe.playback.FxProcessor).boost }
        val bind = svc.javaClass.getDeclaredMethod("openPrefs").apply { isAccessible = true }
        try {
            assertEquals(1.5f, boost(), 0f); state.settings.boost = 1.2f; org.robolectric.shadows.ShadowLooper.idleMainLooper(); assertEquals("live", 1.2f, boost(), 0f)
            pr.switchTo(kid.id); bind.invoke(svc); assertEquals(.8f, boost(), 0f)
            state.settings.boost = 1.9f; org.robolectric.shadows.ShadowLooper.idleMainLooper(); assertEquals("no longer the other profile's", .8f, boost(), 0f)
        } finally { pr.switchTo(""); running!!.destroy() }
    }
    @Test fun aChildCannotLeaveThroughWhoIsListening() {
        val pr = Profiles(ctx); val kid = pr.create("נועה", true); val dad = pr.create("אבא", false); pr.switchTo(kid.id)
        setup(); assertTrue(state.settings.kids); state.open(Page.Profiles); show()
        assertEquals(0, count(hasContentDescription("פרופיל חדש")) + count(hasText("מחיקת הפרופיל")) + count(hasContentDescription("לשאול בכל פתיחה")))
        last(hasContentDescription("אבא")).press(); assertEquals(kid.id, Profiles.current(ctx)); assertTrue(state.prompt!!.title.startsWith("שאלה להורים"))
        val (a, b) = Regex("(\\d+) כפול (\\d+)").find(state.prompt!!.title)!!.destructured; state.prompt!!.onOk("${a.toInt() * b.toInt()}")
        assertEquals(dad.id, Profiles.current(ctx)); assertTrue("what played stops", "stop" in ops); assertTrue("the child's profile stays a child's", Settings(ctx, kid.id).kids)
        pr.switchTo("")
    }

    /** Back (and Esc, which asks the same dispatcher) closes the top thing, one at a time, and in kids mode never the mode itself (W439, W469) */
    @Test fun backClosesTheTopThingOnly() {
        setup(); state.library.toggleFavorite(radios[0]); state.open(Page.Library()); state.open(Page.Details(radios[0])); show()
        val d = compose.activity.onBackPressedDispatcher
        fun back() { tick(); assertTrue(d.hasEnabledCallbacks()); compose.runOnUiThread { d.onBackPressed() }; tick() }
        state.sheet = itemSheet(state, act, radios[0], true); back(); assertNull(state.sheet); assertEquals(2, state.pages.size)
        state.ask("שאלה", "") {}; back(); assertNull(state.prompt); assertEquals(2, state.pages.size)
        back(); assertEquals(listOf<Page>(Page.Library()), state.pages.toList()); back(); assertTrue(state.pages.isEmpty())
        state.select(state.catalog.byA2["IL"]); back(); assertNull(state.selected)
        assertFalse("nothing left to close: Android's Back goes to the home screen, Esc does nothing", d.hasEnabledCallbacks())
        state.settings.kids = true; state.feedOpen = true; back(); assertFalse(state.feedOpen); assertTrue(state.settings.kids); assertFalse(d.hasEnabledCallbacks())
    }

    // ---------------------------------------------------------------- the welcome (W500)

    @Test fun theWelcomeKeepsTheTastesAndComesOnce() {
        setup(); state.open(Page.Onboarding); show()
        last(hasText("ג'אז")).press(); state.open(Page.Countries(forHome = true)); tick()
        state.settings.homeCc = "FR"; state.back(); tick();
        last(hasText("יאללה, מתחילים")).press()
        assertEquals(listOf("tag:jazz"), state.library.pins.map { it.k + ":" + it.v }); assertEquals("FR", state.settings.homeCc); assertEquals("FR", state.focus!!.a2); assertTrue(state.pages.isEmpty())
        assertTrue(state.settings.onboarded.isNotEmpty()); assertNotNull(ctx.getSharedPreferences("lg", 0).getString("seenVersion", null))
    }
}

/** The app itself, its activity built whole: the website's links, the keyboard, kids mode against both, and a change of language (W429–W469). */
@RunWith(RobolectricTestRunner::class)
// nothing is drawn here; the other graphics mode also gives this class a world of its own, so its activities' leftovers never reach the screen tests
@GraphicsMode(GraphicsMode.Mode.LEGACY)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class ParityLibraryActivityTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private fun res(n: String) = javaClass.classLoader!!.getResource(n).readText()
    @After fun lookBack() { applyLook(Settings(ctx, "untouched"), true, null) }

    private fun link(u: String) = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u), ctx, MainActivity::class.java)
    private val MainActivity.st get() = MainActivity::class.java.getDeclaredField("state").apply { isAccessible = true }.get(this) as AppState
    private val MainActivity.player get() = MainActivity::class.java.getDeclaredField("radio").apply { isAccessible = true }.get(this) as Radio
    private fun frames() {
        // no player service here: what plays is the app's own record of it
        org.robolectric.Shadows.shadowOf(ctx).declareComponentUnbindable(android.content.ComponentName(ctx, com.office212.liveglobe.playback.PlaybackService::class.java))
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(java.time.Duration.ofMillis(16))
    }
    private fun open(i: android.content.Intent = android.content.Intent(ctx, MainActivity::class.java)) = org.robolectric.Robolectric.buildActivity(MainActivity::class.java, i).also { frames(); it.create().start().resume().visible(); settle() }
    /** a few frames only: the on-air dot never stops moving, so "until idle" would never come */
    private fun settle() = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100))
    private fun MainActivity.key(code: Int, shift: Boolean = false) { val m = if (shift) android.view.KeyEvent.META_SHIFT_ON or android.view.KeyEvent.META_SHIFT_LEFT_ON else 0
        dispatchKeyEvent(android.view.KeyEvent(0L, 0L, android.view.KeyEvent.ACTION_DOWN, code, 0, m, -1, 0, 0, android.view.InputDevice.SOURCE_KEYBOARD)); settle() }
    private val site = "https://office212.github.io/live-globe/"

    @Test fun everyWebsiteAddressOpensItsScreen() {
        val a = open(); val m = a.get(); val st = m.st; st.settings.onboarded = "1"
        val want = mapOf("search" to Page.Search(), "browse" to Page.Discover, "settings" to Page.Settings, "countries" to Page.Countries(), "eq" to Page.Equalizer, "library" to Page.Library(), "stats" to Page.Stats, "passport" to Page.Passport,
            "add" to Page.AddStation(), "palette" to Page.Palette, "game" to Page.Game, "explore" to Page.Explore, "home" to Page.HomeEditor, "clock2" to Page.WorldClock, "car" to Page.Car, "clock" to Page.NightClock, "alarms" to Page.Alarms,
            "profiles" to Page.Profiles, "features" to Page.WhatsNew, "about" to Page.About, "keys" to Page.Shortcuts)
        for ((v, p) in want) { st.home(); a.newIntent(link("$site?view=$v")); assertEquals(v, p, st.pages.lastOrNull()) }
        st.home(); a.newIntent(link("$site?view=more")); assertEquals("עוד", st.sheet!!.title); st.sheet = null
        a.newIntent(link("$site?filter=tv")); assertEquals("tv", st.settings.filter); assertTrue("the TV rows show", st.feedOpen)
        a.newIntent(link("$site?c=fr")); assertEquals("FR", st.selected!!.a2); assertEquals("and opens there next time", "FR", Settings(ctx).lastCc)
        a.newIntent(link("$site?u=https%3A%2F%2Fexample.com%2Fa.mp3&n=%D7%A8%D7%93%D7%99%D7%95+%D7%A9%D7%9C%D7%99&k=radio"))
        assertEquals("רדיו שלי", m.player.station!!.name); assertEquals("shared radio waits for a tap", Radio.Status.PAUSED, m.player.status)
        a.newIntent(link(res("site-link.txt"))); assertEquals("לייבא ספרייה עם 5 פריטים למכשיר הזה?", st.sheet!!.title)
        a.pause().stop().destroy()
    }
    @Test fun kidsModeHoldsAgainstLinksAndKeys() {
        Settings(ctx).kids = true
        val a = open(link("$site?view=settings")); val m = a.get(); val st = m.st
        assertTrue(st.settings.kids); assertTrue("started on a link to the settings", st.pages.isEmpty()); assertTrue("on the children's rows", st.feedOpen)
        for (l in listOf("?view=settings", "?view=search", "?view=profiles", "?view=more", "?do=tour", "?filter=all", "?c=FR", "?u=https%3A%2F%2Fexample.com%2Fa.mp3&n=x&k=radio")) {
            a.newIntent(link(site + l)); assertTrue(l, st.pages.isEmpty() && st.sheet == null && st.selected == null && !st.touring && m.player.station == null)
        }
        a.newIntent(link(res("site-link.txt"))); assertNull("an import could switch kids mode off", st.sheet)
        a.newIntent(android.content.Intent(ctx, MainActivity::class.java).putExtra("view", "alarms")); assertTrue(st.pages.isEmpty())
        val k = android.view.KeyEvent.KEYCODE_A
        for (c in 'a'..'z') m.key(k + (c - 'a')); m.key(android.view.KeyEvent.KEYCODE_COMMA); m.key(android.view.KeyEvent.KEYCODE_SLASH); m.key(android.view.KeyEvent.KEYCODE_SLASH, true); m.key(android.view.KeyEvent.KEYCODE_DEL); m.key(android.view.KeyEvent.KEYCODE_ENTER)
        assertTrue("a key opened ${st.pages.toList()} ${st.sheet?.title}", st.pages.isEmpty() && st.sheet == null && !st.touring && st.selected == null); assertTrue(st.settings.kids)
        repeat(3) { m.key(android.view.KeyEvent.KEYCODE_ESCAPE) }; assertTrue(st.settings.kids && !m.isFinishing)
        a.pause().stop().destroy()
    }
    @Test fun keysDoWhatTheListSays() {
        val lib = Library(ctx); val s = Station("c:https://example.com/a.mp3", "א", "https://example.com/a.mp3", emptyList(), "", "", emptyList(), "", 0, null, null, 0, 0, null, Int.MAX_VALUE); lib.toggleFavorite(s)
        val a = open(); val m = a.get(); val st = m.st; val k = android.view.KeyEvent.KEYCODE_A
        fun c(ch: Char) = m.key(k + (ch - 'a'))
        for ((ch, p) in listOf('c' to Page.Countries(), 'b' to Page.Discover, 'e' to Page.Equalizer, 'y' to Page.Library(), 'g' to Page.Game, 'd' to Page.Car, 'h' to Page.NightClock, 'x' to Page.Explore)) {
            st.home(); c(ch); assertEquals("$ch", listOf(p), st.pages.toList())
            if (ch != 'x') { c('c'); c('y'); assertEquals("with a page open the page keys do nothing", listOf(p), st.pages.toList()) }
        }
        st.home(); c('x'); c('x'); assertTrue("X again leaves explore", st.pages.isEmpty())
        m.key(android.view.KeyEvent.KEYCODE_COMMA); assertEquals(Page.Settings, st.pages.last()); st.home(); m.key(android.view.KeyEvent.KEYCODE_SLASH); assertEquals(Page.Search(), st.pages.last()); st.home()
        m.key(android.view.KeyEvent.KEYCODE_SLASH, true); assertEquals(Page.Shortcuts, st.pages.last()); st.home()
        c('u'); assertEquals("עוד", st.sheet!!.title); st.sheet = null
        m.key(android.view.KeyEvent.KEYCODE_ESCAPE); assertFalse("Esc on the globe does not close the app", m.isFinishing)
        applyLook(st.settings, true, null); c('t'); assertEquals("light", st.settings.theme); applyLook(st.settings, true, null); c('t'); assertEquals("night", st.settings.theme)
        // up and down: volume, remembered
        st.feedOpen = true; repeat(3) { m.key(android.view.KeyEvent.KEYCODE_DPAD_DOWN) }; assertEquals(.85f, m.player.volume, .001f); assertEquals(.85f, Settings(ctx).volume, .001f); m.key(android.view.KeyEvent.KEYCODE_DPAD_UP); assertEquals(.9f, m.player.volume, .001f)
        c('m'); assertEquals(0f, m.player.volume, 0f); assertEquals("muting is not a volume to remember", .9f, Settings(ctx).volume, .001f); c('m'); assertEquals(.9f, m.player.volume, .001f)
        m.key(android.view.KeyEvent.KEYCODE_2); assertEquals("אין מועדף מספר 2", st.toastText); m.key(android.view.KeyEvent.KEYCODE_1); assertEquals(s.id, m.player.station!!.id)
        a.pause().stop().destroy()
    }
    @Test fun changingTheLanguageKeepsEverythingOpen() {
        val a = open(); val m = a.get(); val st = m.st
        st.select(st.catalog.byA2["FR"]); st.open(Page.Library(1)); st.open(Page.Settings); st.setSleep(30.0, true); val until = st.sleepUntil
        val s = Station("r:x", "א", "https://example.com/a.mp3", listOf("https://example.com/b.mp3"), "", "FR", listOf("jazz"), "MP3", 128, 48.0, 2.0, 0, 0, null, Int.MAX_VALUE); st.queue = listOf(s); m.player.preview(s, Radio.Status.LIVE)
        ctx.getSharedPreferences("lg", 0).edit().putString("lang", "en").commit()
        // what Android carries from the old activity to the new one (Robolectric's own recreate() needs a real window)
        @Suppress("DEPRECATION") val kept = m.onRetainCustomNonConfigurationInstance()!!; a.pause().stop().destroy()
        val b = open(); val n = b.get(); val now = n.st; n.javaClass.getDeclaredMethod("restore", kept.javaClass).apply { isAccessible = true }.invoke(n, kept); settle(); assertFalse(now.hebrew)
        assertEquals(st.pages.toList(), now.pages.toList()); assertEquals(listOf(Page.Library(1), Page.Settings), now.pages.takeLast(2)); assertEquals("FR", now.selected!!.a2); assertEquals("the sleep timer still runs", until, now.sleepUntil)
        assertEquals(listOf(s), now.queue); assertEquals(s, n.player.station)
        b.pause().stop().destroy()
    }
}
