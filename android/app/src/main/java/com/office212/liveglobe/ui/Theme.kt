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
    val Full = line("full", "M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5")
    val Mini = line("mini", "M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5")
    val Pip = build("pip", "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z", false)
    val PipInner = solid("pipIn", "M13 11h6v6h-6z")
    val Sliders = line("sliders", "M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12", circle(16f, 6f, 2f), circle(10f, 12f, 2f), circle(18f, 18f, 2f))
    val List = line("list", "M4 6h16M4 12h16M4 18h16")
    val Camera = line("camera", "M4 8h3l2-3h6l2 3h3v11H4z", circle(12f, 13f, 3.5f))
    val Chart = line("chart", "M4 20V10M10 20V4M16 20v-8M22 20H2")
    val Lock = line("lock", "M7 11V8a5 5 0 0 1 10 0v3M5 11h14v10H5z")
    val Share = line("share", circle(18f, 5f, 2.5f), circle(6f, 12f, 2.5f), circle(18f, 19f, 2.5f), "M8.2 10.8l7.6-4.6M8.2 13.2l7.6 4.6")
    val Moon = line("moon", "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5z")
    val Check = line("check", "M5 12l5 5 9-10")
    val Grid = line("grid", "M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z")
    val Similar = line("similar", circle(8f, 12f, 5f), circle(16f, 12f, 5f))
    val Cast = line("cast", "M3 8V5h18v14h-7M3 12a7 7 0 0 1 7 7M3 16a3 3 0 0 1 3 3")
    val Tv = line("tv", "M4 7h16a1 1 0 0 1 1 1v10a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1zM8 3l4 4 4-4")
    val Radio = line("radio", "M4 9h16v11H4zM8 9l9-5", circle(9f, 14.5f, 2.5f), "M15 13h2M15 16h2")
    val Compass = line("compass", circle(12f, 12f, 9f), "M15.5 8.5l-2 5-5 2 2-5z")
    val Home = line("home", "M4 11L12 4l8 7v9h-5v-6H9v6H4z")
    val More = solid("more", circle(12f, 5f, 1.8f), circle(12f, 12f, 1.8f), circle(12f, 19f, 1.8f))
    val Bell = line("bell", "M6 16V11a6 6 0 0 1 12 0v5l2 2H4zM10 21h4")
    val Car = line("car", "M3 13l2-6h14l2 6v5h-3v-2H6v2H3zM6 13h12")
    val Trash = line("trash", "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13")
    val Hide = line("hide", "M3 3l18 18M10.6 6.2A9.7 9.7 0 0 1 12 6c5 0 8.5 4 9.5 6a13 13 0 0 1-2.6 3.4M6.3 7.7A13 13 0 0 0 2.5 12c1 2 4.5 6 9.5 6 1.3 0 2.5-.3 3.6-.7")
    val User = line("user", circle(12f, 8f, 4f), "M4 21a8 8 0 0 1 16 0")
    val Target = line("target", circle(12f, 12f, 8f), circle(12f, 12f, 3f), "M12 2v3M12 19v3M2 12h3M19 12h3")
    val Game = line("game", "M7 7h10a4 4 0 0 1 4 4v2a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4v-2a4 4 0 0 1 4-4zM8 10v4M6 12h4")
    val Qr = line("qr", "M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h2v2M20 14v6h-4")
    val Folder = line("folder", "M3 6h7l2 3h9v10H3z")
    val Mic = line("mic", "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1-6 0V6a3 3 0 0 1 3-3zM5 11a7 7 0 0 0 14 0M12 18v3")
    val Edit = line("edit", "M4 20h4L19 9l-4-4L4 16z")
}
