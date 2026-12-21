package com.office212.liveglobe.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.mutableStateListOf
import com.office212.liveglobe.MainActivity
import com.office212.liveglobe.playback.AlarmReceiver
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Alarm clocks and programme reminders (modes.js alarms). The site checks every 15 s while the page is open;
 * here each one is a system alarm, so it fires with the app closed, the screen off and after a restart.
 * An alarm plays its station every day; a reminder fires once, with a note, and plays the station it was set with, if any.
 */
class Alarms(private val ctx: Context) {
    class Alarm(val id: Long, val time: String, val station: Station?, val note: String, val on: Boolean, val daily: Boolean,
        /** a reminder's date (yyyy-MM-dd): without it, one that passed while the phone was off would come a day late */
        val day: String = "") {
        val hour get() = time.substringBefore(':').toIntOrNull() ?: 7
        val minute get() = time.substringAfter(':').toIntOrNull() ?: 0
        fun with(on: Boolean = this.on, day: String = this.day) = Alarm(id, time, station, note, on, daily, day)
    }

    private val p = prefs(ctx)
    val list = mutableStateListOf<Alarm>().apply { addAll(read(p.getString("list", "[]") ?: "[]")) }

    fun add(time: String, station: Station?, note: String, daily: Boolean): Alarm {
        val a = Alarm(System.currentTimeMillis(), time, station, note, true, daily).let { if (daily) it else it.with(day = dayOf(it)) }
        list.add(a); save(); return a
    }
    fun toggle(a: Alarm) { val i = list.indexOfFirst { it.id == a.id }; if (i >= 0) {
        val b = list[i]
        list[i] = b.with(on = !b.on, day = if (b.daily) "" else dayOf(b)); forget(ctx, b.id); save() } }
    fun delete(a: Alarm) { cancel(ctx, a.id); forget(ctx, a.id); list.removeAll { it.id == a.id }; save() }

    private fun save() { p.edit().putString("list", write(list)).commit(); scheduleAll(ctx) }

    companion object {
        const val EXTRA_ID = "alarm_id"
        const val ACTION_FIRE = "com.office212.liveglobe.ALARM"

        fun read(s: String): List<Alarm> = try {
            val a = JSONArray(s)
            List(a.length()) { i -> a.getJSONObject(i).let { o ->
                Alarm(o.getLong("id"), o.getString("time"), o.optJSONObject("item")?.let { Library.fromJson(it) }, o.optString("note"), o.optBoolean("on", true), o.optBoolean("daily", true), o.optString("day")) } }
        } catch (e: Exception) { emptyList() }
        fun write(l: List<Alarm>): String = JSONArray(l.map { a ->
            JSONObject().put("id", a.id).put("time", a.time).put("note", a.note).put("on", a.on).put("daily", a.daily).put("day", a.day).apply { a.station?.let { put("item", Library.toJson(it)) } } }).toString()

        fun load(ctx: Context) = read(prefs(ctx).getString("list", "[]") ?: "[]")
        fun store(ctx: Context, l: List<Alarm>) { prefs(ctx).edit().putString("list", write(l)).commit() }

        /**
         * The alarms live in storage that is readable before the first unlock: a phone that restarted at night (an update) and lies
         * locked still knows them. Alarms saved by earlier versions are moved over.
         */
        private fun prefs(ctx: Context): android.content.SharedPreferences {
            val de = ctx.createDeviceProtectedStorageContext().getSharedPreferences("alarms", Context.MODE_PRIVATE)
            if (!de.contains("list")) runCatching {
                val old = ctx.getSharedPreferences("alarms", Context.MODE_PRIVATE)
                old.getString("list", null)?.let { de.edit().putString("list", it).commit(); old.edit().clear().apply() }
            }
            return de
        }

        /** the next time this "HH:mm" comes round, from now. In the hour the clock skips (spring) it is the same minutes an hour later; in the repeated hour, the first one. */
        fun nextTime(a: Alarm, now: Long = System.currentTimeMillis(), tz: ZoneId = ZoneId.systemDefault()): Long {
            val today = Instant.ofEpochMilli(now).atZone(tz).toLocalDate()
            return at(a, today, tz).takeIf { it > now } ?: at(a, today.plusDays(1), tz)
        }
        private fun at(a: Alarm, d: LocalDate, tz: ZoneId): Long =
            ZonedDateTime.of(d, LocalTime.of(a.hour.coerceIn(0, 23), a.minute.coerceIn(0, 59)), tz).toInstant().toEpochMilli()
        private fun dayOf(a: Alarm, now: Long = System.currentTimeMillis()) = Instant.ofEpochMilli(nextTime(a, now)).atZone(ZoneId.systemDefault()).toLocalDate().toString()

        /** an alarm that was due while the phone was off, or that Android delayed, still rings when it is at most this late */
        const val GRACE = 15 * 60_000L
        const val MISSED = -1L
        /**
         * When to ring: an epoch time, or [MISSED] for a reminder whose time is gone. [due]: the time it was last set for, [fired]: when it
         * last rang (0 = never). Setting everything again (the app opened, the clock was corrected) neither loses a late alarm nor rings twice.
         */
        fun plan(a: Alarm, now: Long, due: Long = 0, fired: Long = 0, tz: ZoneId = ZoneId.systemDefault()): Long {
            val once = if (a.daily) null else runCatching { at(a, LocalDate.parse(a.day), tz) }.getOrNull()
            val was = once ?: due
            if (was in 1..now && now - was <= GRACE && fired < was) return now + 1500
            if (once != null) return if (once > now && fired < once) once else MISSED
            val t = nextTime(a, now, tz)
            // the clock was set back a little just after it rang
            return if (fired > 0 && fired <= t + GRACE && t - fired < GRACE) nextTime(a, t, tz) else t
        }
        private fun mark(ctx: Context, key: String, id: Long, at: Long) { val p = prefs(ctx); p.edit().putLong("$key-$id", at).commit() }
        private fun forget(ctx: Context, id: Long) { prefs(ctx).edit().remove("due-$id").remove("fired-$id").commit() }

        /** The alarm that rings now, noted as rung; a reminder rings once and is switched off, an alarm comes back tomorrow. */
        fun fired(ctx: Context, id: Long): Alarm? {
            val all = load(ctx)
            val a = all.firstOrNull { it.id == id && it.on } ?: return null
            mark(ctx, "fired", id, System.currentTimeMillis())
            if (!a.daily) store(ctx, all.map { if (it.id == id) it.with(on = false) else it })
            return a
        }

        /** true when the phone lets the app ring at the exact minute (always below Android 12, and with USE_EXACT_ALARM from 13) */
        fun exactAllowed(ctx: Context): Boolean {
            if (Build.VERSION.SDK_INT < 31) return true
            return (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
        }

        private fun pending(ctx: Context, id: Long): PendingIntent =
            PendingIntent.getBroadcast(ctx, id.toInt(), Intent(ctx, AlarmReceiver::class.java).setAction(ACTION_FIRE).putExtra(EXTRA_ID, id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        fun cancel(ctx: Context, id: Long) { (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending(ctx, id)) }

        /**
         * (Re)sets a system alarm for every alarm that is on, and clears the rest. Called on every change, at boot and after the clock changes.
         * Returns the reminders whose time passed while the phone was off; they are switched off here.
         */
        fun scheduleAll(ctx: Context): List<Alarm> {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val exact = exactAllowed(ctx)
            val p = prefs(ctx); val now = System.currentTimeMillis()
            val missed = ArrayList<Alarm>()
            var all = load(ctx)
            // reminders from before they had a date
            if (all.any { it.on && !it.daily && it.day.isEmpty() }) { all = all.map { if (it.on && !it.daily && it.day.isEmpty()) it.with(day = dayOf(it, now)) else it }; store(ctx, all) }
            for (a in all) {
                val pi = pending(ctx, a.id)
                if (!a.on) { am.cancel(pi); continue }
                val fired = p.getLong("fired-${a.id}", 0)
                val at = plan(a, now, p.getLong("due-${a.id}", 0), fired)
                if (at == MISSED) { am.cancel(pi); store(ctx, load(ctx).map { if (it.id == a.id) it.with(on = false) else it }); if (fired == 0L) missed += a; continue }
                if (at > now + 1500) mark(ctx, "due", a.id, at)
                try {
                    when {
                        // an alarm clock: shown in the status bar and on the lock screen, and allowed to wake the phone from deep sleep
                        exact && a.daily -> {
                            val show = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).putExtra("view", "alarms"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
                        }
                        exact -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                        // without the exact-alarm permission Android may delay it by a few minutes
                        else -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
                    }
                } catch (e: SecurityException) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
            }
            return missed
        }
    }
}
