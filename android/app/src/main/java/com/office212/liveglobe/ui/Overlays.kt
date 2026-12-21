package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.BuildConfig
import com.office212.liveglobe.data.Catalog
import com.office212.liveglobe.data.Country
import com.office212.liveglobe.data.Search
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.data.Text as Tx
import com.office212.liveglobe.playback.Radio
import kotlinx.coroutines.delay

/** `.overlay-head`: back chevron and a Karantina title. */
@Composable
fun OverlayHead(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icon.Back, tr("חזרה", "Back"), onBack, mirrorInLtr = true)
        Spacer(Modifier.width(4.dp))
        Text(title, style = T.Title, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** `.field`: 46dp, radius 8, surface, a line border that turns amber with focus. */
@Composable
fun Field(value: String, onChange: (String) -> Unit, hint: String, autofocus: Boolean = false) {
    var focused by remember { mutableStateOf(false) }
    val fr = remember { FocusRequester() }
    if (autofocus) LaunchedEffect(Unit) { delay(250); fr.requestFocus() }
    Row(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 6.dp).height(48.dp).clip(RoundedCornerShape(LG.Radius))
        .background(LG.Surface).border(1.dp, if (focused) LG.Accent else LG.Line, RoundedCornerShape(LG.Radius)).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(hint, style = T.Body.copy(color = LG.Muted), maxLines = 1)
            BasicTextField(value, onChange, singleLine = true, textStyle = T.Body, cursorBrush = SolidColor(LG.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().focusRequester(fr).onFocusChanged { focused = it.isFocused })
        }
        if (value.isNotEmpty()) IconBtn(Icon.Close, tr("ניקוי", "Clear"), { onChange("") }, 40.dp, 20.dp)
    }
}

@Composable
private fun CountryRow(state: AppState, c: Country, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).press(onClick, scaleTo = 0.985f).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Flag(c.a2, 30.dp)
        Spacer(Modifier.width(12.dp))
        Text(state.countryName(c), style = T.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        val n = state.count(c.a2)
        if (n > 0) Text(n.toString(), style = T.Sub)
    }
}

@Composable
fun CountriesScreen(state: AppState, onBack: () -> Unit, onPick: (Country) -> Unit) {
    var q by remember { mutableStateOf("") }
    val he = LocalHebrew.current
    val all = remember(state.catalog, state.counts, he) {
        val col = java.text.Collator.getInstance(java.util.Locale(if (he) "he" else "en"))
        state.catalog.countries.filter { (state.counts[it.a2] ?: 0) > 0 || state.counts.isEmpty() }.sortedWith { a, b -> col.compare(a.name(he), b.name(he)) }
    }
    val shown = if (q.isBlank()) all else Search.countries(state.catalog, q).ifEmpty { all.filter { Tx.norm(it.name(he)).contains(Tx.norm(q)) } }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("מדינות", "Countries"), onBack)
        Field(q, { q = it }, tr("שם של מדינה", "Country name"))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (q.isBlank()) state.home?.let { h ->
                item { SectionHead(tr("קרוב אליי", "Near me")) }
                item { CountryRow(state, h) { onPick(h) } }
                item { Spacer(Modifier.height(12.dp)); SectionHead(tr("כל המדינות", "All countries")) }
            }
            items(shown, key = { it.a2 }) { c -> CountryRow(state, c) { onPick(c) } }
        }
    }
}

@Composable
fun SearchScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit, onCountry: (Country) -> Unit) {
    var q by remember { mutableStateOf("") }
    var remote by remember { mutableStateOf<List<Station>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { state.home?.let { state.load(it.a2); state.loadTv(it.a2) } } // the dictionary's stations need their country's lists
    LaunchedEffect(q) {
        remote = emptyList()
        if (Tx.norm(q).length < 2) return@LaunchedEffect
        delay(380); busy = true
        remote = try { state.radio.searchName(state.catalog, q.trim()) } catch (e: Exception) { emptyList() }
        busy = false
    }
    val best = Search.aliases(state.catalog, q, kind = null).mapNotNull { state.resolve(it) }
    val countries = Search.countries(state.catalog, q)
    val seen = best.map { it.id }.toMutableSet()
    val local = Search.stations(state.stations.values.flatten() + state.tvStations.values.flatten(), q).filter { seen.add(it.id) }
    val more = remote.filter { seen.add(it.id) && seen.add("u:" + Tx.urlKey(it.url)) }

    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("חיפוש", "Search"), onBack)
        Field(q, { q = it }, tr("תחנה, מדינה או שם בעברית", "Station or country"), autofocus = true)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (Tx.norm(q).length < 2) {
                item { Spacer(Modifier.height(8.dp)); SectionHead(tr("מחפשים הרבה", "Popular searches")) }
                item {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(Modifier.padding(horizontal = LG.Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("גלגלצ", "כאן 88", "קול ברמה", "103FM", "גלי צה\"ל", "כאן ב'", "BBC", "Jazz").forEach { s -> QChip(s, { q = s }) }
                    }
                }
                return@LazyColumn
            }
            if (best.isNotEmpty()) {
                item { SectionHead(tr("הכי מתאים", "Best match")) }
                items(best, key = { "b" + it.id }) { s -> ResultRow(state, radio, s, act) }
            }
            if (countries.isNotEmpty()) {
                item { Spacer(Modifier.height(10.dp)); SectionHead(tr("מדינות", "Countries")) }
                items(countries, key = { "c" + it.a2 }) { c -> CountryRow(state, c) { onCountry(c) } }
            }
            if (local.isNotEmpty() || more.isNotEmpty()) {
                item { Spacer(Modifier.height(10.dp)); SectionHead(tr("תחנות", "Stations")) }
                items(local + more, key = { "s" + it.id }) { s -> ResultRow(state, radio, s, act) }
            }
            if (busy) item { SkeletonRows(3) }
            else if (best.isEmpty() && countries.isEmpty() && local.isEmpty() && more.isEmpty())
                item { EmptyNote(tr("לא מצאנו את \"$q\". אפשר לנסות שם אחר, באנגלית או בעברית.", "Nothing found for \"$q\". Try another spelling.")) }
        }
    }
}

@Composable
private fun ResultRow(state: AppState, radio: Radio, s: Station, act: Actions) {
    if (s.isTv) { TvRow(state, s, radio.station?.id == s.id, radio.status == Radio.Status.LIVE, LocalHebrew.current) { act.play(s) }; return }
    val c = state.catalog.byA2[s.cc]
    StationRow(s, listOfNotNull(state.countryName(c).ifEmpty { null }, stationSub(s).ifEmpty { null }).joinToString(" · "),
        radio.station?.id == s.id, radio.status == Radio.Status.LIVE) { act.play(s) }
}

@Composable
fun LibraryScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit, onExplore: () -> Unit) {
    val lib = state.library
    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("ספרייה", "Library"), onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            item { Spacer(Modifier.height(6.dp)); SectionHead(tr("המועדפים שלי", "My favourites")) }
            if (lib.favorites.isEmpty()) item { EmptyNote(tr("עוד אין מועדפים. הכוכב בנגן שומר תחנה כאן.", "No favourites yet. The star in the player keeps a station here."), tr("לגלות תחנות", "Find stations"), onExplore) }
            items(lib.favorites.toList(), key = { "f" + it.id }) { s -> ResultRow(state, radio, s, act) }
            item { Spacer(Modifier.height(16.dp)); SectionHead(tr("האזנתם לאחרונה", "Recently played")) }
            if (lib.recent.isEmpty()) item { EmptyNote(tr("התחנות שתאזינו להן יופיעו כאן.", "Stations you listen to will show up here.")) }
            items(lib.recent.toList(), key = { "r" + it.id }) { s -> ResultRow(state, radio, s, act) }
        }
    }
}

/** `.settings`: a bordered list of rows on surface, the amber switch. */
@Composable
fun SettingsScreen(state: AppState, showHud: Boolean, onHud: (Boolean) -> Unit, act: Actions, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("הגדרות", "Settings"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = LG.Gutter, vertical = 8.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, LG.Line, RoundedCornerShape(10.dp))) {
                SetRow(tr("שפה", "Language"), tr("עברית מימין לשמאל, או אנגלית", "Hebrew right to left, or English")) {
                    Seg(listOf("עברית", "English"), if (state.hebrew) 0 else 1) { act.language(it == 0) }
                }
                SetRow(tr("תצוגת קצב פריימים", "Frame rate display"), tr("מציגה מעל הגלובוס כמה פריימים בשנייה הוא מצייר", "Shows how many frames a second the globe draws")) {
                    LgSwitch(showHud, onHud, tr("תצוגת קצב פריימים", "Frame rate display"))
                }
                val cat = state.catalog
                val src = when (cat.source) { Catalog.Source.BUNDLED -> tr("מובנית באפליקציה", "built into the app"); Catalog.Source.CACHED -> tr("עותק שמור", "saved copy"); Catalog.Source.NETWORK -> tr("הורדה עכשיו", "downloaded now") }
                SetRow(tr("רשימת התחנות", "Station list"), tr("גרסה ${cat.version}, עודכנה ${cat.updated} ($src). אותה רשימה שהאתר קורא.", "Version ${cat.version}, updated ${cat.updated} ($src). The same list the website reads."), null)
                SetRow(tr("גרסת האפליקציה", "App version"), BuildConfig.VERSION_NAME, null)
            }
            Spacer(Modifier.height(18.dp))
            Text(tr("בלי פרסומות, בלי חשבון ובלי מעקב. המועדפים נשמרים רק בטלפון.", "No ads, no account, no tracking. Favourites stay on this phone."), style = T.Small)
            Spacer(Modifier.height(10.dp))
            Text(tr("צילומי כדור הארץ: NASA Blue Marble ו־Black Marble. תחנות: Radio Browser. גופנים: Heebo ו־Karantina.",
                "Earth imagery: NASA Blue Marble and Black Marble. Stations: Radio Browser. Fonts: Heebo and Karantina."), style = T.Sub)
        }
    }
}

@Composable
private fun SetRow(title: String, help: String, control: (@Composable () -> Unit)?) {
    Row(Modifier.fillMaxWidth().background(LG.Surface).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.Name)
            Text(help, style = T.Sub)
        }
        if (control != null) { Spacer(Modifier.width(12.dp)); control() }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(LG.Line))
}
