package com.office212.liveglobe

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.office212.liveglobe.data.*
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.ui.*
import kotlinx.coroutines.MainScope
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId

/** The country panel and the world clock, Hebrew and English, with sample weather and Wikipedia so nothing goes to the network. PNGs in app/build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class InfoScreensTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createComposeRule()

    @After fun reset() { LG.palette = Palettes.night; LG.accentColor = androidx.compose.ui.graphics.Color(0xFFFFB547); Info.preset.clear() }

    private fun setup(he: Boolean): Pair<AppState, Actions> {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        val state = AppState(ctx, MainScope(), Geo.load(ctx.assets))
        state.homeOverride = "IL"; state.hebrew = he
        Info.preset["cap:IL:he"] = Capital("ירושלים", 31.77, 35.21, "Asia/Jerusalem")
        Info.preset["cap:IL:en"] = Capital("Jerusalem", 31.77, 35.21, "Asia/Jerusalem")
        Info.preset["wx:IL"] = Weather(-3, 2, "06:31", "16:42", listOf(Day("2026-12-22", 9, 17), Day("2026-12-23", 8, 15)))
        Info.preset["wiki:IL:he"] = Wiki("ישראל, רשמית מדינת ישראל, היא מדינה במערב אסיה, השוכנת על החוף הדרום־מזרחי של הים התיכון ועל החוף הצפוני של מפרץ אילת. ישראל היא מדינה דמוקרטית שהוקמה ב־1948. בירתה ירושלים.", null, "https://he.wikipedia.org/wiki/ישראל")
        Info.preset["wiki:IL:en"] = Wiki("Israel, officially the State of Israel, is a country in West Asia. It is situated on the southeastern shore of the Mediterranean Sea and the northern shore of the Red Sea. Its capital is Jerusalem.", null, "https://en.wikipedia.org/wiki/Israel")
        Info.preset["photo:IL"] = null
        val act = Actions({ state.select(it) }, { state.select(null) }, {}, {}, {}, {}, {})
        return state to act
    }

    private fun shot(name: String, he: Boolean, content: @androidx.compose.runtime.Composable (AppState, Actions) -> Unit, prep: (AppState) -> Unit = {}) {
        val (state, act) = setup(he)
        prep(state)
        compose.setContent {
            CompositionLocalProvider(LocalHebrew provides he, LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                Box(Modifier.fillMaxSize().background(LG.Night)) { content(state, act) }
            }
        }
        compose.mainClock.advanceTimeBy(1500)
        compose.onRoot().captureRoboImage("build/screens/${if (he) "he" else "en"}-$name.png")
    }

    private val panel: @androidx.compose.runtime.Composable (AppState, Actions) -> Unit = { s, a ->
        val il = s.catalog.byA2["IL"]!!
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 24.dp)) {
            HeroGreeting(s, s.catalog.byA2["JP"], modifier = Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(12.dp))
            CountryInfo(s, a, il, Modifier.padding(horizontal = 16.dp))
        }
    }
    private val loading: @androidx.compose.runtime.Composable (AppState, Actions) -> Unit = { s, a ->
        Column(Modifier.padding(top = 24.dp)) { CountryInfo(s, a, s.catalog.byA2["FR"]!!, Modifier.padding(horizontal = 16.dp)) }
    }
    private val clock: @androidx.compose.runtime.Composable (AppState, Actions) -> Unit = { s, a -> WorldClockScreen(s, a) {} }
    private val clockPrep: (AppState) -> Unit = { s ->
        s.select(s.catalog.byA2["IL"])
        listOf("IN", "US", "JP").forEach { s.library.toggleFollow(it) }
        listOf("GB", "AU", "NP").forEach { s.library.visit(it) }
    }

    @Test fun heInfo() = shot("i1-country-info", true, panel)
    @Test fun enInfo() = shot("i1-country-info", false, panel)
    @Test fun heInfoLight() = shot("i2-country-info-light", true, panel) { LG.palette = Palettes.light; LG.accentColor = androidx.compose.ui.graphics.Color(0xFFA85800) }
    @Test fun heInfoLoading() = shot("i3-country-info-loading", true, loading) { Info.preset["photo:FR"] = null; Info.preset["wx:FR"] = Info.Pending; Info.preset["wiki:FR:he"] = Info.Pending; Info.preset["cap:FR:he"] = null }
    @Test fun heClock() = shot("i4-world-clock", true, clock, clockPrep)
    @Test fun enClock() = shot("i4-world-clock", false, clock, clockPrep)

    @Test fun differences() {
        assertEquals("אותה שעה כמו אצלכם", Info.diffText(0.0, true))
        assertEquals("5.5 שעות לפניכם", Info.diffText(5.5, true))
        assertEquals("שעה אחת אחריכם", Info.diffText(-1.0, true))
        assertEquals("3 hours behind you", Info.diffText(-3.0, false))
        val t = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Jerusalem"))
            assertEquals(3.5, Info.hoursFromMe(ZoneId.of("Asia/Kolkata"), 1_766_300_000_000L), 0.0)
            assertEquals(0.0, Info.hoursFromMe(ZoneId.of("Asia/Jerusalem")), 0.0)
        } finally { java.util.TimeZone.setDefault(t) }
    }
}
