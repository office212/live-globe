package com.office212.liveglobe

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.playback.Biquad
import com.office212.liveglobe.playback.Eq
import com.office212.liveglobe.playback.FxProcessor
import com.office212.liveglobe.playback.NoiseEngine
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.playback.SoundLevels
import com.office212.liveglobe.playback.TuneSound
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/** The sound screens (equaliser page, background noise sheet, visualiser) in Hebrew and English, into app/build/screens; and the DSP's numbers. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class SoundScreensTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createComposeRule()

    private fun setup(he: Boolean): Triple<AppState, Radio, Actions> {
        val ctx = ApplicationProvider.getApplicationContext<android.app.Application>()
        VideoPreview.stillFrames = true
        val state = AppState(ctx, MainScope(), Geo.load(ctx.assets))
        state.homeOverride = "IL"; state.hebrew = he
        state.focus = state.home
        state.stations["IL"] = state.radio.build(state.catalog, "IL", JSONArray(javaClass.classLoader!!.getResource("il.json").readText()))
        val radio = Radio(ctx)
        val act = Actions({ state.select(it) }, { state.select(null) }, { radio.preview(it, Radio.Status.LIVE) }, {}, {}, {}, {}, tv = TvUi(false, false, {}, {}, {}, {}))
        return Triple(state, radio, act)
    }

    private fun shot(name: String, he: Boolean, prep: (AppState, Radio) -> Unit) {
        val (state, radio, act) = setup(he)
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
    }

    /** The visualiser and the two pills as they sit in the full player, under the controls, in all three styles. */
    private fun vizShot(he: Boolean) {
        val (state, radio, _) = setup(he)
        state.settings.fx = true
        radio.preview(state.stations["IL"]!!.first { it.canon == "kol-barama" }, Radio.Status.LIVE)
        SoundLevels.demo()
        compose.mainClock.autoAdvance = false // the visualiser draws every frame while sound comes through
        compose.setContent {
            CompositionLocalProvider(LocalHebrew provides he, LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                Column(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to LG.Raised, 0.6f to LG.Night)).padding(16.dp)) {
                    for (style in listOf("wave", "ring")) {
                        Text(style, style = T.Sub)
                        Box { VizCanvas(style, {}) }
                        Spacer(Modifier.height(18.dp))
                    }
                    Text("bars + SoundTools", style = T.Sub)
                    SoundTools(state, radio)
                }
            }
        }
        compose.mainClock.advanceTimeBy(500)
        compose.onRoot().captureRoboImage("build/screens/${if (he) "he" else "en"}-s3-visualiser.png")
    }

    @Test fun heEqOff() = shot("s1-eq-off", true) { s, _ -> s.open(Page.Equalizer) }
    @Test fun heEq() = shot("s1-eq", true) { s, _ -> s.settings.fx = true; s.settings.eqPreset = "rock"; s.settings.eq = "5,2,-2,3,5"; s.settings.pan = -0.3f; s.settings.boost = 1.25f; s.open(Page.Equalizer) }
    @Test fun enEq() = shot("s1-eq", false) { s, _ -> s.settings.fx = true; s.settings.eqPreset = "vocal"; s.settings.eq = "-3,-1,4,5,1"; s.settings.mono = true; s.open(Page.Equalizer) }
    @Test fun heNoise() = shot("s2-noise", true) { s, _ -> s.sheet = noiseSheet(s, true) }
    @Test fun enNoise() = shot("s2-noise", false) { s, _ -> s.sheet = noiseSheet(s, false) }
    @Test fun heViz() = vizShot(true)
    @Test fun enViz() = vizShot(false)

    // ---- the sound itself ----

    private fun gainAt(type: String, f: Double, at: Double, db: Double): Double {
        val b = Biquad(1); b.set(type, f, 48000, db, 1.0)
        var peak = 0.0
        for (i in 0 until 48000) { val y = b.process(sin(2 * PI * at * i / 48000)); if (i > 24000) peak = maxOf(peak, abs(y)) }
        return 20 * log10(peak)
    }

    @Test fun eqBandsHitTheirGain() {
        assertEquals(6.0, gainAt("peaking", 1000.0, 1000.0, 6.0), 0.2)
        assertEquals(-12.0, gainAt("peaking", 4000.0, 4000.0, -12.0), 0.3)
        assertEquals(7.0, gainAt("lowshelf", 60.0, 20.0, 7.0), 0.6)
        assertEquals(0.0, gainAt("lowshelf", 60.0, 5000.0, 7.0), 0.3)
        assertEquals(7.0, gainAt("highshelf", 12000.0, 20000.0, 7.0), 0.8)
        assertEquals(7, Eq.PRESETS.size)
        assertEquals("לילה שקט", Eq.PRESETS.getValue("night").first)
    }

    private fun run(p: FxProcessor, frames: Int, l: (Int) -> Double, r: (Int) -> Double): ShortArray {
        p.configure(androidx.media3.common.audio.AudioProcessor.AudioFormat(48000, 2, androidx.media3.common.C.ENCODING_PCM_16BIT)); p.flush()
        val inb = java.nio.ByteBuffer.allocateDirect(frames * 4).order(java.nio.ByteOrder.nativeOrder())
        for (i in 0 until frames) { inb.putShort((l(i) * 32767).toInt().toShort()); inb.putShort((r(i) * 32767).toInt().toShort()) }
        inb.flip(); p.queueInput(inb)
        val out = p.output; val s = ShortArray(frames * 2); for (i in s.indices) s[i] = out.short
        return s
    }

    @Test fun boostPanMonoAndFade() {
        val p = FxProcessor(); p.enabled = true; p.fadeOn = false
        p.boost = 2f
        var o = run(p, 100, { 0.25 }, { 0.25 })
        assertEquals(0.5, o[198] / 32767.0, 0.01)
        p.boost = 1f; p.pan = -1f // all to the left
        o = run(p, 100, { 0.2 }, { 0.3 })
        assertEquals(0.5, o[198] / 32767.0, 0.01); assertEquals(0.0, o[199] / 32767.0, 0.01)
        p.pan = 0f; p.mono = true
        o = run(p, 100, { 0.6 }, { 0.0 })
        assertEquals(0.3, o[198] / 32767.0, 0.01); assertEquals(0.3, o[199] / 32767.0, 0.01)
        // fade-in: silence at the start, half way at 0.45 s, full after 0.9 s
        val f = FxProcessor(); f.fadeOn = true; f.armFade()
        o = run(f, 48000, { 0.5 }, { 0.5 })
        assertEquals(0.0, o[0] / 32767.0, 0.01); assertEquals(0.25, o[2 * 21600] / 32767.0, 0.01); assertEquals(0.5, o[2 * 47000] / 32767.0, 0.01)
    }

    @Test fun visualiserSeesATone() {
        val p = FxProcessor(); p.enabled = true; p.fadeOn = false
        // 1.5 kHz at 48 kHz lands in bin 8 of a 256-point FFT
        // quiet enough that no bar reaches the top (loud, the bars beside it tie with it); the refresh clock follows the calls, so the result is the same on a fast and a slow machine
        var t = 1_000_000_000L; p.clock = { t += 40_000_000L; t }
        repeat(40) { run(p, 1200, { 0.05 * sin(2 * PI * 1500 * it / 48000) }, { 0.05 * sin(2 * PI * 1500 * it / 48000) }) }
        val peak = SoundLevels.freq.indices.maxBy { SoundLevels.freq[it] }
        assertEquals(8, peak)
        assertTrue(SoundLevels.freq[8] > 0.8f && SoundLevels.freq[60] < 0.3f)
    }

    @Test fun tuneAndNoiseAreQuietAndNotSilent() {
        val t = TuneSound.render(1f)
        val rms = sqrt(t.sumOf { (it / 32768.0) * (it / 32768.0) } / t.size)
        assertTrue("rms $rms", rms > 0.002 && rms < 0.2)
        // seeded, so the check is the same on every machine
        for (k in NoiseEngine.KINDS.drop(1)) for (seed in 1L..5L) {
            val v = NoiseEngine.Voice(k.first, seed); var sum = 0.0; var peak = 0.0
            repeat(44100 * 2) { val x = v.out(); sum += x * x; peak = maxOf(peak, abs(x)) }
            val r = sqrt(sum / 88200)
            assertTrue("${k.first} rms $r peak $peak", r > 0.005 && peak <= 1.0) // audible, and never clipped
        }
    }
}
