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
import java.util.Calendar

/**
 * Alarm clocks and programme reminders (modes.js alarms). The site checks every 15 s while the page is open;
 * here each one is a system alarm, so it fires with the app closed, the screen off and after a restart.
 * An alarm plays its station every day; a reminder fires once, with a note, and plays the station it was set with, if any.
 */
class Alarms(private val ctx: Context) {
    class Alarm(val id: Long, val time: String, val station: Station?, val note: String, val on: Boolean, val daily: Boolean) {
        val hour get() = time.substringBefore(':').toIntOrNull() ?: 7
        val minute get() = time.substringAfter(':').toIntOrNull() ?: 0
        fun with(on: Boolean = this.on) = Alarm(id, time, station, note, on, daily)
    }

    private val p = ctx.getSharedPreferences("alarms", Context.MODE_PRIVATE)
    val list = mutableStateListOf<Alarm>().apply { addAll(read(p.getString("list", "[]") ?: "[]")) }

    fun add(time: String, station: Station?, note: String, daily: Boolean): Alarm {
        val a = Alarm(System.currentTimeMillis(), time, station, note, true, daily)
        list.add(a); save(); return a
    }
    fun toggle(a: Alarm) { val i = list.indexOfFirst { it.id == a.id }; if (i >= 0) { list[i] = list[i].with(on = !list[i].on); save() } }
    fun delete(a: Alarm) { cancel(ctx, a.id); list.removeAll { it.id == a.id }; save() }

    private fun save() { p.edit().putString("list", write(list)).commit(); scheduleAll(ctx) }

    companion object {
        const val EXTRA_ID = "alarm_id"
        const val ACTION_FIRE = "com.office212.liveglobe.ALARM"

        fun read(s: String): List<Alarm> = try {
            val a = JSONArray(s)
            List(a.length()) { i -> a.getJSONObject(i).let { o ->
                Alarm(o.getLong("id"), o.getString("time"), o.optJSONObject("item")?.let { Library.fromJson(it) }, o.optString("note"), o.optBoolean("on", true), o.optBoolean("daily", true)) } }
        } catch (e: Exception) { emptyList() }
        fun write(l: List<Alarm>): String = JSONArray(l.map { a ->
            JSONObject().put("id", a.id).put("time", a.time).put("note", a.note).put("on", a.on).put("daily", a.daily).apply { a.station?.let { put("item", Library.toJson(it)) } } }).toString()

        fun load(ctx: Context) = read(ctx.getSharedPreferences("alarms", Context.MODE_PRIVATE).getString("list", "[]") ?: "[]")
        fun store(ctx: Context, l: List<Alarm>) { ctx.getSharedPreferences("alarms", Context.MODE_PRIVATE).edit().putString("list", write(l)).commit() }

        /** the next time this "HH:mm" comes round, from now */
        fun nextTime(a: Alarm, now: Long = System.currentTimeMillis()): Long {
            val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.HOUR_OF_DAY, a.hour); set(Calendar.MINUTE, a.minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
            return c.timeInMillis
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

        /** (Re)sets a system alarm for every alarm that is on, and clears the rest. Called on every change, at boot and after the clock changes. */
        fun scheduleAll(ctx: Context) {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val exact = exactAllowed(ctx)
            for (a in load(ctx)) {
                val pi = pending(ctx, a.id)
                if (!a.on) { am.cancel(pi); continue }
                val at = nextTime(a)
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
        }
    }
}
