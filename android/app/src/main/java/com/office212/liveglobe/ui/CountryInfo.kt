package com.office212.liveglobe.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Country
import com.office212.liveglobe.data.Info
import com.office212.liveglobe.data.Weather
import com.office212.liveglobe.data.Wiki
import kotlinx.coroutines.delay

/** ticks at every new minute, so the clocks change with the real one (the site re-reads every 20 s) */
@Composable
private fun rememberMinute(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(60_000 - now % 60_000 + 50); now = System.currentTimeMillis() } }
    return now
}

/** keeps a minus sign on the correct side of a number inside right-to-left text */
private fun ltr(t: String) = "\u2066$t\u2069"

private val Display54 get() = T.Title.copy(fontSize = 54.sp, lineHeight = 50.sp, textDirection = TextDirection.Ltr)
private val Label get() = T.Sub.copy(fontSize = 12.sp, lineHeight = 16.sp)

/** `.sk-line`: one shimmering line while something loads */
@Composable
private fun SkLine(width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp = 12.dp) {
    val t = rememberInfiniteTransition(label = "skl")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "x")
    val brush = Brush.linearGradient(listOf(LG.Raised, LG.Line, LG.Raised), Offset(x * 400f - 200f, 0f), Offset(x * 400f + 200f, 0f))
    Box(Modifier.padding(vertical = 3.dp).size(width, height).clip(RoundedCornerShape(4.dp)).background(brush))
}

/** what a fetch has become: still loading, an answer, or nothing to show */
private sealed interface Load<out T> { data object Wait : Load<Nothing>; data class Ok<T>(val v: T) : Load<T>; data object None : Load<Nothing> }

/**
 * The website's `.country-info` card (discover.js renderInfo), meant to sit inside the country sheet:
 * the capital's clock and its distance from yours, weather now with sunrise, sunset and two days ahead,
 * facts, the Wikipedia lead, neighbours as flag chips, follow and share.
 */
@Composable
fun CountryInfo(state: AppState, act: Actions, c: Country, modifier: Modifier = Modifier) {
    if (!state.settings.countryPanel) return
    val ctx = LocalContext.current
    val he = LocalHebrew.current
    val now = rememberMinute()
    val wxOn = state.settings.weather && !state.settings.saver
    val facts = remember(c.a2) { Info.facts(ctx, c.a2) }
    val wx by produceState<Load<Weather>>(Load.Wait, c.a2, wxOn) {
        value = if (!wxOn) Load.None else runCatching { Info.weather(ctx, c, he) }.getOrNull()?.let { Load.Ok(it) } ?: Load.None
    }
    val wiki by produceState<Load<Wiki>>(Load.Wait, c.a2, he) {
        value = runCatching { Info.wiki(ctx, c, he) }.getOrNull()?.let { Load.Ok(it) } ?: Load.None
    }
    // the capital comes with the weather; in English the catalog's own name is right from the start
    val cap = remember(c.a2, he, wx) { Info.cachedCapital(ctx, c.a2, he) }
    val capName = cap?.name ?: if (!he) facts?.capital?.takeIf { it.isNotBlank() } else null
    val zone = remember(c.a2, cap) { Info.tzOf(ctx, c) }
    val shape = RoundedCornerShape(if (LG.sharp) 2.dp else 12.dp)

    Column(modifier.fillMaxWidth().clip(shape).background(LG.Surface.copy(alpha = .86f)).border(1.dp, LG.Line, shape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // clock and weather side by side, wrapping on a narrow screen
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column {
                Text(Info.timeIn(zone, now), style = Display54)
                Text(Info.diffText(Info.hoursFromMe(zone, now), he), style = T.Sub)
            }
            when (val w = wx) {
                Load.Wait -> Column(Modifier.width(150.dp)) { SkLine(110.dp, 34.dp); SkLine(140.dp); SkLine(80.dp) }
                is Load.Ok -> Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${w.v.temp}°", style = Display54)
                        Spacer(Modifier.width(8.dp))
                        val where = capName?.let { if (he) "ב$it" else "in $it" }
                        Text(listOfNotNull(Info.condition(w.v.code, he).ifEmpty { null }, where).joinToString(" "), style = T.Body, modifier = Modifier.padding(bottom = 6.dp))
                    }
                    if (w.v.sunrise.isNotEmpty()) Text(if (he) "זריחה ${w.v.sunrise} · שקיעה ${w.v.sunset}" else "Sunrise ${w.v.sunrise} · Sunset ${w.v.sunset}", style = T.Sub)
                    // each range stays left to right, min first, as the site's isolates do
                    if (w.v.days.isNotEmpty()) Row {
                        w.v.days.forEachIndexed { i, d ->
                            if (i > 0) Text(" · ", style = T.Sub)
                            Text(Info.weekday(d.date, he) + " ", style = T.Sub)
                            Text("${d.min}°…${d.max}°", style = T.Sub.copy(textDirection = TextDirection.Ltr))
                        }
                    }
                }
                Load.None -> {}
            }
        }

        // facts: continent, languages, currency, dialling code, capital
        val items = listOfNotNull(
            Info.continent(c.continent, he).ifEmpty { null }?.let { (if (he) "יבשת" else "Continent") to it },
            facts?.let { Info.languages(it, he) }?.ifEmpty { null }?.let { (if (he) "שפות" else "Languages") to it },
            facts?.let { Info.currency(it, he) }?.ifEmpty { null }?.let { (if (he) "מטבע" else "Currency") to it },
            facts?.phone?.ifEmpty { null }?.let { (if (he) "קידומת" else "Dialling code") to ltr(it) },
            capName?.let { (if (he) "בירה" else "Capital") to it },
        )
        if (items.isNotEmpty()) {
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items.forEach { (k, v) -> Column { Text(k, style = Label); Text(v, style = T.Small.copy(color = LG.Text)) } }
            }
        }

        // the Wikipedia lead with a link to the article
        when (val w = wiki) {
            Load.Wait -> Column { SkLine(300.dp); SkLine(280.dp); SkLine(160.dp) }
            is Load.Ok -> {
                val link = tr("להמשך בוויקיפדיה", "More on Wikipedia")
                val text = buildAnnotatedString {
                    append(w.v.text); append(" ")
                    val url = w.v.url
                    if (url != null) withLink(LinkAnnotation.Clickable("wiki", TextLinkStyles(SpanStyle(color = LG.Accent, fontWeight = FontWeight.Medium))) { state.openUrl(url) }) { append(link) }
                }
                Text(text, style = T.Small.copy(lineHeight = 22.sp, textDirection = TextDirection.Content))
            }
            Load.None -> {}
        }

        // neighbours: tap one to go there
        val nb = facts?.borders?.mapNotNull { state.catalog.byA2[it] } ?: emptyList()
        if (nb.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("מדינות שכנות", "Neighbouring countries"), style = Label)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                nb.forEach { b -> QChip(state.countryName(b), { state.home(); act.openCountry(b) }, lead = { Box(Modifier.padding(start = 8.dp)) { Flag(b.a2, 22.dp) } }) }
            }
        }

        // follow and share
        val fol = c.a2 in state.library.followed
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(if (fol) tr("במעקב", "Following") else tr("מעקב", "Follow"), if (fol) Icon.StarOn else Icon.Star, { toggleFollow(state, c, he) }, on = fol)
            Pill(tr("שיתוף", "Share"), Icon.Share, { act.shareCountry(c) })
        }
    }
}

/** follow or stop following; at most 12, the oldest goes first (discover.js toggleFollow) */
fun toggleFollow(state: AppState, c: Country, he: Boolean) {
    val lib = state.library
    if (c.a2 !in lib.followed && lib.followed.size >= 12) lib.followed.removeAt(lib.followed.size - 1)
    val now = lib.toggleFollow(c.a2)
    val name = state.countryName(c)
    state.toast(if (now) (if (he) "$name במעקב: תופיע ראשונה ותקבל שורה בדף הבית" else "Following $name: it comes first and gets a row on the home page")
        else (if (he) "הפסקתם לעקוב אחרי $name" else "Stopped following $name"))
}

/**
 * The hero greeting (W17): good morning / afternoon / evening / night, and when the country on the globe is
 * two hours or more away, what part of the day it is there ("· ביפן עכשיו ערב").
 */
@Composable
fun HeroGreeting(state: AppState, c: Country?, name: String = "", modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val he = LocalHebrew.current
    val now = rememberMinute()
    val h = java.util.Calendar.getInstance().apply { timeInMillis = now }.get(java.util.Calendar.HOUR_OF_DAY)
    val hello = when {
        h < 5 || h >= 21 -> if (he) "לילה טוב" else "Good night"
        h < 12 -> if (he) "בוקר טוב" else "Good morning"
        h < 17 -> if (he) "צהריים טובים" else "Good afternoon"
        else -> if (he) "ערב טוב" else "Good evening"
    } + if (name.isNotBlank()) ", $name" else ""
    val there = c?.let { cc ->
        val z = Info.tzOf(ctx, cc)
        if (kotlin.math.abs(Info.hoursFromMe(z, now)) >= 2) (if (he) " · ב${state.countryName(cc)} עכשיו ${Info.dayPart(z, true, now)}" else " · In ${state.countryName(cc)} it's ${Info.dayPart(z, false, now)} now") else ""
    } ?: ""
    Text(hello + there, style = T.Small, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

/**
 * The country's Wikipedia lead picture, faded behind the hero (`.hero-photo`: 20% on dark themes, 16% on light,
 * fading out downwards). Off with the setting or in data saver.
 */
@Composable
fun HeroPhoto(state: AppState, c: Country, modifier: Modifier = Modifier) {
    if (!state.settings.heroPhoto || state.settings.saver) return
    val ctx = LocalContext.current
    val he = LocalHebrew.current
    val file by produceState<java.io.File?>(null, c.a2) { value = runCatching { Info.photo(ctx, c, he) }.getOrNull() }
    var box by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    // cropped and faded once, off the main thread; then it is an ordinary picture, with no mask or offscreen layer per frame
    val pic by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, file, box) {
        val f = file; value = if (f == null || box.width == 0 || box.height == 0) null else
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { fadedPhoto(f, box.width, box.height) }.getOrNull() }
    }
    // the first picture after opening simply appears (at a fifth of its strength): a fade would redraw the interface over the
    // globe for 50 frames, just as it starts to move. Later countries fade in as on the site.
    val first = remember { !photoShown }
    LaunchedEffect(pic) { if (pic != null) photoShown = true }
    val a by animateFloatAsState(if (pic != null) (if (LG.Light) .16f else .2f) else 0f, if (first) androidx.compose.animation.core.snap() else tween(800), label = "photo")
    androidx.compose.foundation.Canvas(modifier.onSizeChanged { box = it }) {
        pic?.let { drawImage(it, dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt()), alpha = a) }
    }
}

private var photoShown = false

/** centre-crop to the hero's shape (at most 720 px wide: it shows at a fifth of its strength), fading in from the globe above and out downwards */
private fun fadedPhoto(f: java.io.File, boxW: Int, boxH: Int): androidx.compose.ui.graphics.ImageBitmap? {
    val k = minOf(1f, 720f / boxW); val w = (boxW * k).toInt().coerceAtLeast(1); val h = (boxH * k).toInt().coerceAtLeast(1)
    val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
    android.graphics.BitmapFactory.decodeFile(f.path, o)
    if (o.outWidth <= 0) return null
    var s = 1; while (o.outWidth / (s * 2) >= w && o.outHeight / (s * 2) >= h) s *= 2
    val src = android.graphics.BitmapFactory.decodeFile(f.path, android.graphics.BitmapFactory.Options().apply { inSampleSize = s }) ?: return null
    val out = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    val cv = android.graphics.Canvas(out)
    val z = maxOf(w / src.width.toFloat(), h / src.height.toFloat()); val dw = src.width * z; val dh = src.height * z
    cv.drawBitmap(src, null, android.graphics.RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
    src.recycle()
    cv.drawRect(0f, 0f, w.toFloat(), h.toFloat(), android.graphics.Paint().apply {
        shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0, -0x1000000, -0x1000000, 0), floatArrayOf(0f, .22f, .45f, .96f), android.graphics.Shader.TileMode.CLAMP)
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN) })
    return out.asImageBitmap()
}

/** "שעון עולמי": home, the selected country, followed and visited countries, each with its time and distance from yours. */
@Composable
fun WorldClockScreen(state: AppState, act: Actions, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val he = LocalHebrew.current
    val now = rememberMinute()
    val list = remember(state.selected, state.library.followed.toList(), state.library.visited.toList(), state.settings.homeCc) {
        listOfNotNull(state.settings.homeCc.ifEmpty { null } ?: state.home?.a2, state.selected?.a2)
            .plus(state.library.followed).plus(state.library.visited).distinct().mapNotNull { state.catalog.byA2[it] }
    }
    Column(Modifier.fillMaxSize().background(LG.Night)) {
        OverlayHead(tr("שעון עולמי", "World clock"), onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + LocalFloatPad.current)) {
            item(key = "note") {
                Text(tr("השעה עכשיו במדינת הבית, במדינה שנבחרה ובמדינות שאתם עוקבים אחריהן.", "The time now in your home country, the selected country and the countries you follow."),
                    style = T.Small, modifier = Modifier.padding(horizontal = LG.Gutter, vertical = 8.dp))
            }
            if (list.isEmpty()) item(key = "empty") { EmptyNote(tr("עוד אין כאן מדינות. בחרו מדינה בגלובוס או עקבו אחרי מדינה.", "No countries here yet. Pick one on the globe or follow one.")) }
            items(list, key = { it.a2 }) { c ->
                val z = remember(c.a2) { Info.tzOf(ctx, c) }
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).press({ state.home(); act.openCountry(c) }, state.countryName(c), scaleTo = 0.985f)
                    .padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Flag(c.a2, 34.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(state.countryName(c), style = T.NameBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(Info.diffText(Info.hoursFromMe(z, now), he), style = T.Sub, maxLines = 1)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(Info.timeIn(z, now), style = T.Title.copy(fontSize = 34.sp, lineHeight = 34.sp, textDirection = TextDirection.Ltr))
                }
            }
        }
    }
}
