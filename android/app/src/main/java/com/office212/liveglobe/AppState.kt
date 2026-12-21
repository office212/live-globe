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

class AppState(private val ctx: Context, private val scope: CoroutineScope, val geo: Geo) {
    var catalog by mutableStateOf(CatalogRepo.loadLocal(ctx))
    val radio = RadioBrowser(ctx)
    var counts by mutableStateOf(radio.cachedCounts())
    var selected by mutableStateOf<Country?>(null)
    val stations = mutableStateMapOf<String, List<Station>>()
    val loading = mutableStateMapOf<String, Boolean>()
    val failed = mutableStateMapOf<String, Boolean>()
    var hebrew by mutableStateOf(true)
    val library = com.office212.liveglobe.data.Library(ctx)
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

    fun count(cc: String) = stations[cc]?.size ?: counts[cc] ?: 0

    /** The dictionary's stations in this country, in dictionary order: גלגלצ, גלי צה"ל, כאן…, קול ברמה. */
    fun pinned(cc: String): List<Station> = stations[cc]?.filter { it.canon != null }?.sortedBy { it.canonOrder } ?: emptyList()

    fun stationById(id: String): Station? =
        stations.values.firstNotNullOfOrNull { l -> l.firstOrNull { it.id == id } }
            ?: library.recent.firstOrNull { it.id == id } ?: library.favorites.firstOrNull { it.id == id }

    /** A dictionary entry as a playable station: from the country's list, or its own fixed stream. */
    fun resolve(a: com.office212.liveglobe.data.Alias): Station? =
        stations[a.cc]?.firstOrNull { it.canon == a.id }
            ?: a.stream?.let { Station("a:" + a.id, a.he, it, emptyList(), "", a.cc, emptyList(), "", 0, null, null, 0, 0, a.id, a.order) }

    fun select(c: Country?) {
        selected = c
        if (c != null) load(c.a2)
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
        val countries = cat.countries.mapNotNull { c ->
            val n = counts[c.a2] ?: 0
            if (n == 0 && counts.isNotEmpty() && c.a2 != sel?.a2) return@mapNotNull null
            Marker(
                id = "c:" + c.a2, cc = c.a2, lat = c.lat, lon = c.lng, label = c.name(hebrew),
                priority = log10(n + 1.0).toFloat() + (if (c.a2 == sel?.a2) 50f else 0f),
                size = (6.5 + 2.6 * log10(n + 1.0)).toFloat(), color = 0xFFFFB547.toInt(),
                isStation = false, fadesWithStations = stations.containsKey(c.a2),
            )
        }
        val st = ArrayList<Marker>()
        for ((cc, list) in stations) {
            val c = cat.byA2[cc] ?: continue
            var k = 0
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
        onScene(Scene(countries, st, sel?.a2, rings, playingId, ++sceneVersion))
    }
    private var lastPlaying: String? = null

    /** Stations without coordinates spread in a sunflower around their country's point, so they separate when you zoom in. */
    private fun spiral(c: Country, k: Int): Pair<Double, Double> {
        val r = 0.16 * sqrt(k + 0.5)
        val a = k * 2.39996323
        return Pair(c.lat + r * sin(a), c.lng + r * cos(a) / max(0.3, cos(Math.toRadians(c.lat))))
    }
}
