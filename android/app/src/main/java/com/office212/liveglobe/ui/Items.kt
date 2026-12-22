package com.office212.liveglobe.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Browse
import com.office212.liveglobe.data.ListDef
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.playback.Radio
import kotlinx.coroutines.launch

/** Long-press anywhere on a card or row opens its actions (the site's ⋯ and right-click). */
fun Modifier.longPressItem(state: AppState, act: Actions, s: Station, list: List<Station>? = null): Modifier = this.pointerInput(s, list) {
    // the card inside is itself a button and takes the touch first, so the press is watched on its way down (the Initial pass)
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                if (e.changes.size > 1 || e.changes.any { !it.pressed || (it.position - down.position).getDistance() > viewConfiguration.touchSlop }) break
            }
            true
        }
        if (ended != null) return@awaitEachGesture
        state.sheet = itemSheet(state, act, s, state.hebrew, list)
        // the rest of this touch belongs to the long press: lifting the finger must not also play the item
        do { val e = awaitPointerEvent(PointerEventPass.Initial); e.changes.forEach { it.consume() } } while (e.changes.any { it.pressed })
    }
}

/** The star, everywhere: adding says so, removing says so and offers "ביטול", which puts the list back as it was (app.js toggleFav). */
fun toggleFav(state: AppState, s: Station) {
    val lib = state.library; val he = state.hebrew
    val was = lib.isFavorite(s.id); val before = lib.favorites.toList(); val pins = lib.pinnedFavs.toList()
    lib.toggleFavorite(s)
    if (was) state.toast(if (he) "הוסר מהמועדפים" else "Removed from favourites", if (he) "ביטול" else "Undo") { lib.restoreFavorites(before, pins) }
    else state.toast(if (he) "נוסף למועדפים" else "Added to favourites")
}

/** The item action sheet: play, favourite (with undo), collections, details, share, similar, country, website, hide (with undo). */
fun itemSheet(state: AppState, act: Actions, s: Station, he: Boolean, list: List<Station>? = null): SheetSpec {
    fun l(h: String, e: String) = if (he) h else e
    val lib = state.library
    val fav = lib.isFavorite(s.id)
    val country = state.catalog.byA2[s.cc]
    // kids mode: play and the star, nothing that leads out of the children's lists
    if (state.settings.kids) return SheetSpec(lib.nameOf(s), listOf(
        SheetItem(l("ניגון", "Play"), Icon.Play) { act.play(s, list) },
        SheetItem(if (fav) l("הסרה מהמועדפים", "Remove from favourites") else l("הוספה למועדפים", "Add to favourites"), if (fav) Icon.StarOn else Icon.Star, on = fav) { toggleFav(state, s) }))
    // the first genre with a name, else the first tag (app.js similarDef)
    val similar: ListDef? = when {
        s.isTv && s.group.isNotEmpty() -> ListDef("cat", s.group)
        // a genre people know, not the directory's odds and ends ("ilstations")
        !s.isTv && playerTags(s).isNotEmpty() -> ListDef("tag", playerTags(s).first())
        country != null -> ListDef(if (s.isTv) "ct" else "cr", s.cc)
        else -> null
    }
    val own = lib.custom.any { it.id == s.id }
    return SheetSpec(lib.nameOf(s), listOfNotNull(
        SheetItem(l("ניגון", "Play"), Icon.Play) { act.play(s, list) },
        SheetItem(if (fav) l("הסרה מהמועדפים", "Remove from favourites") else l("הוספה למועדפים", "Add to favourites"), if (fav) Icon.StarOn else Icon.Star, on = fav) { toggleFav(state, s) },
        if (s.alts.isNotEmpty() || s.id.startsWith("r:")) SheetItem(if (s.isTv) l("מקורות חלופיים לערוץ", "Other sources for this channel") else l("מקורות חלופיים לתחנה", "Other sources for this station"), Icon.Similar, if (s.alts.isEmpty()) "" else "${s.alts.size}") {
            state.otherSources(s) { a, q -> if (q == null) act.play(a) else act.play(a, q, state) }
        } else null,
        if (s.isTv) SheetItem(l("פתיחה במולטי־מסך", "Open in multi-view"), Icon.Grid) { state.multiView.clear(); state.multiView.add(s); state.multiPool = list ?: listOf(s); state.multiOpen = true } else null,
        SheetItem(l("הוספה לאוסף", "Add to a collection"), Icon.Folder) { state.sheet = collectionSheet(state, s, he) },
        SheetItem(l("פרטים מלאים", "Full details"), Icon.Info) { state.open(Page.Details(s)) },
        SheetItem(l("שיתוף קישור", "Share a link"), Icon.Share) { act.share(s) },
        similar?.let { d -> SheetItem(if (d.k == "tag") l("עוד ", "More ") + Browse.tagName(d.v, he) else d.name(state.catalog, he), Icon.Similar) { state.open(Page.List(d)) } },
        country?.let { c -> SheetItem(l("מעבר אל ", "Go to ") + state.countryName(c), Icon.Globe) { state.home(); act.openCountry(c) } },
        if (s.home.isNotEmpty()) SheetItem(l("אתר התחנה", "Station website"), Icon.Globe) { state.openUrl(s.home) } else null,
        if (own) SheetItem(l("עריכת התחנה שהוספתי", "Edit my station"), Icon.Edit) { state.open(Page.AddStation(s)) } else null,
        if (own) SheetItem(l("מחיקת התחנה שהוספתי", "Delete my station"), Icon.Trash, danger = true) {
            state.confirm(l("למחוק את ${lib.nameOf(s)}?", "Delete ${lib.nameOf(s)}?"), l("מחיקה", "Delete")) { lib.deleteCustom(s); state.toast(l("התחנה נמחקה", "Station deleted")) }
        } else SheetItem(l("הסתרה מהרשימות", "Hide from lists"), Icon.Hide, danger = true) {
            lib.hide(s); state.toast(l("${lib.nameOf(s)} הוסתר", "${lib.nameOf(s)} hidden"), l("ביטול", "Undo")) { lib.unhide(s) }
        },
    ))
}

fun collectionSheet(state: AppState, s: Station, he: Boolean): SheetSpec {
    fun l(h: String, e: String) = if (he) h else e
    val lib = state.library
    return SheetSpec(l("הוספה לאוסף", "Add to a collection"), lib.collections.map { c ->
        val inIt = c.items.any { it.id == s.id }
        SheetItem(c.name, if (inIt) Icon.Check else Icon.Folder, "${c.items.size}", on = inIt) {
            lib.toggleIn(c, s); state.toast(if (inIt) l("הוסר מ\"${c.name}\"", "Removed from \"${c.name}\"") else l("נוסף ל\"${c.name}\"", "Added to \"${c.name}\"")) }
    } + SheetItem(l("אוסף חדש…", "New collection…"), Icon.Plus) {
        state.ask(l("שם האוסף", "Collection name"), l("למשל: בוקר בעבודה", "e.g. Morning at work")) { n -> lib.newCollection(n, listOf(s)); state.toast(l("נוסף לאוסף $n", "Added to $n")) }
    })
}

/** The details page: art, name, country, note; actions; every fact the directory gives. */
@Composable
fun DetailsScreen(state: AppState, radio: Radio, act: Actions, s: Station, onBack: () -> Unit) {
    val he = LocalHebrew.current
    fun l(h: String, e: String) = if (he) h else e
    val lib = state.library
    val country = state.catalog.byA2[s.cc]
    val clip = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize()) {
        OverlayHead(l("פרטים", "Details"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = LG.Gutter, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (s.isTv) TvArt(s, 150.dp) else Art(lib.nameOf(s), logoOf(s), 110.dp, radius = 14.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(lib.nameOf(s), style = T.Title.copy(fontSize = T.Title.fontSize * .85f))
                    Row(verticalAlignment = Alignment.CenterVertically) { if (country != null) { Flag(country.a2, 20.dp); Spacer(Modifier.width(6.dp)) }; Text(state.countryName(country), style = T.Small) }
                    lib.notes[s.id]?.let { Text("“$it”", style = T.Sub, modifier = Modifier.padding(top = 4.dp)) }
                }
            }
            Spacer(Modifier.height(16.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(l("ניגון", "Play"), Icon.Play, { act.play(s) })
                val fav = lib.isFavorite(s.id)
                Pill(if (fav) l("במועדפים", "In favourites") else l("למועדפים", "Favourite"), if (fav) Icon.StarOn else Icon.Star, { toggleFav(state, s) }, on = fav)
                Pill(l("לאוסף", "To a collection"), Icon.Folder, { state.sheet = collectionSheet(state, s, he) })
                Pill(l("הערה", "Note"), Icon.Edit, { state.ask(l("הערה אישית", "Personal note"), l("למשל: התוכנית של שמונה בבוקר", "e.g. the 8 a.m. show"), lib.notes[s.id] ?: "", allowEmpty = true) { lib.setNote(s, it) } })
                Pill(l("שם משלי", "My own name"), Icon.Edit, { state.ask(l("שם משלי", "My own name"), s.name, lib.aliases[s.id] ?: "", allowEmpty = true) { lib.setAlias(s, it) } })
                if (s.id.startsWith("r:")) Pill(l("הצבעה במאגר", "Vote in the directory"), Icon.Star, {
                    if (!state.canVote(s.id)) state.toast(l("כבר הצבעתם לתחנה הזו. אפשר שוב בעוד כמה דקות", "Already voted. Try again in a few minutes"))
                    else scope.launch { val ok = state.radio.vote(s.id.removePrefix("r:")); if (!ok) state.voteFailed(s.id); state.toast(if (ok) l("ההצבעה נרשמה. תודה!", "Vote counted. Thank you!") else l("ההצבעה לא נרשמה", "The vote didn't go through")) }
                })
                if (s.lat != null && s.lng != null) Pill(l("הצגה על הגלובוס", "Show on the globe"), Icon.Globe, { state.home(); act.showOnGlobe(s) })
                Pill(l("העתקת כתובת השידור", "Copy the stream address"), Icon.Share, { clip.setText(AnnotatedString(s.url)); state.toast(l("הכתובת הועתקה", "Address copied")) })
                Pill(l("פתיחה בנגן אחר", "Open in another player"), Icon.Play, { state.openExternal(s) })
                Pill(l("שיתוף", "Share"), Icon.Share, { act.share(s) })
                Pill(l("קוד QR", "QR code"), Icon.Qr, { state.qr = s })
                Pill(l("כרטיס שיתוף כתמונה", "Share card picture"), Icon.Camera, { shareCard(ctx, state, s) })
            }
            Spacer(Modifier.height(18.dp))
            val nf = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US)
            // a saved favourite may be older than the directory's numbers: take them from the country's fresh list when it is loaded
            val f = state.stations[s.cc]?.firstOrNull { it.id == s.id } ?: s
            val facts = listOfNotNull(
                l("סוג", "Type") to (if (s.isTv) l("ערוץ טלוויזיה", "TV channel") else l("תחנת רדיו", "Radio station")),
                country?.let { l("מדינה", "Country") to state.countryName(it) },
                f.region.takeIf { it.isNotEmpty() }?.let { l("אזור", "Region") to it },
                f.language.takeIf { it.isNotEmpty() }?.let { l("שפה", "Language") to it.split(',').joinToString(", ") { x -> Browse.langs.firstOrNull { b -> b.rb.equals(x.trim(), true) }?.name(he) ?: x.trim().replaceFirstChar { c -> c.uppercase() } } },
                s.group.takeIf { it.isNotEmpty() }?.let { l("קטגוריה", "Category") to Browse.tvCatName(it, he) },
                playerTags(s).takeIf { it.isNotEmpty() && !s.isTv }?.let { l("תגיות", "Tags") to it.joinToString(", ") { t -> Browse.tagName(t, he) } },
                s.codec.takeIf { it.isNotEmpty() }?.let { l("פורמט", "Format") to it },
                s.bitrate.takeIf { it > 0 }?.let { l("קצב", "Bitrate") to "\u200E$it kbps" },
                s.quality.takeIf { it.isNotEmpty() }?.let { l("איכות", "Quality") to it },
                f.votes.takeIf { it > 0 }?.let { l("הצבעות במאגר", "Votes in the directory") to nf.format(it) },
                f.clicks.takeIf { it > 0 && !s.isTv }?.let { l("האזנות ביממה האחרונה", "Plays in the last day") to nf.format(it) },
                f.trend.takeIf { it != 0 }?.let { l("מגמה", "Trend") to "\u200E" + (if (it > 0) "+" else "") + nf.format(it) },
                if (f.lat != null) l("מיקום", "Location") to "\u200E%.2f, %.2f".format(java.util.Locale.US, f.lat, f.lng) else null,
                if (s.geoBlocked) l("הגבלה", "Restriction") to l("מוגבל לפי אזור", "Region-locked") else null,
                (state.stats.items[s.id] ?: 0L).takeIf { it > 0 }?.let { l("האזנתם", "You listened") to fmtDur(it, he) },
                l("כתובת", "Address") to s.url,
            )
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(LG.Surface)) {
                facts.forEach { (k, v) ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(k, style = T.Sub, modifier = Modifier.width(110.dp)); Text(v, style = T.Body.copy(fontSize = T.Body.fontSize * .9f), modifier = Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(24.dp + LocalFloatPad.current))
        }
    }
}

fun fmtDur(sec: Long, he: Boolean): String {
    val m = sec / 60; val h = m / 60
    return when {
        h >= 1 -> if (he) "${h} שע׳ ${m % 60} ד׳" else "${h}h ${m % 60}m"
        m >= 1 -> if (he) "$m ד׳" else "${m}m"
        else -> if (he) "$sec שנ׳" else "${sec}s"
    }
}
