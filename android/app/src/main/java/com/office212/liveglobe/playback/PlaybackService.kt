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
    private var blockedHits = 0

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

        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stopButton = CommandButton.Builder(CommandButton.ICON_STOP)
            .setDisplayName(getString(R.string.stop))
            .setSessionCommand(SessionCommand(CMD_STOP, Bundle.EMPTY))
            .build()
        session = MediaSession.Builder(this, player)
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
                .add(SessionCommand(CMD_STOP, Bundle.EMPTY)).build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(s).setAvailableSessionCommands(cmds).build()
        }

        override fun onCustomCommand(s: MediaSession, c: MediaSession.ControllerInfo, cmd: SessionCommand, args: Bundle): ListenableFuture<SessionResult> {
            if (cmd.customAction == CMD_STOP) stopAll()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        /** Items from the app carry their address and alternates in requestMetadata; rebuild them into playable items. */
        override fun onAddMediaItems(s: MediaSession, c: MediaSession.ControllerInfo, items: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> {
            val out = items.map { it.buildUpon().setUri(it.requestMetadata.mediaUri ?: it.localConfiguration?.uri).build() }.toMutableList()
            out.firstOrNull()?.let { item ->
                val alts = item.requestMetadata.extras?.getStringArrayList(EXTRA_ALTS) ?: arrayListOf()
                urls = (listOf(item.localConfiguration?.uri.toString()) + alts).distinct()
                urlIndex = 0; attempt = 0
                blockedHits = 0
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
            if (state == Player.STATE_READY && player.playWhenReady) { attempt = 0; status("live") }
            bufferingSince = if (state == Player.STATE_BUFFERING) System.currentTimeMillis() else 0L
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) { attempt = 0; status("live") } }
        override fun onPlayerError(error: PlaybackException) {
            // 401/403/451 from the server: the broadcaster limits this stream to its own region (or to subscribers)
            var c: Throwable? = error.cause
            while (c != null) {
                if (c is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException && c.responseCode in setOf(401, 403, 451)) blockedHits++
                c = c.cause
            }
            Log.w(TAG, "stream error ${error.errorCodeName} on ${urls.getOrNull(urlIndex)}: ${error.message}")
            retry()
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

    private fun retry() {
        if (urls.isEmpty()) return
        attempt++
        val maxAttempts = maxOf(4, urls.size * 2)
        if (attempt > maxAttempts) {
            player.stop(); status(if (blockedHits > 0 && blockedHits * 2 >= attempt) "blocked" else "dead"); return
        }
        status("retry", attempt)
        urlIndex = (urlIndex + 1) % urls.size.coerceAtLeast(1)
        val delay = minOf(8000L, 600L * (1L shl minOf(attempt - 1, 4)))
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
        session?.setSessionExtras(Bundle().apply { putString(EXTRA_STATUS, s); putInt(EXTRA_ATTEMPT, n) })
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
        main.removeCallbacksAndMessages(null)
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    companion object {
        const val TAG = "LiveGlobe"
        const val CMD_STOP = "lg.stop"
        const val EXTRA_ALTS = "alts"
        const val EXTRA_STATUS = "status"
        const val EXTRA_ATTEMPT = "attempt"
    }
}
