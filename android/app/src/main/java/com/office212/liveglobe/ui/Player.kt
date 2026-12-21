package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Country
import com.office212.liveglobe.playback.Radio

/** `.now`: the full player. Gradient from raised to night, art with a shadow, name in Karantina, amber play. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FullPlayer(state: AppState, radio: Radio, act: Actions, onClose: () -> Unit, onCountry: (Country) -> Unit) {
    val s = radio.station ?: return
    val country = state.catalog.byA2[s.cc]
    val queue = state.stations[s.cc]?.takeIf { l -> l.any { it.id == s.id } } ?: state.library.favorites.takeIf { l -> l.any { it.id == s.id } } ?: emptyList()
    val idx = queue.indexOfFirst { it.id == s.id }
    val artSize = (minOf(LocalConfiguration.current.screenWidthDp * 0.66f, LocalConfiguration.current.screenHeightDp * 0.34f, 300f)).dp
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to LG.Raised, 0.6f to LG.Night)).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icon.Down, tr("מזעור הנגן", "Minimise the player"), onClose)
            val live = radio.status == Radio.Status.LIVE
            Text(if (live) tr("בשידור חי", "Live") else tr("רדיו", "Radio"), style = T.Small.copy(color = if (live) LG.OnAir else LG.Muted),
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Spacer(Modifier.size(44.dp))
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = LG.Gutter), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.shadow(40.dp, RoundedCornerShape(14.dp), ambientColor = androidx.compose.ui.graphics.Color.Black, spotColor = androidx.compose.ui.graphics.Color.Black)) {
                Art(s.name, s.logo, artSize, radius = 14.dp)
            }
            Spacer(Modifier.height(20.dp))
            Text(s.name, style = T.PlayerName, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (country != null) { Flag(country.a2, 22.dp); Spacer(Modifier.width(8.dp)) }
                val q = s.codec.takeIf { it.isNotEmpty() && !it.equals("unknown", true) }?.let { if (s.bitrate > 0) "$it ${s.bitrate}kbps" else it }
                Text(listOfNotNull(state.countryName(country).ifEmpty { null }, q).joinToString(" · "), style = T.Small)
            }
            if (s.tags.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    s.tags.take(4).forEach { Tag(it) }
                }
            }
            // the dead-station message and the reconnect line sit right under the name, where the eye already is
            if (radio.status == Radio.Status.DEAD || radio.status == Radio.Status.RETRY) {
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().background(LG.Surface, RoundedCornerShape(LG.Radius)).padding(14.dp)) { StatusLine(radio, center = true) }
            }
            Spacer(Modifier.height(22.dp))
            // transport keeps the media order on screen whatever the language, like the site (direction: ltr)
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    IconBtn(Icon.Prev, tr("התחנה הקודמת", "Previous station"), { if (idx > 0) act.play(queue[idx - 1]) }, 56.dp, 32.dp, tint = if (idx > 0) LG.Text else LG.Muted)
                    PlayButton(radio, 72.dp, big = true)
                    IconBtn(Icon.Next, tr("התחנה הבאה", "Next station"), { if (idx >= 0 && idx < queue.size - 1) act.play(queue[idx + 1]) }, 56.dp, 32.dp,
                        tint = if (idx >= 0 && idx < queue.size - 1) LG.Text else LG.Muted)
                }
                Spacer(Modifier.height(16.dp))
                Row(Modifier.widthIn(max = 320.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ico(Icon.Volume, LG.Muted, 24.dp)
                    Spacer(Modifier.width(10.dp))
                    Slider(radio.volume, { radio.changeVolume(it) }, Modifier.weight(1f),
                        thumb = { Box(Modifier.size(20.dp).background(LG.Accent, androidx.compose.foundation.shape.CircleShape)) },
                        track = { st ->
                            Box(Modifier.fillMaxWidth().height(4.dp).background(LG.Line, androidx.compose.foundation.shape.CircleShape)) {
                                Box(Modifier.fillMaxWidth(st.value).fillMaxHeight().background(LG.Accent, androidx.compose.foundation.shape.CircleShape))
                            }
                        })
                }
            }
            Spacer(Modifier.height(14.dp))
            val fav = state.library.isFavorite(s.id)
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(if (fav) tr("במועדפים", "In favourites") else tr("למועדפים", "Favourite"), if (fav) Icon.StarOn else Icon.Star, { state.library.toggleFavorite(s) }, on = fav)
                if (country != null) Pill(tr("עוד מ${state.countryName(country)}", "More from ${state.countryName(country)}"), Icon.Globe, { onCountry(country) })
                Pill(tr("עצירה", "Stop"), Icon.Stop, { radio.stop(); onClose() })
            }
            if (!radio.isTv) SoundTools(state, radio)
            val more = queue.filter { it.id != s.id }.take(12)
            if (more.isNotEmpty() && country != null) {
                Spacer(Modifier.height(28.dp))
                // full-bleed, as on the site: undo the column's side padding for this row
                Column(Modifier.layout { m, c ->
                    val extra = (LG.Gutter * 2).roundToPx()
                    val p = m.measure(c.copy(minWidth = c.maxWidth + extra, maxWidth = c.maxWidth + extra))
                    layout(c.maxWidth, p.height) { p.place(-extra / 2, 0) }
                }) {
                    SectionHead(tr("עוד מ${state.countryName(country)}", "More from ${state.countryName(country)}"))
                    CardRow(more, { state.countryName(country) }, radio.station?.id, radio.status == Radio.Status.LIVE) { act.play(it) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
