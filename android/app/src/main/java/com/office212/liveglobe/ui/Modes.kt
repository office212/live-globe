package com.office212.liveglobe.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.office212.liveglobe.AppState
import com.office212.liveglobe.R
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.playback.Radio

// ---------------------------------------------------------------- offline banner (W498)

/** The site's red banner (index.html #netBanner): shown while the phone has no internet. */
@Composable
fun OfflineBanner(state: AppState, modifier: Modifier = Modifier) {
    if (state.online || state.pip) return
    // in the flow above the bottom bars: over the top it hid the page's own title
    Box(modifier.fillMaxWidth().background(Color(0xFFB3261E)).padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(tr("אין חיבור לאינטרנט. השידורים יחזרו כשהחיבור יחזור.", "No internet connection. The streams will be back when the connection is."),
            style = T.Small.copy(color = Color.White, fontSize = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center))
    }
}

// ---------------------------------------------------------------- kids mode (W413)

/** "יציאה ממצב ילדים": in kids mode it takes the place of the search and settings icons, as the site's #kidsExit. */
@Composable
fun KidsExitButton(state: AppState, act: Actions) {
    if (!state.settings.kids) return
    Text(tr("יציאה ממצב ילדים", "Leave kids mode"), style = T.Chip,
        modifier = Modifier.padding(end = 10.dp).heightIn(min = 40.dp).clip(RoundedCornerShape(LG.Radius)).background(LG.Text.copy(alpha = .14f))
            .press({ act.globeOp("kids", false) }, tr("יציאה ממצב ילדים", "Leave kids mode")).padding(horizontal = 12.dp, vertical = 10.dp), maxLines = 1)
}

/** the children's lists: the rows of the kids' home (modes.js) and the favourites */
val KIDS_TV = listOf("kids", "animation", "family", "education")
val KIDS_TAGS = listOf("children", "kids")

/**
 * What may open in kids mode: the site hides the tab bar, the top icons and the menus, so search, settings and the rest are out of reach.
 * AppState.open asks this for every page, whoever asks for it. "מי מאזין?" may open (asked at every start); leaving to a grown-up's profile needs the gate.
 */
fun kidsAllowed(p: Page): Boolean = p is Page.Car || p is Page.NightClock || p is Page.Profiles ||
    (p is Page.List && (p.def.k == "fav" || (p.def.k == "cat" && p.def.v in KIDS_TV) || (p.def.k == "tag" && p.def.v in KIDS_TAGS)))

/** modes.js gate(): the parent PIN when there is one, else a sum (6–12 × 4–9). */
fun parentGate(state: AppState, onOk: () -> Unit) {
    val he = state.hebrew
    val pin = state.settings.pin
    if (pin.isNotEmpty()) state.ask(if (he) "קוד הורים" else "Parent PIN", if (he) "4 ספרות" else "4 digits", number = true, secret = true) {
        if (it == pin) onOk() else state.toast(if (he) "הקוד שגוי" else "Wrong PIN") }
    else {
        val a = (6..12).random(); val b = (4..9).random()
        state.ask(if (he) "שאלה להורים: כמה זה $a כפול $b?" else "For parents: what is $a times $b?", "", number = true) {
            if (it.trim() == (a * b).toString()) onOk() else state.toast(if (he) "לא מדויק" else "Not quite") }
    }
}

// ---------------------------------------------------------------- haptics (W425) and TV-screen focus (W418, W456)

/** The site's 8 ms vibration on every button tap, when "רטט קל בלחיצות" is on. */
fun hapticTap(view: View) { if (LG.haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY) }

/**
 * TV-screen mode's focus ring: a 4dp accent outline and a slight lift on whatever the remote or arrows reach
 * (plus.css `body.tv-ui :focus-visible`). Put it before the clickable, so it sees that element's focus.
 */
@Composable
fun Modifier.tvFocus(shape: Shape = RoundedCornerShape(LG.Radius)): Modifier {
    var f by remember { mutableStateOf(false) }
    val on = f && LG.tvScreen
    return this.onFocusChanged { f = it.isFocused || it.hasFocus }
        .then(if (on) Modifier.scale(1.06f).border(4.dp, LG.Accent, shape) else Modifier)
}

/** a station's logo, or none when data saver or "TV logos" says so (the card then shows its initials) */
fun logoOf(s: Station): String = if (LG.saver || (s.isTv && !LG.tvLogos)) "" else s.logo

/** Coil: no logos or photos from the web while data saver is on (W417). Flags and pictures inside the app still load. */
object LogoGate : coil.intercept.Interceptor {
    override suspend fun intercept(chain: coil.intercept.Interceptor.Chain): coil.request.ImageResult {
        val d = chain.request.data
        val web = (d is String && (d.startsWith("http://") || d.startsWith("https://"))) || (d is android.net.Uri && (d.scheme == "http" || d.scheme == "https"))
        if (web && LG.saver) return coil.request.ErrorResult(null, chain.request, java.io.IOException("data saver"))
        return chain.proceed(chain.request)
    }
}

// ---------------------------------------------------------------- the floating radio window (W424)

/** Picture in picture while radio plays: the site's 340×150 mini window, art and name; ⏮ ▶ ⏭ are the window's own buttons. */
@Composable
fun RadioPip(state: AppState, radio: Radio) {
    val s = radio.station ?: return
    Row(Modifier.fillMaxSize().background(LG.Surface).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Art(state.library.nameOf(s), logoOf(s), 56.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(state.library.nameOf(s), style = T.NameBold.copy(fontSize = 15.sp, lineHeight = 18.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            val live = radio.status == Radio.Status.LIVE
            Text(when (radio.status) {
                Radio.Status.LIVE -> tr("בשידור חי", "Live"); Radio.Status.PAUSED -> tr("מושהה", "Paused")
                Radio.Status.CONNECTING, Radio.Status.RETRY -> tr("מתחבר…", "Connecting…"); else -> tr("לא משדר", "Off air")
            }, style = T.Sub.copy(fontSize = 12.sp, color = if (live) LG.OnAir else LG.Muted), maxLines = 1)
        }
    }
}

// ---------------------------------------------------------------- share card image (W324)

/**
 * The site's share card (library.js shareCard): 1080×1080, the station's two-stop gradient, "מאזינים עכשיו ל־",
 * the name in Karantina on up to two lines, the flag and country, and the brand with its red dot. Shared as a PNG file.
 */
fun shareCard(ctx: Context, state: AppState, s: Station) {
    val he = state.hebrew
    val name = state.library.nameOf(s)
    try {
        val bmp = drawShareCard(ctx, name, cardFlag(s.cc) + " " + state.countryName(state.catalog.byA2[s.cc]), he)
        val dir = java.io.File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = java.io.File(dir, com.office212.liveglobe.data.ImportExport.safeName(s.name) + ".png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, (if (he) "$name בשידור חי\n" else "$name, live\n") + state.shareLinkOf(s))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(i, name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) { state.toast(if (he) "לא הצלחנו ליצור את התמונה" else "Couldn't make the picture") }
}

private fun cardFlag(cc: String): String = if (cc.length == 2 && cc.all { it in 'A'..'Z' }) String(Character.toChars(0x1F1E6 + (cc[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (cc[1] - 'A'))) else ""

fun drawShareCard(ctx: Context, name: String, place: String, he: Boolean): Bitmap {
    val size = 1080
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val h = ((name.hashCode() and 0xffff) % 360).toFloat()
    val g = Paint().apply { shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), android.graphics.Color.HSVToColor(hsl(h, .60f, .32f)), android.graphics.Color.HSVToColor(hsl((h + 40) % 360, .65f, .10f)), Shader.TileMode.CLAMP) }
    c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), g)
    val heebo = ResourcesCompat.getFont(ctx, R.font.heebo_500)
    val karantina = ResourcesCompat.getFont(ctx, R.font.karantina_700)
    val align = if (he) Layout.Alignment.ALIGN_NORMAL else Layout.Alignment.ALIGN_NORMAL
    fun block(text: String, face: android.graphics.Typeface?, px: Float, color: Int, top: Float, maxLines: Int, spacing: Float = 1f): Float {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = px; this.color = color }
        val heuristic = if (he) android.text.TextDirectionHeuristics.RTL else android.text.TextDirectionHeuristics.LTR
        val l = StaticLayout.Builder.obtain(text, 0, text.length, p, 920).setAlignment(align).setTextDirection(heuristic)
            .setMaxLines(maxLines).setEllipsize(TextUtils.TruncateAt.END).setLineSpacing(0f, spacing).build()
        c.save(); c.translate(80f, top); l.draw(c); c.restore()
        return top + l.height
    }
    block(if (he) "מאזינים עכשיו ל־" else "Listening now to", heebo, 44f, 0xBFFFFFFF.toInt(), 330f, 1)
    block(name, karantina, 150f, android.graphics.Color.WHITE, 400f, 2, 0.9f)
    block(place.trim(), heebo, 48f, 0xCCFFFFFF.toInt(), 850f, 1)
    // the brand, bottom left, with the on-air dot
    val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = karantina; textSize = 64f; color = android.graphics.Color.WHITE }
    c.drawText(if (he) "גלובוס חי" else "Live Globe", 84f, 1000f, bp)
    c.drawCircle(60f, 978f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF4D4D.toInt() })
    return bmp
}

/** hsl → the hsv triple android.graphics.Color wants */
private fun hsl(h: Float, s: Float, l: Float): FloatArray {
    val v = l + s * minOf(l, 1 - l)
    val sv = if (v == 0f) 0f else 2 * (1 - l / v)
    return floatArrayOf(h, sv, v)
}
