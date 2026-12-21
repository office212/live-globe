package com.office212.liveglobe.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Alarms
import com.office212.liveglobe.playback.Radio

/**
 * "שעון מעורר ותזכורות" (modes.js openAlarms). An alarm plays the station that is playing now, or the first favourite, every day
 * at its time; a reminder shows its note once (and plays the station that was on, if any). Both are system alarms:
 * they fire with the app closed and after a restart, as a notification, and the station starts in the background player.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AlarmsScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val ctx = LocalContext.current
    val store = remember { Alarms(ctx) }
    var editing by remember { mutableStateOf(alarmEditorOpen) }   // "alarm" | "reminder" | null
    var notifOk by remember { mutableStateOf(NotificationManagerCompat.from(ctx).areNotificationsEnabled()) }
    var exactOk by remember { mutableStateOf(Alarms.exactAllowed(ctx)) }
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = it || NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    // the person may come back from the system settings with permissions changed
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1500); notifOk = NotificationManagerCompat.from(ctx).areNotificationsEnabled(); exactOk = Alarms.exactAllowed(ctx) } }
    fun afterAdd() {
        // the site asks for notification permission when the first alarm is set
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            runCatching { askNotif.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }

    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("שעון מעורר ותזכורות", "Alarms and reminders"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = LG.Gutter).padding(bottom = 28.dp + LocalFloatPad.current)) {
            Text(tr("בשעה שתקבעו האפליקציה תנגן את התחנה, גם כשהיא סגורה והמסך כבוי. תופיע גם התראה.",
                "At the time you set, the app plays the station, even when it's closed and the screen is off. A notification appears too."),
                style = T.Small, modifier = Modifier.padding(vertical = 6.dp))
            if (!notifOk && store.list.isNotEmpty()) Warning(tr("ההתראות של האפליקציה כבויות, אז השעון יתנגן בלי הודעה.", "Notifications are off, so alarms will play without a message."),
                tr("להפעלת ההתראות", "Turn notifications on")) {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            if (!exactOk && Build.VERSION.SDK_INT >= 31) Warning(tr("הטלפון לא מרשה לאפליקציה לצלצל בדקה המדויקת, ולכן השעון עלול לאחר בכמה דקות.", "The phone doesn't let the app ring at the exact minute, so alarms may be a few minutes late."),
                tr("לאפשר שעונים מדויקים", "Allow exact alarms")) {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            Spacer(Modifier.height(8.dp))
            if (editing == null) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(tr("שעון מעורר חדש", "New alarm"), {
                    if (radio.station == null && state.library.favorites.isEmpty()) state.toast(if (he) "נגנו תחנה או שמרו מועדף, ואז קבעו שעון" else "Play a station or save a favourite, then set an alarm")
                    else editing = "alarm"
                }, icon = Icon.Bell)
                Btn(tr("תזכורת לתוכנית", "Programme reminder"), { editing = "reminder" }, primary = false, icon = Icon.Clock)
            } else Editor(editing == "reminder", state, radio, onCancel = { editing = null }) { time, note ->
                val reminder = editing == "reminder"
                val item = radio.station?.takeIf { !isMystery(it) } ?: if (reminder) null else state.library.orderedFavorites().firstOrNull()
                store.add(time, item, if (reminder) note.ifBlank { if (he) "תזכורת" else "Reminder" } else "", daily = !reminder)
                editing = null
                state.toast(if (reminder) (if (he) "התזכורת נקבעה ל־$time" else "Reminder set for $time") else (if (he) "השעון המעורר נקבע ל־$time" else "Alarm set for $time"))
                afterAdd()
            }
            Spacer(Modifier.height(14.dp))
            if (store.list.isEmpty() && editing == null) EmptyNote(tr("אין שעונים מעוררים. השעון ישתמש בתחנה שמתנגנת עכשיו או במועדף הראשון.",
                "No alarms. An alarm uses the station playing now, or your first favourite."))
            if (store.list.isNotEmpty()) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, LG.Line, RoundedCornerShape(10.dp))) {
                store.list.sortedBy { it.hour * 60 + it.minute }.forEach { a ->
                    Row(Modifier.fillMaxWidth().background(LG.Surface).padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Ico(if (a.daily) Icon.Bell else Icon.Clock, if (a.on) LG.Accent else LG.Muted, 22.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.time, style = T.Title.copy(fontSize = 38.sp, lineHeight = 38.sp, color = if (a.on) LG.Text else LG.Muted, textDirection = TextDirection.Ltr))
                            Text(listOfNotNull(a.station?.let { state.library.nameOf(it) } ?: a.note.ifEmpty { null },
                                if (a.daily) tr("כל יום", "Every day") else tr("פעם אחת", "Once")).joinToString(" · "), style = T.Sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        LgSwitch(a.on, { store.toggle(a) }, tr("שעון ${a.time}", "Alarm ${a.time}"))
                        Spacer(Modifier.width(4.dp))
                        IconBtn(Icon.Trash, tr("מחיקה", "Delete"), { store.delete(a) }, 44.dp, 22.dp, tint = LG.Muted)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(LG.Line))
                }
            }
        }
    }
}

@Composable
private fun Warning(text: String, action: String, run: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(10.dp)).background(LG.Accent.copy(alpha = .10f))
        .border(1.dp, LG.Accent.copy(alpha = .5f), RoundedCornerShape(10.dp)).padding(12.dp)) {
        Text(text, style = T.Small.copy(color = LG.Text))
        Text(action, style = T.Name.copy(color = LG.Accent), modifier = Modifier.padding(top = 6.dp).press(run).padding(vertical = 4.dp))
    }
}

/** For screenshots: open the editor straight away. */
var alarmEditorOpen: String? = null

/** "באיזו שעה?": a time from 07:00, hours ±1 and minutes ±5 with big Karantina numbers; tapping the time opens the phone's own clock picker. */
@Composable
private fun Editor(reminder: Boolean, state: AppState, radio: Radio, onCancel: () -> Unit, onSave: (String, String) -> Unit) {
    val ctx = LocalContext.current
    var h by remember { mutableIntStateOf(7) }
    var m by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    val shape = RoundedCornerShape(if (LG.sharp) 2.dp else 12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(LG.Surface).border(1.dp, LG.Line, shape).padding(14.dp)) {
        Text(if (reminder) tr("באיזו שעה להזכיר?", "When should we remind you?") else tr("באיזו שעה?", "At what time?"), style = T.NameBold)
        val what = radio.station?.takeIf { !isMystery(it) } ?: if (reminder) null else state.library.orderedFavorites().firstOrNull()
        if (what != null) Text(tr("ינגן: ", "Plays: ") + state.library.nameOf(what), style = T.Sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Stepper(tr("שעה", "Hour"), { h = (h + 23) % 24 }, { h = (h + 1) % 24 })
                Text("%02d:%02d".format(h, m), style = T.Title.copy(fontSize = 84.sp, lineHeight = 80.sp), modifier = Modifier.padding(horizontal = 12.dp).press({
                    runCatching { android.app.TimePickerDialog(ctx, { _, hh, mm -> h = hh; m = mm }, h, m, true).show() }
                }, tr("בחירת שעה", "Choose a time")).padding(horizontal = 6.dp))
                Stepper(tr("דקות", "Minutes"), { m = (m + 55) % 60 }, { m = (m + 5) % 60 })
            }
        }
        if (reminder) {
            Spacer(Modifier.height(10.dp))
            Text(tr("מה להזכיר?", "What should we remind you of?"), style = T.Name)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(LG.Radius)).background(LG.Night).border(1.dp, LG.Line, RoundedCornerShape(LG.Radius)).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (note.isEmpty()) FitText(tr("למשל: החדשות בכאן ב", "e.g. the news on Kan Bet"), T.Body.copy(color = LG.Muted), min = .75f)
                BasicTextField(note, { note = it.take(80) }, singleLine = true, textStyle = T.Body, cursorBrush = SolidColor(LG.Accent), modifier = Modifier.fillMaxWidth().semantics { if (note.isEmpty()) contentDescription = if (state.hebrew) "מה להזכיר?" else "What should we remind you of?" })
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(tr("שמירה", "Save"), { onSave("%02d:%02d".format(h, m), note.trim()) }, icon = Icon.Check)
            Btn(tr("ביטול", "Cancel"), onCancel, primary = false)
        }
    }
}

@Composable
private fun Stepper(label: String, onDown: () -> Unit, onUp: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconBtn(Icon.Plus, "$label +", onUp, 44.dp, 22.dp, LG.Raised)
        Text(label, style = T.Sub, modifier = Modifier.padding(vertical = 4.dp))
        IconBtn(Icon.Minus, "$label −", onDown, 44.dp, 22.dp, LG.Raised)
    }
}
