package com.office212.liveglobe.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.playback.Radio
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The screen stays on while a mode is open (the site's wake lock in car and clock modes). */
@Composable
fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
}

/** `.mode-x`: the round raised close button at the inline start. */
@Composable
private fun ModeClose(onBack: () -> Unit, modifier: Modifier = Modifier, bg: Color = LG.Raised, tint: Color = LG.Text) {
    Box(modifier.statusBarsPadding().padding(12.dp)) { IconBtn(Icon.Close, tr("סגירה", "Close"), onBack, bg = bg, tint = tint) }
}

fun statusText(radio: Radio, he: Boolean): String = when (radio.status) {
    Radio.Status.LIVE -> if (he) "בשידור חי" else "Live"
    Radio.Status.CONNECTING, Radio.Status.RETRY -> if (he) "מתחבר…" else "Connecting…"
    Radio.Status.DEAD -> if (he) "השידור לא זמין כרגע" else "Not available right now"
    Radio.Status.BLOCKED -> if (he) "השידור חסום מחוץ לאזור שלו" else "Blocked outside its region"
    else -> if (he) "מושהה" else "Paused"
}

/** "מצב נהיגה" (modes.js carMode): huge name, status, ⏮ ▶/⏸ ⏭, volume −/+ 10 %, the first eight favourites as big buttons. */
@Composable
fun CarScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    KeepScreenOn()
    val s = radio.station
    val favs = state.library.orderedFavorites()
    val queue = state.queue.ifEmpty { favs }
    fun step(d: Int) {
        if (queue.isEmpty()) return
        val i = queue.indexOfFirst { it.id == s?.id }
        act.play(queue[((if (i < 0) 0 else i + d) + queue.size) % queue.size], queue, state)
    }
    fun vol(d: Float) { val v = ((radio.volume + d) * 10).let { Math.round(it) / 10f }.coerceIn(0f, 1f); radio.changeVolume(v); state.keepVolume(s?.id, v) }
    val playing = s != null && radio.status in setOf(Radio.Status.LIVE, Radio.Status.CONNECTING, Radio.Status.RETRY)

    Box(Modifier.fillMaxSize().background(LG.Night)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically)) {
            FitText(s?.let { state.library.nameOf(it) } ?: tr("בחרו תחנה", "Choose a station"),
                T.Title.copy(fontSize = 64.sp, lineHeight = 58.sp, textAlign = TextAlign.Center, textDirection = TextDirection.Content), maxLines = 3)
            if (s != null) Text(listOf(state.countryName(state.catalog.byA2[s.cc]), statusText(radio, he)).filter { it.isNotEmpty() }.joinToString(" · "),
                style = T.Body.copy(fontSize = 20.sp, lineHeight = 26.sp, color = if (radio.status == Radio.Status.LIVE) LG.OnAir else LG.Muted, textAlign = TextAlign.Center))
            // the transport row reads left to right in every language, as on the site
            // on a narrow phone the three buttons shrink together, so none is squeezed
            val fit = ((androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp - 40) / 352f).coerceIn(.7f, 1f)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp * fit)) {
                    IconBtn(Icon.Prev, tr("הקודמת", "Previous"), { step(-1) }, 92.dp * fit, 42.dp * fit, LG.Raised)
                    Box(Modifier.size(128.dp * fit).clip(CircleShape).background(LG.Accent).press({
                        if (s != null) radio.toggle() else favs.firstOrNull()?.let { act.play(it, favs, state) }
                    }, if (playing) tr("השהיה", "Pause") else tr("ניגון", "Play"), CircleShape, .94f), contentAlignment = Alignment.Center) {
                        Ico(if (playing) Icon.Pause else Icon.Play, LG.AccentInk, 56.dp)
                    }
                    IconBtn(Icon.Next, tr("הבאה", "Next"), { step(1) }, 92.dp * fit, 42.dp * fit, LG.Raised)
                }
            }
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    IconBtn(Icon.Minus, tr("להנמיך", "Quieter"), { vol(-.1f) }, 72.dp, 32.dp, LG.Raised)
                    Text(tr("עוצמה", "Volume") + " ${Math.round(radio.volume * 100)}%", style = T.Body.copy(fontSize = 20.sp, color = LG.Muted, textAlign = TextAlign.Center), modifier = Modifier.widthIn(min = 110.dp))
                    IconBtn(Icon.Plus, tr("להגביר", "Louder"), { vol(.1f) }, 72.dp, 32.dp, LG.Raised)
                }
            }
            if (favs.isEmpty()) Text(tr("המועדפים שלכם יופיעו כאן ככפתורים גדולים.", "Your favourites will appear here as big buttons."),
                style = T.Body.copy(fontSize = 18.sp, color = LG.Muted, textAlign = TextAlign.Center))
            else Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                favs.take(8).chunked(2).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { f ->
                            val on = f.id == s?.id
                            val shape = RoundedCornerShape(if (LG.sharp) 2.dp else 12.dp)
                            Box(Modifier.weight(1f).fillMaxHeight().heightIn(min = 64.dp).clip(shape).background(LG.Surface).border(1.dp, if (on) LG.Accent else LG.Line, shape)
                                .press({ act.play(f, favs, state) }, state.library.nameOf(f), shape).padding(10.dp), contentAlignment = Alignment.Center) {
                                Text(state.library.nameOf(f), style = T.Name.copy(fontSize = 18.sp, lineHeight = 22.sp, color = if (on) LG.Accent else LG.Text, textAlign = TextAlign.Center),
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        ModeClose(onBack, Modifier.align(Alignment.TopStart))
    }
}

/** For screenshots: a fixed time. */
var clockNow: Long? = null

/** "שעון לילה" (modes.js clockMode): a big dim clock, the date and what plays; a tap anywhere plays or pauses; the text drifts against burn-in. */
@Composable
fun NightClockScreen(state: AppState, radio: Radio, onBack: () -> Unit) {
    val he = LocalHebrew.current
    KeepScreenOn()
    var now by remember { mutableLongStateOf(clockNow ?: System.currentTimeMillis()) }
    LaunchedEffect(Unit) { if (clockNow == null) while (true) { delay(1000); now = System.currentTimeMillis() } }
    val loc = Locale(if (he) "iw" else "en")
    val d = Date(now)
    val min = (now / 60000 % 60).toInt()
    val dx by animateDpAsState(((min % 5 - 2) * 6).dp, tween(2000), label = "dx")
    val dy by animateDpAsState(((min % 3 - 1) * 8).dp, tween(2000), label = "dy")
    val s = radio.station
    Box(Modifier.fillMaxSize().background(Color.Black)
        .clickable(remember { MutableInteractionSource() }, null, onClickLabel = tr("ניגון או השהיה", "Play or pause")) { if (s != null) radio.toggle() },
        contentAlignment = Alignment.Center) {
        Column(Modifier.offset(dx, dy).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(SimpleDateFormat("HH:mm", Locale.US).format(d), style = T.Title.copy(fontSize = 150.sp, lineHeight = 128.sp, color = Color(0xFFD8D2C2), textDirection = TextDirection.Ltr), maxLines = 1, softWrap = false)
            Spacer(Modifier.height(10.dp))
            Text(SimpleDateFormat(if (he) "EEEE, d בMMMM" else "EEEE, d MMMM", loc).format(d), style = T.Body.copy(fontSize = 22.sp, lineHeight = 30.sp, color = Color(0xFFB9B3A4), textAlign = TextAlign.Center))
            Spacer(Modifier.height(26.dp))
            Text(if (s != null) "${state.library.nameOf(s)} · " + when (radio.status) {
                    Radio.Status.LIVE -> tr("מתנגן", "Playing"); Radio.Status.PAUSED, Radio.Status.IDLE -> tr("מושהה, הקישו להמשך", "Paused, tap to resume"); else -> statusText(radio, he) }
                else tr("הקישו על המסך כדי לנגן או להשהות", "Tap the screen to play or pause"),
                style = T.Body.copy(color = Color(0xFF6F6A5E), textAlign = TextAlign.Center, textDirection = TextDirection.Content), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        ModeClose(onBack, Modifier.align(Alignment.TopStart), bg = Color(0xFF15151A), tint = Color(0xFF8A8577))
    }
}
