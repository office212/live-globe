package com.office212.liveglobe.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Library
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.data.Text as Tx
import com.office212.liveglobe.playback.Radio
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** the few icons the library needs that the shared set lacks (the site's pin, up, down) */
internal object LibIcon {
    private fun line(name: String, d: String): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        addPath(PathParser().parsePathString(d).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
    }.build()
    val Pin = line("pin", "M9 4h6M10 4v5l-3 4h10l-3-4V4M12 13v7")
    val Up = line("up", "M6 15l6-6 6 6")
    val Down = line("down", "M6 9l6 6 6-6")
    /** a row that opens something: points left in Hebrew (mirror it in English) */
    val Open = line("open", "M15 6l-6 6 6 6")
}

/** `.overlay-head` with a ⋯ at the end, for the library's own tools menu */
@Composable
internal fun LibHead(title: String, onBack: () -> Unit, onMore: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { OverlayHead(title, onBack) }
        if (onMore != null) Box(Modifier.statusBarsPadding().padding(top = 8.dp, end = 8.dp)) { IconBtn(Icon.More, tr("עוד פעולות", "More actions"), onMore) }
    }
}

/** `.lib-row`: art, name (with 📌), kind · country · note; then the row's own small buttons. Long-press opens the item sheet. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibRow(
    state: AppState, radio: Radio, act: Actions, s: Station, list: List<Station>,
    n: Int? = null, dim: Boolean = false, onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {},
) {
    val he = LocalHebrew.current
    val lib = state.library
    val playing = radio.station?.id == s.id
    // silent now (the health check, or it would not start): faded here as on every card
    val faded = dim || s.id in state.deadNow
    val live = radio.status == Radio.Status.LIVE
    val name = lib.nameOf(s)
    val sub = listOfNotNull(if (s.isTv) (if (he) "טלוויזיה" else "TV") else (if (he) "רדיו" else "Radio"),
        state.countryName(state.catalog.byA2[s.cc]).ifEmpty { null } ?: if (lib.custom.any { it.id == s.id }) (if (he) "תחנה שהוספתי" else "My station") else null,
        lib.notes[s.id]).joinToString(" · ")
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            leading?.invoke()
            val view = androidx.compose.ui.platform.LocalView.current
            Row(Modifier.weight(1f).tvFocus().clip(RoundedCornerShape(LG.Radius)).background(if (playing) LG.Surface else Color.Transparent)
                .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = ripple(color = LG.Text), onClickLabel = name,
                    onLongClick = { state.sheet = itemSheet(state, act, s, he, list) }, onClick = { hapticTap(view); (onClick ?: { act.play(s, list) })() })
                .alpha(if (faded) .45f else 1f).padding(horizontal = 6.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    if (s.isTv) TvArt(s, 76.dp, playing) else Art(name, logoOf(s), 48.dp, on = playing)
                    if (playing) LiveBars(live, Modifier.align(Alignment.BottomStart).padding(4.dp))
                    if (n != null) Text("$n", style = T.Sub.copy(fontSize = 11.sp, color = Color.White), modifier = Modifier.align(Alignment.TopStart).padding(3.dp)
                        .clip(CircleShape).background(Color(0xB3070A12)).padding(horizontal = 5.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text((if (s.id in lib.pinnedFavs) "📌 " else "") + name, style = T.Name.copy(color = if (playing) LG.Accent else LG.Text), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (s.cc.isNotEmpty()) { Flag(s.cc, 16.dp); Spacer(Modifier.width(5.dp)) }
                        Text(sub, style = T.Sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            trailing()
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter).height(1.dp).background(LG.Line.copy(alpha = .6f)))
    }
}

@Composable
internal fun SmallBtn(v: ImageVector, desc: String, on: Boolean = false, onClick: () -> Unit) =
    IconBtn(v, desc, onClick, size = 36.dp, iconSize = 20.dp, tint = if (on) LG.Accent else LG.Muted)

@Composable
private fun CheckBox(on: Boolean) {
    Box(Modifier.padding(end = 4.dp).size(22.dp).clip(RoundedCornerShape(5.dp)).background(if (on) LG.Accent else Color.Transparent)
        .border(2.dp, if (on) LG.Accent else LG.Muted, RoundedCornerShape(5.dp)), contentAlignment = Alignment.Center) {
        if (on) Ico(Icon.Check, LG.AccentInk, 16.dp)
    }
}

@Composable
private fun ToolsRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().sideScroll().padding(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** "היום", then the weekday and date, as the site groups the history */
internal fun dayLabel(t: Long?, he: Boolean): String {
    if (t == null || t == 0L) return if (he) "מוקדם יותר" else "Earlier"
    val c = Calendar.getInstance().apply { timeInMillis = t }; val now = Calendar.getInstance()
    if (c.get(Calendar.YEAR) == now.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)) return if (he) "היום" else "Today"
    return SimpleDateFormat(if (he) "EEEE, d בMMMM" else "EEEE, d MMMM", if (he) Locale("iw") else Locale.ENGLISH).format(Date(t))
}

/**
 * "הספרייה שלי" (library.js openLibrary): five tabs, a search over the library, and each tab's tools.
 * tab: 0 favourites, 1 collections, 2 history, 3 my stations, 4 hidden.
 */
@Composable
fun LibraryScreen(state: AppState, radio: Radio, act: Actions, tab: Int, onBack: () -> Unit) {
    val he = LocalHebrew.current
    fun l(h: String, e: String) = if (he) h else e
    val ctx = LocalContext.current
    val lib = state.library
    val files = rememberLibFiles(state)
    var t by rememberSaveable(tab) { mutableIntStateOf(tab.coerceIn(0, 4)) }
    var q by rememberSaveable { mutableStateOf("") }
    var sel by remember { mutableStateOf<Set<String>?>(null) }
    fun match(s: Station) = q.isBlank() || Tx.norm(lib.nameOf(s)).contains(Tx.norm(q)) || lib.nameOf(s).lowercase().contains(q.trim().lowercase())

    Column(Modifier.fillMaxSize()) {
        LibHead(l("הספרייה שלי", "My library"), onBack) { state.sheet = libraryMenu(state, act, files, ctx) }
        Field(q, { q = it }, l("חיפוש בספרייה", "Search the library"))
        // the chosen tab comes into view when it is one of the last
        val tabs = rememberScrollState()
        LaunchedEffect(t, tabs.maxValue) { if (tabs.maxValue in 1 until Int.MAX_VALUE) tabs.animateScrollTo(if (t >= 3) tabs.maxValue else if (t == 0) 0 else tabs.maxValue / 2) }
        Row(Modifier.fillMaxWidth().sideScroll(tabs).padding(horizontal = LG.Gutter, vertical = 4.dp)) {
            Seg(listOf(l("מועדפים", "Favourites"), l("אוספים", "Collections"), l("היסטוריה", "History"), l("שהוספתי", "Mine"), l("מוסתרים", "Hidden")), t) { t = it; sel = null }
        }
        // each tab's tools, as the site's tool buttons
        ToolsRow {
            when (t) {
                0 -> {
                    val s = sel
                    if (s == null) ToolBtn(l("מיון…", "Sort…"), Icon.List) {
                        state.sheet = SheetSpec(l("מיון המועדפים", "Sort favourites"), listOf(
                            SheetItem(l("לפי שם", "By name"), Icon.List) { lib.sortFavorites("name") { state.countryName(state.catalog.byA2[it]) } },
                            SheetItem(l("לפי מדינה", "By country"), Icon.Globe) { lib.sortFavorites("country") { state.countryName(state.catalog.byA2[it]) } },
                            SheetItem(l("רדיו ואז טלוויזיה", "Radio, then TV"), Icon.Radio) { lib.sortFavorites("kind") { state.countryName(state.catalog.byA2[it]) } },
                        ))
                    }
                    ToolBtn(if (s != null) l("נבחרו ${s.size}", "${s.size} selected") else l("בחירה מרובה", "Select"), Icon.Check, on = s != null) { sel = if (s == null) emptySet() else null }
                    if (s != null && s.isNotEmpty()) {
                        val picked = { lib.favorites.filter { it.id in s } }
                        ToolBtn(l("לאוסף", "To a collection"), Icon.Folder) { state.sheet = bulkCollectionSheet(state, picked(), he) }
                        ToolBtn(l("ייצוא", "Export"), Icon.Share) { state.sheet = exportSheet(state, files, picked(), "favorites") }
                        ToolBtn(l("הסרה", "Remove"), Icon.Trash) {
                            state.confirm(l("להסיר ${s.size} מועדפים?", "Remove ${s.size} favourites?"), l("הסרה", "Remove")) { lib.removeFavorites(s); sel = null }
                        }
                    } else if (s == null) {
                        ToolBtn(l("ייצוא", "Export"), Icon.Share) { state.sheet = exportSheet(state, files, lib.favorites.toList(), "favorites") }
                        ToolBtn(l("בדיקת תקינות", "Health check"), Icon.Check) { runHealthCheck(state) }
                    }
                }
                1 -> {
                    ToolBtn(l("אוסף חדש", "New collection"), Icon.Plus) { state.ask(l("שם האוסף", "Collection name"), l("למשל: בוקר, נסיעות, ילדים", "e.g. morning, driving, kids")) { lib.newCollection(it.take(40)) } }
                    ToolBtn(l("ייבוא קובץ", "Import a file"), Icon.Folder) { files.pickImport() }
                    ToolBtn(l("ייבוא מכתובת", "Import from an address"), Icon.Share) { importUrlPrompt(state) }
                }
                2 -> {
                    ToolBtn(l("סטטיסטיקות", "Statistics"), Icon.Chart) { state.open(Page.Stats) }
                    ToolBtn(l("דרכון", "Passport"), Icon.Globe) { state.open(Page.Passport) }
                    if (lib.recent.isNotEmpty()) ToolBtn(l("מחיקת ההיסטוריה", "Clear history"), Icon.Trash) {
                        state.confirm(l("למחוק את כל ההיסטוריה?", "Clear the whole history?"), l("מחיקה", "Clear")) { lib.clearRecent(); state.toast(l("ההיסטוריה נמחקה", "History cleared")) }
                    }
                }
                3 -> {
                    ToolBtn(l("הוספת תחנה", "Add a station"), Icon.Plus) { state.open(Page.AddStation()) }
                    ToolBtn(l("ניגון מכתובת", "Play an address"), Icon.Play) { playUrlPrompt(state, act) }
                    ToolBtn(l("ייצוא", "Export"), Icon.Share) { state.sheet = exportSheet(state, files, lib.custom.toList(), "my-stations") }
                }
                else -> if (lib.hidden.isNotEmpty()) ToolBtn(l("להחזיר את כולם", "Restore all"), Icon.Hide) {
                    val was = lib.hidden.toList(); lib.clearHidden()
                    state.toast(l("כל המוסתרים חזרו", "Everything is back"), l("ביטול", "Undo")) { was.reversed().forEach { lib.hide(it) } }
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp + LocalFloatPad.current)) {
            when (t) {
                0 -> {
                    val list = lib.orderedFavorites().filter(::match)
                    if (list.isEmpty()) item {
                        if (q.isNotBlank()) EmptyNote(l("אין מועדף בשם הזה.", "No favourite by that name."))
                        else EmptyNote(l("אין עדיין מועדפים. לחצו על הכוכב ליד תחנה או ערוץ כדי לשמור אותם כאן.", "No favourites yet. Tap the star by a station or channel to keep it here."),
                            l("גלו תחנות", "Discover stations")) { state.home(); state.open(Page.Discover) }
                    }
                    items(list, key = { "f" + it.id }) { s ->
                        val n = list.indexOf(s)
                        val picked = sel
                        LibRow(state, radio, act, s, list, n = if (n < 9 && q.isBlank()) n + 1 else null,
                            onClick = if (picked != null) ({ sel = if (s.id in picked) picked - s.id else picked + s.id }) else null,
                            leading = if (picked != null) ({ CheckBox(s.id in picked) }) else null) {
                            if (picked == null) {
                                val pin = s.id in lib.pinnedFavs
                                SmallBtn(LibIcon.Pin, if (pin) l("ביטול נעיצה", "Unpin") else l("נעיצה לראש", "Pin to top"), on = pin) { lib.togglePin(s) }
                                SmallBtn(LibIcon.Up, l("למעלה", "Up")) { lib.moveFavorite(s, -1) }
                                SmallBtn(LibIcon.Down, l("למטה", "Down")) { lib.moveFavorite(s, 1) }
                                SmallBtn(Icon.More, l("פעולות", "Actions")) { state.sheet = itemSheet(state, act, s, he, list) }
                            }
                        }
                    }
                }
                1 -> {
                    val cols = lib.collections.filter { q.isBlank() || Tx.norm(it.name).contains(Tx.norm(q)) }
                    if (lib.collections.isEmpty()) item { EmptyNote(l("אוסף הוא רשימה משלכם: תחנות לבוקר, לנסיעה, לילדים. אפשר גם לייבא קובץ M3U.", "A collection is your own list: stations for the morning, the car, the kids. You can also import an M3U file.")) }
                    else if (cols.isEmpty()) item { EmptyNote(l("אין אוסף בשם הזה.", "No collection by that name.")) }
                    items(cols.chunked(2), key = { r -> "c" + r.joinToString { it.id } }) { r ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            for (c in r) Box(Modifier.weight(1f)) { Tile(c.name, l("${c.items.size} פריטים", "${c.items.size} items"), c.id) { state.open(Page.Collection(c.id)) } }
                            if (r.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                2 -> {
                    val list = lib.recent.filter(::match)
                    if (list.isEmpty()) item {
                        if (q.isNotBlank()) EmptyNote(l("אין בהיסטוריה שידור בשם הזה.", "Nothing by that name in the history."))
                        else EmptyNote(l("עוד לא ניגנתם כלום. כל תחנה או ערוץ שתפעילו יופיעו כאן.", "Nothing played yet. Every station or channel you play shows up here."),
                            l("הפתיעו אותי", "Surprise me")) { state.home(); act.surprise() }
                    }
                    var last = ""
                    val fmt = SimpleDateFormat("HH:mm", Locale.ROOT)
                    for (s in list) {
                        val at = lib.times[s.id]
                        val label = dayLabel(at, he)
                        if (label != last) { last = label; item(key = "d$label") { Spacer(Modifier.height(6.dp)); SectionHead(label) } }
                        item(key = "h" + s.id) {
                            LibRow(state, radio, act, s, list) {
                                if (at != null) Text(fmt.format(Date(at)), style = T.Sub, modifier = Modifier.padding(horizontal = 4.dp))
                                SmallBtn(Icon.Close, l("מחיקה מההיסטוריה", "Remove from history")) { lib.forget(s) }
                                SmallBtn(Icon.More, l("פעולות", "Actions")) { state.sheet = itemSheet(state, act, s, he, list) }
                            }
                        }
                    }
                }
                3 -> {
                    val list = lib.custom.filter(::match)
                    if (list.isEmpty()) item {
                        EmptyNote(l("יש לכם כתובת שידור משלכם? הוסיפו אותה והיא תופיע בדף הבית.", "Have a stream address of your own? Add it and it shows up on the home page."),
                            l("הוספת תחנה", "Add a station")) { state.open(Page.AddStation()) }
                    }
                    items(list, key = { "m" + it.id }) { s ->
                        LibRow(state, radio, act, s, list) {
                            SmallBtn(Icon.Edit, l("עריכה", "Edit")) { state.open(Page.AddStation(s)) }
                            SmallBtn(Icon.More, l("פעולות", "Actions")) { state.sheet = itemSheet(state, act, s, he, list) }
                        }
                    }
                }
                else -> {
                    val list = lib.hidden.filter(::match)
                    if (list.isEmpty()) item { EmptyNote(l("לא הסתרתם שום דבר.", "You have not hidden anything.")) }
                    items(list, key = { "x" + it.id }) { s ->
                        LibRow(state, radio, act, s, list, dim = true) {
                            Text(l("להחזיר", "Restore"), style = T.Chip, modifier = Modifier.padding(end = 6.dp).clip(RoundedCornerShape(LG.Radius)).border(1.dp, LG.Line, RoundedCornerShape(LG.Radius))
                                .press({ lib.unhide(s); state.toast(l("${lib.nameOf(s)} חזר לרשימות", "${lib.nameOf(s)} is back")) }, l("להחזיר", "Restore")).padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

/** several favourites into a collection (the site's colSheet with a list) */
internal fun bulkCollectionSheet(state: AppState, items: List<Station>, he: Boolean): SheetSpec {
    fun l(h: String, e: String) = if (he) h else e
    val lib = state.library
    return SheetSpec(l("הוספת ${items.size} פריטים לאוסף", "Add ${items.size} items to a collection"), lib.collections.map { c ->
        SheetItem(c.name, Icon.Folder, l("${c.items.size} פריטים", "${c.items.size} items")) {
            for (s in items) if (lib.collections.first { it.id == c.id }.items.none { it.id == s.id }) lib.toggleIn(lib.collections.first { it.id == c.id }, s)
            state.toast(l("נוסף ל\"${c.name}\"", "Added to \"${c.name}\""))
        }
    } + SheetItem(l("אוסף חדש…", "New collection…"), Icon.Plus) {
        state.ask(l("שם האוסף", "Collection name"), l("למשל: בוקר, נסיעות, ילדים", "e.g. morning, driving, kids")) { n -> lib.newCollection(n.take(40), items); state.toast(l("האוסף \"$n\" נוצר", "Collection \"$n\" created")) }
    })
}

/** Inside a collection: play, rename, export, share (link and QR), delete; ✕ removes an item. */
@Composable
fun CollectionScreen(state: AppState, radio: Radio, act: Actions, id: String, onBack: () -> Unit) {
    val he = LocalHebrew.current
    fun l(h: String, e: String) = if (he) h else e
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val lib = state.library
    val files = rememberLibFiles(state)
    val c: Library.Collection? = lib.collections.firstOrNull { it.id == id }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(c?.name ?: l("אוסף", "Collection"), onBack)
        if (c == null) { EmptyNote(l("האוסף הזה כבר לא קיים.", "This collection no longer exists."), l("כל האוספים", "All collections")) { state.back(); state.open(Page.Library(1)) }; return@Column }
        Text(l("${c.items.size} פריטים", "${c.items.size} items"), style = T.Sub, modifier = Modifier.padding(horizontal = LG.Gutter))
        Row(Modifier.fillMaxWidth().sideScroll().padding(horizontal = LG.Gutter, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(l("ניגון", "Play"), Icon.Play, { c.items.firstOrNull()?.let { act.play(it, c.items) } })
            Pill(l("שינוי שם", "Rename"), Icon.Edit, { state.ask(l("שם האוסף", "Collection name"), c.name, c.name) { lib.renameCollection(lib.collections.first { x -> x.id == id }, it) } })
            Pill(l("ייצוא", "Export"), Icon.Share, { state.sheet = exportSheet(state, files, c.items, c.name) })
            Pill(l("שיתוף", "Share"), Icon.Qr, { state.sheet = shareCollectionSheet(state, c, ctx) { clip.setText(AnnotatedString(it)) } })
            Pill(l("מחיקה", "Delete"), Icon.Trash, {
                state.confirm(l("למחוק את האוסף \"${c.name}\"?", "Delete the collection \"${c.name}\"?"), l("מחיקה", "Delete")) { lib.deleteCollection(c); state.back() }
            })
        }
        var q by rememberSaveable { mutableStateOf("") }
        if (c.items.size > 6) Field(q, { q = it }, l("חיפוש באוסף", "Search the collection"))
        val list = c.items.filter { q.isBlank() || Tx.norm(lib.nameOf(it)).contains(Tx.norm(q)) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp + LocalFloatPad.current)) {
            if (c.items.isNotEmpty() && list.isEmpty()) item { EmptyNote(l("אין באוסף שידור בשם הזה.", "Nothing by that name in the collection.")) }
            if (c.items.isEmpty()) item { EmptyNote(l("האוסף ריק. הוסיפו אליו מתפריט שלוש הנקודות של כל תחנה.", "The collection is empty. Add to it from any station's ⋯ menu.")) }
            items(list, key = { "i" + it.id }) { s ->
                LibRow(state, radio, act, s, list) {
                    SmallBtn(Icon.Close, l("הסרה מהאוסף", "Remove from the collection")) {
                        lib.removeFrom(lib.collections.first { it.id == id }, s)
                        state.toast(l("הוסר מ\"${c.name}\"", "Removed from \"${c.name}\""), l("ביטול", "Undo")) {
                            lib.collections.firstOrNull { it.id == id }?.let { now -> if (now.items.none { it.id == s.id }) lib.toggleIn(now, s) }
                        }
                    }
                    SmallBtn(Icon.More, l("פעולות", "Actions")) { state.sheet = itemSheet(state, act, s, he, list) }
                }
            }
        }
    }
}
