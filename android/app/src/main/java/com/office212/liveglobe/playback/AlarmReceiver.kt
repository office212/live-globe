package com.office212.liveglobe.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.UserManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.office212.liveglobe.MainActivity
import com.office212.liveglobe.R
import com.office212.liveglobe.data.Alarms

/**
 * Fires an alarm or a reminder at its time, with the app closed: a notification, and the station starts in PlaybackService
 * (an exact alarm lets the app start its media service from the background). Also re-arms every alarm after a restart,
 * an app update and a change of the clock or time zone.
 *
 * When the station cannot be started (the phone restarted at night and was not unlocked yet, or Android refuses the start), the
 * notification rings by itself with the phone's alarm sound. When it was started and does not play, the service rings.
 */
class AlarmReceiver : BroadcastReceiver() {
    /** PLAYING: the station is on. RINGING: the service rings instead of it. RING_SELF: the notification does. MISSED: a reminder whose time passed with the phone off. */
    enum class Kind { PLAYING, RINGING, RING_SELF, MISSED }

    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext ?: context
        val he = isHebrew(ctx)
        if (intent.action != Alarms.ACTION_FIRE) { Alarms.scheduleAll(ctx).forEach { notify(ctx, it, he, Kind.MISSED) }; return }
        val a = Alarms.fired(ctx, intent.getLongExtra(Alarms.EXTRA_ID, -1))
        Alarms.scheduleAll(ctx).forEach { notify(ctx, it, he, Kind.MISSED) }
        a ?: return
        Log.i("LiveGlobe", "alarm: ${a.time} fired")
        if (a.station == null) { notify(ctx, a, he, if (a.daily) Kind.RING_SELF else Kind.PLAYING); return }
        val unlocked = Build.VERSION.SDK_INT < 24 || (ctx.getSystemService(Context.USER_SERVICE) as UserManager).isUserUnlocked
        val started = unlocked && try {
            // the receiver's own hold on the processor ends with this method, before the service is up
            (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "LiveGlobe:alarm").acquire(20_000)
            ContextCompat.startForegroundService(ctx, Intent(ctx, PlaybackService::class.java).setAction(PlaybackService.ACTION_ALARM).putExtra(Alarms.EXTRA_ID, a.id)); true
        } catch (e: Exception) { Log.w("LiveGlobe", "alarm: the player could not start: $e"); false }
        notify(ctx, a, he, if (started || !a.daily) Kind.PLAYING else Kind.RING_SELF, started)
    }

    companion object {
        const val CHANNEL = "alarms"
        const val CHANNEL_RING = "alarms-ring"

        /** [playing] false: a reminder whose station could not be started only shows its note */
        fun notify(ctx: Context, a: Alarms.Alarm, he: Boolean, kind: Kind, playing: Boolean = true) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ring = kind == Kind.RING_SELF
            val channel = if (ring) CHANNEL_RING else CHANNEL
            if (nm.getNotificationChannel(channel) == null)
                nm.createNotificationChannel(NotificationChannel(channel, if (ring) (if (he) "צלצול כשהתחנה לא עולה" else "Ringing when the station won't start") else if (he) "שעון מעורר ותזכורות" else "Alarms and reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                    if (ring) { setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()); enableVibration(true) }
                })
            // the ringing notification opens straight on the station
            val target = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (ring) a.station?.id?.takeIf { it.startsWith("r:") }?.let { target.setAction(Intent.ACTION_VIEW).setData(Uri.parse("https://office212.github.io/live-globe/?s=" + Uri.encode(it.removePrefix("r:")))) }
            val open = PendingIntent.getActivity(ctx, if (ring) 2 else 1, target, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val title = when {
                a.daily -> if (he) "השעון המעורר: ${a.time}" else "Alarm: ${a.time}"
                else -> if (he) "תזכורת: ${a.note.ifBlank { "תזכורת" }}" else "Reminder: ${a.note.ifBlank { "Reminder" }}"
            }
            val name = a.station?.name
            val body = when {
                kind == Kind.MISSED -> if (he) "נקבעה ל־${a.time}, כשהטלפון היה כבוי" else "Set for ${a.time}, while the phone was off"
                kind == Kind.PLAYING && name != null && playing -> if (he) "מנגנים את $name" else "Playing $name"
                kind != Kind.PLAYING && name != null -> if (he) "$name לא עולה, אז מצלצלים במקומה" else "$name won't start, so this rings instead"
                else -> a.note.ifBlank { if (he) "תזכורת" else "Reminder" }
            }
            val n = NotificationCompat.Builder(ctx, channel).setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(if (he) "גלובוס חי · $title" else "Live Globe · $title").setContentText(body)
                .setCategory(if (a.daily) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).setContentIntent(open)
            if (kind == Kind.RINGING || (kind == Kind.PLAYING && a.daily && name != null)) n.addAction(0, if (he) "עצור" else "Stop",
                PendingIntent.getService(ctx, 3, Intent(ctx, PlaybackService::class.java).setAction(PlaybackService.ACTION_STOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            if (ring) n.setTimeoutAfter(5 * 60_000)
            val built = n.build().apply { if (ring) flags = flags or android.app.Notification.FLAG_INSISTENT }
            try { if (NotificationManagerCompat.from(ctx).areNotificationsEnabled()) nm.notify(a.id.toInt(), built) } catch (e: SecurityException) { /* notifications are optional */ }
        }
        fun clear(ctx: Context, a: Alarms.Alarm) { (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(a.id.toInt()) }
    }
}
