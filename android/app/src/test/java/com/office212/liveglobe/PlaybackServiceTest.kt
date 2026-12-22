package com.office212.liveglobe

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import com.office212.liveglobe.data.Alarms
import com.office212.liveglobe.data.Library
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.playback.AlarmReceiver
import com.office212.liveglobe.playback.PlayQueue
import com.office212.liveglobe.playback.PlaybackService
import com.office212.liveglobe.playback.Sleep
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Duration

/** The real service with the real player and no activity at all, against a small station on this machine: what happens at night. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class PlaybackServiceTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private lateinit var http: java.net.ServerSocket
    private lateinit var ctl: ServiceController<PlaybackService>
    private lateinit var service: PlaybackService
    private val asked = java.util.Collections.synchronizedList(ArrayList<String>())

    private fun wav(seconds: Int): ByteArray {
        val rate = 8000; val n = rate * seconds * 2
        val b = ByteBuffer.allocate(44 + n).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + n).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(n)
        return b.array()
    }

    @Before fun up() {
        val sound = wav(600)
        http = java.net.ServerSocket(0, 50, java.net.InetAddress.getByName("127.0.0.1"))
        val server = http
        Thread { while (true) { val c = try { server.accept() } catch (_: Exception) { break }; Thread { try { c.use {
            val r = c.getInputStream().bufferedReader(); val path = r.readLine().split(' ')[1]
            while (!r.readLine().isNullOrEmpty()) { }
            asked += path
            val code = when { path.startsWith("/dead") -> 404; path.startsWith("/refused") -> 403; else -> 200 }
            c.getOutputStream().write("HTTP/1.1 $code x\r\nContent-Type: audio/wav\r\nContent-Length: ${if (code == 200) sound.size else 0}\r\nConnection: close\r\n\r\n".toByteArray())
            if (code == 200) c.getOutputStream().write(sound)
        } } catch (_: Exception) {} }.apply { isDaemon = true }.start() } }.apply { isDaemon = true }.start()
        // no other source and no 20 s search on the network in these tests
        ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("altSource", false).commit()
        PlayQueue.dead.clear()
        ctl = Robolectric.buildService(PlaybackService::class.java).create(); service = ctl.get()
    }
    @After fun down() { Sleep.set(0); ctl.destroy(); http.close(); shadowOf(Looper.getMainLooper()).idle() }

    private fun st(name: String, path: String = "/ok-$name") = Station("c:$name", name, "http://127.0.0.1:${http.localPort}$path", emptyList(), "", "IL", listOf("news"), "", 0, null, null, 0, 0, null, 0)
    private val player: Player get() = service.onGetSession(androidx.media3.session.MediaSession.ControllerInfo.createTestOnlyControllerInfo(
        "x", 0, 0, 0, 0, false, android.os.Bundle.EMPTY))!!.player
    private val now get() = player.currentMediaItem?.mediaId
    /**
     * lets [ms] of the phone's time pass, or less when [ok] comes true. The clock here is a pretended one and runs 25 times as fast, but the
     * little server and the player's own threads are real: on a busy machine what is waited for also gets 20 real seconds.
     */
    private fun pass(ms: Long, ok: (() -> Boolean)? = null): Boolean {
        var t = 0L; val began = System.nanoTime()
        while (t < ms || ok != null && System.nanoTime() - began < 20_000_000_000L) {
            if (ok?.invoke() == true) return true
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); Thread.sleep(4); t += 100
        }
        return ok?.invoke() ?: false
    }
    /** still meant to play, and playing: the test's clock may run ahead of the little server, so a moment of loading is allowed */
    private fun goesOn() { assertTrue("stopped: state ${player.playbackState}, $now, ${player.playerError}", player.playWhenReady); assertTrue("does not play: state ${player.playbackState}, $now", pass(20_000) { player.isPlaying }) }
    /** play from the lock screen after the process was gone would do the same: the queue is there, the app is not */
    private fun play(list: List<Station>, s: Station = list[0]) {
        PlayQueue.set(ctx, listOf(st("before")) + list, st("before")); player.seekToNext()
        if (s != list[0]) error("starts with the first")
    }

    @Test fun nextAndPreviousWorkWithoutTheApp() {
        val l = listOf(st("a"), st("b"), st("c"))
        play(l); assertTrue(pass(20_000) { player.isPlaying }); assertEquals("c:a", now)
        player.seekToNext(); assertTrue(pass(20_000) { player.isPlaying && now == "c:b" })
        player.seekToPrevious(); assertTrue(pass(20_000) { player.isPlaying && now == "c:a" })
        assertEquals("written to the history the app will read", "c:a", Library(ctx).recent.first().id)
        assertTrue(Library(ctx).recent.any { it.id == "c:b" })
    }

    @Test fun aDeadStationIsPassedOverWithoutTheApp() {
        play(listOf(st("x", "/dead"), st("b"), st("c")))
        assertTrue("the notification and the foreground stay during the search", pass(3_000) { player.playbackState == Player.STATE_BUFFERING && player.playWhenReady && player.playerError == null && asked.count { it == "/dead" } >= 2 })
        assertTrue(pass(60_000) { player.isPlaying }); assertEquals("c:b", now)
        player.seekToPrevious(); assertTrue("and stays passed over", pass(20_000) { player.isPlaying && now == "c:before" })
    }

    @Test fun allDeadStopsAfterFour() {
        play(List(8) { st("d$it", "/dead$it") })
        assertTrue(pass(180_000) { player.playbackState == Player.STATE_IDLE })
        assertEquals("c:d4", now)
        val n = asked.size; pass(60_000); assertEquals("quiet afterwards", n, asked.size)
    }

    @Test fun aRefusalIsNotRetried() {
        ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putBoolean("skipDead", false).commit()
        play(listOf(st("r", "/refused")))
        assertTrue(pass(30_000) { player.playbackState == Player.STATE_IDLE })
        assertEquals(2, asked.count { it == "/refused" })
    }

    @Test fun pauseDuringTheSearchStaysPaused() {
        play(listOf(st("x", "/dead"), st("b")))
        assertTrue(pass(5_000) { asked.contains("/dead") && player.playbackState == Player.STATE_BUFFERING }); pass(300)
        player.pause(); pass(20_000); val n = asked.size
        pass(60_000); assertFalse(player.playWhenReady); assertEquals("nothing is asked for while paused", n, asked.size)
        player.play(); assertTrue("play goes on searching", pass(60_000) { player.isPlaying })
    }

    @Test fun sleepTimerFadesStopsAndRestoresTheVolumeWithoutTheApp() {
        play(listOf(st("a"), st("b"))); assertTrue(pass(20_000) { player.isPlaying })
        val before = Sleep.fired; player.volume = .8f
        Sleep.set(System.currentTimeMillis() + 14_000)
        // the test's own clock stands still while the looper's moves, so the wall clock is what the timer reads
        val stop = System.currentTimeMillis() + 20_000; var low = 1f
        while (System.currentTimeMillis() < stop && player.playWhenReady) { low = minOf(low, player.volume); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100)); Thread.sleep(100) }
        assertFalse(player.playWhenReady); assertTrue("faded to $low", low < .1f)
        assertEquals(.8f, player.volume, .01f); assertEquals(0L, Sleep.until); assertEquals(before + 1, Sleep.fired)
    }

    @Test fun nothingIsLeftBehindByStop() {
        play(listOf(st("x", "/dead"), st("b"))); assertTrue(pass(5_000) { asked.contains("/dead") })
        service.onStartCommand(Intent().setAction(PlaybackService.ACTION_STOP), 0, 1)
        val n = asked.size; pass(60_000); assertEquals(0, player.mediaItemCount); assertEquals(Player.STATE_IDLE, player.playbackState); assertTrue(asked.size <= n + 1)
    }

    /** the phone in a tunnel: no tries are spent, nothing is given up, and the radio is back by itself */
    @Test fun noNetworkIsWaitedOut() {
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java); val net = cm.activeNetwork!!
        val cb = shadowOf(cm).networkCallbacks.last()
        shadowOf(cm).setDefaultNetworkActive(false); shadowOf(cm).setActiveNetworkInfo(null); cb.onLost(net)
        play(listOf(st("x", "/dead"), st("b"))); pass(600_000)
        assertEquals("still on the same station, in the foreground", "c:x", now); assertEquals(Player.STATE_BUFFERING, player.playbackState)
        val n = asked.size; pass(60_000); assertEquals(n, asked.size)
        cb.onAvailable(net); assertTrue("asks again at once", pass(3_000) { asked.size > n })
        assertTrue(pass(60_000) { player.isPlaying })
    }

    @Test fun stillListeningPausesWithoutTheApp() {
        ctx.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putInt("stillListening", 2).commit()
        play(listOf(st("a"), st("b"))); assertTrue(pass(20_000) { player.isPlaying }); pass(10_000); goesOn()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofHours(2)); pass(3_000)
        assertFalse(player.playWhenReady); assertTrue(PlaybackService.stillAsk)
        val listened = com.office212.liveglobe.data.Stats(ctx).items["c:a"] ?: 0
        assertTrue("listening is counted without the app: $listened s", listened >= 15)
    }

    private fun app(before: (com.office212.liveglobe.playback.Radio) -> Unit = {}, during: (com.office212.liveglobe.playback.Radio) -> Unit = {}): Pair<AppState, com.office212.liveglobe.playback.Radio> {
        val cn = android.content.ComponentName(ctx, PlaybackService::class.java)
        val i = Intent(androidx.media3.session.MediaSessionService.SERVICE_INTERFACE)
        shadowOf(ctx).setComponentNameAndServiceForBindService(cn, service.onBind(i))
        val state = AppState(ctx, kotlinx.coroutines.MainScope(), com.office212.liveglobe.globe.Geo.load(ctx.assets))
        val radio = com.office212.liveglobe.playback.Radio(ctx)
        before(radio); radio.connect(); radio.attach(state) { radio.play(it, "") }
        assertTrue("connected", pass(10_000) { during(radio); radio.controller != null })
        return state to radio
    }

    /** the player connects only after the globe's first frame: what is chosen or waiting before that is not lost */
    @Test fun aChoiceBeforeTheConnectionIsKept() {
        val status = com.office212.liveglobe.playback.Radio.Status.PAUSED
        val (_, r) = app(before = { r -> r.preview(st("last"), status); r.stage(st("last"), "") })
        pass(1000); assertEquals("the last station still waits in the bar", "c:last", r.station?.id); assertEquals(status, r.status)
        r.toggle(); assertTrue(pass(20_000) { r.station?.id == "c:last" && r.status == com.office212.liveglobe.playback.Radio.Status.LIVE })
        r.stop(); pass(500); r.release(); pass(500)
        // tapped before the connection: the station never disappears from the screen on the way to playing
        var lost = false
        val (_, r2) = app(before = { r -> r.play(st("early"), "") }) { r -> if (r.station == null) lost = true }
        assertTrue(pass(20_000) { if (r2.station == null) lost = true; r2.status == com.office212.liveglobe.playback.Radio.Status.LIVE })
        assertEquals("c:early", r2.station?.id); assertFalse("the station vanished while connecting", lost)
        r2.release()
    }

    /** the app is closed at night, the service steps, the app comes back and shows what plays; then the app leads again */
    @Test fun theAppFollowsWhenItComesBack() {
        val l = listOf(st("a"), st("b"), st("c"))
        val (s1, r1) = app()
        s1.queue = l; r1.play(l[0], ""); assertTrue(pass(20_000) { r1.status == com.office212.liveglobe.playback.Radio.Status.LIVE })
        player.seekToNext(); assertTrue("with the app open it leads", pass(20_000) { r1.station?.id == "c:b" && r1.status == com.office212.liveglobe.playback.Radio.Status.LIVE })
        r1.release(); pass(500)
        player.seekToNext(); assertTrue("without it the same queue goes on", pass(20_000) { player.isPlaying && now == "c:c" })
        val (s2, r2) = app()
        assertTrue(pass(5_000) { r2.station?.id == "c:c" && r2.status == com.office212.liveglobe.playback.Radio.Status.LIVE })
        assertEquals("the whole station, not only its title", l[2], r2.station); assertEquals("c:b", r2.previous?.id); assertEquals(l, s2.queue)
        assertEquals("one line each in the history", listOf("c:c", "c:b", "c:a"), s2.library.recent.map { it.id })
        player.seekToNext(); assertTrue(pass(20_000) { r2.station?.id == "c:a" && r2.status == com.office212.liveglobe.playback.Radio.Status.LIVE })
        // a dead station with the app open: the message shows, and the service lets go of the foreground a little later
        r2.play(st("x", "/dead"), ""); assertTrue(pass(60_000) { r2.status == com.office212.liveglobe.playback.Radio.Status.DEAD })
        assertEquals(Player.STATE_BUFFERING, player.playbackState); assertTrue(pass(30_000) { player.playbackState == Player.STATE_IDLE })
        assertEquals(com.office212.liveglobe.playback.Radio.Status.DEAD, r2.status)
        r2.release()
    }

    /**
     * On the emulator a plain "connecting" notification in the player's place made the system clear it, and the sound stopped.
     * Every notification the service shows under the player's id carries the media session, and one that vanished comes back.
     */
    @Test fun thePlayersNotificationIsAlwaysTheMediaOne() {
        val (s1, r1) = app()
        val l = listOf(st("a"), st("b")); s1.queue = l; r1.play(l[0], "x")
        val nm = ctx.getSystemService(NotificationManager::class.java)
        fun note() = shadowOf(nm).getNotification(1001)
        fun media(n: android.app.Notification?) = n?.extras?.containsKey("android.mediaSession") == true
        assertTrue(pass(20_000) { player.isPlaying && note() != null }); assertTrue(media(note()))
        assertEquals(4, note().actions.size)
        r1.release(); player.pause(); pass(2_000)
        service.onStartCommand(Intent().setAction(PlaybackService.ACTION_ALARM).putExtra(Alarms.EXTRA_ID, -5L), 0, 9)
        assertTrue("in the player's place while it is up", media(shadowOf(service).lastForegroundNotification))
        nm.cancelAll()
        service.onStartCommand(Intent().setAction(PlaybackService.ACTION_ALARM).putExtra(Alarms.EXTRA_ID, -5L), 0, 9)
        assertTrue("and when it is the first", media(shadowOf(service).lastForegroundNotification))
        player.play(); assertTrue(pass(60_000) { player.isPlaying }); nm.cancel(1001)
        assertTrue("back after it vanished", pass(15_000) { media(note()) })
    }
    @Test fun theStopKeyEndsTheSearch() {
        play(listOf(st("x", "/dead"), st("b"))); assertTrue(pass(5_000) { asked.count { it == "/dead" } >= 2 })
        player.stop(); pass(3_000); val n = asked.size
        pass(60_000); assertEquals(n, asked.size); assertEquals(Player.STATE_IDLE, player.playbackState); assertFalse(player.playWhenReady)
        player.prepare(); player.play(); assertTrue(pass(60_000) { player.isPlaying })
    }

    @Test fun anExpiredTimerDoesNotStopALaterStation() {
        Sleep.set(System.currentTimeMillis() - 5_000); pass(200)
        play(listOf(st("a"), st("b"))); assertTrue(pass(20_000) { player.isPlaying }); pass(2_000)
        goesOn(); assertEquals("c:a", now)
    }

    private fun ring(s: Station): Alarms.Alarm {
        val a = Alarms(ctx).add("07:00", s, "", true)
        AlarmReceiver().onReceive(ctx, Intent(Alarms.ACTION_FIRE).putExtra(Alarms.EXTRA_ID, a.id))
        val i = shadowOf(ctx).nextStartedService ?: error("the receiver did not start the service")
        assertEquals(PlaybackService.ACTION_ALARM, i.action)
        service.onStartCommand(i, 0, 1)
        return a
    }
    private fun text(): String = shadowOf(ctx.getSystemService(NotificationManager::class.java)).allNotifications.joinToString("|") { it.extras.getCharSequence("android.text").toString() }

    @Test fun anAlarmPlaysTheStationInTheForegroundAndGrowsLouder() {
        ctx.getSystemService(AudioManager::class.java).setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        ring(st("wake"))
        assertNotNull("in the foreground before the sound is asked for", shadowOf(service).lastForegroundNotification)
        assertTrue(pass(20_000) { player.isPlaying }); val first = player.volume
        assertTrue("starts low: $first", first < .2f)
        assertTrue(pass(60_000) { player.volume > .95f })
        assertTrue("the media volume was at zero", ctx.getSystemService(AudioManager::class.java).getStreamVolume(AudioManager.STREAM_MUSIC) > 0)
        assertTrue(text(), "מנגנים את wake" in text())
        assertNotNull("set again for tomorrow", shadowOf(ctx.getSystemService(AlarmManager::class.java)).nextScheduledAlarm)
    }

    @Test fun anAlarmWhoseStationIsDeadRingsInstead() {
        ring(st("mute", "/dead"))
        assertTrue(pass(60_000) { "mute לא עולה, אז מצלצלים במקומה" in text() })
        assertEquals("the foreground stays while it rings", Player.STATE_BUFFERING, player.playbackState)
        PlaybackService.touched()
        assertEquals("a touch answers it", Player.STATE_IDLE, player.playbackState)
        assertFalse("mute לא עולה" in text())
    }

    @Test fun reminderWithoutAStationOnlyShowsItsNoteAndIsSpent() {
        val a = Alarms(ctx).add("20:00", null, "החדשות", false)
        AlarmReceiver().onReceive(ctx, Intent(Alarms.ACTION_FIRE).putExtra(Alarms.EXTRA_ID, a.id))
        assertNull(shadowOf(ctx).nextStartedService); assertTrue("החדשות" in text())
        assertFalse(Alarms.load(ctx).first { it.id == a.id }.on)
    }

    @Test fun theQueueIsKeptOnDisk() {
        val l = List(300) { st("s$it") }; PlayQueue.set(ctx, l, l[150])
        val p = ctx.getSharedPreferences("queue", Context.MODE_PRIVATE)
        for (i in 0..200) if ("s150" !in (p.getString("now", "") ?: "")) Thread.sleep(20)
        val saved = org.json.JSONArray(p.getString("list", "[]"))
        assertEquals(101, saved.length()); assertEquals("c:s100", saved.getJSONObject(0).getString("id"))
        assertEquals("c:s150", org.json.JSONObject(p.getString("now", "{}")!!).getString("id"))
    }
}
