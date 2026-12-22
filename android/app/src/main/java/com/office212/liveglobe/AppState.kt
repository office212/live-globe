package com.office212.liveglobe

import android.content.Context
import android.telephony.TelephonyManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.office212.liveglobe.data.Catalog
import com.office212.liveglobe.data.CatalogRepo
import com.office212.liveglobe.data.Country
import com.office212.liveglobe.data.RadioBrowser
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.globe.Camera
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.globe.Marker
import com.office212.liveglobe.globe.Scene
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.TimeZone
import kotlin.math.*

class AppState(val ctx: Context, private val scope: CoroutineScope, val geo: Geo) {
    var catalog by mutableStateOf(CatalogRepo.loadLocal(ctx))
    val radio = RadioBrowser(ctx)
    var counts by mutableStateOf(radio.cachedCounts())
    /** the directory did not answer: the hero stops waiting for its number */
    var countsFailed by mutableStateOf(false)
    var selected by mutableStateOf<Country?>(null)
    val stations = mutableStateMapOf<String, List<Station>>()
    val loading = mutableStateMapOf<String, Boolean>()
    val failed = mutableStateMapOf<String, Boolean>()
    var hebrew by mutableStateOf(true)
    /** each profile has its own library, settings and statistics (the site's profiles) */
    val profile = com.office212.liveglobe.data.Profiles.current(ctx)
    val library = com.office212.liveglobe.data.Library(ctx, profile)
    val settings = com.office212.liveglobe.data.Settings(ctx, profile)
    val stats = com.office212.liveglobe.data.Stats(ctx, profile)
    val lists by lazy { com.office212.liveglobe.data.ListRepo(radio, tv) }
    /** the pages open over the globe, top last (Back closes the top one) */
    val pages = androidx.compose.runtime.mutableStateListOf<com.office212.liveglobe.ui.Page>()
    /** counts the times pages were opened from the globe: each starts fresh, even while the last one is still fading out */
    var visit by mutableStateOf(0)
    /** how many pages were open when a page was opened from the full player: Back to that depth brings the player back */
    private var playerDepth = -1
    fun open(p: com.office212.liveglobe.ui.Page) {
        sheet = null
        // kids mode: whatever asks (a link, a key, a toast, a notification), only children's pages open
        if (settings.kids && !com.office212.liveglobe.ui.kidsAllowed(p)) return
        if (pages.isEmpty()) { pageMemory.clear(); visit++ }
        // the players are drawn over the pages: a page opened from one of them must not open behind it
        if (playerOpen) { playerOpen = false; playerDepth = pages.size } else if (pages.size <= playerDepth) playerDepth = -1
        if (tvOpen && !tvMini && !tvFull) tvMini = true
        if (pages.lastOrNull() != p) pages.add(p)
    }
    fun back() {
        if (pages.isNotEmpty()) pages.removeAt(pages.size - 1)
        if (pages.size <= playerDepth) { playerDepth = -1; playerOpen = true }
    }
    fun home() { pages.clear(); pageMemory.clear(); playerOpen = false; playerDepth = -1; if (tvOpen && !tvMini && !tvFull) tvMini = true }
    /** the tastes ticked in the welcome, kept while the home country is being chosen */
    val tastes = androidx.compose.runtime.mutableStateListOf<String>()
    init { radio.saver = { settings.saver } }
    /** what next/previous walk through: the list the playing item was started from */
    var queue by mutableStateOf<List<Station>>(emptyList())
    var gameMode by mutableStateOf("country")
    var profileName by mutableStateOf("")
    var touring by mutableStateOf(false)
    var settingsGroup by mutableStateOf("")
    var timeShift by mutableStateOf(0f)
    var exploreName by mutableStateOf("")
    var exploreSub by mutableStateOf("")
    /** links to the website, so anyone can open them, app or not (the site's ?s= / ?t=&c= / ?u=&n=&k=) */
    fun shareLinkOf(s: Station): String {
        fun e(v: String) = java.net.URLEncoder.encode(v, "UTF-8")
        val b = "https://office212.github.io/live-globe/?"
        return when {
            s.id.startsWith("r:") -> b + "s=" + e(s.id.removePrefix("r:"))
            s.isTv && s.ch.isNotEmpty() && s.cc.isNotEmpty() -> b + "t=" + e(s.ch) + "&c=" + e(s.cc)
            else -> b + "u=" + e(s.url) + "&n=" + e(s.name) + "&k=" + (if (s.isTv) "tv" else "radio")
        }
    }
    /** the last known coarse location, if the person allowed it */
    @android.annotation.SuppressLint("MissingPermission")
    fun lastLocation(): Pair<Double, Double>? = try {
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) null
        else (ctx.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager).let { lm ->
            lm.getProviders(true).mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time }?.let { it.latitude to it.longitude } }
    } catch (e: Exception) { null }
    /** home rows already loaded this session */
    val rowCache = HashMap<String, List<Station>>()
    /** the home rows over the globe */
    var feedOpen by mutableStateOf(false)
    var showHud by mutableStateOf(false)
    /** the site's toast: one short line at the bottom, gone after a few seconds */
    var toastText by mutableStateOf<String?>(null)
    var toastAction by mutableStateOf<Pair<String, () -> Unit>?>(null)
    private var toastJob: Job? = null
    /** plain toasts stay 3.2 s, toasts with an action (undo) 6.5 s, as on the site */
    fun toast(t: String, action: String? = null, run: (() -> Unit)? = null) {
        toastText = t; toastAction = if (action != null && run != null) action to run else null
        toastJob?.cancel(); toastJob = scope.launch { kotlinx.coroutines.delay(if (action != null) 6500 else 3200); toastText = null; toastAction = null }
    }
    /** "מקורות חלופיים לתחנה": the merged addresses, else stations of the same name in the directory (fx.js alternates) */
    fun otherSources(s: Station, play: (Station, List<Station>?) -> Unit) {
        fun show(items: List<com.office212.liveglobe.ui.SheetItem>) { sheet = com.office212.liveglobe.ui.SheetSpec(if (hebrew) "מקורות חלופיים" else "Other sources", items) }
        if (s.alts.isNotEmpty()) return show(s.alts.mapIndexed { i, u -> com.office212.liveglobe.ui.SheetItem(if (hebrew) "מקור ${i + 2}" else "Source ${i + 2}", com.office212.liveglobe.ui.Icon.Play, runCatching { java.net.URI(u).host }.getOrNull() ?: "") {
            play(s.copy(url = u, alts = (listOf(s.url) + s.alts).filter { it != u }), null) } })
        scope.launch {
            val l = try { visible(busy { radio.query(catalog, mapOf("name" to s.name, "nameExact" to "true"), "clicks", 0, 20) }).filter { it.url != s.url && it.id !in deadNow } }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { toast(if (hebrew) "הרשימה לא נטענה. בדקו את החיבור לאינטרנט." else "The list didn't load. Check the connection."); return@launch }
            if (l.isEmpty()) toast(if (hebrew) "לא נמצאו מקורות נוספים לתחנה הזו." else "No other sources found for this station.")
            else show(l.map { a -> com.office212.liveglobe.ui.SheetItem(library.nameOf(a), com.office212.liveglobe.ui.Icon.Play, countryName(catalog.byA2[a.cc])) { play(a, l) } })
        }
    }
    /** a yes/no question as a sheet (red action + "ביטול") */
    fun confirm(question: String, yes: String, run: () -> Unit) {
        sheet = com.office212.liveglobe.ui.SheetSpec(question, listOf(com.office212.liveglobe.ui.SheetItem(yes, com.office212.liveglobe.ui.Icon.Trash, danger = true, run = run),
            com.office212.liveglobe.ui.SheetItem(if (hebrew) "ביטול" else "Cancel", com.office212.liveglobe.ui.Icon.Close) {}))
    }
    /** a short text answer in a bottom sheet (names, minutes, PIN, addresses) */
    var prompt by mutableStateOf<com.office212.liveglobe.ui.PromptSpec?>(null)
    fun ask(title: String, hint: String, initial: String = "", number: Boolean = false, secret: Boolean = false, allowEmpty: Boolean = false, onOk: (String) -> Unit) {
        sheet = null; prompt = com.office212.liveglobe.ui.PromptSpec(title, hint, initial, number, secret, allowEmpty, onOk) }
    fun openUrl(u: String) { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }
    /** the site downloads a one-line .m3u for VLC; on a phone the stream goes straight to a player app */
    fun openExternal(s: Station) {
        val i = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse(s.url), if (s.isTv || s.url.contains(".m3u8")) "application/x-mpegURL" else "audio/*").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(android.content.Intent.createChooser(i, s.name).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { toast(if (hebrew) "אין במכשיר נגן אחר שיודע לפתוח את השידור" else "No other player on this phone can open it") }
    }
    private val votedAt = HashMap<String, Long>()
    fun canVote(id: String): Boolean { val t = votedAt[id] ?: 0; if (System.currentTimeMillis() - t < 600_000) return false; votedAt[id] = System.currentTimeMillis(); return true }
    /** the vote never reached the directory: it may be tried again at once */
    fun voteFailed(id: String) { votedAt.remove(id) }
    var qr by mutableStateOf<Station?>(null)
    // multi-view
    val multiView = androidx.compose.runtime.mutableStateListOf<Station>()
    var multiPool by mutableStateOf<List<Station>>(emptyList())
    var multiOpen by mutableStateOf(false)
    // what is on screen: an overlay, the radio player, the TV player (and whether it fills the screen or sits in picture-in-picture)
    var layer by mutableStateOf(com.office212.liveglobe.ui.Layer.NONE)
    var playerOpen by mutableStateOf(false)
    var tvOpen by mutableStateOf(false)
    var tvFull by mutableStateOf(false)
    /** the floating TV window over the app (the site's "מזעור") */
    var tvMini by mutableStateOf(false)
    /** what failed to start this session: dimmed everywhere, as on the site */
    val deadNow = androidx.compose.runtime.mutableStateListOf<String>()
    /** a request is in flight: the thin line at the top (the site's network bar) */
    var netBusy by mutableStateOf(0)
    var online by mutableStateOf(true)
    var pip by mutableStateOf(false)
    /** sleep timer: when playback stops (epoch ms), 0 = off */
    var sleepUntil: Long
        get() = com.office212.liveglobe.playback.Sleep.until
        set(v) = com.office212.liveglobe.playback.Sleep.set(v)
    fun setSleep(mins: Double, he: Boolean) {
        sleepUntil = if (mins > 0) System.currentTimeMillis() + (mins * 60000).toLong() else 0L
        toast(if (mins > 0) (if (he) "הניגון ייעצר בעוד ${Math.round(mins)} דקות" else "Playback stops in ${Math.round(mins)} minutes") else (if (he) "טיימר השינה בוטל" else "Sleep timer cancelled"))
    }
    /** an action sheet open over everything (the site's .sheet) */
    var sheet by mutableStateOf<com.office212.liveglobe.ui.SheetSpec?>(null)
    val tv = com.office212.liveglobe.data.TvRepo(ctx)
    val tvStations = mutableStateMapOf<String, List<Station>>()
    val tvLoading = mutableStateMapOf<String, Boolean>()
    val tvFailed = mutableStateMapOf<String, Boolean>()
    // the last channel and the volume per station belong to the profile: a child's profile never shows what a parent watched
    private val prefs = ctx.getSharedPreferences(if (profile.isEmpty()) "lg" else "lg-$profile", Context.MODE_PRIVATE)
    private val volFor = ctx.getSharedPreferences(if (profile.isEmpty()) "volFor" else "volFor-$profile", Context.MODE_PRIVATE)
    /** the person set the volume: remembered for the app, and for this station when "לזכור עוצמה לכל תחנה" is on (fx.js on('volume')) */
    fun keepVolume(id: String?, v: Float) { settings.volume = v; if (settings.volPer && id != null) volFor.edit().putFloat(id, v).apply() }
    fun volumeFor(id: String): Float? = if (settings.volPer) volFor.getFloat(id, -1f).takeIf { it >= 0f } else null
    /** the last TV channel watched, remembered between launches */
    var lastTv by mutableStateOf(prefs.getString("lastTv", null)?.let { runCatching { com.office212.liveglobe.data.Library.fromJson(org.json.JSONObject(it)) }.getOrNull() })
        private set
    fun rememberTv(s: Station) { lastTv = s; prefs.edit().putString("lastTv", com.office212.liveglobe.data.Library.toJson(s).toString()).apply() }

    fun loadTv(cc: String, force: Boolean = false) {
        if (!force && (tvStations.containsKey(cc) && tvFailed[cc] != true || tvLoading[cc] == true)) return
        tvLoading[cc] = true; tvFailed[cc] = false
        tvJobs[cc]?.cancel()
        tvJobs[cc] = scope.launch {
            netBusy++
            try {
                // the saved list first (read off the main thread), then the network's
                if (!tvStations.containsKey(cc)) withContext(Dispatchers.IO) { tv.cachedCountry(catalog, cc) }?.let { tvStations[cc] = it; settle() }
                tvStations[cc] = tv.country(catalog, cc)
            }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { if (!tvStations.containsKey(cc)) tvFailed[cc] = true }
            finally { tvLoading[cc] = false; netBusy--; tvJobs.remove(cc) }
        }
    }
    private val tvJobs = HashMap<String, Job>()
    /** Count a request in the network bar while it runs (the site's fetchT emits 'net' ±1). */
    suspend fun <T> busy(block: suspend () -> T): T { netBusy++; try { return block() } finally { netBusy-- } }

    // ---------- world tour (discover.js tour): a random country with >8 stations every N seconds, with a countdown ----------
    /** seconds to the next landing, shown in the tour bar */
    var tourLeft by mutableStateOf(0)
    private var tourJob: Job? = null
    private var tourOpen: (Country) -> Unit = {}
    private var tourPlay: (Station, List<Station>) -> Unit = { _, _ -> }
    fun startTour(openCountry: (Country) -> Unit, play: (Station, List<Station>) -> Unit) {
        tourOpen = openCountry; tourPlay = play
        if (tourJob != null) return
        touring = true
        toast(if (hebrew) "יוצאים למסע סביב העולם" else "Off on a trip around the world")
        tourJob = scope.launch {
            tourHop()
            while (true) { kotlinx.coroutines.delay(1000); tourLeft--; if (tourLeft <= 0) tourHop() }
        }
    }
    fun stopTour() { tourJob?.cancel(); tourJob = null; touring = false }
    fun tourNext() { if (tourJob != null) scope.launch { tourHop() } }
    private suspend fun tourHop() {
        tourLeft = settings.tourPace.coerceIn(20, 180)
        val pool = counts.filter { (cc, n) -> n > 8 && catalog.byA2[cc] != null && cc != selected?.a2 }.keys.toList()
        val c = pool.randomOrNull()?.let { catalog.byA2[it] } ?: return
        tourOpen(c)
        val l = runCatching { busy { radio.query(catalog, mapOf("countrycode" to c.a2), "random", 0, 30) } }.getOrNull()?.let { visible(it) }
        if (touring && !l.isNullOrEmpty()) tourPlay(l[0], l)
    }

    // ---------- the globe's station lights (app.js loadDots): the most-clicked geotagged stations of the world ----------
    var worldLights by mutableStateOf<List<Station>>(emptyList())
        private set
    private var lightsJob: Job? = null
    fun loadLights() {
        if (!settings.lights || worldLights.isNotEmpty() || lightsJob?.isActive == true) return
        lightsJob = scope.launch {
            settle(); kotlinx.coroutines.delay(1200)
            try {
                val l = busy { radio.query(catalog, mapOf("has_geo_info" to "true", "is_https" to "true"), "", 0, if (settings.saver) 250 else 600) }
                worldLights = visible(l).filter { it.lat != null && it.lng != null }
                rebuildScene()
            } catch (_: Exception) { /* the globe simply stays without station lights */ }
        }
    }
    fun pinnedTv(cc: String): List<Station> = visible(tvStations[cc]?.filter { it.canon != null }?.sortedBy { it.canonOrder } ?: emptyList())
    /** the country in the middle of the view, for the hero line ("עכשיו על הגלובוס") */
    var focus by mutableStateOf<Country?>(null)
    var onScene: (Scene) -> Unit = {}
    /** the globe is out of sight, or seen again */
    var onGlobeHidden: (Boolean) -> Unit = {}
    /** returns once the globe has drawn its first frames: refreshes of what is already on screen wait for it, so opening stays quick */
    var settle: suspend () -> Unit = {}
    private var sceneVersion = 0
    private var loadJobs = HashMap<String, Job>()

    /** "Near me" without location permission: the mobile network's country, then the time zone, then the phone's region. */
    var homeOverride: String? = null
    val home: Country? by lazy {
        val cat = catalog
        homeOverride?.let { cat.byA2[it] }?.let { return@lazy it }
        val net = try { (ctx.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager).networkCountryIso?.uppercase() } catch (e: Exception) { null }
        net?.let { cat.byA2[it] }
            ?: cat.countries.firstOrNull { it.tz == TimeZone.getDefault().id }
            ?: cat.byA2[Locale.getDefault().country.uppercase()]
    }

    /** catalogUrl: the shared file on GitHub Pages; the acceptance test can point it at a local copy. */
    fun start(catalogUrl: String = CatalogRepo.REMOTE) {
        // the site's TV logo map (loaded a little after start, skipped in data saver or with logos off)
        scope.launch {
            kotlinx.coroutines.delay(20_000) // well after the globe has settled
            loadTvLogos()
        }
        scope.launch {
            settle()
            CatalogRepo.refresh(ctx, catalogUrl)?.takeIf { it.fingerprint != catalog.fingerprint }?.let { c ->
                catalog = c
                // stations already on screen take the new names and streams at once
                for (cc in stations.keys.toList()) withContext(Dispatchers.IO) { radio.cachedCountry(c, cc) }?.let { stations[cc] = light(it) }
                rebuildScene()
            }
        }
        scope.launch {
            if (counts.isNotEmpty()) settle()
            try { val n = busy { radio.fetchCounts() }; if (n != counts) { counts = n; rebuildScene() } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { countsFailed = true }
        }
        rebuildScene()
        loadLights()
    }

    /** iptv-org's logo list: a little after the start, and at once when logos are switched on (app.js setSetting 'logos') */
    suspend fun loadTvLogos() {
        if (!settings.saver && settings.tvLogos && tv.loadLogos()) for (cc in tvStations.keys.toList()) tvStations[cc]?.let { tvStations[cc] = tv.withLogos(it) }
    }
    /** data saver keeps to radio of 128 kbps or less; the dictionary's own stations stay, whatever they send */
    private fun light(l: List<Station>) = if (settings.saver) l.filter { it.bitrate <= 128 || it.canon != null } else l
    /** data saver was switched: lists already loaded follow it at once (the site draws its rows again) */
    fun saverChanged() {
        rowCache.clear()
        for (cc in stations.keys.toList()) scope.launch {
            val l = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { radio.cachedCountry(catalog, cc) } ?: return@launch
            stations[cc] = light(l); rebuildScene()
        }
        if (!settings.saver) scope.launch { loadTvLogos() }
    }

    fun countryName(c: Country?) = c?.name(hebrew) ?: ""

    /** what lists show: without hidden stations, region-locked channels when they are switched off, and TV channels of the categories hidden in Settings (the site's hooks.visible, W416) */
    fun visible(list: List<Station>): List<Station> {
        val h = library.hidden.map { it.id }.toSet()
        val cats = settings.hiddenTvCats.split(',').filter { it.isNotEmpty() }.toSet()
        val noGeo = settings.hideGeo // "להסתיר ערוצים שמוגבלים לפי אזור"
        if (h.isEmpty() && cats.isEmpty() && !noGeo) return list
        return list.filter { it.id !in h && !(noGeo && it.geoBlocked) && !(it.isTv && it.group.isNotEmpty() && it.group.split(';').any { g -> g.trim() in cats }) }
    }
    /** data saver: fewer lights on the globe (the site loads 250 station dots instead of 600). The globe may read it too. */
    val fewerLights get() = settings.saver
    /** the TV screen's channel list and stream statistics, here so the keyboard (L, I) can open them */
    var tvDrawer by mutableStateOf(false)
    var tvStats by mutableStateOf(false)
    /** the channel number being typed, big over the picture */
    var tvNumber by mutableStateOf("")
    /** the picture size chosen by hand and the channel it was chosen for: kept through reconnects and backup addresses, dropped with the channel */
    var tvPick by mutableStateOf<com.office212.liveglobe.ui.QualityPick?>(null)
    /** "listen only" is stepping down to the smallest picture before switching it off */
    var tvStepDown = false
    /** where "near me" last looked, for coming back to it from a station's details */
    var nearAt: Pair<Double, Double>? = null
    /** what an open search or list page holds (text, filters, loaded items), so opening a station's details and coming back finds it as it was */
    val pageMemory = HashMap<com.office212.liveglobe.ui.Page, Any>()

    /** the country's radio stations: what its list holds; a list cut at the directory's 500 is no count, so then the directory's own number */
    fun count(cc: String): Int { val all = counts[cc] ?: 0; return if (all >= 500) all else stations[cc]?.size ?: all }

    /** The dictionary's stations in this country, in dictionary order: גלגלצ, גלי צה"ל, כאן…, קול ברמה. */
    fun pinned(cc: String): List<Station> = visible(stations[cc]?.filter { it.canon != null }?.sortedBy { it.canonOrder } ?: emptyList())

    fun stationById(id: String): Station? =
        stations.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.id == id } }
            ?: tvStations.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.id == id } }
            ?: library.recent.firstOrNull { it.id == id } ?: library.favorites.firstOrNull { it.id == id }
            ?: worldLights.firstOrNull { it.id == id }

    /** A dictionary entry as a playable station: from the country's list, or its own fixed stream. */
    fun resolve(a: com.office212.liveglobe.data.Alias): Station? =
        (if (a.kind == "tv") tvStations[a.cc] else stations[a.cc])?.firstOrNull { it.canon == a.id }
            ?: if (a.kind == "tv") null else stations[a.cc]?.firstOrNull { it.canon == a.id }
            ?: a.stream?.let { Station("a:" + a.id, a.he, it, emptyList(), "", a.cc, emptyList(), "", 0, null, null, 0, 0, a.id, a.order) }

    fun select(c: Country?) {
        val prev = selected
        selected = c
        // the country stays the one the hero names after its sheet closes, and the one the app opens on next time (lg.cc)
        if (c != null) { focus = c; settings.lastCc = c.a2 }
        // switching country drops the previous country's pending loads (the site aborts countryCtl)
        if (prev != null && prev.a2 != c?.a2) cancelLoads(prev.a2)
        // the country chosen last opens the app next time (lg.cc)
        if (c != null) { settings.lastCc = c.a2; load(c.a2); loadTv(c.a2); library.visit(c.a2) }
        rebuildScene()
    }
    private fun cancelLoads(cc: String) {
        loadJobs.remove(cc)?.let { if (it.isActive) { it.cancel(); loading[cc] = false } }
        tvJobs.remove(cc)?.let { if (it.isActive) { it.cancel(); tvLoading[cc] = false } }
    }

    fun load(cc: String, force: Boolean = false) {
        if (!force && (stations.containsKey(cc) && failed[cc] != true || loading[cc] == true)) return
        loading[cc] = true; failed[cc] = false
        loadJobs[cc]?.cancel()
        loadJobs[cc] = scope.launch {
            netBusy++
            try {
                // the saved list first (read off the main thread), then the network's
                if (!stations.containsKey(cc)) withContext(Dispatchers.IO) { radio.cachedCountry(catalog, cc) }?.let { stations[cc] = light(it); rebuildScene(); settle() }
                stations[cc] = light(radio.fetchCountry(catalog, cc)); loading[cc] = false; rebuildScene()
            }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { if (!stations.containsKey(cc)) failed[cc] = true; loading[cc] = false; rebuildScene() }
            finally { netBusy--; loading[cc] = false; if (loadJobs[cc] == coroutineContext[Job]) loadJobs.remove(cc) }
        }
    }

    /** a tap on a station's light: it plays among the other lights of its country, which becomes the selected one; the globe stays put (globe.js) */
    fun tapLight(id: String, play: (Station) -> Unit) {
        val s = stationById(id) ?: return
        val near = (stations[s.cc].orEmpty() + worldLights.filter { it.cc == s.cc }).distinctBy { it.id }
        catalog.byA2[s.cc]?.let { if (selected?.a2 != it.a2) select(it) }
        queue = near.ifEmpty { listOf(s) }
        toast(listOf(com.office212.liveglobe.ui.flagOf(s.cc), library.nameOf(s)).filter { it.isNotEmpty() }.joinToString(" "))
        play(s)
    }

    /** what plays, wherever it was started from (a favourite, a search, another country), and whether it is heard right now */
    fun nowPlaying(s: Station?, live: Boolean) { playingNow = s; playingLive = live; rebuildScene(s?.id) }
    private var playingNow: Station? = null
    private var playingLive = false

    /** The globe's markers are worked out off the main thread; requests that arrive meanwhile become one more round. */
    fun rebuildScene(playingId: String? = lastPlaying) {
        lastPlaying = playingId
        if (sceneJob?.isActive == true) { sceneStale = true; return }
        sceneJob = scope.launch {
            do { sceneStale = false; val work = sceneWork(lastPlaying); onScene(withContext(Dispatchers.Default) { work() }) } while (sceneStale)
        }
    }
    private var sceneJob: Job? = null
    private var sceneStale = false

    /**
     * What the globe shows, in two steps: everything the app keeps is read here, on the main thread, into plain copies; the work that is
     * returned touches only those, so it may run on any thread. (A Compose snapshot carried to the other thread crashed on cold opens.)
     */
    internal fun sceneWork(playingId: String?): () -> Scene {
        val cat = catalog; val sel = selected; val mode = settings.colouring; val hebrew = hebrew
        val counts = counts; val stations = stations.toMap(); val worldLights = worldLights
        val fewerLights = fewerLights; val showLights = settings.lights; val playingLive = playingLive
        val playing = playingNow?.takeIf { it.id == playingId && !com.office212.liveglobe.ui.isMystery(it) }
        val playingName = playing?.let { library.nameOf(it) } ?: ""
        val homeC = cat.byA2[settings.homeCc]; val showArc = settings.arc
        val accent = com.office212.liveglobe.ui.LG.Accent.let { android.graphics.Color.rgb((it.red * 255).toInt(), (it.green * 255).toInt(), (it.blue * 255).toInt()) }
        val version = ++sceneVersion
        val maxLog = log10((counts.values.maxOrNull() ?: 1) + 1.0)
        val seen = if (mode == "visited") visitedSet() else emptySet()
        return {
        val countries = cat.countries.mapNotNull { c ->
            val n = counts[c.a2] ?: 0
            // the site's country colouring: plain, by number of stations (heat), or the countries in your passport
            val colour = when (mode) {
                "heat" -> { val t = (log10(n + 1.0) / maxLog).toFloat().coerceIn(0f, 1f); android.graphics.Color.HSVToColor(floatArrayOf(220f - 190f * t, 0.75f, 0.55f + 0.45f * t)) }
                "visited" -> if (c.a2 in seen) 0xFF86E08A.toInt() else 0x66FFB547
                else -> 0xFFFFB547.toInt()
            }
            if (n == 0 && counts.isNotEmpty() && c.a2 != sel?.a2) return@mapNotNull null
            Marker(
                id = "c:" + c.a2, cc = c.a2, lat = c.lat, lon = c.lng, label = c.name(hebrew),
                priority = log10(n + 1.0).toFloat() + (if (c.a2 == sel?.a2) 50f else 0f),
                size = (6.5 + 2.6 * log10(n + 1.0)).toFloat(), color = colour,
                isStation = false, fadesWithStations = stations.containsKey(c.a2),
            )
        }
        val st = ArrayList<Marker>()
        for ((cc, list0) in stations) {
            val c = cat.byA2[cc] ?: continue
            var k = 0
            // data saver: only the best-known stations light up
            val list = if (fewerLights) list0.sortedByDescending { (if (it.canon != null) 1_000_000 else 0) + it.clicks + it.votes }.take(40).let { l -> l + list0.filter { it.id == playingId && it !in l } } else list0
            val top = max(1, list.maxOfOrNull { it.clicks } ?: 1)
            for (s in list) {
                val geoOk = s.lat != null && s.lng != null && abs(s.lat - c.lat) < 12 && abs(Camera.wrap(s.lng - c.lng)) < 18
                val (la, lo) = if (geoOk) Pair(s.lat!!, s.lng!!) else spiral(c, k++)
                st += Marker(
                    id = s.id, cc = cc, lat = la, lon = lo, label = s.name,
                    priority = (if (s.canon != null) 20f - s.canonOrder * 0.1f else 0f) + log10(s.clicks + s.votes + 1.0).toFloat() * 0.5f,
                    // the site's dots grow with the station's click count (globe.js addDots: 0.8 + 0.7·√(clicks/top))
                    size = if (s.canon != null) 7.5f else 5.5f * (0.8f + 0.7f * sqrt(s.clicks.toFloat() / top)),
                    color = if (s.id == playingId) 0xFFFF5A5A.toInt() else if (s.canon != null) 0xFFFFB547.toInt() else 0xFFFFD9A0.toInt(),
                    isStation = true, fadesWithStations = false,
                )
            }
        }
        val rings = sel?.let { geo.shapes[it.num] } ?: emptyList()
        // the flight arc: from the home country to what is playing
        val to = playing?.let { p -> if (p.lat != null && p.lng != null) p.lat to p.lng else cat.byA2[p.cc]?.let { it.lat to it.lng } }
        val arc = if (showArc && playingLive && homeC != null && to != null && playing?.cc != homeC.a2) (homeC.lat to homeC.lng) to to else null
        // the world's station lights: drawn at every zoom, sized by clicks; stations already on the globe are not doubled
        val lights = ArrayList<Marker>()
        if (showLights) {
            val on = HashSet<String>(); for (l in stations.values) for (s in l) on += s.id
            val wl = worldLights; val topW = max(1, wl.maxOfOrNull { it.clicks } ?: 1)
            for (s in wl) if (s.id !in on) lights += Marker(s.id, s.cc, s.lat!!, s.lng!!, s.name, 0f,
                (0.8f + 0.7f * sqrt(s.clicks.toFloat() / topW)) * 2.9f, if (s.id == playingId) 0xFFFF5A5A.toInt() else 0xD9FFB547.toInt(), isStation = true, fadesWithStations = false)
        }
        // "now playing": a red dot where the station is, or at its country, for radio and TV alike (globe.js); under the finger it is the station
        if (to != null && playing != null) {
            lights.removeAll { it.id == playing.id }
            val at = st.firstOrNull { it.id == playing.id }?.let { it.lat to it.lon } ?: to
            lights += Marker(playing.id, playing.cc, at.first, at.second, playingName, 0f, 5f, 0xFFFF4D4D.toInt(), isStation = true, fadesWithStations = false)
        }
        // the site's country colouring as a fill over the land: heat by log of radio stations, or the passport
        val fill = HashMap<String, Int>()
        if (mode == "heat") for (c in cat.countries) { val n = counts[c.a2] ?: 0; if (n > 0) fill[c.num] = ((0.12 + 0.78 * log10(1.0 + n) / maxLog) * 255).toInt().coerceIn(0, 255).shl(24) or (accent and 0xFFFFFF) }
        if (mode == "visited") for (c in cat.countries) if (c.a2 in seen) fill[c.num] = (0.75 * 255).toInt().shl(24) or (accent and 0xFFFFFF)
        val fillKey = if (fill.isEmpty()) "" else "$mode:${fill.size}:${counts.size}:$accent"
        Scene(countries, st, sel?.a2, rings, playing?.id, version, arc?.first, arc?.second, lights, fill, fillKey, playingLive)
        }
    }
    private var lastPlaying: String? = null
    /** the passport as the site counts it: a stamp, or 30 seconds of listening */
    fun visitedSet(): Set<String> = (stats.passport.keys + stats.countries.filter { it.value >= 30 }.keys).filter { catalog.byA2[it] != null }.toSet()

    /** Stations without coordinates spread in a sunflower around their country's point, so they separate when you zoom in. */
    private fun spiral(c: Country, k: Int): Pair<Double, Double> {
        val r = 0.16 * sqrt(k + 0.5)
        val a = k * 2.39996323
        return Pair(c.lat + r * sin(a), c.lng + r * cos(a) / max(0.3, cos(Math.toRadians(c.lat))))
    }
}
