package com.office212.liveglobe.ui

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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Browse
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.playback.Radio

/** One round of the guessing game, kept outside the screen so tests can show a round in progress. */
class GameRound(val station: Station, val options: List<String>, val right: String)

/** ids of the mystery station start with "g:" so history, statistics and the globe can leave it out */
fun isMystery(s: Station?) = s?.id?.startsWith("g:") == true

private val RIGHT = Color(0xFF4FD17A)

/**
 * "נחשו את המדינה" / "נחשו את השפה" (discover.js openGame): a random station plays as "תחנה מסתורית" with its name and logo hidden;
 * four flags (or four languages) to choose from; score, personal best (kept per game), round; leaving stops the mystery station.
 */
@Composable
fun GameScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val mode = state.gameMode
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // best scores per profile, as the site keeps lg.best.<mode> in the profile's storage
    val prefs = remember { com.office212.liveglobe.data.Profiles.current(ctx).let { p -> ctx.getSharedPreferences(if (p.isEmpty()) "game" else "game-$p", android.content.Context.MODE_PRIVATE) } }
    var score by remember(mode) { mutableIntStateOf(0) }
    var best by remember(mode) { mutableIntStateOf(prefs.getInt("best.$mode", 0)) }
    var round by remember(mode) { mutableIntStateOf(0) }
    var cur by remember(mode) { mutableStateOf<GameRound?>(testRound) }
    var pick by remember(mode) { mutableStateOf<String?>(null) }
    var busy by remember(mode) { mutableStateOf(false) }
    var trigger by remember(mode) { mutableIntStateOf(if (testRound != null) -1 else 0) }

    LaunchedEffect(mode, trigger) {
        if (trigger < 0) return@LaunchedEffect
        busy = true; pick = null; cur = null
        try {
            val pool = state.radio.query(state.catalog, emptyMap(), "random", 0, 60)
                .let { state.visible(it) }.filter { !it.geoBlocked && it.url.startsWith("http") }
                .filter { s -> if (mode == "country") state.catalog.byA2[s.cc] != null else langOf(s) != null }.shuffled()
            val s = pool.firstOrNull() ?: throw IllegalStateException()
            val right = if (mode == "country") s.cc else langOf(s)!!
            val all = if (mode == "country") (state.counts.keys.ifEmpty { state.catalog.byA2.keys }).filter { state.catalog.byA2[it] != null } else Browse.langs.map { it.code }
            cur = GameRound(s, (listOf(right) + all.filter { it != right }.shuffled().take(3)).shuffled(), right)
            round++
            state.tvOpen = false
            radio.play(s.copy(id = "g:" + s.id, name = if (he) "תחנה מסתורית" else "Mystery station", logo = "", tags = emptyList(), cc = "", lat = null, lng = null), "")
        } catch (e: Exception) { state.toast(if (he) "לא הצלחנו להגריל תחנה. נסו שוב" else "Couldn't draw a station. Try again") }
        busy = false
    }
    // leaving the game stops the mystery station (the site's onClose: player.stop())
    DisposableEffect(Unit) { onDispose { if (isMystery(radio.station)) radio.stop() } }

    fun label(o: String) = if (mode == "country") state.countryName(state.catalog.byA2[o]) else Browse.langs.firstOrNull { it.code == o }?.name(he) ?: o

    Column(Modifier.fillMaxSize()) {
        OverlayHead(if (mode == "country") tr("נחשו את המדינה", "Guess the country") else tr("נחשו את השפה", "Guess the language"), onBack)
        Box(Modifier.padding(horizontal = LG.Gutter, vertical = 4.dp)) {
            Seg(listOf(tr("מדינה", "Country"), tr("שפה", "Language")), if (mode == "country") 0 else 1) { i ->
                val m = if (i == 0) "country" else "lang"; if (m != mode) { if (isMystery(radio.station)) radio.stop(); state.gameMode = m }
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 10.dp, bottom = 28.dp + LocalFloatPad.current)) {
            KpiGrid(listOf("$score" to tr("ניקוד", "Score"), "$best" to tr("שיא", "Best"), "$round" to tr("סיבוב", "Round")), columns = 3)
            val r = cur
            if (r == null) {
                EmptyNote(if (busy) tr("מגרילים תחנה…", "Drawing a station…") else tr("לא הצלחנו להגריל תחנה.", "Couldn't draw a station."),
                    if (busy) null else tr("לנסות שוב", "Try again")) { trigger++ }
                return@Column
            }
            Text(if (mode == "country") tr("מאיזו מדינה משדרת התחנה שמתנגנת?", "Which country is the playing station broadcasting from?")
                else tr("באיזו שפה משדרת התחנה שמתנגנת?", "What language is the playing station broadcasting in?"),
                style = T.Body.copy(fontSize = 20.sp, lineHeight = 28.sp), modifier = Modifier.padding(start = LG.Gutter, end = LG.Gutter, top = 18.dp, bottom = 12.dp))
            Column(Modifier.padding(horizontal = LG.Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (o in r.options) {
                    val done = pick != null
                    val ok = done && o == r.right; val bad = done && o == pick && o != r.right
                    val shape = RoundedCornerShape(if (LG.sharp) 2.dp else 12.dp)
                    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(shape)
                        .background(when { ok -> RIGHT.copy(alpha = .16f); bad -> LG.OnAir.copy(alpha = .14f); else -> LG.Surface })
                        .border(1.dp, when { ok -> RIGHT; bad -> LG.OnAir; else -> LG.Line }, shape)
                        .press({
                            if (pick == null) {
                                pick = o
                                if (o == r.right) { score++; if (score > best) { best = score; prefs.edit().putInt("best.$mode", best).apply() } } else score = 0
                            }
                        }, label(o), shape).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (mode == "country") { Flag(o, 40.dp); Spacer(Modifier.width(12.dp)) }
                        Text(label(o), style = T.Name.copy(fontSize = 18.sp), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        if (ok) Ico(Icon.Check, RIGHT, 22.dp)
                    }
                }
            }
            if (pick != null) {
                val country = state.countryName(state.catalog.byA2[r.station.cc])
                Text((if (pick == r.right) tr("נכון!", "Right!") else tr("לא הפעם.", "Not this time.")) + " " + tr("זו ${r.station.name}, $country.", "It's ${r.station.name}, $country."),
                    style = T.Body.copy(fontSize = 17.sp), modifier = Modifier.padding(start = LG.Gutter, end = LG.Gutter, top = 16.dp, bottom = 10.dp))
                Row(Modifier.padding(horizontal = LG.Gutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn(tr("התחנה הבאה", "Next station"), { trigger++ }, icon = Icon.Next)
                    val fav = state.library.isFavorite(r.station.id)
                    Btn(if (fav) tr("במועדפים", "In favourites") else tr("להוסיף למועדפים", "Add to favourites"), {
                        state.library.toggleFavorite(r.station)
                        state.toast(if (!fav) (if (he) "נוסף למועדפים" else "Added to favourites") else (if (he) "הוסר מהמועדפים" else "Removed from favourites"))
                    }, primary = false, icon = if (fav) Icon.StarOn else Icon.Star)
                }
            } else {
                Text(tr("לדלג על התחנה", "Skip this station"), style = T.Name.copy(color = LG.Accent),
                    modifier = Modifier.padding(horizontal = LG.Gutter, vertical = 14.dp).press({ trigger++ }).padding(vertical = 6.dp, horizontal = 2.dp))
            }
        }
    }
}

/** the station's language as one of the site's LANGS codes, or null when it isn't one of them */
private fun langOf(s: Station): String? = s.language.lowercase().let { l -> if (l.isEmpty()) null else Browse.langs.firstOrNull { it.rb == l }?.code }

/** For screenshots: a round to show without the network. */
var testRound: GameRound? = null
