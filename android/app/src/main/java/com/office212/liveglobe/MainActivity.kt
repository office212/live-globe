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
import kotlinx.coroutines.launch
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
            share = { share(it.name, shareLink("s" to it.id.removePrefix("r:").removePrefix("t:"), "k" to it.kind, "c" to it.cc)) },
            shareCountry = { share(state.countryName(it), shareLink("c" to it.a2)) },
            tv = com.office212.liveglobe.ui.TvUi(false, false, setFull = { setTvFull(it) }, enterPip = { enterPip() }, close = { state.tvOpen = false }, screenshot = { screenshot() }),
        )
        this.act = act
        // the home country's lists load at once, so its stations and channels are ready for the first tap
        state.home?.let { state.load(it.a2); state.loadTv(it.a2) }
        sleepLoop()
        // listening statistics, the passport and achievements, as the site counts them: every 15 s of playback
        state.stats.continentOf = { cc -> state.catalog.byA2[cc]?.continent ?: "" }
        state.stats.favoritesCount = { state.library.favorites.size }
        state.stats.onBadge = { id -> state.stats.all.firstOrNull { it.id == id }?.let { b ->
            state.toast((if (state.hebrew) "הישג חדש: " else "New achievement: ") + (if (state.hebrew) b.he else b.en), if (state.hebrew) "לכל ההישגים" else "All achievements") { state.open(com.office212.liveglobe.ui.Page.Stats) } } }
        lifecycleScope.launch { while (true) { kotlinx.coroutines.delay(15_000); val s = radio.station; if (s != null && radio.status == com.office212.liveglobe.playback.Radio.Status.LIVE) state.stats.add(s, 15) } }

        setContent {
            // the playing station lights up on the globe
            LaunchedEffect(Unit) { snapshotFlow { radio.station?.id }.collect { state.rebuildScene(it) } }
            LaunchedEffect(Unit) { snapshotFlow { state.selected }.collect { globe.idleSpinAllowed = it == null } }
            androidx.compose.runtime.CompositionLocalProvider(com.office212.liveglobe.ui.LocalHebrew provides state.hebrew) {
                androidx.compose.material3.MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme(primary = com.office212.liveglobe.ui.LG.Accent, background = com.office212.liveglobe.ui.LG.Night, surface = com.office212.liveglobe.ui.LG.Surface)) {
                    val ui = act.tv!!
                    MainScreen(state, radio, globe, hud, Actions(act.openCountry, act.closeCountry, act.play, act.zoom, act.locate, act.surprise, act.language, act.share, act.shareCountry,
                        act.tour, act.roulette, act.surpriseMenu, act.showOnGlobe, com.office212.liveglobe.ui.TvUi(state.tvFull, state.pip, ui.setFull, ui.enterPip, ui.close, ui.screenshot)))
                }
            }
        }
    }

    private lateinit var act: Actions

    private fun play(s: com.office212.liveglobe.data.Station) {
        radio.play(s, state.countryName(state.catalog.byA2[s.cc]))
        state.library.played(s)
        if (s.isTv) { state.rememberTv(s); state.tvOpen = true; state.playerOpen = false }
        else if (state.tvOpen) { state.tvOpen = false; setTvFull(false) }
        updatePip()
    }

    // ---------------- TV: full screen, picture in picture, keys ----------------
    private fun setTvFull(full: Boolean) {
        state.tvFull = full
        val ctl = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        if (full) {
            ctl.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            if (state.settings.orient) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ctl.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    /** Turning the phone sideways while watching goes full screen, as video apps do. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::state.isInitialized) return
        val land = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (state.tvOpen && radio.isTv && land != state.tvFull && requestedOrientation == android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) setTvFull(land)
    }

    private fun pipParams(): android.app.PictureInPictureParams {
        val b = android.app.PictureInPictureParams.Builder()
        val vs = radio.videoSize
        val ratio = if (vs.width > 0 && vs.height > 0) android.util.Rational(vs.width, vs.height) else android.util.Rational(16, 9)
        b.setAspectRatio(if (ratio.toFloat() in 0.42f..2.38f) ratio else android.util.Rational(16, 9))
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(state.settings.autoPip && radio.isTv && state.tvOpen && radio.status != com.office212.liveglobe.playback.Radio.Status.PAUSED)
        return b.build()
    }
    private fun updatePip() { if (Build.VERSION.SDK_INT >= 26) try { setPictureInPictureParams(pipParams()) } catch (_: Exception) {} }
    private fun enterPip() {
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) { state.toast(if (state.hebrew) "המכשיר לא תומך בתמונה בתוך תמונה" else "This device has no picture-in-picture"); return }
        try { enterPictureInPictureMode(pipParams()) } catch (_: Exception) {}
    }
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // before Android 12 there is no automatic entry: go into PiP when the person leaves while watching
        if (Build.VERSION.SDK_INT < 31 && ::state.isInitialized && state.settings.autoPip && radio.isTv && state.tvOpen && radio.status == com.office212.liveglobe.playback.Radio.Status.LIVE) enterPip()
    }
    override fun onPictureInPictureModeChanged(inPip: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(inPip, newConfig)
        if (::state.isInitialized) { state.pip = inPip; if (inPip) state.sheet = null }
    }

    /** A keyboard, a TV remote or a game pad: up/down change channel, digits type a channel number, backspace goes to the last channel. */
    private var digits = ""
    private val digitRun = Runnable { val n = digits.toIntOrNull() ?: 0; digits = ""; val s = radio.station ?: return@Runnable
        val q = com.office212.liveglobe.ui.tvQueue(state, s); if (n in 1..q.size) play(q[n - 1]) else state.toast(if (state.hebrew) "אין ערוץ מספר $n ברשימה" else "No channel number $n") }
    override fun dispatchKeyEvent(e: android.view.KeyEvent): Boolean {
        if (e.action == android.view.KeyEvent.ACTION_DOWN && ::state.isInitialized && state.tvOpen && radio.isTv && state.pages.isEmpty() && state.sheet == null) {
            val s = radio.station!!; val q = com.office212.liveglobe.ui.tvQueue(state, s); val i = q.indexOfFirst { it.id == s.id }
            fun step(d: Int) { if (q.size > 1) play(q[((if (i < 0) 0 else i) + d + q.size) % q.size]) }
            when (e.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_CHANNEL_UP, android.view.KeyEvent.KEYCODE_PAGE_UP -> { step(-1); return true }
                android.view.KeyEvent.KEYCODE_DPAD_DOWN, android.view.KeyEvent.KEYCODE_CHANNEL_DOWN, android.view.KeyEvent.KEYCODE_PAGE_DOWN -> { step(1); return true }
                android.view.KeyEvent.KEYCODE_DEL, android.view.KeyEvent.KEYCODE_LAST_CHANNEL -> { radio.previous?.let { play(it) }; return true }
                in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 -> {
                    digits = (digits + (e.keyCode - android.view.KeyEvent.KEYCODE_0)).takeLast(4); state.toast(digits)
                    window.decorView.removeCallbacks(digitRun); window.decorView.postDelayed(digitRun, 1400); return true
                }
            }
        }
        return super.dispatchKeyEvent(e)
    }

    /** Sleep timer: the volume fades over the last 12 seconds, then playback pauses. */
    private fun sleepLoop() {
        lifecycleScope.launch {
            var fading = false; var before = 1f
            while (true) {
                kotlinx.coroutines.delay(500)
                val until = state.sleepUntil
                if (until == 0L) { if (fading) { radio.changeVolume(before); fading = false }; continue }
                val left = until - System.currentTimeMillis()
                if (left <= 0) {
                    state.sleepUntil = 0; radio.controller?.pause(); if (fading) radio.changeVolume(before); fading = false
                    state.toast(if (state.hebrew) "טיימר השינה עצר את הניגון" else "The sleep timer stopped playback")
                } else if (left < 12_000 && radio.status == com.office212.liveglobe.playback.Radio.Status.LIVE) {
                    if (!fading) { before = radio.volume; fading = true }
                    radio.changeVolume(before * (left / 12_000f).coerceIn(0.02f, 1f))
                }
            }
        }
    }

    // ---------------- sharing and screenshots ----------------
    /** Links to the website, so anyone can open them, app or not. */
    private fun shareLink(vararg p: Pair<String, String>) = "https://office212.github.io/live-globe/?" + p.joinToString("&") { (k, v) -> k + "=" + java.net.URLEncoder.encode(v, "UTF-8") }
    private fun share(title: String, url: String) {
        startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_SUBJECT, title).putExtra(android.content.Intent.EXTRA_TEXT, "$title\n$url"), null))
    }
    private fun screenshot() {
        val tv = findTexture(window.decorView)
        val bmp = tv?.bitmap
        if (bmp == null) { state.toast(if (state.hebrew) "אין עדיין תמונה לצלם" else "No picture to capture yet"); return }
        try {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, (radio.station?.name ?: "tv").replace(Regex("[^\\p{L}\\p{N} _-]"), "") + "-" + System.currentTimeMillis() + ".png")
                put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LiveGlobe")
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw java.io.IOException()
            contentResolver.openOutputStream(uri)!!.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            state.toast(if (state.hebrew) "צילום המסך נשמר בתמונות" else "Screenshot saved to Pictures")
        } catch (e: Exception) { state.toast(if (state.hebrew) "לא הצלחנו לשמור את הצילום" else "Could not save the screenshot") }
    }
    private fun findTexture(v: android.view.View): android.view.TextureView? {
        if (v is android.view.TextureView && v.isAvailable) return v
        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) findTexture(v.getChildAt(i))?.let { return it }
        return null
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
