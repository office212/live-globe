package com.office212.liveglobe.ui

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.TextureView
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.office212.liveglobe.AppState
import com.office212.liveglobe.R
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.data.TvCategories
import com.office212.liveglobe.playback.Radio
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** The live picture. Only one of these is on screen at a time, so the player's surface never has two owners. */
object VideoPreview { /** JVM screenshots cannot draw a TextureView: show a stand-in frame there */ var stillFrames = false }

@Composable
fun VideoView(radio: Radio, state: AppState, modifier: Modifier = Modifier, onView: (PlayerView) -> Unit = {}) {
    val st = state.settings
    if (VideoPreview.stillFrames) {
        Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF1C2A44), Color(0xFF0A0F1C)))), contentAlignment = Alignment.Center) {
            Text("▶ " + (radio.station?.name ?: ""), style = T.Title.copy(color = Color.White.copy(alpha = .5f)))
        }
        return
    }
    // the quality chosen by hand holds through a reconnect or a backup address, and ends with the channel
    LaunchedEffect(radio.tracks, radio.audioOnly, radio.station?.id, state.tvPick) { keepQuality(state, radio) }
    AndroidView(factory = { ctx ->
        (LayoutInflater.from(ctx).inflate(R.layout.tv_view, null) as PlayerView).also { onView(it) }
    }, modifier = modifier, update = { v ->
        if (v.player !== radio.player) v.player = radio.player
        v.keepScreenOn = st.wake && radio.status in setOf(Radio.Status.LIVE, Radio.Status.CONNECTING, Radio.Status.RETRY)
        v.resizeMode = when (st.tvFit) { "cover" -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM; "fill" -> AspectRatioFrameLayout.RESIZE_MODE_FILL; else -> AspectRatioFrameLayout.RESIZE_MODE_FIT }
        // picture adjustments (the site's brightness, contrast, saturation and night mode), drawn as a colour filter on the texture
        (v.videoSurfaceView as? TextureView)?.let { tv ->
            val plain = st.tvBright == 1f && st.tvContrast == 1f && st.tvSat == 1f && !st.tvNight
            if (plain) tv.setLayerType(View.LAYER_TYPE_NONE, null)
            else tv.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = ColorMatrixColorFilter(pictureMatrix(st.tvBright, st.tvContrast, st.tvSat, st.tvNight)) })
        }
    }, onRelease = { it.player = null })
}

private fun pictureMatrix(b: Float, c: Float, s: Float, night: Boolean): ColorMatrix {
    val m = ColorMatrix().apply { setSaturation(s) }
    val t = (1 - c) * 128f
    m.postConcat(ColorMatrix(floatArrayOf(c, 0f, 0f, 0f, t, 0f, c, 0f, 0f, t, 0f, 0f, c, 0f, t, 0f, 0f, 0f, 1f, 0f)))
    m.postConcat(ColorMatrix().apply { setScale(b, b, b, 1f) })
    if (night) m.postConcat(ColorMatrix(floatArrayOf(.78f * 1.08f, 0f, 0f, 0f, 0f, 0f, .78f * .98f, 0f, 0f, 0f, 0f, 0f, .78f * .82f, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))
    return m
}

fun tvSub(state: AppState, s: Station, he: Boolean): String = listOfNotNull(
    state.countryName(state.catalog.byA2[s.cc]).ifEmpty { null },
    s.group.takeIf { it.isNotEmpty() }?.let { TvCategories.name(it, he) },
    s.quality.ifEmpty { null },
    if (s.geoBlocked) (if (he) "מוגבל לפי אזור" else "Region-locked") else null,
).joinToString(" · ")

/** What to zap through: the list the channel was started from, as on the site; else its country's channels, else the favourite ones. */
fun tvQueue(state: AppState, s: Station): List<Station> {
    fun List<Station>?.has() = this != null && size > 1 && any { it.id == s.id }
    // kids mode: only the children's list the channel was started from, never the rest of its country
    if (state.settings.kids) return state.queue.filter { it.isTv }.takeIf { it.has() } ?: listOf(s)
    return state.queue.takeIf { it.has() } ?: state.tvStations[s.cc]?.let { state.visible(it) }.takeIf { it.has() }
        ?: state.library.favorites.filter { it.isTv }.takeIf { it.has() } ?: listOf(s)
}

/** The next or previous channel in the queue, passing over what already failed (app.js step); null when there is nowhere to go. */
fun tvStep(state: AppState, s: Station, dir: Int): Station? {
    val q = tvQueue(state, s)
    if (q.size < 2) return null
    var i = q.indexOfFirst { it.id == s.id }.let { if (it < 0 && dir < 0) 0 else it }
    for (n in q.indices) { i = (i + dir + q.size) % q.size; if (q[i].id !in state.deadNow) break }
    return q[i].takeIf { it.id != s.id }
}

/** "חזרה לערוץ הקודם": what played before this, whatever it was; a line of explanation when there is nothing yet. */
fun lastChannel(state: AppState, radio: Radio, play: (Station) -> Unit) {
    if (state.settings.kids) return // it may be what a grown-up watched
    radio.previous?.let(play) ?: state.toast(if (state.hebrew) "עוד לא היה ערוץ קודם" else "No previous channel yet")
}

/** The channel at a typed number, as numbered in the list. */
fun tvByNumber(state: AppState, s: Station, n: Int, play: (Station) -> Unit) {
    val q = tvQueue(state, s)
    if (n in 1..q.size) play(q[n - 1]) else state.toast(if (state.hebrew) "אין ערוץ מספר $n ברשימה" else "There is no channel $n in the list")
}


class TvUi(val full: Boolean, val pip: Boolean, val setFull: (Boolean) -> Unit, val enterPip: () -> Unit, val close: () -> Unit, val screenshot: () -> Unit)

/**
 * The TV player. Upright: the picture on top at 16:9, its controls, the channel and the channel list under it,
 * as the site's portrait player. Sideways or "full screen": the picture fills the screen. Picture-in-picture: the picture only.
 * Swipe sideways on the picture to change channel, down to close.
 */
@Composable
fun TvScreen(state: AppState, radio: Radio, act: Actions, ui: TvUi) {
    val s = radio.station ?: return
    val he = LocalHebrew.current
    val queue = tvQueue(state, s)
    val idx = queue.indexOfFirst { it.id == s.id }
    fun step(d: Int) { tvStep(state, s, d)?.let { act.play(it) } }
    // sideways without full screen (a tablet, or full screen just closed) the picture still fills the window and the list is a drawer
    val big = ui.full || androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    var controls by remember { mutableStateOf(true) }
    var poke by remember { mutableIntStateOf(0) }
    var locked by remember { mutableStateOf(false) }
    // the channel list and the stream statistics live in AppState, so the keyboard's L and I reach them (W446)
    var stats by state::tvStats
    var drawer by state::tvDrawer
    // the controls come back whenever something happens (a new channel, a pause from the headphones, a failure), and fade only while a picture plays
    LaunchedEffect(radio.status, s.id) { controls = true }
    LaunchedEffect(controls, poke, radio.status, drawer, state.sheet == null) {
        if (controls && state.settings.tvAutoHide && radio.status == Radio.Status.LIVE && !drawer && state.sheet == null) { delay(3500); controls = false }
    }
    DisposableEffect(Unit) { onDispose { drawer = false; stats = false } }
    androidx.activity.compose.BackHandler(locked) { state.toast(if (he) "המסך נעול. לחיצה ארוכה על המנעול משחררת" else "Locked. Hold the lock to unlock") }
    if (ui.pip) {
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
            VideoView(radio, state, Modifier.fillMaxSize())
            SmallState(radio)
        }
        return
    }

    val density = LocalDensity.current
    val picture: @Composable (Modifier) -> Unit = { mod ->
        // the gesture handlers outlive a recomposition: they must see the current list and layout, not the ones they were made with
        val zap by rememberUpdatedState<(Int) -> Unit> { d -> step(d) }
        val now by rememberUpdatedState(ui)
        Box(mod.background(Color.Black).pointerInput(Unit) {
            var dx = 0f; var dy = 0f
            detectDragGestures(onDragStart = { dx = 0f; dy = 0f }, onDragEnd = {
                val lim = with(density) { 80.dp.toPx() }
                if (abs(dx) > lim && abs(dy) < lim) zap(if (dx < 0) 1 else -1) // left is forward in both languages, as on the site and as the ⏮ ⏭ buttons stand
                else if (dy > lim * 1.2f && abs(dx) < lim) { if (now.full) now.setFull(false) else now.close() }
            }) { _, d -> dx += d.x; dy += d.y }
        }.pointerInput(Unit) {
            detectTapGestures(onTap = { controls = !controls; poke++ }, onDoubleTap = { now.setFull(!now.full) })
        }) {
            VideoView(radio, state, Modifier.fillMaxSize())
            if (radio.audioOnly) Column(Modifier.fillMaxSize().background(LG.Night), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Art(state.library.nameOf(s), logoOf(s), 96.dp, wholeLogo = true); Spacer(Modifier.height(10.dp))
                Text(tr("האזנה בלבד. התמונה כבויה כדי לחסוך סוללה ונתונים", "Listening only. The picture is off to save battery and data"), style = T.Small, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 24.dp))
            }
            TvState(radio, onNext = if (queue.size > 1) ({ step(1) }) else null, onRetry = { radio.retry() })
            if (stats) StatsBox(radio, Modifier.align(Alignment.TopStart).padding(top = if (big) 64.dp else 52.dp, start = 10.dp))
            // a typed channel number, big over the picture (#tvNum)
            if (state.tvNumber.isNotEmpty()) Text(state.tvNumber, style = T.Title.copy(color = Color.White, fontSize = T.Title.fontSize * 2.6f, lineHeight = T.Title.fontSize * 2.6f,
                shadow = androidx.compose.ui.graphics.Shadow(Color.Black, blurRadius = 24f)), modifier = Modifier.align(Alignment.TopEnd).padding(top = if (big) 70.dp else 48.dp, end = 20.dp))
            AnimatedVisibility(controls && !locked && !(drawer && big), enter = fadeIn(tween(160)), exit = fadeOut(tween(240))) {
                TvControls(state, radio, s, ui, big, onPrev = { step(-1) }, onNext = { step(1) }, onMore = { state.sheet = tvMenu(state, radio, act, s, he, ui, onLock = { locked = true }, onStats = { stats = !stats }, statsOn = stats) }, onList = { drawer = !drawer })
            }
            // the ✕ stays when the other controls fade, as on the site
            if (!locked && (!controls || drawer && big)) Box(Modifier.align(Alignment.TopStart).then(if (big) Modifier.statusBarsPadding() else Modifier).padding(horizontal = 6.dp, vertical = 4.dp)) {
                IconBtn(Icon.Close, tr("סגירת הטלוויזיה", "Close TV"), ui.close, 40.dp, 22.dp, Color.Black.copy(alpha = .35f), Color.White) }
        }
    }

    // the channel list as a side drawer (the site's list button, or L on a keyboard)
    val channelDrawer: @Composable BoxScope.() -> Unit = {
        AnimatedVisibility(drawer, Modifier.align(Alignment.CenterEnd), enter = fadeIn(tween(160)), exit = fadeOut(tween(160))) {
            Column(Modifier.fillMaxHeight().width(340.dp).background(LG.Night).statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("ערוצים", "Channels"), style = T.NameBold, modifier = Modifier.weight(1f))
                    IconBtn(Icon.Close, tr("סגירת הרשימה", "Close the list"), { drawer = false }, 40.dp, 20.dp)
                }
                ChannelList(state, radio, act, s, queue, he, Modifier.weight(1f))
            }
        }
    }
    if (big) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            picture(Modifier.fillMaxSize())
            channelDrawer()
            if (locked) TouchLock(onUnlock = { locked = false })
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(LG.Night).statusBarsPadding()) {
        picture(Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        Row(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Art(state.library.nameOf(s), logoOf(s), 52.dp, wholeLogo = true)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(state.library.nameOf(s), style = T.NameBold.copy(fontSize = T.NameBold.fontSize * 1.15f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(tvSub(state, s, he), style = T.Sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (idx >= 0 && queue.size > 1) Text(tr("ערוץ ${idx + 1} מתוך ${queue.size}", "Channel ${idx + 1} of ${queue.size}"), style = T.Small)
            }
            val fav = state.library.isFavorite(s.id)
            IconBtn(if (fav) Icon.StarOn else Icon.Star, if (fav) tr("הסרה מהמועדפים", "Remove from favourites") else tr("הוספה למועדפים", "Add to favourites"),
                { toggleFav(state, s) }, tint = if (fav) LG.Accent else LG.Text)
        }
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(Modifier.padding(horizontal = LG.Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(tr("איכות", "Quality"), Icon.Sliders, { openQuality(state, radio, he) })
            Pill(tr("מסך מלא", "Full screen"), Icon.Full, { ui.setFull(true) })
            Pill(tr("תמונה בתוך תמונה", "Picture in picture"), Icon.Pip, ui.enterPip)
            if (radio.previous?.isTv == true) Pill(tr("הערוץ הקודם", "Previous channel"), Icon.Back, { radio.previous?.let { act.play(it) } })
            Pill(tr("מזעור", "Minimise"), Icon.Mini, { state.tvMini = true })
            val muted = radio.volume == 0f
            Pill(if (muted) tr("ביטול השתקה", "Unmute") else tr("השתקה", "Mute"), Icon.Volume, { toggleMute(state, radio) }, on = muted)
        }
        Spacer(Modifier.height(10.dp))
        val country = state.catalog.byA2[s.cc]
        SectionHead(if (country != null && queue.size > 1 && queue === state.tvStations[s.cc]) tr("ערוצים מ${state.countryName(country)}", "Channels from ${state.countryName(country)}") else tr("ערוצים", "Channels"))
        ChannelList(state, radio, act, s, queue, he, Modifier.fillMaxWidth().weight(1f))
        Spacer(Modifier.navigationBarsPadding())
    }
    channelDrawer()
    // over the whole screen: a child must not reach the list or the buttons under the picture either
    if (locked) TouchLock(onUnlock = { locked = false })
    }
}

@Composable
private fun TvControls(state: AppState, radio: Radio, s: Station, ui: TvUi, big: Boolean, onPrev: () -> Unit, onNext: () -> Unit, onMore: () -> Unit, onList: (() -> Unit)? = null) {
    Box(Modifier.fillMaxSize()) {
        // top: close, the channel, the live badge, more
        Row(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .85f), Color.Transparent)))
            .then(if (big) Modifier.statusBarsPadding() else Modifier).padding(horizontal = 6.dp, vertical = 4.dp).padding(bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icon.Close, tr("סגירת הטלוויזיה", "Close TV"), ui.close, 40.dp, 22.dp, tint = Color.White)
            IconBtn(Icon.Down, tr("מזעור לחלון צף", "Minimise to a floating window"), { if (ui.full) ui.setFull(false); state.tvMini = true }, 40.dp, 22.dp, tint = Color.White)
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(state.library.nameOf(s), style = T.NameBold.copy(color = Color.White), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (big) Text(tvSub(state, s, LocalHebrew.current), style = T.Sub.copy(color = Color(0xFFB9BFCE)), maxLines = 1)
            }
            if (radio.status == Radio.Status.LIVE || radio.status == Radio.Status.PAUSED) LiveBadge(state, radio)
            if (big && onList != null) IconBtn(Icon.List, tr("רשימת הערוצים", "Channel list"), onList, 40.dp, 22.dp, tint = Color.White)
            val fav = state.library.isFavorite(s.id)
            if (big) IconBtn(if (fav) Icon.StarOn else Icon.Star, if (fav) tr("הסרה מהמועדפים", "Remove from favourites") else tr("הוספה למועדפים", "Add to favourites"), { toggleFav(state, s) }, 40.dp, 22.dp, tint = if (fav) LG.Accent else Color.White)
            IconBtn(Icon.More, tr("עוד פעולות", "More"), onMore, 40.dp, 22.dp, tint = Color.White)
        }
        // centre: previous, play/pause, next (media order whatever the language); not over a loading or error message
        val quiet = radio.status == Radio.Status.LIVE || radio.status == Radio.Status.PAUSED
        if (quiet) androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr) {
            Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                IconBtn(Icon.Prev, tr("הערוץ הקודם ברשימה", "Previous channel"), onPrev, 52.dp, 28.dp, Color.Black.copy(alpha = .45f), Color.White)
                val playing = radio.status == Radio.Status.LIVE || radio.status == Radio.Status.CONNECTING || radio.status == Radio.Status.RETRY
                IconBtn(if (playing) Icon.Pause else Icon.Play, if (playing) tr("השהיה", "Pause") else tr("ניגון", "Play"), { radio.toggle() }, 64.dp, 32.dp, Color.Black.copy(alpha = .45f), Color.White)
                IconBtn(Icon.Next, tr("הערוץ הבא ברשימה", "Next channel"), onNext, 52.dp, 28.dp, Color.Black.copy(alpha = .45f), Color.White)
            }
        }
        if (quiet) Row(Modifier.align(Alignment.BottomEnd).then(if (big) Modifier.navigationBarsPadding() else Modifier).padding(6.dp)) {
            val muted = radio.volume == 0f
            IconBtn(Icon.Volume, if (muted) tr("ביטול השתקה", "Unmute") else tr("השתקה", "Mute"), { toggleMute(state, radio) }, 40.dp, 22.dp, tint = if (muted) LG.OnAir else Color.White)
            IconBtn(Icon.Sliders, tr("איכות התמונה", "Picture quality"), { openQuality(state, radio, state.hebrew) }, 40.dp, 22.dp, tint = Color.White)
            IconBtn(Icon.Pip, tr("תמונה בתוך תמונה", "Picture in picture"), ui.enterPip, 40.dp, 22.dp, tint = Color.White)
            IconBtn(if (ui.full) Icon.Mini else Icon.Full, if (ui.full) tr("יציאה ממסך מלא", "Exit full screen") else tr("מסך מלא", "Full screen"), { ui.setFull(!ui.full) }, 40.dp, 22.dp, tint = Color.White)
        }
    }
}

/** The numbered channel list with "חיפוש ערוץ" (dictionary-aware), the current one in view; failed ones dimmed; at most 400 rows. */
@Composable
private fun ChannelList(state: AppState, radio: Radio, act: Actions, s: Station, queue: List<Station>, he: Boolean, modifier: Modifier) {
    var q by remember { mutableStateOf("") }
    // the categories in this list, to show one of them; "" = all. The numbers stay the channel's place in the whole list
    val cats = remember(queue) { com.office212.liveglobe.data.Groups.sections(queue).map { it.key } }
    var cat by remember(queue) { mutableStateOf("") }
    val shown = remember(queue, q, cat) {
        // the dictionary's nicknames count too: "ערוץ 11" finds כאן 11
        val known = com.office212.liveglobe.data.Search.aliases(state.catalog, q, "tv").map { it.id }.toSet()
        channelRows(queue, q, known, { cat.isEmpty() || cat.endsWith(":" + com.office212.liveglobe.data.Groups.of(it)) }) { state.library.aliases[it.id] }
    }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(s.id) { val i = shown.indexOfFirst { it.second.id == s.id }; if (i > 2 && q.isBlank()) list.scrollToItem(i - 2) }
    Column(modifier) {
        if (queue.size > 8) Field(q, { q = it }, tr("חיפוש ערוץ", "Find a channel"))
        if (cats.size > 1) EdgeFadeLazyRow(Modifier.padding(bottom = 6.dp), contentPadding = PaddingValues(horizontal = LG.Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { QChip(tr("הכול", "All"), { cat = "" }, on = cat.isEmpty()) }
            items(cats) { k -> QChip(com.office212.liveglobe.data.Groups.name(k, he), { cat = if (cat == k) "" else k }, on = cat == k) }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f), state = list, contentPadding = PaddingValues(bottom = 12.dp)) {
            items(shown, key = { it.second.id }) { (n, c) ->
                Row(Modifier.graphicsLayer { alpha = if (c.id in state.deadNow && c.id != s.id) .38f else 1f }.longPressItem(state, act, c, queue), verticalAlignment = Alignment.CenterVertically) {
                    Text("$n", style = T.Small.copy(textAlign = TextAlign.Center), modifier = Modifier.width(34.dp))
                    Box(Modifier.weight(1f)) { TvRow(state, c, radio.station?.id == c.id, radio.status == Radio.Status.LIVE, he) { act.play(c, queue) } }
                }
            }
            if (shown.isEmpty()) item { EmptyNote(tr("אין ערוץ כזה ברשימה", "No such channel in the list")) }
        }
    }
}

/** The rows of the channel list: numbered by their place in the queue, filtered by name (dictionary name, broadcast name or your own), at most 400. */
fun channelRows(queue: List<Station>, q: String, known: Set<String> = emptySet(), keep: (Station) -> Boolean = { true }, alias: (Station) -> String? = { null }): List<Pair<Int, Station>> {
    val t = q.trim(); val out = ArrayList<Pair<Int, Station>>(); val score = com.office212.liveglobe.data.Search.scorer(t)
    for ((i, c) in queue.withIndex()) {
        if ((t.isEmpty() || c.name.contains(t, true) || c.canon in known || score(c, alias(c)) > 0) && keep(c)) out += i + 1 to c
        if (out.size == 400) break
    }
    return out
}

fun toggleMute(state: AppState, radio: Radio) {
    if (radio.volume > 0f) { muteMemo = radio.volume; radio.changeVolume(0f); state.toast(if (state.hebrew) "מושתק" else "Muted") }
    else { radio.changeVolume(muteMemo.coerceAtLeast(.1f)); state.toast(if (state.hebrew) "הקול חזר" else "Sound on") }
}
private var muteMemo = 1f

/**
 * The floating TV window (the site's mini player): over the app, in a corner, above the bar.
 * Drag it to any of the four corners (remembered); tap to open the TV again; ✕ closes. Three sizes.
 */
@Composable
fun FloatingTv(state: AppState, radio: Radio, act: Actions, ui: TvUi) {
    val st = state.settings
    val w = floatingTvWidth(st.miniSize)
    val density = LocalDensity.current
    val open = tr("הגדלת הנגן", "Open the TV")
    var drag by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl
    // over the bare globe the bottom belongs to the country's name and its buttons: there the window sits under the top bar, across from the globe's tools
    val home = state.pages.isEmpty() && !state.feedOpen
    BoxWithConstraints(Modifier.fillMaxSize().navigationBarsPadding().statusBarsPadding().padding(start = 10.dp, end = 10.dp, top = 60.dp, bottom = 138.dp)) {
        val corner = if (home) (if (rtl) "tr" else "tl") else st.miniCorner
        // left and right are the screen's own, in Hebrew and in English, as on the site (and a backup from there lands in the same corner)
        val align = when (corner) { "tl" -> AbsoluteAlignment.TopLeft; "tr" -> AbsoluteAlignment.TopRight; "br" -> AbsoluteAlignment.BottomRight; else -> AbsoluteAlignment.BottomLeft }
        val maxW = with(density) { this@BoxWithConstraints.maxWidth.toPx() }; val maxH = with(density) { this@BoxWithConstraints.maxHeight.toPx() }
        // the gesture sits outside the moving layer: inside it, its own movement would be subtracted and the window would trail the finger
        Box(Modifier.align(align)
            .pointerInput(corner, home, w, maxW, maxH) {
                detectDragGestures(onDragCancel = { drag = androidx.compose.ui.geometry.Offset.Zero }, onDragEnd = {
                    if (!home) st.miniCorner = cornerAfter(corner, drag.x, drag.y, w.toPx(), maxW, maxH); drag = androidx.compose.ui.geometry.Offset.Zero
                }) { ch, d -> ch.consume(); drag += d }
            }
            .graphicsLayer { translationX = drag.x; translationY = drag.y }
            .width(w).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp)).background(Color.Black).border(1.dp, LG.Line, RoundedCornerShape(10.dp))) {
            VideoView(radio, state, Modifier.fillMaxSize())
            SmallState(radio)
            Box(Modifier.fillMaxSize().semantics { contentDescription = open }.pointerInput(Unit) { detectTapGestures(onTap = { state.tvMini = false }) })
            Row(Modifier.align(Alignment.TopEnd)) {
                IconBtn(Icon.Sliders, tr("גודל החלון", "Window size"), { state.sheet = miniSizeSheet(state, state.hebrew) }, 40.dp, 18.dp, Color.Black.copy(alpha = .55f), Color.White)
                IconBtn(Icon.Close, tr("סגירת הטלוויזיה", "Close TV"), ui.close, 40.dp, 18.dp, Color.Black.copy(alpha = .55f), Color.White)
            }
        }
    }
}

fun floatingTvWidth(size: String) = when (size) { "s" -> 168.dp; "l" -> 300.dp; else -> 228.dp }

/** The nearest corner to where the floating window (16:9, [w] wide) was let go, inside a [maxW] × [maxH] area. */
fun cornerAfter(from: String, dx: Float, dy: Float, w: Float, maxW: Float, maxH: Float): String {
    val h = w * 9 / 16
    val cx = (if (from.endsWith("l")) 0f else maxW - w) + dx + w / 2
    val cy = (if (from.startsWith("t")) 0f else maxH - h) + dy + h / 2
    return (if (cy < maxH / 2) "t" else "b") + (if (cx < maxW / 2) "l" else "r")
}

/** Picture-in-picture and the floating window: what is happening, in a line, when there is no picture yet or no more. */
@Composable
private fun SmallState(radio: Radio) {
    val text = when (radio.status) {
        Radio.Status.CONNECTING, Radio.Status.RETRY -> ""
        Radio.Status.BLOCKED -> tr("הערוץ חסום באזור הזה", "Blocked in this region")
        Radio.Status.DEAD -> tr("הערוץ לא משדר כרגע", "Not broadcasting right now")
        else -> return
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (text.isEmpty()) .35f else .7f)), contentAlignment = Alignment.Center) {
        if (text.isEmpty()) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        else Text(text, style = T.Sub.copy(color = Color.White), textAlign = TextAlign.Center, modifier = Modifier.padding(8.dp))
    }
}

fun miniSizeSheet(state: AppState, he: Boolean): SheetSpec {
    val st = state.settings
    return SheetSpec(if (he) "גודל הנגן הממוזער" else "Mini player size", listOf("s" to (if (he) "קטן" else "Small"), "m" to (if (he) "בינוני" else "Medium"), "l" to (if (he) "גדול" else "Large"))
        .map { (k, n) -> SheetItem(n, if (st.miniSize == k) Icon.Check else null, on = st.miniSize == k) { st.miniSize = k } })
}

/**
 * How far playback is behind the place a live stream normally plays from (the site compares with hls.liveSyncPosition). Not behind the
 * broadcast itself: a healthy HLS channel with 10-second segments already sits 30 seconds behind that, and would never be "live".
 */
fun behindLive(defaultPositionMs: Long, positionMs: Long): Boolean = defaultPositionMs != C.TIME_UNSET && defaultPositionMs - positionMs > 25_000

/** "חי" while at the live edge; after a pause, a button back to the live broadcast. Paused: a tap plays on. */
@Composable
private fun LiveBadge(state: AppState, radio: Radio) {
    var behind by remember(radio.station?.id) { mutableStateOf(false) }
    LaunchedEffect(radio.station?.id) {
        val win = androidx.media3.common.Timeline.Window()
        while (true) {
            val c = radio.controller
            behind = c != null && !c.currentTimeline.isEmpty && c.currentTimeline.getWindow(c.currentMediaItemIndex, win).isLive && behindLive(win.defaultPositionMs, c.currentPosition)
            delay(1500)
        }
    }
    Row(Modifier.clip(RoundedCornerShape(4.dp)).background(if (behind) Color.White.copy(alpha = .16f) else LG.OnAir)
        .press({ if (behind) { radio.goLive(); state.toast(if (state.hebrew) "חזרנו לשידור החי" else "Back to live") } else if (radio.status == Radio.Status.PAUSED) radio.toggle() },
            shape = RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (behind) tr("חזרה לשידור החי", "Back to live") else tr("חי", "LIVE"), style = T.Sub.copy(color = Color.White, fontSize = T.Sub.fontSize * 0.95f))
    }
}

/** Loading, reconnecting, and the clear message when a channel is dead or locked to its own region. */
@Composable
private fun TvState(radio: Radio, onNext: (() -> Unit)?, onRetry: () -> Unit) {
    val st = radio.status
    if (st != Radio.Status.CONNECTING && st != Radio.Status.RETRY && st != Radio.Status.DEAD && st != Radio.Status.BLOCKED) return
    Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (st == Radio.Status.CONNECTING) .35f else .7f)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        when (st) {
            Radio.Status.CONNECTING -> { CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(10.dp)); Text(radio.note ?: tr("מתחבר לשידור…", "Connecting…"), style = T.Body.copy(color = Color.White), textAlign = TextAlign.Center) }
            Radio.Status.RETRY -> {
                CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(34.dp)); Spacer(Modifier.height(10.dp))
                Text(tr("השידור נקטע, מתחבר מחדש (${radio.attempt})…", "Connection dropped, reconnecting (${radio.attempt})…"), style = T.Body.copy(color = Color.White), textAlign = TextAlign.Center)
            }
            else -> {
                Text(if (st == Radio.Status.BLOCKED) tr("הערוץ חוסם צפייה מחוץ לאזור השידור שלו. מכאן אי אפשר לצפות בו.", "This channel blocks viewers outside its own region. It can't be watched from here.")
                    else tr("הערוץ לא משדר כרגע. ניסינו את כל הכתובות שיש לנו בשבילו.", "This channel is not broadcasting right now. We tried every address we have for it."),
                    style = T.Body.copy(color = Color.White), textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (onNext != null) Btn(tr("לערוץ הבא", "Next channel"), onNext, primary = true)
                    Btn(tr("לנסות שוב", "Try again"), onRetry, primary = onNext == null, onDark = true)
                }
            }
        }
    }
}

@Composable
private fun StatsBox(radio: Radio, modifier: Modifier) {
    var text by remember { mutableStateOf("") }
    val he = LocalHebrew.current
    LaunchedEffect(Unit) {
        while (true) {
            val c = radio.controller
            if (c != null) {
                val v = c.videoSize
                val e = radio.engine()
                val f = radio.tracks.groups.firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }?.let { g -> (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it) } }
                text = listOf(
                    (if (he) "רזולוציה: " else "Resolution: ") + "${v.width}×${v.height}",
                    f?.bitrate?.takeIf { it > 0 }?.let { (if (he) "קצב: " else "Bitrate: ") + "${it / 1000} kbps" } ?: "",
                    (if (he) "מאגר: " else "Buffer: ") + "%.1f".format(c.totalBufferedDuration / 1000f) + (if (he) " שנ׳" else " s"),
                    f?.codecs?.let { (if (he) "קידוד: " else "Codec: ") + it } ?: "",
                    // tvplus.js: dropped frames, latency behind the live edge, and which player plays it
                    e?.takeIf { it.frames > 0 }?.let { (if (he) "פריימים שנפלו: " else "Dropped frames: ") + "${it.dropped}/${it.frames}" } ?: "",
                    c.currentLiveOffset.takeIf { it != C.TIME_UNSET && it >= 0 }?.let { (if (he) "השהיה מהשידור: " else "Latency: ") + "%.1f".format(it / 1000f) + (if (he) " שנ׳" else " s") } ?: "",
                    e?.let { (if (he) "נגן: " else "Player: ") + "ExoPlayer · " + (if (it.hls) "HLS" else if (he) "זרם רציף" else "progressive") } ?: "",
                ).filter { it.isNotEmpty() }.joinToString("\n")
            }
            delay(1000)
        }
    }
    Text(text, style = T.Sub.copy(color = Color(0xFF9EF0A8)), modifier = modifier.clip(RoundedCornerShape(6.dp)).background(Color.Black.copy(alpha = .75f)).padding(8.dp))
}

/** Touch lock: every touch is swallowed until the lock is held for 1.1 seconds, long enough that a stray palm does not open it. */
@Composable
private fun TouchLock(onUnlock: () -> Unit) {
    val scope = rememberCoroutineScope()
    val label = tr("לחיצה ארוכה לשחרור הנעילה", "Hold to unlock")
    Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures {} }.statusBarsPadding(), contentAlignment = Alignment.TopEnd) {
        Box(Modifier.padding(12.dp).size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = .6f)).semantics { contentDescription = label }
            .pointerInput(Unit) { detectTapGestures(onPress = { val held = scope.launch { delay(1100); onUnlock() }; tryAwaitRelease(); held.cancel() }) }, contentAlignment = Alignment.Center) { Ico(Icon.Lock, Color.White, 24.dp) }
    }
}

/** A channel in list mode: 16:9 art, as the site's TV list rows. */
@Composable
fun TvRow(state: AppState, c: Station, playing: Boolean, live: Boolean, he: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(LG.Radius)).background(if (playing) LG.Surface else Color.Transparent)
        .press(onClick, state.library.nameOf(c), scaleTo = 0.985f).padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box { TvArt(c, 86.dp, playing); if (playing) LiveBars(live, Modifier.align(Alignment.BottomStart).padding(4.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(state.library.nameOf(c), style = T.Name.copy(color = if (playing) LG.Accent else LG.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tvSub(state, c, he), style = T.Sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** 16:9 channel art: the logo contained on a tinted gradient, as `.card.tv .art img` on the site; the quality badge on top. */
@Composable
fun TvArt(c: Station, width: androidx.compose.ui.unit.Dp, on: Boolean = false) {
    val hue = ((c.name.hashCode() and 0xffff) % 360).toFloat()
    Box(Modifier.size(width, width * 9f / 16f).clip(RoundedCornerShape(LG.Radius))
        .background(Brush.linearGradient(listOf(Color.hsl(hue, .22f, .24f), Color.hsl((hue + 40) % 360, .26f, .12f))))
        .border(if (on) 3.dp else 1.dp, if (on) LG.Accent else LG.ArtRing, RoundedCornerShape(LG.Radius)), contentAlignment = Alignment.Center) {
        val logo = logoOf(c)
        var failed by remember(logo) { mutableStateOf(false) }
        if (logo.isEmpty() || failed) Text(initials(c.name), style = T.Title.copy(fontSize = T.Title.fontSize * (width.value / 160f), color = Color.White.copy(alpha = .92f)))
        else coil.compose.AsyncImage(model = logo, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Fit, onError = { failed = true },
            modifier = Modifier.fillMaxSize().padding(horizontal = width * 0.16f, vertical = width * 0.07f))
        if (c.quality.isNotEmpty() && width >= 120.dp) Text(c.quality, style = T.Sub.copy(color = Color.White, fontSize = T.Sub.fontSize * .85f),
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xC7070A12)).padding(horizontal = 6.dp, vertical = 1.dp))
    }
}

/** A 16:9 TV card for horizontal rows (`.card.tv`). */
@Composable
fun TvCard(state: AppState, c: Station, playing: Boolean, he: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(200.dp).press(onClick, state.library.nameOf(c))) {
        TvArt(c, 200.dp, playing)
        Spacer(Modifier.height(8.dp))
        Text(state.library.nameOf(c), style = T.Chip.copy(color = if (playing) LG.Accent else LG.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(tvSub(state, c, he), style = T.Sub.copy(fontSize = T.Sub.fontSize * .92f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** One rung of the stream's quality ladder: where it is in the track groups, and what it is. */
class Rung(val group: Int, val track: Int, val height: Int, val bitrate: Int) {
    val label get() = "${height}p"
}
/** the size a person chose and the channel it was for */
data class QualityPick(val station: String, val height: Int, val bitrate: Int)

/** Every picture level the stream offers and this phone can show, best first (the site lists hls.levels). */
fun ladder(tracks: androidx.media3.common.Tracks): List<Rung> =
    tracks.groups.withIndex().filter { it.value.type == C.TRACK_TYPE_VIDEO }
        .flatMap { (gi, g) -> (0 until g.length).filter { g.isTrackSupported(it) }.map { t -> g.getTrackFormat(t).let { Rung(gi, t, it.height, maxOf(it.bitrate, 0)) } } }
        .filter { it.height > 0 }.distinctBy { it.height to it.bitrate }.sortedWith(compareByDescending<Rung> { it.height }.thenByDescending { it.bitrate })

/** The rung a choice means on this ladder: the same one, or on a backup address the same picture size. */
fun rungFor(ladder: List<Rung>, pick: QualityPick): Rung? = ladder.firstOrNull { it.height == pick.height && it.bitrate == pick.bitrate } ?: ladder.firstOrNull { it.height == pick.height }

/** The rung held by hand now; null = automatic. A choice left over from another stream's tracks holds nothing. */
private fun heldRung(radio: Radio): Rung? {
    val o = radio.controller?.trackSelectionParameters?.overrides?.values?.filter { it.type == C.TRACK_TYPE_VIDEO } ?: return null
    return ladder(radio.tracks).firstOrNull { r -> o.any { it.mediaTrackGroup == radio.tracks.groups[r.group].mediaTrackGroup && r.track in it.trackIndices } }
}

/** After a reconnect, a backup address or a change of channel the track groups are new: put the choice back, or let go of the old channel's. */
private fun keepQuality(state: AppState, radio: Radio) {
    val c = radio.controller ?: return
    if (radio.audioOnly || state.tvStepDown) return
    val levels = ladder(radio.tracks); if (levels.isEmpty()) return
    val want = state.tvPick?.takeIf { it.station == radio.station?.id }?.let { rungFor(levels, it) }
    val held = heldRung(radio)
    if (want == null) { if (c.trackSelectionParameters.overrides.keys.any { it.type == C.TRACK_TYPE_VIDEO }) radio.selectVideo(null) }
    else if (held == null || held.group != want.group || held.track != want.track) radio.selectVideo(want.group, want.track)
}

/** The quality sheet: automatic, then the stream's real levels with their bit rates; a stream with one level says so instead. */
fun openQuality(state: AppState, radio: Radio, he: Boolean) {
    val levels = ladder(radio.tracks)
    if (levels.size < 2) { state.toast(if (he) "לשידור הזה יש רמת איכות אחת" else "This stream has a single quality"); return }
    state.sheet = qualitySheet(levels, heldRung(radio), radio.videoSize.height, he) { r ->
        state.tvPick = r?.let { QualityPick(radio.station?.id ?: "", it.height, it.bitrate) }
        if (r == null) radio.selectVideo(null) else radio.selectVideo(r.group, r.track)
        state.toast(if (r == null) (if (he) "איכות אוטומטית" else "Automatic quality") else (if (he) "האיכות הוחלפה" else "Quality changed"))
    }
}
fun qualitySheet(levels: List<Rung>, held: Rung?, nowPlaying: Int, he: Boolean, pick: (Rung?) -> Unit): SheetSpec =
    SheetSpec(if (he) "איכות התמונה" else "Picture quality", listOf(
        SheetItem(if (he) "אוטומטית" else "Automatic", if (held == null) Icon.Check else null, (if (he) "לפי מהירות החיבור" else "By connection speed") + (if (held == null && nowPlaying > 0) " · ${nowPlaying}p" else ""), on = held == null) { pick(null) }) +
        levels.map { r -> val on = held != null && held.group == r.group && held.track == r.track
            SheetItem(r.label, if (on) Icon.Check else null, if (r.bitrate > 0) "${Math.round(r.bitrate / 1000f)} kbps" else "", on = on) { pick(r) } })

/** Other streams of this channel, from its country's list and the world list, up to 12 (tvplus.js altSheet). */
fun altSheet(state: AppState, act: Actions, s: Station, he: Boolean) {
    kotlinx.coroutines.MainScope().launch {
        val list = try { state.busy { state.tv.sources(state.catalog, s) } } catch (e: java.io.IOException) { emptyList() }
        if (list.isEmpty()) { state.toast(if (he) "לא נמצאו מקורות נוספים לערוץ" else "No other sources for this channel"); return@launch }
        val urls = listOf(s.url) + list.map { it.url }
        state.sheet = SheetSpec(if (he) "מקורות חלופיים" else "Other sources", list.take(12).mapIndexed { i, a ->
            SheetItem((if (he) "מקור ${i + 1}" else "Source ${i + 1}") + (if (a.quality.isNotEmpty()) " · ${a.quality}" else ""), Icon.Play, if (a.geoBlocked) (if (he) "מוגבל לפי אזור" else "Region-locked") else "") {
                act.play(s.copy(url = a.url, quality = a.quality, geoBlocked = a.geoBlocked, alts = urls.filter { it != a.url }.take(4))) } })
    }
}

/**
 * "האזנה בלבד": the site drops the stream to its smallest picture. Here too, before the picture is switched off: in most channels
 * sound and picture arrive together, and what was chosen last is what keeps downloading.
 */
private fun audioOnly(state: AppState, radio: Radio, on: Boolean) {
    if (!on) { radio.listenOnly(false); return }
    val low = ladder(radio.tracks).takeIf { it.size > 1 }?.last()
    if (low == null) { radio.listenOnly(true); return }
    val id = radio.station?.id
    state.tvStepDown = true
    radio.selectVideo(low.group, low.track)
    kotlinx.coroutines.MainScope().launch { delay(700); state.tvStepDown = false; if (radio.station?.id == id) radio.listenOnly(true) }
}

private fun trackSheet(radio: Radio, he: Boolean, type: Int, title: String, offLabel: String?, pick: (Int?, Int) -> Unit): SheetSpec {
    val groups = radio.tracks.groups
    val items = ArrayList<SheetItem>()
    val none = groups.none { it.type == type && it.isSelected }
    if (offLabel != null) items += SheetItem(offLabel, if (none) Icon.Check else null, on = none) { pick(null, 0) }
    groups.withIndex().filter { it.value.type == type }.forEach { (gi, g) ->
        for (ti in 0 until g.length) {
            val f = g.getTrackFormat(ti)
            val name = f.label ?: f.language?.let { java.util.Locale(it).getDisplayLanguage(java.util.Locale(if (he) "iw" else "en")) } ?: (if (he) "רצועה ${items.size + 1}" else "Track ${items.size + 1}")
            val sel = g.isTrackSelected(ti)
            items += SheetItem(name, if (sel) Icon.Check else null, f.language ?: "", on = sel) { pick(gi, ti) }
        }
    }
    return SheetSpec(title, items)
}

private val FITS = listOf("contain" to ("התאמה למסך" to "Fit the screen"), "cover" to ("מילוי המסך" to "Fill the screen"), "fill" to ("מתיחה" to "Stretch"))

/** Everything else the site's TV menu has. */
fun tvMenu(state: AppState, radio: Radio, act: Actions, s: Station, he: Boolean, ui: TvUi, onLock: () -> Unit, onStats: () -> Unit, statsOn: Boolean): SheetSpec {
    fun l(h: String, e: String) = if (he) h else e
    val st = state.settings
    val audioN = radio.tracks.groups.count { it.type == C.TRACK_TYPE_AUDIO }.let { n -> radio.tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }.sumOf { it.length } }
    val textN = radio.tracks.groups.filter { it.type == C.TRACK_TYPE_TEXT }.sumOf { it.length }
    return SheetSpec(state.library.nameOf(s), listOf(
        SheetItem(l("איכות התמונה", "Picture quality"), Icon.Sliders) { openQuality(state, radio, he) },
        SheetItem(l("רצועת שמע", "Audio track"), Icon.Volume, if (audioN > 1) "$audioN" else "") {
            if (audioN < 2) state.toast(l("לשידור הזה יש רצועת שמע אחת", "This stream has one audio track"))
            else state.sheet = trackSheet(radio, he, C.TRACK_TYPE_AUDIO, l("רצועת שמע", "Audio track"), null) { g, t -> radio.selectAudio(g, t) }
        },
        SheetItem(l("כתוביות", "Subtitles"), Icon.List, if (textN > 0) "$textN" else "") {
            if (textN == 0) state.toast(l("לשידור הזה אין כתוביות", "This stream has no subtitles"))
            else state.sheet = trackSheet(radio, he, C.TRACK_TYPE_TEXT, l("כתוביות", "Subtitles"), l("בלי כתוביות", "No subtitles")) { g, t -> radio.selectText(g, t) }
        },
        SheetItem(l("יחס תמונה: ", "Aspect: ") + FITS.first { it.first == st.tvFit }.second.let { if (he) it.first else it.second }, Icon.Full) {
            state.sheet = SheetSpec(l("יחס תמונה", "Aspect"), FITS.map { (k, n) -> SheetItem(if (he) n.first else n.second, if (k == st.tvFit) Icon.Check else null, on = k == st.tvFit) { st.tvFit = k } })
        },
        SheetItem(l("כוונוני תמונה", "Picture adjustments"), Icon.Gear) { state.sheet = pictureSheet(state, he) },
        SheetItem(l("צילום מסך", "Screenshot"), Icon.Camera, run = ui.screenshot),
        SheetItem(l("חזרה לשידור החי", "Back to live"), Icon.Clock) { radio.goLive(); state.toast(l("חזרנו לשידור החי", "Back to live")) },
        SheetItem(l("חזרה לערוץ הקודם", "Back to the previous channel"), Icon.Back) { lastChannel(state, radio) { act.play(it) } },
        SheetItem(l("מקורות חלופיים לערוץ", "Other sources for this channel"), Icon.Similar) { altSheet(state, act, s, he) },
        SheetItem(l("האזנה בלבד", "Listen only"), Icon.Wave, on = radio.audioOnly) { audioOnly(state, radio, !radio.audioOnly) },
        SheetItem(l("נעילת מסך נגד נגיעות", "Lock against touches"), Icon.Lock) { onLock(); state.toast(l("המסך נעול. לחיצה ארוכה על המנעול משחררת", "Locked. Hold the lock to unlock")) },
        SheetItem(l("סטטיסטיקות שידור", "Stream statistics"), Icon.Chart, on = statsOn, run = onStats),
        SheetItem(l("מולטי־מסך", "Multi-view"), Icon.Grid) { state.multiView.clear(); state.multiView.add(s); state.multiPool = tvQueue(state, s); state.multiOpen = true },
        SheetItem(l("שידור למסך אחר", "Cast to a screen"), Icon.Cast) { castScreen(state) },
        SheetItem(l("גודל הנגן הממוזער", "Mini player size"), Icon.Mini) { state.sheet = miniSizeSheet(state, he) },
        SheetItem(l("טיימר שינה", "Sleep timer"), Icon.Moon) { state.sheet = sleepSheet(state, he) },
        SheetItem(l("שיתוף הערוץ", "Share this channel"), Icon.Share) { act.share(s) },
        SheetItem(l("עוד פעולות", "More actions"), Icon.More) { state.sheet = itemSheet(state, act, s, he, tvQueue(state, s)) },
    ))
}

fun pictureSheet(state: AppState, he: Boolean): SheetSpec {
    val st = state.settings
    fun l(h: String, e: String) = if (he) h else e
    return SheetSpec(l("כוונוני תמונה", "Picture adjustments"), listOf(
        SheetItem(l("מצב לילה: תמונה חמה ועמומה", "Night mode: warm and dim"), Icon.Moon, on = st.tvNight) { st.tvNight = !st.tvNight },
        SheetItem(l("איפוס הכוונונים", "Reset"), Icon.Close) { st.tvBright = 1f; st.tvContrast = 1f; st.tvSat = 1f; st.tvNight = false },
    ), extra = {
        for ((label, get, set) in listOf(
            Triple(l("בהירות", "Brightness"), { st.tvBright }, { v: Float -> st.tvBright = v }),
            Triple(l("ניגודיות", "Contrast"), { st.tvContrast }, { v: Float -> st.tvContrast = v }),
            Triple(l("רוויית צבע", "Saturation"), { st.tvSat }, { v: Float -> st.tvSat = v }),
        )) Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = T.Body, modifier = Modifier.width(96.dp))
            LgSlider(get(), { set(it) }, 0.5f..1.6f, Modifier.weight(1f))
        }
    })
}

/**
 * "שידור למסך אחר": the phone's own cast screen (Smart View / Cast in quick settings), which mirrors the app to a TV.
 * Sending the stream itself to a Chromecast needs Google's Cast library; that is the owner's call (see the report).
 */
fun castScreen(state: AppState) {
    val ctx = state.ctx
    val tries = listOf(android.content.Intent("android.settings.CAST_SETTINGS"), android.content.Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS))
    for (i in tries) if (runCatching { ctx.startActivity(i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
    state.toast(if (state.hebrew) "השידור למסך אחר לא זמין במכשיר הזה" else "Casting isn't available on this phone")
}
