package com.office212.liveglobe.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon as MIcon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Browse

/** Press feedback like the site's `.btn:active { transform: scale(.97) }`, plus a ripple. */
@Composable
fun Modifier.press(onClick: () -> Unit, desc: String? = null, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(LG.Radius), scaleTo: Float = 0.97f): Modifier {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) scaleTo else 1f, tween(120), label = "press")
    val view = androidx.compose.ui.platform.LocalView.current
    return this.tvFocus(shape).scale(s).clip(shape)
        .clickable(interactionSource = src, indication = ripple(color = LG.Text), onClick = { hapticTap(view); onClick() })
        .then(if (desc != null) Modifier.semantics { contentDescription = desc; role = Role.Button } else Modifier)
}

@Composable
fun Ico(v: ImageVector, tint: Color = LG.Text, size: Dp = 24.dp, mirrorInLtr: Boolean = false) {
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    MIcon(v, null, tint = tint, modifier = Modifier.size(size).graphicsLayer { if (mirrorInLtr && ltr) scaleX = -1f })
}

/** `.icon-btn`: a bare 44dp round button. `bg` gives the globe-tool look (raised at 82%). */
@Composable
fun IconBtn(v: ImageVector, desc: String, onClick: () -> Unit, size: Dp = 44.dp, iconSize: Dp = 24.dp, bg: Color = Color.Transparent, tint: Color = LG.Text, mirrorInLtr: Boolean = false, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(bg).press(onClick, desc, CircleShape, 0.92f), contentAlignment = Alignment.Center) {
        Ico(v, tint, iconSize, mirrorInLtr)
    }
}

/**
 * One title that never loses letters: it shrinks in small steps (down to [min] of its size) until it fits its lines with no
 * word broken. Hidden for the frame or two it takes, so nothing is seen jumping.
 */
@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, maxLines: Int = 1, min: Float = .55f) {
    var k by remember(text, style.fontSize) { mutableFloatStateOf(1f) }
    var ready by remember(text, style.fontSize) { mutableStateOf(false) }
    Text(text, style = style.copy(fontSize = style.fontSize * k, lineHeight = style.lineHeight * k), maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { l ->
            val last = l.lineCount - 1
            val cut = l.multiParagraph.didExceedMaxLines || l.isLineEllipsized(last) || (0 until last).any { i -> val e = l.getLineEnd(i); e in 1 until text.length && text[e - 1].isLetter() && text[e].isLetter() }
            if (cut && k > min) k = (k - .07f).coerceAtLeast(min) else ready = true
        })
}

/** A sideways tools row: it fades at the edge where more is hidden, so a cut button reads as "there is more". */
@Composable
fun Modifier.sideScroll(state: androidx.compose.foundation.ScrollState = androidx.compose.foundation.rememberScrollState()): Modifier =
    edgeFade(state.canScrollBackward, state.canScrollForward).then(Modifier.horizontalScroll(state))

/** What the floating TV window covers at the bottom of a page: lists end with this much room, so their last rows scroll clear of it. */
val LocalFloatPad = compositionLocalOf { 0.dp }

/** `.btn-primary` and `.btn-ghost`: 46dp, radius 8, bold 16. [onDark]: over video, where the theme's own text colour may be dark. */
@Composable
fun Btn(text: String, onClick: () -> Unit, primary: Boolean = true, icon: ImageVector? = null, modifier: Modifier = Modifier, onDark: Boolean = false, side: Dp = 20.dp) {
    val ghost = if (onDark) Color.White else LG.Text
    val bg = if (primary) LG.Accent else ghost.copy(alpha = if (onDark) 0.2f else 0.14f)
    val fg = if (primary) LG.AccentInk else ghost
    Row(modifier.heightIn(min = 46.dp).clip(RoundedCornerShape(LG.Radius)).background(bg).press(onClick).padding(horizontal = side, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (icon != null) { Ico(icon, fg, 20.dp); Spacer(Modifier.width(8.dp)) }
        Text(text, style = T.Button, color = fg, maxLines = 2)
    }
}

/** `.qchip`: 36dp pill on surface with a line border; selected = amber outline and text. */
@Composable
fun QChip(text: String, onClick: () -> Unit, on: Boolean = false, lead: @Composable (() -> Unit)? = null, desc: String? = null) {
    Row(Modifier.heightIn(min = 38.dp).clip(CircleShape).background(LG.Surface).border(1.dp, if (on) LG.Accent else LG.Line, CircleShape)
        .press(onClick, desc, CircleShape).padding(start = if (lead != null) 4.dp else 14.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (lead != null) { lead(); Spacer(Modifier.width(8.dp)) }
        Text(text, style = T.Chip, color = if (on) LG.Accent else LG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** 6543 → "6,543", as the site's num() */
fun num(n: Int): String = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US).format(n)

/** `.pill`: 40dp, text at 10%, radius 999. */
@Composable
fun Pill(text: String, icon: ImageVector?, onClick: () -> Unit, on: Boolean = false) {
    Row(Modifier.heightIn(min = 40.dp).clip(CircleShape).background(LG.Text.copy(alpha = 0.10f)).press(onClick, shape = CircleShape).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        val c = if (on) LG.Accent else LG.Text
        if (icon != null) { Ico(icon, c, 18.dp); Spacer(Modifier.width(6.dp)) }
        Text(text, style = T.Chip, color = c)
    }
}

/** `.tag`: outline pill, muted. */
@Composable
fun Tag(text: String) {
    Text(text, style = T.Sub, modifier = Modifier.clip(CircleShape).border(1.dp, LG.Line, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp))
}

/** `.seg`: surface track with a line border, selected segment raised. */
@Composable
fun Seg(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(LG.Radius)).background(LG.Surface).border(1.dp, LG.Line, RoundedCornerShape(LG.Radius)).padding(2.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Text(o, style = T.Chip.copy(color = if (on) LG.Text else LG.Muted), modifier = Modifier.clip(RoundedCornerShape(6.dp))
                .background(if (on) LG.Raised else Color.Transparent).press({ onSelect(i) }, shape = RoundedCornerShape(6.dp)).padding(horizontal = 14.dp, vertical = 7.dp), maxLines = 1)
        }
    }
}

/** `.switch`: 50x30, amber when on. */
@Composable
fun LgSwitch(on: Boolean, onChange: (Boolean) -> Unit, desc: String) {
    val bias by animateFloatAsState(if (on) 1f else -1f, tween(150), label = "sw")
    Box(Modifier.size(50.dp, 30.dp).clip(CircleShape).background(if (on) LG.Accent else LG.Line)
        .press({ onChange(!on) }, desc, CircleShape, 0.95f).padding(3.dp)) {
        Box(Modifier.size(24.dp).align(BiasAlignment(bias, 0f)).clip(CircleShape).background(if (on) LG.AccentInk else LG.Text))
    }
}

/** The pulsing on-air dot beside the brand (`.brand-dot`, 2.4s). */
@Composable
fun OnAirDot(size: Dp = 10.dp, pulsing: Boolean = true) {
    // still when nothing plays: an endless pulse would redraw the screen over the globe on every frame for no reason
    if (!pulsing) { Box(Modifier.size(size).clip(CircleShape).background(LG.OnAir)); return }
    val t = rememberInfiniteTransition(label = "dot")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "p")
    Box(Modifier.size(size).drawBehind {
        val k = (p / 0.7f).coerceAtMost(1f)
        drawCircle(LG.OnAir.copy(alpha = 0.6f * (1 - k)), radius = this.size.minDimension / 2 + 9.dp.toPx() * k)
        drawCircle(LG.OnAir)
    })
}

/** Three bouncing bars on red: the live badge on whatever is playing. */
@Composable
fun LiveBars(playing: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "eq")
    val hs = (0..2).map { i ->
        t.animateFloat(4f, 12f, infiniteRepeatable(tween(450, delayMillis = i * 150, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "b$i")
    }
    Row(modifier.clip(RoundedCornerShape(4.dp)).background(LG.OnAir).padding(horizontal = 5.dp, vertical = 3.dp).height(14.dp),
        verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        hs.forEach { h -> Box(Modifier.width(3.dp).height((if (playing) h.value else 4f).dp).clip(RoundedCornerShape(1.dp)).background(Color.White)) }
    }
}

/** `.art`: logo over a raised square, or the gradient fallback with initials in Karantina; 1px white ring; amber ring when playing. */
@Composable
fun Art(name: String, logo: String, size: Dp, radius: Dp = LG.Radius, on: Boolean = false, modifier: Modifier = Modifier, wholeLogo: Boolean = false) {
    val hue = ((name.hashCode() and 0xffff) % 360).toFloat()
    val letters = initials(name)
    Box(modifier.size(size).clip(RoundedCornerShape(radius))
        .background(Brush.linearGradient(listOf(Color.hsl(hue, .55f, .30f), Color.hsl((hue + 40) % 360, .60f, .14f)), Offset.Zero, Offset(size.value * 3, size.value * 3)))
        .drawBehind {
            val w = if (on) 3.dp.toPx() else 1.dp.toPx()
            drawRoundRect(if (on) LG.Accent else LG.ArtRing, topLeft = Offset(w / 2, w / 2), size = Size(this.size.width - w, this.size.height - w),
                cornerRadius = CornerRadius(radius.toPx() - w / 2), style = Stroke(w))
        }, contentAlignment = Alignment.Center) {
        Text(letters, style = TextStyle(fontFamily = Karantina, fontSize = (size.value * 0.46f).sp, lineHeight = (size.value * 0.5f).sp, color = Color.White.copy(alpha = .92f)))
        var loaded by remember(logo) { mutableStateOf(false) }
        if (logo.isNotEmpty()) AsyncImage(model = logo, contentDescription = null, contentScale = if (wholeLogo) ContentScale.Fit else ContentScale.Crop, onSuccess = { loaded = true },
            // a channel's logo is wide: shown whole, on a mid tone that both dark and white logos stand out from
            modifier = Modifier.fillMaxSize().background(if (!loaded) Color.Transparent else if (wholeLogo) Color(0xFF6B7285) else LG.Raised).padding(if (wholeLogo) size * .1f else if (on) 3.dp else 0.dp).clip(RoundedCornerShape(radius)))
        if (logo.isNotEmpty() || on) Box(Modifier.fillMaxSize().drawBehind {
            val w = if (on) 3.dp.toPx() else 1.dp.toPx()
            drawRoundRect(if (on) LG.Accent else LG.ArtRing, topLeft = Offset(w / 2, w / 2), size = Size(this.size.width - w, this.size.height - w),
                cornerRadius = CornerRadius(radius.toPx() - w / 2), style = Stroke(w))
        })
    }
}

fun initials(name: String): String {
    val words = name.split(' ', '-', '·').filter { it.isNotBlank() && it.first().isLetterOrDigit() }
    if (words.isEmpty()) return name.take(2)
    return if (words.size == 1) words[0].take(2) else words.take(2).joinToString("") { it.take(1) }
}

/** The site's SVG flags (vendor/flags), the same files, with the `.fl` ring. */
@Composable
fun Flag(a2: String, width: Dp = 24.dp) {
    AsyncImage(model = "file:///android_asset/flags/$a2.svg", contentDescription = null, contentScale = ContentScale.Crop,
        modifier = Modifier.size(width, width * 0.67f).clip(RoundedCornerShape(2.dp)).border(1.dp, Color(0x59808080), RoundedCornerShape(2.dp)))
}

/** `.row-head h2` with an optional muted "see all" on the other side. */
@Composable
fun SectionHead(text: String, end: String? = null, onEnd: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter).heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = T.RowHead, modifier = Modifier.weight(1f))
        if (end != null && onEnd != null) Text(end, style = T.Small, modifier = Modifier.press(onEnd).padding(horizontal = 6.dp, vertical = 6.dp))
    }
}

/** The app and its actions for cards anywhere below MainScreen: dimming, the played dot and the ⋯ button need them. */
val LocalAppState = compositionLocalOf<AppState?> { null }
val LocalActs = compositionLocalOf<Actions?> { null }

/** `.card.is-dead`: what failed to start this session is faded to 38% everywhere. */
@Composable
fun Modifier.dimIfDead(id: String): Modifier {
    val st = LocalAppState.current ?: return this
    return if (id in st.deadNow) this.graphicsLayer { alpha = .38f } else this
}

/** the name a person gave the station (W317), else its own */
@Composable
fun nameOf(s: Station): String = LocalAppState.current?.library?.nameOf(s) ?: s.name

/** `.card.was-played .card-name::before`: a small accent dot before anything already listened to. */
@Composable
fun playedBefore(id: String): Boolean = LocalAppState.current?.stats?.items?.containsKey(id) == true

@Composable
private fun PlayedDot() { Box(Modifier.padding(end = 6.dp).size(6.dp).clip(CircleShape).background(LG.Accent)) }

/** The site's radioSub: the first genre it knows, in Hebrew, else the country. */
fun radioSub(s: Station, he: Boolean, countryName: String): String =
    s.tags.firstOrNull { Browse.tags.containsKey(it) }?.let { Browse.tagName(it, he) } ?: countryName

/** The site's tvSub: TV category and "מוגבל לפי אזור", else the country. */
fun tvCardSub(s: Station, he: Boolean, countryName: String): String =
    listOfNotNull(s.group.takeIf { it.isNotEmpty() }?.let { Browse.tvCatName(it, he) }, if (s.geoBlocked) (if (he) "מוגבל לפי אזור" else "Region-locked") else null)
        .joinToString(", ").ifEmpty { countryName }

/** `.card-more`: a 30dp round ⋯ on night at 72%, always visible on touch, opens the item's actions. */
@Composable
fun CardMore(s: Station, list: List<Station>?, modifier: Modifier = Modifier) {
    val st = LocalAppState.current ?: return
    val act = LocalActs.current ?: return
    Box(modifier.size(30.dp).clip(CircleShape).background(Color(0xB8070A12))
        .press({ st.sheet = itemSheet(st, act, s, st.hebrew, list) }, (if (st.hebrew) "עוד פעולות: " else "More actions: ") + s.name, CircleShape, 0.9f),
        contentAlignment = Alignment.Center) {
        Box(Modifier.graphicsLayer { rotationZ = 90f }) { Ico(Icon.More, Color.White, 18.dp) }
    }
}

/** A station in list mode (`.grid.is-list`): 52dp art, name over a muted sub line. One thumb, one glance. */
@Composable
fun StationRow(s: Station, sub: String, playing: Boolean, live: Boolean, trailing: @Composable (() -> Unit)? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().dimIfDead(s.id).padding(horizontal = 8.dp).clip(RoundedCornerShape(LG.Radius))
        .background(if (playing) LG.Surface else Color.Transparent).press(onClick, scaleTo = 0.985f).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box { Art(nameOf(s), logoOf(s), 52.dp, on = playing)
            if (playing) LiveBars(live, Modifier.align(Alignment.BottomStart).padding(4.dp)) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (playedBefore(s.id)) PlayedDot()
                Text(nameOf(s), style = T.Name, color = if (playing) LG.Accent else LG.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (sub.isNotEmpty()) Text(sub, style = T.Sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

fun stationSub(s: Station, he: Boolean): String = listOfNotNull(
    // the genre in the interface's language; one the app has no name for stays out of a Hebrew line
    (s.tags.firstOrNull { Browse.tags.containsKey(it) } ?: if (he) null else playerTags(s).firstOrNull())?.let { Browse.tagName(it, he) },
    s.codec.takeIf { it.isNotEmpty() && !it.equals("unknown", true) }?.let { c -> if (s.bitrate > 0) "$c · ${s.bitrate}kbps" else c },
).joinToString(" · ")

/**
 * `.card`: square art, name, a muted line with the flag. The site's signature piece, in horizontal rows.
 * As the site's cardNode: HQ badge, the genre in Hebrew, ⋯ for the actions, faded when it failed, a dot when played before;
 * the card size and the round radio shape from Settings. `width` null = the card-size setting (124dp × scale).
 */
@Composable
fun StationCard(s: Station, countryName: String, playing: Boolean, live: Boolean, list: List<Station>? = null, width: Dp? = null, onClick: () -> Unit) {
    val st = LocalAppState.current
    val he = LocalHebrew.current
    val w = width ?: (124 * LG.cardScale).dp
    Column(Modifier.width(w).dimIfDead(s.id).press(onClick, s.name, RoundedCornerShape(LG.Radius))) {
        Box { Art(nameOf(s), logoOf(s), w, radius = if (LG.roundRadio) w / 2 else LG.Radius, on = playing)
            if (s.bitrate >= 256) Badge("HQ", Modifier.align(Alignment.TopStart).padding(if (LG.roundRadio) 14.dp else 6.dp))
            if (playing) LiveBars(live, Modifier.align(Alignment.BottomStart).padding(if (LG.roundRadio) 14.dp else 6.dp))
            CardMore(s, list, Modifier.align(Alignment.TopEnd).padding(if (LG.roundRadio) 10.dp else 4.dp)) }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (playedBefore(s.id)) PlayedDot()
            Text(st?.library?.nameOf(s) ?: s.name, style = T.Chip.copy(color = if (playing) LG.Accent else LG.Text), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (s.cc.isNotEmpty()) { Flag(s.cc, 16.dp); Spacer(Modifier.width(5.dp)) }
            Text(radioSub(s, he, countryName).ifEmpty { "\u00a0" }, style = T.Sub.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** `.card.tv`: 16:9 art with the picture size badge, name, and the category / "מוגבל לפי אזור" line. */
@Composable
fun TvItemCard(s: Station, countryName: String, playing: Boolean, live: Boolean, list: List<Station>? = null, width: Dp? = null, onClick: () -> Unit) {
    val st = LocalAppState.current
    val he = LocalHebrew.current
    val w = width ?: (200 * LG.cardScale).dp
    Column(Modifier.width(w).dimIfDead(s.id).press(onClick, s.name, RoundedCornerShape(LG.Radius))) {
        Box {
            val hue = ((s.name.hashCode() and 0xffff) % 360).toFloat()
            Box(Modifier.size(w, w * 9f / 16f).clip(RoundedCornerShape(LG.Radius))
                .background(Brush.linearGradient(listOf(Color.hsl(hue, .22f, .24f), Color.hsl((hue + 40) % 360, .26f, .12f))))
                .border(if (playing) 3.dp else 1.dp, if (playing) LG.Accent else LG.ArtRing, RoundedCornerShape(LG.Radius)), contentAlignment = Alignment.Center) {
                // the initials wait under the logo: a logo that is gone from the web must not leave a blank tile
                var loaded by remember(logoOf(s)) { mutableStateOf(false) }
                if (!loaded) Text(initials(nameOf(s)), style = T.Title.copy(fontSize = T.Title.fontSize * (w.value / 160f), color = Color.White.copy(alpha = .92f)))
                if (logoOf(s).isNotEmpty()) AsyncImage(model = logoOf(s), contentDescription = null, contentScale = ContentScale.Fit, onSuccess = { loaded = true }, modifier = Modifier.fillMaxSize().padding(horizontal = w * 0.16f, vertical = w * 0.07f))
            }
            if (s.quality.isNotEmpty()) Badge(s.quality, Modifier.align(Alignment.TopStart).padding(6.dp))
            if (playing) LiveBars(live, Modifier.align(Alignment.BottomStart).padding(6.dp))
            CardMore(s, list, Modifier.align(Alignment.TopEnd).padding(4.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (playedBefore(s.id)) PlayedDot()
            Text(st?.library?.nameOf(s) ?: s.name, style = T.Chip.copy(color = if (playing) LG.Accent else LG.Text), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (s.cc.isNotEmpty() && st?.catalog?.byA2?.containsKey(s.cc) == true) { Flag(s.cc, 16.dp); Spacer(Modifier.width(5.dp)) }
            Text(tvCardSub(s, he, countryName).ifEmpty { "\u00a0" }, style = T.Sub.copy(fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Any item as a card: radio square or TV 16:9. */
@Composable
fun ItemCard(state: AppState, s: Station, list: List<Station>?, playing: Boolean, live: Boolean, width: Dp? = null, onClick: () -> Unit) {
    val name = state.countryName(state.catalog.byA2[s.cc])
    if (s.isTv) TvItemCard(s, name, playing, live, list, width, onClick) else StationCard(s, name, playing, live, list, width, onClick)
}

@Composable
fun CardRow(list: List<Station>, countryName: (Station) -> String, playingId: String?, live: Boolean, onPlay: (Station) -> Unit) {
    EdgeFadeLazyRow(contentPadding = PaddingValues(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list.size, key = { list[it].id }) { i -> val s = list[i]; StationCard(s, countryName(s), playingId == s.id, live, list) { onPlay(s) } }
    }
}

/** A sideways row that fades at the edge where more is hidden (the site's edgeFade, plus.css .fade-start/.fade-end). */
@Composable
fun EdgeFadeLazyRow(modifier: Modifier = Modifier, state: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
                    contentPadding: PaddingValues = PaddingValues(0.dp), horizontalArrangement: Arrangement.Horizontal = Arrangement.Start,
                    verticalAlignment: Alignment.Vertical = Alignment.Top, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(modifier.edgeFade(state.canScrollBackward, state.canScrollForward), state, contentPadding,
        horizontalArrangement = horizontalArrangement, verticalAlignment = verticalAlignment, content = content)
}

/** the page colour sideways rows fade into; a sheet or player on another surface provides its own */
val LocalFadeInto = compositionLocalOf<Color?> { null }

/**
 * Fades the start and/or end 28dp of a sideways scroller into the page (works in RTL: "start" is where the row begins).
 * Drawn as a plain gradient over the row: an offscreen layer with a blend mask over the moving globe crashed the GPU
 * emulation in CI, and costs a full extra pass on every frame on a phone.
 */
@Composable
fun Modifier.edgeFade(start: Boolean, end: Boolean): Modifier {
    val bg = LocalFadeInto.current ?: LG.Night
    return this.drawWithContent {
        drawContent()
        val f = 28.dp.toPx()
        val rtl = layoutDirection == LayoutDirection.Rtl
        fun fade(atLeft: Boolean) {
            val x0 = if (atLeft) 0f else size.width - f
            drawRect(Brush.horizontalGradient(if (atLeft) listOf(bg, bg.copy(alpha = 0f)) else listOf(bg.copy(alpha = 0f), bg), x0, x0 + f), Offset(x0, 0f), Size(f, size.height))
        }
        if (start) fade(atLeft = !rtl)
        if (end) fade(atLeft = rtl)
    }
}

/** Tracks a list's scroll like the site's scroll listener: how far down, and whether the person is scrolling back up. */
class ScrollWatch {
    var y by mutableFloatStateOf(0f)
    var goingUp by mutableStateOf(false)
    var upAt by mutableLongStateOf(0L)
    private var run = 0f
    val connection = object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): Offset {
            val dy = -consumed.y
            if (dy == 0f) return Offset.Zero
            y = (y + dy).coerceAtLeast(0f)
            run = if ((run < 0) == (dy < 0)) run + dy else dy
            if (run < -6f) { goingUp = true; upAt = System.currentTimeMillis() } else if (run > 6f) goingUp = false
            return Offset.Zero
        }
    }
    fun atTop() { y = 0f; goingUp = false; run = 0f }
}

/** `#toTop`: a round "up" button that shows only while scrolling back up below 60% of the screen, gone after 2.6 s. */
@Composable
fun BackToTop(watch: ScrollWatch, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val screenPx = with(androidx.compose.ui.platform.LocalDensity.current) { androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp.toPx() }
    LaunchedEffect(watch.upAt) { if (watch.upAt != 0L) { kotlinx.coroutines.delay(2600); if (System.currentTimeMillis() - watch.upAt >= 2500) watch.goingUp = false } }
    val show = watch.goingUp && watch.y > screenPx * 0.6f
    androidx.compose.animation.AnimatedVisibility(show, modifier, enter = androidx.compose.animation.fadeIn(tween(160)) + androidx.compose.animation.scaleIn(tween(160), 0.8f),
        exit = androidx.compose.animation.fadeOut(tween(160))) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(LG.Raised).border(1.dp, LG.Line, CircleShape)
            .press({ watch.atTop(); onClick() }, tr("לראש העמוד", "Back to top"), CircleShape, 0.92f), contentAlignment = Alignment.Center) { Ico(Icon.Up, LG.Text, 22.dp) }
    }
}

/** `.skeleton`: a shimmering placeholder instead of a lone spinner. */
@Composable
fun SkeletonRows(n: Int = 6) {
    val t = rememberInfiniteTransition(label = "sk")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "x")
    val brush = Brush.linearGradient(listOf(LG.Surface, LG.Raised, LG.Surface), Offset(x * 600f - 300f, 0f), Offset(x * 600f + 300f, 0f))
    Column(Modifier.padding(horizontal = 16.dp)) {
        repeat(n) {
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(LG.Radius)).background(brush))
                Spacer(Modifier.width(12.dp))
                Column {
                    Box(Modifier.size(160.dp, 14.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.size(96.dp, 10.dp).clip(RoundedCornerShape(4.dp)).background(brush))
                }
            }
        }
    }
}

/** `.empty`: muted text, then an amber text button. */
@Composable
fun EmptyNote(text: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 24.dp)) {
        Text(text, style = T.Body.copy(color = LG.Muted))
        if (action != null && onAction != null) {
            Spacer(Modifier.height(10.dp))
            Text(action, style = T.Name.copy(color = LG.Accent), modifier = Modifier.press(onAction).padding(vertical = 6.dp))
        }
    }
}

/** One line of an action sheet: icon, label, optional hint, a check when it is the current choice. */
class SheetItem(val label: String, val icon: ImageVector? = null, val hint: String = "", val on: Boolean = false, val danger: Boolean = false, val run: () -> Unit)
class SheetSpec(val title: String, val items: List<SheetItem>, val extra: (@Composable () -> Unit)? = null)

/** `.sheet`: raised, 16dp top corners, rises 24dp in 200ms over a dim backdrop. Tapping an item runs it and closes the sheet. */
@Composable
fun ActionSheet(spec: SheetSpec, onDismiss: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(spec) { shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(200), label = "sheet")
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f * a))
        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.statusBarsPadding().widthIn(max = 520.dp).fillMaxWidth().graphicsLayer { translationY = (1 - a) * 24.dp.toPx(); alpha = a }
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(LG.Raised)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .navigationBarsPadding().padding(start = 8.dp, end = 8.dp, top = 16.dp, bottom = 12.dp)
            .heightIn(max = 620.dp).then(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()))) {
            Text(spec.title, style = T.NameBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp))
            spec.extra?.invoke()
            spec.items.forEach { it ->
                Row(Modifier.fillMaxWidth().press({ onDismiss(); it.run() }, scaleTo = 0.99f).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val c = when { it.on -> LG.Accent; it.danger -> LG.OnAir; else -> LG.Text }
                    if (it.icon != null) Ico(it.icon, if (it.on) LG.Accent else LG.Muted, 22.dp) else Spacer(Modifier.width(22.dp))
                    Spacer(Modifier.width(14.dp))
                    // a short hint sits at the end of the line; a sentence goes under the label, where both can be read
                    val long = it.hint.length > 16
                    Column(Modifier.weight(1f)) {
                        Text(it.label, style = T.Body.copy(color = c))
                        if (long) Text(it.hint, style = T.Sub)
                    }
                    if (it.hint.isNotEmpty() && !long) { Spacer(Modifier.width(10.dp)); Text(it.hint, style = T.Sub.copy(fontSize = 12.sp), maxLines = 1) }
                }
            }
        }
    }
}

/** `.toast`: warm-white pill with night text, above the bars. */
@Composable
fun ToastHost(text: String?, modifier: Modifier = Modifier, action: Pair<String, () -> Unit>? = null, onAction: () -> Unit = {}) {
    androidx.compose.animation.AnimatedVisibility(text != null, modifier, enter = androidx.compose.animation.fadeIn(tween(160)) + androidx.compose.animation.slideInVertically { it / 2 },
        exit = androidx.compose.animation.fadeOut(tween(160))) {
        var last by remember { mutableStateOf("") }
        if (text != null) last = text
        Row(Modifier.padding(16.dp).clip(RoundedCornerShape(LG.Radius)).background(LG.Text).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(last, style = T.Name.copy(color = LG.Night), modifier = Modifier.weight(1f, fill = false))
            if (action != null) { Spacer(Modifier.width(14.dp)); Text(action.first, style = T.NameBold.copy(color = LG.Night, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline),
                maxLines = 1, modifier = Modifier.clickable { action.second(); onAction() }.padding(vertical = 4.dp)) }
        }
    }
}

class PromptSpec(val title: String, val hint: String, val initial: String, val number: Boolean, val secret: Boolean = false, val allowEmpty: Boolean = false, val onOk: (String) -> Unit)

/** `.sheet-form`: a question with a text field and an amber OK, rising from the bottom. */
@Composable
fun PromptSheet(spec: PromptSpec, onDone: () -> Unit) {
    var v by remember(spec) { mutableStateOf(spec.initial) }
    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(spec) { kotlinx.coroutines.delay(150); runCatching { fr.requestFocus() } }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .6f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone),
        contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(LG.Raised)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}.imePadding().navigationBarsPadding().padding(16.dp)) {
            Text(spec.title, style = T.NameBold)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(LG.Radius)).background(LG.Surface).border(1.dp, LG.Accent, RoundedCornerShape(LG.Radius)).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (v.isEmpty()) FitText(spec.hint, T.Body.copy(color = LG.Muted), min = .8f)
                androidx.compose.foundation.text.BasicTextField(v, { v = it }, singleLine = true, textStyle = T.Body, cursorBrush = androidx.compose.ui.graphics.SolidColor(LG.Accent),
                    visualTransformation = if (spec.secret) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = if (spec.secret && spec.number) androidx.compose.ui.text.input.KeyboardType.NumberPassword else if (spec.number) androidx.compose.ui.text.input.KeyboardType.Number else androidx.compose.ui.text.input.KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth().focusRequester(fr).semantics { if (v.isEmpty()) contentDescription = spec.title })
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(tr("אישור", "OK"), { if (v.isNotBlank() || spec.allowEmpty) { spec.onOk(v.trim()); onDone() } })
                Btn(tr("ביטול", "Cancel"), onDone, primary = false)
            }
        }
    }
}
