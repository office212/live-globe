package com.office212.liveglobe

import androidx.compose.ui.test.performClick
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.ui.*
import kotlinx.coroutines.MainScope
import org.json.JSONArray
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every screen in Hebrew and English, rendered on the JVM over a still of the globe.
 * For design review: the PNG files in app/build/screens. The live globe itself is checked on the emulator in CI.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class ScreensTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createComposeRule()

    private fun setup(he: Boolean): Triple<AppState, Radio, Actions> {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        VideoPreview.stillFrames = true
        val geo = Geo.load(ctx.assets)
        val state = AppState(ctx, MainScope(), geo)
        state.homeOverride = "IL"; state.hebrew = he
        state.focus = state.home
        val arr = JSONArray(javaClass.classLoader!!.getResource("il.json").readText())
        state.stations["IL"] = state.radio.build(state.catalog, "IL", arr)
        state.tvStations["IL"] = state.tv.parse(state.catalog, javaClass.classLoader!!.getResource("il.m3u").readText())
        val radio = Radio(ctx)
        val act = Actions({ state.select(it) }, { state.select(null) }, { radio.preview(it, Radio.Status.LIVE) }, {}, {}, {}, {}, tv = TvUi(false, false, {}, {}, {}, {}))
        return Triple(state, radio, act)
    }

    private fun shot(name: String, he: Boolean, prep: (AppState, Radio) -> Unit = { _, _ -> }, layer: Layer = Layer.NONE, player: Boolean = false) {
        val (state, radio, act) = setup(he)
        prep(state, radio)
        compose.setContent {
            CompositionLocalProvider(LocalHebrew provides he, LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme(primary = LG.Accent, background = LG.Night, surface = LG.Surface)) {
                    MainScreen(state, radio, null, "", act, layer, player)
                }
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().captureRoboImage("build/screens/${if (he) "he" else "en"}-$name.png")
    }

    private val kolBarama: (AppState) -> com.office212.liveglobe.data.Station = { s -> s.stations["IL"]!!.first { it.canon == "kol-barama" } }

    private fun il(s: AppState) = s.select(s.catalog.byA2["IL"])
    private val kan11: (AppState) -> com.office212.liveglobe.data.Station = { s -> s.tvStations["IL"]!!.first { it.canon == "kan-11" } }
    @Test fun heTv() = shot("t1-tv", true, { s, r -> r.preview(kan11(s), Radio.Status.LIVE); s.tvOpen = true })
    @Test fun enTv() = shot("t1-tv", false, { s, r -> r.preview(kan11(s), Radio.Status.LIVE); s.tvOpen = true })
    @Test fun heTvBlocked() = shot("t2-tv-blocked", true, { s, r -> r.preview(kan11(s), Radio.Status.BLOCKED); s.tvOpen = true })
    @Test fun heTvSheet() = shot("t3-israel-tv", true, { s, _ -> il(s) })
    @Test fun he1Home() = shot("1-home", true)
    @Test fun en1Home() = shot("1-home", false)
    @Test fun he2Israel() = shot("2-israel", true, { s, _ -> il(s) })
    @Test fun en2Israel() = shot("2-israel", false, { s, _ -> il(s) })
    @Test fun he3Playing() = shot("3-playing", true, { s, r -> il(s); r.preview(kolBarama(s), Radio.Status.LIVE) })
    @Test fun en3Playing() = shot("3-playing", false, { s, r -> il(s); r.preview(kolBarama(s), Radio.Status.LIVE) })
    @Test fun he4Player() = shot("4-player", true, { s, r -> r.preview(kolBarama(s), Radio.Status.LIVE) }, player = true)
    @Test fun en4Player() = shot("4-player", false, { s, r -> r.preview(kolBarama(s), Radio.Status.LIVE) }, player = true)
    @Test fun he5Dead() = shot("5-dead", true, { s, r -> r.preview(kolBarama(s), Radio.Status.DEAD) }, player = true)
    @Test fun en5Dead() = shot("5-dead", false, { s, r -> r.preview(kolBarama(s), Radio.Status.DEAD) }, player = true)
    @Test fun he6Search() = shot("6-search", true, layer = Layer.SEARCH)
    @Test fun en6Search() = shot("6-search", false, layer = Layer.SEARCH)
    @Test fun he7Countries() = shot("7-countries", true, layer = Layer.COUNTRIES)
    @Test fun en7Countries() = shot("7-countries", false, layer = Layer.COUNTRIES)
    @Test fun he8Library() = shot("8-library", true, { s, r -> r.preview(kolBarama(s), Radio.Status.LIVE); s.library.played(kolBarama(s)) }, layer = Layer.LIBRARY)
    @Test fun en8Library() = shot("8-library", false, { s, r -> r.preview(kolBarama(s), Radio.Status.LIVE); s.library.played(kolBarama(s)) }, layer = Layer.LIBRARY)
    @Test fun he9Settings() = shot("9-settings", true, layer = Layer.SETTINGS)
    @Test fun en9Settings() = shot("9-settings", false, layer = Layer.SETTINGS)

    /** From a search with results, the tabs open their pages (the emulator tour could not tap while placeholders animate). */
    @Test fun tabsLeaveTheSearchPage() {
        val (state, radio, act) = setup(true)
        state.open(com.office212.liveglobe.ui.Page.Search("קול ברמה"))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            CompositionLocalProvider(LocalHebrew provides true, LocalLayoutDirection provides LayoutDirection.Rtl) {
                androidx.compose.material3.MaterialTheme { MainScreen(state, radio, null, "", act) }
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        fun tab(label: String) { compose.onAllNodes(androidx.compose.ui.test.hasContentDescription(label)).let { n -> n[n.fetchSemanticsNodes().size - 1] }.performClick(); compose.mainClock.advanceTimeBy(800) }
        tab("ספרייה"); org.junit.Assert.assertTrue("${state.pages.toList()}", state.pages.single() is com.office212.liveglobe.ui.Page.Library)
        tab("גלו"); org.junit.Assert.assertTrue("${state.pages.toList()}", state.pages.single() is com.office212.liveglobe.ui.Page.Discover)
        tab("בית"); org.junit.Assert.assertTrue(state.pages.isEmpty())
    }
}
