package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.BuildConfig
import com.office212.liveglobe.data.Browse
import com.office212.liveglobe.data.Catalog
import com.office212.liveglobe.playback.Radio

private fun l(he: Boolean, h: String, e: String) = if (he) h else e

/** One settings row as on the site: title, help line, and a switch, a choice or a button. [desc] is what a screen reader says when the title alone does not tell enough. */
@Composable
fun SRow(title: String, help: String = "", control: @Composable (() -> Unit)? = null, desc: String = title, onClick: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().background(LG.Surface).then(if (onClick != null) Modifier.press(onClick, desc, RoundedCornerShape(0.dp), .99f) else Modifier)
        .padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            // a name in Latin letters that needs two lines stays at the page's own edge
            Text(title, style = T.Name, textAlign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left)
            if (help.isNotEmpty()) Text(help, style = T.Sub)
        }
        if (control != null) { Spacer(Modifier.width(12.dp)); control() }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(LG.Line))
}

@Composable private fun Toggle(title: String, help: String, v: Boolean, set: (Boolean) -> Unit) = SRow(title, help, { LgSwitch(v, set, title) }) { set(!v) }

@Composable
private fun <T> Choice(state: AppState, title: String, help: String, options: List<Pair<T, String>>, v: T, set: (T) -> Unit) {
    val cur = options.firstOrNull { it.first == v }?.second ?: ""
    SRow(title, help, { Text(cur, style = T.Chip.copy(color = LG.Accent)) }) {
        state.sheet = SheetSpec(title, options.map { (k, n) -> SheetItem(n, if (k == v) Icon.Check else null, on = k == v) { set(k) } })
    }
}

@Composable
private fun Action(title: String, help: String, button: String, run: () -> Unit) = SRow(title, help, {
    Text(button, style = T.Chip, modifier = Modifier.clip(RoundedCornerShape(LG.Radius)).background(LG.Raised).padding(horizontal = 12.dp, vertical = 8.dp))
}, onClick = run)

@Composable
fun Group(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(title, style = T.RowHead, modifier = Modifier.padding(start = LG.Gutter, end = LG.Gutter, top = 22.dp, bottom = 8.dp))
    Column(Modifier.padding(horizontal = LG.Gutter).fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, LG.Line, RoundedCornerShape(10.dp)), content = content)
}

/** The site's settings page, group by group (W350–W406), each option doing what it does there. */
@Composable
fun SettingsScreen(state: AppState, radio: Radio, act: Actions, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val st = state.settings
    val lib = state.library
    val scope = rememberCoroutineScope()
    val list = rememberLazyListState()
    LaunchedEffect(state.settingsGroup) { if (state.settingsGroup == "globe") { list.scrollToItem(1); state.settingsGroup = "" } }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(l(he, "הגדרות", "Settings"), onBack)
        LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 30.dp + LocalFloatPad.current)) {
            item { Group(l(he, "מראה", "Look")) {
                SRow(l(he, "שפה", "Language"), l(he, "עברית מימין לשמאל, או אנגלית", "Hebrew right to left, or English"), { Seg(listOf("עברית", "English"), if (state.hebrew) 0 else 1) { act.language(it == 0) } })
                Choice(state, l(he, "ערכת נושא", "Theme"), l(he, "בהיר, כהה או לפי הגדרת המכשיר", "Light, dark or as the phone is set"),
                    listOf("night" to l(he, "לילה כחול", "Blue night"), "black" to l(he, "שחור מלא", "True black"), "purple" to l(he, "חצות סגול", "Purple midnight"),
                        "forest" to l(he, "יער", "Forest"), "sunset" to l(he, "שקיעה", "Sunset"), "light" to l(he, "בהיר", "Light"), "auto" to l(he, "לפי המכשיר", "As the phone")), st.theme) { st.theme = it }
                AccentRow(st, he)
                Toggle(l(he, "צבע דגש לפי התחנה", "Accent by station"), l(he, "הצבע מתחלף עם כל תחנה או ערוץ שמתנגן", "The colour changes with each station or channel"), st.stationAccent) { st.stationAccent = it }
                Choice(state, l(he, "גודל הכרטיסים", "Card size"), "", listOf("compact" to l(he, "קטן", "Small"), "normal" to l(he, "רגיל", "Normal"), "large" to l(he, "גדול", "Large")), st.cards) { st.cards = it }
                Choice(state, l(he, "צורת כרטיסי הרדיו", "Radio card shape"), "", listOf("square" to l(he, "ריבוע", "Square"), "circle" to l(he, "עיגול", "Circle")), st.radioShape) { st.radioShape = it }
                Choice(state, l(he, "פינות", "Corners"), "", listOf("round" to l(he, "מעוגלות", "Rounded"), "sharp" to l(he, "חדות", "Sharp")), st.radius) { st.radius = it }
                Choice(state, l(he, "גודל הטקסט", "Text size"), "", listOf("small" to l(he, "קטן", "Small"), "normal" to l(he, "רגיל", "Normal"), "big" to l(he, "גדול", "Big"), "huge" to l(he, "ענק", "Huge")), st.font) { st.font = it }
                Toggle(l(he, "ניגודיות גבוהה", "High contrast"), l(he, "טקסט בהיר יותר וקווי מתאר ברורים", "Brighter text and clearer outlines"), st.contrast) { st.contrast = it }
                Choice(state, l(he, "אנימציות", "Animations"), "", listOf("auto" to l(he, "לפי המכשיר", "As the phone"), "on" to l(he, "תמיד", "Always"), "off" to l(he, "בלי", "None")), st.motion) { st.motion = it }
            } }
            item { Group(l(he, "הגלובוס", "The globe")) {
                Choice(state, l(he, "צביעת מדינות", "Country colouring"), "", listOf("plain" to l(he, "רגילה", "Plain"), "heat" to l(he, "לפי מספר התחנות", "By number of stations"), "visited" to l(he, "מדינות שהאזנתי להן", "Countries I listened to")), st.colouring) { st.colouring = it; state.rebuildScene() }
                Toggle(l(he, "סיבוב איטי", "Slow spin"), l(he, "הגלובוס מסתובב עד הנגיעה הראשונה", "The globe turns until the first touch"), st.spin) { st.spin = it }
                Choice(state, l(he, "מהירות הסיבוב", "Spin speed"), "", listOf("slow" to l(he, "איטי", "Slow"), "normal" to l(he, "רגיל", "Normal"), "fast" to l(he, "מהיר", "Fast")), st.spinSpeed) { st.spinSpeed = it }
                Toggle(l(he, "יום ולילה בזמן אמת", "Real-time day and night"), l(he, "הצד החשוך של כדור הארץ מוצל לפי השעה", "The dark side is shaded by the time of day"), st.dayNight) { st.dayNight = it }
                Toggle(l(he, "קווי אורך ורוחב", "Latitude and longitude lines"), "", st.graticule) { st.graticule = it }
                Choice(state, l(he, "עיצוב", "Look"), "", listOf("night" to l(he, "לילה", "Night"), "ocean" to l(he, "אוקיינוס", "Ocean"), "mono" to l(he, "מונוכרום", "Mono"), "neon" to l(he, "ניאון", "Neon"), "paper" to l(he, "נייר", "Paper")), st.skin) { st.skin = it }
                Toggle(l(he, "סימון מיקום השמש", "Mark where the sun is"), "", st.sunMark) { st.sunMark = it }
                Toggle(l(he, "שמי כוכבים", "Starry sky"), "", st.stars) { st.stars = it }
                Toggle(l(he, "שמות מדינות בהתקרבות", "Country names"), "", st.labels) { st.labels = it }
                Toggle(l(he, "אורות של תחנות", "Station lights"), l(he, "כל נקודת אור היא תחנה שאפשר ללחוץ עליה", "Every light is a station you can tap"), st.lights) { st.lights = it }
                Action(l(he, "מדינת הבית", "Home country"), state.catalog.byA2[st.homeCc]?.let { state.countryName(it) } ?: l(he, "לא נבחרה. ממנה נמתחת קשת אל התחנה שמתנגנת", "Not chosen. An arc stretches from it to what plays"),
                    if (st.homeCc.isEmpty()) l(he, "בחירה", "Choose") else l(he, "שינוי", "Change")) { state.open(Page.Countries(forHome = true)) }
                Toggle(l(he, "קשת מהבית אל התחנה", "Arc from home to the station"), l(he, "קו מעוף ממדינת הבית אל מה שמתנגן", "A flight line from home to what plays"), st.arc) { st.arc = it; state.rebuildScene() }
                Toggle(l(he, "תצוגת קצב פריימים", "Frame rate display"), l(he, "מציגה מעל הגלובוס כמה פריימים בשנייה הוא מצייר", "Shows how many frames a second the globe draws"), state.showHud) { state.showHud = it }
            } }
            item { Group(l(he, "ניגון", "Playback")) {
                Toggle(l(he, "להציג בפתיחה את התחנה האחרונה", "Show the last station at start"), l(he, "התחנה תחכה בסרגל התחתון ללחיצה על נגן", "It waits in the bottom bar for you to press play"), st.resumeLast) { st.resumeLast = it }
                Toggle(l(he, "לדלג על תחנת רדיו שלא עולה", "Skip a radio station that won't start"), l(he, "מעבר אוטומטי לתחנה הבאה ברשימה", "Moves on to the next one in the list"), st.skipDead) { st.skipDead = it }
                Toggle(l(he, "לדלג על ערוץ טלוויזיה שלא עולה", "Skip a TV channel that won't start"), "", st.tvSkipDead) { st.tvSkipDead = it }
                Toggle(l(he, "להסתיר ערוצים שמוגבלים לפי אזור", "Hide region-locked channels"), l(he, "ערוצים שמסומנים כחסומים מחוץ למדינה שלהם", "Channels marked as blocked outside their country"), st.hideGeo) { st.hideGeo = it }
                Toggle(l(he, "לוגואים לערוצי טלוויזיה", "TV channel logos"), l(he, "הורדה חד־פעמית של כ־3.7 מ\"ב, מתעדכנת פעם בשבוע", "A one-time download of about 3.7 MB, refreshed weekly"), st.tvLogos) { st.tvLogos = it; if (it) scope.launch { state.loadTvLogos() } }
                Action(l(he, "אקולייזר ואפקטים", "Equaliser and effects"), if (st.fx) l(he, "פעיל", "On") else l(he, "כבוי", "Off"), l(he, "פתיחה", "Open")) { state.open(Page.Equalizer) }
                Toggle(l(he, "צליל כיוונון במעבר תחנות", "Tuning sound between stations"), l(he, "רחש קצר של חוגת רדיו", "A short radio-dial hiss"), st.tune) { st.tune = it }
                Toggle(l(he, "כניסה הדרגתית", "Fade in"), l(he, "העוצמה עולה בעדינות כשתחנה מתחילה", "The volume rises gently when a station starts"), st.fadeIn) { st.fadeIn = it }
                Toggle(l(he, "דעיכה לפני כיבוי", "Fade before stopping"), l(he, "טיימר השינה מנמיך את הקול בשניות האחרונות", "The sleep timer lowers the sound in the last seconds"), st.fadeSleep) { st.fadeSleep = it }
                Toggle(l(he, "חיבור מחדש אוטומטי", "Reconnect automatically"), l(he, "כשהשידור נופל, מנסים שוב לפני שמוותרים", "When a stream drops, try again before giving up"), st.reconnect) { st.reconnect = it }
                Toggle(l(he, "מעבר למקור חלופי", "Switch to another source"), l(he, "כשתחנה לא עולה, מחפשים אותה בכתובת אחרת", "When a station won't start, try another address"), st.altSource) { st.altSource = it }
                Toggle(l(he, "לזכור עוצמה לכל תחנה", "Remember the volume per station"), "", st.volPer) { st.volPer = it }
                Toggle(l(he, "להתחיל לנגן מיד בפתיחה", "Start playing at once"), l(he, "התחנה האחרונה תתחיל לבד", "The last station starts by itself"), st.autoplay) { st.autoplay = it }
                Choice(state, l(he, "לשאול \"עדיין מאזינים?\"", "Ask \"Still listening?\""), l(he, "עוצר את הניגון אם לא נגעתם במכשיר", "Stops playback if you haven't touched the phone"),
                    listOf(0 to l(he, "אף פעם", "Never"), 2 to l(he, "אחרי שעתיים", "After two hours"), 4 to l(he, "אחרי 4 שעות", "After 4 hours")), st.stillListening) { st.stillListening = it }
                Action(l(he, "רעש רקע מרגיע", "Calming background noise"), noiseLabel(he), l(he, "בחירה", "Choose")) { state.sheet = noiseSheet(state, he) }
                Action(l(he, "טיימר שינה", "Sleep timer"), sleepLabel(state, he).ifEmpty { l(he, "כבוי", "Off") }, l(he, "בחירה", "Choose")) { state.sheet = sleepSheet(state, he) }
            } }
            item { Group(l(he, "טלוויזיה", "TV")) {
                Toggle(l(he, "להסתיר פקדים בזמן צפייה", "Hide controls while watching"), l(he, "הכפתורים נעלמים אחרי כמה שניות וחוזרים בנגיעה", "Buttons fade after a few seconds and return on touch"), st.tvAutoHide) { st.tvAutoHide = it }
                Toggle(l(he, "מקור חלופי לערוץ שלא עולה", "Another source for a channel that won't start"), "", st.tvAlt) { st.tvAlt = it }
                Toggle(l(he, "לא לכבות את המסך בזמן צפייה", "Keep the screen on while watching"), "", st.wake) { st.wake = it }
                Toggle(l(he, "לסובב לרוחב במסך מלא", "Turn sideways in full screen"), "", st.orient) { st.orient = it }
                Toggle(l(he, "תמונה בתוך תמונה ביציאה מהאפליקציה", "Picture in picture when leaving the app"), "", st.autoPip) { st.autoPip = it }
                Choice(state, l(he, "יחס תמונה", "Aspect"), "", listOf("contain" to l(he, "התאמה למסך", "Fit the screen"), "cover" to l(he, "מילוי המסך", "Fill the screen"), "fill" to l(he, "מתיחה", "Stretch")), st.tvFit) { st.tvFit = it }
                Choice(state, l(he, "גודל הנגן הממוזער", "Mini player size"), "", listOf("s" to l(he, "קטן", "Small"), "m" to l(he, "בינוני", "Medium"), "l" to l(he, "גדול", "Large")), st.miniSize) { st.miniSize = it }
            } }
            item { Group(l(he, "דף הבית", "Home page")) {
                Toggle(l(he, "חלונית \"על המדינה\"", "The country panel"), l(he, "שעון מקומי, מזג אוויר, שפות, מטבע, שכנות ותקציר מוויקיפדיה", "Local clock, weather, languages, currency, neighbours and a Wikipedia summary"), st.countryPanel) { st.countryPanel = it }
                Toggle(l(he, "מזג אוויר בבירה", "Weather in the capital"), l(he, "נתונים מ־Open-Meteo", "From Open-Meteo"), st.weather) { st.weather = it }
                Toggle(l(he, "תמונת רקע של המדינה", "Country photo"), l(he, "תמונה מוויקיפדיה מאחורי שם המדינה", "A Wikipedia photo behind the country name"), st.heroPhoto) { st.heroPhoto = it }
                Toggle(l(he, "הבחירות של היום", "Today's picks"), l(he, "הערוץ הבולט במדינה, תחנת היום ומדינת היום", "The country's top channel, station and country of the day"), st.picks) { st.picks = it }
                Action(l(he, "עריכת דף הבית", "Edit the home page"), l(he, "הסתרת קבוצות של שורות וסידור הרשימות המוצמדות", "Hide groups of rows and order the pinned lists"), l(he, "עריכה", "Edit")) { state.open(Page.HomeEditor) }
                SRow(l(he, "קצב המסע סביב העולם", "World tour pace"), l(he, "כמה שניות נשארים בכל מדינה: ", "Seconds in each country: ") + st.tourPace)
                Box(Modifier.background(LG.Surface).padding(horizontal = 14.dp)) { LgSlider(st.tourPace.toFloat(), { st.tourPace = (Math.round(it / 5f) * 5) }, 20f..180f) }
                Choice(state, l(he, "מדינת הפתיחה", "Start country"), "", listOf("last" to l(he, "האחרונה שבחרתי", "The last one I chose"), "fixed" to l(he, "תמיד אותה מדינה", "Always the same country")), st.startMode) { st.startMode = it; if (it == "fixed" && st.startCc.isEmpty()) st.startCc = (state.focus ?: state.home)?.a2 ?: "" }
                if (st.startMode == "fixed") Action(l(he, "המדינה הקבועה", "The fixed country"), state.countryName(state.catalog.byA2[st.startCc]), l(he, "להפוך את ", "Make ") + state.countryName(state.focus) + l(he, " לקבועה", " the fixed one")) {
                    st.startCc = state.focus?.a2 ?: st.startCc; state.toast(l(he, "נשמר", "Saved")) }
                Toggle(l(he, "טיפ יומי בתחתית דף הבית", "A daily tip"), "", st.tips) { st.tips = it }
            } }
            item { Group(l(he, "הספרייה שלי", "My library")) {
                Action(l(he, "ספרייה", "Library"), if (he) "${lib.favorites.size} מועדפים, ${lib.collections.size} אוספים" else "${lib.favorites.size} favourites, ${lib.collections.size} collections", l(he, "פתיחה", "Open")) { state.open(Page.Library()) }
                Action(l(he, "הוספת תחנה או ערוץ", "Add a station or channel"), l(he, "כתובת שידור משלכם, עם שם, לוגו ומדינה", "Your own stream address, with a name, logo and country"), l(he, "הוספה", "Add")) { state.open(Page.AddStation()) }
                val files = rememberLibFiles(state); val ctx = androidx.compose.ui.platform.LocalContext.current
                Action(l(he, "ניגון מכתובת", "Play from an address"), l(he, "כתובת שידור, בלי לשמור", "A stream address, without saving"), l(he, "ניגון", "Play")) { playUrlPrompt(state, act) }
                Action(l(he, "ייבוא", "Import"), l(he, "גיבוי של גלובוס חי או פלייליסט M3U", "A Live Globe backup or an M3U playlist"), l(he, "בחירת קובץ", "Choose a file")) { files.pickImport() }
                Action(l(he, "ייבוא פלייליסט מכתובת", "Import a playlist from an address"), l(he, "קישור לקובץ M3U ברשת, או קישור העברה ממכשיר אחר", "A link to an M3U file, or a transfer link from another device"), l(he, "ייבוא", "Import")) { importUrlPrompt(state) }
                Action(l(he, "ייצוא", "Export"), "M3U · PLS · CSV · OPML · JSON", l(he, "ייצוא", "Export")) { state.sheet = exportSheet(state, files, lib.favorites.toList(), "live-globe") }
                Action(l(he, "העברה למכשיר אחר", "Move to another device"), l(he, "קישור אחד או קוד QR, בלי חשבון ובלי שרת", "One link or QR code, no account, no server"), l(he, "יצירת קישור", "Make a link")) { state.open(Page.Transfer) }
                Action(l(he, "בדיקת המועדפים", "Check favourites"), l(he, "מה עדיין משדר, ומה עבר כתובת", "What still broadcasts, and what moved"), l(he, "בדיקה", "Check")) { runHealthCheck(state) }
                Action(l(he, "אחסון", "Storage"), l(he, "כמה מקום הספרייה והמטמון תופסים", "How much room the library and cache take"), l(he, "פרטים", "Details")) { state.sheet = storageSheet(state, ctx) }
                Action(l(he, "סטטיסטיקות, דרכון והישגים", "Statistics, passport and achievements"),
                    "${state.stats.totalLabel(he)} · ${state.stats.passport.size} ${l(he, "מדינות", "countries")} · ${state.stats.badges.size}/${state.stats.all.size} ${l(he, "הישגים", "achievements")}", l(he, "פתיחה", "Open")) { state.open(Page.Stats) }
            } }
            item { Group(l(he, "מצבים ופרופילים", "Modes and profiles")) {
                Action(l(he, "פרופילים", "Profiles"), state.profileName.ifEmpty { l(he, "ראשי", "Main") }, l(he, "מי מאזין?", "Who's listening?")) { state.open(Page.Profiles) }
                Action(l(he, "מצב ילדים", "Kids mode"), if (st.kids) l(he, "פעיל: רק ערוצים ותחנות לילדים", "On: only channels and stations for children") else l(he, "רק תוכן לילדים, והיציאה דורשת הורה", "Children's content only; leaving needs a parent"),
                    if (st.kids) l(he, "יציאה", "Leave") else l(he, "הפעלה", "Turn on")) { act.globeOp("kids", !st.kids) }
                Action(l(he, "קוד הורים", "Parent PIN"), if (st.pin.isNotEmpty()) l(he, "הוגדר קוד", "A PIN is set") else l(he, "בלי קוד, היציאה ממצב ילדים בשאלת חשבון", "No PIN; leaving kids mode asks a sum"),
                    if (st.pin.isNotEmpty()) l(he, "שינוי", "Change") else l(he, "קביעת קוד", "Set a PIN")) {
                    pinPrompt(state)
                }
                val hidden = st.hiddenTvCats.split(',').filter { it.isNotEmpty() }
                Action(l(he, "הסתרת קטגוריות טלוויזיה", "Hide TV categories"), if (hidden.isNotEmpty()) (if (he) "${hidden.size} מוסתרות" else "${hidden.size} hidden") else l(he, "למשל קניות או דת", "e.g. shopping or religion"), l(he, "בחירה", "Choose")) { state.sheet = catsSheet(state, he) }
                Toggle(l(he, "חיסכון בנתונים", "Data saver"), l(he, "רדיו עד 128kbps, וידאו עד 480p, בלי לוגואים, תמונות ומזג אוויר", "Radio up to 128 kbps, video up to 480p, no logos, photos or weather"), st.saver) { st.saver = it; state.saverChanged() }
                Toggle(l(he, "מצב מסך טלוויזיה", "TV-screen mode"), l(he, "טקסט גדול וניווט בחיצים של שלט או מקלדת", "Big text and arrow navigation with a remote or keyboard"), st.tvScreen) { st.tvScreen = it }
                Action(l(he, "מצב נהיגה", "Car mode"), l(he, "כפתורים ענקיים ומועדפים בלחיצה אחת", "Huge buttons and favourites one tap away"), l(he, "פתיחה", "Open")) { state.open(Page.Car) }
                Action(l(he, "מצב שעון לילה", "Night clock"), l(he, "שעון גדול ועמום, המסך נשאר דולק", "A big dim clock; the screen stays on"), l(he, "פתיחה", "Open")) { state.open(Page.NightClock) }
                Action(l(he, "שעון מעורר ותזכורות", "Alarms and reminders"), com.office212.liveglobe.data.Alarms.load(state.ctx).count { it.on }.let { n -> if (n > 0) l(he, "$n פעילים", "$n on") else l(he, "ניגון תחנה בשעה קבועה", "Play a station at a set time") }, l(he, "פתיחה", "Open")) { state.open(Page.Alarms) }
                Action(l(he, "חלון צף לנגן", "Floating player window"), l(he, "נגן קטן שנשאר מעל אפליקציות אחרות (תמונה בתוך תמונה)", "A small player above other apps (picture in picture)"), l(he, "פתיחה", "Open")) { act.globeOp("pip", null) }
            } }
            item { Group(l(he, "האפליקציה", "The app")) {
                Toggle(l(he, "רטט קל בלחיצות", "A light vibration on taps"), l(he, "במכשירים שתומכים", "On phones that support it"), st.haptics) { st.haptics = it; LG.haptics = it }
                Toggle(l(he, "ניעור להפתעה", "Shake for a surprise"), l(he, "נערו את הטלפון ותתנגן תחנה אקראית", "Shake the phone and a random station plays"), st.shake) { st.shake = it }
                // Android 12+ hands the website's links to the browser until the person says otherwise, on this system page
                if (android.os.Build.VERSION.SDK_INT >= 31) Action(l(he, "לפתוח קישורים של גלובוס חי באפליקציה", "Open Live Globe links in the app"),
                    l(he, "קישורי שיתוף והעברה נפתחים כאן ולא בדפדפן. מפעילים \"פתיחת קישורים נתמכים\" ומסמנים את הכתובת", "Shared and transfer links open here, not in the browser. Turn on \"Open supported links\" and tick the address"), l(he, "פתיחה", "Open")) {
                    runCatching { state.ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, android.net.Uri.parse("package:" + state.ctx.packageName)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { state.toast(l(he, "ההגדרה הזו לא זמינה במכשיר", "This phone does not have that setting")) } }
                Action(l(he, "מה חדש וכל היכולות", "What's new and everything it does"), l(he, "הרשימה המלאה", "The full list"), l(he, "פתיחה", "Open")) { state.open(Page.WhatsNew) }
                Action(l(he, "קיצורי מקלדת", "Keyboard shortcuts"), l(he, "למקלדת או שלט מחוברים", "For a connected keyboard or remote"), l(he, "פתיחה", "Open")) { state.open(Page.Shortcuts) }
                Action(l(he, "אודות ואבחון", "About and diagnostics"), l(he, "גרסה, מקורות ובדיקת חיבור", "Version, sources and a connection check"), l(he, "פתיחה", "Open")) { state.open(Page.About) }
                Action(l(he, "רישיונות קוד פתוח", "Open-source licences"), l(he, "הקוד, התמונות, הנתונים והגופנים שאחרים יצרו", "The code, pictures, data and fonts that other people made"), l(he, "פתיחה", "Open")) { state.open(Page.Licenses) }
                val cat = state.catalog
                val src = when (cat.source) { Catalog.Source.BUNDLED -> l(he, "מובנית באפליקציה", "built into the app"); Catalog.Source.CACHED -> l(he, "עותק שמור", "saved copy"); Catalog.Source.NETWORK -> l(he, "הורדה עכשיו", "downloaded now") }
                SRow(l(he, "רשימת התחנות", "Station list"), l(he, "גרסה ${cat.version}, עודכנה ${cat.updated} ($src). אותה רשימה שהאתר קורא.", "Version ${cat.version}, updated ${cat.updated} ($src). The same list the website reads."))
                SRow(l(he, "גרסת האפליקציה", "App version"), BuildConfig.VERSION_NAME)
            } }
            item { Group(l(he, "ניקוי", "Clean up")) {
                Action(l(he, "היסטוריה", "History"), if (he) "${lib.recent.size} פריטים" else "${lib.recent.size} items", l(he, "מחיקת ההיסטוריה", "Clear history")) {
                    state.confirm(l(he, "למחוק את כל ההיסטוריה?", "Clear all history?"), l(he, "מחיקה", "Clear")) { lib.clearRecent(); state.toast(l(he, "ההיסטוריה נמחקה", "History cleared")) } }
                Action(l(he, "פריטים מוסתרים", "Hidden items"), if (he) "${lib.hidden.size} פריטים" else "${lib.hidden.size} items", l(he, "להחזיר את כולם", "Bring them all back")) {
                    lib.clearHidden(); state.toast(l(he, "כל הפריטים חזרו לרשימות", "Everything is back in the lists")) }
                Action(l(he, "איפוס הגדרות", "Reset settings"), l(he, "מחזיר את המראה והניגון לברירת המחדל. המועדפים נשארים", "Look and playback back to defaults. Favourites stay"), l(he, "איפוס", "Reset")) {
                    state.confirm(l(he, "לאפס את כל ההגדרות?", "Reset all settings?"), l(he, "איפוס", "Reset")) { st.reset(); radio.changeVolume(1f); state.saverChanged(); state.rebuildScene(); state.toast(l(he, "ההגדרות אופסו", "Settings reset")) } }
            } }
        }
    }
}

/** "קוד הורים" (W415): the old code (or a sum) first, then four new digits; an empty answer offers to remove the code, as on the site. */
fun pinPrompt(state: AppState) {
    val he = state.hebrew; val st = state.settings
    fun edit() = state.ask(l(he, "קוד חדש בן 4 ספרות (ריק מבטל)", "A new 4-digit PIN (empty removes it)"), "", number = true, secret = true, allowEmpty = st.pin.isNotEmpty()) { v ->
        when {
            v.isEmpty() -> state.confirm(l(he, "לבטל את קוד ההורים?", "Remove the parent PIN?"), l(he, "ביטול הקוד", "Remove it")) { st.pin = ""; state.toast(l(he, "הקוד בוטל", "PIN removed")) }
            Regex("^\\d{4}$").matches(v) -> { st.pin = v; state.toast(l(he, "הקוד נשמר", "PIN saved")) }
            else -> state.toast(l(he, "הקוד צריך להיות 4 ספרות", "The PIN must be 4 digits"))
        }
    }
    if (st.pin.isNotEmpty()) parentGate(state) { edit() } else edit()
}

/** Hide TV categories (W416): any of the 30, hidden from rows, lists and search. */
fun catsSheet(state: AppState, he: Boolean): SheetSpec {
    val st = state.settings
    val hidden = st.hiddenTvCats.split(',').filter { it.isNotEmpty() }.toMutableSet()
    return SheetSpec(l(he, "הסתרת קטגוריות טלוויזיה", "Hide TV categories"), Browse.tvCats.map { (k, n) ->
        val h = k in hidden
        SheetItem((if (he) n.first else n.second), if (h) Icon.Hide else Icon.Tv, if (h) l(he, "מוסתרת", "Hidden") else "", on = h) {
            if (h) hidden.remove(k) else hidden.add(k); st.hiddenTvCats = hidden.joinToString(","); state.sheet = catsSheet(state, he)
        }
    })
}

/** "צבע דגש": the site's 8 swatches and its free colour picker (W351), here as hue and lightness sliders. */
@Composable
private fun AccentRow(st: com.office212.liveglobe.data.Settings, he: Boolean) {
    var picking by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().background(LG.Surface).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(l(he, "צבע דגש", "Accent colour"), style = T.Name)
        Spacer(Modifier.height(10.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Palettes.accents.forEach { (k, v) -> Box(Modifier.size(30.dp).clip(CircleShape).background(Color(v[0])).border(if (st.accent == k) 2.dp else 0.dp, LG.Text, CircleShape)
                .press({ st.accent = k; picking = false }, accentName(k, he), CircleShape)) }
            val custom = parseHex(st.accentCustom) ?: Color(0xFFFFB547)
            Box(Modifier.size(30.dp).clip(CircleShape)
                .background(if (st.accent == "custom") androidx.compose.ui.graphics.Brush.linearGradient(listOf(custom, custom))
                    else androidx.compose.ui.graphics.Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)))
                .border(if (st.accent == "custom") 2.dp else 0.dp, LG.Text, CircleShape)
                .press({ picking = !picking; st.accent = "custom" }, l(he, "צבע דגש בבחירה חופשית", "A colour of your own"), CircleShape), contentAlignment = Alignment.Center) {
                if (st.accent != "custom") Ico(Icon.Plus, Color.White, 16.dp)
            }
        }
        if (picking && st.accent == "custom") {
            val hsl = remember { FloatArray(3).also { androidx.core.graphics.ColorUtils.colorToHSL((0xFF000000 or (st.accentCustom.removePrefix("#").toLongOrNull(16) ?: 0xFFB547L)).toInt(), it) } }
            var hue by remember { mutableFloatStateOf(hsl[0]) }
            var light by remember { mutableFloatStateOf(hsl[2].coerceIn(.3f, .8f)) }
            fun save() { st.accentCustom = "#%06x".format(androidx.core.graphics.ColorUtils.HSLToColor(floatArrayOf(hue, .9f, light)) and 0xFFFFFF) }
            Spacer(Modifier.height(12.dp))
            Text(l(he, "גוון", "Hue"), style = T.Sub)
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Brush.horizontalGradient((0..6).map { Color.hsl(it * 60f % 360f, .9f, light) })))
            LgSlider(hue, { hue = it; save() }, 0f..359f)
            Text(l(he, "בהירות", "Lightness"), style = T.Sub)
            LgSlider(light, { light = it; save() }, 0.3f..0.8f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp, 24.dp).clip(RoundedCornerShape(LG.Radius)).background(LG.Accent), contentAlignment = Alignment.Center) { Text("Aa", style = T.Sub.copy(color = LG.AccentInk)) }
                Spacer(Modifier.width(10.dp)); Text(st.accentCustom.uppercase(), style = T.Sub)
            }
        }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(LG.Line))
}

private fun accentName(k: String, he: Boolean) = when (k) {
    "amber" -> l(he, "ענבר", "Amber"); "red" -> l(he, "אדום", "Red"); "teal" -> l(he, "טורקיז", "Teal"); "violet" -> l(he, "סגול", "Violet")
    "green" -> l(he, "ירוק", "Green"); "pink" -> l(he, "ורוד", "Pink"); "orange" -> l(he, "כתום", "Orange"); else -> l(he, "כחול", "Blue")
}
