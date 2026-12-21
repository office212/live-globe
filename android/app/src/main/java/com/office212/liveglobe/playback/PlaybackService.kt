package com.office212.liveglobe.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.office212.liveglobe.MainActivity
import com.office212.liveglobe.R

/**
 * Radio in a foreground media service: keeps playing with the screen off, under Waze, in the car.
 * The media session gives headphones, the lock screen, Bluetooth and car controls; Media3 posts the notification
 * (station name, logo, play/pause, stop). Audio focus and unplugged headphones are handled by the player.
 *
 * Reconnection: a dropped stream is retried with growing pauses, cycling through every address known for the station.
 * When all of them have failed several times the player stops for good and the app shows a clear Hebrew message.
 * The current state is published to the app through the session extras: status = connecting | live | retry | dead.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val main = Handler(Looper.getMainLooper())

    private var urls: List<String> = emptyList()
    private var urlIndex = 0
    private var attempt = 0
    private var bufferingSince = 0L
    /** which of the addresses the broadcaster refused (401/403/451), and how often */
    private val refusals = Refusals()
    /** the app's "חיבור מחדש אוטומטי": off = each address is tried once, no second round and no reconnect after a drop */
    private var reconnect = true
    /** echoed with every status, so the app can tell a stale "dead" of the previous play from the current one */
    private var token = 0

    // sound (fx.js): the effect chain inside the player, read from the same settings the app writes
    private val fx = FxProcessor()
    private lateinit var prefs: android.content.SharedPreferences
    /** kept in a field: SharedPreferences holds its listeners weakly */
    private val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> applyFx() }

    private fun applyFx() {
        fx.enabled = prefs.getBoolean("fx", false)
        fx.setEq(Eq.parse(prefs.getString("eq", "0,0,0,0,0") ?: ""))
        fx.boost = prefs.getFloat("boost", 1f).coerceIn(0.5f, 2f)
        fx.pan = prefs.getFloat("pan", 0f).coerceIn(-1f, 1f)
        fx.mono = prefs.getBoolean("mono", false)
        // fx.js: no fade when the person asked for reduced motion
        fx.fadeOn = prefs.getBoolean("fadeIn", true) && prefs.getString("motion", "auto") != "off"
    }

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences("settings", MODE_PRIVATE)
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        applyFx()
        val renderers = object : androidx.media3.exoplayer.DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: android.content.Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean) =
                androidx.media3.exoplayer.audio.DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput).setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(fx)).build()
        }
        // The emulator's own video decoder ("goldfish") shows a corner of the picture after a change of quality; phones do not have it.
        // Every real decoder keeps its place, the phone's hardware first.
        renderers.setMediaCodecSelector { mime, secure, tunneling ->
            androidx.media3.exoplayer.mediacodec.MediaCodecSelector.DEFAULT.getDecoderInfos(mime, secure, tunneling).sortedBy { if ("goldfish" in it.name) 1 else 0 }
        }
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("LiveGlobe-Android/1.0")
            .setConnectTimeoutMs(10_000).setReadTimeoutMs(12_000)
            .setAllowCrossProtocolRedirects(true)
        player = ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.addListener(listener)
        exo = player

        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stopButton = CommandButton.Builder(CommandButton.ICON_STOP)
            .setDisplayName(getString(R.string.stop))
            .setSessionCommand(SessionCommand(CMD_STOP, Bundle.EMPTY))
            .build()
        session = MediaSession.Builder(this, QueuePlayer(player))
            .setSessionActivity(open)
            .setCallback(Callback())
            .setCustomLayout(ImmutableList.of(stopButton))
            .build()
        main.post(watchdog)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    private inner class Callback : MediaSession.Callback {
        override fun onConnect(s: MediaSession, c: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            val cmds = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_STOP, Bundle.EMPTY)).add(SessionCommand(CMD_STEP, Bundle.EMPTY)).build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(s).setAvailableSessionCommands(cmds).build()
        }

        override fun onCustomCommand(s: MediaSession, c: MediaSession.ControllerInfo, cmd: SessionCommand, args: Bundle): ListenableFuture<SessionResult> {
            if (cmd.customAction == CMD_STOP) stopAll()
            if (cmd.customAction == CMD_STEP) step(args.getInt(EXTRA_DIR, 1))
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        /** Items from the app carry their address and alternates in requestMetadata; rebuild them into playable items. */
        override fun onAddMediaItems(s: MediaSession, c: MediaSession.ControllerInfo, items: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> {
            val out = items.map { it.buildUpon().setUri(it.requestMetadata.mediaUri ?: it.localConfiguration?.uri).build() }.toMutableList()
            out.firstOrNull()?.let { item ->
                val alts = item.requestMetadata.extras?.getStringArrayList(EXTRA_ALTS) ?: arrayListOf()
                urls = (listOf(item.localConfiguration?.uri.toString()) + alts).distinct()
                urlIndex = 0; attempt = 0
                reconnect = item.requestMetadata.extras?.getBoolean(EXTRA_RECONNECT, true) ?: true
                token = item.requestMetadata.extras?.getInt(EXTRA_TOKEN, 0) ?: 0
                refusals.clear()
                status("connecting")
                fx.armFade()
                // fx.js tuneSound: a burst of dial static when a radio station is changed by hand in the app
                val kind = item.mediaMetadata.extras?.getString("kind") ?: "radio"
                if (kind != "tv" && c.packageName == packageName && prefs.getBoolean("tune", true)) TuneSound.play(player.volume)
            }
            return Futures.immediateFuture(out)
        }
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_READY && player.playWhenReady) { attempt = 0; refusals.clear(); status("live") }
            bufferingSince = if (state == Player.STATE_BUFFERING) System.currentTimeMillis() else 0L
            // a live stream that "ends" has dropped (the site's 'dropped' event): reconnect, or give up when reconnecting is off
            if (state == Player.STATE_ENDED && player.playWhenReady && urls.isNotEmpty()) {
                Log.w(TAG, "stream ended"); if (reconnect) retry() else { player.stop(); status("dead") }
            }
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) { attempt = 0; status("live") } }
        override fun onVideoSizeChanged(v: androidx.media3.common.VideoSize) { if (v.height > 0) Log.i(TAG, "TV picture ${v.width}x${v.height}") }
        override fun onPlayerError(error: PlaybackException) {
            // 401/403/451 from the server: the broadcaster limits this stream to its own region (or to subscribers)
            var c: Throwable? = error.cause; var refusal = false
            while (c != null) {
                if (c is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException && c.responseCode in setOf(401, 403, 451)) refusal = true
                c = c.cause
            }
            Log.w(TAG, "stream error ${error.errorCodeName} on ${urls.getOrNull(urlIndex)}: ${error.message}")
            if (refusal) refusals.add(urlIndex)
            // a refusal is an answer, not a hiccup: say so within seconds instead of retrying for a minute
            if (refusal && refusals.final(urls.size)) { player.stop(); status("blocked"); return }
            retry(quick = refusal)
        }
    }

    /** A stream that hangs in buffering for 20 seconds counts as dropped. */
    private val watchdog = object : Runnable {
        override fun run() {
            if (bufferingSince > 0 && player.playWhenReady && System.currentTimeMillis() - bufferingSince > 20_000) {
                Log.w(TAG, "stalled 20 s, reconnecting"); bufferingSince = 0; retry()
            }
            main.postDelayed(this, 2000)
        }
    }

    private fun retry(quick: Boolean = false) {
        if (urls.isEmpty()) return
        attempt++
        // with reconnecting on, every address gets several rounds; off, each address once (the site's merged duplicates)
        val maxAttempts = if (reconnect) maxOf(4, urls.size * 2) else urls.size - 1
        if (attempt > maxAttempts) {
            player.stop(); status(if (refusals.mostly(attempt)) "blocked" else "dead"); return
        }
        status("retry", attempt)
        urlIndex = (urlIndex + 1) % urls.size.coerceAtLeast(1)
        val delay = if (quick) 700L else minOf(8000L, 600L * (1L shl minOf(attempt - 1, 4)))
        val forId = player.currentMediaItem?.mediaId
        main.postDelayed({
            val cur = player.currentMediaItem ?: return@postDelayed
            if (cur.mediaId != forId) return@postDelayed // the person chose another station meanwhile
            val next = cur.buildUpon().setUri(urls[urlIndex]).build()
            fx.armFade()
            player.setMediaItem(next)
            player.prepare(); player.play()
        }, delay)
    }

    private fun status(s: String, n: Int = 0) {
        session?.setSessionExtras(Bundle().apply { putString(EXTRA_STATUS, s); putInt(EXTRA_ATTEMPT, n); putInt(EXTRA_TOKEN, token) })
    }

    /**
     * Next and previous from the lock screen, the notification, headphones and the car walk the app's queue
     * (the site's mediaSession nexttrack / previoustrack → step). The service plays one item at a time, so it asks
     * the app: a custom command to the app's controller, which Radio.kt answers by playing the neighbour.
     */
    private fun step(dir: Int) {
        val s = session ?: return
        s.broadcastCustomCommand(SessionCommand(CMD_STEP, Bundle.EMPTY), Bundle().apply { putInt(EXTRA_DIR, dir) })
    }

    /** The session's view of the player: next and previous are always offered, and go to the app's queue. */
    private inner class QueuePlayer(p: Player) : androidx.media3.common.ForwardingPlayer(p) {
        private val extra = Player.Commands.Builder().addAll(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM).build()
        private fun widen(c: Player.Commands) = if (urls.isEmpty() && player.mediaItemCount == 0) c else c.buildUpon().addAll(extra).build()
        override fun getAvailableCommands(): Player.Commands = widen(super.getAvailableCommands())
        override fun isCommandAvailable(command: Int) = getAvailableCommands().contains(command)
        override fun hasNextMediaItem() = player.mediaItemCount > 0
        override fun hasPreviousMediaItem() = player.mediaItemCount > 0
        override fun seekToNext() = step(1)
        override fun seekToNextMediaItem() = step(1)
        override fun seekToPrevious() = step(-1)
        override fun seekToPreviousMediaItem() = step(-1)
        // listeners hear the same widened commands, so the notification keeps its previous / next buttons
        override fun addListener(listener: Player.Listener) = super.addListener(Cmds(listener))
        override fun removeListener(listener: Player.Listener) = super.removeListener(Cmds(listener))
        /** every callback passed on as it is (Kotlin's `by` skips Java default methods), the commands widened */
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        private inner class Cmds(val l: Player.Listener) : Player.Listener {
            override fun onAvailableCommandsChanged(availableCommands: Player.Commands) = l.onAvailableCommandsChanged(widen(availableCommands))
            override fun onEvents(player: Player, events: Player.Events) = l.onEvents(player, events)
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = l.onTimelineChanged(timeline, reason)
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = l.onMediaItemTransition(mediaItem, reason)
            override fun onTracksChanged(tracks: androidx.media3.common.Tracks) = l.onTracksChanged(tracks)
            override fun onMediaMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = l.onMediaMetadataChanged(mediaMetadata)
            override fun onPlaylistMetadataChanged(mediaMetadata: androidx.media3.common.MediaMetadata) = l.onPlaylistMetadataChanged(mediaMetadata)
            override fun onIsLoadingChanged(isLoading: Boolean) = l.onIsLoadingChanged(isLoading)
            override fun onLoadingChanged(isLoading: Boolean) = l.onLoadingChanged(isLoading)
            override fun onTrackSelectionParametersChanged(parameters: androidx.media3.common.TrackSelectionParameters) = l.onTrackSelectionParametersChanged(parameters)
            override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) = l.onPlayerStateChanged(playWhenReady, playbackState)
            override fun onPlaybackStateChanged(playbackState: Int) = l.onPlaybackStateChanged(playbackState)
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = l.onPlayWhenReadyChanged(playWhenReady, reason)
            override fun onPlaybackSuppressionReasonChanged(reason: Int) = l.onPlaybackSuppressionReasonChanged(reason)
            override fun onIsPlayingChanged(isPlaying: Boolean) = l.onIsPlayingChanged(isPlaying)
            override fun onRepeatModeChanged(repeatMode: Int) = l.onRepeatModeChanged(repeatMode)
            override fun onShuffleModeEnabledChanged(enabled: Boolean) = l.onShuffleModeEnabledChanged(enabled)
            override fun onPlayerError(error: PlaybackException) = l.onPlayerError(error)
            override fun onPlayerErrorChanged(error: PlaybackException?) = l.onPlayerErrorChanged(error)
            override fun onPositionDiscontinuity(reason: Int) = l.onPositionDiscontinuity(reason)
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) = l.onPositionDiscontinuity(oldPosition, newPosition, reason)
            override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) = l.onPlaybackParametersChanged(playbackParameters)
            override fun onSeekBackIncrementChanged(seekBackIncrementMs: Long) = l.onSeekBackIncrementChanged(seekBackIncrementMs)
            override fun onSeekForwardIncrementChanged(seekForwardIncrementMs: Long) = l.onSeekForwardIncrementChanged(seekForwardIncrementMs)
            override fun onMaxSeekToPreviousPositionChanged(maxSeekToPreviousPositionMs: Long) = l.onMaxSeekToPreviousPositionChanged(maxSeekToPreviousPositionMs)
            override fun onAudioSessionIdChanged(audioSessionId: Int) = l.onAudioSessionIdChanged(audioSessionId)
            override fun onAudioAttributesChanged(audioAttributes: AudioAttributes) = l.onAudioAttributesChanged(audioAttributes)
            override fun onVolumeChanged(volume: Float) = l.onVolumeChanged(volume)
            override fun onSkipSilenceEnabledChanged(skipSilenceEnabled: Boolean) = l.onSkipSilenceEnabledChanged(skipSilenceEnabled)
            override fun onDeviceInfoChanged(deviceInfo: androidx.media3.common.DeviceInfo) = l.onDeviceInfoChanged(deviceInfo)
            override fun onDeviceVolumeChanged(volume: Int, muted: Boolean) = l.onDeviceVolumeChanged(volume, muted)
            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) = l.onVideoSizeChanged(videoSize)
            override fun onSurfaceSizeChanged(width: Int, height: Int) = l.onSurfaceSizeChanged(width, height)
            override fun onRenderedFirstFrame() = l.onRenderedFirstFrame()
            override fun onCues(cues: List<androidx.media3.common.text.Cue>) = l.onCues(cues)
            override fun onCues(cueGroup: androidx.media3.common.text.CueGroup) = l.onCues(cueGroup)
            override fun onMetadata(metadata: androidx.media3.common.Metadata) = l.onMetadata(metadata)
            override fun equals(other: Any?) = other is Cmds && other.l == l
            override fun hashCode() = l.hashCode()
        }
    }

    private fun stopAll() {
        main.removeCallbacksAndMessages(null); main.post(watchdog)
        player.stop(); player.clearMediaItems(); urls = emptyList(); status("stopped")
        // "stop" in the notification means silence: the background noise goes too
        if (NoiseEngine.current.isNotEmpty()) { NoiseEngine.stop(); prefs.edit().putString("noise", "").apply() }
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // swiping the app away keeps the radio if it is playing, like any music app
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        if (exo === player) exo = null
        main.removeCallbacksAndMessages(null)
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    companion object {
        const val TAG = "LiveGlobe"
        const val CMD_STOP = "lg.stop"
        /** service → app: walk the queue (EXTRA_DIR 1 or -1) */
        const val CMD_STEP = "lg.step"
        const val EXTRA_DIR = "dir"
        const val EXTRA_RECONNECT = "reconnect"
        const val EXTRA_TOKEN = "token"
        /** the player itself, same process: the TV stream statistics read its decoder counters (a MediaController has none) */
        @Volatile var exo: ExoPlayer? = null; private set
        const val EXTRA_ALTS = "alts"
        const val EXTRA_STATUS = "status"
        const val EXTRA_ATTEMPT = "attempt"
    }
}

/** Counts refusals per address: final once every address has refused and one of them has refused twice (a stale token gets a second chance). */
class Refusals {
    private val hits = HashMap<Int, Int>()
    fun clear() = hits.clear()
    fun add(index: Int) { hits[index] = (hits[index] ?: 0) + 1 }
    fun final(addresses: Int) = hits.size >= addresses && hits.values.sum() > addresses
    fun mostly(attempts: Int) = hits.values.sum().let { it > 0 && it * 2 >= attempts }
}
