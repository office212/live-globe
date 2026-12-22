package com.office212.liveglobe

import androidx.compose.ui.semantics.getOrNull
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.office212.liveglobe.data.*
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.ui.*
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.net.URLDecoder

/** Television, search and browsing, by behaviour: the inventory's sections 4, 5 and 6 (docs/web-inventory.md). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class ParityTvSearchTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private fun res(n: String) = javaClass.classLoader!!.getResource(n).readText()

    private lateinit var state: AppState
    private lateinit var radio: Radio
    private lateinit var act: Actions
    private val played = ArrayList<Station>()
    private var full = false; private var closed = 0

    @After fun tidy() { queueHolder = null; if (::state.isInitialized) { state.pages.clear() } }

    private fun setup(he: Boolean = true): AppState {
        VideoPreview.stillFrames = true
        val s = AppState(ctx, MainScope(), Geo.load(ctx.assets)); state = s
        s.homeOverride = "IL"; s.hebrew = he; s.focus = s.home
        // no network: the directory and the TV lists answer from the saved files
        s.radio.fake = { p -> answer(p) }
        s.tv.fake = { p -> if (p == "countries/il.m3u") res("il.m3u") else if (p == "index.m3u") res("search-tv.m3u") else "#EXTM3U\n" }
        s.stations["IL"] = s.radio.build(s.catalog, "IL", israel())
        s.tvStations["IL"] = s.tv.parse(s.catalog, res("il.m3u"))
        radio = Radio(ctx)
        act = Actions({ s.select(it) }, { s.select(null) }, { played += it; radio.preview(it, Radio.Status.LIVE) }, {}, {}, {}, {}, tv = TvUi(false, false, { full = it }, {}, { closed++ }, {}))
        return s
    }
    private val api by lazy { JSONObject(res("search-radio.json")) }
    private fun answer(path: String): String {
        val q = path.substringAfter('?', "").split('&').associate { it.substringBefore('=') to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        return if (path.startsWith("stations/search") && "name" in q) (api.optJSONArray(q["name"]!!) ?: JSONArray()).toString() else if (q["countrycode"] == "IL") israel().toString() else "[]"
    }
    /** what the directory returns for Israel: most played first; the site plays only https, so the comparison is made on those */
    private fun israel(): JSONArray = JSONArray(res("il.json")).let { a -> JSONArray((0 until a.length()).map { a.getJSONObject(it) }
        .filter { it.optString("url_resolved").ifEmpty { it.optString("url") }.startsWith("https:") }.sortedByDescending { it.optInt("clickcount") }) }

    private fun show(he: Boolean = true, content: @Composable () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalHebrew provides he, LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) { androidx.compose.material3.MaterialTheme { content() } }
        }
        settle()
    }
    private fun main(he: Boolean = true, ui: TvUi? = null) = show(he) { MainScreen(state, radio, null, "", if (ui == null) act else act.copy(tv = ui)) }
    /** virtual time for the screen, real time for the work it sends to other threads */
    private fun settle(ms: Long = 1200) { repeat((ms / 100).toInt()) { compose.mainClock.advanceTimeBy(100); Thread.sleep(8); shadowOf(Looper.getMainLooper()).idle() } }
    private fun until(what: String, ok: () -> Boolean) { repeat(80) { if (ok()) return; settle(300) }; val probe = "PROBE"; state.toast(probe); settle(600); val aliveAlone = texts(probe) > 0; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); settle(600); val aliveAfterNotice = texts(probe) > 0; val okNow = ok(); val alive = "$aliveAlone, after a hand-sent notice $aliveAfterNotice, condition now $okNow"
        fail("never: $what; composition alive $alive, pages again ${state.pages.toList()}; pages ${state.pages.toList()}, player ${state.playerOpen}, memory ${state.pageMemory.keys}, loading ${state.loading.toMap()} ${state.tvLoading.toMap()}, on screen: " +
        compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher("any") { true }).fetchSemanticsNodes().flatMap { n -> n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text).orEmpty().map { it.text } + listOfNotNull(n.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.EditableText)?.text?.let { "[$it]" }) }.take(40)) }
    private fun texts(t: String, part: Boolean = true) = compose.onAllNodesWithText(t, substring = part).fetchSemanticsNodes().size
    private fun desc(d: String) = compose.onAllNodesWithContentDescription(d)
    private fun kan(s: AppState = state) = s.tvStations["IL"]!!.first { it.canon == "kan-11" }
    private fun watch(st: Radio.Status = Radio.Status.LIVE, s: Station = kan()) { radio.preview(s, st); state.tvOpen = true }

    // ================================================================ 5. search

    /** 42 Hebrew, English and misspelt queries: the site's own code answered them (src/test/node/search-site.mjs), the app must give the same, in the same order. */
    @Test fun resultsAndTheirOrderAreTheSites() {
        val s = setup(); val site = JSONObject(res("search-site.json"))
        val engine = Search.Engine(s.catalog, { s.radio.dedupe(it) }, { it })
        // the site cannot play http addresses and drops them; the phone can and keeps them, so the comparison is made without them
        val index = s.tv.parse(s.catalog, res("search-tv.m3u").lines().filter { !it.startsWith("http://") }.joinToString("\n"))
        fun JSONObject.ids(k: String) = getJSONArray(k).let { a -> List(a.length()) { a.getString(it) } }
        val wrong = ArrayList<String>(); var n = 0
        for (q in site.keys()) {
            val want = site.getJSONObject(q); val ask = Search.Ask(q, here = "IL"); n++
            val remote = runBlocking { (listOf(q) + Search.aliasQueries(s.catalog, q)).flatMap { s.radio.query(s.catalog, mapOf("name" to it), "clicks", 0, 80) } }
            val got = engine.find(ask, mapOf("IL" to s.stations["IL"]!!), mapOf("IL" to s.tvStations["IL"]!!), remote, index)
            fun check(what: String, mine: List<String>, theirs: List<String>) {
                if (mine != theirs) { val i = mine.zip(theirs).indexOfFirst { it.first != it.second }.let { if (it < 0) minOf(mine.size, theirs.size) else it }
                    wrong += "\"$q\" $what: ${mine.size} against the site's ${theirs.size}, first difference at $i: ${mine.getOrNull(i)} / ${theirs.getOrNull(i)}" } }
            fun tid(x: Station) = if (x.isTv) x.id.lowercase() else x.id
            check("best", got.best.map(::tid), want.ids("best"))
            check("radio", got.radio.map { it.id }, want.ids("radio"))
            check("names", got.radio.map { it.name }, want.ids("names"))
            check("tv", got.tv.map(::tid), want.ids("tv"))
            check("near", Search.aliasNear(s.catalog, q), want.ids("near"))
        }
        assertTrue("$n queries", n >= 30)
        assertEquals("", wrong.joinToString("\n"))
    }

    /** Ten thousand channels: the first letter folds their names, the next ones only compare. */
    @Test fun aKeystrokeOverTheWorldListIsQuick() {
        val s = setup(); val base = s.tv.parse(s.catalog, res("search-tv.m3u"))
        val world = (0 until 10_000).map { i -> base[i % base.size].let { it.copy(id = it.id + "#$i") } }
        val e = Search.Engine(s.catalog, { it }, { it })
        fun ms(q: String): Long { val t = System.nanoTime(); e.find(Search.Ask(q), mapOf("IL" to s.stations["IL"]!!), mapOf("IL" to s.tvStations["IL"]!!), emptyList(), world); return (System.nanoTime() - t) / 1_000_000 }
        val first = ms("ne"); val next = listOf("new", "news", "כא", "כאן").map { ms(it) }
        println("search over ${world.size} channels: first $first ms, then $next ms (JVM)")
        assertTrue("$next", next.min() < 150)
    }

    @Test fun typingKeepsTheResultsAndRunsOffTheMainThread() {
        setup(); state.open(Page.Search()); main()
        compose.onNode(hasSetTextAction()).performTextInput("קול ברמה")
        until("best match") { texts("הכי מתאים") > 0 }
        assertTrue(texts("קול ברמה", false) > 0)
        // the next letters: what is on the page stays until the new answer is ready
        compose.onNode(hasSetTextAction()).performTextReplacement("כאן 11")
        compose.mainClock.advanceTimeBy(100)
        assertTrue("results vanished while typing", texts("הכי מתאים") > 0)
        until("the new answer") { compose.onAllNodesWithText("כאן 11", substring = false).fetchSemanticsNodes().size > 1 }
        compose.onAllNodesWithText("כאן 11", substring = false)[1].performClick(); settle(300)
        assertEquals("kan-11", played.last().canon)
        // below two letters the ideas come back
        compose.onNode(hasSetTextAction()).performTextReplacement("כ"); settle(600)
        assertTrue(texts("רעיונות") > 0)
    }

    @Test fun nothingFoundOffersCloseNamesAndPopularStations() {
        setup(); state.open(Page.Search("קול ברמע")); main()
        until("no results") { texts("לא מצאנו שידור בשם") > 0 }
        assertTrue(texts("אולי התכוונתם ל") > 0); assertTrue(texts("פופולרי בישראל") > 0)
        compose.onAllNodesWithText("קול ברמה", substring = false).onFirst().performClick()
        until("the suggestion is searched") { texts("הכי מתאים") > 0 }
    }

    @Test fun aFailedSourceIsSaidOnlyWhenNothingOfItAnswered() {
        setup(); state.radio.fake = { throw java.io.IOException("down") }; state.open(Page.Search("גלגלצ")); main()
        until("best match") { texts("הכי מתאים") > 0 }; settle(900)
        assertEquals("the country's list answered", 0, texts("חלק מהחיפוש לא הצליח"))
    }

    @Test fun searchComesBackAsItWasFromAStationsDetails() {
        setup(); state.open(Page.Search()); main()
        compose.onNode(hasSetTextAction()).performTextInput("גלגלצ"); until("best match") { texts("הכי מתאים") > 0 }
        state.open(Page.Details(state.stations["IL"]!!.first { it.canon == "glglz" })); settle()
        assertTrue(texts("פרטים", false) > 0)
        state.back(); settle(); until("results again") { texts("הכי מתאים") > 0 }
        state.home(); settle(); state.open(Page.Search()); until("a new search starts empty") { texts("רעיונות") > 0 }
        assertEquals("", compose.onNode(hasSetTextAction()).fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.EditableText)?.text)
    }

    @Test fun paletteRunsTheFirstHitAndCoversTheSitesCommands() {
        setup(); state.open(Page.Palette); main()
        val field = compose.onNode(hasSetTextAction())
        for (c in listOf("הפתיעו אותי", "תפריט ההפתעות", "נחשו את השפה", "אקולייזר", "ניגון מכתובת", "קיצורי מקלדת", "שעון מעורר", "פרופילים", "חיסכון בנתונים", "הדרכון שלי", "עצירת הניגון", "אודות ואבחון")) {
            field.performTextReplacement(c); settle(200); assertTrue("$c is missing", texts(c) > 1) }
        field.performTextReplacement("ג'אז"); settle(200)
        assertTrue(texts("רדיו: ג'אז", false) == 1); assertTrue(texts("בכל השידורים") == 1)
        field.performTextReplacement("יפן"); settle(200); field.performImeAction(); settle(400)
        assertEquals("JP", state.selected?.a2); assertTrue(state.pages.isEmpty())
    }

    // ================================================================ 4. television

    private fun group(vararg f: Format) = TrackGroup("main", *f)
    private fun f(h: Int, kbps: Int) = Format.Builder().setSampleMimeType(MimeTypes.VIDEO_H264).setWidth(h * 16 / 9).setHeight(h).setAverageBitrate(kbps * 1000).build()
    private fun tracks(g: TrackGroup) = Tracks(listOf(Tracks.Group(g, true, IntArray(g.length) { C.FORMAT_HANDLED }, BooleanArray(g.length) { it == 0 })))

    @Test fun qualitySheetIsTheStreamsRealLadder() {
        val l = ladder(tracks(group(f(360, 800), f(1080, 5000), f(720, 2500), f(720, 1500))))
        assertEquals(listOf("1080p", "720p", "720p", "360p"), l.map { it.label })
        var chosen: Rung? = null
        val sheet = qualitySheet(l, l[1], 720, true) { chosen = it }
        assertEquals(listOf("אוטומטית", "1080p", "720p", "720p", "360p"), sheet.items.map { it.label }); assertEquals("5000 kbps", sheet.items[1].hint)
        assertEquals("one choice is marked", listOf(false, false, true, false, false), sheet.items.map { it.on })
        sheet.items[4].run(); assertEquals(360, chosen!!.height); assertEquals(0, chosen!!.track)
        // a backup address with another ladder: the same size, or automatic when it has none
        val other = ladder(tracks(group(f(1080, 4000), f(360, 600))))
        assertEquals(360, rungFor(other, QualityPick("t", 360, 800_000))!!.height); assertNull(rungFor(other, QualityPick("t", 720, 2_500_000)))
    }

    @Test fun oneLevelIsSaidInsteadOfAnEmptySheet() { setup(); openQuality(state, radio, true); assertNull(state.sheet); assertEquals("לשידור הזה יש רמת איכות אחת", state.toastText) }

    @Test fun zappingWalksTheListTheChannelWasStartedFrom() {
        val s = setup(); val il = s.tvStations["IL"]!!
        val mine = listOf(il[5], il[0], il[9])
        s.queue = mine; assertEquals(il[9].id, tvStep(s, il[0], 1)!!.id); assertEquals(il[5].id, tvStep(s, il[0], -1)!!.id); assertEquals("it wraps", il[5].id, tvStep(s, il[9], 1)!!.id)
        s.deadNow += il[9].id; assertEquals("what failed is passed over", il[5].id, tvStep(s, il[0], 1)!!.id)
        s.queue = emptyList(); s.deadNow.clear(); assertEquals("without a list: the country's channels", il[1].id, tvStep(s, il[0], 1)!!.id)
        // numbers are the list's numbers
        s.queue = mine; val got = ArrayList<String>()
        tvByNumber(s, il[0], 3) { got += it.id }; assertEquals(listOf(il[9].id), got)
        tvByNumber(s, il[0], 7) { got += it.id }; assertEquals(1, got.size); assertEquals("אין ערוץ מספר 7 ברשימה", s.toastText)
        lastChannel(s, radio) { fail() }; assertEquals("עוד לא היה ערוץ קודם", s.toastText)
    }

    @Test fun channelListFindsByAnyNameAndKeepsTheNumbers() {
        val s = setup(); val il = s.tvStations["IL"]!!
        assertEquals(il.indexOfFirst { it.canon == "kan-11" } + 1, channelRows(il, "kan 11").first().first)
        assertTrue(channelRows(il, "כ").isNotEmpty()); assertEquals(il.size, channelRows(il, "").size)
        val long = List(900) { i -> il[0].copy(id = "t$i", name = "ערוץ $i א", orig = "") }
        assertEquals(400, channelRows(long, "").size); assertEquals("found past the 400th", 870, channelRows(long, "869").first().first)
    }

    @Test fun regionLockedChannelsLeaveEveryListWhenHidden() {
        val s = setup(); val il = s.tvStations["IL"]!!; val locked = il[2].copy(id = "t:locked", geoBlocked = true); s.tvStations["IL"] = il + locked
        assertTrue(tvQueue(s, il[0]).any { it.id == "t:locked" }); s.settings.hideGeo = true
        assertFalse(tvQueue(s, il[0]).any { it.id == "t:locked" }); s.settings.hideGeo = false
    }

    @Test fun swipesButtonsAndTheListChangeChannel() {
        for (he in listOf(true)) {
            setup(he); val il = state.tvStations["IL"]!!; state.queue = il.take(6); watch(s = il[0]); main(he)
            // the picture is the top 16:9 of the screen
            fun swipe(dx: Float, dy: Float = 0f) { compose.onRoot().performTouchInput { val c = Offset(width / 2f, width * 9f / 32); down(c + Offset(-dx / 2, -dy / 2)); repeat(8) { moveBy(Offset(dx / 8, dy / 8)) }; up() }; settle(300) }
            swipe(-500f); assertEquals("left is the next channel, as on the site", il[1].id, played.last().id)
            swipe(500f); assertEquals(il[0].id, played.last().id)
            desc("הערוץ הבא ברשימה").onFirst().performClick(); settle(300); assertEquals(il[1].id, played.last().id)
            compose.onAllNodesWithText(il[3].name, substring = false).onLast().performClick(); settle(300); assertEquals(il[3].id, played.last().id)
            swipe(0f, 420f); assertEquals("down closes", 1, closed)
        }
    }

    @Test fun controlsFadeWhilePlayingAndComeBackWhenPaused() {
        setup(); watch(); main(); val next = "הערוץ הבא ברשימה"
        settle(600); assertEquals(1, desc(next).fetchSemanticsNodes().size)
        settle(4500); assertEquals("faded", 0, desc(next).fetchSemanticsNodes().size); assertTrue("the ✕ stays", desc("סגירת הטלוויזיה").fetchSemanticsNodes().isNotEmpty())
        radio.preview(kan(), Radio.Status.PAUSED); settle(600)
        assertTrue("paused from outside: the big play button is there", desc("ניגון").fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun aBlockedChannelSaysSoAndOffersTheNextOne() {
        setup(); val il = state.tvStations["IL"]!!; state.queue = il.take(4); watch(Radio.Status.BLOCKED, il[0]); state.deadNow += il[1].id; main()
        assertTrue(texts("הערוץ חוסם צפייה מחוץ לאזור השידור שלו") > 0)
        compose.onNodeWithText("לערוץ הבא").performClick(); settle(300)
        assertEquals("the next one that did not fail", il[2].id, played.last().id)
        radio.preview(il[2], Radio.Status.DEAD); settle(400); assertTrue(texts("הערוץ לא משדר כרגע") > 0)
        radio.preview(il[2], Radio.Status.CONNECTING); settle(400); assertTrue(texts("מתחבר לשידור") > 0)
    }

    @Test fun touchLockCoversTheWholeScreenUntilHeld() {
        setup(); val il = state.tvStations["IL"]!!; state.queue = il.take(6); watch(s = il[0]); main()
        desc("עוד פעולות").onFirst().performClick(); settle(400)
        compose.onNodeWithText("נעילת מסך נגד נגיעות").performScrollTo().performClick(); settle(400)
        val before = played.size
        compose.onAllNodesWithText(il[3].name, substring = false).onLast().performTouchInput { down(center); up() }; settle(300)
        assertEquals("a touch on the list goes nowhere", before, played.size)
        fun hold(ms: Long) { desc("לחיצה ארוכה לשחרור הנעילה").onFirst().performTouchInput { down(center) }; compose.mainClock.advanceTimeBy(ms); desc("לחיצה ארוכה לשחרור הנעילה").let { n -> if (n.fetchSemanticsNodes().isNotEmpty()) n.onFirst().performTouchInput { up() } }; settle(300) }
        hold(600); assertTrue("too short", desc("לחיצה ארוכה לשחרור הנעילה").fetchSemanticsNodes().isNotEmpty())
        hold(1300); assertTrue(desc("לחיצה ארוכה לשחרור הנעילה").fetchSemanticsNodes().isEmpty())
    }

    @Test fun everySourceOfAChannelIsOffered() {
        val s = setup()
        s.tv.fake = { p -> "#EXTM3U\n" + (if (p == "index.m3u") listOf("1080p" to "a", "720p" to "b", "480p" to "c") else listOf("720p" to "b")).joinToString("\n") { (q, u) ->
            "#EXTINF:-1 tvg-id=\"X.il@HD\" group-title=\"News\",X ($q)${if (u == "c") " [Geo-blocked]" else ""}\nhttps://x/$u.m3u8" } + "\n#EXTINF:-1 tvg-id=\"XY.il\",XY (720p)\nhttps://x/other.m3u8\n" }
        val l = runBlocking { s.tv.sources(s.catalog, kan(s).copy(ch = "X.il", url = "https://x/a.m3u8", alts = emptyList())) }
        assertEquals(listOf("https://x/b.m3u8" to "720p", "https://x/c.m3u8" to "480p"), l.map { it.url to it.quality }); assertTrue(l[1].geoBlocked)
    }

    @Test fun liveMeansTheStreamsOwnLiveEdge() { assertFalse(behindLive(60_000, 41_000)); assertTrue(behindLive(90_000, 60_000)); assertFalse(behindLive(C.TIME_UNSET, 0)) }

    @Test fun floatingWindowGoesToTheNearestCorner() {
        for (from in listOf("tl", "tr", "bl", "br")) assertEquals("a nudge returns", from, cornerAfter(from, 20f, -15f, 228f, 390f, 700f))
        assertEquals("tr", cornerAfter("bl", 200f, -500f, 228f, 390f, 700f)); assertEquals("bl", cornerAfter("tr", -200f, 500f, 228f, 390f, 700f)); assertEquals("tl", cornerAfter("bl", 0f, -500f, 228f, 390f, 700f))
    }
    @Test fun floatingWindowInHebrew() = floating(true)
    @Test fun floatingWindowInEnglish() = floating(false)
    private fun floating(he: Boolean) {
        setup(he); state.settings.miniCorner = "bl"; state.settings.miniSize = "m"; watch(); state.tvMini = true; state.open(Page.WorldClock); main(he)
        val open = if (he) "הגדלת הנגן" else "Open the TV"
        fun box() = compose.onNodeWithContentDescription(open).fetchSemanticsNode().boundsInRoot
        val w = compose.onRoot().fetchSemanticsNode().size
        assertTrue("bottom left in both languages: ${box()}", box().center.x < w.width / 2 && box().center.y > w.height / 2)
        val m = box().width
        compose.onNodeWithContentDescription(open).performTouchInput { down(center); repeat(10) { moveBy(Offset(60f, -130f)) }; up() }; settle(300);
        assertEquals("tr", state.settings.miniCorner); assertTrue("${box()}", box().center.x > w.width / 2 && box().center.y < w.height / 2)
        state.settings.miniSize = "l"; settle(200); assertTrue(box().width > m); state.settings.miniSize = "s"; settle(200); assertTrue(box().width < m)
        compose.onNodeWithContentDescription(open).performClick(); settle(300); assertFalse("a tap opens the TV", state.tvMini)
        // over the bare globe it keeps clear of the country's name and buttons: under the top bar, whatever the remembered corner
        state.settings.miniSize = "m"; state.settings.miniCorner = "bl"; state.home(); state.tvMini = true; settle(400)
        assertTrue("on home it sits at the top: ${box()}", box().center.y < w.height / 2); assertEquals("and the choice is kept", "bl", state.settings.miniCorner)
    }

    @Test fun multiViewHoldsFourAndKeepsTheSoundWhereItWas() {
        setup(); val il = state.tvStations["IL"]!!; state.multiPool = il; state.multiView.add(il[0]); radio.preview(il[0], Radio.Status.LIVE); state.multiOpen = true; main()
        assertEquals("the main player is stopped", 1, closed)
        repeat(3) { i -> compose.onNodeWithText("הוספת ערוץ").performClick(); settle(300)
            assertTrue("not offered twice", state.sheet!!.items.none { it.label == il[0].name }); assertTrue(state.sheet!!.items.size <= 40)
            state.sheet!!.items.first { it.label == il[i + 1].name }.run(); state.sheet = null; settle(300) }
        assertEquals(4, state.multiView.size); assertEquals("four is the limit", 0, texts("הוספת ערוץ"))
        // all four share the screen, two by two
        val b = (0..3).map { desc(il[it].name).onFirst().fetchSemanticsNode().boundsInRoot }
        assertEquals(2, b.map { it.top }.distinct().size); assertEquals(2, b.map { it.left }.distinct().size)
        desc("הסרת ${il[1].name}").onFirst().performClick(); settle(300); assertEquals(3, state.multiView.size)
        repeat(3) { desc("הסרת ${state.multiView[0].name}").onFirst().performClick(); settle(200) }
        assertFalse("removing the last one closes it", state.multiOpen)
    }

    // ================================================================ 6. discover and lists

    @Test fun pagesAreCountedInTheDirectorysRecords() {
        val s = setup(); val asked = ArrayList<String>()
        // a page of 100 records of 40 stations: more must follow, from record 100
        s.radio.fake = { p -> asked += p; val off = p.substringAfter("offset=").substringBefore('&').toInt()
            JSONArray((0 until if (off < 200) 100 else 30).map { i -> JSONObject().put("stationuuid", "u${off + i}").put("name", "Station ${off / 100}-${i % 40}").put("url", "https://x/${off / 100}/${i % 40}").put("countrycode", "GB") }).toString() }
        val a = runBlocking { s.lists.load(s.catalog, ListDef("tag", "rock"), "votes", 0, false) }
        assertEquals(40, a.items.size); assertTrue(a.more); assertEquals(100, a.next); assertTrue("order=votes" in asked[0] && "limit=100" in asked[0])
        assertFalse(runBlocking { s.lists.load(s.catalog, ListDef("tag", "rock"), "", 200, false) }.more)
        // a mood survives one genre failing
        s.radio.fake = { p -> if ("tag=ambient" in p) throw java.io.IOException() else JSONArray().put(JSONObject().put("stationuuid", p).put("name", "One " + p.hashCode()).put("url", "https://x/" + p.hashCode())).toString() }
        assertEquals(2, runBlocking { s.lists.load(s.catalog, ListDef("mood", "calm"), "", 0, false) }.items.size)
    }

    @Test fun listFiltersMatchAsTheSiteDoes() {
        val s = setup(); val l = s.stations["IL"]!!
        assertEquals("sounds like it counts", true, narrow(listOf(l[0].copy(name = "Kol Barama", orig = "")), "קול ברמה", "", "").isNotEmpty())
        assertTrue(narrow(l, "", "hq", "").all { it.bitrate >= 192 }); assertTrue(narrow(l, "", "aac", "").all { it.codec.contains("AAC") })
        val tv = s.tvStations["IL"]!!; assertTrue(narrow(tv, "", "hd", "news").let { x -> x.isNotEmpty() && x.all { it.group == "news" && it.quality.dropLast(1).toInt() >= 720 } })
    }

    @Test fun listPageFiltersSavesUnderANameAndRemembers() {
        setup(); state.open(Page.List(ListDef("ct", "IL"))); main(); until("the channels") { texts(kan().name) > 0 }
        // the tools row starts at the right in Hebrew: drag it right to see more
        fun tool(t: String) { for (i in 0 until 12) { if (texts(t) > 0) return; compose.onAllNodes(hasScrollToNodeAction()).onFirst().performTouchInput { swipe(Offset(width * .2f, height / 2f), Offset(width * .7f, height / 2f), 300) }; settle(400) }; fail("no tool $t") }
        val all = state.tvStations["IL"]!!.size; tool("פריטים"); assertEquals(1, texts("$all פריטים", false))
        compose.onNode(hasSetTextAction()).performTextInput("כאן"); settle(500)
        assertEquals(0, texts("$all פריטים", false))
        // details and back: the text and the items are still there
        state.open(Page.Details(kan())); until("the details") { texts("פרטים", false) > 0 }; state.back(); until("the list again") { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size == 1 }
        compose.onNode(hasSetTextAction()).assertTextEquals("כאן")
        tool("שמירה כאוסף"); compose.onNodeWithContentDescription("שמירה כאוסף").performClick(); settle(300)
        assertEquals("the name is asked, the list's title offered", "טלוויזיה מישראל", state.prompt!!.initial)
        state.prompt!!.onOk("ערוצי כאן"); assertEquals("ערוצי כאן", state.library.collections.last().name); assertTrue(state.library.collections.last().items.size < all)
        state.settings.listView = "cards"
    }

    @Test fun theOldestOfThirtyPinsMakesRoom() { val s = setup(); repeat(31) { s.library.togglePinList(ListDef("q", "x$it")) }; assertEquals(30, s.library.pins.size); assertFalse(s.library.isPinned(ListDef("q", "x0"))); assertTrue(s.library.isPinned(ListDef("q", "x30"))) }

    @Test @Config(qualifiers = "w384dp-h832dp-xxhdpi") fun browseHubHasThreeTilesAcross() {
        setup(); state.open(Page.Discover); main()
        val b = listOf("מאזינים עכשיו", "הכי מושמעות", "חדשות במאגר").map { compose.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot }
        assertEquals("one row of three", 1, b.map { it.top }.distinct().size)
    }

    /** Explore mode is about turning the globe: the page over it must let it be seen. */
    @Test fun exploreModeShowsTheGlobe() {
        setup(); state.open(Page.Explore); main()
        compose.onRoot().captureRoboImage("build/screens/he-explore.png")
        val img = android.graphics.BitmapFactory.decodeFile("build/screens/he-explore.png")
        val colours = (0 until 40).map { img.getPixel(img.width / 4 + it * img.width / 100, img.height * 2 / 5) }.distinct().size
        assertTrue("a flat page covers the globe ($colours colours)", colours > 5)
        assertEquals("the home screen's bars are away", 0, desc("הגדרות").fetchSemanticsNodes().size)
    }
}
