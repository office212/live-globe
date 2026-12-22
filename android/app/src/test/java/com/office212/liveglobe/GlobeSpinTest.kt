package com.office212.liveglobe

import android.app.Activity
import android.graphics.Typeface
import android.os.Looper
import android.os.SystemClock
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.globe.GlobeView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** The site's globe turns from the start until it is touched (globe.js idle); so does the app's. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class GlobeSpinTest {
    private fun pass(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    /** degrees turned in one second of frames */
    private fun GlobeView.turned(): Double { val a = cam.lon; repeat(60) { cam.step(1 / 60.0) }; return cam.lon - a }

    @Test fun turnsFromTheStartAndRestsAfterATouch() {
        val act = Robolectric.buildActivity(Activity::class.java).setup().get()
        val g = GlobeView(act, Geo.load(act.assets), Typeface.DEFAULT)
        act.setContentView(g); pass(1000)
        assertTrue("turning a second after opening", g.turned() < -1.0)
        synchronized(g.cam) { g.cam.stopMotion(); g.cam.lastInteraction = SystemClock.uptimeMillis() }
        pass(5000); repeat(300) { g.cam.step(1 / 60.0) }
        assertEquals("at rest after a touch", 0.0, g.turned(), 0.01)
        pass(6000); assertTrue("and turning again later", g.turned() < -1.0)
        g.spinEnabled = false; pass(1000); repeat(300) { g.cam.step(1 / 60.0) }
        assertEquals("not when switched off", 0.0, g.turned(), 0.01)
    }
}
