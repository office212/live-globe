package com.office212.liveglobe.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.office212.liveglobe.AppState
import com.office212.liveglobe.R
import com.office212.liveglobe.data.Catalog
import com.office212.liveglobe.data.Country
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.data.Text as T
import com.office212.liveglobe.globe.GlobeView
import com.office212.liveglobe.playback.Radio

// The website's palette (style.css): night, surface, raised, line, accent, on-air
val Night = Color(0xFF070A12); val Surface = Color(0xFF0F1422); val Raised = Color(0xFF1A2133); val Line = Color(0xFF262F47)
val Accent = Color(0xFFFFB547); val AccentInk = Color(0xFF241500); val OnAir = Color(0xFFFF4D4D)
val Ink = Color(0xFFECEFF7); val Muted = Color(0xFFA3ABC2)

val Heebo = FontFamily(Font(R.font.heebo_400, FontWeight.Normal), Font(R.font.heebo_500, FontWeight.Medium), Font(R.font.heebo_700, FontWeight.Bold))
val Karantina = FontFamily(Font(R.font.karantina_700, FontWeight.Bold))

@Composable
fun MainScreen(state: AppState, radio: Radio, globe: GlobeView, hud: String, onCountry: (Country) -> Unit, onLanguage: (Boolean) -> Unit) {
    var about by remember { mutableStateOf(false) }
    var showHud by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Night, surface = Surface)) {
        Box(Modifier.fillMaxSize().background(Night)) {
            AndroidView(factory = { globe }, modifier = Modifier.fillMaxSize())

            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                TopBar(state, modifier = Modifier.onGloballyPositioned { globe.renderer.blockTop = it.boundsInRoot().bottom }, onNearMe = { state.home?.let(onCountry) }, onAbout = { about = true })
                if (showHud && hud.isNotEmpty()) Text(hud, color = Color(0xFF9EF0A8), fontSize = 12.sp, fontFamily = Heebo,
                    modifier = Modifier.padding(horizontal = 16.dp).background(Color(0xCC000000), RoundedCornerShape(6.dp)).padding(6.dp, 2.dp))
                Spacer(Modifier.weight(1f))
                Column(Modifier.onGloballyPositioned { globe.renderer.blockBottom = it.boundsInRoot().top.takeIf { t -> it.size.height > 0 } ?: 0f }) {
                AnimatedVisibility(state.selected != null, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    state.selected?.let { CountryPanel(state, radio, it) }
                }
                if (state.selected == null && radio.station == null) Hint()
                MiniPlayer(radio)
                }
            }
            if (about) AboutSheet(state, showHud, onHud = { showHud = it }, onLanguage = onLanguage, onClose = { about = false })
        }
    }
}

@Composable
private fun TopBar(state: AppState, modifier: Modifier = Modifier, onNearMe: () -> Unit, onAbout: () -> Unit) {
    Row(modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.app_name), fontFamily = Karantina, fontWeight = FontWeight.Bold, fontSize = 40.sp, color = Ink, lineHeight = 40.sp)
            Text(stringResource(R.string.tagline), fontFamily = Heebo, fontSize = 14.sp, color = Muted)
        }
        state.home?.let { h ->
            Pill(onClick = onNearMe, desc = stringResource(R.string.near_me)) {
                Text(T.flag(h.a2) + "  " + stringResource(R.string.near_me), fontFamily = Heebo, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = Ink)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(44.dp).clip(CircleShape).background(Surface.copy(alpha = 0.85f)).border(1.dp, Line, CircleShape).clickable(onClick = onAbout), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Info, stringResource(R.string.about), tint = Muted)
        }
    }
}

@Composable
private fun Pill(onClick: () -> Unit, desc: String, content: @Composable () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(Surface.copy(alpha = 0.85f)).border(1.dp, Line, RoundedCornerShape(22.dp))
        .clickable(onClick = onClick).semantics { contentDescription = desc }.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun Hint() {
    val text = if (LocalContext.current.resources.configuration.locales[0].language in listOf("iw", "he")) "געו במדינה כדי לשמוע אותה" else "Tap a country to hear it"
    Box(Modifier.fillMaxWidth().padding(bottom = 16.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Ink, fontFamily = Heebo, fontSize = 15.sp, textAlign = TextAlign.Center,
            modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Surface.copy(alpha = 0.88f)).border(1.dp, Line, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@Composable
private fun CountryPanel(state: AppState, radio: Radio, c: Country) {
    val list = state.stations[c.a2]
    val loading = state.loading[c.a2] == true
    Column(
        Modifier.fillMaxWidth().fillMaxHeight(0.52f).padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 14.dp, bottomEnd = 14.dp))
            .background(Surface).border(1.dp, Line, RoundedCornerShape(22.dp, 22.dp, 14.dp, 14.dp))
    ) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(T.flag(c.a2), fontSize = 26.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(state.countryName(c), fontFamily = Karantina, fontWeight = FontWeight.Bold, fontSize = 32.sp, color = Ink, lineHeight = 32.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                when {
                    list != null -> Text(stringResource(R.string.stations_count, list.size), fontFamily = Heebo, fontSize = 14.sp, color = Muted)
                    loading -> Text(stringResource(R.string.loading_stations), fontFamily = Heebo, fontSize = 14.sp, color = Muted)
                }
            }
            if (loading && list != null) CircularProgressIndicator(Modifier.size(18.dp), color = Accent, strokeWidth = 2.dp)
            Box(Modifier.size(44.dp).clip(CircleShape).clickable { state.select(null) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, stringResource(R.string.close), tint = Muted)
            }
        }
        when {
            list == null && loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            list == null && state.failed[c.a2] == true -> Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(stringResource(R.string.load_failed), color = Ink, fontFamily = Heebo, fontSize = 16.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Pill(onClick = { state.load(c.a2, force = true) }, desc = "") { Text(stringResource(R.string.retry), color = Accent, fontFamily = Heebo, fontWeight = FontWeight.Medium) }
            }
            list != null && list.isEmpty() -> Text(stringResource(R.string.no_stations), color = Muted, fontFamily = Heebo, modifier = Modifier.padding(24.dp))
            list != null -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 8.dp)) {
                items(list, key = { it.id }) { s -> StationRow(s, playing = radio.station?.id == s.id) { radio.play(s, state.countryName(c)) } }
            }
        }
    }
}

@Composable
private fun StationRow(s: Station, playing: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).background(if (playing) Raised else Color.Transparent).padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Logo(s.name, s.logo, 46)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.name, color = if (playing) Accent else Ink, fontFamily = Heebo, fontWeight = FontWeight.Medium, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(s.tags.firstOrNull(), s.codec.takeIf { it.isNotEmpty() && !it.equals("unknown", true) }?.let { c -> if (s.bitrate > 0) "$c ${s.bitrate}kbps" else c }).joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, color = Muted, fontFamily = Heebo, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (playing) Box(Modifier.size(10.dp).clip(CircleShape).background(OnAir))
    }
}

@Composable
fun Logo(name: String, url: String, sizeDp: Int) {
    val hue = ((name.hashCode() and 0xffff) % 360).toFloat()
    val letters = name.split(' ').filter { it.isNotEmpty() }.take(2).joinToString("") { it.take(1) }.uppercase()
    Box(Modifier.size(sizeDp.dp).clip(RoundedCornerShape(10.dp))
        .background(Brush.linearGradient(listOf(Color.hsv(hue, .55f, .42f), Color.hsv((hue + 40) % 360, .6f, .22f)))),
        contentAlignment = Alignment.Center) {
        Text(letters, color = Color.White, fontFamily = Karantina, fontWeight = FontWeight.Bold, fontSize = (sizeDp * 0.48).sp)
        if (url.isNotEmpty()) AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.0f)))
    }
}

@Composable
private fun MiniPlayer(radio: Radio) {
    val s = radio.station ?: return
    val status = when (radio.status) {
        Radio.Status.CONNECTING -> stringResource(R.string.connecting)
        Radio.Status.LIVE -> stringResource(R.string.live)
        Radio.Status.PAUSED -> stringResource(R.string.paused)
        Radio.Status.RETRY -> stringResource(R.string.reconnecting, radio.attempt)
        Radio.Status.DEAD -> stringResource(R.string.station_dead)
        Radio.Status.IDLE -> ""
    }
    val statusColor = when (radio.status) { Radio.Status.LIVE -> OnAir; Radio.Status.DEAD -> Color(0xFFFF8A80); else -> Muted }
    Row(Modifier.fillMaxWidth().padding(8.dp).clip(RoundedCornerShape(18.dp)).background(Surface).border(1.dp, Line, RoundedCornerShape(18.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Logo(s.name, s.logo, 52)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(s.name, color = Ink, fontFamily = Heebo, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(status, color = statusColor, fontFamily = Heebo, fontSize = 14.sp, maxLines = 3)
        }
        Spacer(Modifier.width(8.dp))
        val playing = radio.status == Radio.Status.LIVE || radio.status == Radio.Status.CONNECTING || radio.status == Radio.Status.RETRY
        Box(Modifier.size(56.dp).clip(CircleShape).background(Accent).clickable { radio.toggle() }
            .semantics { contentDescription = if (playing) "pause" else "play" }, contentAlignment = Alignment.Center) {
            if (radio.status == Radio.Status.CONNECTING || radio.status == Radio.Status.RETRY) CircularProgressIndicator(Modifier.size(26.dp), color = AccentInk, strokeWidth = 3.dp)
            else Icon(if (playing) PauseIcon else Icons.Filled.PlayArrow, null, tint = AccentInk, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(44.dp).clip(CircleShape).clickable { radio.stop() }.semantics { contentDescription = "stop" }, contentAlignment = Alignment.Center) {
            Icon(StopIcon, stringResource(R.string.stop), tint = Muted)
        }
    }
}

@Composable
private fun AboutSheet(state: AppState, showHud: Boolean, onHud: (Boolean) -> Unit, onLanguage: (Boolean) -> Unit, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0xB3000000)).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp).clip(RoundedCornerShape(20.dp)).background(Surface).border(1.dp, Line, RoundedCornerShape(20.dp)).clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) {}.padding(20.dp)) {
            Text(stringResource(R.string.app_name), fontFamily = Karantina, fontWeight = FontWeight.Bold, fontSize = 34.sp, color = Ink)
            val cat = state.catalog
            val src = stringResource(when (cat.source) { Catalog.Source.BUNDLED -> R.string.source_bundled; Catalog.Source.CACHED -> R.string.source_cached; Catalog.Source.NETWORK -> R.string.source_network })
            Text(stringResource(R.string.catalog_info, cat.version, cat.updated, src), color = Ink, fontFamily = Heebo, fontSize = 15.sp)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.stage_note), color = Muted, fontFamily = Heebo, fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.fps_hud), color = Ink, fontFamily = Heebo, modifier = Modifier.weight(1f))
                Switch(showHud, onHud, colors = SwitchDefaults.colors(checkedTrackColor = Accent, checkedThumbColor = AccentInk))
            }
            Spacer(Modifier.height(8.dp))
            Row {
                Pill(onClick = { onLanguage(true) }, desc = "עברית") { Text("עברית", color = if (state.hebrew) Accent else Ink, fontFamily = Heebo, fontWeight = FontWeight.Medium) }
                Spacer(Modifier.width(8.dp))
                Pill(onClick = { onLanguage(false) }, desc = "English") { Text("English", color = if (!state.hebrew) Accent else Ink, fontFamily = Heebo, fontWeight = FontWeight.Medium) }
            }
            Spacer(Modifier.height(8.dp))
            Text("Earth imagery: NASA Blue Marble and Black Marble. Stations: Radio Browser.", color = Muted, fontFamily = Heebo, fontSize = 12.sp,
                style = TextStyle(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr), modifier = Modifier.fillMaxWidth())
        }
    }
}

val PauseIcon: ImageVector = ImageVector.Builder("pause", 24.dp, 24.dp, 24f, 24f).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
    moveTo(6f, 5f); lineTo(10f, 5f); lineTo(10f, 19f); lineTo(6f, 19f); close()
    moveTo(14f, 5f); lineTo(18f, 5f); lineTo(18f, 19f); lineTo(14f, 19f); close()
}.build()
val StopIcon: ImageVector = ImageVector.Builder("stop", 24.dp, 24.dp, 24f, 24f).path(fill = androidx.compose.ui.graphics.SolidColor(Color.Black)) {
    moveTo(6f, 6f); lineTo(18f, 6f); lineTo(18f, 18f); lineTo(6f, 18f); close()
}.build()
