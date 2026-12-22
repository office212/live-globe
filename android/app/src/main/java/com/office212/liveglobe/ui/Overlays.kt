package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** `.overlay-head`: back chevron and a Karantina title. */
@Composable
fun OverlayHead(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icon.Back, tr("חזרה", "Back"), onBack, mirrorInLtr = true)
        Spacer(Modifier.width(4.dp))
        FitText(title, T.Title, Modifier.weight(1f, fill = false).semantics { heading() }, maxLines = if (title.length > 34) 2 else 1)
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
    Row(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 6.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(LG.Radius))
        .background(LG.Surface).border(1.dp, if (focused) LG.Accent else LG.Line, RoundedCornerShape(LG.Radius)).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) FitText(hint, T.Body.copy(color = LG.Muted), min = .75f)
            BasicTextField(value, onChange, singleLine = true, textStyle = T.Body, cursorBrush = SolidColor(LG.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().focusRequester(fr).onFocusChanged { focused = it.isFocused }.semantics { if (value.isEmpty()) contentDescription = hint })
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
        Row(Modifier.fillMaxWidth().sideScroll().padding(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            conts.forEach { (k, n) -> QChip(n, { cont = k }, on = cont == k) }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp + LocalFloatPad.current)) {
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

/** What the search page remembers while a page opened from it is on top. */
private class SearchMemory(val q: String, val kind: String, val cc: String, val lang: String, val hq: String, val tvCat: String)

/** The site's search page: dictionary first, filters, recent searches, ideas, voice, pin to home, library matches, "did you mean". */
@Composable
fun SearchScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit, initial: String = "") {
    val onCountry: (Country) -> Unit = { state.home(); act.openCountry(it) }
    val he = LocalHebrew.current
    fun l(h: String, e: String) = if (he) h else e
    val page = remember(initial) { Page.Search(initial) }
    val mem = remember(page) { state.pageMemory[page] as? SearchMemory }
    var q by remember(page) { mutableStateOf(mem?.q ?: initial) }
    var kind by remember(page) { mutableStateOf(mem?.kind ?: "") }      // "" | radio | tv
    var cc by remember(page) { mutableStateOf(mem?.cc ?: "") }
    var lang by remember(page) { mutableStateOf(mem?.lang ?: "") }
    var hq by remember(page) { mutableStateOf(mem?.hq ?: "") }
    var tvCat by remember(page) { mutableStateOf(mem?.tvCat ?: "") }
    DisposableEffect(page) { onDispose { if (page in state.pages) state.pageMemory[page] = SearchMemory(q, kind, cc, lang, hq, tvCat) else state.pageMemory.remove(page) } }
    val voice = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { q = it }
            ?: run { if (r.resultCode != android.app.Activity.RESULT_CANCELED) state.toast(l("לא הצלחנו לשמוע. נסו שוב", "Didn't catch that. Try again")) }
    }
    val hasVoice = remember { android.speech.SpeechRecognizer.isRecognitionAvailable(state.ctx) }
    // remembered 1.5 s after typing stops, as on the site
    LaunchedEffect(q) { if (q.trim().length >= 2) { delay(1500); state.library.searched(q.trim()) } }

    // The site waits 220 ms after the last letter, then asks every source at once. Here the comparing runs off the main thread, and what
    // is on the page stays until the new answer is ready, so typing never freezes and nothing blinks.
    val ask = Search.Ask(q.trim(), kind, cc, lang, hq, tvCat, (state.focus ?: state.selected ?: state.home)?.a2 ?: "IL")
    val engine = remember(state.catalog) { Search.Engine(state.catalog, { state.radio.dedupe(it) }, { state.visible(it) }) }
    var remote by remember { mutableStateOf<Remote?>(null) }
    var index by remember { mutableStateOf<List<Station>?>(null) }
    var indexFailed by remember { mutableStateOf(false) }
    var res by remember { mutableStateOf<Results?>(null) }
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    // the category is a filter on lists already here; everything else changes what the directory is asked
    val asked = ask.copy(tvCat = "", here = "")
    LaunchedEffect(asked) {
        if (ask.short || kind == "tv") return@LaunchedEffect
        delay(220)
        val params = buildMap { if (cc.isNotEmpty()) put("countrycode", cc); if (lang.isNotEmpty()) put("language", lang); if (hq.isNotEmpty()) put("bitrateMin", hq) else if (state.settings.saver) put("bitrateMax", "128") }
        val got = coroutineScope { (listOf(ask.q) + Search.aliasQueries(state.catalog, ask.q)).map { t -> async {
            try { state.busy { state.radio.query(state.catalog, params + ("name" to t), "clicks", 0, 80) } } catch (e: java.io.IOException) { null } catch (e: org.json.JSONException) { null }
        } }.awaitAll() }
        remote = Remote(asked, got.filterNotNull().flatten(), got.all { it == null })
    }
    val wantTv = !ask.short && kind != "radio"
    // the world TV list is downloaded once and not cut off by the next letter; after a failure the next search tries again
    LaunchedEffect(wantTv, if (indexFailed) ask.q else "") {
        if (wantTv && index == null) try { index = state.busy { state.tv.index(state.catalog) }; indexFailed = false } catch (e: java.io.IOException) { indexFailed = true }
    }
    LaunchedEffect(asked) {
        if (ask.short) return@LaunchedEffect
        delay(220)
        val pools = withContext(Dispatchers.Default) { Search.pools(state.catalog, ask) }
        pools.forEach { if (kind != "tv") state.load(it); if (kind != "radio") state.loadTv(it) }
    }
    val answer = remote?.takeIf { it.ask == asked }
    val pools = remember(ask, state.catalog) { if (ask.short) emptyList() else Search.pools(state.catalog, ask) }
    val rPools = pools.associateWith { state.stations[it] }; val tPools = pools.associateWith { state.tvStations[it] }
    val mineAll = (state.library.favorites + state.library.custom).distinctBy { it.id }
    LaunchedEffect(ask, answer, index, rPools, tPools, mineAll, state.library.hidden.size, state.library.aliases.size, state.settings.hideGeo, state.settings.hiddenTvCats) {
        if (ask.short) { res = null; return@LaunchedEffect }
        if (res?.found?.ask != ask) delay(220)
        val next = withContext(Dispatchers.Default) {
            fun Map<String, List<Station>?>.have() = entries.mapNotNull { (k, v) -> v?.let { k to it } }.toMap()
            Results(
                engine.find(ask, rPools.have(), tPools.have(), answer?.list ?: emptyList(), index),
                if (kind.isEmpty() && tvCat.isEmpty()) matchCountries(state, ask.q) else emptyList(),
                state.visible(mineAll).filter { Search.scoreItem(it, ask.q, state.library.aliases[it.id]) >= 2 || it.name.contains(ask.q, true) },
                Search.aliasNear(state.catalog, ask.q),
            )
        }
        val top = res?.found?.ask != ask || (ls.firstVisibleItemIndex == 0 && ls.firstVisibleItemScrollOffset == 0)
        res = next
        if (top) ls.requestScrollToItem(0)
    }
    val r = res
    val best = r?.found?.best.orEmpty(); val radioRes = r?.found?.radio.orEmpty(); val tvRes = r?.found?.tv.orEmpty(); val mine = r?.mine.orEmpty(); val countries = r?.countries.orEmpty()
    val loadingPools = pools.any { (kind != "tv" && state.loading[it] == true && state.stations[it] == null) || (kind != "radio" && state.tvLoading[it] == true && state.tvStations[it] == null) }
    val busy = !ask.short && (r?.found?.ask != ask || (kind != "tv" && answer == null) || (wantTv && index == null && !indexFailed) || loadingPools)
    // a source counts as failed when neither its search nor any of its lists answered (app.js searchFind `failed`)
    val failed = (kind != "tv" && answer?.failed == true && rPools.values.all { it == null }) || (wantTv && indexFailed && tPools.values.all { it == null })
    fun pick(title: String, opts: List<Pair<String, String>>, cur: String, set: (String) -> Unit) {
        state.sheet = SheetSpec(title, opts.map { (v, n) -> SheetItem(n, if (v == cur) Icon.Check else null, on = v == cur) { set(v) } })
    }
    val ccs = (listOfNotNull(state.focus?.a2) + state.library.visited + listOf("IL", "US", "GB", "FR", "DE")).distinct().filter { state.catalog.byA2[it] != null }
    val langName = com.office212.liveglobe.data.Browse.langs.firstOrNull { it.rb == lang }?.name(he)
    val catName = com.office212.liveglobe.data.Browse.tvCats[tvCat]?.let { if (he) it.first else it.second }

    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("חיפוש", "Search"), onBack)
        Field(q, { q = it }, tr("תחנה, ערוץ או מדינה", "Station, channel or country"), autofocus = initial.isEmpty() && mem == null)
        // the site's search tools; the row fades where more is hidden
        val tools = rememberScrollState()
        Row(Modifier.fillMaxWidth().edgeFade(tools.canScrollBackward, tools.canScrollForward).horizontalScroll(tools).padding(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            if (q.trim().length >= 2) {
                val def = com.office212.liveglobe.data.ListDef("q", q.trim(), l("חיפוש: ", "Search: ") + q.trim())
                val pinned = state.library.isPinned(def)
                ToolBtn(l("הצמדת החיפוש", "Pin this search"), Icon.Target, pinned) {
                    val on = state.library.togglePinList(def); state.toast(if (on) l("החיפוש הוצמד לדף הבית", "Pinned to home") else l("ההצמדה בוטלה", "Unpinned")) }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), ls, contentPadding = PaddingValues(bottom = 16.dp + LocalFloatPad.current)) {
            if (ask.short) {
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
                    item { EmptyNote(l("לא מצאנו שידור בשם \"${ask.q}\".", "No broadcast called \"${ask.q}\".")) }
                    val near = r?.near.orEmpty()
                    if (near.isNotEmpty()) {
                        item { SectionHead(l("אולי התכוונתם ל…", "Did you mean…")) }
                        item { @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(Modifier.padding(horizontal = LG.Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                near.forEach { s -> QChip(s, { q = s }) } } }
                    }
                    val pool = r?.found?.popular.orEmpty()
                    if (pool.isNotEmpty()) {
                        item { SectionHead(l("פופולרי בישראל", "Popular in Israel")) }
                        items(pool, key = { "p" + it.id }) { s -> ResultRow(state, radio, s, act, pool) }
                    } else if (near.isEmpty()) item { EmptyNote(if (Search.isHe(q)) l("אפשר לנסות את השם באותיות לטיניות, או לחפש מדינה.", "Try the name in Latin letters, or search a country.") else l("אפשר לנסות איות אחר, או לחפש מדינה.", "Try another spelling, or search a country.")) }
                }
            }
        }
    }
}

private class Remote(val ask: Search.Ask, val list: List<Station>, val failed: Boolean)
private class Results(val found: Search.Found, val countries: List<Country>, val mine: List<Station>, val near: List<String>)

@Composable
private fun ResultRow(state: AppState, radio: Radio, s: Station, act: Actions, queue: List<Station> = listOf(s)) {
    Box(Modifier.longPressItem(state, act, s, queue)) { ResultRowInner(state, radio, s, act, queue) }
}
@Composable
private fun ResultRowInner(state: AppState, radio: Radio, s: Station, act: Actions, queue: List<Station>) {
    if (s.isTv) { Box(Modifier.dimIfDead(s.id)) { TvRow(state, s, radio.station?.id == s.id, radio.status == Radio.Status.LIVE, LocalHebrew.current) { act.play(s, queue) } }; return }
    val c = state.catalog.byA2[s.cc]
    StationRow(s, listOfNotNull(state.countryName(c).ifEmpty { null }, stationSub(s, LocalHebrew.current).ifEmpty { null }).joinToString(" · "),
        radio.station?.id == s.id, radio.status == Radio.Status.LIVE) { act.play(s, queue) }
}

