package com.office212.liveglobe.playback

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.office212.liveglobe.MainActivity
import com.office212.liveglobe.R
import com.office212.liveglobe.data.Alarms
import com.office212.liveglobe.data.Station

/**
 * Fires an alarm or a reminder at its time, with the app closed: a notification, and the station starts in PlaybackService
 * (a system alarm lets the app start its media service from the background). Also re-arms every alarm after a restart,
 * an app update and a change of the clock or time zone.
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val ctx = context.applicationContext
        if (intent.action != Alarms.ACTION_FIRE) { Alarms.scheduleAll(ctx); return }
        val id = intent.getLongExtra(Alarms.EXTRA_ID, -1)
        val all = Alarms.load(ctx)
        val a = all.firstOrNull { it.id == id } ?: return
        if (!a.on) return
        // a reminder rings once; an alarm comes back tomorrow
        if (!a.daily) Alarms.store(ctx, all.map { if (it.id == id) it.with(on = false) else it })
        Alarms.scheduleAll(ctx)

        val he = (ctx.getSharedPreferences("lg", Context.MODE_PRIVATE).getString("lang", "he") ?: "he") == "he"
        notify(ctx, a, he)
        val s = a.station ?: return
        val done = goAsync()
        play(ctx, s) { done.finish() }
    }

    private fun notify(ctx: Context, a: Alarms.Alarm, he: Boolean) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(CHANNEL) == null)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, if (he) "שעון מעורר ותזכורות" else "Alarms and reminders", NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = when {
            a.daily -> if (he) "השעון המעורר: ${a.time}" else "Alarm: ${a.time}"
            else -> if (he) "תזכורת: ${a.note.ifBlank { "תזכורת" }}" else "Reminder: ${a.note.ifBlank { "Reminder" }}"
        }
        val body = a.station?.let { if (he) "מנגנים את ${it.name}" else "Playing ${it.name}" } ?: a.note.ifBlank { if (he) "תזכורת" else "Reminder" }
        val n = NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(if (he) "גלובוס חי · $title" else "Live Globe · $title").setContentText(body)
            .setCategory(if (a.daily) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).setContentIntent(open).build()
        try { if (NotificationManagerCompat.from(ctx).areNotificationsEnabled()) nm.notify(a.id.toInt(), n) } catch (e: SecurityException) { /* notifications are optional */ }
    }

    companion object {
        const val CHANNEL = "alarms"

        /** Starts the station in PlaybackService through a MediaController, the same item Radio.play builds. */
        fun play(ctx: Context, s: Station, onDone: () -> Unit = {}) {
            val main = Handler(Looper.getMainLooper())
            val f = MediaController.Builder(ctx, SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))).buildAsync()
            f.addListener({
                val c = try { f.get() } catch (e: Exception) { Log.w("LiveGlobe", "alarm: no player", e); onDone(); return@addListener }
                try {
                    c.setMediaItem(item(s)); c.prepare(); c.play()
                    Log.i("LiveGlobe", "alarm: playing ${s.name}")
                } catch (e: Exception) { Log.w("LiveGlobe", "alarm: play failed", e) }
                // the service keeps playing in the foreground after this controller lets go
                main.postDelayed({ c.release(); onDone() }, 4000)
            }, ContextCompat.getMainExecutor(ctx))
        }

        fun item(s: Station): MediaItem {
            val meta = MediaMetadata.Builder()
                .setTitle(s.name).setStation(s.name).setIsPlayable(true)
                .setMediaType(if (s.isTv) MediaMetadata.MEDIA_TYPE_TV_CHANNEL else MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                .setExtras(Bundle().apply { putString("cc", s.cc); putString("kind", s.kind); putString("quality", s.quality); putString("group", s.group) })
                .apply { if (s.logo.startsWith("https")) setArtworkUri(Uri.parse(s.logo)) }
                .build()
            return MediaItem.Builder().setMediaId(s.id).setUri(s.url).setMediaMetadata(meta)
                .apply { if (Regex("\\.m3u8?(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(s.url)) setMimeType(MimeTypes.APPLICATION_M3U8) }
                .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(s.url))
                    .setExtras(Bundle().apply { putStringArrayList(PlaybackService.EXTRA_ALTS, ArrayList(s.alts)) }).build())
                .setLiveConfiguration(MediaItem.LiveConfiguration.Builder().build())
                .build()
        }
    }
}
