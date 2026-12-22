package com.office212.liveglobe

import com.office212.liveglobe.data.Alarms
import com.office212.liveglobe.playback.PlayQueue
import com.office212.liveglobe.playback.Reconnect
import com.office212.liveglobe.playback.SleepFade
import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** What the background player decides by itself: sleep timer fade, queue steps, reconnecting, alarm times. No Android needed. */
class PlaybackLogicTest {
    // ---- sleep timer ----
    @Test fun fadesOverTwelveSecondsAndGivesTheVolumeBack() {
        val f = SleepFade()
        assertNull("a minute to go: nothing changes", f.tick(60_000, true, true, .8f))
        assertEquals(.8f * .5f, f.tick(6_000, true, true, .8f)!!, .001f)
        assertEquals(.8f * .25f, f.tick(3_000, true, true, .4f)!!, .001f)
        assertEquals("time is up: back to the volume from before the fade", .8f, f.tick(0, true, true, .2f)!!, .001f)
        assertNull("and only once", f.restore())
    }
    @Test fun extendingOrCancellingInTheFadeGivesTheVolumeBack() {
        val f = SleepFade(); f.tick(2_000, true, true, 1f)
        assertEquals(1f, f.tick(15 * 60_000, true, true, .166f)!!, .001f)
        f.tick(2_000, true, true, 1f); assertEquals(1f, f.restore()!!, .001f)
    }
    @Test fun volumeChangedByHandInTheFadeIsTheOneThatComesBack() {
        val f = SleepFade(); f.tick(6_000, true, true, .4f)
        f.tick(5_000, true, true, .9f)
        assertEquals(.9f, f.restore()!!, .001f)
    }
    @Test fun noFadeWhenSwitchedOffOrPaused() { val f = SleepFade(); assertNull(f.tick(5_000, true, false, 1f)); assertNull(f.tick(5_000, false, true, 1f)) }

    // ---- next / previous ----
    private val ids = listOf("a", "b", "c", "d")
    private fun step(cur: String?, dir: Int, dead: Set<String> = emptySet(), l: List<String> = ids) = PlayQueue.stepIndex(l, cur, dir, dead)?.let { l[it] }
    @Test fun stepsWrapAndPassOverDeadItems() {
        assertEquals("b", step("a", 1)); assertEquals("d", step("a", -1)); assertEquals("a", step("d", 1))
        assertEquals("d", step("a", 1, setOf("b", "c"))); assertEquals("b", step("a", -1, setOf("c", "d")))
        assertEquals("all others failed: the neighbour gets another chance", "b", step("a", 1, setOf("b", "c", "d")))
        assertEquals("unknown item: the ends of the list", "a", step("x", 1)); assertEquals("d", step("x", -1))
        assertNull(step("a", 1, l = listOf("a"))); assertNull(step("a", 1, l = emptyList())); assertEquals("a", step("x", 1, l = listOf("a")))
    }

    // ---- reconnecting ----
    @Test fun growingPausesThenGivesUp() {
        val r = Reconnect()
        assertEquals(listOf(600L, 1200L, 2400L, 4800L, Reconnect.GIVE_UP), List(5) { r.next(1, reconnect = true, online = true) })
        r.reset(); assertEquals(600L, r.next(1, true, true))
    }
    @Test fun aStationThatNeverStartedIsCalledDeadSoon() {
        val r = Reconnect(); assertEquals(600L, r.next(1, true, true, heard = false)); assertEquals("one address: one more try, then the message", Reconnect.GIVE_UP, r.next(1, true, true, heard = false))
        r.reset(); repeat(3) { assertTrue(r.next(3, true, true, heard = false) > 0) }; assertEquals(Reconnect.GIVE_UP, r.next(3, true, true, heard = false))
    }

    @Test fun withoutNetworkItWaitsAndCountsNothing() {
        val r = Reconnect(); repeat(50) { assertEquals(Reconnect.WAIT_NETWORK, r.next(1, true, online = false)) }
        assertEquals(0, r.attempt); assertEquals(600L, r.next(1, true, true))
    }
    @Test fun reconnectingOffTriesEachAddressOnce() {
        val r = Reconnect(); assertEquals(600L, r.next(2, false, true)); assertEquals(Reconnect.GIVE_UP, r.next(2, false, true))
        assertEquals("off also without a network", Reconnect.GIVE_UP, Reconnect().next(1, false, false))
    }

    // ---- alarm times, Asia/Jerusalem ----
    private val tz = ZoneId.of("Asia/Jerusalem")
    private fun t(y: Int, m: Int, d: Int, h: Int, min: Int, s: Int = 0) = ZonedDateTime.of(y, m, d, h, min, s, 0, tz).toInstant().toEpochMilli()
    private fun daily(time: String) = Alarms.Alarm(1, time, null, "", true, true)
    private fun once(time: String, day: String) = Alarms.Alarm(1, time, null, "x", true, false, day)
    private fun next(time: String, now: Long) = java.time.Instant.ofEpochMilli(Alarms.nextTime(daily(time), now, tz)).atZone(tz).toLocalDateTime().toString()

    @Test fun nextTimeOnOrdinaryDays() {
        assertEquals("2026-12-22T07:00", next("07:00", t(2026, 12, 21, 8, 0)))
        assertEquals("2026-12-21T07:00", next("07:00", t(2026, 12, 21, 6, 59)))
        assertEquals("exactly on time means tomorrow", "2026-12-22T07:00", next("07:00", t(2026, 12, 21, 7, 0)))
        assertEquals("2027-01-01T00:00", next("00:00", t(2026, 12, 31, 23, 59)))
    }
    /** summer time starts Friday 2026-03-27 02:00 → 03:00 and ends Sunday 2026-10-25 02:00 → 01:00 */
    @Test fun nextTimeAcrossTheClockChanges() {
        assertEquals("2026-03-27T07:00", next("07:00", t(2026, 3, 26, 22, 0)))
        assertEquals("nine hours by the clock, eight in bed", 8 * 3_600_000L, Alarms.nextTime(daily("07:00"), t(2026, 3, 26, 22, 0), tz) - t(2026, 3, 26, 22, 0))
        assertEquals("02:30 does not exist that night", "2026-03-27T03:30", next("02:30", t(2026, 3, 26, 22, 0)))
        assertEquals("2026-03-28T02:30", next("02:30", t(2026, 3, 27, 4, 0)))
        assertEquals(10 * 3_600_000L, Alarms.nextTime(daily("07:00"), t(2026, 10, 24, 22, 0), tz) - t(2026, 10, 24, 22, 0))
        // 01:30 comes twice: it rings the first time only
        val first = Alarms.nextTime(daily("01:30"), t(2026, 10, 24, 22, 0), tz)
        assertEquals(2 * 3_600_000L + 90 * 60_000L, first - t(2026, 10, 24, 22, 0))
        assertEquals("2026-10-26T01:30", next("01:30", first))
        assertEquals("2026-10-26T01:30", next("01:30", first + 3_600_000L))
    }
    @Test fun settingAgainNeitherLosesNorRepeatsAnAlarm() {
        val a = daily("07:00"); val seven = t(2026, 12, 21, 7, 0)
        // Android delivers late, or the phone comes up at 07:05: it still rings
        assertEquals(seven + 300_000 + 1500, Alarms.plan(a, seven + 300_000, due = seven, tz = tz))
        assertEquals("rang already: tomorrow", t(2026, 12, 22, 7, 0), Alarms.plan(a, seven + 300_000, due = seven, fired = seven + 5, tz = tz))
        assertEquals("half an hour late is no alarm any more", t(2026, 12, 22, 7, 0), Alarms.plan(a, seven + 1_800_000, due = seven, tz = tz))
        assertEquals("the clock went back 3 s after it rang", t(2026, 12, 22, 7, 0), Alarms.plan(a, seven - 3000, due = t(2026, 12, 22, 7, 0), fired = seven, tz = tz))
    }
    @Test fun aReminderBelongsToItsDay() {
        val r = once("20:00", "2026-12-21"); val eight = t(2026, 12, 21, 20, 0)
        assertEquals(eight, Alarms.plan(r, t(2026, 12, 21, 9, 0), tz = tz))
        assertEquals("phone on at 20:10: a little late", t(2026, 12, 21, 20, 10) + 1500, Alarms.plan(r, t(2026, 12, 21, 20, 10), due = eight, tz = tz))
        assertEquals("the next morning it is gone, not set for tonight", Alarms.MISSED, Alarms.plan(r, t(2026, 12, 22, 8, 0), due = eight, tz = tz))
    }
}
