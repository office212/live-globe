package com.office212.liveglobe

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.office212.liveglobe.data.*
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.ui.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every important screen, one after the other in one composition, in a mix of language, theme, width, text size and
 * navigation bar that covers each value of each. Pictures go to app/build/screens/sweep/<look>/. The test fails when
 * a text of the interface is cut (names of stations may be), when something tappable sits off the screen or is too
 * small for a thumb, or when an icon button has no name for TalkBack.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xhdpi", application = android.app.Application::class)
class VisualSweepTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val proxies = listOf("http.proxyHost", "http.proxyPort", "https.proxyHost", "https.proxyPort").associateWith { System.getProperty(it) }

    /** nothing goes to the network: every request fails at once, so no picture waits for it */
    @Before fun offline() { listOf("http", "https").forEach { System.setProperty("$it.proxyHost", "127.0.0.1"); System.setProperty("$it.proxyPort", "9") } }
    @After fun reset() {
        proxies.forEach { (k, v) -> if (v == null) System.clearProperty(k) else System.setProperty(k, v) }
        scope.cancel(); Info.preset.clear(); clockNow = null; alarmEditorOpen = null; testRound = null
        LG.palette = Palettes.night; LG.accentColor = Color(0xFFFFB547); LG.accentInkColor = Color(0xFF241500); LG.motion = true
    }

    private class Look(val name: String, val he: Boolean, val theme: String, val font: Float, val buttons: Boolean, val land: Boolean = false)
    private class Scene(val name: String, val full: Boolean = false, val prep: (AppState, Radio, Actions) -> Unit)

    private fun state(he: Boolean): AppState {
        VideoPreview.stillFrames = true
        coil.Coil.setImageLoader(coil.ImageLoader.Builder(ctx).components { add(coil.decode.SvgDecoder.Factory()) }.dispatcher(Dispatchers.Main.immediate).allowHardware(false).build())
        val s = AppState(ctx, scope, Geo.load(ctx.assets))
        s.homeOverride = "IL"; s.hebrew = he; s.focus = s.home
        s.stations["IL"] = s.radio.build(s.catalog, "IL", JSONArray(javaClass.classLoader!!.getResource("il.json").readText()))
        s.tvStations["IL"] = s.tv.parse(s.catalog, javaClass.classLoader!!.getResource("il.m3u").readText())
        s.counts = s.catalog.countries.associate { it.a2 to 20 + it.a2.hashCode() % 300 }
        for (l in listOf("he", "en")) {
            Info.preset["cap:IL:$l"] = Capital(if (l == "he") "ירושלים" else "Jerusalem", 31.77, 35.21, "Asia/Jerusalem")
            Info.preset["wiki:IL:$l"] = Wiki(if (l == "he") "ישראל, רשמית מדינת ישראל, היא מדינה במערב אסיה, השוכנת על החוף הדרום־מזרחי של הים התיכון ועל החוף הצפוני של מפרץ אילת."
                else "Israel, officially the State of Israel, is a country in West Asia. It is situated on the southeastern shore of the Mediterranean Sea.", null, "https://en.wikipedia.org/wiki/Israel")
        }
        Info.preset["wx:IL"] = Weather(19, 2, "06:31", "16:42", listOf(Day("2026-12-22", 9, 17), Day("2026-12-23", 8, 15))); Info.preset["photo:IL"] = null
        // someone who has used the app for a week
        val lib = s.library; val radios = s.stations["IL"]!!; val tv = s.tvStations["IL"]!!
        val pick = listOf(radios.first { it.canon == "kol-barama" }, kan11(s)) + radios.filter { it.canon != null && it.canon != "kol-barama" }.take(6)
        pick.reversed().forEach { if (!lib.isFavorite(it.id)) lib.toggleFavorite(it) }
        lib.togglePin(kan11(s)); lib.setNote(pick[2], if (he) "חדשות בבוקר" else "Morning news")
        lib.newCollection(if (he) "בוקר" else "Morning", pick.take(3)); lib.newCollection(if (he) "נסיעות" else "Driving", radios.take(12)); lib.newCollection(if (he) "טלוויזיה" else "Television", tv.take(12))
        val now = System.currentTimeMillis()
        (radios.take(3) + tv.take(2)).forEachIndexed { i, st -> lib.played(st); lib.times[st.id] = now - i * 5 * 3600_000L }
        lib.saveCustom(Station("c:https://example.com/live.m3u8", if (he) "הערוץ של השכונה" else "Neighbourhood channel", "https://example.com/live.m3u8", emptyList(), "", "IL", emptyList(), "", 0, null, null, 0, 0, null, Int.MAX_VALUE, kind = "tv"))
        lib.hide(radios[8]); lib.hide(tv[5])
        listOf("IN", "US", "JP").forEach { if (it !in lib.followed) lib.toggleFollow(it) }
        lib.searched("BBC"); lib.searched("גלגלצ")
        s.stats.apply {
            radios.take(5).forEachIndexed { i, x -> items[x.id] = listOf(41_000L, 22_000L, 9_000L, 4_200L, 1_500L)[i]; names[x.id] = x.name }
            mapOf("IL" to 80_000L, "GB" to 6_000L, "FR" to 3_100L, "US" to 2_400L, "JP" to 900L).forEach { (k, v) -> countries[k] = v; passport[k] = 1L }
            mapOf("r:news" to 30_000L, "r:pop" to 21_000L, "r:jazz" to 8_000L, "tv:news" to 5_400L).forEach { (k, v) -> genres[k] = v }
            for (h in 0..23) hours[h] = (h * 370L) % 6000
            listOf("first", "h1", "h10", "c5", "tv1").forEach { badges[it] = 1L }
        }
        return s
    }
    private fun kan11(s: AppState) = s.tvStations["IL"]!!.first { it.canon == "kan-11" }
    private fun barama(s: AppState) = s.stations["IL"]!!.first { it.canon == "kol-barama" }

    private fun page(name: String, p: (AppState) -> Page, more: (AppState, Radio) -> Unit = { _, _ -> }) = Scene(name) { s, r, _ -> more(s, r); s.open(p(s)) }
    private fun sheet(name: String, f: (AppState, Actions) -> SheetSpec) = Scene(name) { s, _, a -> s.sheet = f(s, a) }

    private val scenes: List<Scene> = listOf(
        Scene("01-home") { _, _, _ -> },
        Scene("02-home-continue") { s, r, _ -> s.rememberTv(kan11(s)); r.preview(barama(s), Radio.Status.LIVE) },
        Scene("03-home-france") { s, _, _ -> s.focus = s.catalog.byA2["CF"] },
        Scene("04-rows") { s, _, _ -> s.feedOpen = true },
        Scene("05-country") { s, _, _ -> s.selected = s.catalog.byA2["IL"] },
        Scene("06-player") { s, r, _ -> r.preview(barama(s), Radio.Status.LIVE); s.playerOpen = true },
        Scene("07-player-dead") { s, r, _ -> r.preview(s.stations["IL"]!!.maxBy { it.name.length }, Radio.Status.DEAD); s.playerOpen = true },
        Scene("08-player-blocked") { s, r, _ -> r.preview(barama(s), Radio.Status.BLOCKED); s.playerOpen = true },
        Scene("10-tv") { s, r, _ -> r.preview(kan11(s), Radio.Status.LIVE); s.tvOpen = true },
        Scene("11-tv-blocked") { s, r, _ -> r.preview(kan11(s), Radio.Status.BLOCKED); s.tvOpen = true },
        Scene("12-tv-dead") { s, r, _ -> r.preview(kan11(s), Radio.Status.DEAD); s.tvOpen = true },
        Scene("13-tv-floating-list") { s, r, _ -> r.preview(kan11(s), Radio.Status.LIVE); s.tvOpen = true; s.tvMini = true; s.open(Page.List(ListDef("col", s.library.collections[1].id, s.library.collections[1].name))) },
        Scene("14-tv-floating-home") { s, r, _ -> r.preview(kan11(s), Radio.Status.LIVE); s.tvOpen = true; s.tvMini = true },
        Scene("15-tv-floating-car") { s, r, _ -> r.preview(kan11(s), Radio.Status.LIVE); s.tvOpen = true; s.tvMini = true; s.open(Page.Car) },
        page("20-search", { Page.Search() }), page("21-search-results", { Page.Search("כאן") }), page("22-search-none", { Page.Search("qwxzz") }),
        page("23-countries", { Page.Countries() }), page("24-discover", { Page.Discover }),
        page("25-list-cards", { s -> Page.List(ListDef("col", s.library.collections[1].id, s.library.collections[1].name)) }) { s, r -> s.settings.listView = "cards"; r.preview(s.stations["IL"]!![1], Radio.Status.LIVE) },
        page("26-list-rows", { s -> Page.List(ListDef("col", s.library.collections[1].id, s.library.collections[1].name)) }) { s, r -> s.settings.listView = "list"; r.preview(s.stations["IL"]!![1], Radio.Status.LIVE) },
        page("27-list-large-tv", { s -> Page.List(ListDef("col", s.library.collections[0].id.let { _ -> s.library.collections.first { c -> c.items.size == 12 && c.items[0].isTv }.id }, "TV")) }) { s, _ -> s.settings.listView = "large" },
        page("28-list-failed", { Page.List(ListDef("tag", "jazz")) }),
        page("30-lib-favourites", { Page.Library(0) }), page("31-lib-collections", { Page.Library(1) }), page("32-lib-history", { Page.Library(2) }),
        page("33-lib-mine", { Page.Library(3) }), page("34-lib-hidden", { Page.Library(4) }),
        page("35-collection", { s -> Page.Collection(s.library.collections[0].id) }), page("36-details", { s -> Page.Details(barama(s)) }),
        page("37-add", { Page.AddStation() }), page("38-transfer", { Page.Transfer }),
        Scene("40-settings", full = true) { s, _, _ -> s.settingsGroup = ""; s.open(Page.Settings) },
        page("41-equaliser-on", { Page.Equalizer }) { s, _ -> s.settings.fx = true; s.settings.eqPreset = "rock"; s.settings.eq = "5,2,-2,3,5" },
        page("42-equaliser-off", { Page.Equalizer }),
        page("43-stats", { Page.Stats }), page("44-passport", { Page.Passport }),
        page("45-game", { Page.Game }) { s, r -> val st = barama(s); testRound = GameRound(st, listOf("GR", "IL", "BR", "JP"), "IL"); r.preview(st.copy(id = "g:" + st.id, name = if (s.hebrew) "תחנה מסתורית" else "Mystery station", logo = "", cc = ""), Radio.Status.LIVE) },
        page("46-alarms", { Page.Alarms }) { s, _ -> val a = Alarms(ctx); a.list.toList().forEach { a.delete(it) }; a.add("07:00", barama(s), "", true); a.add("13:00", kan11(s), if (s.hebrew) "החדשות" else "The news", false) },
        page("47-alarm-new", { Page.Alarms }) { s, r -> alarmEditorOpen = "reminder"; r.preview(barama(s), Radio.Status.LIVE) },
        page("48-profiles", { Page.Profiles }), page("49-world-clock", { Page.WorldClock }),
        page("50-car", { Page.Car }) { s, r -> r.preview(barama(s), Radio.Status.LIVE) },
        page("51-night-clock", { Page.NightClock }) { s, r -> clockNow = 1_797_889_320_000L; r.preview(barama(s), Radio.Status.LIVE) },
        page("52-onboarding", { Page.Onboarding }), page("53-about", { Page.About }), page("54-whats-new", { Page.WhatsNew }), page("55-shortcuts", { Page.Shortcuts }),
        page("56-palette", { Page.Palette }), page("57-home-editor", { Page.HomeEditor }), page("58-near-me", { Page.NearMe }), page("59-explore", { Page.Explore }) { s, r -> r.preview(barama(s), Radio.Status.LIVE) },
        sheet("60-item-sheet") { s, a -> itemSheet(s, a, barama(s), s.hebrew) }, sheet("61-sleep-sheet") { s, _ -> s.sleepUntil = System.currentTimeMillis() + 12 * 60_000; sleepSheet(s, s.hebrew) },
        sheet("62-noise-sheet") { s, _ -> noiseSheet(s, s.hebrew) }, sheet("63-more-sheet") { s, a -> moreSheet(s, a, s.hebrew) }, sheet("64-globe-sheet") { s, a -> globeSheet(s, a, s.hebrew) },
        sheet("65-surprise-sheet") { s, a -> surpriseSheet(s, a, s.hebrew) },
        sheet("66-picture-sheet") { s, _ -> pictureSheet(s, s.hebrew) }, sheet("67-time-sheet") { s, a -> timeSheet(s, a, s.hebrew) },
        Scene("68-prompt") { s, _, _ -> s.prompt = PromptSpec(if (s.hebrew) "שם האוסף" else "Collection name", if (s.hebrew) "למשל: בוקר, נסיעות, ילדים" else "e.g. morning, driving, kids", "", false) {} },
        Scene("69-qr") { s, _, _ -> s.qr = barama(s) },
        Scene("70-kids") { s, r, _ -> s.settings.kids = true; r.preview(barama(s), Radio.Status.LIVE) },
        Scene("71-offline-toast") { s, r, _ -> s.online = false; r.preview(barama(s), Radio.Status.RETRY); s.toastText = if (s.hebrew) "התחנה הוסתרה מהרשימות" else "The station is hidden from lists"; s.toastAction = (if (s.hebrew) "ביטול" else "Undo") to {} },
        Scene("72-tour-heat") { s, _, _ -> s.touring = true; s.tourLeft = 24; s.settings.colouring = "heat" },
        page("73-licences", { Page.Licenses }), page("74-licence-text", { Page.License("Public Suffix List") }),
    )
    private val landScenes: List<Scene> = listOf(
        Scene("80-tv-full") { s, r, _ -> r.preview(kan11(s), Radio.Status.LIVE); s.tvOpen = true; s.tvFull = true },
        Scene("81-tv-full-drawer") { s, r, _ -> r.preview(kan11(s), Radio.Status.LIVE); s.tvOpen = true; s.tvFull = true; s.tvDrawer = true },
        Scene("82-tv-full-blocked") { s, r, _ -> r.preview(kan11(s), Radio.Status.BLOCKED); s.tvOpen = true; s.tvFull = true },
        Scene("83-home") { s, _, _ -> s.rememberTv(kan11(s)) },
        Scene("84-player") { s, r, _ -> r.preview(barama(s), Radio.Status.LIVE); s.playerOpen = true },
        page("85-car", { Page.Car }) { s, r -> r.preview(barama(s), Radio.Status.LIVE) },
        page("86-night-clock", { Page.NightClock }) { s, r -> clockNow = 1_797_889_320_000L; r.preview(barama(s), Radio.Status.LIVE) },
        sheet("87-sleep-sheet") { s, _ -> sleepSheet(s, s.hebrew) },
        Scene("88-country") { s, _, _ -> s.selected = s.catalog.byA2["IL"] },
    )

    private fun clean(s: AppState, r: Radio) {
        s.pages.clear(); s.playerOpen = false; s.tvOpen = false; s.tvMini = false; s.tvFull = false; s.tvDrawer = false; s.feedOpen = false; s.sheet = null; s.prompt = null; s.qr = null
        s.selected = null; s.focus = s.home; s.toastText = null; s.toastAction = null; s.online = true; s.touring = false; s.sleepUntil = 0; s.netBusy = 0
        s.settings.apply { kids = false; fx = false; colouring = "plain"; listView = "cards" }
        clockNow = null; alarmEditorOpen = null; testRound = null
        r.preview(null, Radio.Status.IDLE)
    }

    private fun sweep(look: Look, list: List<Scene>) {
        val s = state(look.he); val r = Radio(ctx)
        val act = Actions({ s.select(it) }, { s.select(null) }, { r.preview(it, Radio.Status.LIVE) }, {}, {}, {}, {})
        s.settings.theme = look.theme
        applyLook(s.settings, true, null)
        val dp = ctx.resources.displayMetrics.density
        var idx by mutableIntStateOf(-1)
        var view: View? = null
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalHebrew provides look.he, LocalLayoutDirection provides if (look.he) LayoutDirection.Rtl else LayoutDirection.Ltr, LocalDensity provides Density(d.density, look.font)) {
                androidx.compose.material3.MaterialTheme {
                    view = LocalView.current
                    Box(Modifier.fillMaxSize()) {
                        if (idx >= 0) key(idx) {
                            MainScreen(s, r, null, "", act.copy(tv = TvUi(s.tvFull, false, {}, {}, {}, {})))
                        }
                    }
                }
            }
        }
        // a status bar and either the thin gesture strip or three buttons (at the side when lying down)
        val nav = ((if (look.buttons) 48 else 24) * dp).toInt(); val top = ((if (look.land) 0 else 32) * dp).toInt()
        fun insets() = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, top, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), if (look.land && look.buttons) Insets.of(0, 0, nav, 0) else Insets.of(0, 0, 0, nav)).build()
        val problems = ArrayList<String>(); val seen = HashSet<String>()
        val only = System.getenv("SWEEP")
        // the very first picture of a run needs the fonts, flags and the still of the globe loaded: draw it once for nothing
        compose.runOnUiThread { clean(s, r); idx = list.size }
        repeat(2) { compose.mainClock.advanceTimeBy(1500); compose.runOnUiThread { save(view!!, "build/screens/sweep/warm-up.png") }; compose.waitForIdle() }
        for ((i, sc) in list.withIndex()) {
            if (only != null && only.split(',').none { sc.name.startsWith(it) }) continue
            compose.runOnUiThread { clean(s, r); sc.prep(s, r, act); idx = i }
            compose.mainClock.advanceTimeByFrame()
            compose.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(view!!, insets()) }
            compose.mainClock.advanceTimeBy(1500)
            compose.waitForIdle()
            compose.onAllNodes(isRoot()).fetchSemanticsNodes().firstOrNull()?.let { problems += check(it, s).filter { p -> seen.add(p) }.map { p -> sc.name + ": " + p } }
            compose.runOnUiThread { save(view!!, "build/screens/sweep/${look.name}/${sc.name}.png") }
        }
        java.io.File("build/screens/sweep").mkdirs()
        java.io.File("build/screens/sweep/${look.name}.txt").writeText(problems.joinToString("\n"))
        assertTrue("${look.name}:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private fun save(v: View, path: String) {
        val k = 0.6f
        val b = android.graphics.Bitmap.createBitmap((v.width * k).toInt(), (v.height * k).toInt(), android.graphics.Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(b).apply { scale(k, k) })
        java.io.File(path).apply { parentFile!!.mkdirs() }.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        b.recycle()
    }

    /** what a person would call broken: cut words, buttons off the screen or too small, buttons without a name */
    private fun check(root: SemanticsNode, s: AppState): List<String> {
        val out = LinkedHashSet<String>()
        val w = root.size.width.toFloat(); val dp = ctx.resources.displayMetrics.density
        // names come from the lists and may be any length; the interface's own words may not be cut
        val data = (s.stations["IL"]!! + s.tvStations["IL"]!! + s.library.custom).flatMap { listOf(it.name, s.library.nameOf(it)) }.toSet()
        fun isData(t: String) = data.any { it.length > 1 && t.contains(it) }
        fun walk(n: SemanticsNode, sideways: Boolean, tappable: Boolean) {
            val c = n.config
            val scrolls = sideways || c.contains(SemanticsProperties.HorizontalScrollAxisRange)
            val b = n.boundsInRoot
            val onScreen = b.width > 0 && b.height > 0
            c.getOrNull(SemanticsProperties.Text)?.let { texts ->
                val res = ArrayList<TextLayoutResult>(); c.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(res)
                val t = texts.joinToString(" ") { it.text }
                val l = res.firstOrNull()
                if (l != null && onScreen && t.isNotBlank() && !isData(t) && cut(l)) out += "cut text \"$t\""
                // squeezed by its parent, letters broken one under the other
                if (l != null && onScreen && !isData(t)) {
                    for (i in 0 until l.lineCount - 1) { val e = l.getLineEnd(i); if (e in 1 until t.length && t[e - 1].isLetter() && t[e].isLetter()) { out += "word broken across lines \"$t\""; break } }
                }
            }
            val click = c.contains(SemanticsActions.OnClick)
            if (click && onScreen) {
                val label = (c.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: "") + allText(n) + (c.getOrNull(SemanticsProperties.EditableText)?.text ?: "")
                if (label.isBlank() && b.width < w * .9f) out += "button without a name at ${b.left / dp},${b.top / dp} (${b.width / dp}×${b.height / dp})"
                val full = n.size
                val tb = n.touchBoundsInRoot
                if (!scrolls && (n.positionInRoot.x < -1 || n.positionInRoot.x + full.width > w + 1)) out += "off the screen \"$label\""
                if (maxOf(tb.height, b.height) < 43.5f * dp && b.height >= full.height - 1 || maxOf(tb.width, b.width) < 43.5f * dp && b.width >= full.width - 1) out += "small target \"$label\" ${(full.width / dp).toInt()}×${(full.height / dp).toInt()}"
            }
            n.children.forEach { walk(it, scrolls, tappable || click) }
        }
        walk(root, false, false)
        return out.toList()
    }
    /** hasVisualOverflow also says yes to text that merely fills its box; this asks whether letters are really lost.
     * (In a sideways scroller a Hebrew line starts at "infinity", where the numbers mean nothing.) */
    private fun cut(l: TextLayoutResult) = l.multiParagraph.didExceedMaxLines || l.getLineBottom(l.lineCount - 1) > l.size.height + 4 ||
        (0 until l.lineCount).any { l.isLineEllipsized(it) || l.getLineLeft(it) < 1e6f && l.getLineRight(it) - l.getLineLeft(it) > l.size.width + 2 }
    private fun allText(n: SemanticsNode): String = (n.config.getOrNull(SemanticsProperties.Text)?.joinToString { it.text } ?: "") + n.children.joinToString("") { allText(it) + (it.config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString() ?: "") }

    /** A tap on an empty place of a page stays in the page: it used to reach the home screen's buttons underneath. */
    @Test fun tapsDoNotFallThroughAPage() {
        val s = state(true); val r = Radio(ctx); var opened = 0
        val act = Actions({ opened++ }, {}, { opened++ }, { opened++ }, { opened++ }, { opened++ }, {}, tv = TvUi(false, false, {}, {}, {}, {}))
        s.open(Page.Alarms); compose.mainClock.autoAdvance = false
        compose.setContent { CompositionLocalProvider(LocalHebrew provides true, LocalLayoutDirection provides LayoutDirection.Rtl) { androidx.compose.material3.MaterialTheme { MainScreen(s, r, null, "", act) } } }
        compose.mainClock.advanceTimeBy(1500)
        compose.onAllNodes(isRoot())[0].performTouchInput {
            // the empty end of the page's title row lies over the home screen's gear and magnifier
            click(androidx.compose.ui.geometry.Offset(width * .07f, height * .035f)); click(androidx.compose.ui.geometry.Offset(width * .18f, height * .035f))
            var y = height * .5f; while (y < height * .92f) { click(androidx.compose.ui.geometry.Offset(width * .75f, y)); click(androidx.compose.ui.geometry.Offset(width * .3f, y)); y += height * .02f } }
        compose.mainClock.advanceTimeBy(500)
        org.junit.Assert.assertEquals(0, opened); assertTrue("${s.pages.toList()}", s.pages.toList() == listOf(Page.Alarms) && s.sheet == null && !s.feedOpen)
    }

    @Test fun hebrewNight() = sweep(Look("he-night-412", true, "night", 1f, false), scenes)
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun englishLight() = sweep(Look("en-light-360", false, "light", 1f, true), scenes)
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun hebrewLightHuge() = sweep(Look("he-light-360-huge", true, "light", 1.3f, true), scenes)
    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun englishNightHuge() = sweep(Look("en-night-360-huge", false, "night", 1.3f, false), scenes)
    @Test @Config(qualifiers = "w915dp-h412dp-land-xhdpi") fun hebrewSideways() = sweep(Look("he-land", true, "night", 1f, true, land = true), landScenes)
    @Test @Config(qualifiers = "w740dp-h360dp-land-xhdpi") fun englishSidewaysHuge() = sweep(Look("en-land-huge", false, "light", 1.3f, false, land = true), landScenes)
}
