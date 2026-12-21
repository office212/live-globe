package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Browse
import com.office212.liveglobe.data.ListDef
import com.office212.liveglobe.data.ListRepo
import com.office212.liveglobe.data.Search
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.data.Text as Tx
import com.office212.liveglobe.playback.Radio
import kotlinx.coroutines.launch
import androidx.compose.ui.input.nestedscroll.nestedScroll

/** Every page the site can open over the home screen. Back closes the top one (the site's history entries, W469). */
sealed interface Page {
    data object Discover : Page
    data class Search(val q: String = "") : Page
    data class Library(val tab: Int = 0) : Page
    data object Settings : Page
    data class Countries(val continent: String = "", val forHome: Boolean = false) : Page
    data class List(val def: ListDef) : Page
    data class Details(val s: Station) : Page
    data class Collection(val id: String) : Page
    data object Stats : Page
    data object Passport : Page
    data object Equalizer : Page
    data object Alarms : Page
    data object Profiles : Page
    data object Game : Page
    data object WorldClock : Page
    data object Transfer : Page
    data class AddStation(val edit: Station? = null) : Page
    data object About : Page
    data object WhatsNew : Page
    data object Shortcuts : Page
    data object HomeEditor : Page
    data object NearMe : Page
    data object Car : Page
    data object NightClock : Page
    data object Explore : Page
    data object Onboarding : Page
    data object Palette : Page
}

/** Which tab a page belongs to, for the tab bar. */
fun tabOf(p: Page?): Int = when (p) {
    null -> 0
    is Page.Discover, is Page.List, is Page.Countries, is Page.Game, is Page.WorldClock, is Page.NearMe, is Page.Explore -> 1
    is Page.Search -> 2
    is Page.Library, is Page.Collection, is Page.Stats, is Page.Passport, is Page.Details -> 3
    else -> 4
}

private val sorts = mapOf(
    "radio" to listOf("" to ("הכי מושמעות" to "Most played"), "votes" to ("הכי אהובות" to "Most liked"), "trend" to ("במגמת עלייה" to "Trending"),
        "bitrate" to ("איכות שמע" to "Sound quality"), "name" to ("לפי א-ב" to "A to Z"), "random" to ("סדר אקראי" to "Random")),
    "tv" to listOf("" to ("מומלצים תחילה" to "Recommended"), "name" to ("לפי א-ב" to "A to Z"), "quality" to ("איכות תמונה" to "Picture quality"), "random" to ("סדר אקראי" to "Random")),
)

/**
 * `.overlay` list page: one page type for every list (genre, category, language, country, mood, decade, quick looks, library).
 * Name filter, sort, filter, group filter, view mode, random, save as collection, pin to home, item count, paging.
 */
@Composable
fun ListScreen(state: AppState, radio: Radio, act: Actions, root: ListDef, onBack: () -> Unit) {
    val he = LocalHebrew.current
    // language lists come as two variants, radio and TV, switched by a segmented control on the page (the site's def.variants)
    val variants = if (root.k == "langr" || root.k == "langt") listOf(root.copy(k = "langr"), root.copy(k = "langt")) else null
    var vi by remember(root) { mutableIntStateOf(if (root.k == "langt") 1 else 0) }
    val def = variants?.get(vi) ?: root
    val lang = if (variants != null) Browse.langs.firstOrNull { it.code == root.v } else null
    ListBody(state, radio, act, def, if (lang != null) tr2(he, "שידורים ב" + lang.he, "Broadcasts in " + lang.name(false)) else def.name(state.catalog, he), onBack,
        if (variants == null) null else ({ Seg(listOf(tr2(he, "רדיו", "Radio"), tr2(he, "טלוויזיה", "TV")), vi) { vi = it } }))
}

@Composable
private fun ListBody(state: AppState, radio: Radio, act: Actions, def: ListDef, title: String, onBack: () -> Unit, variantSwitch: (@Composable () -> Unit)?) {
    val he = LocalHebrew.current
    val scope = rememberCoroutineScope()
    var sort by remember(def) { mutableStateOf("") }
    var items by remember(def, sort) { mutableStateOf<kotlin.collections.List<Station>?>(null) }
    var more by remember(def, sort) { mutableStateOf(false) }
    var failed by remember(def, sort) { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var filterText by remember(def) { mutableStateOf("") }
    var flt by remember(def) { mutableStateOf("") }
    var group by remember(def) { mutableStateOf("") }
    val view = state.settings.let { it }.listView
    val local = def.isLocal

    suspend fun page(offset: Int) {
        try {
            val p = state.busy { state.lists.load(state.catalog, def, sort, offset, state.settings.saver) }
            items = (items ?: emptyList()) + p.items.filter { n -> items?.none { it.id == n.id } != false }; more = p.more
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { if (items == null) failed = true }
    }
    LaunchedEffect(def, sort, state.library.favorites.size, state.library.recent.size, state.library.custom.size, state.library.collections.toList()) {
        if (local) items = when (def.k) {
            "fav" -> state.library.orderedFavorites(); "recent" -> state.library.recent.toList(); "custom" -> state.library.custom.toList()
            "col" -> state.library.collections.firstOrNull { it.id == def.v }?.items ?: emptyList(); else -> emptyList()
        } else if (items == null) page(0)
    }
    val all = items
    val isTv = def.isTv || (all?.isNotEmpty() == true && all.all { it.isTv })
    var shown = all?.let { state.visible(it) } ?: emptyList()
    if (filterText.isNotBlank()) shown = Search.stations(shown, filterText).ifEmpty { shown.filter { Tx.norm(it.name).contains(Tx.norm(filterText)) } }
    shown = when (flt) {
        "hq" -> shown.filter { it.bitrate >= 192 }; "logo" -> shown.filter { it.logo.isNotEmpty() }; "mp3" -> shown.filter { it.codec.equals("mp3", true) }
        "aac" -> shown.filter { it.codec.contains("aac", true) }; "hd" -> shown.filter { (it.quality.removeSuffix("p").toIntOrNull() ?: 0) >= 720 }
        "open" -> shown.filter { !it.geoBlocked }; else -> shown
    }
    // TV by category ("כל הקטגוריות"), radio by region inside the country ("כל האזורים")
    val groupOf = { s: Station -> if (s.isTv) s.group else s.region }
    val groups = (all ?: emptyList()).map(groupOf).filter { it.isNotEmpty() }.distinct()
    if (group.isNotEmpty()) shown = shown.filter { groupOf(it) == group }
    if (isTv && state.settings.hideGeo) shown = shown.filter { !it.geoBlocked }
    val hiddenCats = state.settings.hiddenTvCats.split(',').filter { it.isNotEmpty() }.toSet()
    if (hiddenCats.isNotEmpty()) shown = shown.filter { !it.isTv || it.group !in hiddenCats }

    Column(Modifier.fillMaxSize()) {
        OverlayHead(title, onBack)
        Field(filterText, { filterText = it }, tr("סינון לפי שם", "Filter by name"))
        EdgeFadeLazyRow(contentPadding = PaddingValues(horizontal = LG.Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (variantSwitch != null) item { variantSwitch() }
            if (!local) item {
                val opts = sorts[if (isTv) "tv" else "radio"]!!
                ToolBtn(opts.first { it.first == sort }.second.let { if (he) it.first else it.second }, Icon.Sliders) {
                    state.sheet = SheetSpec(tr2(he, "סדר", "Order"), opts.map { (k, n) -> SheetItem(if (he) n.first else n.second, if (k == sort) Icon.Check else null, on = k == sort) { sort = k } })
                }
            }
            item {
                val fl = if (isTv) listOf("" to ("כל הערוצים" to "All channels"), "hd" to ("HD ומעלה" to "HD and up"), "open" to ("בלי הגבלת אזור" to "Not region-locked"), "logo" to ("עם לוגו" to "With a logo"))
                    else listOf("" to ("כל התחנות" to "All stations"), "hq" to ("איכות גבוהה" to "High quality"), "logo" to ("עם לוגו" to "With a logo"), "mp3" to ("MP3" to "MP3"), "aac" to ("AAC" to "AAC"))
                ToolBtn(fl.first { it.first == flt }.second.let { if (he) it.first else it.second }, Icon.List, on = flt.isNotEmpty()) {
                    state.sheet = SheetSpec(tr2(he, "סינון", "Filter"), fl.map { (k, n) -> SheetItem(if (he) n.first else n.second, if (k == flt) Icon.Check else null, on = k == flt) { flt = k } })
                }
            }
            if (groups.size in 2..79) item {
                val allLabel = if (isTv) tr2(he, "כל הקטגוריות", "All categories") else tr2(he, "כל האזורים", "All regions")
                val nameOf = { g: String -> if (isTv) Browse.tvCatName(g, he) else g }
                val col = java.text.Collator.getInstance(java.util.Locale(if (he) "he" else "en"))
                ToolBtn(if (group.isEmpty()) allLabel else nameOf(group), if (isTv) Icon.Grid else Icon.Map, on = group.isNotEmpty()) {
                    state.sheet = SheetSpec(if (isTv) tr2(he, "קטגוריה", "Category") else tr2(he, "אזור", "Region"), listOf(SheetItem(allLabel, if (group.isEmpty()) Icon.Check else null) { group = "" }) +
                        groups.sortedWith { a, b -> col.compare(nameOf(a), nameOf(b)) }.map { g -> SheetItem(nameOf(g), if (g == group) Icon.Check else null, on = g == group) { group = g } })
                }
            }
            item {
                val views = listOf("cards" to ("כרטיסים" to "Cards"), "list" to ("רשימה" to "List"), "large" to ("גדול" to "Large"))
                ToolBtn(views.first { it.first == view }.second.let { if (he) it.first else it.second }, Icon.Grid) {
                    state.sheet = SheetSpec(tr2(he, "תצוגה", "View"), views.map { (k, n) -> SheetItem(if (he) n.first else n.second, if (k == view) Icon.Check else null, on = k == view) { state.settings.listView = k } })
                }
            }
            item { ToolBtn(tr("אקראי", "Random"), Icon.Dice) { shown.filter { !it.geoBlocked }.randomOrNull()?.let { act.play(it, shown) } } }
            if (!local) item {
                val pinned = state.library.isPinned(def)
                ToolBtn(if (pinned) tr("מוצמד לדף הבית", "Pinned to home") else tr("הצמדה לדף הבית", "Pin to home"), Icon.Home, on = pinned) {
                    val on = state.library.togglePinList(def.copy(title = def.name(state.catalog, he)))
                    state.toast(if (on) tr2(he, "הרשימה הוצמדה לדף הבית", "Pinned to the home page") else tr2(he, "הרשימה הוסרה מדף הבית", "Removed from the home page"))
                }
            }
            if (def.k != "col") item {
                ToolBtn(tr("שמירה כאוסף", "Save as collection"), Icon.Folder) {
                    state.library.newCollection(def.name(state.catalog, he), shown)
                    state.toast(tr2(he, "האוסף נשמר בספרייה", "Saved to your library"))
                }
            }
            item { Text(if (all == null) "" else (if (he) "${shown.size}${if (more) "+" else ""} פריטים" else "${shown.size}${if (more) "+" else ""} items"), style = T.Sub) }
        }
        Spacer(Modifier.height(6.dp))
        when {
            all == null && failed -> EmptyNote(tr("הרשימה לא נטענה. בדקו את החיבור לאינטרנט.", "The list didn't load. Check the connection."), tr("לנסות שוב", "Try again")) {
                failed = false; scope.launch { page(0) } }
            all == null -> SkeletonRows()
            shown.isEmpty() -> EmptyNote(if (filterText.isNotBlank()) tr("אין ברשימה הזו תוצאה ל\"$filterText\".", "Nothing here matches \"$filterText\".") else tr("הרשימה הזו ריקה כרגע.", "This list is empty for now."))
            else -> StationGrid(state, radio, act, shown, view, isTv, onEnd = if (more && !loadingMore) ({ loadingMore = true; scope.launch { page(all.size); loadingMore = false } }) else null)
        }
    }
}

private fun tr2(he: Boolean, h: String, e: String) = if (he) h else e

/** `.tool-btn`: 38dp, radius 8, surface, a line border; amber when it holds a choice. */
@Composable
fun ToolBtn(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, on: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.heightIn(min = 38.dp).clip(RoundedCornerShape(LG.Radius)).background(LG.Surface)
        .androidx_border(if (on) LG.Accent else LG.Line).press(onClick, text, RoundedCornerShape(LG.Radius)).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Ico(icon, if (on) LG.Accent else LG.Text, 18.dp); Spacer(Modifier.width(6.dp)) }
        Text(text, style = T.Chip.copy(color = if (on) LG.Accent else LG.Text), maxLines = 1)
    }
}

@Suppress("FunctionName")
fun Modifier.androidx_border(c: Color) = this.then(Modifier.border(1.dp, c, RoundedCornerShape(LG.Radius)))

/** Cards, list rows or large cards, as the site's three list views; long-press for the item's actions. */
@Composable
fun StationGrid(state: AppState, radio: Radio, act: Actions, list: kotlin.collections.List<Station>, view: String, isTv: Boolean, onEnd: (() -> Unit)?) {
    val he = LocalHebrew.current
    val live = radio.status == Radio.Status.LIVE
    val gs = rememberLazyGridState()
    val min = when { view == "list" -> 1000.dp; view == "large" -> ((if (isTv) 240 else 150) * LG.cardScale).dp; isTv -> (160 * LG.cardScale).dp; else -> (104 * LG.cardScale).dp }
    if (onEnd != null) LaunchedEffect(gs, list.size) {
        snapshotFlow { gs.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.collect { if (it >= list.size - 12) onEnd() }
    }
    val watch = remember { ScrollWatch() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(gs) { snapshotFlow { gs.firstVisibleItemIndex == 0 && gs.firstVisibleItemScrollOffset == 0 }.collect { if (it) watch.atTop() } }
    Box(Modifier.fillMaxSize()) {
    LazyVerticalGrid(GridCells.Adaptive(min), Modifier.nestedScroll(watch.connection), state = gs, contentPadding = PaddingValues(start = if (view == "list") 0.dp else LG.Gutter, end = if (view == "list") 0.dp else LG.Gutter, bottom = 24.dp + LocalFloatPad.current),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(if (view == "list") 2.dp else 18.dp)) {
        itemsIndexed(list, key = { _, s -> s.id }) { _, s ->
            Box(Modifier.longPressItem(state, act, s, list)) {
                when {
                    view == "list" && s.isTv -> Box(Modifier.dimIfDead(s.id)) { TvRow(state, s, radio.station?.id == s.id, live, he) { act.play(s, list) } }
                    view == "list" -> StationRow(s, listOfNotNull(state.countryName(state.catalog.byA2[s.cc]).ifEmpty { null }, stationSub(s, he).ifEmpty { null }).joinToString(" · "), radio.station?.id == s.id, live) { act.play(s, list) }
                    else -> BoxWithConstraints { ItemCard(state, s, list, radio.station?.id == s.id, live, width = maxWidth) { act.play(s, list) } }
                }
            }
        }
    }
    BackToTop(watch, Modifier.align(Alignment.BottomEnd).padding(end = LG.Gutter, bottom = 16.dp)) { scope.launch { gs.animateScrollToItem(0) } }
    }
}

@Composable
fun Badge(text: String, modifier: Modifier = Modifier) {
    Text(text, style = T.Sub.copy(color = Color.White, fontSize = T.Sub.fontSize * .85f), modifier = modifier.clip(RoundedCornerShape(4.dp)).background(Color(0xC7070A12)).padding(horizontal = 6.dp, vertical = 1.dp))
}

/** `.tiles`: the browse hub, as the site's "גלו" page. */
@Composable
fun DiscoverScreen(state: AppState, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    fun open(d: ListDef) = state.open(Page.List(d))
    val hidden = state.settings.hiddenTvCats.split(',').toSet()
    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("גלו", "Discover"), onBack)
        // bigger text gets wider tiles, two in a row on a phone
        val tileMin = 116.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
        LazyVerticalGrid(GridCells.Adaptive(tileMin), contentPadding = PaddingValues(start = LG.Gutter, end = LG.Gutter, top = LG.Gutter, bottom = LG.Gutter + LocalFloatPad.current), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fun head(t: String) = item(span = { GridItemSpan(maxLineSpan) }) { Text(t, style = T.RowHead, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)) }
            fun tile(name: String, sub: String = "", seed: String = name, run: () -> Unit) = item { Tile(name, sub, seed, run) }
            head(tr2(he, "מבט מהיר", "At a glance"))
            for (k in listOf("now", "top", "trend", "votes", "new", "hq", "alltv")) tile(ListDef(k).name(state.catalog, he).let { if (k == "alltv") it else it }, seed = k) { open(ListDef(k)) }
            head(tr2(he, "אצלי", "Mine"))
            tile(tr2(he, "הספרייה שלי", "My library"), if (he) "${state.library.favorites.size} מועדפים" else "${state.library.favorites.size} favourites") { state.open(Page.Library(0)) }
            tile(tr2(he, "אוספים", "Collections"), "${state.library.collections.size}") { state.open(Page.Library(1)) }
            tile(tr2(he, "היסטוריה", "History"), "${state.library.recent.size}") { state.open(Page.Library(2)) }
            tile(tr2(he, "סטטיסטיקות", "Statistics"), state.stats.totalLabel(he)) { state.open(Page.Stats) }
            tile(tr2(he, "הדרכון שלי", "My passport"), if (he) "${state.stats.passport.size} מדינות" else "${state.stats.passport.size} countries") { state.open(Page.Passport) }
            head(tr2(he, "לגלות", "Explore"))
            tile(tr2(he, "מצב חקירה", "Explore mode")) { state.open(Page.Explore) }
            tile(tr2(he, "מסע סביב העולם", "World tour")) { act.tour() }
            tile(tr2(he, "נחשו את המדינה", "Guess the country")) { state.gameMode = "country"; state.open(Page.Game) }
            tile(tr2(he, "נחשו את השפה", "Guess the language")) { state.gameMode = "lang"; state.open(Page.Game) }
            tile(tr2(he, "קרוב אליי", "Near me")) { state.open(Page.NearMe) }
            tile(tr2(he, "שעון עולמי", "World clock")) { state.open(Page.WorldClock) }
            tile(tr2(he, "רולטת מדינות", "Country roulette")) { act.roulette() }
            head(tr2(he, "לפי מצב רוח", "By mood"))
            for (m in Browse.moods) tile(if (he) m.he else m.en, seed = m.id) { open(ListDef("mood", m.id)) }
            head(tr2(he, "לפי עשור", "By decade"))
            for ((k, n) in Browse.decades) tile(if (he) n.first else n.second, seed = k) { open(ListDef("decade", k)) }
            head(tr2(he, "ז'אנרים של רדיו", "Radio genres"))
            for (t in Browse.browseTags) tile(Browse.tagName(t, he), seed = t) { open(ListDef("tag", t)) }
            head(tr2(he, "קטגוריות טלוויזיה", "TV categories"))
            for ((k, n) in Browse.tvCats) if (k !in hidden) tile(if (he) n.first else n.second, seed = k) { open(ListDef("cat", k)) }
            head(tr2(he, "לפי שפה", "By language"))
            for (l in Browse.langs) tile(l.name(he), seed = l.code) { open(ListDef("langr", l.code)) }
            head(tr2(he, "לפי פורמט שמע", "By audio format"))
            for (f in Browse.formats) tile(f) { open(ListDef("codec", f)) }
            head(tr2(he, "לפי יבשת", "By continent"))
            for ((k, n) in Browse.continents) tile(if (he) n.first else n.second, if (he) "${state.catalog.countries.count { it.continent == k }} מדינות" else "${state.catalog.countries.count { it.continent == k }} countries", k) { state.open(Page.Countries(k)) }
        }
    }
}

/** `.tile`: a gradient square with a Karantina name. */
@Composable
fun Tile(name: String, sub: String, seed: String, onClick: () -> Unit) {
    val h = ((seed.hashCode() and 0xffff) % 360).toFloat()
    Column(Modifier.fillMaxWidth().heightIn(min = 76.dp).clip(RoundedCornerShape(LG.Radius))
        .background(Brush.linearGradient(listOf(Color.hsl(h, .45f, .26f), Color.hsl((h + 40) % 360, .5f, .12f))))
        .press(onClick, name, RoundedCornerShape(LG.Radius)).padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.Bottom) {
        FitText(name, T.Title.copy(fontSize = T.Title.fontSize * 0.64f, lineHeight = T.Title.fontSize * 0.66f, color = Color.White), maxLines = 2)
        if (sub.isNotEmpty()) Text(sub, style = T.Sub.copy(color = Color.White.copy(alpha = .7f), fontSize = T.Sub.fontSize * .92f), maxLines = 1)
    }
}
