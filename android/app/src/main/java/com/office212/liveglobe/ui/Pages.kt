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
    data object Licenses : Page
    data class License(val name: String) : Page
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
    val side = Page.List(ListDef("side", root.v)) // which side was open, while a page opened from here is on top
    var vi by remember(root) { mutableIntStateOf(state.pageMemory.remove(side) as? Int ?: if (root.k == "langt") 1 else 0) }
    if (variants != null) DisposableEffect(root) { onDispose { if (Page.List(root) in state.pages) state.pageMemory[side] = vi } }
    val def = variants?.get(vi) ?: root
    val lang = if (variants != null) Browse.langs.firstOrNull { it.code == root.v } else null
    ListBody(state, radio, act, def, if (lang != null) tr2(he, "שידורים ב" + lang.he, "Broadcasts in " + lang.name(false)) else def.name(state.catalog, he), onBack,
        if (variants == null) null else ({ Seg(listOf(tr2(he, "רדיו", "Radio"), tr2(he, "טלוויזיה", "TV")), vi) { vi = it } }))
}

/** A list page's state, kept while a page opened from it is on top. */
private class ListMemory(val sort: String, val filterText: String, val flt: String, val group: String, val items: kotlin.collections.List<Station>?, val more: Boolean, val next: Int)

@Composable
private fun ListBody(state: AppState, radio: Radio, act: Actions, def: ListDef, title: String, onBack: () -> Unit, variantSwitch: (@Composable () -> Unit)?) {
    val he = LocalHebrew.current
    val scope = rememberCoroutineScope()
    val page = remember(def) { Page.List(def) }
    val mem = remember(page) { state.pageMemory.remove(page) as? ListMemory }
    var sort by remember(def) { mutableStateOf(mem?.sort ?: "") }
    var items by remember(def, sort) { mutableStateOf(mem?.takeIf { it.sort == sort }?.items) }
    var more by remember(def, sort) { mutableStateOf(mem?.takeIf { it.sort == sort }?.more ?: false) }
    var next by remember(def, sort) { mutableIntStateOf(mem?.takeIf { it.sort == sort }?.next ?: 0) }
    var failed by remember(def, sort) { mutableStateOf(false) }
    var loadingMore by remember(def, sort) { mutableStateOf(false) }
    var filterText by remember(def) { mutableStateOf(mem?.filterText ?: "") }
    var flt by remember(def) { mutableStateOf(mem?.flt ?: "") }
    var group by remember(def) { mutableStateOf(mem?.group ?: "") }
    DisposableEffect(page) { onDispose { if (state.pages.any { it is Page.List && it.def.v == def.v && (it.def.k == def.k || it.def.k.startsWith("lang") && def.k.startsWith("lang")) }) state.pageMemory[page] = ListMemory(sort, filterText, flt, group, items, more, next) } }
    val view = state.settings.let { it }.listView
    val local = def.isLocal

    suspend fun page(offset: Int) {
        try {
            val p = state.busy { state.lists.load(state.catalog, def, sort, offset, state.settings.saver) }
            // the next page can repeat a station under another record: neither the same id nor the same address comes in twice
            val have = items.orEmpty(); val ids = have.map { it.id }.toHashSet(); val urls = have.map { Tx.urlKey(it.url) }.toHashSet()
            items = have + p.items.filter { it.id !in ids && (offset == 0 || Tx.urlKey(it.url) !in urls) }; more = p.more; next = p.next
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { if (items == null) failed = true else more = false }
    }
    LaunchedEffect(def, sort, state.library.favorites.size, state.library.recent.size, state.library.custom.size, state.library.collections.toList()) {
        if (local) items = when (def.k) {
            "fav" -> state.library.orderedFavorites(); "recent" -> state.library.recent.toList(); "custom" -> state.library.custom.toList()
            "col" -> state.library.collections.firstOrNull { it.id == def.v }?.items ?: emptyList(); else -> emptyList()
        } else if (items == null) page(0)
    }
    val all = items
    val isTv = def.isTv || (all?.isNotEmpty() == true && all.all { it.isTv })
    // TV by category ("כל הקטגוריות"), radio by region inside the country ("כל האזורים")
    val groups = remember(all) { (all ?: emptyList()).map { groupOf(it) }.filter { it.isNotEmpty() }.distinct() }
    // short lists are filtered on the spot; the world TV list (10,000 channels) off the main thread, the page keeping what it shows meanwhile
    val hidden = state.library.hidden.size to (state.settings.hideGeo to state.settings.hiddenTvCats)
    val quick = remember(all, filterText, flt, group, hidden) { if (all != null && all.size <= 600) narrow(state.visible(all), filterText, flt, group) else null }
    var slow by remember(def, sort) { mutableStateOf<kotlin.collections.List<Station>?>(null) }
    LaunchedEffect(all, filterText, flt, group, hidden) {
        if (all == null || all.size <= 600) return@LaunchedEffect
        if (slow != null && filterText.isNotBlank()) kotlinx.coroutines.delay(220)
        slow = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { narrow(state.visible(all), filterText, flt, group) }
    }
    val ready = quick ?: slow
    val shown = ready ?: emptyList()
    // any list but one that is a category already; typing a name goes back to the plain list, where the match is seen at once
    val sections = remember(shown) { if (def.k == "cat" || def.k == "tag") emptyList() else com.office212.liveglobe.data.Groups.sections(shown) }
    val byCat = state.settings.byCategory && sections.size > 1 && filterText.isBlank()
    val opened = remember(def) { mutableStateListOf<String>() }

    Column(Modifier.fillMaxSize()) {
        OverlayHead(title, onBack)
        Field(filterText, { filterText = it }, tr("סינון לפי שם", "Filter by name"))
        EdgeFadeLazyRow(contentPadding = PaddingValues(horizontal = LG.Gutter), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (variantSwitch != null) item { variantSwitch() }
            if (sections.size > 1) item { GroupSwitch(state.settings.byCategory) { state.settings.byCategory = it } }
            if (def.sortable) item {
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
            if (!byCat) item {
                val views = listOf("cards" to ("כרטיסים" to "Cards"), "list" to ("רשימה" to "List"), "large" to ("גדול" to "Large"))
                ToolBtn(views.first { it.first == view }.second.let { if (he) it.first else it.second }, Icon.Grid) {
                    state.sheet = SheetSpec(tr2(he, "תצוגה", "View"), views.map { (k, n) -> SheetItem(if (he) n.first else n.second, if (k == view) Icon.Check else null, on = k == view) { state.settings.listView = k } })
                }
            }
            // something that has a chance to start: not what failed already, and not region-locked unless everything is
            if (shown.size > 2) item { ToolBtn(tr("אקראי", "Random"), Icon.Dice) { val live = shown.filter { it.id !in state.deadNow }
                (live.filter { !it.geoBlocked }.ifEmpty { live }).randomOrNull()?.let { act.play(it, live) } } }
            if (def.pinnable) item {
                val pinned = state.library.isPinned(def)
                ToolBtn(if (pinned) tr("מוצמד לדף הבית", "Pinned to home") else tr("הצמדה לדף הבית", "Pin to home"), Icon.Home, on = pinned) {
                    val on = state.library.togglePinList(def.copy(title = def.name(state.catalog, he)))
                    state.toast(if (on) tr2(he, "הרשימה הוצמדה לדף הבית", "Pinned to the home page") else tr2(he, "הרשימה הוסרה מדף הבית", "Removed from the home page"))
                }
            }
            if (def.k != "col") item {
                ToolBtn(tr("שמירה כאוסף", "Save as collection"), Icon.Folder) {
                    state.ask(tr2(he, "שם האוסף", "Collection name"), tr2(he, "למשל: בוקר, נסיעות, ילדים", "e.g. morning, driving, kids"), def.name(state.catalog, he).take(40)) { n ->
                        state.library.newCollection(n, shown); state.toast(tr2(he, "הרשימה נשמרה כאוסף", "The list was saved as a collection")) }
                }
            }
            item { Text(if (ready == null) "" else (if (he) "${shown.size}${if (more) "+" else ""} פריטים" else "${shown.size}${if (more) "+" else ""} items"), style = T.Sub) }
        }
        Spacer(Modifier.height(6.dp))
        when {
            all == null && failed -> EmptyNote(tr("הרשימה לא נטענה. בדקו את החיבור לאינטרנט.", "The list didn't load. Check the connection."), tr("לנסות שוב", "Try again")) {
                failed = false; scope.launch { page(0) } }
            ready == null -> SkeletonRows()
            shown.isEmpty() -> EmptyNote(if (filterText.isNotBlank()) tr("אין ברשימה הזו תוצאה ל\"$filterText\".", "Nothing here matches \"$filterText\".") else if (def.k == "near") tr("לא מצאנו תחנות עם מיקום ידוע בסביבה שלכם.", "No stations with a known location near you.") else tr("הרשימה הזו ריקה כרגע.", "This list is empty for now."))
            byCat -> androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + LocalFloatPad.current)) {
                val live = radio.status == Radio.Status.LIVE
                categorySections(sections, opened) { s, inside -> Box(Modifier.longPressItem(state, act, s, inside)) {
                    if (s.isTv) Box(Modifier.dimIfDead(s.id)) { TvRow(state, s, radio.station?.id == s.id, live, he) { act.play(s, inside) } }
                    else StationRow(s, listOfNotNull(state.countryName(state.catalog.byA2[s.cc]).ifEmpty { null }, stationSub(s, he).ifEmpty { null }).joinToString(" · "), radio.station?.id == s.id, live) { act.play(s, inside) } } }
                // closed headings are short: more is loaded when asked for, not by reaching the end
                if (more && flt.isEmpty() && group.isEmpty()) item(key = "more") { Box(Modifier.padding(LG.Gutter)) {
                    ToolBtn(if (loadingMore) tr("טוען…", "Loading…") else tr("לטעון עוד", "Load more"), Icon.Down) { if (!loadingMore) { loadingMore = true; scope.launch { page(next); loadingMore = false } } } } }
            }
            else -> StationGrid(state, radio, act, shown, view, isTv, 
                // as on the site, a filter works on what is loaded; the next page comes only while nothing is filtered
                onEnd = if (more && !loadingMore && filterText.isBlank() && flt.isEmpty() && group.isEmpty()) ({ loadingMore = true; scope.launch { page(next); loadingMore = false } }) else null)
        }
    }
}

private fun groupOf(s: Station) = if (s.isTv) s.group else s.region

/** What a list page shows of its items: the chosen filter and group, then the name filter in the site's order (app.js shownItems). */
fun narrow(items: kotlin.collections.List<Station>, text: String, flt: String, group: String): kotlin.collections.List<Station> {
    var l = items
    if (group.isNotEmpty()) l = l.filter { groupOf(it) == group }
    l = when (flt) {
        "hq" -> l.filter { it.bitrate >= 192 }; "logo" -> l.filter { it.logo.isNotEmpty() }; "mp3" -> l.filter { it.codec.contains("mp3", true) }
        "aac" -> l.filter { it.codec.contains("aac", true) }; "hd" -> l.filter { (it.quality.removeSuffix("p").toIntOrNull() ?: 0) >= 720 }
        "open" -> l.filter { !it.geoBlocked }; else -> l
    }
    val t = text.trim()
    return if (t.isEmpty()) l else if (Tx.norm(t).length >= 2) Search.matchList(l, t) else l.filter { it.name.contains(t, true) }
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
        // three across on a phone, as on the site; bigger text gets wider tiles, two in a row
        val big = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
        LazyVerticalGrid(if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 600) GridCells.Fixed(if (big) 2 else 3) else GridCells.Adaptive(150.dp), contentPadding = PaddingValues(start = LG.Gutter, end = LG.Gutter, top = LG.Gutter, bottom = LG.Gutter + LocalFloatPad.current), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            fun head(t: String) = item(span = { GridItemSpan(maxLineSpan) }) { Text(t, style = T.RowHead, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp)) }
            fun tile(name: String, sub: String = "", seed: String = name, run: () -> Unit) = item { Tile(name, sub, seed, run) }
            head(tr2(he, "מבט מהיר", "At a glance"))
            for ((k, n) in listOf("now" to tr2(he, "מאזינים עכשיו", "Playing now"), "top" to tr2(he, "הכי מושמעות", "Most played"), "new" to tr2(he, "חדשות במאגר", "New in the directory"), "hq" to tr2(he, "איכות גבוהה", "High quality"),
                "alltv" to tr2(he, "כל ערוצי הטלוויזיה", "All TV channels"), "trend" to tr2(he, "במגמת עלייה", "Trending"), "votes" to tr2(he, "הכי אהובות", "Most liked"))) tile(n, seed = k) { open(ListDef(k)) }
            head(tr2(he, "אצלי", "Mine"))
            tile(tr2(he, "הספרייה שלי", "My library"), if (he) "${state.library.favorites.size} מועדפים" else "${state.library.favorites.size} favourites") { state.open(Page.Library(0)) }
            tile(tr2(he, "אוספים", "Collections"), if (he) "${state.library.collections.size} אוספים" else "${state.library.collections.size} collections") { state.open(Page.Library(1)) }
            tile(tr2(he, "היסטוריה", "History"), "${state.library.recent.size}") { state.open(Page.Library(2)) }
            tile(tr2(he, "סטטיסטיקות", "Statistics"), state.stats.totalLabel(he)) { state.open(Page.Stats) }
            tile(tr2(he, "הדרכון שלי", "My passport"), if (he) "${state.stats.passport.size} מדינות" else "${state.stats.passport.size} countries") { state.open(Page.Passport) }
            head(tr2(he, "לגלות", "Explore"))
            tile(tr2(he, "מצב חקירה", "Explore mode"), tr2(he, "התחנה שמתחת לכוונת מתנגנת", "The station under the crosshair plays")) { state.home(); state.open(Page.Explore) }
            tile(tr2(he, "מסע סביב העולם", "World tour"), tr2(he, "מדינה חדשה כל כמה שניות", "A new country every few seconds")) { state.home(); if (!state.touring) act.tour() }
            tile(tr2(he, "נחשו את המדינה", "Guess the country"), tr2(he, "משחק האזנה", "A listening game")) { state.gameMode = "country"; state.open(Page.Game) }
            tile(tr2(he, "נחשו את השפה", "Guess the language"), tr2(he, "משחק האזנה", "A listening game")) { state.gameMode = "lang"; state.open(Page.Game) }
            tile(tr2(he, "קרוב אליי", "Near me"), tr2(he, "לפי המיקום שלכם", "By your location")) { state.open(Page.NearMe) }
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
