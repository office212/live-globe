package com.office212.liveglobe

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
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

        // open facing home, spinning slowly
        state.home?.let { synchronized(globe.cam) { globe.cam.lat = it.lat.coerceIn(-60.0, 60.0); globe.cam.lon = it.lng + 25 } }
        globe.onCountryTap = { num, cc ->
            val c = cc?.let { state.catalog.byA2[it] } ?: num?.let { state.catalog.byNum[it] }
            if (c != null) openCountry(c)
        }
        globe.onStationTap = { id ->
            val s = state.stations.values.flatten().firstOrNull { it.id == id }
            if (s != null) {
                state.catalog.byA2[s.cc]?.let { if (state.selected?.a2 != it.a2) state.select(it) }
                radio.play(s, state.countryName(state.catalog.byA2[s.cc]))
            }
        }
        // up close, the country under the centre of the view splits into its stations even if nobody tapped it
        globe.post(object : Runnable {
            override fun run() {
                val (lat, lon, d, still) = synchronized(globe.cam) { listOf(globe.cam.lat, globe.cam.lon, globe.cam.dist, if (globe.cam.moving || globe.cam.touching) 0.0 else 1.0) }
                if (d < 2.15 && still == 1.0) geo.countryAt(lat, lon)?.let { num -> state.catalog.byNum[num]?.let { state.load(it.a2) } }
                globe.postDelayed(this, 700)
            }
        })
        globe.renderer.onFrameStats = { t -> runOnUiThread { hud = t } }
        state.start(intent.getStringExtra("catalog_url")?.takeIf { it.startsWith("http") } ?: com.office212.liveglobe.data.CatalogRepo.REMOTE)

        setContent {
            // the playing station lights up on the globe
            LaunchedEffect(Unit) { snapshotFlow { radio.station?.id }.collect { state.rebuildScene(it) } }
            LaunchedEffect(Unit) {
                snapshotFlow { state.selected }.collect { globe.idleSpinAllowed = it == null }
            }
            BackHandler(enabled = state.selected != null) { state.select(null) }
            MainScreen(
                state = state, radio = radio, globe = globe, hud = hud,
                onCountry = { openCountry(it) },
                onLanguage = { he -> getSharedPreferences("lg", MODE_PRIVATE).edit().putString("lang", if (he) "he" else "en").apply(); recreate() },
            )
        }
    }

    private fun openCountry(c: com.office212.liveglobe.data.Country) {
        state.select(c)
        // the country sits in the upper part of the screen, above the station panel
        globe.flyTo(c.lat - 5.5, c.lng)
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

    override fun onResume() { super.onResume(); globe.onResume() }
    override fun onPause() { globe.onPause(); super.onPause() }
    override fun onDestroy() { radio.release(); super.onDestroy() }
}
