package com.office212.liveglobe

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.office212.liveglobe.data.*
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.ui.*
import kotlinx.coroutines.MainScope
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home, country and radio player against the website, by behaviour: tap the control, check what became of it (web-inventory.md sections 1 to 3). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class ParityHomeTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createComposeRule()
    @After fun reset() { Info.preset.clear() }

    private lateinit var state: AppState
    private lateinit var radio: Radio
    private val played = ArrayList<Station>()
    private fun ctx() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private fun start(prep: () -> Unit = {}): Actions {
        val ctx = ctx()
        VideoPreview.stillFrames = true
        state = AppState(ctx, MainScope(), Geo.load(ctx.assets))
        state.homeOverride = "IL"; state.hebrew = true; state.focus = state.home
        state.counts = mapOf("IL" to 143, "US" to 6543, "FR" to 2100, "JP" to 300)
        state.stations["IL"] = state.radio.build(state.catalog, "IL", JSONArray(javaClass.classLoader!!.getResource("il.json").readText()))
        state.tvStations["IL"] = state.tv.parse(state.catalog, javaClass.classLoader!!.getResource("il.m3u").readText())
        for (c in listOf("IL", "FR", "US", "JP")) { Info.preset["wx:$c"] = null; Info.preset["wiki:$c:he"] = null; Info.preset["photo:$c"] = null }
        radio = Radio(ctx)
        val act = Actions({ state.select(it) }, { state.select(null) }, { played += it; radio.preview(it, Radio.Status.LIVE) }, {}, {}, {}, {}, tv = TvUi(false, false, {}, {}, {}, {}))
        prep()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalHebrew provides true, LocalLayoutDirection provides LayoutDirection.Rtl) {
                androidx.compose.material3.MaterialTheme { MainScreen(state, radio, null, "", act) }
            }
        }
        go(1500)
        return act
    }
    private fun go(ms: Long = 800) { compose.runOnIdle { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }; compose.mainClock.advanceTimeBy(ms); compose.runOnIdle {} }
    /** the last node with this text or description: the one drawn on top */
    private fun top(m: SemanticsMatcher) = compose.onAllNodes(m).let { n -> n[n.fetchSemanticsNodes().size - 1] }
    private fun tap(label: String) { top(hasText(label) or hasContentDescription(label)).performClick(); go() }
    private fun il() = state.catalog.byA2["IL"]!!
    private fun st(id: String, name: String = id, cc: String = "IL", tv: Boolean = false, geo: Boolean = false, tags: List<String> = emptyList()) =
        Station(id, name, "https://x.test/$id", emptyList(), "", cc, tags, "MP3", 128, null, null, 5, 1, null, Int.MAX_VALUE, kind = if (tv) "tv" else "radio", geoBlocked = geo)

    @Test fun longPressOpensTheItemSheet() {
        start { state.rowCache["ct-IL"] = emptyList(); state.library.played(st("r:a", "אאא")); state.feedOpen = true }
        top(hasContentDescription("אאא")).performTouchInput { down(center); advanceEventTime(1200); }
        go(1200)
        compose.onRoot().performTouchInput { up() } // the menu is open: what is behind it is not in the tree
        go()
        assertEquals("אאא", state.sheet?.title)
        assertTrue("a long press must not also play", played.isEmpty())
    }

    @Test fun equaliserFromThePlayerIsSeen() {
        start { radio.preview(st("r:a", "אאא"), Radio.Status.LIVE); state.playerOpen = true }
        top(hasText("אקולייזר")).performScrollTo(); go()
        tap("אקולייזר")
        assertTrue(state.pages.last() is Page.Equalizer)
        assertFalse("the player still covers the page", state.playerOpen)
        state.back(); go()
        assertTrue("back returns to the player", state.playerOpen)
    }

    private fun dump() = compose.onAllNodes(isRoot() or hasText("", substring = true)).fetchSemanticsNodes().mapNotNull { n -> n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }?.joinToString { it.text } }.toString()
    private fun seen(text: String) = compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

    // ---------- W3, W66: the type filter works inside "mine" rows too ----------
    @Test fun filterPicksInsideMixedRows() {
        start { state.library.played(st("t:x", "ערוץ אחד", tv = true)); state.library.played(st("r:b", "רדיו אחד")); state.rowCache["cr-IL"] = emptyList(); state.rowCache["ct-IL"] = emptyList(); state.feedOpen = true }
        assertTrue(seen("ערוץ אחד") && seen("רדיו אחד"))
        tap("טלוויזיה")
        assertEquals("tv", state.settings.filter)
        assertTrue(seen("ערוץ אחד")); assertFalse(seen("רדיו אחד"))
        tap("רדיו")
        assertFalse(seen("ערוץ אחד")); assertTrue(seen("רדיו אחד"))
        state.settings.filter = "all"
    }

    // ---------- W19: counts ----------
    @Test fun heroCountsHaveThousandsAndNeverLieWhileLoading() {
        start { state.focus = state.catalog.byA2["US"]; state.tvStations["US"] = emptyList() }
        assertTrue(seen("6,543 תחנות רדיו בשידור חי"))
        // a country without numbers says what to do
        state.focus = state.catalog.byA2["NU"]; state.tvStations["NU"] = emptyList(); go(1500)
        assertTrue(dump(), seen("סובבו את הגלובוס ולחצו על מדינה"))
        // while the channels load the line does not claim there are none
        state.focus = state.catalog.byA2["FR"]; go(500)
        assertTrue(dump(), seen("ערוצי טלוויזיה ו־2,100 תחנות רדיו"))
    }
    @Test fun countOfABigCountryIsTheDirectorysNumber() {
        start { state.stations["US"] = List(480) { st("r:u$it", cc = "US") } }
        assertEquals(6543, state.count("US"))
        assertEquals(state.stations["IL"]!!.size, state.count("IL"))
    }

    // ---------- W17, W74: the time-of-day row speaks of the same part of the day as the greeting ----------
    @Test fun moodOfTheHourIsTheSites() {
        fun site(h: Int) = if (h < 5 || h >= 21) "night" else if (h < 11) "morning" else if (h < 16) "energy" else "calm"
        for (h in 0..23) assertEquals("hour $h", site(h), Browse.moodForHour(h))
    }

    // ---------- W30: a tap on a light ----------
    @Test fun tapOnALightPlaysAmongItsCountrysLights() {
        start()
        val s = state.stations["IL"]!!.first { it.canon == null }
        var got: Station? = null
        state.tapLight(s.id) { got = it }
        assertEquals(s, got); assertEquals("IL", state.selected?.a2)
        assertTrue(state.queue.size > 1 && state.queue.all { it.cc == "IL" })
        assertTrue(state.toastText!!.contains(s.name) && state.toastText!!.startsWith("\uD83C\uDDEE\uD83C\uDDF1"))
    }

    // ---------- W37, W38: the marker and the arc ----------
    @Test fun whatPlaysIsMarkedOnTheGlobeWhereverItCameFrom() {
        start { state.settings.homeCc = "IL" }
        var scene: com.office212.liveglobe.globe.Scene? = null
        // the markers are worked out off the main thread: wait for the scene that shows what was just set
        var n = 0; state.onScene = { scene = it; n++ }
        fun playing(st: com.office212.liveglobe.data.Station?, live: Boolean) { val was = n; state.nowPlaying(st, live)
            repeat(200) { if (n > was && scene!!.playingLive == live && (scene!!.playingId == st?.id)) return; Thread.sleep(10); go(20) }; fail("no scene for ${st?.id}: $n $was ${scene?.playingId}") }
        val jp = st("r:jp", cc = "JP")
        playing(jp, true)
        val dot = scene!!.lights.single { it.id == "r:jp" }
        assertEquals(state.catalog.byA2["JP"]!!.lat, dot.lat, 0.01)
        assertNotNull("arc from home", scene!!.arcTo); assertTrue(scene!!.playingLive)
        playing(jp, false)
        assertNull("no arc while paused", scene!!.arcTo); assertFalse(scene!!.playingLive)
        playing(state.tvStations["IL"]!![0], true)
        assertTrue("TV is marked too", scene!!.lights.any { it.id == state.tvStations["IL"]!![0].id })
        playing(null, false); assertTrue(scene!!.lights.isEmpty())
        state.settings.homeCc = ""
    }

    // ---------- a country's stations by category or as one list ----------
    @Test fun countryByCategoryOrAsAList() {
        start { state.settings.byCategory = false; state.select(il()) }
        fun head(k: String) = hasContentDescription(com.office212.liveglobe.data.Groups.name(k, true) + ", ", substring = true)
        assertTrue("the list comes first, with its known channels", seen("בטלוויזיה"))
        tap("קטגוריות")
        assertTrue(state.settings.byCategory); assertFalse(seen("בטלוויזיה"))
        shot("cat-closed")
        top(hasScrollToNodeAction()).performScrollToNode(head("tv:sports")); go(); top(head("tv:sports")).performClick(); go()
        shot("cat-open")
        val inside = com.office212.liveglobe.data.Groups.sections(state.tvStations["IL"]!!).first { it.key == "tv:sports" }.items
        top(hasContentDescription(inside[0].name)).performClick(); go()
        assertEquals(inside[0].id, played.single().id)
        assertEquals("next and previous keep to the category", inside.map { it.id }, state.queue.map { it.id })
        state.tvOpen = false; go()
        tap("רדיו"); shot("cat-radio")
        // the TV player's own list: one category at a time, numbered as in the whole list
        state.queue = state.tvStations["IL"]!!; radio.preview(state.queue[0], Radio.Status.LIVE); state.tvOpen = true; go(); shot("cat-tv")
        state.tvOpen = false; go()
        tap("רשימה"); assertFalse(state.settings.byCategory)
    }

    /** A list opens at its top: going from a country without known stations to Israel, and from list to categories, kept the country panel in view with the stations hidden above it. */
    @Test fun anotherCountryOrViewStartsAtTheTop() {
        start { state.settings.byCategory = false; state.stations["JP"] = listOf(st("r:j", "J one", "JP")); state.select(state.catalog.byA2["JP"]!!) }
        state.select(il()); go()
        top(hasText("בטלוויזיה")).assertIsDisplayed()
        tap("קטגוריות")
        top(hasContentDescription("כללי, ", substring = true)).assertIsDisplayed()
        // stations that arrive after the sheet opened come in above the country panel, in view
        val tv = state.tvStations.remove("IL")!!; val rd = state.stations.remove("IL")!!; go()
        state.tvStations["IL"] = tv; state.stations["IL"] = rd; go()
        top(hasContentDescription("כללי, ", substring = true)).assertIsDisplayed()
    }

    @Test fun aListPageByCategory() {
        start { state.settings.byCategory = true; state.library.custom.addAll(listOf(st("r:a", "Jazz one", tags = listOf("jazz")), st("r:b", "News one", tags = listOf("news")), st("r:c", "אאא"))); state.open(Page.List(ListDef("custom"))) }
        assertTrue(seen("ג'אז, בלוז וסול")); assertTrue(seen("עוד תחנות")); shot("cat-page")
        top(hasContentDescription("חדשות ואקטואליה, 1")).performClick(); go()
        tap("News one"); assertEquals("r:b", played.single().id)
        // most of a real country's stations find a category of their own
        val il = com.office212.liveglobe.data.Groups.sections(state.stations["IL"]!!)
        println("IL radio: " + il.joinToString { "${it.key} ${it.items.size}" })
        assertTrue(il.first { it.key == "r:other" }.items.size * 2 < state.stations["IL"]!!.size)
        tap("רשימה"); assertTrue(seen("News one"))
    }

    private fun shot(n: String) = compose.onRoot().captureRoboImage("build/screens/he-$n.png")

    @Test fun onlyAPullUpwardsOpensTheRows() {
        start()
        val words = { top(hasText("עכשיו על הגלובוס")).performTouchInput { swipe(center, center + androidx.compose.ui.geometry.Offset(-600f, -260f), 500) }; go() }
        words(); assertFalse("a sideways turn that began on the words opened the rows", state.feedOpen)
        top(hasText("עכשיו על הגלובוס")).performTouchInput { swipe(center, center + androidx.compose.ui.geometry.Offset(-40f, -400f), 500) }; go()
        assertTrue(state.feedOpen)
    }

    @Test fun theGlobeRestsOnlyWhileItIsCovered() {
        val said = ArrayList<Boolean>(); start(); state.onGlobeHidden = { said += it }
        state.open(Page.Settings); go(1500); assertEquals("rests under a page", true, said.lastOrNull())
        state.back(); go(100); assertEquals("moves again at once", false, said.last())
        state.open(Page.Explore); go(1500); assertEquals("explore mode shows the globe", false, said.last())
        state.back(); go(); state.feedOpen = true; go(1500); assertEquals(true, said.last())
        state.feedOpen = false; go(100); assertEquals(false, said.last())
    }

    // ---------- W65: today's picks ----------
    @Test fun picksLeaveOutWhatIsHidden() {
        start { val tv = state.tvStations["IL"]!!; state.library.hide(tv[0]); state.rowCache["top-"] = listOf(st("r:top", "תחנה ראשונה")); state.feedOpen = true }
        val tv = state.tvStations["IL"]!!
        assertTrue(seen("בולט בישראל")); assertTrue(seen(tv[1].name)); assertTrue(seen("תחנת היום")); assertTrue(seen("מדינת היום"))
        tap("תחנה ראשונה"); assertEquals("r:top", played.last().id)
        state.library.unhide(tv[0])
    }

    // ---------- W71, W70: the country's rows ----------
    @Test fun countryRowHasTheDictionarysOwnStreams() {
        start()
        val l = state.radio.withDictionary(state.catalog, listOf(st("r:x")), "IL", "")
        assertTrue(l.first().canon != null && l.any { it.canon == "kol-barama" } && l.last().id == "r:x")
        assertEquals("r:x", state.radio.withDictionary(state.catalog, listOf(st("r:x")), "IL", "name").first().id)
    }
    @Test fun emptyCountryRowSaysWhichCountry() {
        start { state.focus = state.catalog.byA2["FR"]; state.rowCache["ct-FR"] = emptyList(); state.rowCache["cr-FR"] = emptyList(); state.settings.picks = false; state.feedOpen = true }
        assertTrue(seen("לא מצאנו ערוצי טלוויזיה פתוחים מצרפת.")); assertTrue(seen("לא מצאנו תחנות רדיו פתוחות מצרפת."))
        state.settings.picks = true
    }

    // ---------- W79: "עוד לגלות" ----------
    @Test fun foldedRowsOpenUnderTheirHeadingAndAreRemembered() {
        start {
            state.settings.picks = false; state.settings.homeRows = "world,tvcats"
            for (r in homeRows(state, true)) state.rowCache[r.key] = listOf(st("r:" + r.key))
            state.feedOpen = true
        }
        val rest = homeRows(state, true).size - 5
        compose.onNode(hasTestTag("feed")).performScrollToIndex(7); go()
        tap("להציג את כל $rest השורות")
        assertTrue(state.settings.allRows); assertTrue(seen("לצמצם"))
        tap("לצמצם"); assertFalse(state.settings.allRows)
        state.settings.picks = true; state.settings.homeRows = "mine,country,pins,followed,time,world,hebrew,tvcats,genres"
    }

    // ---------- W81, W83: dice and "see all" ----------
    @Test fun diceSkipsWhatFailedAndTheRowBecomesTheQueue() {
        start {
            state.settings.picks = false
            state.rowCache["ct-IL"] = emptyList(); state.rowCache["cr-IL"] = listOf(st("r:1"), st("r:2"), st("r:3")); state.deadNow += listOf("r:1", "r:3"); state.feedOpen = true
        }
        tap("משהו אקראי מהשורה")
        assertEquals("r:2", played.last().id); assertEquals(3, state.queue.size)
        state.settings.picks = true
    }

    // ---------- W89, W91, W30: the country sheet ----------
    @Test fun countrySheetPlaysWithItsListAsQueueAndLeavesOutHidden() {
        start { state.library.hide(state.tvStations["IL"]!!.first { it.canon == "kan-11" }) }
        state.select(il()); go(1500)
        assertFalse("hidden channel still offered", seen("כאן 11"))
        state.library.unhide(state.tvStations["IL"]!!.first { it.canon == "kan-11" }); go()
        tap("כאן 11")
        assertEquals("kan-11", played.last().canon)
        assertTrue(state.queue.size > 5 && state.queue.all { it.isTv })
        // a known station's chip has the item's actions behind a long press, as every card has
        top(hasContentDescription("קול ברמה")).performTouchInput { down(center); advanceEventTime(1200) }; go(1200)
        compose.onRoot().performTouchInput { up() }; go()
        assertEquals("קול ברמה", state.sheet?.title); assertEquals(1, played.size)
    }
    @Test fun chosenCountryIsRemembered() {
        start(); state.select(state.catalog.byA2["JP"])
        assertEquals("JP", state.settings.lastCc); assertEquals("JP", state.library.visited.first()); assertEquals("JP", state.focus?.a2)
        state.select(null); assertEquals("the hero names it after the sheet closes", "JP", state.focus?.a2)
    }

    // ---------- W97, W98, W99: the picker ----------
    @Test fun pickerFindsEveryCountryAsTheSite() {
        start { state.open(Page.Countries()) }
        val field = hasSetTextAction()
        fun type(q: String) { compose.onNode(field).performTextReplacement(q); go() }
        type("united"); assertTrue(seen("ארצות הברית") && seen("הממלכה המאוחדת")); assertTrue("6,543", seen("6,543"))
        type("jp"); assertTrue(seen("יפן"))
        type("NU"); assertTrue("a country without stations is there too", seen(state.catalog.byA2["NU"]!!.he))
        type("קקקק"); assertTrue(seen("לא מצאנו מדינה בשם \"קקקק\"."))
        // no cut at six matches
        assertTrue(state.catalog.countries.count { countryMatches(it, "א") } > 20)
        type(""); tap("אסיה"); type("צרפת"); assertTrue(dump(), seen("לא מצאנו מדינה בשם"))
        tap("הכול"); type("ישראל"); top(hasText("ישראל") and hasClickAction() and !hasSetTextAction()).performClick(); go()
        assertEquals("IL", state.selected?.a2); assertTrue(state.pages.isEmpty())
    }

    // ---------- W110, W111, W114: the panel ----------
    @Test fun followHasTheSitesLimitAndWords() {
        start(); val codes = listOf("US", "GB", "FR", "DE", "IT", "ES", "GR", "JP", "BR", "IN", "CA", "AU", "TR")
        for (c in codes) toggleFollow(state, state.catalog.byA2[c]!!, true)
        assertEquals(12, state.library.followed.size); assertEquals("TR", state.library.followed[0]); assertFalse("US" in state.library.followed)
        assertEquals("טורקיה במעקב: תופיע ראשונה ותקבל שורה בדף הבית", state.toastText)
        for (c in state.library.followed.toList()) toggleFollow(state, state.catalog.byA2[c]!!, true)
        assertEquals("הפסקתם לעקוב אחרי ${state.catalog.byA2["GB"]!!.he}", state.toastText)
    }

    // ---------- W119, W130: the star ----------
    @Test fun starTellsAndUndoes() {
        start { state.library.toggleFavorite(st("r:z")); state.library.toggleFavorite(st("r:y")); state.library.toggleFavorite(st("r:x")); radio.preview(st("r:y"), Radio.Status.LIVE) }
        tap("הסרה מהמועדפים"); assertEquals("הוסר מהמועדפים", state.toastText); assertFalse(state.library.isFavorite("r:y"))
        tap("ביטול"); assertEquals(listOf("r:x", "r:y", "r:z"), state.library.favorites.map { it.id }.filter { it in listOf("r:x", "r:y", "r:z") })
        radio.preview(st("r:new"), Radio.Status.LIVE); go()
        tap("הוספה למועדפים"); assertEquals("נוסף למועדפים", state.toastText); assertEquals("r:new", state.library.favorites[0].id)
        state.library.setFavorites(emptyList())
    }

    // ---------- W116, W125: status ----------
    @Test fun statusSaysLoadingAfterItPlayedAndConnectingBefore() {
        start { radio.preview(st("r:a"), Radio.Status.CONNECTING) }
        assertTrue(seen("מתחבר…"))
        radio.preview(st("r:a"), Radio.Status.LIVE); go(); assertTrue(seen("בשידור חי"))
        radio.preview(st("r:a"), Radio.Status.CONNECTING); go(); assertTrue(dump(), seen("טוען…")); assertFalse(seen("מתחבר…"))
        radio.preview(st("r:a"), Radio.Status.PAUSED); go(); radio.preview(st("r:a"), Radio.Status.CONNECTING); go(); assertTrue(dump(), seen("מתחבר…"))
        radio.preview(st("r:a"), Radio.Status.PAUSED); go(); assertTrue("the bar", seen("מושהה"))
        state.playerOpen = true; go()
        // the bar is under the player now, and a covered screen is not read out
        assertEquals("the player's head", 1, compose.onAllNodes(hasText("מושהה")).fetchSemanticsNodes().size)
        radio.preview(st("r:a"), Radio.Status.BLOCKED); go(); assertTrue(dump(), seen("השידור חסום מחוץ לאזור שלו"))
    }

    // ---------- W121, W122, W135: the bar opens the player, swipes ----------
    @Test fun barOpensAndSwipesClose() {
        start { radio.preview(st("r:a", "אאא"), Radio.Status.LIVE) }
        tap("פתיחת הנגן"); assertTrue(state.playerOpen)
        tap("מזעור הנגן"); assertFalse(state.playerOpen)
        top(hasContentDescription("פתיחת הנגן")).performTouchInput { swipeUp(centerY, centerY - 260f) }; go()
        assertTrue("swipe up opens it", state.playerOpen)
    }

    // ---------- W127, W134: tags and similar stations ----------
    @Test fun aTagOpensItsListAndBackReturns() {
        start { radio.preview(st("r:a", tags = listOf("mp3", "local talk", "jazz")), Radio.Status.LIVE); state.playerOpen = true }
        assertEquals(listOf("jazz", "local talk"), playerTags(radio.station!!))
        tap("ג'אז"); assertEquals(ListDef("tag", "jazz"), (state.pages.last() as Page.List).def); assertFalse(state.playerOpen)
        state.back(); go(); assertTrue(state.playerOpen)
    }
    @Test fun similarForAStationWithoutTagsIsItsCountry() {
        start { radio.preview(st("r:a", "אאא"), Radio.Status.LIVE); state.playerOpen = true }
        top(hasText("תחנות דומות")).performScrollTo(); go()
        val first = state.stations["IL"]!!.first { it.id != "r:a" }
        top(hasContentDescription(first.name)).performClick(); go()
        assertEquals(first.id, played.last().id); assertTrue(state.queue.isNotEmpty())
    }

    // ---------- W86: a TV logo that does not load ----------
    @Test fun tvCardKeepsItsInitialsUntilTheLogoIsThere() {
        start { val s = st("t:q", "Quux Zed", tv = true).copy(logo = "https://x.test/gone.png"); state.library.played(s); state.settings.picks = false; state.rowCache["ct-IL"] = emptyList(); state.rowCache["cr-IL"] = emptyList(); state.feedOpen = true }
        assertTrue(compose.onAllNodes(hasText("QZ"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        state.settings.picks = true
    }

    // ---------- W10, W64 ----------
    @Test fun quickChipsOrderAndTap() {
        start { state.library.toggleFollow("JP"); state.library.visit("GR"); state.rowCache["ct-IL"] = emptyList(); state.rowCache["cr-IL"] = emptyList(); state.feedOpen = true }
        val x = { n: String -> compose.onAllNodes(hasText(n)).fetchSemanticsNodes().first().boundsInRoot.right }
        assertTrue("followed before visited (right to left)", x("יפן") > x("יוון"))
        tap("יוון"); assertEquals("GR", state.selected?.a2); assertFalse(state.feedOpen)
        state.library.toggleFollow("JP")
    }
}
