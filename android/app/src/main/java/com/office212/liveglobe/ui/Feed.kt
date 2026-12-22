package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.launch
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Browse
import com.office212.liveglobe.data.ListDef
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.playback.Radio

/** A home row: what it shows, its group (for the home editor), and a title override. */
class RowDef(val key: String, val group: String, val def: ListDef?, val title: String, val tv: Boolean, val local: (() -> List<Station>)? = null)

private val TIPS_HE = listOf("לחיצה כפולה על הגלובוס מתקרבת לנקודה.", "בכל כרטיס, לחיצה ארוכה פותחת אוספים, פרטים, QR ושיתוף.", "כל נקודת אור על הגלובוס היא תחנה. לחצו עליה והיא תתנגן.",
    "בתפריט של כל תחנה יש אוספים, פרטים, QR ושיתוף.", "מקלדת מחוברת? מקשי 1 עד 9 מנגנים את המועדפים לפי הסדר.", "במצב חקירה, התחנה שמתחת לכוונת מתנגנת בזמן שמסובבים.",
    "אפשר להצמיד כל ז'אנר, שפה, מדינה או חיפוש לדף הבית.", "קובץ M3U אפשר לייבא כאוסף מהספרייה.", "בנגן הטלוויזיה, הקלדת מספר במקלדת קופצת לערוץ לפי מיקומו ברשימה.",
    "החליקו ימינה או שמאלה על הסרגל התחתון כדי להחליף תחנה.", "בהגדרות אפשר לבחור מדינת בית, וקשת תימתח ממנה אל מה שמתנגן.", "בסטטיסטיקות מחכה לכם דרכון עם חותמת לכל מדינה שהאזנתם לה.")
private val TIPS_EN = listOf("Double-tap the globe to zoom in on a point.", "Long-press any card for collections, details, QR and sharing.", "Every light on the globe is a station. Tap it and it plays.",
    "Each station's menu has collections, details, QR and sharing.", "With a keyboard, keys 1 to 9 play your favourites in order.", "In explore mode, the station under the crosshair plays as you turn.",
    "Any genre, language, country or search can be pinned to the home page.", "An M3U file can be imported as a collection from the library.", "In the TV player, typing a number on a keyboard jumps to that channel.",
    "Swipe sideways on the bottom bar to change station.", "In Settings you can pick a home country; an arc will stretch from it to what plays.", "Your statistics hold a passport with a stamp for every country you listened to.")

fun homeRows(state: AppState, he: Boolean): List<RowDef> {
    val lib = state.library
    val c = state.selected ?: state.focus ?: state.home
    val cc = c?.a2 ?: "IL"
    fun D(k: String, v: String, group: String, title: String = "") = ListDef(k, v, title).let { RowDef("$k-$v", group, it, it.name(state.catalog, he), it.isTv) }
    val rows = ArrayList<RowDef>()
    if (state.settings.kids) {
        rows += RowDef("favs", "mine", ListDef("fav"), ListDef("fav").name(state.catalog, he), false) { lib.orderedFavorites() }
        for (k in listOf("kids", "animation", "family", "education")) rows += D("cat", k, "tv")
        for (k in listOf("children", "kids")) rows += D("tag", k, "genres")
        return rows
    }
    rows += RowDef("recent", "mine", ListDef("recent"), ListDef("recent").name(state.catalog, he), false) { lib.recent.toList() }
    rows += RowDef("favs", "mine", ListDef("fav"), ListDef("fav").name(state.catalog, he), false) { lib.orderedFavorites() }
    rows += RowDef("custom", "mine", ListDef("custom"), ListDef("custom").name(state.catalog, he), false) { lib.custom.toList() }
    for (col in lib.collections) rows += RowDef("col-" + col.id, "mine", ListDef("col", col.id, col.name), col.name, false) { col.items }
    rows += D("ct", cc, "country"); rows += D("cr", cc, "country")
    for (p in lib.pins) rows += RowDef("pin-" + p.id, "pinned", p, p.name(state.catalog, he), p.isTv)
    for (f in lib.followed.filter { it != cc }.take(4)) rows += D("cr", f, "follow")
    val mood = Browse.moodForHour(java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY))
    val part = when (mood) { "morning" -> if (he) "בוקר" else "morning"; "energy" -> if (he) "צהריים" else "afternoon"; "calm" -> if (he) "ערב" else "evening"; else -> if (he) "לילה" else "night" }
    rows += RowDef("time-$mood", "now", ListDef("mood", mood), if (he) "מתאים ל$part הזה" else "Right for this $part", false)
    // the site's long list, in its order
    rows += D("now", "", "world"); rows += D("top", "", "world"); rows += D("cat", "news", "tv", if (he) "ערוצי חדשות מכל העולם" else "News channels from around the world")
    rows += D("langr", "heb", "hebrew"); rows += D("langt", "heb", "hebrew"); rows += D("trend", "", "world")
    rows += D("cat", "music", "tv"); rows += D("tag", "news", "genres"); rows += D("cat", "sports", "tv"); rows += D("tag", "pop", "genres"); rows += D("cat", "kids", "tv"); rows += D("tag", "rock", "genres")
    rows += D("votes", "", "world"); rows += D("cat", "documentary", "tv"); rows += D("tag", "jazz", "genres"); rows += D("cat", "movies", "tv"); rows += D("tag", "classical", "genres")
    rows += D("cat", "entertainment", "tv"); rows += D("tag", "electronic", "genres"); rows += D("hq", "", "world", if (he) "רדיו באיכות גבוהה" else "High-quality radio")
    rows += D("cat", "travel", "tv"); rows += D("tag", "hip hop", "genres"); rows += D("cat", "cooking", "tv"); rows += D("tag", "80s", "genres"); rows += D("cat", "science", "tv"); rows += D("tag", "oldies", "genres")
    rows += D("tag", "jewish", "hebrew", if (he) "מוזיקה ותוכן יהודי" else "Jewish music and content")
    rows += D("cat", "religious", "tv"); rows += D("tag", "chillout", "genres"); rows += D("cat", "culture", "tv"); rows += D("tag", "latin", "genres"); rows += D("cat", "comedy", "tv"); rows += D("tag", "world music", "genres")
    rows += D("cat", "animation", "tv"); rows += D("tag", "talk", "genres"); rows += D("cat", "series", "tv"); rows += D("tag", "sports", "genres"); rows += D("cat", "lifestyle", "tv"); rows += D("tag", "reggae", "genres")
    rows += D("cat", "outdoor", "tv"); rows += D("tag", "metal", "genres")
    // the home editor's switches, the TV categories hidden in modes
    val on = state.settings.homeRows.split(',').toSet()
    val hiddenCats = state.settings.hiddenTvCats.split(',').toSet()
    return rows.filter { (it.group in on || (it.group == "world" && "world" in on) || it.group == "pinned" && "pins" in on || it.group == "follow" && "followed" in on || it.group == "now" && "time" in on || it.group == "tv" && "tvcats" in on) &&
        !(it.def?.k == "cat" && it.def.v in hiddenCats) }
}

/** The site's home rows, rising over the globe. The first groups show in full; the rest wait as chips under "עוד לגלות". */
@Composable
fun HomeFeed(state: AppState, radio: Radio, act: Actions) {
    val he = LocalHebrew.current
    // kids mode has no filter chips on the site, and a filter left from before must not empty the children's rows
    val kids = state.settings.kids
    val filter = if (kids) "all" else state.settings.filter
    // "להציג את כל N השורות" / "לצמצם" is remembered, as on the site
    val all = state.settings.allRows
    val rows = homeRows(state, he).filter { filter == "all" || (filter == "tv") == it.tv || it.local != null }
    val firstGroups = setOf("mine", "country", "pinned", "follow", "now")
    val lead = rows.filter { it.group !in firstGroups }
    // fewer than four left over simply show: nothing to fold away (app.js renderRows)
    val first = rows.filter { it.group in firstGroups } + (if (lead.size - 5 < 4) lead else lead.take(5))
    val rest = rows.filter { it !in first }
    val ls = androidx.compose.foundation.lazy.rememberLazyListState()
    val watch = remember { ScrollWatch() }
    val scope = rememberCoroutineScope()
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val screenPx = with(dens) { androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp.toPx() }
    LaunchedEffect(ls) { snapshotFlow { ls.firstVisibleItemIndex == 0 && ls.firstVisibleItemScrollOffset == 0 }.collect { if (it) watch.atTop() } }
    val toTop: () -> Unit = { watch.atTop(); scope.launch { ls.animateScrollToItem(0) } }
    // the top bar turns solid with a divider after 40dp of scroll; past 60% of the screen it shows the country pill (W8, W2)
    val solid = watch.y > with(dens) { 40.dp.toPx() } || ls.firstVisibleItemIndex > 0
    val scrolled = watch.y > screenPx * 0.6f || ls.firstVisibleItemIndex >= 4
    val cur = state.selected ?: state.focus ?: state.home
    Box(Modifier.fillMaxSize()) {
    LazyColumn(Modifier.fillMaxSize().testTag("feed").nestedScroll(watch.connection), ls, contentPadding = PaddingValues(top = 56.dp + with(dens) { androidx.compose.foundation.layout.WindowInsets.statusBars.getTop(dens).toDp() }, bottom = 24.dp + LocalFloatPad.current)) {
        if (!kids) item(key = "head") {
            Box(Modifier.padding(horizontal = LG.Gutter, vertical = 6.dp)) {
                Seg(listOf(tr("הכול", "All"), tr("רדיו", "Radio"), tr("טלוויזיה", "TV")), when (filter) { "radio" -> 1; "tv" -> 2; else -> 0 }) { state.settings.filter = listOf("all", "radio", "tv")[it] }
            }
        }
        if (!kids) item(key = "quick") { QuickCountries(state, act) }
        if (state.settings.picks && !state.settings.kids) item(key = "picks") { Spotlight(state, radio, act) }
        items(first, key = { "r-" + it.key }) { r -> HomeRow(state, radio, act, r) }
        if (rest.isNotEmpty()) {
            item(key = "more") {
                Spacer(Modifier.height(16.dp))
                SectionHead(tr("עוד לגלות", "More to discover"), if (all) tr("לצמצם", "Show less") else tr("להציג את כל ${rest.size} השורות", "Show all ${rest.size} rows")) { state.settings.allRows = !all }
                if (!all) {
                    Text(tr("ז'אנרים, קטגוריות טלוויזיה ורשימות מכל העולם. לחיצה פותחת את הרשימה המלאה.", "Genres, TV categories and lists from around the world. Tap one for the full list."),
                        style = T.Small, modifier = Modifier.padding(horizontal = LG.Gutter, vertical = 4.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(Modifier.padding(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        rest.forEach { r ->
                            Row(Modifier.clip(CircleShape).border(1.dp, LG.Line, CircleShape).press({ r.def?.let { state.open(Page.List(it)) } }, r.title, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(if (r.tv) LG.OnAir else LG.Accent)); Spacer(Modifier.width(6.dp))
                                Text(r.title, style = T.Sub.copy(color = LG.Muted))
                            }
                        }
                    }
                }
            }
            // the heading with "לצמצם" stays above what it opened
            if (all) items(rest, key = { "r-" + it.key }) { r -> HomeRow(state, radio, act, r) }
        }
        if (state.settings.tips && !kids) item(key = "tip") {
            val i = (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH) + java.util.Calendar.getInstance().get(java.util.Calendar.MONTH)) % TIPS_HE.size
            Text((if (he) "טיפ: " + TIPS_HE[i] else "Tip: " + TIPS_EN[i]), style = T.Small, modifier = Modifier.padding(horizontal = LG.Gutter, vertical = 14.dp))
        }
        item(key = "credits") {
            Text(tr("השידורים מגיעים מ־Radio Browser ומ־iptv-org. חלק מהשידורים נופלים מדי פעם או חסומים מחוץ לאזור שלהם; גלובוס חי עובר אז למקור חלופי או מודיע.",
                "Broadcasts come from Radio Browser and iptv-org. Some drop now and then or are blocked outside their region; Live Globe then switches to another source or tells you."),
                style = T.Sub, modifier = Modifier.padding(horizontal = LG.Gutter, vertical = 8.dp))
        }
    }
    // the top bar over the rows: clear at the top, solid surface with a 1px line once scrolled
    val barBg by androidx.compose.animation.animateColorAsState(if (solid) LG.Surface.copy(alpha = .97f) else LG.Night.copy(alpha = 0f), tween(180), label = "bar")
    Row(Modifier.fillMaxWidth().background(barBg).drawBehind { if (solid) drawLine(LG.Line, androidx.compose.ui.geometry.Offset(0f, size.height), androidx.compose.ui.geometry.Offset(size.width, size.height), 1.dp.toPx()) }
        .statusBarsPadding().height(56.dp).padding(start = 6.dp, end = LG.Gutter), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(Icon.Down, tr("חזרה לגלובוס", "Back to the globe"), { state.feedOpen = false })
        Box(Modifier.weight(1f)) { Text(tr("גלובוס חי", "Live Globe"), style = T.Brand, maxLines = 1, modifier = Modifier.press(toTop, tr("לראש העמוד", "Back to top"))) }
        // `#topCountry`: flag and the current country; a tap goes back to the top
        androidx.compose.animation.AnimatedVisibility(scrolled && cur != null, enter = androidx.compose.animation.fadeIn(tween(160)), exit = androidx.compose.animation.fadeOut(tween(160))) {
            if (cur != null) Row(Modifier.padding(end = 6.dp).clip(CircleShape).background(LG.Raised).border(1.dp, LG.Line, CircleShape).press(toTop, state.countryName(cur), CircleShape)
                .padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Flag(cur.a2, 20.dp); Spacer(Modifier.width(6.dp))
                Text(state.countryName(cur), style = T.Chip, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 130.dp))
            }
        }
        if (!kids) IconBtn(Icon.Edit, tr("עריכת דף הבית", "Edit the home page"), { state.open(Page.HomeEditor) })
    }
    BackToTop(watch, Modifier.align(Alignment.BottomEnd).padding(end = LG.Gutter, bottom = 16.dp), toTop)
    }
}

/** `.quick`: flag chips: followed countries, then the last visited, then the site's list. */
@Composable
fun QuickCountries(state: AppState, act: Actions) {
    val lib = state.library
    val codes = (lib.followed + lib.visited.take(8) + Browse.quickCountries).distinct().mapNotNull { state.catalog.byA2[it] }.take(22)
    val sel = (state.selected ?: state.focus)?.a2
    EdgeFadeLazyRow(contentPadding = PaddingValues(horizontal = LG.Gutter, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(codes, key = { it.a2 }) { c -> QChip(state.countryName(c), { state.feedOpen = false; act.openCountry(c) }, on = c.a2 == sel, lead = { Box(Modifier.padding(start = 8.dp)) { Flag(c.a2, 22.dp) } }) }
    }
}

/** Today's picks: the country's top channel, the station of the day, the country of the day. */
@Composable
fun Spotlight(state: AppState, radio: Radio, act: Actions) {
    val he = LocalHebrew.current
    val c = state.selected ?: state.focus ?: state.home ?: return
    // the site's daySeed: the same day gives the same picks
    val seed = java.util.Calendar.getInstance().let { it.get(java.util.Calendar.YEAR) * 372 + it.get(java.util.Calendar.MONTH) * 31 + it.get(java.util.Calendar.DAY_OF_MONTH) }
    LaunchedEffect(c.a2) { state.loadTv(c.a2) }
    var top by remember { mutableStateOf<List<Station>>(emptyList()) }
    LaunchedEffect(Unit) { top = state.rowCache["top-"] ?: runCatching { state.lists.load(state.catalog, ListDef("top"), "", 0, state.settings.saver).items }.getOrDefault(emptyList()).also { state.rowCache["top-"] = it } }
    val tvs = state.tvStations[c.a2]?.let { state.visible(it) }
    val tv = tvs?.firstOrNull()
    val stationOfDay = state.visible(top.take(120)).let { if (it.isEmpty()) null else it[seed % it.size] }
    val countries = state.catalog.countries.filter { (state.counts[it.a2] ?: 0) > 20 }.sortedBy { it.a2 }
    val countryOfDay = if (countries.isEmpty()) null else countries[seed % countries.size]
    Column(Modifier.padding(horizontal = LG.Gutter, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tv?.let { SpotCard(tr("בולט " + heIn(state.countryName(c)), "Top in " + state.countryName(c)), state.library.nameOf(it), state.countryName(c), it.logo, it.cc) { act.play(it, tvs, state) } }
        stationOfDay?.let { SpotCard(tr("תחנת היום", "Station of the day"), state.library.nameOf(it), state.countryName(state.catalog.byA2[it.cc]), it.logo, it.cc) { act.play(it, top, state) } }
        countryOfDay?.let { SpotCard(tr("מדינת היום", "Country of the day"), state.countryName(it), Browse.continents.firstOrNull { x -> x.first == it.continent }?.second?.let { x -> if (he) x.first else x.second } ?: "", "", it.a2) { state.feedOpen = false; act.openCountry(it) } }
    }
}

@Composable
private fun SpotCard(kicker: String, name: String, sub: String, logo: String, cc: String, onClick: () -> Unit) {
    val h = ((name.hashCode() and 0xffff) % 360).toFloat()
    Row(Modifier.fillMaxWidth().heightIn(min = 120.dp).clip(RoundedCornerShape(12.dp))
        .background(Brush.linearGradient(listOf(Color.hsl(h, .52f, .30f), Color.hsl((h + 50) % 360, .6f, .12f)))).press(onClick, name, RoundedCornerShape(12.dp)).padding(16.dp),
        verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(kicker, style = T.Sub.copy(color = Color.White.copy(alpha = .8f)))
            Text(name, style = T.Title.copy(color = Color.White, fontSize = T.Title.fontSize * .95f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) { Flag(cc, 18.dp); Spacer(Modifier.width(6.dp)); Text(sub, style = T.Sub.copy(color = Color.White.copy(alpha = .8f))) }
        }
        if (logo.isNotEmpty()) coil.compose.AsyncImage(model = logo, contentDescription = null, modifier = Modifier.size(84.dp).clip(RoundedCornerShape(10.dp)))
    }
}

/** One home row: heading with dice and "לכל הרשימה", then cards that load when the row comes into view. */
@Composable
fun HomeRow(state: AppState, radio: Radio, act: Actions, r: RowDef) {
    val he = LocalHebrew.current
    val key = r.key
    var items by remember(key) { mutableStateOf(r.local?.invoke() ?: state.rowCache[key]) }
    var failed by remember(key) { mutableStateOf(false) }
    var attempt by remember(key) { mutableIntStateOf(0) }
    if (r.local != null) items = r.local.invoke()
    LaunchedEffect(key, attempt) {
        if (r.local == null && items == null && r.def != null) {
            try { val l = state.busy { state.lists.load(state.catalog, r.def, "", 0, state.settings.saver).items }; state.rowCache[key] = l; items = l }
            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { failed = true }
        }
    }
    // "mine" rows hold both kinds: the filter picks inside them (app.js loadRow)
    val filter = state.settings.filter
    val list = items?.let { state.visible(it) }?.let { l -> if (r.local != null && filter != "all" && !state.settings.kids) l.filter { it.isTv == (filter == "tv") } else l }
    if (r.local != null && list.isNullOrEmpty()) return
    val empty = list != null && list.isEmpty()
    Column(Modifier.padding(top = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(end = LG.Gutter), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionHead(r.title) }
            if ((list?.size ?: 0) >= 3) IconBtn(Icon.Dice, tr("משהו אקראי מהשורה", "Something random from this row"), {
                val alive = list!!.filter { it.id !in state.deadNow }; (alive.filter { !it.geoBlocked }.ifEmpty { alive }).randomOrNull()?.let { act.play(it, list, state) } }, 36.dp, 20.dp, tint = LG.Muted)
            if (r.def != null && !list.isNullOrEmpty() && (list.size > 6 || !(r.tv || r.def.isLocal || r.def.k == "mood"))) Text(tr("לכל הרשימה", "See all"), style = T.Small, modifier = Modifier.press({ state.open(Page.List(r.def)) }).padding(6.dp))
        }
        when {
            failed -> EmptyNote(tr("הרשימה לא נטענה. בדקו את החיבור לאינטרנט.", "The list didn't load. Check the connection."), tr("לנסות שוב", "Try again")) { failed = false; attempt++ }
            list == null -> LazyRow(contentPadding = PaddingValues(horizontal = LG.Gutter), horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(5) { SkeletonCard(r.tv) } }
            empty -> Text(if (r.def?.k == "ct") state.countryName(state.catalog.byA2[r.def.v]).let { n -> tr("לא מצאנו ערוצי טלוויזיה פתוחים מ$n.", "We found no open TV channels from $n.") } else if (r.def?.k == "cr") state.countryName(state.catalog.byA2[r.def.v]).let { n -> tr("לא מצאנו תחנות רדיו פתוחות מ$n.", "We found no open radio stations from $n.") } else tr("הרשימה הזו ריקה כרגע.", "This list is empty for now."),
                style = T.Small, modifier = Modifier.padding(horizontal = LG.Gutter, vertical = 6.dp))
            else -> EdgeFadeLazyRow(contentPadding = PaddingValues(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(list.take(24), key = { it.id }) { s ->
                    Box(Modifier.longPressItem(state, act, s, list)) {
                        ItemCard(state, s, list, radio.station?.id == s.id, radio.status == Radio.Status.LIVE) { act.play(s, list, state) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SkeletonCard(tv: Boolean) {
    val t = rememberInfiniteTransition(label = "skc")
    val x by t.animateFloat(-1f, 2f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "x")
    val brush = Brush.linearGradient(listOf(LG.Surface, LG.Raised, LG.Surface), androidx.compose.ui.geometry.Offset(x * 600f - 300f, 0f), androidx.compose.ui.geometry.Offset(x * 600f + 300f, 0f))
    Box(Modifier.size(((if (tv) 200 else 124) * LG.cardScale).dp, ((if (tv) 112 else 124) * LG.cardScale).dp).clip(RoundedCornerShape(LG.Radius)).background(brush))
}
