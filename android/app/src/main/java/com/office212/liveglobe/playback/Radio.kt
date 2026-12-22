package com.office212.liveglobe.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.launch
import com.office212.liveglobe.data.Station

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
    /** kids mode starts clean: "the previous channel" is not what a grown-up watched */
    fun forgetPrevious() { previous = null }
    /** quality, audio and subtitle choices of the current stream, refreshed when its tracks change */
    var tracks by mutableStateOf(androidx.media3.common.Tracks.EMPTY); private set
    var videoSize by mutableStateOf(androidx.media3.common.VideoSize.UNKNOWN); private set
    var audioOnly by mutableStateOf(false); private set
    var onPlay: (Station) -> Unit = {}
    private var pending: (() -> Unit)? = null

    // ---------- the app's side: queue, history, alternates, remembered volume ----------
    private var host: com.office212.liveglobe.AppState? = null
    private var hostPlay: (Station) -> Unit = {}
    private val scope = kotlinx.coroutines.MainScope()
    /** a short line for the bar while something happens that has no status of its own ("מחפש מקור חלופי…") */
    var note by mutableStateOf<String?>(null); private set
    /** each play gets a number; the service echoes it with its status, so a stale "dead" of the previous play is ignored */
    private var serial = 0
    private var startedSerial = 0
    /** the station whose alternates were already searched (an alternate that dies too is given up, as on the site) */
    private var altTried: String? = null
    private var altSearching: String? = null
    private var nextIsAlt = false
    private var startVolume = -1f

    /**
     * Connects playback to the app: [play] is the app's own play (history, last station, TV screen). From here on
     * next/previous from the lock screen walk the queue, history is written when a station actually starts,
     * dead stations look for alternate sources, and the volume set last time comes back.
     */
    fun attach(state: com.office212.liveglobe.AppState, play: (Station) -> Unit) {
        host = state; hostPlay = play
        PlaybackService.attach(this)
        startVolume = state.settings.volume.coerceIn(0f, 1f)
        controller?.let { c -> if (c.mediaItemCount == 0) { c.volume = startVolume; volume = startVolume } }
    }

    /** Next or previous in the queue the playing item was started from, skipping what failed (app.js step). */
    fun step(dir: Int) {
        val st = host ?: return
        val q = queueNow()
        PlayQueue.stepIndex(q.map { it.id }, station?.id, dir, st.deadNow)?.let { hostPlay(q[it]) }
    }
    fun canStep() = queueNow().size > 1
    /** The list the playing item was started from; when a screen played it without handing over its list,
     *  the country's list (or the favourites) that holds it, so next and previous still mean something. */
    fun queueNow(): List<Station> {
        val st = host ?: return emptyList()
        val id = station?.id ?: return st.queue
        fun List<Station>?.has() = this != null && size > 1 && any { it.id == id }
        val cc = station?.cc ?: ""
        // kids mode: next and previous (also from the lock screen) stay inside the children's list
        if (st.settings.kids) return st.queue.takeIf { it.has() } ?: emptyList()
        return st.queue.takeIf { it.has() } ?: st.stations[cc].takeIf { it.has() } ?: st.tvStations[cc].takeIf { it.has() }
            ?: st.library.favorites.takeIf { it.has() } ?: st.queue
    }

    private fun he() = host?.hebrew ?: true

    private var refusedId: String? = null
    /** The stream is gone after every address was tried: look for the same station elsewhere before giving up (fx.js / tvplus.js alternates). */
    private fun lookForAlternates(s: Station): Boolean {
        val st = host ?: return false
        if (altTried == s.id) return false
        val ok = if (s.isTv) st.settings.tvAlt && s.ch.isNotEmpty() else st.settings.altSource && s.id.startsWith("r:")
        if (!ok) return false
        altTried = s.id; altSearching = s.id
        refusedId = if (status == Status.BLOCKED) s.id else null
        note = if (he()) "מחפש מקור חלופי…" else "Looking for another source…"
        scope.launch {
            val hidden = st.library.hidden.map { it.id }.toSet()
            val fresh = findAlternates(s, st.catalog, st.radio, st.tv, st.tvStations[s.cc.ifEmpty { "US" }]) { it.id !in st.deadNow && (s.isTv || it.id !in hidden) }
            altSearching = null; note = null
            if (station?.id != s.id) return@launch // the person moved on meanwhile
            if (fresh.isEmpty()) { sync(); return@launch }
            st.toast(if (s.isTv) (if (he()) "עברנו למקור חלופי של הערוץ" else "Switched to another source of this channel")
                else (if (he()) "עברנו למקור חלופי של \"${s.name}\"" else "Switched to another source of \"${s.name}\""))
            nextIsAlt = true
            // the same item, a new address: it keeps its place in the queue, its favourite star and its name
            hostPlay(s.copy(url = fresh[0], alts = fresh.drop(1).take(6)))
        }
        return true
    }

    /** History is written when playback actually starts (app.js onPlaying → addRecent), not when it is asked for. */
    private fun started(s: Station) {
        val st = host ?: return
        if (s.id.startsWith("g:")) return // the game's mystery station stays a mystery
        st.library.played(s)
    }

    /** Screenshots without a service: show a station in a given state. */
    fun preview(s: Station?, st: Status) { station = s; status = st }

    /** The last station waits in the bar, paused, until play is pressed (the site's "resume last station"). */
    private var staged: Pair<Station, String>? = null
    fun stage(s: Station, countryName: String) { staged = s to countryName }

    fun connect() {
        if (controller != null || joining != null) return
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val f = MediaController.Builder(ctx, token)
            .setListener(object : MediaController.Listener {
                override fun onExtrasChanged(controller: MediaController, extras: Bundle) = sync()
                override fun onCustomCommand(controller: MediaController, command: androidx.media3.session.SessionCommand, args: Bundle): com.google.common.util.concurrent.ListenableFuture<androidx.media3.session.SessionResult> {
                    if (command.customAction == PlaybackService.CMD_STEP) step(args.getInt(PlaybackService.EXTRA_DIR, 1))
                    return com.google.common.util.concurrent.Futures.immediateFuture(androidx.media3.session.SessionResult(androidx.media3.session.SessionResult.RESULT_SUCCESS))
                }
            })
            .buildAsync()
        joining = f
        f.addListener({
            if (joining === f) joining = null
            val c = try { f.get() } catch (e: Exception) { return@addListener }
            controller = c; player = c
            // the sound-only choice made before the app's screen was closed
            audioOnly = androidx.media3.common.C.TRACK_TYPE_VIDEO in c.trackSelectionParameters.disabledTrackTypes && !PlaybackService.videoParked
            if (startVolume >= 0f && c.mediaItemCount == 0) c.volume = startVolume
            c.addListener(object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) = sync()
            })
            // a station chosen before the connection was ready starts now; reading the still empty player first would close its screen
            pending?.let { pending = null; it() } ?: sync()
        }, ContextCompat.getMainExecutor(ctx))
    }

    private var joining: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
    fun release() { PlaybackService.detach(this); joining?.let { MediaController.releaseFuture(it) }; joining = null; controller?.release(); controller = null }

    /** Session extras from the service: connecting | live | retry | dead | stopped */
    private fun sync() {
        val c = controller ?: return
        if (staged != null && c.mediaItemCount == 0) return // the last station waits in the bar; the empty player must not clear it
        val ex = c.sessionExtras
        // started by the service itself (an alarm, a step while the app was closed): its statuses count from here on
        ex.getInt(PlaybackService.EXTRA_TOKEN).let { t -> if (t > serial && c.mediaItemCount > 0) {
            if (serial == 0 && ex.getString(PlaybackService.EXTRA_STATUS) == "live") startedSerial = t
            serial = t; staged = null } }
        // a "dead" or "blocked" left over from the previous play does not count for this one
        val s = ex.getString(PlaybackService.EXTRA_STATUS)?.takeUnless { (it == "dead" || it == "blocked") && serial > 0 && ex.getInt(PlaybackService.EXTRA_TOKEN) != serial }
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
        val cur = station
        // the broadcaster refused the channel itself; a backup that is simply dead does not change that
        if (cur != null && status == Status.DEAD && refusedId == cur.id) status = Status.BLOCKED
        if (cur != null && status == Status.LIVE) refusedId = null
        if (cur != null && altSearching == cur.id) status = Status.CONNECTING
        else if (cur != null && (status == Status.DEAD || status == Status.BLOCKED) && lookForAlternates(cur)) status = Status.CONNECTING
        if (cur != null && status == Status.LIVE && serial > 0 && startedSerial != serial) { startedSerial = serial; started(cur) }
    }

    private fun restored(item: MediaItem) {
        // the app reopened while the service kept playing
        PlayQueue.find(item.mediaId)?.let { s ->
            if (station != null) previous = station else if (previous == null) previous = PlayQueue.previous
            station = s
            host?.let { h -> if (h.queue.none { it.id == s.id }) h.queue = PlayQueue.items; h.deadNow.addAll(PlayQueue.dead.filter { it !in h.deadNow }) }
            return
        }
        val m = item.mediaMetadata
        station = Station(item.mediaId, m.title?.toString() ?: "", item.localConfiguration?.uri?.toString() ?: "", emptyList(),
            m.artworkUri?.toString() ?: "", m.extras?.getString("cc") ?: "", emptyList(), "", 0, null, null, 0, 0, null, 0,
            kind = m.extras?.getString("kind") ?: "radio", quality = m.extras?.getString("quality") ?: "", group = m.extras?.getString("group") ?: "")
    }

    fun play(s: Station, countryName: String) {
        if (station != null && station?.id != s.id) previous = station
        station = s; status = Status.CONNECTING; attempt = 0; staged = null
        if (!nextIsAlt) altTried = null
        nextIsAlt = false; altSearching = null; note = null
        val token = PlaybackService.newToken(); serial = token
        val reconnect = host?.settings?.reconnect ?: true
        // with "מעבר למקור חלופי" (radio) or "מקור חלופי לערוץ" (TV) off, only the station's own address is played
        val alts = if (host?.settings?.let { if (s.isTv) it.tvAlt else it.altSource } != false) s.alts else emptyList()
        if (audioOnly) listenOnly(false)
        onPlay(s)
        PlayQueue.set(ctx, queueNow(), s)
        val run = {
            val c = controller!!
            val item = stationItem(s, host?.library?.nameOf(s) ?: s.name, countryName, alts, reconnect, token)
            c.setMediaItem(item); c.prepare(); c.play()
        }
        if (controller != null) run() else { pending = run; connect() }
    }

    fun toggle() {
        staged?.let { (s, n) -> staged = null; play(s, n); return }
        val c = controller ?: return
        if (status == Status.DEAD || status == Status.BLOCKED) { altTried = null; station?.let { play(it, "") }; return }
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
    fun retry() { altTried = null; station?.let { s -> controller?.let { play(s, "") } } }

    fun stop() {
        controller?.sendCustomCommand(androidx.media3.session.SessionCommand(PlaybackService.CMD_STOP, Bundle.EMPTY), Bundle.EMPTY)
        station = null; status = Status.IDLE; note = null; altSearching = null
    }

    /** For the TV stream statistics: frames dropped / shown, and which engine plays it (the site's "נגן: HLS / מובנה"). */
    class Engine(val dropped: Int, val frames: Int, val hls: Boolean)
    fun engine(): Engine? {
        val p = PlaybackService.exo ?: return null
        val d = p.videoDecoderCounters
        d?.ensureUpdated()
        val dropped = d?.droppedBufferCount ?: 0
        return Engine(dropped, (d?.renderedOutputBufferCount ?: 0) + (d?.skippedOutputBufferCount ?: 0) + dropped, p.currentManifest is androidx.media3.exoplayer.hls.HlsManifest)
    }
}
