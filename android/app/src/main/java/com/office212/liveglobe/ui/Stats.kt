package com.office212.liveglobe.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import coil.compose.AsyncImage
import com.office212.liveglobe.AppState
import com.office212.liveglobe.R
import com.office212.liveglobe.data.Browse
import com.office212.liveglobe.data.Stats
import java.text.SimpleDateFormat
import java.util.Locale

/** library.js fmtDur: "2.5 שעות", "12 דקות", "40 שניות" */
fun statDur(s: Long, he: Boolean): String = when {
    s >= 3600 -> if (he) "%.1f שעות".format(Locale.US, s / 3600.0) else "%.1f h".format(Locale.US, s / 3600.0)
    s >= 60 -> if (he) "${Math.round(s / 60.0)} דקות" else "${Math.round(s / 60.0)} min"
    else -> if (he) "$s שניות" else "$s s"
}

/** library.js passport(): countries with at least 30 seconds of listening */
fun passportSet(state: AppState): Set<String> =
    (state.stats.passport.keys + state.stats.countries.filter { it.value >= 30 }.keys).filter { state.catalog.byA2[it] != null }.toSet()

/** consecutive days with a minute or more; like the site, today may still be empty */
fun streakDays(st: Stats): Int {
    if (st.streak > 0) return st.streak
    val c = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
    var n = 0
    while ((st.days["%04d-%02d-%02d".format(Locale.US, c.get(1), c.get(2) + 1, c.get(5))] ?: 0) >= 60) { n++; c.add(java.util.Calendar.DAY_OF_YEAR, -1) }
    return n
}

fun genreName(k: String, he: Boolean): String = when {
    k.startsWith("tv:") -> (if (he) "טלוויזיה: " else "TV: ") + Browse.tvCatName(k.removePrefix("tv:"), he)
    else -> Browse.tagName(k.removePrefix("r:"), he)
}

/** `.kpi`: surface, a line border, radius 12, a Karantina number over a muted label. */
@Composable
fun Kpi(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(if (LG.sharp) 2.dp else 12.dp)).background(LG.Surface).border(1.dp, LG.Line, RoundedCornerShape(if (LG.sharp) 2.dp else 12.dp)).padding(14.dp)) {
        FitText(value, T.Title.copy(fontSize = 44.sp, lineHeight = 44.sp))
        Text(label, style = T.Sub, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun KpiGrid(items: List<Pair<String, String>>, columns: Int = 2) {
    Column(Modifier.padding(horizontal = LG.Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (v, l) -> Kpi(v, l, Modifier.weight(1f).fillMaxHeight()) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** `.bar-row`: label (with an optional flag), a 10dp amber bar on surface, the value muted. */
@Composable
private fun Bars(rows: List<Triple<String, Long, String?>>, max: Long, he: Boolean) {
    Column(Modifier.padding(horizontal = LG.Gutter), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((label, v, cc) in rows) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1.1f), verticalAlignment = Alignment.CenterVertically) {
                    if (cc != null) { Flag(cc, 20.dp); Spacer(Modifier.width(6.dp)) }
                    Text(label, style = T.Chip, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(if (LG.Light) LG.Raised else LG.Surface)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth((v.toFloat() / max.coerceAtLeast(1)).coerceIn(0.02f, 1f)).clip(RoundedCornerShape(5.dp)).background(LG.Accent))
                }
                Spacer(Modifier.width(10.dp))
                Text(statDur(v, he), style = T.Sub.copy(textAlign = androidx.compose.ui.text.style.TextAlign.End), maxLines = 1, modifier = Modifier.width(66.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale))
            }
        }
    }
}

@Composable
private fun GroupTitle(t: String) { Text(t, style = T.RowHead, modifier = Modifier.padding(start = LG.Gutter, end = LG.Gutter, top = 22.dp, bottom = 10.dp)) }

/** "הסטטיסטיקות שלי" (library.js openStats) */
@Composable
fun StatsScreen(state: AppState, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val st = state.stats
    val ctx = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val v = st.version
    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("הסטטיסטיקות שלי", "My statistics"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 28.dp + LocalFloatPad.current)) {
            if (st.total < 30) {
                EmptyNote(tr("עוד אין מה להראות. אחרי כמה דקות האזנה יופיעו כאן התחנות, המדינות והשעות שלכם.",
                    "Nothing to show yet. After a few minutes of listening your stations, countries and hours will appear here."))
                StatsActions(state, he, ctx, empty = true)
                return@Column
            }
            val pass = passportSet(state)
            KpiGrid(listOf(statDur(st.total, he) to tr("זמן האזנה וצפייה", "Listening and watching"), "${pass.size}" to tr("מדינות בדרכון", "Countries in the passport"),
                "${st.items.size}" to tr("תחנות וערוצים", "Stations and channels"), "${streakDays(st)}" to tr("ימים ברצף", "Days in a row")))

            val items = st.items.entries.sortedByDescending { it.value }.take(6)
            GroupTitle(tr("הכי הרבה זמן", "Most time"))
            Bars(items.map { Triple(state.library.aliases[it.key] ?: st.names[it.key] ?: it.key.substringAfter(':'), it.value, null) }, items.firstOrNull()?.value ?: 1, he)

            val ccs = st.countries.entries.filter { state.catalog.byA2[it.key] != null }.sortedByDescending { it.value }.take(6)
            if (ccs.isNotEmpty()) { GroupTitle(tr("מדינות", "Countries")); Bars(ccs.map { Triple(state.countryName(state.catalog.byA2[it.key]), it.value, it.key) }, ccs[0].value, he) }

            val tags = st.genres.entries.filter { !junkTag.containsMatchIn(it.key.removePrefix("r:")) }.sortedByDescending { it.value }.take(6)
            if (tags.isNotEmpty()) { GroupTitle(tr("ז'אנרים וקטגוריות", "Genres and categories")); Bars(tags.map { Triple(genreName(it.key, he), it.value, null) }, tags[0].value, he) }

            GroupTitle(tr("באילו שעות", "At what hours"))
            Hours(st.hours.toList())

            GroupTitle(tr("שבעת הימים האחרונים", "The last seven days"))
            val fmt = SimpleDateFormat("EEE", Locale(if (he) "iw" else "en"))
            val days = st.lastDays(7)
            Bars(days.map { (c, s) -> Triple(fmt.format(c.time), s, null) }, maxOf(60L, days.maxOf { it.second }), he)

            GroupTitle(tr("הישגים (${st.badges.size}/${st.all.size})", "Achievements (${st.badges.size}/${st.all.size})"))
            Column(Modifier.padding(horizontal = LG.Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                st.all.chunked(2).forEach { row ->
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { b -> BadgeCard(if (he) b.he else b.en, if (he) b.heDesc else b.enDesc, st.badges.containsKey(b.id), Modifier.weight(1f).fillMaxHeight()) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            StatsActions(state, he, ctx, empty = false)
        }
    }
}

@Composable
private fun StatsActions(state: AppState, he: Boolean, ctx: Context, empty: Boolean) {
    @OptIn(ExperimentalLayoutApi::class)
    FlowRow(Modifier.padding(horizontal = LG.Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Pill(tr("הדרכון שלי", "My passport"), Icon.Globe, { state.open(Page.Passport) })
        if (!empty) {
            Pill(tr("סיכום כתמונה", "Summary as a picture"), Icon.Camera, { shareSummary(ctx, state, he) })
            Pill(tr("איפוס הסטטיסטיקות", "Reset the statistics"), Icon.Trash, {
                state.confirm(if (he) "למחוק את כל הסטטיסטיקות, הדרכון וההישגים?" else "Delete all statistics, the passport and achievements?", if (he) "מחיקה" else "Delete") { state.stats.reset() }
            })
        }
    }
}

/** `.badge-card`: earned = amber border on an amber wash; not yet = dashed line at half strength */
@Composable
private fun BadgeCard(name: String, desc: String, on: Boolean, modifier: Modifier) {
    val r = if (LG.sharp) 2.dp else 12.dp
    Column(modifier.clip(RoundedCornerShape(r))
        .background(if (on) LG.Accent.copy(alpha = .12f) else Color.Transparent)
        .drawBehind {
            val w = 1.dp.toPx()
            drawRoundRect(if (on) LG.Accent else LG.Line, topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2), size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                cornerRadius = CornerRadius(r.toPx()), style = Stroke(w, pathEffect = if (on) null else PathEffect.dashPathEffect(floatArrayOf(6f, 5f))))
        }
        .alpha(if (on) 1f else .5f).padding(12.dp)) {
        Text(name, style = T.NameBold)
        Text(desc, style = T.Sub)
    }
}

/** `.hours`: 24 amber columns, 0 to 23 left to right in every language, labels every 6 hours */
@Composable
private fun Hours(h: List<Long>) {
    val max = maxOf(1L, h.max())
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(Modifier.padding(horizontal = LG.Gutter)) {
            Row(Modifier.fillMaxWidth().height(90.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                h.forEach { v -> val k = v.toFloat() / max
                    Box(Modifier.weight(1f).fillMaxHeight(.04f + k * .96f).clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)).background(LG.Accent.copy(alpha = .35f + k * .65f))) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 3.dp)) {
                for (i in 0 until 24) Box(Modifier.weight(1f)) { if (i % 6 == 0) Text("$i", style = T.Sub.copy(fontSize = 11.sp), maxLines = 1, softWrap = false) }
            }
        }
    }
}

/** "הדרכון שלי" (library.js openPassport): a stamp per country after half a minute, per continent "N/M" with a bar. */
@Composable
fun PassportScreen(state: AppState, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    @Suppress("UNUSED_VARIABLE") val v = state.stats.version
    val seen = passportSet(state)
    val col = remember(he) { java.text.Collator.getInstance(Locale(if (he) "he" else "en")) }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("הדרכון שלי", "My passport"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = LG.Gutter).padding(bottom = 28.dp + LocalFloatPad.current)) {
            Text(tr("האזנתם לשידורים מ־${seen.size} מדינות. כל מדינה שמאזינים לה חצי דקה מקבלת חותמת.",
                "You've listened to broadcasts from ${seen.size} countries. Every country you listen to for half a minute gets a stamp."), style = T.Small, modifier = Modifier.padding(vertical = 6.dp))
            for ((c, names) in Browse.continents) {
                val all = state.catalog.countries.filter { it.continent == c }.sortedWith { a, b -> col.compare(a.name(he), b.name(he)) }
                if (all.isEmpty()) continue
                val got = all.count { it.a2 in seen }
                Text("${if (he) names.first else names.second} · $got/${all.size}", style = T.RowHead, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(LG.Surface)) {
                    if (got > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(got.toFloat() / all.size).background(LG.Accent))
                }
                Spacer(Modifier.height(10.dp))
                // as many 46dp stamps as fit, stretched a little so the rows end at the page's edge
                BoxWithConstraints {
                    val n = ((maxWidth + 6.dp) / 52.dp).toInt().coerceAtLeast(1)
                    val w = (maxWidth - 6.dp * (n - 1)) / n - 0.1.dp
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), maxItemsInEachRow = n) {
                        for (x in all) Stamp(x.a2, x.a2 in seen, state.countryName(x) + if (x.a2 in seen) tr(", יש חותמת", ", stamped") else "", w) {
                            state.home(); act.openCountry(x)
                        }
                    }
                }
            }
        }
    }
}

/** `.stamp`: a 46x31 flag; grey and faint until stamped, then in colour with an amber ring */
@Composable
private fun Stamp(cc: String, on: Boolean, desc: String, w: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val grey = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }
    Box(Modifier.size(w, w * .67f).clip(RoundedCornerShape(4.dp)).background(LG.Surface).then(if (on) Modifier.border(2.dp, LG.Accent, RoundedCornerShape(4.dp)) else Modifier)
        .press(onClick, desc, RoundedCornerShape(4.dp)).padding(if (on) 2.dp else 0.dp)) {
        AsyncImage(model = "file:///android_asset/flags/$cc.svg", contentDescription = null, contentScale = ContentScale.Crop,
            colorFilter = if (on) null else grey, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(3.dp)).alpha(if (on) 1f else .22f))
    }
}

private fun flagEmoji(cc: String) = if (cc.length == 2) String(Character.toChars(0x1F1E6 + cc[0].uppercaseChar().code - 'A'.code)) + String(Character.toChars(0x1F1E6 + cc[1].uppercaseChar().code - 'A'.code)) else ""

/** "סיכום כתמונה" (library.js wrapped): a 1080x1080 picture of the totals, the top three stations and countries. */
fun summaryBitmap(ctx: Context, state: AppState, he: Boolean): Bitmap {
    val st = state.stats
    val n = 1080; val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val c = Canvas(b)
    c.drawRect(0f, 0f, n.toFloat(), n.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, n.toFloat(), 0xFF16224A.toInt(), 0xFF070A12.toInt(), Shader.TileMode.CLAMP) })
    val display = runCatching { ResourcesCompat.getFont(ctx, R.font.karantina_700) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    val body = runCatching { ResourcesCompat.getFont(ctx, R.font.heebo_500) }.getOrNull() ?: Typeface.DEFAULT
    val accent = LG.Accent.toArgb()
    fun line(t: String, top: Float, size: Float, face: Typeface, color: Int) {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; this.color = color }
        val l = StaticLayout.Builder.obtain(t, 0, t.length, p, 920).setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(if (he) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR).setMaxLines(1).setEllipsize(TextUtils.TruncateAt.END).build()
        c.save(); c.translate(80f, top); l.draw(c); c.restore()
    }
    val top = st.items.entries.sortedByDescending { it.value }.take(3).map { st.names[it.key] ?: it.key.substringAfter(':') }
    val ccs = st.countries.entries.filter { state.catalog.byA2[it.key] != null }.sortedByDescending { it.value }.take(3)
    line(if (he) "הסיכום שלי בגלובוס חי" else "My Live Globe summary", 80f, 44f, body, accent)
    line(statDur(st.total, he), 150f, 200f, display, 0xFFFFFFFF.toInt())
    line(if (he) "${passportSet(state).size} מדינות · ${st.items.size} תחנות וערוצים · ${streakDays(st)} ימים ברצף"
        else "${passportSet(state).size} countries · ${st.items.size} stations and channels · ${streakDays(st)} days in a row", 370f, 42f, body, 0xBFFFFFFF.toInt())
    line(if (he) "הכי הרבה האזנתי ל־" else "I listened most to", 505f, 46f, body, accent)
    top.forEachIndexed { i, t -> line(t.take(26), 575f + i * 86, 76f, display, 0xFFFFFFFF.toInt()) }
    line(ccs.joinToString("   ") { "${flagEmoji(it.key)} ${state.countryName(state.catalog.byA2[it.key])}" }, 905f, 46f, body, 0xCCFFFFFF.toInt())
    return b
}

/** Saves the picture in Pictures/LiveGlobe and opens the share sheet with it. */
fun shareSummary(ctx: Context, state: AppState, he: Boolean) {
    try {
        val bmp = summaryBitmap(ctx, state, he)
        if (Build.VERSION.SDK_INT < 29) throw java.io.IOException("needs Android 10")
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "live-globe-summary-${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/LiveGlobe")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw java.io.IOException()
        ctx.contentResolver.openOutputStream(uri)!!.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, if (he) "הסיכום שלי בגלובוס חי" else "My Live Globe summary").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, if (he) "שיתוף הסיכום" else "Share the summary").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) { state.toast(if (he) "לא הצלחנו ליצור את התמונה" else "Could not make the picture") }
}
