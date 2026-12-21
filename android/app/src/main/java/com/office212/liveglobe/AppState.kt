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
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.TimeZone
import kotlin.math.*

class AppState(val ctx: Context, private val scope: CoroutineScope, val geo: Geo) {
    var catalog by mutableStateOf(CatalogRepo.loadLocal(ctx))
    val radio = RadioBrowser(ctx)
    var counts by mutableStateOf(radio.cachedCounts())
    var selected by mutableStateOf<Country?>(null)
    val stations = mutableStateMapOf<String, List<Station>>()
    val loading = mutableStateMapOf<String, Boolean>()
    val failed = mutableStateMapOf<String, Boolean>()
    var hebrew by mutableStateOf(true)
    /** each profile has its own library, settings and statistics (the site's profiles) */
    private val profile = com.office212.liveglobe.data.Profiles.current(ctx)
    val library = com.office212.liveglobe.data.Library(ctx, profile)
    val settings = com.office212.liveglobe.data.Settings(ctx, profile)
    val stats = com.office212.liveglobe.data.Stats(ctx, profile)
    val lists by lazy { com.office212.liveglobe.data.ListRepo(radio, tv) }
    /** the pages open over the globe, top last (Back closes the top one) */
    val pages = androidx.compose.runtime.mutableStateListOf<com.office212.liveglobe.ui.Page>()
    fun open(p: com.office212.liveglobe.ui.Page) { sheet = null; if (pages.lastOrNull() != p) pages.add(p) }
    fun back() { if (pages.isNotEmpty()) pages.removeAt(pages.size - 1) }
    fun home() { pages.clear(); playerOpen = false }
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
            s.isTv && s.ch.isNotEmpty() -> b + "t=" + e(s.ch) + "&c=" + e(s.cc)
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
    /** a yes/no question as a sheet (red action + "ביטול") */
    fun confirm(question: String, yes: String, run: () -> Unit) {
        sheet = com.office212.liveglobe.ui.SheetSpec(question, listOf(com.office212.liveglobe.ui.SheetItem(yes, com.office212.liveglobe.ui.Icon.Trash, danger = true, run = run),
            com.office212.liveglobe.ui.SheetItem(if (hebrew) "ביטול" else "Cancel", com.office212.liveglobe.ui.Icon.Close) {}))
    }
    /** a short text answer in a bottom sheet (names, minutes, PIN, addresses) */
    var prompt by mutableStateOf<com.office212.liveglobe.ui.PromptSpec?>(null)
    fun ask(title: String, hint: String, initial: String = "", number: Boolean = false, onOk: (String) -> Unit) { sheet = null; prompt = com.office212.liveglobe.ui.PromptSpec(title, hint, initial, number, onOk) }
    fun openUrl(u: String) { try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }
    /** the site downloads a one-line .m3u for VLC; on a phone the stream goes straight to a player app */
    fun openExternal(s: Station) {
        val i = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse(s.url), if (s.isTv || s.url.contains(".m3u8")) "application/x-mpegURL" else "audio/*").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(android.content.Intent.createChooser(i, s.name).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) { toast(if (hebrew) "אין במכשיר נגן אחר שיודע לפתוח את השידור" else "No other player on this phone can open it") }
    }
    private val votedAt = HashMap<String, Long>()
    fun canVote(id: String): Boolean { val t = votedAt[id] ?: 0; if (System.currentTimeMillis() - t < 600_000) return false; votedAt[id] = System.currentTimeMillis(); return true }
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
    var sleepUntil by mutableStateOf(0L)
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
    private val prefs = ctx.getSharedPreferences("lg", Context.MODE_PRIVATE)
    /** the last TV channel watched, remembered between launches */
    var lastTv by mutableStateOf(prefs.getString("lastTv", null)?.let { runCatching { com.office212.liveglobe.data.Library.fromJson(org.json.JSONObject(it)) }.getOrNull() })
        private set
    fun rememberTv(s: Station) { lastTv = s; prefs.edit().putString("lastTv", com.office212.liveglobe.data.Library.toJson(s).toString()).apply() }

    fun loadTv(cc: String, force: Boolean = false) {
        if (!force && (tvStations.containsKey(cc) && tvFailed[cc] != true || tvLoading[cc] == true)) return
        if (!tvStations.containsKey(cc)) tv.cachedCountry(catalog, cc)?.let { tvStations[cc] = it }
        tvLoading[cc] = true; tvFailed[cc] = false
        scope.launch {
            try { tvStations[cc] = tv.country(catalog, cc) } catch (e: Exception) { if (!tvStations.containsKey(cc)) tvFailed[cc] = true }
            tvLoading[cc] = false
        }
    }
    fun pinnedTv(cc: String): List<Station> = tvStations[cc]?.filter { it.canon != null }?.sortedBy { it.canonOrder } ?: emptyList()
    /** the country in the middle of the view, for the hero line ("עכשיו על הגלובוס") */
    var focus by mutableStateOf<Country?>(null)
    var onScene: (Scene) -> Unit = {}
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
        scope.launch {
            CatalogRepo.refresh(ctx, catalogUrl)?.let { c ->
                catalog = c
                // stations already on screen take the new names and streams at once
                for (cc in stations.keys.toList()) radio.cachedCountry(c, cc)?.let { stations[cc] = it }
                rebuildScene()
            }
        }
        scope.launch {
            try { counts = radio.fetchCounts(); rebuildScene() } catch (_: Exception) {}
        }
        rebuildScene()
    }

    fun countryName(c: Country?) = c?.name(hebrew) ?: ""

    /** what lists show: without hidden stations, and without TV channels of the categories hidden in Settings (the site's hooks.visible, W416) */
    fun visible(list: List<Station>): List<Station> {
        val h = library.hidden.map { it.id }.toSet()
        val cats = settings.hiddenTvCats.split(',').filter { it.isNotEmpty() }.toSet()
        if (h.isEmpty() && cats.isEmpty()) return list
        return list.filter { it.id !in h && !(it.isTv && it.group.isNotEmpty() && it.group.split(';').any { g -> g.trim() in cats }) }
    }
    /** data saver: fewer lights on the globe (the site loads 250 station dots instead of 600). The globe may read it too. */
    val fewerLights get() = settings.saver
    /** the TV screen's channel list and stream statistics, here so the keyboard (L, I) can open them */
    var tvDrawer by mutableStateOf(false)
    var tvStats by mutableStateOf(false)

    fun count(cc: String) = stations[cc]?.size ?: counts[cc] ?: 0

    /** The dictionary's stations in this country, in dictionary order: גלגלצ, גלי צה"ל, כאן…, קול ברמה. */
    fun pinned(cc: String): List<Station> = stations[cc]?.filter { it.canon != null }?.sortedBy { it.canonOrder } ?: emptyList()

    fun stationById(id: String): Station? =
        stations.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.id == id } }
            ?: tvStations.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.id == id } }
            ?: library.recent.firstOrNull { it.id == id } ?: library.favorites.firstOrNull { it.id == id }

    /** A dictionary entry as a playable station: from the country's list, or its own fixed stream. */
    fun resolve(a: com.office212.liveglobe.data.Alias): Station? =
        (if (a.kind == "tv") tvStations[a.cc] else stations[a.cc])?.firstOrNull { it.canon == a.id }
            ?: if (a.kind == "tv") null else stations[a.cc]?.firstOrNull { it.canon == a.id }
            ?: a.stream?.let { Station("a:" + a.id, a.he, it, emptyList(), "", a.cc, emptyList(), "", 0, null, null, 0, 0, a.id, a.order) }

    fun select(c: Country?) {
        selected = c
        if (c != null) { load(c.a2); loadTv(c.a2) }
        rebuildScene()
    }

    fun load(cc: String, force: Boolean = false) {
        if (!force && (stations.containsKey(cc) && failed[cc] != true || loading[cc] == true)) return
        if (!stations.containsKey(cc)) radio.cachedCountry(catalog, cc)?.let { stations[cc] = it; rebuildScene() }
        loading[cc] = true; failed[cc] = false
        loadJobs[cc]?.cancel()
        loadJobs[cc] = scope.launch {
            try { stations[cc] = radio.fetchCountry(catalog, cc) }
            catch (e: Exception) { if (!stations.containsKey(cc)) failed[cc] = true }
            loading[cc] = false
            rebuildScene()
        }
    }

    fun rebuildScene(playingId: String? = lastPlaying) {
        lastPlaying = playingId
        val cat = catalog
        val sel = selected
        val mode = settings.colouring
        val maxLog = log10((counts.values.maxOrNull() ?: 1) + 1.0)
        val countries = cat.countries.mapNotNull { c ->
            val n = counts[c.a2] ?: 0
            // the site's country colouring: plain, by number of stations (heat), or the countries in your passport
            val colour = when (mode) {
                "heat" -> { val t = (log10(n + 1.0) / maxLog).toFloat().coerceIn(0f, 1f); android.graphics.Color.HSVToColor(floatArrayOf(220f - 190f * t, 0.75f, 0.55f + 0.45f * t)) }
                "visited" -> if (stats.passport.containsKey(c.a2)) 0xFF86E08A.toInt() else 0x66FFB547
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
            for (s in list) {
                val geoOk = s.lat != null && s.lng != null && abs(s.lat - c.lat) < 12 && abs(Camera.wrap(s.lng - c.lng)) < 18
                val (la, lo) = if (geoOk) Pair(s.lat!!, s.lng!!) else spiral(c, k++)
                st += Marker(
                    id = s.id, cc = cc, lat = la, lon = lo, label = s.name,
                    priority = (if (s.canon != null) 20f - s.canonOrder * 0.1f else 0f) + log10(s.clicks + s.votes + 1.0).toFloat() * 0.5f,
                    size = if (s.canon != null) 7.5f else 5.5f,
                    color = if (s.id == playingId) 0xFFFF5A5A.toInt() else if (s.canon != null) 0xFFFFB547.toInt() else 0xFFFFD9A0.toInt(),
                    isStation = true, fadesWithStations = false,
                )
            }
        }
        val rings = sel?.let { geo.shapes[it.num] } ?: emptyList()
        // the flight arc: from the home country to what is playing
        val homeC = cat.byA2[settings.homeCc]
        val playing = playingId?.let { id -> stations.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.id == id } } ?: tvStations.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.id == id } } }
        val to = playing?.let { p -> if (p.lat != null && p.lng != null) p.lat to p.lng else cat.byA2[p.cc]?.let { it.lat to it.lng } }
        val arc = if (settings.arc && homeC != null && to != null && playing?.cc != homeC.a2) (homeC.lat to homeC.lng) to to else null
        onScene(Scene(countries, st, sel?.a2, rings, playingId, ++sceneVersion, arc?.first, arc?.second))
    }
    private var lastPlaying: String? = null

    /** Stations without coordinates spread in a sunflower around their country's point, so they separate when you zoom in. */
    private fun spiral(c: Country, k: Int): Pair<Double, Double> {
        val r = 0.16 * sqrt(k + 0.5)
        val a = k * 2.39996323
        return Pair(c.lat + r * sin(a), c.lng + r * cos(a) / max(0.3, cos(Math.toRadians(c.lat))))
    }
}
