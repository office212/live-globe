package com.office212.liveglobe

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.lifecycleScope
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.globe.GlobeView
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.ui.MainScreen
import com.office212.liveglobe.ui.Actions
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var globe: GlobeView
    private lateinit var state: AppState
    private lateinit var radio: Radio
    var hud by mutableStateOf("")

    /** Hebrew first: the app speaks Hebrew unless the person chose English in the app. */
    override fun attachBaseContext(base: Context) {
        val lang = base.getSharedPreferences("lg", MODE_PRIVATE).getString("lang", "he") ?: "he"
        val cfg = Configuration(base.resources.configuration).apply { setLocale(Locale(lang)); setLayoutDirection(Locale(lang)) }
        super.attachBaseContext(base.createConfigurationContext(cfg))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // the acceptance test can choose the language; a person chooses it in Settings
        intent.getStringExtra("lang")?.takeIf { it == "he" || it == "en" }?.let { want ->
            val prefs = getSharedPreferences("lg", MODE_PRIVATE)
            if (prefs.getString("lang", "he") != want) { prefs.edit().putString("lang", want).commit(); recreate(); return }
        }
        // light icons on the dark globe, whatever the system theme
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        preferHighRefreshRate()
        Log.i("LiveGlobe", "ActivityCreate ms_since_process_start=${SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()}")

        val geo = Geo.load(assets)
        val face = ResourcesCompat.getFont(this, R.font.heebo_500)!!
        globe = GlobeView(this, geo, face)
        radio = Radio(this).also { it.connect() }
        state = AppState(this, lifecycleScope, geo)
        // the acceptance test runs on an emulator located in the US; it can say which country is home
        state.homeOverride = intent.getStringExtra("home_cc")?.uppercase()
        state.hebrew = (getSharedPreferences("lg", MODE_PRIVATE).getString("lang", "he") ?: "he") == "he"
        state.onScene = { globe.setScene(it) }

        // open facing home, spinning slowly; the hero names it
        state.home?.let { synchronized(globe.cam) { globe.cam.lat = it.lat.coerceIn(-60.0, 60.0); globe.cam.lon = it.lng }; state.focus = it }
        globe.onCountryTap = { num, cc ->
            val c = cc?.let { state.catalog.byA2[it] } ?: num?.let { state.catalog.byNum[it] }
            if (c != null) openCountry(c)
        }
        globe.onStationTap = { id ->
            state.stationById(id)?.let { s ->
                state.catalog.byA2[s.cc]?.let { if (state.selected?.a2 != it.a2) state.select(it) }
                play(s)
            }
        }
        globe.post(object : Runnable {
            override fun run() {
                val (lat, lon, d, still) = synchronized(globe.cam) { listOf(globe.cam.lat, globe.cam.lon, globe.cam.dist, if (globe.cam.moving || globe.cam.touching) 0.0 else 1.0) }
                val recent = SystemClock.uptimeMillis() - globe.cam.lastInteraction < 3000
                val under = if (still == 1.0) geo.countryAt(lat, lon)?.let { state.catalog.byNum[it] } else null
                // up close, the country under the centre splits into its stations even if nobody tapped it
                if (d < 1.6 && under != null) state.load(under.a2)
                // after the person turns the globe (not the idle spin), the hero follows the country in the middle
                if (recent && under != null && state.selected == null && state.focus?.a2 != under.a2) state.focus = under
                globe.postDelayed(this, 600)
            }
        })
        globe.renderer.onFrameStats = { t -> runOnUiThread { hud = t } }
        state.start(intent.getStringExtra("catalog_url")?.takeIf { it.startsWith("http") } ?: com.office212.liveglobe.data.CatalogRepo.REMOTE)

        val act = Actions(
            openCountry = { openCountry(it) },
            closeCountry = { state.select(null) },
            play = { play(it) },
            zoom = { globe.zoomStep(it) },
            locate = { state.home?.let { h -> state.focus = h; globe.flyTo(h.lat, h.lng, com.office212.liveglobe.globe.Camera.DEFAULT_DIST * 0.8) } },
            surprise = {
                val c = state.focus ?: state.home
                if (c != null) {
                    val pick = state.stations[c.a2]?.take(25)?.randomOrNull()
                    if (pick != null) play(pick) else { state.load(c.a2); openCountry(c) }
                }
            },
            language = { he -> getSharedPreferences("lg", MODE_PRIVATE).edit().putString("lang", if (he) "he" else "en").commit(); recreate() },
        )
        // the home country's list loads at once, so its stations are ready for the first tap
        state.home?.let { state.load(it.a2) }

        setContent {
            // the playing station lights up on the globe
            LaunchedEffect(Unit) { snapshotFlow { radio.station?.id }.collect { state.rebuildScene(it) } }
            LaunchedEffect(Unit) { snapshotFlow { state.selected }.collect { globe.idleSpinAllowed = it == null } }
            androidx.compose.runtime.CompositionLocalProvider(com.office212.liveglobe.ui.LocalHebrew provides state.hebrew) {
                androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme(primary = com.office212.liveglobe.ui.LG.Accent, background = com.office212.liveglobe.ui.LG.Night, surface = com.office212.liveglobe.ui.LG.Surface)) {
                    MainScreen(state, radio, globe, hud, act)
                }
            }
        }
    }

    private fun play(s: com.office212.liveglobe.data.Station) {
        radio.play(s, state.countryName(state.catalog.byA2[s.cc]))
        state.library.played(s)
    }

    private fun openCountry(c: com.office212.liveglobe.data.Country) {
        state.focus = c
        state.select(c)
        // the globe recentres into the space above the sheet, so the country flies to the true centre
        globe.flyTo(c.lat, c.lng)
    }

    /** Ask for the panel's fastest mode at the current resolution (120 Hz on the Galaxy S25 Ultra). */
    private fun preferHighRefreshRate() {
        val d = if (Build.VERSION.SDK_INT >= 30) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
        d ?: return
        val cur = d.mode
        val best = d.supportedModes.filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }

    // a language change restarts the activity before the globe exists
    override fun onResume() { super.onResume(); if (::globe.isInitialized) globe.onResume() }
    override fun onPause() { if (::globe.isInitialized) globe.onPause(); super.onPause() }
    override fun onDestroy() { if (::radio.isInitialized) radio.release(); super.onDestroy() }
}
