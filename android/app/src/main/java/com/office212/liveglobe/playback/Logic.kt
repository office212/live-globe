package com.office212.liveglobe.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import com.office212.liveglobe.data.Catalog
import com.office212.liveglobe.data.Library
import com.office212.liveglobe.data.RadioBrowser
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.data.TvRepo
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale

// What PlaybackService decides by itself, with no screen behind it. The app runs in the same process and shares these objects.

/** The sleep timer: kept here and run by PlaybackService, so it fires after Android has destroyed the activity. */
object Sleep {
    const val FADE_MS = 12_000L
    /** when playback stops (epoch ms), 0 = off; Compose state, so the countdown follows it */
    var until by mutableLongStateOf(0L); private set
    /** grows each time the timer stopped playback, so the app can say so */
    var fired by mutableIntStateOf(0); private set
    /** the running service listens here for a new, longer or cancelled timer */
    var onChange: (() -> Unit)? = null
    fun set(t: Long) { until = t; onChange?.invoke() }
    fun done(stopped: Boolean) { until = 0L; if (stopped) fired++ }
}

/** The fade before the sleep timer stops ("דעיכה לפני כיבוי", W380), and the way back to the volume from before it. */
class SleepFade {
    private var base = -1f
    private var last = -1f
    /** The volume to set now, or null to leave it. [left] ms to go; a volume the person set during the fade becomes the one to return to. */
    fun tick(left: Long, playing: Boolean, on: Boolean, volume: Float): Float? {
        if (!on || !playing || left <= 0 || left >= Sleep.FADE_MS) return restore()
        if (base < 0f || kotlin.math.abs(volume - last) > 0.01f) base = volume
        last = base * (left / Sleep.FADE_MS.toFloat()).coerceIn(0.02f, 1f)
        return last
    }
    fun restore(): Float? = base.takeIf { it >= 0f }.also { base = -1f; last = -1f }
}

/** When to try a dropped stream again: every address gets several rounds with growing pauses; with no network it waits and nothing is counted. */
class Reconnect {
    var attempt = 0; private set
    fun reset() { attempt = 0 }
    /** ms until the next try, or [GIVE_UP] or [WAIT_NETWORK]. [reconnect] off: each address once. [quick]: the server answered with a refusal.
     * [heard] false: it has not played yet, so each address gets one try and one more in all, and then the person is told (the site gives up after one). */
    fun next(addresses: Int, reconnect: Boolean, online: Boolean, quick: Boolean = false, heard: Boolean = true): Long {
        if (!online && reconnect) return WAIT_NETWORK
        attempt++
        val max = if (!reconnect) addresses - 1 else if (heard) maxOf(4, addresses * 2) else addresses
        if (attempt > max) return GIVE_UP
        return if (quick) 700L else minOf(8000L, 600L * (1L shl minOf(attempt - 1, 4)))
    }
    companion object { const val GIVE_UP = -1L; const val WAIT_NETWORK = -2L }
}

/** What next and previous walk: the list the playing item was started from. Kept on disk, so it is there without the app's screen. */
object PlayQueue {
    var items: List<Station> = emptyList(); private set
    var current: Station? = null; private set
    /** the item before this one, for "back to the previous channel" */
    var previous: Station? = null; private set
    /** what failed to start this session */
    val dead = HashSet<String>()

    fun set(ctx: Context, list: List<Station>, now: Station) {
        items = if (list.any { it.id == now.id }) list else listOf(now)
        move(ctx, now)
    }
    fun move(ctx: Context, now: Station) {
        if (current != null && current?.id != now.id) previous = current
        current = now
        save(ctx.applicationContext, window(items, now.id), now)
    }
    /** another listener, or a child: play on the lock screen does not bring back what the last one had on */
    fun clear(ctx: Context) {
        items = emptyList(); current = null; previous = null
        val app = ctx.applicationContext; disk.execute { app.getSharedPreferences("queue", Context.MODE_PRIVATE).edit().clear().apply() }
    }
    fun find(id: String): Station? = current?.takeIf { it.id == id } ?: items.firstOrNull { it.id == id }
    fun neighbour(dir: Int): Station? = stepIndex(items.map { it.id }, current?.id, dir, dead)?.let { items[it] }

    /** after a new process: what was playing and its list */
    fun load(ctx: Context) {
        if (current != null) return
        try {
            val p = ctx.getSharedPreferences("queue", Context.MODE_PRIVATE)
            current = Library.fromJson(JSONObject(p.getString("now", null) ?: return))
            items = JSONArray(p.getString("list", "[]")).let { a -> List(a.length()) { Library.fromJson(a.getJSONObject(it)) } }
        } catch (e: Exception) { /* nothing saved, or unreadable: no queue */ }
    }

    private val disk = java.util.concurrent.Executors.newSingleThreadExecutor { Thread(it, "lg-queue").apply { isDaemon = true } }
    private fun save(ctx: Context, list: List<Station>, now: Station) = disk.execute {
        ctx.getSharedPreferences("queue", Context.MODE_PRIVATE).edit()
            .putString("list", JSONArray(list.map { Library.toJson(it) }).toString()).putString("now", Library.toJson(now).toString()).apply()
    }

    /** at most 50 items on each side of the playing one go to disk */
    fun window(l: List<Station>, id: String, side: Int = 50): List<Station> {
        val i = l.indexOfFirst { it.id == id }.coerceAtLeast(0)
        return l.subList((i - side).coerceAtLeast(0), (i + side + 1).coerceAtMost(l.size)).toList()
    }

    /**
     * The next ([dir] 1) or previous (-1) place in a list that wraps, passing over what failed. When everything else failed, the
     * plain neighbour (it may be back). Null when there is nowhere to go.
     */
    fun stepIndex(ids: List<String>, current: String?, dir: Int, dead: Collection<String>): Int? {
        val n = ids.size
        val at = ids.indexOf(current)
        if (n == 0 || (n == 1 && at == 0)) return null
        val from = if (at >= 0) at else if (dir > 0) -1 else n
        val others = (1..(if (at >= 0) n - 1 else n)).map { (from + dir * it).mod(n) }
        return others.firstOrNull { ids[it] !in dead } ?: others.first()
    }
}

/** A station as the player takes it: the same item from the app, an alarm, and the service's own steps. */
fun stationItem(s: Station, title: String, artist: String, alts: List<String>, reconnect: Boolean, token: Int): MediaItem {
    val meta = MediaMetadata.Builder()
        .setTitle(title).setArtist(artist).setStation(s.name)
        .setIsPlayable(true).setMediaType(if (s.isTv) MediaMetadata.MEDIA_TYPE_TV_CHANNEL else MediaMetadata.MEDIA_TYPE_RADIO_STATION)
        .setExtras(Bundle().apply { putString("cc", s.cc); putString("kind", s.kind); putString("quality", s.quality); putString("group", s.group) })
        .apply { if (s.logo.startsWith("https")) setArtworkUri(Uri.parse(s.logo)) else setArtworkData(tile(s.name), MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
        .build()
    return MediaItem.Builder().setMediaId(s.id).setUri(s.url).setMediaMetadata(meta)
        .apply { if (Regex("\\.m3u8?(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(s.url)) setMimeType(MimeTypes.APPLICATION_M3U8) }
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(s.url))
            .setExtras(Bundle().apply { putStringArrayList(PlaybackService.EXTRA_ALTS, ArrayList(alts)); putBoolean(PlaybackService.EXTRA_RECONNECT, reconnect); putInt(PlaybackService.EXTRA_TOKEN, token) }).build())
        .setLiveConfiguration(MediaItem.LiveConfiguration.Builder().build())
        .build()
}

fun isHebrew(ctx: Context) = runCatching { ctx.getSharedPreferences("lg", Context.MODE_PRIVATE).getString("lang", "he") }.getOrNull() != "en"
fun countryLabel(cc: String, he: Boolean): String = if (cc.length != 2) "" else Locale("", cc).getDisplayCountry(Locale(if (he) "he" else "en")).let { if (it == cc) "" else it }

/** Other addresses of the same station: radio by its exact name in the directory, TV by its channel id in the country's list and the world's (fx.js / tvplus.js alternates). */
suspend fun findAlternates(s: Station, cat: Catalog, radio: RadioBrowser, tv: TvRepo, country: List<Station>?, usable: (Station) -> Boolean): List<String> {
    val tried = (listOf(s.url) + s.alts).toHashSet()
    val urls: List<String> = try {
        if (s.isTv) {
            val list = country ?: runCatching { tv.country(cat, s.cc.ifEmpty { "US" }) }.getOrDefault(emptyList())
            // the world list is large: a few seconds for it, then the person gets an answer
            val index = kotlinx.coroutines.withTimeoutOrNull(6000) { runCatching { tv.index(cat) }.getOrDefault(emptyList()) } ?: emptyList()
            (list + index).filter { it.ch.equals(s.ch, true) && usable(it) }.flatMap { listOf(it.url) + it.alts }
        } else {
            val p = buildMap { put("name", s.name); put("nameExact", "true"); if (s.cc.isNotEmpty()) put("countrycode", s.cc) }
            radio.query(cat, p, "clicks", 0, 20).filter(usable).flatMap { listOf(it.url) + it.alts }
        }
    } catch (e: Exception) { emptyList() }
    return urls.filter { it.startsWith("http") && tried.add(it) }
}

/** A lettered tile like the website's, for stations without a logo, so the notification never shows a blank square. */
fun tile(name: String): ByteArray {
    val n = 256; val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val c = Canvas(b)
    val hue = (name.hashCode() and 0xffff) % 360
    val p = Paint().apply { shader = LinearGradient(0f, 0f, n.toFloat(), n.toFloat(), Color.HSVToColor(floatArrayOf(hue.toFloat(), .55f, .42f)), Color.HSVToColor(floatArrayOf((hue + 40f) % 360, .6f, .22f)), Shader.TileMode.CLAMP) }
    c.drawRect(0f, 0f, n.toFloat(), n.toFloat(), p)
    val letters = name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }.uppercase()
    val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 110f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
    c.drawText(letters, n / 2f, n / 2f - (t.descent() + t.ascent()) / 2, t)
    return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
