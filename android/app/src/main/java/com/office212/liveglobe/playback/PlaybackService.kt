package com.office212.liveglobe.playback

import android.app.ActivityManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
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
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.office212.liveglobe.MainActivity
import com.office212.liveglobe.R
import com.office212.liveglobe.data.Alarms
import com.office212.liveglobe.data.CatalogRepo
import com.office212.liveglobe.data.Library
import com.office212.liveglobe.data.Profiles
import com.office212.liveglobe.data.RadioBrowser
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.data.Stats
import com.office212.liveglobe.data.TvRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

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
    private val plan = Reconnect()
    /** it has played since it was chosen: a drop is worth more tries than a station that never started */
    private var played = false
    private var bufferingSince = 0L
    private var liveSince = 0L
    private var pausedAt = 0L
    /**
     * Between a drop and the next try the player itself is idle. Media3 would take the notification down and leave the foreground,
     * and from the background Android 12+ does not let it back, nor does Android 15 give it the sound. While this is true the
     * session shows "buffering" instead (see QueuePlayer), so the service stays in the foreground until the search is over.
     */
    private var waiting = false
    private lateinit var wake: PowerManager.WakeLock
    /** the player holds the processor only while it plays or buffers; the pauses between tries need it too */
    private fun hold(ms: Long) { try { wake.acquire(ms) } catch (_: Exception) {} }
    private val now get() = SystemClock.elapsedRealtime()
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

    /** each profile keeps its settings in its own file */
    private fun openPrefs() {
        val id = Profiles.current(this)
        val p = getSharedPreferences(if (id.isEmpty()) "settings" else "settings-$id", MODE_PRIVATE)
        if (::prefs.isInitialized) { if (p === prefs) return; prefs.unregisterOnSharedPreferenceChangeListener(prefListener) }
        prefs = p; stats = null
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        applyFx()
    }

    override fun onCreate() {
        super.onCreate()
        openPrefs()
        PlayQueue.load(this)
        wake = (getSystemService(POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LiveGlobe:reconnect").apply { setReferenceCounted(false) }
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
            .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(this, http)).setLoadErrorHandlingPolicy(object : androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy() {
                // the player's own loader asks three more times after every error; a refusal is an answer and goes straight to Refusals
                override fun getRetryDelayMsFor(info: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo) = if (refused(info.exception)) C.TIME_UNSET else super.getRetryDelayMsFor(info)
            }))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        player.volume = prefs.getFloat("volume", 1f).coerceIn(0f, 1f)
        player.addListener(listener)
        exo = player
        instance = this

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
        setListener(object : Listener {
            override fun onForegroundServiceStartNotAllowedException() { Log.w(TAG, "Android refused the foreground start; playback may be cut in the background") }
        })
        Sleep.onChange = { main.post(sleepTick) }
        main.post(sleepTick)
        watchNetwork()
    }

    /** ACTION_ALARM: AlarmReceiver, with the app closed. The foreground comes first: Android 15 gives the sound only to a foreground service. */
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_ALARM) {
            goForeground()
            session?.let { addSession(it) }
            val a = Alarms.load(this).firstOrNull { it.id == intent.getLongExtra(Alarms.EXTRA_ID, -1) }
            if (a?.station != null) alarmStart(a, a.station)
            else if (player.mediaItemCount == 0) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) { stopAll(); return START_NOT_STICKY }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun goForeground() {
        try {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            val ch = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
            if (nm.getNotificationChannel(ch) == null) nm.createNotificationChannel(NotificationChannel(ch, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW))
            // The same id as Media3's own notification, which replaces this one a moment later. It must be the player's notification, or one of
            // the same kind: when a plain one takes its place, the system drops its media card and clears the notification, and Media3 takes
            // that for the person swiping it away and stops the sound.
            val n = playerNote() ?: NotificationCompat.Builder(this, ch).setSmallIcon(R.drawable.ic_notification).setContentTitle(PlayQueue.current?.name ?: getString(R.string.app_name))
                .setContentText(getString(R.string.connecting)).setCategory(NotificationCompat.CATEGORY_TRANSPORT).setOngoing(true).setSilent(true)
                .apply { session?.let { setStyle(androidx.media3.session.MediaStyleNotificationHelper.MediaStyle(it)) } }.build()
            ServiceCompat.startForeground(this, DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID, n,
                if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0)
        } catch (e: Exception) { Log.w(TAG, "foreground start refused: $e") } // ForegroundServiceStartNotAllowedException, API 31+
    }
    private fun playerNote() = (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).activeNotifications.firstOrNull { it.id == DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID }?.notification
    /** The player's notification is the only control on the lock screen: while something plays, one that has vanished is put back. */
    private fun keepNote() {
        if (!player.playWhenReady || !androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        if (playerNote() == null) { Log.w(TAG, "the player's notification was gone, putting it back"); session?.let { try { onUpdateNotification(it, true) } catch (e: Exception) { Log.w(TAG, "notification: $e") } } }
    }
    private var noteAt = 0L
    /** Playing starts while the app is out of sight and the service is not in the foreground (play or next after a pause): the foreground first. */
    private fun ensureForeground() {
        val me = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(me)
        if (me.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE) return
        try { androidx.core.content.ContextCompat.startForegroundService(this, Intent(this, PlaybackService::class.java)); goForeground() }
        catch (e: Exception) { Log.w(TAG, "foreground start refused: $e") }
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
                endAlarm(); skips = 0; altTried = null
                begin(item)
                // fx.js tuneSound: a burst of dial static when a radio station is changed by hand in the app
                val kind = item.mediaMetadata.extras?.getString("kind") ?: "radio"
                if (kind != "tv" && c.packageName == packageName && prefs.getBoolean("tune", true)) TuneSound.play(player.volume)
            }
            return Futures.immediateFuture(out)
        }

        /** Play from the lock screen or headphones when the process was gone: the last station comes back. */
        override fun onPlaybackResumption(s: MediaSession, c: MediaSession.ControllerInfo): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val st = PlayQueue.current ?: return Futures.immediateFailedFuture(UnsupportedOperationException("nothing played yet"))
            val item = itemOf(st)
            endAlarm(); begin(item)
            return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(listOf(item), 0, C.TIME_UNSET))
        }
    }

    /** A new item is about to play, whoever asked for it. */
    private fun begin(item: MediaItem) {
        openPrefs()
        val ex = item.requestMetadata.extras
        urls = (listOf(item.localConfiguration?.uri.toString()) + (ex?.getStringArrayList(EXTRA_ALTS) ?: arrayListOf())).distinct()
        urlIndex = 0; plan.reset(); refusals.clear(); played = false
        reconnect = ex?.getBoolean(EXTRA_RECONNECT, true) ?: true
        token = ex?.getInt(EXTRA_TOKEN, 0) ?: 0
        main.removeCallbacks(again); main.removeCallbacks(settle)
        waiting = false; bufferingSince = now; liveSince = 0; pausedAt = 0
        touchedAt = now
        status("connecting")
        fx.armFade()
    }
    private fun itemOf(s: Station): MediaItem {
        val he = isHebrew(this)
        val name = Library(this, Profiles.current(this)).nameOf(s)
        val alts = if (prefs.getBoolean(if (s.isTv) "tvAlt" else "altSource", true)) s.alts else emptyList()
        return stationItem(s, name, countryLabel(s.cc, he), alts, prefs.getBoolean("reconnect", true), newToken())
    }
    /** The service plays by itself: an alarm, next from the lock screen, another source, all with the app closed. */
    private fun start(s: Station) {
        itemOf(s).let { begin(it); player.setMediaItem(it) }
        PlayQueue.move(this, s)
        if (prefs.getBoolean("volPer", false)) getSharedPreferences(Profiles.current(this).let { if (it.isEmpty()) "volFor" else "volFor-$it" }, MODE_PRIVATE).getFloat(s.id, -1f).takeIf { it >= 0 }?.let { player.volume = it }
        if (s.isTv && !visible) main.postDelayed(park, PARK_MS)
        player.prepare(); player.play()
        Log.i(TAG, "service: playing ${s.name}")
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(state: Int) {
            if (state == Player.STATE_READY && player.playWhenReady) live()
            bufferingSince = if (state == Player.STATE_BUFFERING) now else 0L
            // a live stream that "ends" has dropped (the site's 'dropped' event): reconnect, or give up when reconnecting is off
            if (state == Player.STATE_ENDED && player.playWhenReady && urls.isNotEmpty()) {
                Log.w(TAG, "stream ended"); if (reconnect) retry() else giveUp(false)
            }
        }
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) { liveSince = now; live() }
            else steady()
        }
        override fun onPlayWhenReadyChanged(play: Boolean, reason: Int) {
            if (play) {
                pausedAt = 0
                if (bufferingSince > 0) bufferingSince = now
                // a timer that ran out while nothing played must not stop what starts now
                if (Sleep.until in 1..System.currentTimeMillis()) Sleep.done(false)
                kick()
            } else {
                pausedAt = now
                Log.i(TAG, "paused, reason $reason")
                if (waiting) { main.removeCallbacks(again); status("paused") }
            }
        }
        override fun onVideoSizeChanged(v: androidx.media3.common.VideoSize) { if (v.height > 0) Log.i(TAG, "TV picture ${v.width}x${v.height}") }
        override fun onPlayerErrorChanged(error: PlaybackException?) {
            // here and not in onPlayerError: this comes first, before the session hears that the player went idle
            if (error == null) return
            // fell behind the live window (slow reception): not a fault of the channel, just jump back to the live edge
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW && player.playWhenReady) {
                Log.i(TAG, "fell behind the live window, back to the live edge")
                player.seekToDefaultPosition(); player.prepare(); return
            }
            // 401/403/451 from the server: the broadcaster limits this stream to its own region (or to subscribers)
            val refusal = refused(error)
            Log.w(TAG, "stream error ${error.errorCodeName} on ${urls.getOrNull(urlIndex)}: ${error.message}")
            if (refusal) refusals.add(urlIndex)
            // a refusal is an answer, not a hiccup: say so within seconds instead of retrying for a minute
            if (refusal && refusals.final(urls.size)) giveUp(true) else retry(quick = refusal)
        }
    }

    private fun refused(e: Throwable): Boolean = generateSequence(e) { it.cause }.any { it is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException && it.responseCode in setOf(401, 403, 451) }

    /** A station that plays a few seconds and drops is not back: only after steady playing do the tries start from the beginning. */
    private fun steady() { if (liveSince > 0 && now - liveSince >= STEADY_MS) plan.reset(); liveSince = 0 }

    /** Sound is coming out. */
    private fun live() {
        played = true
        refusals.clear(); main.removeCallbacks(again); main.removeCallbacks(settle)
        waiting = false; skips = 0; netChangedAt = 0
        endAlarm(keepRamp = true)
        status("live")
        kick()
        // history and the directory's play count: the app writes them while it is open
        if (host == null && booked != token) { booked = token; PlayQueue.current?.let { s ->
            if (!s.id.startsWith("g:")) Library(this, Profiles.current(this)).played(s)
            if (s.id.startsWith("r:")) scope.launch { RadioBrowser(applicationContext).click(s.id.removePrefix("r:")) }
        } }
    }
    private var booked = 0

    /** Every 2 seconds while something should be playing: a hang, listening statistics, "still listening?". */
    private fun kick() { main.removeCallbacks(watchdog); lastWatch = now; main.postDelayed(watchdog, 2000) }
    private var lastWatch = 0L
    private var heard = 0L
    private var stats: Stats? = null
    private val watchdog = object : Runnable {
        override fun run() {
            if (!player.playWhenReady || player.mediaItemCount == 0) return
            // a stream that hangs in buffering for 20 seconds counts as dropped; right after the phone changed networks, 6
            val limit = if (netChangedAt > 0 && now - netChangedAt < 30_000) 6_000 else 20_000
            if (!waiting && bufferingSince > 0 && now - bufferingSince > limit) {
                Log.w(TAG, "stalled ${limit / 1000} s, reconnecting"); bufferingSince = 0; retry()
            }
            if (player.isPlaying) {
                // the app counts its own listening while it is open, with the achievements' messages
                if (host != null) { heard = 0; stats = null } else heard += now - lastWatch
                if (heard >= 15_000) { heard -= 15_000; bookStats() }
                val h = prefs.getInt("stillListening", 0)
                if (h > 0 && now - touchedAt > h * 3_600_000L) { touchedAt = now; Log.i(TAG, "still listening? paused"); player.pause(); stillAsk = true }
            }
            lastWatch = now
            if (now - noteAt > 10_000) { noteAt = now; keepNote() }
            main.postDelayed(this, 2000)
        }
    }
    private fun bookStats() {
        val s = PlayQueue.current?.takeIf { !it.id.startsWith("g:") } ?: return
        val st = stats ?: Stats(this, Profiles.current(this)).also { x -> stats = x; val n = Library(this, Profiles.current(this)).favorites.size; x.favoritesCount = { n } }
        st.add(s, 15)
    }

    private fun retry(quick: Boolean = false) {
        if (urls.isEmpty()) return
        steady()
        // it dropped while paused: "play" connects again, nothing is searched for meanwhile
        if (!player.playWhenReady) { waiting = true; status("paused"); return }
        val delay = plan.next(urls.size, reconnect, online, quick, played)
        if (delay == Reconnect.GIVE_UP) { giveUp(refusals.mostly(plan.attempt)); return }
        waiting = true
        status("retry", maxOf(1, plan.attempt))
        main.removeCallbacks(again); main.removeCallbacks(settle)
        if (delay == Reconnect.WAIT_NETWORK) {
            // no network: the network's return wakes this up, not a clock; after half an hour without one the search ends
            Log.i(TAG, "no network, waiting for it")
            hold(60_000); main.postDelayed(settle, OFFLINE_MS)
            return
        }
        urlIndex = (urlIndex + 1) % urls.size
        hold(delay + 20_000)
        main.postDelayed(again, delay)
    }
    private val again = Runnable { reconnectNow() }
    private fun reconnectNow() {
        val cur = player.currentMediaItem ?: return
        if (!player.playWhenReady || urls.isEmpty()) return
        // during a phone call the sound would be refused, and that counts as a pause: wait for the call to end
        if (inCall()) { waiting = true; hold(15_000); main.removeCallbacks(again); main.postDelayed(again, 5_000); return }
        main.removeCallbacks(again); main.removeCallbacks(settle)
        waiting = false
        fx.armFade()
        player.setMediaItem(cur.buildUpon().setUri(urls[urlIndex % urls.size]).build())
        player.prepare(); player.play()
        // the state may have been "buffering" already, and then no change is reported
        bufferingSince = now
        kick()
    }
    private fun inCall() = (getSystemService(AUDIO_SERVICE) as AudioManager).mode.let { it == AudioManager.MODE_IN_CALL || it == AudioManager.MODE_IN_COMMUNICATION }

    /** Every address failed. The app, when it is open, looks for another source and moves on; without it the service does. */
    private fun giveUp(blocked: Boolean) {
        waiting = true
        main.removeCallbacks(again); main.removeCallbacks(settle)
        val s = PlayQueue.current?.takeIf { it.id == player.currentMediaItem?.mediaId }
        when {
            alarm != null -> {
                player.stop(); ring()
                status(if (blocked) "blocked" else "dead")
                // the bell rings and the station gets another chance twice a minute
                if (!blocked) { plan.reset(); hold(40_000); main.postDelayed(again, 30_000) }
            }
            host != null || s == null -> {
                player.stop(); status(if (blocked) "blocked" else "dead")
                hold(20_000); main.postDelayed(settle, LINGER_MS)
            }
            else -> { player.stop(); status("retry", maxOf(1, plan.attempt)); hold(30_000); moveOn(s, blocked) }
        }
    }
    /** The search is over: the player is shown as it is, stopped, and the service leaves the foreground. */
    private val settle: Runnable = Runnable {
        if (!waiting) return@Runnable
        player.stop(); waiting = false
        if (extras.getString(EXTRA_STATUS) !in setOf("dead", "blocked")) status("dead")
        shown.toList().forEach { it.l.onPlaybackStateChanged(player.playbackState) }
    }

    private val scope = MainScope()
    private var altTried: String? = null
    private var skips = 0
    /** With the app closed: the same station from another source (as Radio.lookForAlternates), else the next one in the list, at most four in a row. */
    private fun moveOn(s: Station, blocked: Boolean) {
        val mine = token
        scope.launch {
            val ok = altTried != s.id && if (s.isTv) prefs.getBoolean("tvAlt", true) && s.ch.isNotEmpty() else prefs.getBoolean("altSource", true) && s.id.startsWith("r:")
            val fresh = if (!ok) emptyList() else {
                altTried = s.id
                val app = applicationContext
                val hidden = Library(app, Profiles.current(app)).hidden.map { it.id }.toSet()
                withTimeoutOrNull(20_000) { findAlternates(s, withContext(Dispatchers.IO) { CatalogRepo.loadLocal(app) }, RadioBrowser(app), TvRepo(app), null) { it.id !in PlayQueue.dead && it.id !in hidden } } ?: emptyList()
            }
            if (token != mine || !waiting) return@launch // something else was started meanwhile
            if (!player.playWhenReady) { status(if (blocked) "blocked" else "dead"); return@launch } // paused meanwhile
            if (fresh.isNotEmpty()) { Log.i(TAG, "service: another source of ${s.name}"); start(s.copy(url = fresh[0], alts = fresh.drop(1).take(6))); return@launch }
            PlayQueue.dead += s.id
            val next = if (prefs.getBoolean(if (s.isTv) "tvSkipDead" else "skipDead", !s.isTv) && skips < 4) PlayQueue.neighbour(1) else null
            if (next == null || next.id == s.id) { status(if (blocked) "blocked" else "dead"); settle.run(); return@launch }
            skips++
            Log.i(TAG, "service: ${s.name} won't start, moving to ${next.name}")
            start(next)
        }
    }

    // ---------- the network: Wi-Fi to mobile and back, or none for a while ----------
    private var online = true
    private var net: Network? = null
    private var netChangedAt = 0L
    private var netCallback: ConnectivityManager.NetworkCallback? = null
    private fun watchNetwork() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        net = cm.activeNetwork; online = net != null
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(n: Network) = netUp(n)
            override fun onLost(n: Network) { online = cm.activeNetwork != null; if (!online) Log.i(TAG, "network lost") }
        }
        try { cm.registerDefaultNetworkCallback(cb, main); netCallback = cb } catch (e: Exception) { online = true }
    }
    private fun netUp(n: Network) {
        val back = !online || n != net
        online = true; net = n
        if (!back) return
        Log.i(TAG, "network changed")
        netChangedAt = now
        // a stream that hangs on the old network gets 6 seconds from here, not from when it began to hang
        if (bufferingSince > 0) bufferingSince = now
        if (waiting && reconnect && player.playWhenReady && extras.getString(EXTRA_STATUS) == "retry" && player.currentMediaItem != null) {
            plan.reset(); hold(20_000); main.removeCallbacks(again); main.postDelayed(again, 600)
        }
    }

    // ---------- the sleep timer ----------
    private val fade = SleepFade()
    private val sleepTick: Runnable = object : Runnable {
        override fun run() {
            main.removeCallbacks(this)
            val until = Sleep.until
            if (until == 0L) { fade.restore()?.let { player.volume = it }; return }
            val left = until - System.currentTimeMillis()
            if (left <= 0) {
                val was = player.playWhenReady && player.mediaItemCount > 0
                if (was) { player.pause(); Log.i(TAG, "sleep timer: stopped") }
                fade.restore()?.let { player.volume = it }
                Sleep.done(was)
                return
            }
            fade.tick(left, player.isPlaying, prefs.getBoolean("fadeSleep", true), player.volume)?.let { player.volume = it }
            main.postDelayed(this, if (left > Sleep.FADE_MS + 500) minOf(left - Sleep.FADE_MS, 60_000L) else 250L)
        }
    }

    // ---------- the alarm clock ----------
    private class Ringing(val a: Alarms.Alarm, val since: Long, var rang: Boolean = false)
    private var alarm: Ringing? = null
    /** the alarm whose notification is up: "stop" takes it away too */
    private var noted: Alarms.Alarm? = null
    private var bell: MediaPlayer? = null
    private var rampTo = -1f
    private var rampLast = 0f
    private var rampFrom = 0L

    private fun alarmStart(a: Alarms.Alarm, s: Station) {
        Sleep.set(0) // yesterday evening's timer has no say in the morning
        endAlarm()
        noted = a
        if (a.daily) audible()
        if (player.isPlaying && PlayQueue.current?.id == s.id) { session?.let { onUpdateNotification(it, true) }; return } // it is on already
        skips = 0; altTried = null
        val favs = Library(this, Profiles.current(this)).orderedFavorites()
        PlayQueue.set(this, favs, s)
        hold(60_000)
        start(s)
        if (!a.daily) return // a programme reminder plays its station; it does not wake anyone
        alarm = Ringing(a, now)
        rampTo = prefs.getFloat("volume", 1f).coerceIn(0.5f, 1f); rampLast = 0.06f; rampFrom = 0; player.volume = rampLast
        main.removeCallbacks(ramp); main.post(ramp)
        main.removeCallbacks(alarmCheck); main.postDelayed(alarmCheck, ALARM_WAIT_MS)
    }
    /** a phone with the media volume down would "ring" in silence */
    private fun audible() = try {
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        val want = Math.ceil(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) * 0.4).toInt()
        if (am.getStreamVolume(AudioManager.STREAM_MUSIC) < want) am.setStreamVolume(AudioManager.STREAM_MUSIC, want, 0) else Unit
    } catch (e: Exception) { Log.w(TAG, "alarm: volume not changed: $e"); Unit }
    /** the station grows from a whisper to the usual volume over half a minute; touching the volume ends it */
    private val ramp: Runnable = object : Runnable {
        override fun run() {
            if (rampTo < 0) return
            if (kotlin.math.abs(player.volume - rampLast) > 0.01f) { rampTo = -1f; return }
            if (player.isPlaying) {
                if (rampFrom == 0L) rampFrom = now
                val x = ((now - rampFrom) / 30_000f).coerceIn(0f, 1f)
                rampLast = 0.06f + (rampTo - 0.06f) * x * x; player.volume = rampLast
                if (x >= 1f) { rampTo = -1f; return }
            }
            main.postDelayed(this, 500)
        }
    }
    /** Not playing after 40 seconds (a dead station, no network): the phone's own alarm sound, until someone answers, five minutes at most. */
    private val alarmCheck: Runnable = object : Runnable {
        override fun run() {
            val r = alarm ?: return
            if (now - r.since > 10 * 60_000) { endAlarm(); settle.run(); return }
            hold(60_000)
            if (inCall()) { main.postDelayed(this, 15_000); return }
            if (!player.playWhenReady) { player.playWhenReady = true; if (player.playbackState == Player.STATE_IDLE) reconnectNow() } // the call that held the sound is over
            if (!r.rang) { ring(); main.postDelayed(this, RING_MS) }
            else { endAlarm(); if (!waiting) waiting = true; settle.run() }
        }
    }
    private fun ring() {
        val r = alarm ?: return
        if (r.rang || inCall()) return
        r.rang = true
        Log.i(TAG, "alarm: the station is not playing, ringing instead")
        main.removeCallbacks(alarmCheck); main.postDelayed(alarmCheck, RING_MS)
        hold(RING_MS)
        val attrs = android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
        for (type in listOf(RingtoneManager.TYPE_ALARM, RingtoneManager.TYPE_RINGTONE, RingtoneManager.TYPE_NOTIFICATION)) {
            val uri = RingtoneManager.getActualDefaultRingtoneUri(this, type) ?: RingtoneManager.getDefaultUri(type) ?: continue
            val m = MediaPlayer()
            try { m.setAudioAttributes(attrs); m.setDataSource(this, uri); m.isLooping = true; m.prepare(); m.start(); bell = m; break } catch (e: Exception) { m.release(); Log.w(TAG, "alarm sound: $e") }
        }
        // no usable alarm sound on the phone: the notification rings by itself
        AlarmReceiver.notify(this, r.a, isHebrew(this), if (bell != null) AlarmReceiver.Kind.RINGING else AlarmReceiver.Kind.RING_SELF)
    }
    private fun endAlarm(keepRamp: Boolean = false) {
        main.removeCallbacks(alarmCheck)
        if (!keepRamp && rampTo >= 0) { player.volume = rampTo; rampTo = -1f }
        bell?.let { b -> try { b.stop() } catch (_: Exception) {}; b.release() }
        alarm?.takeIf { it.rang }?.let { AlarmReceiver.clear(this, it.a) }
        bell = null; alarm = null
    }

    // ---------- TV with the app out of sight ----------
    /** The sound goes on as on the site; after half a minute the picture, which nobody sees, stops being downloaded and decoded. */
    private val park = Runnable {
        val p = player.trackSelectionParameters
        if (!visible && C.TRACK_TYPE_VIDEO !in p.disabledTrackTypes && PlayQueue.current?.isTv == true) {
            videoParked = true; Log.i(TAG, "TV: sound only while out of sight")
            player.trackSelectionParameters = p.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build()
        }
    }
    private fun onVisible(on: Boolean) {
        main.removeCallbacks(park)
        if (!on) { main.postDelayed(park, PARK_MS); return }
        if (videoParked) { videoParked = false; player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false).build() }
    }

    private var extras = Bundle()
    private fun status(s: String, n: Int = 0) {
        extras = Bundle().apply { putString(EXTRA_STATUS, s); putInt(EXTRA_ATTEMPT, n); putInt(EXTRA_TOKEN, token) }
        session?.setSessionExtras(extras)
    }

    /**
     * Next and previous from the lock screen, the notification, headphones and the car walk the app's queue
     * (the site's mediaSession nexttrack / previoustrack → step). While the app is open it is asked, by a custom command that
     * Radio.kt answers by playing the neighbour, so its screens and lists follow. With the app closed the service steps by itself.
     */
    private fun step(dir: Int) {
        val s = session ?: return
        touchedAt = now
        endAlarm()
        ensureForeground()
        if (host == null) {
            val next = PlayQueue.neighbour(dir) ?: return
            skips = 0; altTried = null
            start(next)
            return
        }
        s.broadcastCustomCommand(SessionCommand(CMD_STEP, Bundle.EMPTY), Bundle().apply { putInt(EXTRA_DIR, dir) })
    }

    /** Play, from anywhere: the app, the notification, headphones, the car. */
    private fun resume() {
        touchedAt = now; stillAsk = false
        ensureForeground()
        val long = pausedAt > 0 && now - pausedAt > STALE_MS && player.currentMediaItem?.mediaMetadata?.extras?.getString("kind") != "tv"
        if (!waiting && !long) { player.play(); return }
        // a station that was being searched for when it was paused, or a pause so long that the server has hung up: a fresh connection
        plan.reset(); refusals.clear(); status("connecting")
        waiting = true
        player.playWhenReady = true
        if (online || !reconnect) reconnectNow() else retry()
    }

    private val shown = ArrayList<QueuePlayer.Cmds>()

    /**
     * The session's view of the player: next and previous are always offered, and go to the queue; and while a dropped stream is
     * being searched for the player is "buffering", not idle with an error.
     */
    private inner class QueuePlayer(p: Player) : androidx.media3.common.ForwardingPlayer(p) {
        private val extra = Player.Commands.Builder().addAll(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM).build()
        private fun widen(c: Player.Commands) = if (urls.isEmpty() && player.mediaItemCount == 0) c else c.buildUpon().addAll(extra).build()
        override fun getAvailableCommands(): Player.Commands = widen(super.getAvailableCommands())
        override fun isCommandAvailable(command: Int) = getAvailableCommands().contains(command)
        override fun hasNextMediaItem() = player.mediaItemCount > 0
        override fun hasPreviousMediaItem() = player.mediaItemCount > 0
        override fun getPlaybackState() = if (waiting) Player.STATE_BUFFERING else super.getPlaybackState()
        override fun getPlayerError() = if (waiting) null else super.getPlayerError()
        override fun play() = resume()
        override fun setPlayWhenReady(playWhenReady: Boolean) { if (playWhenReady) resume() else pause() }
        override fun pause() { endAlarm(); super.pause() }
        /** the "stop" key of headphones, or the notification swiped away: silent until "play", and nothing goes on searching */
        override fun stop() {
            endAlarm()
            player.pause()
            main.removeCallbacks(again); main.removeCallbacks(settle)
            waiting = false
            super.stop()
            status("paused")
            shown.toList().forEach { it.l.onPlaybackStateChanged(player.playbackState) }
        }
        override fun prepare() {
            // play after "this station is not broadcasting": a full new round
            if (player.playbackState == Player.STATE_IDLE && extras.getString(EXTRA_STATUS) in setOf("dead", "blocked")) { plan.reset(); refusals.clear(); status("connecting") }
            super.prepare()
        }
        override fun seekToNext() = step(1)
        override fun seekToNextMediaItem() = step(1)
        override fun seekToPrevious() = step(-1)
        override fun seekToPreviousMediaItem() = step(-1)
        // listeners hear the same widened commands, so the notification keeps its previous / next buttons
        override fun addListener(listener: Player.Listener) { val c = Cmds(listener); shown += c; super.addListener(c) }
        override fun removeListener(listener: Player.Listener) { val c = Cmds(listener); shown -= c; super.removeListener(c) }
        /** every callback passed on as it is (Kotlin's `by` skips Java default methods), the commands widened */
        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        inner class Cmds(val l: Player.Listener) : Player.Listener {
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
            override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) = l.onPlayerStateChanged(playWhenReady, if (waiting) Player.STATE_BUFFERING else playbackState)
            override fun onPlaybackStateChanged(playbackState: Int) = l.onPlaybackStateChanged(if (waiting) Player.STATE_BUFFERING else playbackState)
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) = l.onPlayWhenReadyChanged(playWhenReady, reason)
            override fun onPlaybackSuppressionReasonChanged(reason: Int) = l.onPlaybackSuppressionReasonChanged(reason)
            override fun onIsPlayingChanged(isPlaying: Boolean) = l.onIsPlayingChanged(isPlaying)
            override fun onRepeatModeChanged(repeatMode: Int) = l.onRepeatModeChanged(repeatMode)
            override fun onShuffleModeEnabledChanged(enabled: Boolean) = l.onShuffleModeEnabledChanged(enabled)
            override fun onPlayerError(error: PlaybackException) { if (!waiting) l.onPlayerError(error) }
            override fun onPlayerErrorChanged(error: PlaybackException?) { if (!waiting) l.onPlayerErrorChanged(error) }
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
        endAlarm(); waiting = false
        noted?.let { AlarmReceiver.clear(this, it) }; noted = null
        main.removeCallbacksAndMessages(null)
        player.stop(); player.clearMediaItems(); urls = emptyList(); status("stopped")
        shown.toList().forEach { it.l.onPlaybackStateChanged(player.playbackState) }
        main.post(sleepTick)
        // "stop" in the notification means silence: the background noise goes too
        if (NoiseEngine.current.isNotEmpty()) { NoiseEngine.stop(); prefs.edit().putString("noise", "").apply() }
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // swiping the app away keeps the radio if it is playing, like any music app
        if (!player.playWhenReady || player.mediaItemCount == 0) stopSelf()
        // TV goes with its screen, unless it was put on "listen only"
        else if (PlayQueue.current?.isTv == true && (videoParked || C.TRACK_TYPE_VIDEO !in player.trackSelectionParameters.disabledTrackTypes)) stopAll()
    }

    override fun onDestroy() {
        if (exo === player) exo = null
        if (instance === this) { instance = null; Sleep.onChange = null; videoParked = false }
        endAlarm()
        scope.cancel()
        netCallback?.let { try { (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(it) } catch (_: Exception) {} }
        if (wake.isHeld) wake.release()
        main.removeCallbacksAndMessages(null)
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    companion object {
        const val TAG = "LiveGlobe"
        const val CMD_STOP = "lg.stop"
        const val ACTION_ALARM = "com.office212.liveglobe.PLAY_ALARM"
        const val ACTION_STOP = "com.office212.liveglobe.STOP"
        /** playing this long counts as "back": the tries start from the beginning at the next drop */
        private const val STEADY_MS = 10_000L
        /** a dead station stays in the foreground this long, for the app to find another source with the screen off */
        private const val LINGER_MS = 20_000L
        private const val OFFLINE_MS = 30 * 60_000L
        private const val STALE_MS = 60_000L
        private const val PARK_MS = 30_000L
        private const val ALARM_WAIT_MS = 40_000L
        private const val RING_MS = 5 * 60_000L

        // the app and the service share one process and the main thread
        private var instance: PlaybackService? = null
        /** the app's Radio while its activity exists; null: the service is on its own */
        private var host: Any? = null
        fun attach(h: Any) { host = h; instance?.let { it.stats = null; it.openPrefs() } }
        /** a destroyed activity must not disconnect the one that replaced it */
        fun detach(h: Any) { if (host === h) host = null }
        private var tokens = 0
        /** each play gets a number that no other play in this process has */
        fun newToken() = ++tokens
        /** something is loaded in the player already (it kept playing while the app was closed) */
        val busy get() = instance?.let { it.player.mediaItemCount > 0 } == true
        val playing get() = busy && instance?.player?.playWhenReady == true
        private var touchedAt = SystemClock.elapsedRealtime()
        /** a finger on the app: restarts the "still listening?" clock and answers a ringing alarm */
        fun touched() { touchedAt = SystemClock.elapsedRealtime(); instance?.let { if (it.alarm?.rang == true) { it.endAlarm(); it.waiting = true; it.settle.run() } } }
        /** the service paused after hours without a touch; the app asks "עדיין מאזינים?" when it is on screen */
        var stillAsk by androidx.compose.runtime.mutableStateOf(false)
        private var visible = false
        /** the TV picture is off only because the app is out of sight, not because "listen only" was chosen */
        var videoParked = false; private set
        fun onScreen(on: Boolean) { visible = on; instance?.onVisible(on) }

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
