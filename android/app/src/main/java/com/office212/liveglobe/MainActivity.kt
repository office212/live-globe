package com.office212.liveglobe

import com.office212.liveglobe.ui.Page as PageX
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.compositionContext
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
        super.attachBaseContext(localized(base, lang))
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
        // a station already playing shows at once; otherwise the player service starts after the globe's first frame (or with the first play)
        radio = Radio(this).also { if (com.office212.liveglobe.playback.PlaybackService.exo != null) it.connect() }
        state = AppState(this, lifecycleScope, geo)
        // the acceptance test runs on an emulator located in the US; it can say which country is home
        state.homeOverride = intent.getStringExtra("home_cc")?.uppercase()
        state.hebrew = (getSharedPreferences("lg", MODE_PRIVATE).getString("lang", "he") ?: "he") == "he"
        state.onScene = { globe.setScene(it) }
        state.onGlobeHidden = { globe.hidden = it }
        val drawn = kotlinx.coroutines.CompletableDeferred<Unit>()
        globe.renderer.onFirstFrame = { drawn.complete(Unit) }
        state.settle = { kotlinx.coroutines.withTimeoutOrNull(4000) { drawn.await() } }

        // open facing home, spinning slowly; the hero names it
        state.home?.let { synchronized(globe.cam) { globe.cam.lat = it.lat.coerceIn(-60.0, 60.0); globe.cam.lon = it.lng }; state.focus = it }
        globe.onCountryTap = { num, cc ->
            val c = cc?.let { state.catalog.byA2[it] } ?: num?.let { state.catalog.byNum[it] }
            if (c != null) openCountry(c)
        }
        globe.onStationTap = { id ->
            // kids mode: the globe turns and shows countries, but only the children's rows and the favourites play
            if (!state.settings.kids || state.library.isFavorite(id)) state.tapLight(id) { play(it) }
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
        globe.renderer.onFrameStats = { t -> if (state.showHud) runOnUiThread { hud = t } }
        state.start(intent.getStringExtra("catalog_url")?.takeIf { it.startsWith("http") } ?: com.office212.liveglobe.data.CatalogRepo.REMOTE)

        val act = Actions(
            openCountry = { openCountry(it) },
            closeCountry = { state.select(null) },
            play = { play(it) },
            zoom = { globe.zoomStep(it) },
            locate = { state.home?.let { h -> state.focus = h; globe.flyTo(h.lat, h.lng, com.office212.liveglobe.globe.Camera.DEFAULT_DIST * 0.8) } },
            surprise = { com.office212.liveglobe.ui.surpriseNow(state, act, lifecycleScope, null, null) { c -> openCountry(c) } },
            surpriseMenu = { state.sheet = com.office212.liveglobe.ui.surpriseSheet(state, this.act, state.hebrew) },
            surpriseWith = { k, v -> com.office212.liveglobe.ui.surpriseNow(state, act, lifecycleScope, k, v) { c -> openCountry(c) } },
            tour = { if (state.touring) state.stopTour() else state.startTour({ openCountry(it) }) { s, l -> play(s, l) } },
            roulette = { roulette() },
            showOnGlobe = { s -> state.catalog.byA2[s.cc]?.let { state.focus = it }; if (s.lat != null && s.lng != null) globe.flyTo(s.lat, s.lng, 1.3) },
            globeOp = { op, arg -> globeOp(op, arg) },
            language = { he -> getSharedPreferences("lg", MODE_PRIVATE).edit().putString("lang", if (he) "he" else "en").commit(); recreate() },
            share = { share(state.library.nameOf(it), state.shareLinkOf(it)) },
            shareCountry = { share(state.countryName(it), shareLink("c" to it.a2)) },
            tv = com.office212.liveglobe.ui.TvUi(false, false, setFull = { setTvFull(it) }, enterPip = { enterPip() }, close = { state.tvOpen = false; state.tvMini = false; setTvFull(false); radio.stop() }, screenshot = { screenshot() }),
        )
        this.act = act
        // queue steps from the lock screen, history when a station starts, alternate sources, remembered volume
        radio.attach(state) { play(it) }
        // the home country's lists load at once, so its stations and channels are ready for the first tap
        state.home?.let { state.load(it.a2); state.loadTv(it.a2) }
        // the sleep timer runs in PlaybackService, which outlives this screen; here only its message
        lifecycleScope.launch { var seen = com.office212.liveglobe.playback.Sleep.fired
            snapshotFlow { com.office212.liveglobe.playback.Sleep.fired }.collect { if (it != seen) { seen = it; state.toast(if (he()) "טיימר השינה עצר את הניגון" else "The sleep timer stopped playback") } } }
        // the acceptance run sets a timer of seconds
        intent.getIntExtra("sleep_s", 0).takeIf { it > 0 && savedInstanceState == null }?.let { state.sleepUntil = System.currentTimeMillis() + it * 1000L }
        startBehaviour(savedInstanceState == null)
        // alarms and reminders come back after a restart; "who's listening?" at start if asked for
        lifecycleScope.launch {
            // starting the player holds the main thread for a moment: not while the first tap is on its way (a play connects at once by itself)
            state.settle(); kotlinx.coroutines.delay(2000); radio.connect(); shakeLoop()
            com.office212.liveglobe.data.Alarms.scheduleAll(this@MainActivity).forEach { com.office212.liveglobe.playback.AlarmReceiver.notify(this@MainActivity, it, he(), com.office212.liveglobe.playback.AlarmReceiver.Kind.MISSED) }
        }
        state.profileName = com.office212.liveglobe.data.Profiles(this).byId(com.office212.liveglobe.data.Profiles.current(this))?.name ?: ""
        if (savedInstanceState == null && !linked(intent) && com.office212.liveglobe.data.Profiles(this).shouldAsk()) { com.office212.liveglobe.data.Profiles.askedThisRun = true; state.open(com.office212.liveglobe.ui.Page.Profiles) }
        intent.getStringExtra("view")?.let { openView(it) }
        if (savedInstanceState == null) handleLink(intent)
        @Suppress("DEPRECATION") (lastCustomNonConfigurationInstance as? Kept)?.let { restore(it) }
        // a child opens the app on the children's rows
        if (state.settings.kids && state.pages.isEmpty()) state.feedOpen = true
        // listening statistics, the passport and achievements, as the site counts them: every 15 s of playback
        state.stats.continentOf = { cc -> state.catalog.byA2[cc]?.continent ?: "" }
        state.stats.favoritesCount = { state.library.favorites.size }
        state.stats.onBadge = { id -> state.stats.all.firstOrNull { it.id == id }?.let { b ->
            state.toast((if (state.hebrew) "הישג חדש: " else "New achievement: ") + (if (state.hebrew) b.he else b.en), if (state.hebrew) "לכל ההישגים" else "All achievements") { state.open(com.office212.liveglobe.ui.Page.Stats) } } }
        lifecycleScope.launch { while (true) { kotlinx.coroutines.delay(15_000); val s = radio.station; if (s != null && radio.status == com.office212.liveglobe.playback.Radio.Status.LIVE && !com.office212.liveglobe.ui.isMystery(s)) state.stats.add(s, 15) } }

        watchNetwork()
        updatedToast(savedInstanceState == null)
        pipActions()
        installMotionRecomposer()
        // the chosen look before the first frame, so nothing is drawn twice and no other theme flashes by
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        com.office212.liveglobe.ui.applyLook(state.settings, dark, null, systemMotion)
        motionOn = com.office212.liveglobe.ui.LG.motion
        globe.renderer.lightSky = com.office212.liveglobe.ui.LG.Light
        globeLook(); globeSpin()

        setContent {
            // the playing station lights up on the globe
            LaunchedEffect(Unit) { snapshotFlow { radio.station to (radio.status == com.office212.liveglobe.playback.Radio.Status.LIVE) }.collect { (s, live) -> state.nowPlaying(s, live) } }
            LaunchedEffect(Unit) { snapshotFlow { state.selected }.collect { globe.idleSpinAllowed = it == null } }
            // the site's look settings, applied live
            val st = state.settings
            val sysDark = androidx.compose.foundation.isSystemInDarkTheme()
            LaunchedEffect(st.theme, st.accent, st.accentCustom, st.contrast, st.radius, st.cards, st.radioShape, st.motion, sysDark, radio.station?.id, st.stationAccent,
                st.haptics, st.tvScreen, st.saver, st.tvLogos, systemMotion) {
                com.office212.liveglobe.ui.applyLook(st, sysDark, radio.station?.name, systemMotion)
                motionOn = com.office212.liveglobe.ui.LG.motion; globe.still = !motionOn
                val light = com.office212.liveglobe.ui.LG.Light
                enableEdgeToEdge(
                    statusBarStyle = if (light) androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) else androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (light) androidx.activity.SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) else androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
                globe.renderer.lightSky = light; globe.requestRender()
            }
            // the site's globe settings
            LaunchedEffect(st.stars, st.labels, st.lights, st.dayNight, st.graticule) {
                globeLook()
            }
            // data saver lights fewer stations on the globe
            LaunchedEffect(st.saver) { state.rebuildScene(); limitVideo() }
            // the floating window's buttons follow what plays
            LaunchedEffect(radio.status, radio.station?.id, radio.isTv, state.tvOpen, st.autoPip, radio.videoSize, radio.audioOnly) { updatePip() }
            LaunchedEffect(st.spin, st.spinSpeed, com.office212.liveglobe.ui.LG.motion) { globeSpin() }
            val dens = androidx.compose.ui.platform.LocalDensity.current
            // TV-screen mode: bigger type, as the site's body.tv-ui
            val scale = when (st.font) { "small" -> 0.9f; "big" -> 1.14f; "huge" -> 1.3f; else -> 1f } * (if (st.tvScreen) 1.18f else 1f)
            androidx.compose.runtime.CompositionLocalProvider(com.office212.liveglobe.ui.LocalHebrew provides state.hebrew,
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(dens.density, dens.fontScale * scale)) {
                androidx.compose.material3.MaterialTheme(colorScheme = if (com.office212.liveglobe.ui.LG.Light) androidx.compose.material3.lightColorScheme(primary = com.office212.liveglobe.ui.LG.Accent, background = com.office212.liveglobe.ui.LG.Night, surface = com.office212.liveglobe.ui.LG.Surface)
                    else androidx.compose.material3.darkColorScheme(primary = com.office212.liveglobe.ui.LG.Accent, background = com.office212.liveglobe.ui.LG.Night, surface = com.office212.liveglobe.ui.LG.Surface)) {
                    val ui = act.tv!!
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                        val full = state.tvFull; val pip = state.pip
                        MainScreen(state, radio, globe, hud, androidx.compose.runtime.remember(full, pip) { act.copy(tv = com.office212.liveglobe.ui.TvUi(full, pip, ui.setFull, ui.enterPip, ui.close, ui.screenshot)) })
                        // radio in the floating window: art and name, the window's own ⏮ ▶ ⏭ (W424)
                        if (state.pip && radio.station != null && !radio.isTv) com.office212.liveglobe.ui.RadioPip(state, radio)
                    }
                }
            }
        }
    }

    /** the slow turn, unless it or all motion is switched off (W34) */
    private fun globeSpin() {
        globe.spinEnabled = state.settings.spin && com.office212.liveglobe.ui.LG.motion
        globe.spinSpeed = when (state.settings.spinSpeed) { "slow" -> 0.5; "fast" -> 2.2; else -> 1.0 }
    }
    private fun globeLook() {
        val st = state.settings; val r = globe.renderer
        r.showStars = st.stars; r.showLabels = st.labels; r.showLights = st.lights; r.dayNight = st.dayNight; r.graticule = st.graticule
        r.skin = com.office212.liveglobe.globe.GlobeRenderer.SKIN_IDS.indexOf(st.skin).coerceAtLeast(0); r.sunMark = st.sunMark
        globe.requestRender()
    }

    // ---------------- the website's addresses: ?c ?s ?t&c ?u&n&k ?view ?do ?filter #import ----------------
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent); setIntent(intent)
        if (!::state.isInitialized) return
        intent.getStringExtra("view")?.let { openView(it) }
        handleLink(intent)
    }
    private fun handleLink(i: android.content.Intent) {
        val u = i.data ?: return
        val url = u.toString()
        // kids mode: a link (or a shortcut on the app's icon) is no way round the parent's question
        if (state.settings.kids) {
            if (u.query != null || u.fragment != null) state.toast(if (he()) "מצב ילדים פעיל. קישורים נפתחים אחרי היציאה ממנו" else "Kids mode is on. Links open after leaving it")
            return
        }
        if (com.office212.liveglobe.ui.handleImportLink(state, url)) return
        val q = { k: String -> u.getQueryParameter(k)?.takeIf { it.isNotBlank() } }
        val cat = state.catalog
        // a link shows what it names: whatever page or player was open gets out of the way
        if (listOf("c", "s", "t", "u", "do", "filter").any { q(it) != null }) { state.home(); state.sheet = null; state.feedOpen = false
            // a shared stream opens in the full player; any other link leaves a playing channel in the floating window
            if (state.tvOpen) state.tvMini = listOf("s", "t", "u").all { q(it) == null } }
        q("filter")?.takeIf { it in listOf("all", "radio", "tv") }?.let { state.settings.filter = it; state.feedOpen = true }
        q("c")?.uppercase()?.let { cc -> cat.byA2[cc]?.let { c -> state.load(cc); state.loadTv(cc)
            synchronized(globe.cam) { globe.cam.lat = c.lat.coerceIn(-60.0, 60.0); globe.cam.lon = c.lng }
            if (q("t") == null) openCountry(c) } }
        q("s")?.let { id -> lifecycleScope.launch {
            val s = runCatching { state.radio.byUuid(cat, id) }.getOrNull()
            if (s == null) state.toast(if (he()) "התחנה לא נמצאה" else "Station not found")
            else { cat.byA2[s.cc]?.let { state.select(it) }; play(s) }
        } }
        q("t")?.let { ch -> q("c")?.uppercase()?.let { cc -> lifecycleScope.launch {
            state.loadTv(cc)
            var n = 0
            while (state.tvLoading[cc] == true && n++ < 60) kotlinx.coroutines.delay(250)
            val s = state.tvStations[cc]?.firstOrNull { it.ch.equals(ch, true) || it.id.endsWith(ch) }
            if (s == null) state.toast(if (he()) "הערוץ לא נמצא" else "Channel not found") else play(s)
        } } }
        q("u")?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let { su ->
            val tv = q("k") == "tv"
            val s = com.office212.liveglobe.data.Station("c:$su", (q("n") ?: (if (he()) "שידור משותף" else "Shared stream")).take(80), su, emptyList(), "", "", emptyList(), "", 0, null, null, 0, 0, null, Int.MAX_VALUE, kind = if (tv) "tv" else "radio")
            // as on the site: a shared TV link starts, a shared radio link waits paused for a tap
            if (tv) play(s) else { radio.preview(s, com.office212.liveglobe.playback.Radio.Status.PAUSED); radio.stage(s, "") }
        }
        q("view")?.let { openView(it) }
        when (q("do")) { "surprise" -> act.surprise(); "tour" -> act.tour() }
    }
    /** the site's ?view= names */
    private fun openView(v: String) {
        if (state.settings.kids) return
        val page: com.office212.liveglobe.ui.Page? = when (v) {
            "search" -> PageX.Search(); "browse" -> PageX.Discover; "settings" -> PageX.Settings; "countries" -> PageX.Countries()
            "eq" -> PageX.Equalizer; "library" -> PageX.Library(); "stats" -> PageX.Stats; "passport" -> PageX.Passport; "add" -> PageX.AddStation()
            "palette" -> PageX.Palette; "game" -> PageX.Game; "explore" -> PageX.Explore; "home" -> PageX.HomeEditor; "clock2" -> PageX.WorldClock
            "car" -> PageX.Car; "clock" -> PageX.NightClock; "alarms" -> PageX.Alarms; "profiles" -> PageX.Profiles; "features" -> PageX.WhatsNew
            "about" -> PageX.About; "keys" -> PageX.Shortcuts; "transfer" -> PageX.Transfer; "near" -> PageX.NearMe
            "more" -> { act.globeOp("more", null); null }
            "tv" -> { state.settings.filter = "tv"; state.feedOpen = true; null }
            else -> null
        }
        page?.let { state.open(it) }
    }

    // ---------------- start, still listening, skip dead, shake (the site's settings) ----------------
    private var dead = 0
    override fun onUserInteraction() { super.onUserInteraction(); com.office212.liveglobe.playback.PlaybackService.touched() }
    private fun startBehaviour(fresh: Boolean) {
        val st = state.settings
        // start country: the last chosen, or always the same one
        val startCc = if (st.startMode == "fixed") st.startCc else st.lastCc
        state.catalog.byA2[startCc]?.let { c -> state.focus = c; synchronized(globe.cam) { globe.cam.lat = c.lat.coerceIn(-60.0, 60.0); globe.cam.lon = c.lng } }
        if (fresh && st.onboarded.isEmpty() && state.library.favorites.isEmpty() && state.library.recent.isEmpty() && !st.kids && getSharedPreferences("lg", MODE_PRIVATE).getString("seenVersion", null) == null && intent.data == null && !intent.hasExtra("home_cc")) state.open(com.office212.liveglobe.ui.Page.Onboarding)
        // the last radio station waits in the bar, or starts by itself
        // (as on the site: the newest item of the history, when it is radio; a link that brings its own station goes first)
        val past = state.library.recent.filter { !it.isTv }
        if (fresh && radio.station == null && !linked(intent) &&
            // unless something kept playing while the app was closed (or an alarm started it)
            (if (st.autoplay) !com.office212.liveglobe.playback.PlaybackService.playing else st.resumeLast && !com.office212.liveglobe.playback.PlaybackService.busy)) state.library.recent.firstOrNull()?.takeIf { !it.isTv && (!st.kids || state.library.isFavorite(it.id)) }?.let { s ->
            state.queue = past
            if (st.autoplay) play(s) else { radio.preview(s, com.office212.liveglobe.playback.Radio.Status.PAUSED); radio.stage(s, state.countryName(state.catalog.byA2[s.cc])) }
        }
        // "עדיין מאזינים?": PlaybackService pauses after 2 or 4 hours without a touch, also with the app closed; the question waits here
        lifecycleScope.launch { snapshotFlow { com.office212.liveglobe.playback.PlaybackService.stillAsk }.collect { ask -> if (ask) {
            com.office212.liveglobe.playback.PlaybackService.stillAsk = false
            state.sheet = com.office212.liveglobe.ui.SheetSpec(if (he()) "עדיין מאזינים?" else "Still listening?", listOf(
                com.office212.liveglobe.ui.SheetItem(if (he()) "כן, להמשיך" else "Yes, carry on", com.office212.liveglobe.ui.Icon.Play) { radio.toggle() },
                com.office212.liveglobe.ui.SheetItem(if (he()) "לעצור" else "Stop", com.office212.liveglobe.ui.Icon.Stop) { radio.stop() }))
        } } }
        lifecycleScope.launch {
            var wasDead = false
            while (true) {
                kotlinx.coroutines.delay(2000)
                // skip what won't start: next in the list, at most four in a row
                if (radio.status == com.office212.liveglobe.playback.Radio.Status.LIVE) dead = 0
                val isDead = radio.status == com.office212.liveglobe.playback.Radio.Status.DEAD || radio.status == com.office212.liveglobe.playback.Radio.Status.BLOCKED
                if (isDead && !wasDead) radio.station?.let { s -> if (s.id !in state.deadNow) state.deadNow.add(s.id) }
                if (isDead && !wasDead) radio.station?.let { s ->
                    val skip = if (s.isTv) st.tvSkipDead else st.skipDead
                    val q = state.queue; val i = q.indexOfFirst { it.id == s.id }
                    if (skip && dead < 4 && i >= 0 && q.size > 1) {
                        // at most four in a row, past what already failed; play() starts the count over, so it is put back after it
                        val n = dead + 1; val next = (1 until q.size).map { q[(i + it) % q.size] }.firstOrNull { it.id !in state.deadNow } ?: q[(i + 1) % q.size]
                        android.util.Log.i("LiveGlobe", "told: ${s.name} won't start, moving to ${next.name}")
                        state.toast(if (he()) "${s.name} לא עולה, עוברים ל${next.name}" else "${s.name} won't start, moving to ${next.name}")
                        play(next); dead = n
                    }
                }
                wasDead = isDead
                if (radio.status == com.office212.liveglobe.playback.Radio.Status.LIVE) radio.station?.let { state.deadNow.remove(it.id) }
            }
        }
    }

    /** Shake for a surprise: the motion sensor runs only while the setting is on and the app is on screen. */
    private fun shakeLoop() {
        val sm = getSystemService(SENSOR_SERVICE) as android.hardware.SensorManager
        val acc = sm.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER) ?: return
        var lastShake = 0L
        val listener = object : android.hardware.SensorEventListener {
            override fun onSensorChanged(e: android.hardware.SensorEvent) {
                val g = Math.sqrt((e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]).toDouble())
                if (g > 30 && SystemClock.uptimeMillis() - lastShake > 4000) { lastShake = SystemClock.uptimeMillis(); act.surprise() }
            }
            override fun onAccuracyChanged(s: android.hardware.Sensor?, a: Int) {}
        }
        val life = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) sm.unregisterListener(listener)
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME && state.settings.shake) sm.registerListener(listener, acc, android.hardware.SensorManager.SENSOR_DELAY_UI)
        }
        lifecycle.addObserver(life)
        lifecycleScope.launch { snapshotFlow { state.settings.shake }.collect { on ->
            sm.unregisterListener(listener)
            if (on && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) sm.registerListener(listener, acc, android.hardware.SensorManager.SENSOR_DELAY_UI)
        } }
    }

    // ---------------- surprise, tour, roulette, globe commands (the site's discover.js) ----------------
    private fun he() = state.hebrew
    private fun surpriseWith(kind: String, v: String?) {
        lifecycleScope.launch {
            try {
                val cat = state.catalog
                when (kind) {
                    "tv" -> {
                        val pool = state.lists.load(cat, com.office212.liveglobe.data.ListDef("alltv"), "random", 0, state.settings.saver).items.filter { !it.geoBlocked && it.cc.isNotEmpty() }
                        pool.shuffled().take(12).let { if (it.isNotEmpty()) play(it[0], it) }
                    }
                    "world" -> { val l = state.radio.query(cat, emptyMap(), "random", 0, 30); state.visible(l).firstOrNull()?.let { play(it, l) } }
                    "tag" -> { val l = state.radio.query(cat, mapOf("tag" to (v ?: "pop")), "random", 0, 30); l.firstOrNull()?.let { play(it, l) } }
                    "favs" -> { val f = state.library.favorites; if (f.isEmpty()) state.toast(if (he()) "אין עדיין מועדפים להגריל מהם" else "No favourites to pick from yet") else play(f.random(), f) }
                    "continent" -> {
                        val pool = cat.countries.filter { it.continent == v && (state.counts[it.a2] ?: 4) > 3 }
                        pool.randomOrNull()?.let { c -> openCountry(c); val l = state.radio.query(cat, mapOf("countrycode" to c.a2), "random", 0, 30); l.firstOrNull()?.let { play(it, l) } }
                    }
                    else -> { // country
                        val c = state.selected ?: state.focus ?: state.home ?: return@launch
                        val l = state.stations[c.a2] ?: state.radio.fetchCountry(cat, c.a2)
                        state.visible(l).take(40).randomOrNull()?.let { play(it, l) }
                    }
                }
            } catch (e: Exception) { state.toast(if (he()) "לא הצלחנו להגריל עכשיו. כדאי לבדוק את החיבור." else "Couldn't pick one right now. Check the connection.") }
        }
    }
    private var tourJob: kotlinx.coroutines.Job? = null
    private fun toggleTour() {
        if (tourJob != null) { tourJob?.cancel(); tourJob = null; state.touring = false; state.toast(if (he()) "המסע הסתיים" else "The tour ended"); return }
        state.touring = true
        tourJob = lifecycleScope.launch {
            while (true) {
                val pool = state.counts.filter { (cc, n) -> n > 8 && state.catalog.byA2[cc] != null && cc != state.selected?.a2 }.keys.toList()
                pool.randomOrNull()?.let { cc -> state.catalog.byA2[cc]?.let { c ->
                    openCountry(c)
                    runCatching { state.radio.query(state.catalog, mapOf("countrycode" to cc), "random", 0, 30) }.getOrNull()?.let { l -> state.visible(l).firstOrNull()?.let { play(it, l) } }
                } }
                kotlinx.coroutines.delay(state.settings.tourPace * 1000L)
            }
        }
        state.toast(if (he()) "יוצאים למסע: מדינה חדשה כל ${state.settings.tourPace} שניות" else "Off we go: a new country every ${state.settings.tourPace} seconds")
    }
    private fun roulette() {
        state.home(); state.select(null)
        val pool = state.catalog.countries.filter { it.continent != "AN" && (state.counts.isEmpty() || (state.counts[it.a2] ?: 0) > 3) }
        val c = pool.randomOrNull() ?: return
        globe.spinTo(c.lat, c.lng, 2)
        window.decorView.postDelayed({ openCountry(c); state.toast(com.office212.liveglobe.ui.flagOf(c.a2) + (if (he()) " נחתנו ב" else " We landed in ") + state.countryName(c)) }, if (com.office212.liveglobe.ui.LG.motion) 3400 else 50)
    }
    private fun globeOp(op: String, arg: Any?) {
        when (op) {
            "roulette" -> roulette()
            "reset" -> (state.selected ?: state.focus ?: state.home)?.let { globe.flyTo(it.lat, it.lng, com.office212.liveglobe.globe.Camera.DEFAULT_DIST) }
            "save" -> { globe.renderer.capture = { bmp: android.graphics.Bitmap -> runOnUiThread { saveImage(bmp, "live-globe-" + ((state.selected ?: state.focus ?: state.home)?.a2 ?: "world")) } }; globe.requestRender() }
            "time" -> { globe.renderer.timeShiftHours = (arg as? Float) ?: 0f; globe.requestRender() }
            "explore" -> exploreOn(if (arg == null) exploreJob == null else arg == true)
            "more" -> state.sheet = com.office212.liveglobe.ui.moreSheet(state, act, he())
            "pip" -> if (radio.station == null) state.toast(if (he()) "קודם מנגנים משהו, ואז אפשר חלון צף" else "Play something first") else enterPip()
            "kids" -> setKids(arg == true)
            "stop" -> radio.stop()
            "show" -> (arg as? com.office212.liveglobe.data.Country)?.let { globe.flyTo(it.lat, it.lng) }
        }
    }
    /** Kids mode (W413–W415): leaving it needs a sum or the parent PIN. */
    private fun setKids(on: Boolean) {
        if (on) {
            // what a grown-up had on goes, unless it is a favourite: next and previous would walk on through their list
            radio.station?.let { if (!state.library.isFavorite(it.id)) { state.tvOpen = false; setTvFull(false); radio.stop() } }
            if (radio.station == null) com.office212.liveglobe.playback.PlayQueue.clear(this)
            state.stopTour(); radio.forgetPrevious(); state.queue = state.library.orderedFavorites()
            state.settings.kids = true; state.home(); state.multiOpen = false; state.select(null); state.feedOpen = true
            state.toast(if (he()) "מצב ילדים פעיל: רק תוכן לילדים" else "Kids mode is on: children's content only"); return
        }
        com.office212.liveglobe.ui.parentGate(state) { state.settings.kids = false; state.toast(if (he()) "יצאתם ממצב ילדים" else "Left kids mode") }
    }
    /** Explore mode: after the globe stops, load stations around the middle and play the one under the crosshair. */
    private var exploreJob: kotlinx.coroutines.Job? = null
    private fun exploreOn(on: Boolean) {
        val was = exploreJob != null
        exploreJob?.cancel(); exploreJob = null; state.exploreName = ""; state.exploreSub = ""
        if (!on) {
            // leaving explore mode stays with the country under the crosshair, without flying anywhere
            if (was) { val (lat, lon) = synchronized(globe.cam) { globe.cam.lat to globe.cam.lon }; globe.geoCountry(lat, lon)?.let { state.catalog.byNum[it] }?.let { state.focus = it; state.select(it) } }
            return
        }
        globe.idleSpinAllowed = false
        exploreJob = lifecycleScope.launch {
            var lastKey = ""; var lastId = ""
            while (true) {
                kotlinx.coroutines.delay(400)
                val (lat, lon, d, moving) = synchronized(globe.cam) { listOf(globe.cam.lat, globe.cam.lon, globe.cam.dist, if (globe.cam.moving || globe.cam.touching) 1.0 else 0.0) }
                if (moving == 1.0) continue
                val key = "%.1f,%.1f,%.2f".format(lat, lon, d); if (key == lastKey) continue; lastKey = key
                val l = runCatching { state.radio.near(state.catalog, lat, lon, (600_000 * (d - 1) / (com.office212.liveglobe.globe.Camera.DEFAULT_DIST - 1)).toInt().coerceIn(60_000, 900_000)) }.getOrNull() ?: continue
                val near = l.filter { it.lat != null }.minByOrNull { com.office212.liveglobe.globe.Camera.greatCircle(lat, lon, it.lat!!, it.lng!!) }
                val cc = globe.geoCountry(lat, lon)?.let { state.catalog.byNum[it] }
                state.exploreName = near?.name ?: (if (he()) "אין תחנה מתחת לכוונת" else "No station under the crosshair")
                state.exploreSub = state.countryName(state.catalog.byA2[near?.cc ?: ""] ?: cc) .ifEmpty { if (he()) "סובבו עוד קצת" else "Turn a little more" }
                if (near != null && near.id != lastId) { lastId = near.id; state.stations[near.cc] = (state.stations[near.cc] ?: emptyList()).let { if (it.any { x -> x.id == near.id }) it else it + near }; state.rebuildScene(); play(near, l) }
            }
        }
    }
    private fun saveImage(bmp: android.graphics.Bitmap, name: String) {
        try {
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "$name-${System.currentTimeMillis()}.png"); put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LiveGlobe")
            }
            val uri = contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw java.io.IOException()
            contentResolver.openOutputStream(uri)!!.use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            state.toast(if (he()) "התמונה נשמרה בתמונות" else "Saved to Pictures")
        } catch (e: Exception) { state.toast(if (he()) "לא הצלחנו לשמור את התמונה" else "Could not save the picture") }
    }
    private fun play(s: com.office212.liveglobe.data.Station, queue: List<com.office212.liveglobe.data.Station>) { state.queue = queue; play(s) }

    private lateinit var act: Actions

    private val reported = HashSet<String>()
    private fun play(s: com.office212.liveglobe.data.Station) {
        // the site's per-station volume memory (written when the person moves the volume, AppState.keepVolume)
        state.volumeFor(s.id)?.let { radio.changeVolume(it) }
        limitVideo()
        // "מעבר למקור חלופי" (W382) and the TV's "מקור חלופי לערוץ שלא עולה" (W388): off means only the station's own address
        val useAlts = if (s.isTv) state.settings.tvAlt else state.settings.altSource
        radio.play(if (useAlts || s.alts.isEmpty()) s else s.copy(alts = emptyList()), state.countryName(state.catalog.byA2[s.cc]))
        // the site counts a play in the directory (url/<uuid>) once per station per session
        if (s.id.startsWith("r:") && reported.add(s.id)) lifecycleScope.launch { state.radio.click(s.id.removePrefix("r:")) }
        dead = 0
        if (s.isTv) { state.rememberTv(s); state.tvOpen = true; state.playerOpen = false }
        else if (state.tvOpen) { state.tvOpen = false; setTvFull(false) }
        updatePip()
    }

    /** data saver: TV up to 480p; switched off, the limit goes too, also for what is already playing */
    private fun limitVideo() {
        val c = radio.controller ?: return
        val small = state.settings.saver
        val p = c.trackSelectionParameters
        if (small == (p.maxVideoHeight == 480)) return
        c.trackSelectionParameters = p.buildUpon().apply { if (small) setMaxVideoSize(854, 480) else clearVideoSizeConstraints() }.build()
    }

    // ---------------- TV: full screen, picture in picture, keys ----------------
    private fun setTvFull(full: Boolean, turned: Boolean = false) {
        state.tvFull = full
        val ctl = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        if (full) {
            ctl.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctl.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            if (state.settings.orient && !turned) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ctl.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    /** Turning the phone sideways while watching goes full screen, and turning it upright comes back, as video apps do. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!::state.isInitialized) return
        // a picture-in-picture window is wider than tall, which is not the phone being turned
        if (isInPictureInPictureMode || state.tvMini) return
        val land = newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (state.tvOpen && radio.isTv && land != state.tvFull && requestedOrientation == android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) setTvFull(land, turned = true)
    }

    private fun pipParams(): android.app.PictureInPictureParams {
        val b = android.app.PictureInPictureParams.Builder()
        if (radio.station != null && !radio.isTv) {
            // radio: the site's 340×150 mini window with ⏮ ▶ ⏭
            b.setAspectRatio(android.util.Rational(34, 15)).setActions(radioPipActions())
            if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(false)
            return b.build()
        }
        b.setActions(emptyList())
        val vs = radio.videoSize
        val ratio = if (vs.width > 0 && vs.height > 0) android.util.Rational(vs.width, vs.height) else android.util.Rational(16, 9)
        b.setAspectRatio(if (ratio.toFloat() in 0.42f..2.38f) ratio else android.util.Rational(16, 9))
        if (Build.VERSION.SDK_INT >= 31) b.setAutoEnterEnabled(state.settings.autoPip && radio.isTv && state.tvOpen && !radio.audioOnly && radio.status != com.office212.liveglobe.playback.Radio.Status.PAUSED)
        return b.build()
    }
    private fun updatePip() { if (Build.VERSION.SDK_INT >= 26) try { setPictureInPictureParams(pipParams()) } catch (_: Exception) {} }
    private fun enterPip() {
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) { state.toast(if (state.hebrew) "המכשיר לא תומך בתמונה בתוך תמונה" else "This device has no picture-in-picture"); return }
        // refused: switched off for the app in the phone's settings, or the phone will not do it now
        val ok = try { enterPictureInPictureMode(pipParams()) } catch (_: Exception) { false }
        if (!ok) state.toast(if (state.hebrew) "תמונה בתוך תמונה לא זמינה כרגע. אפשר לבדוק שהיא מותרת לאפליקציה בהגדרות הטלפון" else "Picture-in-picture isn't available now. Check that the phone's settings allow it for this app")
    }
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // before Android 12 there is no automatic entry: go into PiP when the person leaves while watching
        if (Build.VERSION.SDK_INT < 31 && ::state.isInitialized && state.settings.autoPip && radio.isTv && state.tvOpen && radio.status == com.office212.liveglobe.playback.Radio.Status.LIVE) enterPip()
    }
    override fun onPictureInPictureModeChanged(inPip: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(inPip, newConfig)
        if (!::state.isInitialized) return
        state.pip = inPip; if (inPip) state.sheet = null
        // the window was closed with its ✕ (the app stays stopped) rather than opened back up: a closed television makes no sound
        if (!inPip && radio.isTv && !lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) act.tv?.close?.invoke()
    }

    /** A keyboard, a TV remote or a game pad: up/down change channel, digits type a channel number, backspace goes to the last channel. */
    private var digits = ""
    private val digitRun = Runnable { val n = digits.toIntOrNull() ?: 0; digits = ""; state.tvNumber = ""; radio.station?.let { com.office212.liveglobe.ui.tvByNumber(state, it, n) { c -> play(c) } } }
    override fun dispatchKeyEvent(e: android.view.KeyEvent): Boolean {
        // never while typing: letters go to the field (the palette, search, a prompt)
        if (::state.isInitialized && typing()) return super.dispatchKeyEvent(e)
        if (e.action == android.view.KeyEvent.ACTION_DOWN && ::state.isInitialized && state.tvOpen && radio.isTv && !state.tvMini && state.pages.isEmpty() && state.sheet == null) {
            fun step(d: Int) { com.office212.liveglobe.ui.tvStep(state, radio.station!!, d)?.let { play(it) } }
            when (e.keyCode) {
                android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_CHANNEL_UP, android.view.KeyEvent.KEYCODE_PAGE_UP -> { step(-1); return true }
                android.view.KeyEvent.KEYCODE_DPAD_DOWN, android.view.KeyEvent.KEYCODE_CHANNEL_DOWN, android.view.KeyEvent.KEYCODE_PAGE_DOWN -> { step(1); return true }
                android.view.KeyEvent.KEYCODE_DEL, android.view.KeyEvent.KEYCODE_LAST_CHANNEL -> { com.office212.liveglobe.ui.lastChannel(state, radio) { play(it) }; return true }
                // L: the channel list, I: stream statistics, A: the next picture fit (tvplus.js, W446)
                android.view.KeyEvent.KEYCODE_L -> { state.tvDrawer = !state.tvDrawer; return true }
                android.view.KeyEvent.KEYCODE_I -> { state.tvStats = !state.tvStats; return true }
                android.view.KeyEvent.KEYCODE_A -> {
                    val fits = listOf("contain" to (if (he()) "התאמה למסך" else "Fit the screen"), "cover" to (if (he()) "מילוי המסך" else "Fill the screen"), "fill" to (if (he()) "מתיחה" else "Stretch"))
                    val i2 = (fits.indexOfFirst { it.first == state.settings.tvFit } + 1) % fits.size
                    state.settings.tvFit = fits[i2].first; state.toast((if (he()) "יחס תמונה: " else "Aspect: ") + fits[i2].second); return true
                }
                in android.view.KeyEvent.KEYCODE_0..android.view.KeyEvent.KEYCODE_9 -> {
                    digits = (digits + (e.keyCode - android.view.KeyEvent.KEYCODE_0)).takeLast(4); state.tvNumber = digits
                    window.decorView.removeCallbacks(digitRun); window.decorView.postDelayed(digitRun, 1400); return true
                }
            }
        }
        // TV-screen mode (W418, W456): the arrows move the focus between buttons and cards, nearest in that direction first
        if (::state.isInitialized && state.settings.tvScreen && !(state.tvOpen && radio.isTv && !state.tvMini) && e.keyCode in ARROWS) return super.dispatchKeyEvent(e)
        if (e.action == android.view.KeyEvent.ACTION_DOWN && ::state.isInitialized && globeKeys(e)) return true
        if (e.action == android.view.KeyEvent.ACTION_DOWN && ::state.isInitialized && keyboard(e)) return true
        return super.dispatchKeyEvent(e)
    }
    private val ARROWS = setOf(android.view.KeyEvent.KEYCODE_DPAD_UP, android.view.KeyEvent.KEYCODE_DPAD_DOWN, android.view.KeyEvent.KEYCODE_DPAD_LEFT, android.view.KeyEvent.KEYCODE_DPAD_RIGHT)
    /** a text field has the focus: a Compose field is no EditText, but it holds an input connection while focused */
    private fun typing(): Boolean = state.prompt != null || currentFocus is android.widget.EditText ||
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager).isAcceptingText

    /**
     * The globe from the keyboard when nothing is open over it (globe.js, W455): ← → turn it 12° (less up close), + / = / − zoom ×1.3,
     * and after the globe was touched or turned by keys ↑ ↓ tilt it and Enter opens the country in the middle.
     */
    private var lastGlobeKey = 0L
    private fun globeKeys(e: android.view.KeyEvent): Boolean {
        if (state.pages.isNotEmpty() || state.feedOpen || state.sheet != null || state.playerOpen || (state.tvOpen && radio.isTv && !state.tvMini) || state.multiOpen) return false
        val now = SystemClock.uptimeMillis()
        val focused = now - maxOf(lastGlobeKey, globe.cam.lastInteraction) < 8000
        val c = e.unicodeChar.toChar()
        val step = 12.0 * ((globe.cam.dist - 1.0) / (com.office212.liveglobe.globe.Camera.DEFAULT_DIST - 1.0)).coerceIn(0.15, 1.6)
        fun turn(dLat: Double, dLon: Double) {
            synchronized(globe.cam) { val cam = globe.cam; cam.flyTo((cam.lat + dLat).coerceIn(-80.0, 80.0), cam.lon + dLon, cam.dist, 0.3); cam.lastInteraction = now }
            globe.requestRender()
        }
        when {
            e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_LEFT -> turn(0.0, -step)
            e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_RIGHT -> turn(0.0, step)
            e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP && focused -> turn(step, 0.0)
            e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN && focused -> turn(-step, 0.0)
            c == '+' || c == '=' || e.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ADD || e.keyCode == android.view.KeyEvent.KEYCODE_ZOOM_IN -> globe.zoomStep(1.3)
            c == '-' || e.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_SUBTRACT || e.keyCode == android.view.KeyEvent.KEYCODE_ZOOM_OUT -> globe.zoomStep(1 / 1.3)
            (e.keyCode == android.view.KeyEvent.KEYCODE_ENTER || e.keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER || e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER) && focused -> {
                val (lat, lon) = synchronized(globe.cam) { globe.cam.lat to globe.cam.lon }
                val country = globe.geoCountry(lat, lon)?.let { state.catalog.byNum[it] }
                if (country != null) openCountry(country) else state.toast(if (he()) "אין מדינה במרכז הגלובוס" else "No country in the middle of the globe")
            }
            else -> return false
        }
        lastGlobeKey = now
        return true
    }

    /** The website's keyboard shortcuts, for a phone with a keyboard or a tablet (W429–W454). Never while typing. */
    private var muteBefore = 1f
    private fun keyboard(e: android.view.KeyEvent): Boolean {
        if (currentFocus is android.widget.EditText || state.prompt != null) return false
                val he = he()
        if (e.isCtrlPressed || e.isMetaPressed) { if (e.keyCode == android.view.KeyEvent.KEYCODE_K && !state.settings.kids) { state.open(PageX.Palette); return true }; return false }
        val c = e.unicodeChar.toChar()
        // kids mode: the site hides the menus and pages; on a keyboard only play, next, previous, mute and full screen stay
        if (state.settings.kids && !(e.keyCode == android.view.KeyEvent.KEYCODE_SPACE || e.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE || e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP ||
                e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN || c in "nNpPmMfF123456789")) return false
        val s = radio.station
        // the site's `!overlay.isOpen`: with a page open these keys do nothing, instead of piling pages up
        val free = state.pages.isEmpty() && state.sheet == null
        fun vol(d: Float) { val v = (Math.round((radio.volume + d) * 20) / 20f).coerceIn(0f, 1f); radio.changeVolume(v); state.keepVolume(s?.id, v); state.toast((if (he) "עוצמה " else "Volume ") + "${Math.round(v * 100)}%") }
        when {
            e.keyCode == android.view.KeyEvent.KEYCODE_SPACE -> radio.toggle()
            // Esc closes what is on top; with only the globe left it does nothing (Android's own Back leaves the app, the site's Esc does not)
            e.keyCode == android.view.KeyEvent.KEYCODE_ESCAPE -> if (onBackPressedDispatcher.hasEnabledCallbacks()) onBackPressedDispatcher.onBackPressed()
            e.keyCode == android.view.KeyEvent.KEYCODE_DEL -> com.office212.liveglobe.ui.lastChannel(state, radio) { play(it) }
            e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_UP && !state.tvOpen && state.pages.isEmpty() -> vol(.05f)
            e.keyCode == android.view.KeyEvent.KEYCODE_DPAD_DOWN && !state.tvOpen && state.pages.isEmpty() -> vol(-.05f)
            c in '1'..'9' && !state.tvFull -> state.library.orderedFavorites().let { f -> f.getOrNull(c - '1')?.let { play(it, f) } ?: state.toast(if (he) "אין מועדף מספר $c" else "No favourite number $c") }
            c == 'n' || c == 'N' -> radio.step(1)
            c == 'p' || c == 'P' -> radio.step(-1)
            c == 'm' || c == 'M' -> { if (radio.volume > 0f) { muteBefore = radio.volume; radio.changeVolume(0f); state.toast(if (he) "מושתק" else "Muted") } else { radio.changeVolume(muteBefore.coerceAtLeast(.1f)); state.toast(if (he) "הקול חזר" else "Sound on") } }
            c == 'f' || c == 'F' -> if (radio.isTv) { state.tvOpen = true; state.tvMini = false; setTvFull(!state.tvFull) }
            c == '/' -> state.open(PageX.Search())
            c == 't' || c == 'T' -> { val st = state.settings; st.theme = if (com.office212.liveglobe.ui.LG.Light) "night" else "light" }
            c == 'x' || c == 'X' -> if (state.pages.lastOrNull() is PageX.Explore) state.back() else if (free) state.open(PageX.Explore)
            c in "sScCbB,rReEyYgG?dDhHuU" && !free -> {}
            c == 's' || c == 'S' -> act.surprise()
            c == 'c' || c == 'C' -> state.open(PageX.Countries())
            c == 'b' || c == 'B' -> state.open(PageX.Discover)
            c == ',' -> state.open(PageX.Settings)
            c == 'r' || c == 'R' -> act.roulette()
            c == 'e' || c == 'E' -> state.open(PageX.Equalizer)
            c == 'y' || c == 'Y' -> state.open(PageX.Library())
            c == 'g' || c == 'G' -> state.open(PageX.Game)
            c == '?' -> state.open(PageX.Shortcuts)
            c == 'd' || c == 'D' -> state.open(PageX.Car)
            c == 'h' || c == 'H' -> state.open(PageX.NightClock)
            c == 'u' || c == 'U' -> act.globeOp("more", null)
            else -> return false
        }
        return true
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
        // kids mode: the globe turns to the country and names it; the list of everything it broadcasts stays closed
        if (state.settings.kids) { globe.flyTo(c.lat, c.lng); return }
        state.select(c)
        // the globe recentres into the space above the sheet, so the country flies to the true centre
        globe.flyTo(c.lat, c.lng)
    }

    /** Ask for the panel's fastest mode at the current resolution (120 Hz on the Galaxy S25 Ultra). */
    private fun preferHighRefreshRate() {
        val d = (if (Build.VERSION.SDK_INT >= 30) runCatching { display }.getOrNull() else null) ?: @Suppress("DEPRECATION") windowManager.defaultDisplay
        d ?: return
        val cur = d.mode
        val best = d.supportedModes.filter { it.physicalWidth == cur.physicalWidth && it.physicalHeight == cur.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = best.modeId }
    }

    // ---------------- network, update notice, floating radio window, motion ----------------
    /** The site's offline banner (W498): the phone's default network, followed live. When it comes back: "החיבור חזר" and the lists reload. */
    private var netCallback: android.net.ConnectivityManager.NetworkCallback? = null
    private fun watchNetwork() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        fun hasNet() = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        state.online = hasNet()
        val cb = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(n: android.net.Network) { runOnUiThread { setOnline(true) } }
            override fun onLost(n: android.net.Network) { runOnUiThread { setOnline(hasNet()) } }
        }
        try { cm.registerDefaultNetworkCallback(cb); netCallback = cb } catch (_: Exception) {}
    }
    private fun setOnline(on: Boolean) {
        if (on == state.online) return
        state.online = on
        if (on) {
            state.toast(if (he()) "החיבור חזר" else "Back online")
            state.rowCache.clear()
            state.failed.keys.filter { state.failed[it] == true }.forEach { state.load(it, force = true) }
            state.tvFailed.keys.filter { state.tvFailed[it] == true }.forEach { state.loadTv(it, force = true) }
            state.selected?.let { state.load(it.a2); state.loadTv(it.a2) }
        }
    }

    /** "גלובוס חי התעדכן לגרסה X" with "מה חדש?" on the first start after an update (the site's update toast, W501). */
    private fun updatedToast(fresh: Boolean) {
        val prefs = getSharedPreferences("lg", MODE_PRIVATE)
        val seen = prefs.getString("seenVersion", null)
        val now = BuildConfig.VERSION_NAME
        if (fresh && seen != null && seen != now && intent.data == null && !intent.hasExtra("view"))
            state.toast(if (he()) "גלובוס חי התעדכן לגרסה $now" else "Live Globe was updated to version $now", if (he()) "מה חדש?" else "What's new?") { state.open(PageX.WhatsNew) }
        // as on the site: remember the version once the app is in use, so a first start shows the welcome and not this
        if (state.library.favorites.isNotEmpty() || state.library.recent.isNotEmpty() || state.settings.onboarded.isNotEmpty() || seen != null) prefs.edit().putString("seenVersion", now).apply()
    }

    /** The floating radio window's ⏮ ▶ ⏭ (W424): the system draws them on the window and sends them here. */
    private val pipReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(c: Context, i: android.content.Intent) {
            if (!::state.isInitialized) return
            when (i.getStringExtra("do")) { "toggle" -> radio.toggle(); "next" -> radio.step(1); "prev" -> radio.step(-1) }
            updatePip()
        }
    }
    private fun pipActions() {
        androidx.core.content.ContextCompat.registerReceiver(this, pipReceiver, android.content.IntentFilter(PIP_ACTION), androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    private fun radioPipActions(): List<android.app.RemoteAction> {
        fun a(code: Int, what: String, icon: Int, title: String) = android.app.RemoteAction(android.graphics.drawable.Icon.createWithResource(this, icon), title, title,
            android.app.PendingIntent.getBroadcast(this, code, android.content.Intent(PIP_ACTION).setPackage(packageName).putExtra("do", what), android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT))
        val playing = radio.status == com.office212.liveglobe.playback.Radio.Status.LIVE || radio.status == com.office212.liveglobe.playback.Radio.Status.CONNECTING || radio.status == com.office212.liveglobe.playback.Radio.Status.RETRY
        return listOf(
            a(11, "prev", android.R.drawable.ic_media_previous, if (he()) "הקודם" else "Previous"),
            if (playing) a(12, "toggle", android.R.drawable.ic_media_pause, if (he()) "השהיה" else "Pause") else a(12, "toggle", android.R.drawable.ic_media_play, if (he()) "ניגון" else "Play"),
            a(13, "next", android.R.drawable.ic_media_next, if (he()) "הבא" else "Next"),
        )
    }

    /**
     * Animations (W358, W508): "לפי המכשיר" follows the phone's "remove animations", "בלי" turns them off. Compose reads the
     * duration scale from its recomposer, so the window gets one whose scale is 0 when motion is off: overlays, sheets, fades
     * and pulses then jump straight to their end.
     */
    @Volatile private var motionOn = true
    private var systemMotion by mutableStateOf(true)
    @Volatile private var systemScale = 1f
    private fun readSystemMotion() {
        systemScale = try { android.provider.Settings.Global.getFloat(contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) } catch (_: Exception) { 1f }
        systemMotion = systemScale > 0f
    }
    private var recomposer: androidx.compose.runtime.Recomposer? = null
    private fun installMotionRecomposer() {
        readSystemMotion()
        try {
            val scale = object : androidx.compose.ui.MotionDurationScale { override val scaleFactor: Float get() = if (motionOn) (if (systemScale > 0f) systemScale else 1f) else 0f }
            val base = androidx.compose.ui.platform.AndroidUiDispatcher.CurrentThread
            val clock = base[androidx.compose.runtime.MonotonicFrameClock]?.let { androidx.compose.runtime.PausableMonotonicFrameClock(it) }
            val ctx = base + (clock ?: kotlin.coroutines.EmptyCoroutineContext) + scale
            val r = androidx.compose.runtime.Recomposer(ctx)
            kotlinx.coroutines.CoroutineScope(ctx).launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { r.runRecomposeAndApplyChanges() }
            lifecycle.addObserver(androidx.lifecycle.LifecycleEventObserver { _, ev ->
                when (ev) {
                    androidx.lifecycle.Lifecycle.Event.ON_START -> clock?.resume()
                    androidx.lifecycle.Lifecycle.Event.ON_STOP -> clock?.pause()
                    androidx.lifecycle.Lifecycle.Event.ON_DESTROY -> r.cancel()
                    else -> {}
                }
            })
            window.decorView.compositionContext = r
            recomposer = r
        } catch (e: Exception) { Log.w("LiveGlobe", "motion recomposer not installed: $e") }
    }

    // ---------------- a change of language (or of the phone's font size) rebuilds the screen: everything open comes back ----------------
    private class Kept(val profile: String, val pages: List<PageX>, val selected: String?, val focus: String?, val feed: Boolean, val queue: List<com.office212.liveglobe.data.Station>,
        val station: com.office212.liveglobe.data.Station?, val status: com.office212.liveglobe.playback.Radio.Status, val player: Boolean, val tv: Boolean, val mini: Boolean, val cam: DoubleArray)
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onRetainCustomNonConfigurationInstance(): Any? = if (!::state.isInitialized || !::radio.isInitialized) null else
        Kept(state.profile, state.pages.toList(), state.selected?.a2, state.focus?.a2, state.feedOpen, state.queue, radio.station, radio.status, state.playerOpen, state.tvOpen, state.tvMini,
            synchronized(globe.cam) { doubleArrayOf(globe.cam.lat, globe.cam.lon, globe.cam.dist) })
    private fun restore(k: Kept) {
        if (k.profile != state.profile) return // another listener: nothing of the last one's screen
        k.selected?.let { state.catalog.byA2[it] }?.let { state.select(it) }
        k.focus?.let { state.catalog.byA2[it] }?.let { state.focus = it }
        state.pages.clear(); state.pages.addAll(k.pages); state.feedOpen = k.feed; state.queue = k.queue
        // the station whole, with its other addresses and its place; the player confirms or corrects its state in a moment
        k.station?.let { radio.preview(it, k.status) }
        state.playerOpen = k.player; state.tvOpen = k.tv; state.tvMini = k.mini
        synchronized(globe.cam) { globe.cam.lat = k.cam[0]; globe.cam.lon = k.cam[1]; globe.cam.dist = k.cam[2] }
    }
    /** a link that names something to open or play, as the site's hasView */
    private fun linked(i: android.content.Intent) = i.hasExtra("view") || i.data?.let { u -> u.fragment != null || listOf("view", "s", "t", "u", "do").any { u.getQueryParameter(it) != null } } == true

    // a language change restarts the activity before the globe exists
    override fun onResume() { super.onResume(); if (::state.isInitialized) readSystemMotion(); if (::globe.isInitialized) globe.onResume() }
    override fun onStart() { super.onStart(); com.office212.liveglobe.playback.PlaybackService.onScreen(true) }
    override fun onStop() { com.office212.liveglobe.playback.PlaybackService.onScreen(false); super.onStop() }
    override fun onPause() { if (::globe.isInitialized) globe.onPause(); super.onPause() }
    override fun onDestroy() {
        if (::radio.isInitialized) radio.release()
        netCallback?.let { runCatching { (getSystemService(CONNECTIVITY_SERVICE) as android.net.ConnectivityManager).unregisterNetworkCallback(it) } }
        if (::state.isInitialized) runCatching { unregisterReceiver(pipReceiver) }
        super.onDestroy()
    }
    companion object {
        private const val PIP_ACTION = "com.office212.liveglobe.PIP"
        /**
         * The app's language over the phone's configuration. Only the language is fixed: a full copy of the configuration would freeze
         * the rest at what it was on opening, and "ערכת נושא: לפי המכשיר" would not follow the phone's switch between light and dark.
         */
        fun localized(base: Context, lang: String): Context = base.createConfigurationContext(Configuration().apply { fontScale = 0f; setLocale(Locale(lang)); setLayoutDirection(Locale(lang)) })
    }
}
