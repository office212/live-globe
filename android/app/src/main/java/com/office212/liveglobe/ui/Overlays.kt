package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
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
    // the keyboard goes with the field: leaving the page while typing must not leave it open over the globe
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    DisposableEffect(Unit) { onDispose { if (focused) kb?.hide() } }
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

/** Countries for a query: a 2-letter code first ("IL", "us"), then Hebrew or English names, ignoring punctuation (app.js matchCountry). */
fun matchCountries(state: AppState, q: String): List<Country> {
    val t = q.trim().replace(Regex("[^A-Za-z]"), "")
    val byCode = if (t.length == 2 && q.trim().length <= 3) state.catalog.byA2[t.uppercase()]?.takeIf { it.a2 != "AQ" } else null
    return (listOfNotNull(byCode) + Search.countries(state.catalog, q)).distinctBy { it.a2 }.take(6)
}

/** The picker's match (app.js matchCountry): part of the Hebrew or English name without punctuation, or the two-letter code. */
fun countryMatches(c: Country, q: String): Boolean {
    val t = q.trim(); val n = Tx.norm(t)
    return (n.length >= 2 && (Tx.norm(c.he).contains(n) || Tx.norm(c.en).contains(n))) || c.he.contains(t) || c.en.contains(t, true) || c.a2.equals(t, true)
}

@Composable
private fun CountryRow(state: AppState, c: Country, detail: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).press(onClick, scaleTo = 0.985f).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Flag(c.a2, 30.dp)
        Spacer(Modifier.width(12.dp))
        val n = state.count(c.a2)
        if (detail) {
            // search results spell out both numbers, so a radio count is never mistaken for everything the country has
            LaunchedEffect(c.a2) { state.loadTv(c.a2) }
            val tv = state.tvStations[c.a2]?.let { state.visible(it).size } ?: 0
            val tvDone = state.tvStations.containsKey(c.a2) || state.tvFailed[c.a2] == true
            val he = LocalHebrew.current
            val line = listOfNotNull(if (n > 0) (if (he) "${num(n)} תחנות רדיו" else "${num(n)} radio stations") else null, if (tv > 0) (if (he) "${num(tv)} ערוצי טלוויזיה" else "${num(tv)} TV channels") else null).joinToString(" · ")
                .ifEmpty { if (tvDone) (if (he) "אין שידורים פתוחים" else "No open broadcasts") else "" }
            Column(Modifier.weight(1f)) {
                Text(state.countryName(c), style = T.Body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (line.isNotEmpty()) Text(line, style = T.Sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Text(state.countryName(c), style = T.Body, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (n > 0) Text(num(n), style = T.Sub)
        }
    }
}

@Composable
fun CountriesScreen(state: AppState, continent: String, forHome: Boolean, onBack: () -> Unit, onPick: (Country) -> Unit) {
    var q by remember { mutableStateOf("") }
    val he = LocalHebrew.current
    val all = remember(state.catalog, he) {
        val col = java.text.Collator.getInstance(java.util.Locale(if (he) "he" else "en"))
        state.catalog.countries.filter { it.continent != "AN" }.sortedWith { a, b -> col.compare(a.name(he), b.name(he)) }
    }
    var cont by remember { mutableStateOf(continent) }
    val conts = listOf("" to tr("הכול", "All")) + com.office212.liveglobe.data.Browse.continents.map { (k, v) -> k to (if (he) v.first else v.second) }
    val base = if (cont.isEmpty()) all else all.filter { it.continent == cont }
    val shown = if (q.isBlank()) base else base.filter { countryMatches(it, q) }.sortedBy { if (it.a2.equals(q.trim(), true)) 0 else 1 }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(if (forHome) tr("בחירת מדינת הבית", "Choose your home country") else tr("בחירת מדינה", "Choose a country"), onBack)
        Field(q, { q = it }, tr("שם המדינה, גם באנגלית", "Country name, in any language"))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            conts.forEach { (k, n) -> QChip(n, { cont = k }, on = cont == k) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (q.isBlank() && cont.isEmpty()) state.home?.let { h ->
                item { SectionHead(tr("קרוב אליי", "Near me")) }
                item { CountryRow(state, h) { onPick(h) } }
                item { Spacer(Modifier.height(12.dp)); SectionHead(tr("כל המדינות", "All countries")) }
            }
            if (shown.isEmpty()) item { EmptyNote(tr("לא מצאנו מדינה בשם \"$q\".", "We found no country called \"$q\".")) }
            items(shown, key = { it.a2 }) { c -> CountryRow(state, c) { onPick(c) } }
        }
    }
}

/** The site's search page: dictionary first, filters, recent searches, ideas, voice, pin to home, library matches, "did you mean". */
@Composable
fun SearchScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit, initial: String = "") {
    val onCountry: (Country) -> Unit = { state.home(); act.openCountry(it) }
    val he = LocalHebrew.current
    fun l(h: String, e: String) = if (he) h else e
    var q by remember { mutableStateOf(initial) }
    var kind by remember { mutableStateOf("") }      // "" | radio | tv
    var cc by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("") }
    var hq by remember { mutableStateOf("") }
    var tvCat by remember { mutableStateOf("") }
    var remote by remember { mutableStateOf<List<Station>>(emptyList()) }
    var tvIndex by remember { mutableStateOf<List<Station>>(emptyList()) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val voice = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { q = it }
            ?: run { if (r.resultCode != android.app.Activity.RESULT_CANCELED) state.toast(l("לא הצלחנו לשמוע. נסו שוב", "Didn't catch that. Try again")) }
    }
    val hasVoice = remember { android.speech.SpeechRecognizer.isRecognitionAvailable(state.ctx) }
    LaunchedEffect(Unit) { listOfNotNull("IL", state.home?.a2, state.focus?.a2).distinct().forEach { state.load(it); state.loadTv(it) } }
    LaunchedEffect(cc) { if (cc.isNotEmpty()) { state.load(cc); state.loadTv(cc) } }
    // remembered 1.5 s after typing stops, as on the site
    LaunchedEffect(q) { if (Tx.norm(q).length >= 2) { delay(1500); state.library.searched(q.trim()) } }
    LaunchedEffect(q, kind, cc, lang, hq) {
        remote = emptyList(); failed = false
        if (Tx.norm(q).length < 2) return@LaunchedEffect
        delay(300); busy = true
        val params = buildMap { if (cc.isNotEmpty()) put("countrycode", cc); if (lang.isNotEmpty()) put("language", lang); if (hq.isNotEmpty()) put("bitrateMin", hq) }
        var bad = 0; val got = ArrayList<Station>()
        if (kind != "tv") for (t in listOf(q.trim()) + Search.aliasQueries(state.catalog, q)) {
            try { got += state.busy { state.radio.query(state.catalog, params + ("name" to t), "clicks", 0, 80) } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { bad++ }
        }
        if (kind != "radio" && tvIndex.isEmpty()) tvIndex = try { state.busy { state.tv.index(state.catalog) } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { bad++; emptyList() }
        remote = got; failed = bad > 0; busy = false
    }
    val nq = Tx.norm(q)
    val passR = { s: Station -> (cc.isEmpty() || s.cc == cc) && (hq.isEmpty() || s.bitrate >= hq.toInt()) && (lang.isEmpty() || s.language.contains(lang, true)) }
    val passT = { s: Station -> (cc.isEmpty() || s.cc == cc) && (tvCat.isEmpty() || s.group.equals(tvCat, true) || s.tags.any { it.equals(tvCat, true) }) }
    val wantR = kind != "tv"; val wantT = kind != "radio"
    val best = Search.aliases(state.catalog, q, kind = kind.ifEmpty { null }).mapNotNull { state.resolve(it) }.filter { if (it.isTv) wantT && passT(it) else wantR && passR(it) }
    val seen = best.map { it.id }.toMutableSet()
    val countries = if (kind.isEmpty() && tvCat.isEmpty()) matchCountries(state, q) else emptyList()
    val mine = if (nq.length < 2) emptyList() else state.visible((state.library.favorites + state.library.custom).distinctBy { it.id })
        .filter { Search.scoreItem(it.name, q, state.library.nameOf(it).takeIf { n -> n != it.name }) >= 2 }
    val rPool = state.stations.values.flatten().filter(passR)
    val tPool = state.tvStations.values.flatten().filter(passT)
    val radioRes = if (!wantR || nq.length < 2) emptyList() else state.visible((Search.matchList(rPool, q, 2) + remote.filter(passR) +
        (if (Search.isHe(q)) Search.matchList(rPool.filter { it.cc == "IL" }, q, 1) else emptyList())).filter { seen.add(it.id) && seen.add("u:" + Tx.urlKey(it.url)) })
    val tvRes = if (!wantT || nq.length < 2) emptyList() else state.visible((Search.matchList(tPool, q, 2) + Search.matchList(tvIndex.filter(passT), q, 2) +
        Search.aliasQueries(state.catalog, q).flatMap { Search.matchList(tvIndex.filter(passT), it, 2) } +
        (if (Search.isHe(q)) Search.matchList(tPool.filter { it.cc == "IL" }, q, 1) else emptyList())).filter { seen.add(it.id) })
    fun pick(title: String, opts: List<Pair<String, String>>, cur: String, set: (String) -> Unit) {
        state.sheet = SheetSpec(title, opts.map { (v, n) -> SheetItem(n, if (v == cur) Icon.Check else null, on = v == cur) { set(v) } })
    }
    val ccs = (listOfNotNull(state.focus?.a2) + state.library.visited + listOf("IL", "US", "GB", "FR", "DE")).distinct().filter { state.catalog.byA2[it] != null }
    val langName = com.office212.liveglobe.data.Browse.langs.firstOrNull { it.rb == lang }?.name(he)
    val catName = com.office212.liveglobe.data.Browse.tvCats[tvCat]?.let { if (he) it.first else it.second }

    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("חיפוש", "Search"), onBack)
        Field(q, { q = it }, tr("תחנה, ערוץ או מדינה", "Station, channel or country"), autofocus = initial.isEmpty())
        // the site's search tools
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Seg(listOf(l("הכול", "All"), l("רדיו", "Radio"), l("טלוויזיה", "TV")), listOf("", "radio", "tv").indexOf(kind)) { kind = listOf("", "radio", "tv")[it] }
            ToolBtn(if (cc.isEmpty()) l("כל המדינות", "All countries") else state.countryName(state.catalog.byA2[cc]), Icon.Globe, cc.isNotEmpty()) {
                pick(l("מדינה", "Country"), listOf("" to l("כל המדינות", "All countries")) + ccs.map { it to state.countryName(state.catalog.byA2[it]) }, cc) { cc = it } }
            if (kind != "tv") {
                ToolBtn(langName ?: l("כל השפות", "All languages"), null, lang.isNotEmpty()) {
                    pick(l("שפה", "Language"), listOf("" to l("כל השפות", "All languages")) + com.office212.liveglobe.data.Browse.langs.map { it.rb to it.name(he) }, lang) { lang = it } }
                ToolBtn(when (hq) { "128" -> "128 kbps+"; "256" -> "256 kbps+"; else -> l("כל איכות", "Any quality") }, null, hq.isNotEmpty()) {
                    pick(l("איכות", "Quality"), listOf("" to l("כל איכות", "Any quality"), "128" to l("128 kbps ומעלה", "128 kbps and up"), "256" to l("256 kbps ומעלה", "256 kbps and up")), hq) { hq = it } }
            }
            if (kind != "radio") ToolBtn(catName ?: l("כל הקטגוריות", "All categories"), Icon.Tv, tvCat.isNotEmpty()) {
                pick(l("קטגוריה", "Category"), listOf("" to l("כל הקטגוריות", "All categories")) + com.office212.liveglobe.data.Browse.tvCats.map { (k, v) -> k to (if (he) v.first else v.second) }, tvCat) { tvCat = it } }
            if (hasVoice) ToolBtn(l("חיפוש קולי", "Voice search"), Icon.Mic) {
                runCatching { voice.launch(android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, if (he) "he-IL" else "en-US")) }
                    .onFailure { state.toast(l("החיפוש הקולי לא זמין במכשיר", "Voice search isn't available on this phone")) } }
            if (nq.length >= 2) {
                val def = com.office212.liveglobe.data.ListDef("q", q.trim(), l("חיפוש: ", "Search: ") + q.trim())
                val pinned = state.library.isPinned(def)
                ToolBtn(l("הצמדת החיפוש", "Pin this search"), Icon.Target, pinned) {
                    val on = state.library.togglePinList(def); state.toast(if (on) l("החיפוש הוצמד לדף הבית", "Pinned to home") else l("ההצמדה בוטלה", "Unpinned")) }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            if (nq.length < 2) {
                if (state.library.searches.isNotEmpty()) {
                    item { Spacer(Modifier.height(8.dp)); SectionHead(l("חיפשתם לאחרונה", "Recent searches")) }
                    item { @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(Modifier.padding(horizontal = LG.Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.library.searches.forEach { s -> QChip(s, { q = s }) } } }
                    item { Text(l("ניקוי החיפושים האחרונים", "Clear recent searches"), style = T.Sub.copy(color = LG.Accent),
                        modifier = Modifier.padding(horizontal = LG.Gutter, vertical = 8.dp).press({ state.library.clearSearches() })) }
                }
                item { Spacer(Modifier.height(8.dp)); SectionHead(l("רעיונות", "Ideas")) }
                item { @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(Modifier.padding(horizontal = LG.Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("BBC", "גלגלצ", "Jazz", "כאן", "News", "Radio Paradise", "Classic", "Kids", "NASA", "Lounge", "קול ברמה", "כאן 11").forEach { s -> QChip(s, { q = s }) } } }
                item { EmptyNote(l("אפשר לסנן לפי מדינה, שפה, איכות וקטגוריה, ולהצמיד חיפוש לדף הבית.", "Filter by country, language, quality and category, and pin a search to home.")) }
                return@LazyColumn
            }
            if (countries.isNotEmpty()) {
                item { Spacer(Modifier.height(6.dp)); SectionHead(l("מדינות", "Countries")) }
                items(countries, key = { "c" + it.a2 }) { c -> CountryRow(state, c, detail = true) { onCountry(c) } }
            }
            if (best.isNotEmpty()) {
                item { SectionHead(l("הכי מתאים", "Best match")) }
                items(best, key = { "b" + it.id }) { s -> ResultRow(state, radio, s, act, best) }
            }
            if (mine.isNotEmpty()) {
                item { Spacer(Modifier.height(10.dp)); SectionHead(l("אצלי בספרייה", "In my library")) }
                items(mine, key = { "m" + it.id }) { s -> ResultRow(state, radio, s, act, mine) }
            }
            if (radioRes.isNotEmpty()) {
                item { Spacer(Modifier.height(10.dp)); SectionHead(l("רדיו", "Radio") + " (${radioRes.size})") }
                items(radioRes.take(60), key = { "r" + it.id }) { s -> ResultRow(state, radio, s, act, radioRes) }
            }
            if (tvRes.isNotEmpty()) {
                item { Spacer(Modifier.height(10.dp)); SectionHead(l("טלוויזיה", "TV") + " (${tvRes.size})") }
                items(tvRes.take(60), key = { "t" + it.id }) { s -> ResultRow(state, radio, s, act, tvRes) }
            }
            if (busy) item { SkeletonRows(3) }
            else {
                if (failed) item { EmptyNote(l("חלק מהחיפוש לא הצליח. בדקו את החיבור ונסו שוב.", "Part of the search failed. Check the connection and try again.")) }
                if (best.isEmpty() && countries.isEmpty() && mine.isEmpty() && radioRes.isEmpty() && tvRes.isEmpty()) {
                    item { EmptyNote(l("לא מצאנו שידור בשם \"$q\".", "No broadcast called \"$q\".")) }
                    val near = Search.aliasNear(state.catalog, q)
                    if (near.isNotEmpty()) {
                        item { SectionHead(l("אולי התכוונתם ל…", "Did you mean…")) }
                        item { @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(Modifier.padding(horizontal = LG.Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                near.forEach { s -> QChip(s, { q = s }) } } }
                    }
                    val pool = state.visible(state.stations["IL"].orEmpty()).take(8)
                    if (pool.isNotEmpty()) {
                        item { SectionHead(l("פופולרי בישראל", "Popular in Israel")) }
                        items(pool, key = { "p" + it.id }) { s -> ResultRow(state, radio, s, act, pool) }
                    } else if (near.isEmpty()) item { EmptyNote(if (Search.isHe(q)) l("אפשר לנסות את השם באותיות לטיניות, או לחפש מדינה.", "Try the name in Latin letters, or search a country.") else l("אפשר לנסות איות אחר, או לחפש מדינה.", "Try another spelling, or search a country.")) }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(state: AppState, radio: Radio, s: Station, act: Actions, queue: List<Station> = listOf(s)) {
    Box(Modifier.longPressItem(state, act, s)) { ResultRowInner(state, radio, s, act, queue) }
}
@Composable
private fun ResultRowInner(state: AppState, radio: Radio, s: Station, act: Actions, queue: List<Station>) {
    if (s.isTv) { Box(Modifier.dimIfDead(s.id)) { TvRow(state, s, radio.station?.id == s.id, radio.status == Radio.Status.LIVE, LocalHebrew.current) { act.play(s, queue) } }; return }
    val c = state.catalog.byA2[s.cc]
    StationRow(s, listOfNotNull(state.countryName(c).ifEmpty { null }, stationSub(s).ifEmpty { null }).joinToString(" · "),
        radio.station?.id == s.id, radio.status == Radio.Status.LIVE) { act.play(s, queue) }
}

