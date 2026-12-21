package com.office212.liveglobe.playback

import android.content.ComponentName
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.office212.liveglobe.data.Station
import java.io.ByteArrayOutputStream

/** The app's side of playback: a MediaController bound to PlaybackService, exposed as Compose state. */
class Radio(private val ctx: Context) {
    enum class Status { IDLE, CONNECTING, LIVE, PAUSED, RETRY, DEAD, BLOCKED }

    var station by mutableStateOf<Station?>(null); private set
    var status by mutableStateOf(Status.IDLE); private set
    var attempt by mutableStateOf(0); private set
    var volume by androidx.compose.runtime.mutableFloatStateOf(1f); private set
    fun changeVolume(v: Float) { volume = v; controller?.volume = v }
    /** the player itself, for the video view and the track sheets (a MediaController is a Player) */
    var controller: MediaController? = null; private set
    var player by mutableStateOf<Player?>(null); private set
    val isTv get() = station?.isTv == true
    /** the channel before this one, for "back to the previous channel" */
    var previous by mutableStateOf<Station?>(null); private set
    /** quality, audio and subtitle choices of the current stream, refreshed when its tracks change */
    var tracks by mutableStateOf(androidx.media3.common.Tracks.EMPTY); private set
    var videoSize by mutableStateOf(androidx.media3.common.VideoSize.UNKNOWN); private set
    var audioOnly by mutableStateOf(false); private set
    var onPlay: (Station) -> Unit = {}
    private var pending: (() -> Unit)? = null

    /** Screenshots without a service: show a station in a given state. */
    fun preview(s: Station?, st: Status) { station = s; status = st }

    /** The last station waits in the bar, paused, until play is pressed (the site's "resume last station"). */
    private var staged: Pair<Station, String>? = null
    fun stage(s: Station, countryName: String) { staged = s to countryName }

    fun connect() {
        if (controller != null) return
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val f = MediaController.Builder(ctx, token)
            .setListener(object : MediaController.Listener {
                override fun onExtrasChanged(controller: MediaController, extras: Bundle) = sync()
            })
            .buildAsync()
        f.addListener({
            val c = try { f.get() } catch (e: Exception) { return@addListener }
            controller = c; player = c
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = sync()
            })
            sync()
            pending?.invoke(); pending = null
        }, ContextCompat.getMainExecutor(ctx))
    }

    fun release() { controller?.release(); controller = null }

    /** Session extras from the service: connecting | live | retry | dead | stopped */
    private fun sync() {
        val c = controller ?: return
        val ex = c.sessionExtras
        val s = ex.getString(PlaybackService.EXTRA_STATUS)
        attempt = ex.getInt(PlaybackService.EXTRA_ATTEMPT)
        volume = c.volume
        tracks = c.currentTracks; videoSize = c.videoSize
        status = when {
            c.mediaItemCount == 0 || s == "stopped" -> Status.IDLE
            s == "dead" -> Status.DEAD
            s == "blocked" -> Status.BLOCKED
            s == "retry" -> Status.RETRY
            c.isPlaying -> Status.LIVE
            !c.playWhenReady -> Status.PAUSED
            else -> Status.CONNECTING
        }
        if (status == Status.IDLE && c.mediaItemCount == 0) station = null
        c.currentMediaItem?.mediaId?.let { id -> if (station?.id != id) restored(c.currentMediaItem!!) }
    }

    private fun restored(item: MediaItem) {
        // the app reopened while the service kept playing
        val m = item.mediaMetadata
        station = Station(item.mediaId, m.title?.toString() ?: "", item.localConfiguration?.uri?.toString() ?: "", emptyList(),
            m.artworkUri?.toString() ?: "", m.extras?.getString("cc") ?: "", emptyList(), "", 0, null, null, 0, 0, null, 0,
            kind = m.extras?.getString("kind") ?: "radio", quality = m.extras?.getString("quality") ?: "", group = m.extras?.getString("group") ?: "")
    }

    fun play(s: Station, countryName: String) {
        if (station != null && station?.id != s.id) previous = station
        station = s; status = Status.CONNECTING; attempt = 0
        if (audioOnly) listenOnly(false)
        onPlay(s)
        val run = {
            val c = controller!!
            val meta = MediaMetadata.Builder()
                .setTitle(s.name).setArtist(countryName).setStation(s.name)
                .setIsPlayable(true).setMediaType(if (s.isTv) MediaMetadata.MEDIA_TYPE_TV_CHANNEL else MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                .setExtras(Bundle().apply { putString("cc", s.cc); putString("kind", s.kind); putString("quality", s.quality); putString("group", s.group) })
                .apply { if (s.logo.startsWith("https")) setArtworkUri(Uri.parse(s.logo)) else setArtworkData(tile(s.name), MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
                .build()
            val item = MediaItem.Builder().setMediaId(s.id).setUri(s.url).setMediaMetadata(meta)
                .apply { if (Regex("\\.m3u8?(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(s.url)) setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8) }
                .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(s.url))
                    .setExtras(Bundle().apply { putStringArrayList(PlaybackService.EXTRA_ALTS, ArrayList(s.alts)) }).build())
                .setLiveConfiguration(MediaItem.LiveConfiguration.Builder().build())
                .build()
            c.setMediaItem(item); c.prepare(); c.play()
        }
        if (controller != null) run() else { pending = run; connect() }
    }

    fun toggle() {
        val c = controller ?: return
        staged?.let { (s, n) -> staged = null; play(s, n); return }
        if (status == Status.DEAD || status == Status.BLOCKED) { station?.let { play(it, "") }; return }
        if (c.playWhenReady) c.pause() else { if (c.playbackState == Player.STATE_IDLE) c.prepare(); c.play() }
    }

    /** Quality: null = automatic; otherwise a video track (group index, track index) of the current stream. */
    fun selectVideo(group: Int?, track: Int = 0) = selectTrack(androidx.media3.common.C.TRACK_TYPE_VIDEO, group, track)
    fun selectAudio(group: Int?, track: Int = 0) = selectTrack(androidx.media3.common.C.TRACK_TYPE_AUDIO, group, track)
    /** Subtitles: null = off */
    fun selectText(group: Int?, track: Int = 0) {
        val c = controller ?: return
        val b = c.trackSelectionParameters.buildUpon().clearOverridesOfType(androidx.media3.common.C.TRACK_TYPE_TEXT)
        if (group == null) b.setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, true)
        else { b.setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_TEXT, false); b.addOverride(androidx.media3.common.TrackSelectionOverride(tracks.groups[group].mediaTrackGroup, track)) }
        c.trackSelectionParameters = b.build()
    }
    private fun selectTrack(type: Int, group: Int?, track: Int) {
        val c = controller ?: return
        val b = c.trackSelectionParameters.buildUpon().clearOverridesOfType(type)
        if (group != null) b.addOverride(androidx.media3.common.TrackSelectionOverride(tracks.groups[group].mediaTrackGroup, track))
        c.trackSelectionParameters = b.build()
    }
    /** Listen only: the picture is switched off to save battery and data; the sound goes on. */
    fun listenOnly(on: Boolean) {
        val c = controller ?: return
        audioOnly = on
        c.trackSelectionParameters = c.trackSelectionParameters.buildUpon().setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO, on).build()
    }
    /** Back to the live edge after a pause. */
    fun goLive() { controller?.let { it.seekToDefaultPosition(); it.play() } }
    fun retry() { station?.let { s -> controller?.let { play(s, "") } } }

    fun stop() {
        controller?.sendCustomCommand(androidx.media3.session.SessionCommand(PlaybackService.CMD_STOP, Bundle.EMPTY), Bundle.EMPTY)
        station = null; status = Status.IDLE
    }

    /** A lettered tile like the website's, for stations without a logo, so the notification never shows a blank square. */
    private fun tile(name: String): ByteArray {
        val n = 256; val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val c = Canvas(b)
        val hue = (name.hashCode() and 0xffff) % 360
        val p = Paint().apply { shader = LinearGradient(0f, 0f, n.toFloat(), n.toFloat(), Color.HSVToColor(floatArrayOf(hue.toFloat(), .55f, .42f)), Color.HSVToColor(floatArrayOf((hue + 40f) % 360, .6f, .22f)), Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, n.toFloat(), n.toFloat(), p)
        val letters = name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }.uppercase()
        val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 110f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
        c.drawText(letters, n / 2f, n / 2f - (t.descent() + t.ascent()) / 2, t)
        return ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    }
}
