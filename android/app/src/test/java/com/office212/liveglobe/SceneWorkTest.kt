package com.office212.liveglobe

import androidx.compose.runtime.snapshots.Snapshot
import androidx.test.core.app.ApplicationProvider
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.globe.Scene
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The globe's markers are worked out off the main thread while the first screen is still being made. Reading the app's live state there
 * crashed cold opens (the theme's accent was born after the work had begun), so the work may touch nothing but its own copies.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SceneWorkTest {
    @Test fun theWorkReadsNoLiveState() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val scope = kotlinx.coroutines.MainScope(); val state = AppState(ctx, scope, Geo.load(ctx.assets))
        val jp = com.office212.liveglobe.data.Station("r:jp", "jp", "http://x.test/a", emptyList(), "", "JP", emptyList(), "", 0, null, null, 0, 0, null, 0)
        state.counts = mapOf("IL" to 143, "JP" to 300); state.settings.homeCc = "IL"; state.settings.lights = true; state.settings.arc = true
        state.stations["JP"] = listOf(jp, jp.copy(id = "r:b"))
        state.select(state.catalog.byA2["JP"]); state.nowPlaying(jp, true)
        for (saver in listOf(false, true)) for (mode in listOf("", "heat", "visited")) {
            state.settings.saver = saver; state.settings.colouring = mode
            val work = state.sceneWork(jp.id); var reads = 0; var scene: Scene? = null
            val watch = Snapshot.takeSnapshot { reads++ }
            try { watch.enter { scene = work() } } finally { watch.dispose() }
            assertEquals("live state read off the main thread ($mode, saver $saver)", 0, reads)
            assertTrue(scene!!.lights.any { it.id == jp.id }); assertNotNull(scene!!.arcTo)
        }
        state.settings.saver = false; state.settings.colouring = ""; state.settings.homeCc = ""; scope.cancel()
    }
}
