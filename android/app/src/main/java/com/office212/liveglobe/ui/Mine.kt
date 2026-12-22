package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.office212.liveglobe.AppState
import com.office212.liveglobe.BuildConfig
import com.office212.liveglobe.data.Browse
import com.office212.liveglobe.data.ListDef
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.playback.Radio
import kotlinx.coroutines.launch

private fun l(he: Boolean, h: String, e: String) = if (he) h else e

/** The site's "עוד" sheet (W407): modes and tools. */
fun moreSheet(state: AppState, act: Actions, he: Boolean): SheetSpec = SheetSpec(l(he, "עוד", "More"), listOf(
    SheetItem(l(he, "פרופילים", "Profiles"), Icon.User, state.profileName.ifEmpty { l(he, "ראשי", "Main") }) { state.open(Page.Profiles) },
    SheetItem(l(he, "מצב נהיגה", "Car mode"), Icon.Car, l(he, "כפתורים גדולים", "Big buttons")) { state.open(Page.Car) },
    SheetItem(l(he, "מצב שעון לילה", "Night clock"), Icon.Clock) { state.open(Page.NightClock) },
    SheetItem(l(he, "שעון מעורר ותזכורות", "Alarms and reminders"), Icon.Bell) { state.open(Page.Alarms) },
    SheetItem(l(he, "מצב חקירה בגלובוס", "Explore the globe"), Icon.Target) { state.open(Page.Explore) },
    SheetItem(l(he, "מסע סביב העולם", "World tour"), Icon.Compass, if (state.touring) l(he, "פעיל", "On") else "", on = state.touring) { act.tour() },
    SheetItem(l(he, "משחק ניחושים", "Guessing game"), Icon.Game) { state.open(Page.Game) },
    SheetItem(l(he, "סטטיסטיקות ודרכון", "Statistics and passport"), Icon.Chart) { state.open(Page.Stats) },
    SheetItem(l(he, "אקולייזר ואפקטים", "Equaliser and effects"), Icon.Sliders) { state.open(Page.Equalizer) },
    SheetItem(l(he, "רעש רקע מרגיע", "Calming background noise"), Icon.Wave) { state.sheet = noiseSheet(state, he) },
    SheetItem(l(he, "טיימר שינה", "Sleep timer"), Icon.Moon, sleepLabel(state, he), on = state.sleepUntil > 0) { state.sheet = sleepSheet(state, he) },
    SheetItem(l(he, "חלון צף לנגן", "Floating player window"), Icon.Pip) { act.globeOp("pip", null) },
    SheetItem(if (state.settings.kids) l(he, "יציאה ממצב ילדים", "Leave kids mode") else l(he, "מצב ילדים", "Kids mode"), Icon.User) { act.globeOp("kids", !state.settings.kids) },
    SheetItem(l(he, "לוח פקודות", "Command palette"), Icon.Search) { state.open(Page.Palette) },
    SheetItem(l(he, "מה חדש וכל היכולות", "What's new and everything it does"), Icon.Info) { state.open(Page.WhatsNew) },
    SheetItem(l(he, "הגדרות", "Settings"), Icon.Gear) { state.open(Page.Settings) },
    SheetItem(l(he, "אודות ואבחון", "About and diagnostics"), Icon.Info) { state.open(Page.About) },
))

/** The globe's "more" sheet (W53–W63). */
fun globeSheet(state: AppState, act: Actions, he: Boolean): SheetSpec = SheetSpec(l(he, "הגלובוס", "The globe"), listOf(
    SheetItem(l(he, "מצב חקירה במסך מלא", "Full-screen explore mode"), Icon.Target, l(he, "התחנה שמתחת לכוונת מתנגנת", "The station under the crosshair plays")) { state.open(Page.Explore) },
    SheetItem(l(he, "רולטת מדינות", "Country roulette"), Icon.Dice) { act.roulette() },
    SheetItem(l(he, "מפת חום של תחנות", "Heat map of stations"), Icon.Chart, on = state.settings.colouring == "heat") { state.settings.colouring = if (state.settings.colouring == "heat") "plain" else "heat"; state.rebuildScene() },
    SheetItem(l(he, "המדינות שהאזנתי להן", "Countries I've listened to"), Icon.Globe, on = state.settings.colouring == "visited") { state.settings.colouring = if (state.settings.colouring == "visited") "plain" else "visited"; state.rebuildScene() },
    SheetItem(l(he, "להזיז את השעה", "Move the time"), Icon.Clock, l(he, "איפה יום ואיפה לילה", "Where it's day and night")) { state.sheet = timeSheet(state, act, he) },
    SheetItem(l(he, "תחנות קרובות אליי", "Stations near me"), Icon.Locate) { state.open(Page.NearMe) },
    SheetItem(l(he, "איפוס התצוגה", "Reset the view"), Icon.Home) { act.globeOp("reset", null) },
    SheetItem(l(he, "שמירת הגלובוס כתמונה", "Save the globe as a picture"), Icon.Camera) { act.globeOp("save", null) },
    SheetItem(l(he, "כל הגדרות הגלובוס", "All globe settings"), Icon.Gear) { state.settingsGroup = "globe"; state.open(Page.Settings) },
))

fun timeSheet(state: AppState, act: Actions, he: Boolean): SheetSpec = SheetSpec(l(he, "איפה יום ואיפה לילה", "Where it's day and night"),
    listOf(SheetItem(l(he, "חזרה לעכשיו", "Back to now"), Icon.Clock) { state.timeShift = 0f; act.globeOp("time", 0f) }), extra = {
        val v = state.timeShift
        Column(Modifier.padding(horizontal = 12.dp)) {
            Text(if (v == 0f) l(he, "עכשיו", "Now") else if (he) "${hoursText(v)} שעות ${if (v > 0) "קדימה" else "אחורה"}" else "${hoursText(v)} hours ${if (v > 0) "ahead" else "back"}", style = T.Body)
            LgSlider(v, { x -> val s = Math.round(x * 2) / 2f; state.timeShift = s; act.globeOp("time", s) }, -12f..12f)
        }
    })

private fun hoursText(v: Float) = kotlin.math.abs(v).let { if (it % 1f == 0f) "${it.toInt()}" else "$it" }

/** "במה להפתיע?" (W272–W280). */
fun surpriseSheet(state: AppState, act: Actions, he: Boolean): SheetSpec {
    val c = state.focus ?: state.home
    val pinnedTags = state.library.pins.filter { it.k == "tag" }
    return SheetSpec(l(he, "במה להפתיע?", "Surprise me with…"), listOfNotNull(
        SheetItem(l(he, "רדיו מכל העולם", "Radio from anywhere"), Icon.Globe) { act.surpriseWith("world", null) },
        SheetItem(l(he, "ערוץ טלוויזיה אקראי", "A random TV channel"), Icon.Tv) { act.surpriseWith("tv", null) },
        c?.let { SheetItem(l(he, "רק מ", "Only from ") + state.countryName(it), Icon.Target) { act.surpriseWith("country", null) } },
        SheetItem(l(he, "מהמועדפים שלי", "From my favourites"), Icon.Star) { act.surpriseWith("favs", null) },
        if (pinnedTags.isNotEmpty()) SheetItem(l(he, "מהז'אנרים שהצמדתי", "From the genres I pinned"), Icon.Folder) { act.surpriseWith("tag", pinnedTags.random().v) } else null,
        SheetItem(l(he, "רולטת מדינות", "Country roulette"), Icon.Dice, l(he, "הגלובוס מסתובב ונוחת", "The globe spins and lands")) { act.roulette() },
    ) + Browse.continents.map { (k, n) -> SheetItem(l(he, "מדינה אקראית ב", "A random country in ") + (if (he) n.first else n.second), Icon.Map) { act.surpriseWith("continent", k) } }
      + SheetItem(l(he, "מסע סביב העולם", "World tour"), Icon.Compass, l(he, "מדינה חדשה כל כמה שניות", "A new country every few seconds")) { act.tour() })
}

/** Multi-view (W216): up to four channels at once, muted except the tapped one. Its own players, so radio and TV playback are left alone. */
@Composable
fun MultiView(state: AppState, radio: Radio, act: Actions) {
    val he = LocalHebrew.current
    val ctx = LocalContext.current
    var focus by remember { mutableIntStateOf(0) }
    val players = remember { HashMap<String, androidx.media3.exoplayer.ExoPlayer>() }
    val cells = state.multiView.toList()
    LaunchedEffect(Unit) { radio.controller?.pause() }
    DisposableEffect(Unit) { onDispose { players.values.forEach { it.release() }; players.clear() } }
    for (s in cells) if (!players.containsKey(s.id)) players[s.id] = androidx.media3.exoplayer.ExoPlayer.Builder(ctx).build().apply {
        setMediaItem(androidx.media3.common.MediaItem.Builder().setUri(s.url).apply { if (s.url.contains(".m3u8")) setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8) }.build())
        trackSelectionParameters = trackSelectionParameters.buildUpon().setMaxVideoSize(960, 540).build()
        prepare(); playWhenReady = true
    }
    players.keys.filter { k -> cells.none { it.id == k } }.forEach { players.remove(it)?.release() }
    cells.forEachIndexed { i, s -> players[s.id]?.volume = if (i == focus) 1f else 0f }
    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icon.Close, l(he, "סגירת המולטי־מסך", "Close multi-view"), { state.multiOpen = false }, tint = Color.White)
            Text(l(he, "מולטי־מסך", "Multi-view"), style = T.NameBold.copy(color = Color.White), modifier = Modifier.weight(1f))
            if (cells.size < 4) Btn(l(he, "הוספת ערוץ", "Add a channel"), {
                state.sheet = SheetSpec(l(he, "איזה ערוץ להוסיף?", "Which channel to add?"), state.multiPool.filter { p -> cells.none { it.id == p.id } && p.isTv }.take(40)
                    .map { p -> SheetItem(p.name, Icon.Plus, state.countryName(state.catalog.byA2[p.cc])) { if (state.multiView.size < 4) state.multiView.add(p) else state.toast(l(he, "אפשר להציג עד ארבעה ערוצים", "Up to four channels")) } })
            }, primary = false, icon = Icon.Plus)
        }
        val cols = if (cells.size <= 1) 1 else 2
        LazyVerticalGrid(GridCells.Fixed(cols), Modifier.weight(1f), contentPadding = PaddingValues(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(cells.size) { i ->
                val s = cells[i]
                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).border(if (i == focus) 3.dp else 0.dp, if (i == focus) LG.Accent else Color.Transparent).press({ focus = i }, state.library.nameOf(s), RoundedCornerShape(0.dp), 1f)) {
                    AndroidView({ c -> androidx.media3.ui.PlayerView(c).apply { useController = false; player = players[s.id] } }, Modifier.fillMaxSize(), update = { it.player = players[s.id] })
                    Text(state.library.nameOf(s), style = T.Sub.copy(color = Color.White), modifier = Modifier.align(Alignment.BottomStart).background(Color.Black.copy(alpha = .6f)).padding(horizontal = 6.dp, vertical = 2.dp))
                    IconBtn(Icon.Close, l(he, "הסרת ", "Remove ") + state.library.nameOf(s), { state.multiView.remove(s); if (state.multiView.isEmpty()) state.multiOpen = false; if (focus >= state.multiView.size) focus = 0 }, 32.dp, 18.dp, Color.Black.copy(alpha = .6f), Color.White)
                }
            }
        }
    }
}

/** QR code of a station's share link (W325). */
@Composable
fun QrOverlay(state: AppState, s: Station, act: Actions) {
    val link = state.shareLinkOf(s)
    val bmp = remember(link) { qrBitmap(link, 720) }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .7f)).press({ state.qr = null }, null, RoundedCornerShape(0.dp), 1f), contentAlignment = Alignment.Center) {
        Column(Modifier.padding(24.dp).clip(RoundedCornerShape(16.dp)).background(LG.Raised).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(state.library.nameOf(s), style = T.Title.copy(fontSize = T.Title.fontSize * .8f), textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            if (bmp != null) androidx.compose.foundation.Image(bmp.asImageBitmapCompat(), null, Modifier.size(260.dp).clip(RoundedCornerShape(8.dp)).background(Color.White).padding(10.dp))
            Spacer(Modifier.height(10.dp))
            Text(link, style = T.Sub, textAlign = TextAlign.Center, maxLines = 3)
            Spacer(Modifier.height(12.dp))
            Btn(tr("שיתוף", "Share"), { act.share(s) })
        }
    }
}

fun android.graphics.Bitmap.asImageBitmapCompat() = this.asImageBitmap()

/** A QR code drawn with ZXing. */
fun qrBitmap(text: String, size: Int): android.graphics.Bitmap? = try {
    val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, size, size, mapOf(com.google.zxing.EncodeHintType.MARGIN to 1))
    android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.RGB_565).apply { for (x in 0 until size) for (y in 0 until size) setPixel(x, y, if (m[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE) }
} catch (e: Exception) { null }

/** About and diagnostics (W504): version, directory statistics, live checks of the sources. */
@Composable
fun AboutScreen(state: AppState, onBack: () -> Unit) {
    val he = LocalHebrew.current
    var stats by remember { mutableStateOf<org.json.JSONObject?>(null) }
    var noStats by remember { mutableStateOf(false) }
    val checks = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(Unit) {
        stats = runCatching { state.radio.stats() }.getOrNull(); noStats = stats == null
        for ((name, url) in listOf("Radio Browser" to "https://all.api.radio-browser.info/json/servers", "iptv-org" to "https://iptv-org.github.io/iptv/countries/is.m3u",
            "Open-Meteo" to "https://api.open-meteo.com/v1/forecast?latitude=32&longitude=35&current=temperature_2m", l(he, "ויקיפדיה", "Wikipedia") to "https://he.wikipedia.org/w/api.php?action=query&meta=siteinfo&format=json",
            l(he, "רשימת התחנות המשותפת", "The shared station list") to com.office212.liveglobe.data.CatalogRepo.REMOTE)) {
            checks[name] = "…"
            val t0 = System.currentTimeMillis()
            val ok = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { (java.net.URL(url).openConnection() as java.net.HttpURLConnection).run { connectTimeout = 8000; readTimeout = 8000; val c = responseCode; disconnect(); c in 200..399 } }.getOrDefault(false) }
            checks[name] = if (ok) l(he, "תקין", "OK") + " · ${System.currentTimeMillis() - t0} ms" else l(he, "לא זמין", "Unavailable")
        }
    }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(l(he, "אודות ואבחון", "About and diagnostics"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(LG.Gutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(l(he, "גלובוס חי לאנדרואיד", "Live Globe for Android") + " " + BuildConfig.VERSION_NAME, style = T.NameBold)
            Text(l(he, "רדיו וטלוויזיה בשידור חי מכל העולם. בלי פרסומות, בלי חשבון ובלי מעקב. השידורים שייכים לגופי השידור; האפליקציה רק מפנה אליהם.",
                "Live radio and TV from around the world. No ads, no account, no tracking. The broadcasts belong to their broadcasters; the app only points to them."), style = T.Small)
            val cat = state.catalog
            Text(l(he, "רשימת התחנות: גרסה ${cat.version}, עודכנה ${cat.updated}", "Station list: version ${cat.version}, updated ${cat.updated}"), style = T.Small)
            stats?.let { s ->
                SectionHeadPlain(l(he, "המאגר של Radio Browser", "The Radio Browser directory"))
                for ((k, h, e) in listOf(Triple("stations", "תחנות", "Stations"), Triple("countries", "מדינות", "Countries"), Triple("languages", "שפות", "Languages"), Triple("tags", "תגיות", "Tags"), Triple("clicks_last_day", "האזנות ביממה האחרונה", "Plays in the last day")))
                    Row { Text(if (he) h else e, style = T.Small, modifier = Modifier.weight(1f)); Text("%,d".format(s.optLong(k)), style = T.Body) }
            }
            if (noStats) Text(l(he, "המאגר של Radio Browser לא זמין כרגע", "The Radio Browser directory is unavailable right now"), style = T.Small)
            SectionHeadPlain(l(he, "בדיקת המקורות", "Checking the sources"))
            checks.forEach { (k, v) -> Row { Text(k, style = T.Small, modifier = Modifier.weight(1f)); Text(v, style = T.Body.copy(color = if (v.startsWith("✓") || v.contains("OK") || v.contains("תקין")) LG.Text else LG.Muted)) } }
            Text(l(he, "צילומי כדור הארץ: NASA Blue Marble ו־Black Marble. תחנות: Radio Browser. ערוצים: iptv-org. מזג אוויר: Open-Meteo. גופנים: Heebo ו־Karantina.",
                "Earth imagery: NASA Blue Marble and Black Marble. Stations: Radio Browser. Channels: iptv-org. Weather: Open-Meteo. Fonts: Heebo and Karantina."), style = T.Sub)
            SectionHeadPlain(l(he, "מקורות המידע", "Where it all comes from"))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((n, u) in listOf("Radio Browser" to "https://www.radio-browser.info/", "iptv-org" to "https://github.com/iptv-org/iptv", "Open-Meteo" to "https://open-meteo.com/", l(he, "ויקיפדיה", "Wikipedia") to "https://he.wikipedia.org/"))
                    Pill(n, Icon.Globe, { state.openUrl(u) })
                Pill(l(he, "מה חדש וכל היכולות", "What's new and everything it does"), Icon.Info, { state.open(Page.WhatsNew) })
                Pill(l(he, "קיצורי מקלדת", "Keyboard shortcuts"), Icon.List, { state.open(Page.Shortcuts) })
            }
        }
    }
}

@Composable
fun SectionHeadPlain(t: String) { Text(t, style = T.RowHead, modifier = Modifier.padding(top = 10.dp)) }

/** What's new and everything it does (W502): the website's own feature list, features.json, shared with the app. */
@Composable
fun WhatsNewScreen(state: AppState, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val ctx = LocalContext.current
    val groups = remember { runCatching { org.json.JSONObject(ctx.assets.open("features.json").bufferedReader().readText()).getJSONArray("groups") }.getOrNull() }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(l(he, "מה חדש וכל היכולות", "What's new and everything it does"), onBack)
        LazyColumn(contentPadding = PaddingValues(LG.Gutter)) {
            item { Text(l(he, "הרשימה המלאה של מה שגלובוס חי יודע לעשות, כמו באתר.", "Everything Live Globe does, the same list as the website (in Hebrew)."), style = T.Small) }
            if (groups != null) for (i in 0 until groups.length()) {
                val g = groups.getJSONObject(i); val items = g.getJSONArray("items")
                item { Text(g.getString("title"), style = T.RowHead.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Rtl, textAlign = TextAlign.Right), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) }
                items(items.length()) { j -> CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Rtl) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Text("•  ", style = T.Small.copy(color = LG.Accent)); Text(items.getString(j), style = T.Body.copy(fontSize = T.Body.fontSize * .92f), modifier = Modifier.weight(1f)) } } }
            }
        }
    }
}

/** Keyboard shortcuts (W429–W457), for a keyboard or remote connected to the phone. */
@Composable
fun ShortcutsScreen(state: AppState, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val keys = listOf("Space" to l(he, "ניגון / השהיה", "Play / pause"), "N / P" to l(he, "הבא / הקודם", "Next / previous"), "M" to l(he, "השתקה", "Mute"),
        "F" to l(he, "טלוויזיה במסך מלא", "TV full screen"), "S" to l(he, "הפתיעו אותי", "Surprise me"), "/" to l(he, "חיפוש", "Search"), "C" to l(he, "בחירת מדינה", "Choose a country"),
        "B" to l(he, "גלו", "Discover"), "," to l(he, "הגדרות", "Settings"), "R" to l(he, "רולטת מדינות", "Country roulette"), "Esc" to l(he, "חזרה", "Back"),
        "↑ / ↓" to l(he, "עוצמה (ובטלוויזיה: זפזופ)", "Volume (in TV: change channel)"), "E" to l(he, "אקולייזר", "Equaliser"), "1–9" to l(he, "ניגון מועדף לפי מספר", "Play favourite by number"),
        "0–9 " + l(he, "בטלוויזיה", "in TV") to l(he, "הקלדת מספר ערוץ", "Type a channel number"), "⌫" to l(he, "חזרה לערוץ הקודם", "Previous channel"),
        "L / I / A " + l(he, "בטלוויזיה", "in TV") to l(he, "רשימת ערוצים / סטטיסטיקות / יחס תמונה", "Channel list / stats / aspect"), "Y" to l(he, "הספרייה", "Library"),
        "X" to l(he, "מצב חקירה", "Explore mode"), "G" to l(he, "משחק ניחושים", "Guessing game"), "Ctrl+K" to l(he, "לוח פקודות", "Command palette"), "?" to l(he, "קיצורי מקלדת", "Keyboard shortcuts"),
        "D / H" to l(he, "מצב נהיגה / שעון לילה", "Car mode / night clock"), "T" to l(he, "בהיר / כהה", "Light / dark"), "U" to l(he, "תפריט עוד", "More menu"),
        l(he, "חצים על הגלובוס", "Arrows on the globe") to l(he, "סיבוב, + / − זום, Enter בחירת המדינה במרכז", "Turn, + / − zoom, Enter picks the country in the middle"))
    Column(Modifier.fillMaxSize()) {
        OverlayHead(l(he, "קיצורי מקלדת", "Keyboard shortcuts"), onBack)
        LazyColumn(contentPadding = PaddingValues(LG.Gutter)) {
            item { Text(l(he, "למקלדת או לשלט שמחוברים לטלפון.", "For a keyboard or remote connected to the phone."), style = T.Small, modifier = Modifier.padding(bottom = 8.dp)) }
            items(keys) { (k, d) -> Row(Modifier.padding(vertical = 6.dp)) {
                // the keys read left to right in both languages, against the page's own edge
                Text(k, style = T.NameBold.copy(textDirection = androidx.compose.ui.text.style.TextDirection.Ltr, textAlign = if (he) TextAlign.Right else TextAlign.Left), modifier = Modifier.width(128.dp))
                Spacer(Modifier.width(12.dp)); Text(d, style = T.Body, modifier = Modifier.weight(1f)) } }
        }
    }
}

/** The home editor (W287–W288): which row groups show, and the pinned lists in order. */
@Composable
fun HomeEditorScreen(state: AppState, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val groups = listOf("mine" to l(he, "שלי: היסטוריה, מועדפים, אוספים", "Mine: history, favourites, collections"), "country" to l(he, "המדינה שנבחרה", "The chosen country"),
        "pins" to l(he, "רשימות שהצמדתי", "Lists I pinned"), "followed" to l(he, "מדינות במעקב", "Followed countries"), "time" to l(he, "מתאים לשעה הזו", "Right for this hour"),
        "world" to l(he, "מכל העולם", "From around the world"), "hebrew" to l(he, "בעברית", "In Hebrew"), "tvcats" to l(he, "קטגוריות טלוויזיה", "TV categories"), "genres" to l(he, "ז'אנרים", "Genres"))
    val on = state.settings.homeRows.split(',').toMutableSet()
    Column(Modifier.fillMaxSize()) {
        OverlayHead(l(he, "עריכת דף הבית", "Edit the home page"), onBack)
        LazyColumn(contentPadding = PaddingValues(LG.Gutter)) {
            item { SectionHeadPlain(l(he, "מה מופיע בדף הבית", "What the home page shows")) }
            items(groups) { (k, n) -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(n, style = T.Body, modifier = Modifier.weight(1f))
                LgSwitch(k in on, { v -> if (v) on.add(k) else on.remove(k); state.settings.homeRows = on.joinToString(",") }, n)
            } }
            item { SectionHeadPlain(l(he, "הרשימות שהצמדתי", "Pinned lists")) }
            if (state.library.pins.isEmpty()) item { Text(l(he, "עוד לא הצמדתם רשימות. בכל רשימה יש כפתור \"הצמדה לדף הבית\".", "No pinned lists yet. Every list has a \"Pin to home\" button."), style = T.Small) }
            items(state.library.pins.toList(), key = { it.id }) { p -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.name(state.catalog, he), style = T.Body, modifier = Modifier.weight(1f))
                IconBtn(Icon.Up, l(he, "למעלה", "Up"), { state.library.movePin(p, -1) }, 40.dp, 20.dp)
                IconBtn(Icon.Down, l(he, "למטה", "Down"), { state.library.movePin(p, 1) }, 40.dp, 20.dp)
                IconBtn(Icon.Close, l(he, "הסרה", "Remove"), { state.library.togglePinList(p) }, 40.dp, 20.dp)
            } }
        }
    }
}

/** Stations within 150 km (W282). The location is asked once; without it, the network country is used. */
@Composable
fun NearMeScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val ctx = LocalContext.current
    var list by remember { mutableStateOf<List<Station>?>(null) }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun load(lat: Double, lng: Double) = scope.launch { list = runCatching { state.radio.near(state.catalog, lat, lng) }.getOrDefault(emptyList()) }
    val launcher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        val loc = if (ok) state.lastLocation() else null
        if (loc != null) load(loc.first, loc.second)
        else { note = l(he, "בלי הרשאת מיקום: מוצגות תחנות סביב מרכז המדינה שלכם.", "Without location access: stations around the middle of your country."); state.home?.let { load(it.lat, it.lng) } }
    }
    LaunchedEffect(Unit) {
        val loc = state.lastLocation()
        if (loc != null) load(loc.first, loc.second) else launcher.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION)
    }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(l(he, "תחנות ברדיוס 150 ק\"מ ממני", "Stations within 150 km"), onBack)
        if (note.isNotEmpty()) Text(note, style = T.Small, modifier = Modifier.padding(horizontal = LG.Gutter))
        when (val l2 = list) {
            null -> SkeletonRows()
            else -> if (l2.isEmpty()) EmptyNote(l(he, "לא מצאנו תחנות עם מיקום ידוע קרוב אליכם.", "No stations with a known location near you."))
                else StationGrid(state, radio, act, state.visible(l2), "list", false, null)
        }
    }
}

/** Explore mode (W286): full-screen globe with a crosshair; when you stop turning, the station under it plays. */
@Composable
fun ExploreScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    LaunchedEffect(Unit) { act.globeOp("explore", true); state.toast(l(he, "סובבו את הגלובוס: התחנה שמתחת לכוונת תתנגן", "Turn the globe: the station under the crosshair plays")) }
    DisposableEffect(Unit) { onDispose { act.globeOp("explore", false) } }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.align(Alignment.Center).size(46.dp).border(2.dp, LG.Accent, CircleShape))
        Box(Modifier.align(Alignment.Center).size(6.dp).clip(CircleShape).background(LG.Accent))
        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(16.dp).clip(RoundedCornerShape(12.dp)).background(LG.Surface.copy(alpha = .92f)).padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Text(state.exploreName.ifEmpty { l(he, "סובבו את הגלובוס", "Turn the globe") }, style = T.NameBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (state.exploreSub.isNotEmpty()) Text(state.exploreSub, style = T.Sub)
        }
        Row(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(Icon.Plus, l(he, "התקרבות", "Zoom in"), { act.zoom(1.5) }, 48.dp, 24.dp, LG.Raised)
            IconBtn(Icon.Minus, l(he, "התרחקות", "Zoom out"), { act.zoom(1 / 1.5) }, 48.dp, 24.dp, LG.Raised)
            Btn(l(he, "סיום", "Done"), onBack)
        }
    }
}

/** First visit (W500): welcome, home country (guessed, changeable), tastes, then go. */
@Composable
fun OnboardingScreen(state: AppState, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val tastes = listOf("news", "pop", "rock", "jazz", "classical", "electronic", "hits", "oldies", "chillout", "latin", "talk", "jewish", "sports", "hip hop")
    val ctx = LocalContext.current
    // kept in the app's state: choosing the home country opens another page over this one
    val chosen = state.tastes
    // however it is left, the welcome does not come back (the site's onClose), in this profile or in another
    LaunchedEffect(Unit) { state.settings.onboarded = BuildConfig.VERSION_NAME
        ctx.getSharedPreferences("lg", android.content.Context.MODE_PRIVATE).edit().putString("seenVersion", BuildConfig.VERSION_NAME).apply() }
    val home = state.catalog.byA2[state.settings.homeCc] ?: state.home
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(LG.Gutter)) {
        Text(l(he, "ברוכים הבאים", "Welcome"), style = T.Title.copy(fontSize = T.Title.fontSize * 1.3f))
        Spacer(Modifier.height(8.dp))
        Text(l(he, "גלובוס חי מביא רדיו וטלוויזיה בשידור חי מכל מדינה. שתי בחירות קצרות והכול מוכן.", "Live Globe brings live radio and TV from every country. Two quick choices and you're set."), style = T.Small)
        Spacer(Modifier.height(22.dp))
        Text(l(he, "איפה הבית?", "Where's home?"), style = T.RowHead)
        Spacer(Modifier.height(8.dp))
        if (home != null) QChip(state.countryName(home), { state.open(Page.Countries(forHome = true)) }, on = true, lead = { Box(Modifier.padding(start = 8.dp)) { Flag(home.a2, 22.dp) } })
        Spacer(Modifier.height(22.dp))
        Text(l(he, "מה אוהבים לשמוע?", "What do you like to hear?"), style = T.RowHead)
        Spacer(Modifier.height(8.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tastes.forEach { t -> QChip(Browse.tagName(t, he), { if (!chosen.remove(t)) chosen.add(t) }, on = t in chosen) }
        }
        Spacer(Modifier.height(26.dp))
        @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn(l(he, "יאללה, מתחילים", "Let's go"), {
                if (home != null && state.settings.homeCc.isEmpty()) state.settings.homeCc = home.a2
                chosen.forEach { t -> val d = ListDef("tag", t, ListDef("tag", t).name(state.catalog, he)); if (!state.library.isPinned(d)) state.library.togglePinList(d) }
                chosen.clear(); state.rowCache.clear(); onBack()
                (state.catalog.byA2[state.settings.homeCc] ?: home)?.let { h -> state.focus = h; state.settings.lastCc = h.a2; act.globeOp("show", h) }
                state.toast(l(he, "הכול מוכן. לחצו על מדינה בגלובוס או על \"הפתיעו אותי\"", "All set. Tap a country on the globe, or \"Surprise me\""))
            })
            Btn(l(he, "לדלג", "Skip"), { chosen.clear(); onBack() }, primary = false)
        }
    }
}

/** The command palette (W246): every named action, favourites, countries, genres and TV categories by typing. */
@Composable
fun PaletteScreen(state: AppState, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    var q by remember { mutableStateOf("") }
    val cmds = remember(he) {
        (moreSheet(state, act, he).items + globeSheet(state, act, he).items + surpriseSheet(state, act, he).items + listOf(
            SheetItem(l(he, "הפתיעו אותי", "Surprise me"), Icon.Dice, run = act.surprise),
            SheetItem(l(he, "בחירת מדינה", "Choose a country"), Icon.Map) { state.open(Page.Countries()) },
            SheetItem(l(he, "גלו", "Discover"), Icon.Compass) { state.open(Page.Discover) },
            SheetItem(l(he, "הספרייה שלי", "My library"), Icon.Star) { state.open(Page.Library()) },
            SheetItem(l(he, "הדרכון שלי", "My passport"), Icon.Globe) { state.open(Page.Passport) },
            SheetItem(l(he, "שעון עולמי", "World clock"), Icon.Clock) { state.open(Page.WorldClock) },
            SheetItem(l(he, "עריכת דף הבית", "Edit the home page"), Icon.Edit) { state.open(Page.HomeEditor) },
            SheetItem(l(he, "העברה למכשיר אחר", "Move to another device"), Icon.Qr) { state.open(Page.Transfer) },
            SheetItem(l(he, "הוספת תחנה משלי", "Add my own station"), Icon.Plus) { state.open(Page.AddStation()) },
            SheetItem(l(he, "עצירת הניגון", "Stop playback"), Icon.Stop) { act.globeOp("stop", null) },
            SheetItem(l(he, "בהיר / כהה", "Light / dark"), Icon.Moon) { state.settings.theme = if (state.settings.theme == "light") "night" else "light" },
            SheetItem(l(he, "חיסכון בנתונים", "Data saver"), Icon.Chart, on = state.settings.saver) { state.settings.saver = !state.settings.saver },
        )).distinctBy { it.label }
    }
    val nq = com.office212.liveglobe.data.Text.norm(q)
    val hits = if (nq.isEmpty()) cmds.take(30) else cmds.filter { com.office212.liveglobe.data.Text.norm(it.label).contains(nq) } +
        state.library.favorites.filter { com.office212.liveglobe.data.Text.norm(state.library.nameOf(it)).contains(nq) || com.office212.liveglobe.data.Text.norm(it.name).contains(nq) }
            .map { s -> SheetItem(state.library.nameOf(s), Icon.StarOn) { act.play(s, state.library.favorites) } } +
        com.office212.liveglobe.data.Search.countries(state.catalog, q).map { c -> SheetItem(state.countryName(c), Icon.Globe) { state.home(); act.openCountry(c) } } +
        Browse.browseTags.filter { com.office212.liveglobe.data.Text.norm(Browse.tagName(it, he)).contains(nq) }.map { t -> SheetItem(Browse.tagName(t, he), Icon.Radio) { state.open(Page.List(ListDef("tag", t))) } } +
        Browse.tvCats.filter { com.office212.liveglobe.data.Text.norm(Browse.tvCatName(it.key, he)).contains(nq) }.map { (k, _) -> SheetItem(Browse.tvCatName(k, he), Icon.Tv) { state.open(Page.List(ListDef("cat", k))) } } +
        listOf(SheetItem(l(he, "חיפוש \"$q\"", "Search \"$q\""), Icon.Search) { state.open(Page.Search(q)) })
    Column(Modifier.fillMaxSize()) {
        OverlayHead(l(he, "לוח פקודות", "Command palette"), onBack)
        // Enter (or the keyboard's search key) runs the first command, as the site's palette (W457)
        PaletteField(q, { q = it }, l(he, "פעולה, מדינה, ז'אנר או מועדף", "An action, country, genre or favourite")) { hits.firstOrNull()?.let { state.back(); it.run() } }
        LazyColumn(contentPadding = PaddingValues(bottom = 16.dp + LocalFloatPad.current)) {
            items(hits) { it2 -> Row(Modifier.fillMaxWidth().press({ state.back(); it2.run() }, scaleTo = .99f).padding(horizontal = LG.Gutter, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (it2.icon != null) Ico(it2.icon, LG.Muted, 22.dp); Spacer(Modifier.width(14.dp)); Text(it2.label, style = T.Body)
            } }
        }
    }
}

/** The palette's search field: like Field, and Enter runs the first hit. */
@Composable
private fun PaletteField(value: String, onChange: (String) -> Unit, hint: String, onEnter: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val fr = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(250); runCatching { fr.requestFocus() } }
    Row(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 6.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(LG.Radius))
        .background(LG.Surface).border(1.dp, if (focused) LG.Accent else LG.Line, RoundedCornerShape(LG.Radius)).padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) FitText(hint, T.Body.copy(color = LG.Muted), min = .75f)
            androidx.compose.foundation.text.BasicTextField(value, onChange, singleLine = true, textStyle = T.Body, cursorBrush = androidx.compose.ui.graphics.SolidColor(LG.Accent),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Go),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { onEnter() }, onDone = { onEnter() }, onSearch = { onEnter() }),
                modifier = Modifier.fillMaxWidth().focusRequester(fr).onFocusChanged { focused = it.isFocused }.semantics { if (value.isEmpty()) contentDescription = hint }
                    .onPreviewKeyEvent { e -> if (e.type == androidx.compose.ui.input.key.KeyEventType.KeyDown && (e.key == androidx.compose.ui.input.key.Key.Enter || e.key == androidx.compose.ui.input.key.Key.NumPadEnter)) { onEnter(); true } else false })
        }
        if (value.isNotEmpty()) IconBtn(Icon.Close, tr("ניקוי", "Clear"), { onChange("") }, 40.dp, 20.dp)
    }
}
