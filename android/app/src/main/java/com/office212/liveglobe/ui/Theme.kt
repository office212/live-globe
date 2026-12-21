package com.office212.liveglobe.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.office212.liveglobe.R

/** The website's tokens (style.css :root). See android/DESIGN.md for where each is used. */
object LG {
    val Night = Color(0xFF070A12)
    val Surface = Color(0xFF0F1422)
    val Raised = Color(0xFF1A2133)
    val Line = Color(0xFF262F47)
    val Text = Color(0xFFF2EFE8)
    val Muted = Color(0xFF8C93A6)
    val Accent = Color(0xFFFFB547)
    val AccentInk = Color(0xFF241500)
    val OnAir = Color(0xFFFF4D4D)
    val ArtRing = Color(0x12FFFFFF)

    val Gutter = 16.dp
    val Radius = 8.dp
}

val Heebo = FontFamily(Font(R.font.heebo_400, FontWeight.Normal), Font(R.font.heebo_500, FontWeight.Medium), Font(R.font.heebo_700, FontWeight.Bold))
val Karantina = FontFamily(Font(R.font.karantina_700, FontWeight.Bold))

/** Type scale, from the site: Karantina for display only, Heebo for everything else. */
object T {
    val Brand = TextStyle(fontFamily = Karantina, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 32.sp, color = LG.Text)
    val Hero = TextStyle(fontFamily = Karantina, fontWeight = FontWeight.Bold, fontSize = 80.sp, lineHeight = 66.sp, letterSpacing = (-0.01).em, color = LG.Text)
    val Title = TextStyle(fontFamily = Karantina, fontWeight = FontWeight.Bold, fontSize = 42.sp, lineHeight = 42.sp, color = LG.Text, textDirection = TextDirection.Content)
    val PlayerName = TextStyle(fontFamily = Karantina, fontWeight = FontWeight.Bold, fontSize = 52.sp, lineHeight = 48.sp, color = LG.Text, textDirection = TextDirection.Content)
    val RowHead = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 26.sp, color = LG.Text)
    val Body = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp, color = LG.Text)
    val Name = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, color = LG.Text, textDirection = TextDirection.Content)
    val NameBold = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 22.sp, color = LG.Text, textDirection = TextDirection.Content)
    val Sub = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp, color = LG.Muted)
    val Small = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp, color = LG.Muted)
    val Kicker = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp, color = LG.Accent)
    val Button = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 20.sp)
    val Chip = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 18.sp, color = LG.Text, textDirection = TextDirection.Content)
    val Tab = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 14.sp)
}

/** Hebrew first: every visible string is written in both languages side by side. */
val LocalHebrew = compositionLocalOf { true }
@Composable fun tr(he: String, en: String) = if (LocalHebrew.current) he else en

/** The website's icon set (app.js ICON): 24px, 2px line, round caps; play, pause, next and previous are solid. */
object Icon {
    private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0"
    private fun line(name: String, vararg d: String) = build(name, d.joinToString(""), solid = false)
    private fun solid(name: String, vararg d: String) = build(name, d.joinToString(""), solid = true)
    private fun build(name: String, d: String, solid: Boolean): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            val nodes = PathParser().parsePathString(d).toNodes()
            if (solid) addPath(nodes, fill = SolidColor(Color.Black))
            else addPath(nodes, stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }.build()

    private const val STAR = "m12 3 2.7 5.6 6.1.8-4.5 4.3 1.1 6.1L12 16.9 6.6 19.8l1.1-6.1L3.2 9.4l6.1-.8z"
    val Play = solid("play", "M8 5v14l11-7z")
    val Pause = solid("pause", "M6 5h4v14H6zM14 5h4v14h-4z")
    val Stop = solid("stop", "M6 6h12v12H6z")
    val Next = solid("next", "M6 6v12l9-6zM17 6h2v12h-2z")
    val Prev = solid("prev", "M18 6v12l-9-6zM5 6h2v12H5z")
    val Star = line("star", STAR)
    val StarOn = solid("starOn", STAR)
    val Search = line("search", circle(11f, 11f, 7f), "M20 20l-3.5-3.5")
    val Gear = line("gear", circle(12f, 12f, 3f), "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z")
    /** "back" points the way back in the current direction: drawn for RTL, mirrored by the caller in LTR */
    val Back = line("back", "M9 6l6 6-6 6")
    val Down = line("down", "M6 9l6 6 6-6")
    val Close = line("x", "M6 6l12 12M18 6L6 18")
    val Plus = line("plus", "M12 5v14M5 12h14")
    val Minus = line("minus", "M5 12h14")
    val Locate = line("locate", circle(12f, 12f, 4f), "M12 2v4M12 18v4M2 12h4M18 12h4")
    val Globe = line("globe", circle(12f, 12f, 9f), "M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18")
    val Map = line("map", "M3 6l6-2 6 2 6-2v14l-6 2-6-2-6 2zM9 4v14M15 6v14")
    val Volume = line("volume", "M4 10v4h4l5 4V6L8 10z", "M16.5 9a4 4 0 0 1 0 6")
    val Dice = line("dice", "M7 4h10a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H7a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3z", circle(9f, 9f, 1f), circle(15f, 15f, 1f), circle(15f, 9f, 1f), circle(9f, 15f, 1f))
    val Info = line("info", circle(12f, 12f, 9f), "M12 11v6M12 7.5v.5")
    val Clock = line("clock", circle(12f, 12f, 9f), "M12 7v5l3 2")
    val Wave = line("wave", "M3 12h2l2-6 3 12 3-9 2 5 2-2h4")
}
