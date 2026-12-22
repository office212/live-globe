package com.office212.liveglobe.ui

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Browse
import com.office212.liveglobe.data.Country
import com.office212.liveglobe.data.ListDef
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.playback.Radio
import kotlinx.coroutines.delay

/** `.now`: the full player. The station's hue over raised-to-night, art with a shadow, name in Karantina, amber play. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FullPlayer(state: AppState, radio: Radio, act: Actions, onClose: () -> Unit, onCountry: (Country) -> Unit) {
    val s = radio.station ?: return
    val he = LocalHebrew.current
    val ctx = LocalContext.current
    val country = state.catalog.byA2[s.cc]
    val queue = radio.queueNow()
    val canStep = queue.size > 1
    val artSize = (minOf(LocalConfiguration.current.screenWidthDp * 0.66f, LocalConfiguration.current.screenHeightDp * 0.34f, 300f)).dp
    // plus.css .now: radial-gradient(120% 60% at 50% 0%, hsl(h 45% 24% / .9), transparent 70%) over raised → night
    val hue = ((s.name.hashCode() and 0xffff) % 360).toFloat()
    val tint = if (LG.Light) Color.hsl(hue, .70f, .80f, .9f) else Color.hsl(hue, .45f, .24f, .9f)
    // swipe down on the head (or the art) closes, as fx.js does on .now-head
    val swipeDown = Modifier.pointerInput(Unit) {
        var dy = 0f; var dx = 0f
        detectDragGestures(onDragStart = { dy = 0f; dx = 0f }, onDragEnd = { if (dy > 70.dp.toPx() && dy > kotlin.math.abs(dx)) onClose() }) { ch, d -> ch.consume(); dy += d.y; dx += d.x }
    }
    Column(Modifier.fillMaxSize()
        .background(Brush.verticalGradient(0f to LG.Raised, 0.6f to LG.Night))
        .drawBehind {
            val w = size.width; val h = size.height
            withTransform({ scale(1f, (0.6f * h) / (1.2f * w), Offset(w / 2, 0f)) }) {
                drawRect(Brush.radialGradient(0f to tint, 0.7f to tint.copy(alpha = 0f), center = Offset(w / 2, 0f), radius = 1.2f * w), Offset.Zero, Size(w, 1.2f * w))
            }
        }
        .statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().then(swipeDown).padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icon.Down, tr("מזעור הנגן", "Minimise the player"), onClose)
            val live = radio.status == Radio.Status.LIVE
            Text(radio.note ?: playingStatus(radio, short = true), style = T.Small.copy(color = if (live) LG.OnAir else LG.Muted),
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            IconBtn(Icon.More, tr("עוד פעולות", "More actions"), { state.sheet = itemSheet(state, act, s, he, queue.takeIf { l -> l.any { it.id == s.id } }) })
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = LG.Gutter), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.shadow(40.dp, RoundedCornerShape(14.dp), ambientColor = Color.Black, spotColor = Color.Black)) {
                Art(nameOf(s), logoOf(s), artSize, radius = 14.dp)
            }
            Spacer(Modifier.height(20.dp))
            FitText(nameOf(s), T.PlayerName.copy(textAlign = TextAlign.Center), Modifier.semantics { heading() }, maxLines = 2)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (country != null) { Flag(country.a2, 22.dp); Spacer(Modifier.width(8.dp)) }
                val q = s.codec.takeIf { it.isNotEmpty() && !it.equals("unknown", true) }?.let { if (s.bitrate > 0) "$it ${s.bitrate}kbps" else it }
                Text(listOfNotNull(state.countryName(country).ifEmpty { if (state.library.custom.any { it.id == s.id }) tr("תחנה שהוספתי", "A station I added") else null }, q).joinToString(" · "), style = T.Small)
            }
            val tags = playerTags(s)
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // app.js: a tag opens that genre's list
                    tags.forEach { t ->
                        Text(Browse.tagName(t, he), style = T.Sub, modifier = Modifier.clip(CircleShape).border(1.dp, LG.Line, CircleShape)
                            .press({ state.open(Page.List(ListDef("tag", t))) }, shape = CircleShape).padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                }
            }
            // the dead-station message and the reconnect line sit right under the name, where the eye already is
            if (radio.status == Radio.Status.DEAD || radio.status == Radio.Status.BLOCKED || radio.status == Radio.Status.RETRY) {
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().background(LG.Surface, RoundedCornerShape(LG.Radius)).padding(14.dp)) { StatusLine(radio, center = true) }
            }
            Spacer(Modifier.height(22.dp))
            // transport keeps the media order on screen whatever the language, like the site (direction: ltr)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    // app.js step(): previous and next walk the list the station was started from, skipping what failed
                    IconBtn(Icon.Prev, tr("התחנה הקודמת", "Previous station"), { radio.step(-1) }, 56.dp, 32.dp, tint = if (canStep) LG.Text else LG.Muted)
                    PlayButton(radio, 72.dp, big = true)
                    IconBtn(Icon.Next, tr("התחנה הבאה", "Next station"), { radio.step(1) }, 56.dp, 32.dp, tint = if (canStep) LG.Text else LG.Muted)
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.widthIn(max = 320.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ico(Icon.Volume, LG.Muted, 24.dp)
                    Spacer(Modifier.width(10.dp))
                    // the volume is remembered between launches (app.js setVolume → S.volume)
                    Slider(radio.volume, { radio.changeVolume(it); state.keepVolume(radio.station?.id, it) }, Modifier.weight(1f),
                        thumb = { Box(Modifier.size(20.dp).background(LG.Accent, CircleShape)) },
                        track = { st ->
                            Box(Modifier.fillMaxWidth().height(4.dp).background(LG.Line, CircleShape)) {
                                Box(Modifier.fillMaxWidth(st.value).fillMaxHeight().background(LG.Accent, CircleShape))
                            }
                        })
                }
            }
            Spacer(Modifier.height(14.dp))
            val fav = state.library.isFavorite(s.id)
            val sleep = rememberSleepLabel(state, he)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(if (fav) tr("במועדפים", "In favourites") else tr("למועדפים", "Favourite"), if (fav) Icon.StarOn else Icon.Star, { toggleFav(state, s) }, on = fav)
                Pill(sleep.ifEmpty { tr("טיימר שינה", "Sleep timer") }, Icon.Moon, { state.sheet = sleepSheet(state, he) }, on = sleep.isNotEmpty())
                Pill(tr("שיתוף", "Share"), Icon.Share, { act.share(s) })
                Pill(tr("שידור למכשיר", "Play on a device"), Icon.Cast, { if (!openOutputSwitcher(ctx)) state.toast(tr(he, "לא מצאנו במכשיר הזה בחירה של רמקול או מסך", "This phone has no speaker or screen picker")) })
                if (country != null) Pill(tr("עוד מ${state.countryName(country)}", "More from ${state.countryName(country)}"), Icon.Globe, { onCountry(country) })
                Pill(tr("עצירה", "Stop"), Icon.Stop, { radio.stop(); onClose() })
            }
            if (!radio.isTv) SoundTools(state, radio)
            if (!state.settings.kids) SimilarRow(state, radio, act, s, he)
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun tr(he: Boolean, h: String, e: String) = if (he) h else e

/** app.js nowView.fill: up to six tags, the ones with a Hebrew name first, without codec, bitrate and two-letter noise. */
internal val junkTag = Regex("\\d+\\s?k(bps)?$|^(aac|mp3|ogg|hls|fm|am)$|stations$|^.{1,2}$")
fun playerTags(s: Station): List<String> =
    s.tags.filter { Browse.tags.containsKey(it) || !junkTag.containsMatchIn(it) }.sortedBy { if (Browse.tags.containsKey(it)) 0 else 1 }.take(6)

/** "תחנות דומות" (app.js similarDef): the main genre, or the same country when the station has no tag. */
@Composable
private fun SimilarRow(state: AppState, radio: Radio, act: Actions, s: Station, he: Boolean) {
    val tag = s.tags.firstOrNull { Browse.tags.containsKey(it) } ?: s.tags.firstOrNull()
    val key = if (tag != null) "now-sim:tag:$tag" else "now-sim:cc:${s.cc}"
    var list by remember(key) { mutableStateOf(state.rowCache[key]) }
    LaunchedEffect(key) {
        if (tag == null) { if (s.cc.isNotEmpty()) state.load(s.cc); return@LaunchedEffect }
        if (list != null) return@LaunchedEffect
        list = try { state.radio.query(state.catalog, mapOf("tag" to tag), "clicks", 0, 30).also { state.rowCache[key] = it } } catch (e: Exception) { null }
    }
    val more = state.visible((if (tag == null) state.stations[s.cc] else list) ?: emptyList()).filter { it.id != s.id }.take(12)
    if (more.isEmpty()) return
    Spacer(Modifier.height(28.dp))
    // full-bleed, as on the site: undo the column's side padding for this row
    Column(Modifier.layout { m, c ->
        val extra = (LG.Gutter * 2).roundToPx()
        val p = m.measure(c.copy(minWidth = c.maxWidth + extra, maxWidth = c.maxWidth + extra))
        layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
    }) {
        val def = if (tag != null) ListDef("tag", tag) else ListDef("cr", s.cc)
        SectionHead(tr(he, "תחנות דומות", "Similar stations"), tr(he, "לכל הרשימה", "See all")) { state.open(Page.List(def)) }
        CardRow(more, { state.countryName(state.catalog.byA2[it.cc]) }, radio.station?.id, radio.status == Radio.Status.LIVE) { act.play(it, more, state) }
    }
}

/** "כיבוי בעוד N ד׳" while the sleep timer runs, refreshed every few seconds (app.js syncSleep); empty otherwise. */
@Composable
fun rememberSleepLabel(state: AppState, he: Boolean): String {
    val until = state.sleepUntil
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(until) { while (until > 0) { delay(5000); tick++ } }
    return remember(until, tick, he) { sleepLabel(state, he) }
}

/**
 * "שידור למכשיר" (tvplus.js cast). The site opens the browser's Remote Playback picker; on Android the same job is done by
 * the system's media output switcher, which lists the phone, Bluetooth speakers and headphones, and Cast devices that the
 * system supports, and moves this app's sound there. Android 12+: System UI's output dialog for this app; Android 11:
 * the Settings media-output panel; otherwise the Cast settings, then the Bluetooth settings. Returns false if none opened.
 */
fun openOutputSwitcher(ctx: Context): Boolean {
    val pkg = ctx.packageName
    fun start(i: Intent) = try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true } catch (e: Exception) { false }
    if (Build.VERSION.SDK_INT >= 31) {
        val i = Intent("com.android.systemui.action.LAUNCH_MEDIA_OUTPUT_DIALOG").setPackage("com.android.systemui").putExtra("package_name", pkg)
        val receivers = try { ctx.packageManager.queryBroadcastReceivers(i, 0) } catch (e: Exception) { emptyList() }
        if (receivers.isNotEmpty()) { ctx.sendBroadcast(i); return true }
    }
    if (Build.VERSION.SDK_INT >= 30) {
        for (action in listOf("android.settings.MEDIA_OUTPUT", "com.android.settings.panel.action.MEDIA_OUTPUT"))
            if (start(Intent(action).putExtra("com.android.settings.panel.extra.PACKAGE_NAME", pkg).putExtra("package_name", pkg))) return true
    }
    return start(Intent(android.provider.Settings.ACTION_CAST_SETTINGS)) || start(Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS))
}
