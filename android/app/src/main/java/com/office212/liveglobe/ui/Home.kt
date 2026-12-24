package com.office212.liveglobe.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.Country
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.globe.GlobeView
import com.office212.liveglobe.playback.Radio
import androidx.compose.foundation.text.appendInlineContent
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

enum class Layer { NONE, COUNTRIES, SEARCH, LIBRARY, SETTINGS, DISCOVER }

/** Everything the screens can ask the activity to do. */
data class Actions(
    val openCountry: (Country) -> Unit,
    val closeCountry: () -> Unit,
    val play: (Station) -> Unit,
    val zoom: (Double) -> Unit,
    val locate: () -> Unit,
    val surprise: () -> Unit,
    val language: (Boolean) -> Unit,
    val share: (Station) -> Unit = {},
    val shareCountry: (Country) -> Unit = {},
    val tour: () -> Unit = {},
    val roulette: () -> Unit = {},
    val surpriseMenu: () -> Unit = {},
    val showOnGlobe: (Station) -> Unit = {},
    /** globe and app commands: roulette, reset, save, time, explore, pip, kids, stop */
    val globeOp: (String, Any?) -> Unit = { _, _ -> },
    val surpriseWith: (String, String?) -> Unit = { _, _ -> },
    val tv: TvUi? = null,
)

@Composable
fun MainScreen(state: AppState, radio: Radio, globe: GlobeView?, hud: String, actIn: Actions, startLayer: Layer = Layer.NONE, startPlayer: Boolean = false) {
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // locate (app.js locate): the phone's coarse location picks the country you are in
    val locPerm = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) locateNow(state, actIn, scope) else state.toast(if (state.hebrew) "אין הרשאה למיקום. אפשר לבחור מדינה ידנית" else "No permission for location. You can pick a country by hand")
    }
    // the site's surprise, tour and locate, done here so they switch country and toast as the site does
    val act = remember(actIn, globe) {
        val toCountry: (Country) -> Unit = { c -> if (state.selected != null) actIn.openCountry(c) else { state.focus = c; globe?.flyTo(c.lat, c.lng, com.office212.liveglobe.globe.Camera.DEFAULT_DIST * 0.8) } }
        actIn.copy(
            surprise = { surpriseNow(state, actIn, scope, null, null, toCountry) },
            surpriseWith = { k, v -> surpriseNow(state, actIn, scope, k, v, toCountry) },
            tour = { if (state.touring) state.stopTour() else state.startTour(actIn.openCountry) { s, l -> actIn.play(s, l, state) } },
            locate = {
                if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) locateNow(state, actIn, scope)
                else runCatching { locPerm.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }.onFailure { actIn.locate() }
            },
        )
    }
    // the globe's look settings that live in this screen: skin and sun marker
    val gs = state.settings
    LaunchedEffect(gs.skin, gs.sunMark, globe) {
        globe?.renderer?.let { r -> r.skin = com.office212.liveglobe.globe.GlobeRenderer.SKIN_IDS.indexOf(gs.skin).coerceAtLeast(0); r.sunMark = gs.sunMark }
        globe?.requestRender()
    }
    LaunchedEffect(gs.lights, gs.colouring) { if (gs.lights) state.loadLights(); state.rebuildScene() }
    CompositionLocalProvider(LocalAppState provides state, LocalActs provides act) { MainScreenBody(state, radio, globe, hud, act, startLayer, startPlayer) }
}

@Composable
private fun MainScreenBody(state: AppState, radio: Radio, globe: GlobeView?, hud: String, act: Actions, startLayer: Layer, startPlayer: Boolean) {
    LaunchedEffect(Unit) {
        when (startLayer) { Layer.SEARCH -> state.open(Page.Search()); Layer.LIBRARY -> state.open(Page.Library()); Layer.SETTINGS -> state.open(Page.Settings)
            Layer.COUNTRIES -> state.open(Page.Countries()); Layer.DISCOVER -> state.open(Page.Discover); Layer.NONE -> {} }
        if (startPlayer) state.playerOpen = true
    }
    queueHolder = { q -> if (q != null) state.queue = q }
    val pages = state.pages
    val top = pages.lastOrNull()
    var playerOpen by state::playerOpen
    // the full player is radio's: nothing playing, or a channel started from a page over it, closes it
    LaunchedEffect(playerOpen, radio.station?.id) { if (playerOpen && (radio.station == null || radio.isTv)) playerOpen = false }
    val density = LocalDensity.current
    var topPx by remember { mutableFloatStateOf(0f) }
    var bottomPx by remember { mutableFloatStateOf(0f) }
    val fullMode = top is Page.Car || top is Page.NightClock || top is Page.Explore
    val explore = top is Page.Explore
    val screenH = LocalConfiguration.current.screenHeightDp
    // what lies under a page or a player is out of reach: TalkBack must not read it, and taps on empty places must not fall through to it
    val playerUp = playerOpen && radio.station != null || state.tvOpen && radio.isTv && !state.tvMini
    val covered = pages.isNotEmpty() || state.feedOpen || playerUp
    // once what covers the globe has finished sliding in, the globe rests; it moves again the moment it is uncovered
    val globeHidden = covered && !explore
    LaunchedEffect(globeHidden) { if (globeHidden) kotlinx.coroutines.delay(600); state.onGlobeHidden(globeHidden) }
    // a question or a menu on top is all a screen reader should reach (W508)
    val asking = state.sheet != null || state.prompt != null
    fun Modifier.hiddenWhen(on: Boolean) = if (on || asking) this.clearAndSetSemantics {} else this
    // the floating TV window stays off the big-button and full-screen modes, where it sat on the controls
    val floating = state.tvOpen && radio.isTv && state.tvMini && !state.pip && !fullMode && !playerOpen
    val floatPad = if (floating && state.settings.miniCorner.startsWith("b")) floatingTvWidth(state.settings.miniSize) * (9f / 16f) + 16.dp else 0.dp

    // Android back closes the top-most thing: a prompt or sheet, multi-view, the TV (full screen first), the player, a page,
    // the home rows, the country sheet. Compose gives the last-declared handler priority, so they are declared bottom-most first.
    BackHandler(!playerOpen && pages.isEmpty() && state.selected != null) { act.closeCountry() }
    BackHandler(!playerOpen && pages.isEmpty() && state.feedOpen) { state.feedOpen = false }
    BackHandler(!playerOpen && pages.isNotEmpty()) { state.back() }
    BackHandler(playerOpen) { playerOpen = false }
    // Back from the TV shrinks it to the floating window; Back no longer closes the floating window (as on the site)
    BackHandler(state.tvOpen && radio.isTv && !state.tvMini) { if (state.tvFull) act.tv?.setFull?.invoke(false) else state.tvMini = true }
    BackHandler(state.multiOpen) { state.multiOpen = false }
    BackHandler(state.qr != null) { state.qr = null }
    BackHandler(state.sheet != null) { state.sheet = null }
    BackHandler(state.prompt != null) { state.prompt = null }

    // the globe centres itself in the area the bars and the sheet leave free
    var fullPx by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(topPx, bottomPx, explore, fullPx) {
        if (globe != null && bottomPx > topPx) {
            // exploring, the whole screen is the globe and the crosshair is its middle
            val t = if (explore && fullPx > 0) 0f else topPx; val b = if (explore && fullPx > 0) fullPx else bottomPx
            globe.renderer.blockTop = t; globe.renderer.blockBottom = b
            globe.renderer.visibleCenterY = (t + b) / 2f
            globe.requestRender()
        }
    }

    Box(Modifier.fillMaxSize().background(LG.Night).onGloballyPositioned { fullPx = it.size.height.toFloat() }) {
        if (globe != null) AndroidView(factory = { globe }, modifier = Modifier.fillMaxSize()) else GlobeStill()
        // explore mode is the globe itself: nothing over it but the crosshair and its card
        val exploring = top is Page.Explore
        if (!exploring) {

        // top bar over a night-to-clear scrim, like the site's .top
        if (!explore) Column(Modifier.fillMaxWidth().hiddenWhen(covered).background(Brush.verticalGradient(listOf(LG.Night.copy(alpha = .94f), LG.Night.copy(alpha = .55f), LG.Night.copy(alpha = 0f))))
            .statusBarsPadding().onGloballyPositioned { topPx = it.boundsInRoot().bottom }) {
            TopBar(state, act, radio.status == Radio.Status.LIVE, onSearch = { state.open(Page.Search()) }, onSettings = { state.open(Page.Settings) })
            if (state.showHud && hud.isNotEmpty()) Text(hud, style = T.Sub.copy(color = Color(0xFF9EF0A8)), modifier = Modifier.padding(horizontal = 16.dp))
        }
        if (!explore) Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().hiddenWhen(covered)) {
            Box(Modifier.fillMaxWidth()) {
                // the hero sits on a scrim fading up from the bars, so its text never meets bright land or ice
                Column(Modifier.fillMaxWidth().onGloballyPositioned { if (state.selected == null) bottomPx = it.boundsInRoot().top }) {
                    androidx.compose.animation.AnimatedVisibility(state.selected == null, enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 6 },
                        exit = fadeOut(tween(160))) {
                        Hero(state, radio, act)
                    }
                }
                androidx.compose.animation.AnimatedVisibility(state.selected != null, enter = slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(240, easing = FastOutLinearInEasing)) { it } + fadeOut(tween(240))) {
                    state.selected?.let { c ->
                        androidx.compose.runtime.CompositionLocalProvider(LocalFadeInto provides LG.Surface) { CountrySheet(state, radio, c, act, Modifier.onGloballyPositioned { bottomPx = it.boundsInRoot().top }) }
                    }
                }
            }
            TourBar(state)
            OfflineBanner(state)
            MiniBar(state, radio, onOpen = { if (radio.isTv) { state.tvOpen = true; state.tvMini = false } else playerOpen = true })
            TabBar(state, act)
        }
        }

        // beside the hero, never under it; on its side the phone has no room for them next to an open country
        if (!explore && !(screenH < 480 && state.selected != null)) GlobeTools(Modifier.align(Alignment.TopEnd).hiddenWhen(covered).statusBarsPadding().padding(top = 72.dp, end = 12.dp)
            .onGloballyPositioned { val b = it.boundsInRoot(); globe?.renderer?.blockRects = listOf(floatArrayOf(b.left - 6, b.top - 6, b.right + 6, b.bottom + 6)) }, state, act)
        // the legend for the country colouring (globe.js legend())
        if (!explore) GlobeLegend(state, Modifier.hiddenWhen(covered).align(Alignment.TopStart).statusBarsPadding().padding(top = 72.dp, start = 12.dp, end = 64.dp))

        // the home rows rise over the globe (the site's rows under the hero)
        AnimatedVisibility(state.feedOpen && pages.isEmpty(), enter = slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(220)) { it / 3 } + fadeOut(tween(180))) {
            Column(Modifier.fillMaxSize().hiddenWhen(pages.isNotEmpty() || playerUp).pointerInput(Unit) {}.background(LG.Night)) {
                Box(Modifier.weight(1f)) { HomeFeed(state, radio, act) }
                TourBar(state)
                OfflineBanner(state)
                MiniBar(state, radio, onOpen = { if (radio.isTv) { state.tvOpen = true; state.tvMini = false } else playerOpen = true })
                TabBar(state, act)
            }
        }

        // pages rise 10dp and fade in over 220ms, as the site's .overlay.is-in
        AnimatedVisibility(pages.isNotEmpty(), enter = fadeIn(tween(220)) + slideInVertically(tween(220, easing = LinearOutSlowInEasing)) { with(density) { 10.dp.roundToPx() } },
            exit = fadeOut(tween(160))) {
            // while the last page fades out it is still drawn
            val last = remember { arrayOfNulls<Page>(1) }
            if (top != null) last[0] = top
            val shown = top ?: last[0]
            // explore mode is a page with a window: the globe behind it is seen and turned
            Box(Modifier.fillMaxSize().hiddenWhen(playerUp).then(if (shown is Page.Explore) Modifier else Modifier.pointerInput(Unit) {}.background(LG.Night))) {
                CompositionLocalProvider(LocalFloatPad provides floatPad) { Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        // coming back to a page finds it as it was left: the tab, the search and the scroll. A page that was closed starts afresh.
                        val keeper = key(state.visit) { androidx.compose.runtime.saveable.rememberSaveableStateHolder() }
                        val seen = key(state.visit) { remember { HashSet<String>() } }
                        LaunchedEffect(state.visit, pages.toList()) { val open = pages.map { it.toString() }.toSet(); seen.filter { it !in open }.forEach { keeper.removeState(it); seen.remove(it) }; seen += open }
                        // one page at a time, fading in as the site's .overlay.is-in
                        key(state.visit, shown) {
                            val a = remember { androidx.compose.animation.core.Animatable(if (LG.motion) 0f else 1f) }
                            LaunchedEffect(Unit) { a.animateTo(1f, tween(200)) }
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = a.value }) { if (shown != null) keeper.SaveableStateProvider(shown.toString()) { PageContent(state, radio, act, shown) } }
                        }
                    }
                    if (!fullMode) {
                        OfflineBanner(state)
                        MiniBar(state, radio, onOpen = { if (radio.isTv) { state.tvOpen = true; state.tvMini = false } else playerOpen = true })
                        TabBar(state, act)
                    }
                } }
            }
        }

        AnimatedVisibility(playerOpen && radio.station != null && !radio.isTv, enter = slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(240, easing = FastOutLinearInEasing)) { it }) {
            Box(Modifier.hiddenWhen(false).pointerInput(Unit) {}) { FullPlayer(state, radio, act, onClose = { playerOpen = false }, onCountry = { playerOpen = false; state.home(); act.openCountry(it) }) }
        }

        // the TV player sits over everything but sheets and toasts
        AnimatedVisibility(state.tvOpen && radio.isTv && (!state.tvMini || state.pip), enter = slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(240, easing = FastOutLinearInEasing)) { it } + fadeOut(tween(200))) {
            act.tv?.let { Box(Modifier.hiddenWhen(false).pointerInput(Unit) {}) { TvScreen(state, radio, act, it) } }
        }
        if (floating) act.tv?.let { FloatingTv(state, radio, act, it) }
        if (state.multiOpen) MultiView(state, radio, act)
        state.qr?.let { QrOverlay(state, it, act) }
        // the network bar: a thin accent line at the very top while any request is in flight (app.js #net)
        if (!state.pip) NetBar(state.netBusy > 0 && (pages.isNotEmpty() || state.selected != null || state.feedOpen), Modifier.align(Alignment.TopCenter))
        if (!state.pip) {
            ToastHost(state.toastText, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 130.dp), state.toastAction) { state.toastText = null; state.toastAction = null }
            state.sheet?.let { ActionSheet(it, onDismiss = { if (state.sheet === it) state.sheet = null }) }
            state.prompt?.let { PromptSheet(it, onDone = { if (state.prompt === it) state.prompt = null }) }
        }
    }
}

/** Which screen draws a page. */
@Composable
fun PageContent(state: AppState, radio: Radio, act: Actions, p: Page) {
    val back = { state.back() }
    when (p) {
        is Page.Discover -> DiscoverScreen(state, act, back)
        is Page.Search -> SearchScreen(state, radio, act, back, p.q)
        is Page.Library -> LibraryScreen(state, radio, act, p.tab, back)
        is Page.Settings -> SettingsScreen(state, radio, act, back)
        is Page.Countries -> CountriesScreen(state, p.continent, p.forHome, back) { c ->
            if (p.forHome) { state.settings.homeCc = c.a2; state.back(); state.rebuildScene(); state.toast((if (state.hebrew) "מדינת הבית: " else "Home country: ") + state.countryName(c)) } else { state.home(); act.openCountry(c) } }
        is Page.List -> ListScreen(state, radio, act, p.def, back)
        is Page.Details -> DetailsScreen(state, radio, act, p.s, back)
        is Page.Collection -> CollectionScreen(state, radio, act, p.id, back)
        is Page.Stats -> StatsScreen(state, act, back)
        is Page.Passport -> PassportScreen(state, act, back)
        is Page.Equalizer -> EqualizerScreen(state, radio, back)
        is Page.Alarms -> AlarmsScreen(state, radio, act, back)
        is Page.Profiles -> ProfilesScreen(state, act, back)
        is Page.Game -> GameScreen(state, radio, act, back)
        is Page.WorldClock -> WorldClockScreen(state, act, back)
        is Page.Transfer -> TransferScreen(state, act, back)
        is Page.AddStation -> AddStationScreen(state, radio, act, p.edit, back)
        is Page.About -> AboutScreen(state, back)
        is Page.Licenses -> LicensesScreen(state, back)
        is Page.License -> LicenseScreen(p.name, back)
        is Page.WhatsNew -> WhatsNewScreen(state, back)
        is Page.Shortcuts -> ShortcutsScreen(state, back)
        is Page.HomeEditor -> HomeEditorScreen(state, back)
        is Page.NearMe -> NearMeScreen(state, radio, act, back)
        is Page.Car -> CarScreen(state, radio, act, back)
        is Page.NightClock -> NightClockScreen(state, radio, back)
        is Page.Explore -> ExploreScreen(state, radio, act, back)
        is Page.Onboarding -> OnboardingScreen(state, act, back)
        is Page.Palette -> PaletteScreen(state, act, back)
    }
}

/** For screenshots rendered without a GPU: a still of the earth where the live globe would be. */
@Composable
private fun GlobeStill() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val bmp = remember { ctx.assets.open("preview_globe.png").use { android.graphics.BitmapFactory.decodeStream(it) }.asImageBitmap() }
    androidx.compose.foundation.Image(bmp, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
}

@Composable
private fun TopBar(state: AppState, act: Actions, live: Boolean, onSearch: () -> Unit, onSettings: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        // the brand: tapping it comes back home, as on the site
        Row(Modifier.weight(1f).press({ state.home(); state.feedOpen = false }, tr("גלובוס חי", "Live Globe")), verticalAlignment = Alignment.CenterVertically) {
            OnAirDot(pulsing = live)
            Spacer(Modifier.width(8.dp))
            Text(tr("גלובוס חי", "Live Globe"), style = T.Brand, maxLines = 1, softWrap = false)
            // the way out of kids mode names it already; the badge joins it where there is room
            if (state.settings.kids && LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale >= 400) { Spacer(Modifier.width(8.dp)); Text(tr("מצב ילדים", "Kids mode"), style = T.Sub.copy(color = LG.AccentInk), modifier = Modifier.clip(CircleShape).background(LG.Accent).padding(horizontal = 8.dp, vertical = 2.dp)) }
        }
        if (state.settings.kids) KidsExitButton(state, act) else {
            IconBtn(Icon.Search, tr("חיפוש", "Search"), onSearch)
            IconBtn(Icon.Gear, tr("הגדרות", "Settings"), onSettings)
        }
    }
}

/** `.globe-tools`: 38dp round raised buttons at the inline end. */
@Composable
private fun GlobeTools(modifier: Modifier, state: AppState, act: Actions) {
    val he = LocalHebrew.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val bg = LG.Raised.copy(alpha = .82f)
        IconBtn(Icon.Plus, tr("התקרבות", "Zoom in"), { act.zoom(1.8) }, 40.dp, 20.dp, bg)
        IconBtn(Icon.Minus, tr("התרחקות", "Zoom out"), { act.zoom(1 / 1.8) }, 40.dp, 20.dp, bg)
        if (state.selected != null) return@Column   // the country sheet starts right under the zoom buttons
        IconBtn(Icon.Locate, tr("המדינה שלי", "My country"), act.locate, 40.dp, 20.dp, bg)
        if (!state.settings.kids) IconBtn(Icon.More, tr("עוד אפשרויות לגלובוס", "More globe options"), { state.sheet = globeSheet(state, act, he).let { g -> SheetSpec(g.title, g.items + globeLookItems(state, he), g.extra) } }, 40.dp, 20.dp, bg)
    }
}

/** The globe's look (app.js settings: עיצוב, סימון מיקום השמש), reachable from the globe's ⋯ sheet. */
fun globeLookItems(state: AppState, he: Boolean): List<SheetItem> {
    fun l(h: String, e: String) = if (he) h else e
    val st = state.settings
    val names = listOf("night" to l("לילה", "Night"), "ocean" to l("אוקיינוס", "Ocean"), "mono" to l("מונוכרום", "Mono"), "neon" to l("ניאון", "Neon"), "paper" to l("נייר", "Paper"))
    return listOf(
        SheetItem(l("עיצוב הגלובוס", "Globe look"), Icon.Globe, names.firstOrNull { it.first == st.skin }?.second ?: "") {
            state.sheet = SheetSpec(l("עיצוב", "Look"), names.map { (k, n) -> SheetItem(n, if (k == st.skin) Icon.Check else null, on = k == st.skin) { st.skin = k } })
        },
        SheetItem(l("סימון מיקום השמש", "Mark where the sun is"), Icon.Target, if (st.sunMark) l("פועל", "On") else l("כבוי", "Off"), on = st.sunMark) { st.sunMark = !st.sunMark },
    )
}

private fun greeting(he: Boolean): String {
    val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when (h) {
        in 5..11 -> if (he) "בוקר טוב" else "Good morning"
        in 12..16 -> if (he) "צהריים טובים" else "Good afternoon"
        in 17..21 -> if (he) "ערב טוב" else "Good evening"
        else -> if (he) "לילה טוב" else "Good night"
    }
}

@Composable
fun countLine(n: Int): String = when {
    n <= 0 -> tr("סובבו את הגלובוס ולחצו על מדינה", "Turn the globe and tap a country")
    n == 1 -> tr("תחנת רדיו אחת בשידור חי", "One live radio station")
    else -> tr("${num(n)} תחנות רדיו בשידור חי", "${num(n)} live radio stations")
}

/** The site's hero: greeting, amber kicker with a flag, the country in giant Karantina, a count, two buttons. */
@Composable
private fun Hero(state: AppState, radio: Radio, act: Actions) {
    val c = state.focus ?: state.home ?: return
    val he = LocalHebrew.current
    // the country the globe settles on gets its channels counted too, as a chosen country does on the site
    LaunchedEffect(c.a2) { kotlinx.coroutines.delay(900); state.loadTv(c.a2) }
    Box(Modifier.fillMaxWidth()
        // pulling the words up opens the rows. Only a pull that is mostly upwards: a sideways turn of the globe that began here opened them too
        .pointerInput(Unit) { var from = Offset.Zero; var to = Offset.Zero; detectVerticalDragGestures(onDragStart = { from = it; to = it }, onDragEnd = { val d = to - from
            if (-d.y > 60.dp.toPx() && -d.y > 1.5f * kotlin.math.abs(d.x)) state.feedOpen = true }) { c, _: Float -> to = c.position } }
        // the light theme's dark text needs its pale ground sooner than white text needs a dark one
        .background(if (LG.Light) Brush.verticalGradient(0f to LG.Night.copy(alpha = 0f), .16f to LG.Night.copy(alpha = .84f), 1f to LG.Night.copy(alpha = .97f))
            else Brush.verticalGradient(listOf(LG.Night.copy(alpha = 0f), LG.Night.copy(alpha = .78f), LG.Night.copy(alpha = .94f))))) {
    // the country's Wikipedia photo, faded behind the title (the site's hero photo)
    HeroPhoto(state, c, Modifier.matchParentSize())
    // a phone on its side: only what fits under the top bar
    val low = LocalConfiguration.current.screenHeightDp < 480
    // a small phone with big text: the greeting and some air go, so the hero stays below the globe's tools
    val tight = !low && LocalConfiguration.current.screenHeightDp / LocalDensity.current.fontScale < 620
    val lastChip: @Composable () -> Unit = {
        state.lastTv?.takeIf { radio.station?.id != it.id && !state.settings.kids }?.let { t ->
            Row(Modifier.clip(CircleShape).background(LG.Surface.copy(alpha = .9f)).border(1.dp, LG.Line, CircleShape).press({ act.play(t) }, t.name, CircleShape)
                .padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TvArt(t, 44.dp); Spacer(Modifier.width(8.dp))
                Text(tr("להמשיך לצפות ב${t.name}", "Continue watching ${t.name}"), style = T.Chip, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(start = LG.Gutter, end = LG.Gutter, top = if (low) 8.dp else if (tight) 24.dp else 40.dp, bottom = if (low) 8.dp else 14.dp)) {
        if (!low && !tight && state.settings.colouring == "plain" && !(state.tvOpen && state.tvMini)) HeroGreeting(state, c, state.profileName, Modifier.padding(end = 48.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Flag(c.a2, 22.dp); Spacer(Modifier.width(8.dp))
            Text(tr("עכשיו על הגלובוס", "Now on the globe"), style = T.Kicker)
        }
        AnimatedContent(c, transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) }, label = "hero") { cc ->
            val big = if (low || tight) T.Hero.copy(fontSize = T.Hero.fontSize * .6f, lineHeight = T.Hero.lineHeight * .62f) else if (state.countryName(cc).length > 9) T.Hero.copy(fontSize = T.Hero.fontSize * 0.7f, lineHeight = T.Hero.lineHeight * 0.72f) else T.Hero
            FitText(state.countryName(cc), big, Modifier.padding(top = 2.dp).semantics { heading() }, maxLines = if (state.countryName(cc).length > 26 && !low) 2 else 1)
        }
        HeroCounts(state, c, tight)
        // the last channel watched, one tap away (remembered between launches)
        if (!low && state.lastTv?.takeIf { radio.station?.id != it.id && !state.settings.kids } != null) { Spacer(Modifier.height(8.dp)); lastChip() }
        Spacer(Modifier.height(if (low) 8.dp else 14.dp))
        // a long country name or big text moves the second button to its own line instead of cutting it
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.settings.kids) Btn(tr("תוכן לילדים", "For children"), { state.feedOpen = true }, primary = true, icon = Icon.Play, side = 14.dp)
            else Btn(tr("תחנות ${heIn(state.countryName(c))}", "Stations in ${state.countryName(c)}"), { act.openCountry(c) }, primary = true, icon = Icon.Play, side = 14.dp)
            // the site's split button: surprise me, and ▾ for what to surprise with
            Row(Modifier.height(IntrinsicSize.Min).clip(RoundedCornerShape(LG.Radius))) {
                Btn(tr("הפתיעו אותי", "Surprise me"), act.surprise, primary = false, icon = Icon.Dice, side = 14.dp, modifier = Modifier.clip(RoundedCornerShape(topStart = LG.Radius, bottomStart = LG.Radius)))
                if (!state.settings.kids) Box(Modifier.width(44.dp).fillMaxHeight().background(LG.Text.copy(alpha = .20f)).press(act.surpriseMenu, tr("במה להפתיע?", "Surprise me with…"), RoundedCornerShape(0.dp)), contentAlignment = Alignment.Center) { Ico(Icon.Down, LG.Text, 20.dp) }
            }
        }
        Spacer(Modifier.height(if (low) 8.dp else 10.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!state.settings.kids) QChip(tr("בחירת מדינה", "Choose a country"), { state.open(Page.Countries()) }, lead = { Box(Modifier.padding(start = 10.dp)) { Ico(Icon.Map, LG.Muted, 18.dp) } })
            QChip(tr("השורות שלי", "My rows"), { state.feedOpen = true }, lead = { Box(Modifier.padding(start = 10.dp).graphicsLayer { rotationZ = 180f }) { Ico(Icon.Down, LG.Muted, 18.dp) } })
            if (low) lastChip()
        }
    }
}
}

/** "ב" before a country: the article joins it ("ברפובליקה הצ'כית", not "בהרפובליקה"), while a ה that is part of the name stays ("בהודו"). */
private val heArticle = Regex("^ה(?=רפובליקה|ממלכה|איי|אמירויות|טריטורי|רשות|מלדיבי|פיליפיני|בהאמה|קריביים|ותיקן)")
fun heIn(name: String) = "ב" + heArticle.replace(name, "")
/** "75 ערוצי טלוויזיה ו־173 תחנות רדיו בשידור חי"; a number still on its way is a quiet block (updateHeroSub's .sk-num, still: nothing may animate over the globe). */
@Composable
fun HeroCounts(state: AppState, c: Country, tight: Boolean = false) {
    val he = LocalHebrew.current
    val style = T.Small.copy(fontSize = T.Small.fontSize * if (tight) .92f else 1.07f)
    val pad = Modifier.padding(end = if (tight) 40.dp else 0.dp)
    val tvList = state.tvStations[c.a2]
    val tv = tvList?.let { state.visible(it).size } ?: 0
    val rc = state.count(c.a2)
    val tvWait = tvList == null && state.tvFailed[c.a2] != true
    val radioWait = rc == 0 && state.counts.isEmpty() && !state.countsFailed && state.failed[c.a2] != true
    if (!tvWait && !radioWait) { Text(bothCounts(tv, rc), style = style, modifier = pad); return }
    val block = mapOf("n" to androidx.compose.foundation.text.InlineTextContent(androidx.compose.ui.text.Placeholder(style.fontSize * 1.8f, style.fontSize * .8f, androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter)) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(LG.Line)) })
    val text = androidx.compose.ui.text.buildAnnotatedString {
        fun n(wait: Boolean, v: Int) { if (wait) appendInlineContent("n", "…") else append(num(v)) }
        val showTv = tvWait || tv > 0; val showRadio = radioWait || rc > 0
        if (showTv) { n(tvWait, tv); append(if (he) " ערוצי טלוויזיה" else " TV channels") }
        if (showTv && showRadio) append(if (he) " ו־" else " and ")
        if (showRadio) { n(radioWait, rc); append(if (he) " תחנות רדיו" else " radio stations") }
    }
    Text(text, style = style, inlineContent = block, modifier = pad)
}

/**
 * The country sheet: rises from the bottom over the globe, which slides up to keep the country in view.
 * Drag the top down, tap the X or press back to close. The dictionary's stations come first as chips,
 * so a known station is one tap away without scrolling; then every station in list rows.
 */
@Composable
private fun CountrySheet(state: AppState, radio: Radio, c: Country, act: Actions, modifier: Modifier) {
    val screenH = LocalConfiguration.current.screenHeightDp
    var drag by remember(c.a2) { mutableFloatStateOf(0f) }
    val dragAnim by animateFloatAsState(drag, tween(if (drag == 0f) 200 else 0), label = "drag")
    val dens = LocalDensity.current
    val he = LocalHebrew.current
    val list = state.stations[c.a2]?.let { state.visible(it) }
    val tvList = state.tvStations[c.a2]?.let { state.visible(it) }
    val loading = state.loading[c.a2] == true
    val tvLoading = state.tvLoading[c.a2] == true
    val pinned = state.visible(state.pinned(c.a2))
    val pinnedTv = state.visible(state.pinnedTv(c.a2))
    // the site's top chips: everything, radio only, TV only
    var mode by remember(c.a2) { mutableIntStateOf(0) }
    val byCat = state.settings.byCategory && !state.settings.kids
    // each country and view starts at its top; what arrives while nobody has scrolled comes in above the country panel, in view
    val listState = remember(c.a2, mode, byCat) { androidx.compose.foundation.lazy.LazyListState() }
    var scrolled by remember(listState) { mutableStateOf(false) }
    LaunchedEffect(listState) { listState.interactionSource.interactions.collect { if (it is androidx.compose.foundation.interaction.DragInteraction.Start) scrolled = true } }
    LaunchedEffect(listState, list != null, tvList != null) { if (!scrolled) listState.scrollToItem(0) }
    val dragState = rememberDraggableState { d -> drag = (drag + d).coerceAtLeast(0f) }
    val playingId = radio.station?.id
    val live = radio.status == Radio.Status.LIVE

    // up to 60% of the screen, and always clear of the zoom buttons above it
    val bars = WindowInsets.systemBars.asPaddingValues()
    val room = screenH - bars.calculateTopPadding().value - bars.calculateBottomPadding().value - 58 - (if (radio.station != null) 68 else 0) - 72 - 96
    Column(modifier.fillMaxWidth().height(minOf(screenH * 0.6f, maxOf(room, screenH * 0.42f)).dp)
        .offset { IntOffset(0, dragAnim.roundToInt()) }
        .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)).background(LG.Surface)
        .drawBehind { drawLine(LG.Line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }) {
        Column(Modifier.fillMaxWidth().draggable(dragState, Orientation.Vertical, onDragStopped = {
            if (drag > with(dens) { 110.dp.toPx() }) act.closeCountry() else drag = 0f
        })) {
            Box(Modifier.padding(top = 8.dp).align(Alignment.CenterHorizontally).size(36.dp, 4.dp).clip(CircleShape).background(LG.Line))
            Row(Modifier.fillMaxWidth().padding(start = LG.Gutter, end = 6.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Flag(c.a2, 26.dp); Spacer(Modifier.width(10.dp))
                        FitText(state.countryName(c), T.Title, Modifier.semantics { heading() })
                    }
                    Text(if (list == null && loading) tr("טוען תחנות…", "Loading stations…") else bothCounts(tvList?.size ?: 0, state.count(c.a2)), style = T.Small)
                }
                IconBtn(Icon.More, tr("עוד על המדינה", "More about this country"), { state.sheet = countrySheet(state, act, c, he) })
                IconBtn(Icon.Close, tr("סגירה", "Close"), act.closeCountry)
            }
            // what to show, and how: one list or by category. On a narrow phone or with big text the second goes under the first
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Seg(listOf(tr("הכול", "All"), tr("רדיו", "Radio"), tr("טלוויזיה", "TV")), mode) { mode = it }
                GroupSwitch(byCat) { state.settings.byCategory = it }
            }
        }
        val showRadio = mode != 2; val showTv = mode != 1
        val tvCats = remember(tvList, byCat) { if (byCat) com.office212.liveglobe.data.Groups.sections(tvList.orEmpty()) else emptyList() }
        // the known stations' other records stay out, as in "all stations"
        val radioCats = remember(list, byCat) { if (byCat) com.office212.liveglobe.data.Groups.sections(pinned + list.orEmpty().filter { it.canon == null }) else emptyList() }
        val opened = remember(c.a2) { mutableStateListOf<String>() }
        LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(bottom = 12.dp)) {
            if (!byCat && showTv && pinnedTv.isNotEmpty()) {
                item(key = "tph") { SectionHead(tr("בטלוויזיה", "On TV")) }
                item(key = "tpins") {
                    val chip: @Composable (Station) -> Unit = { s -> Box(Modifier.longPressItem(state, act, s, tvList)) { QChip(nameOf(s), { act.play(s, tvList, state) }, on = playingId == s.id, lead = { Box(Modifier.padding(start = 8.dp)) { Ico(Icon.Tv, if (playingId == s.id) LG.Accent else LG.Muted, 18.dp) } }, desc = s.name) } }
                    // with everything shown, the channels sit in one sideways row (כאן 11 first) so the radio below stays in view
                    if (mode == 0) EdgeFadeLazyRow(contentPadding = PaddingValues(horizontal = LG.Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(pinnedTv, key = { "tp" + it.id }) { chip(it) }
                    } else {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { pinnedTv.forEach { chip(it) } }
                    }
                }
            }
            if (!byCat && showRadio && pinned.isNotEmpty()) {
                item(key = "ph") { Spacer(Modifier.height(8.dp)); SectionHead(if (mode == 0) tr("ברדיו", "On the radio") else tr("המוכרות", "Best known")) }
                item(key = "pins") {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        pinned.forEach { s -> Box(Modifier.longPressItem(state, act, s, list)) { QChip(nameOf(s), { act.play(s, list?.let { state.visible(it) }, state) }, on = playingId == s.id, desc = s.name) } }
                    }
                }
            }
            // the country panel: clock, weather, Wikipedia, neighbours, follow (after the known stations, so they stay first)
            if (mode == 0 && !byCat) item(key = "info") { CountryInfo(state, act, c, Modifier.padding(horizontal = LG.Gutter, vertical = 12.dp)) }
            if (showTv) {
                when {
                    tvList == null && tvLoading -> if (mode == 2) item(key = "tsk") { SkeletonRows(4) }
                    tvList == null && state.tvFailed[c.a2] == true -> if (mode == 2) item(key = "tfail") {
                        EmptyNote(tr("לא הצלחנו לטעון את ערוצי הטלוויזיה.", "Could not load the TV channels."), tr("לנסות שוב", "Try again")) { state.loadTv(c.a2, force = true) } }
                    tvList != null && tvList.isEmpty() -> if (mode == 2) item(key = "tnone") { EmptyNote(tr("אין ערוצי טלוויזיה פתוחים מהמדינה הזאת ברשימות.", "No open TV channels from this country in the lists.")) }
                    tvList != null && byCat -> {
                        if (mode == 0) item(key = "tch") { SectionHead(tr("טלוויזיה", "TV")) }
                        categorySections(tvCats, opened) { s, inside -> Row(Modifier.dimIfDead(s.id).longPressItem(state, act, s, inside), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { TvRow(state, s, playingId == s.id, live, he) { act.play(s, inside, state) } }
                            RowMore(state, act, s, inside); Spacer(Modifier.width(8.dp)) } }
                    }
                    tvList != null && mode == 0 -> {
                        item(key = "trh") { Spacer(Modifier.height(16.dp)); SectionHead(tr("טלוויזיה מ${state.countryName(c)}", "TV from ${state.countryName(c)}"), tr("לכל הערוצים", "All channels")) { mode = 2 } }
                        item(key = "trow") {
                            EdgeFadeLazyRow(contentPadding = PaddingValues(horizontal = LG.Gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(tvList.take(12), key = { "tc" + it.id }) { s -> TvItemCard(s, state.countryName(c), playingId == s.id, live, tvList) { act.play(s, tvList, state) } }
                            }
                        }
                    }
                    tvList != null -> {
                        item(key = "tah") { Spacer(Modifier.height(10.dp)); SectionHead(tr("כל הערוצים", "All channels")) }
                        items(tvList, key = { "t" + it.id }) { s -> Row(Modifier.dimIfDead(s.id).longPressItem(state, act, s, tvList), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { TvRow(state, s, playingId == s.id, live, he) { act.play(s, tvList, state) } }
                            RowMore(state, act, s, tvList); Spacer(Modifier.width(8.dp)) } }
                    }
                }
            }
            if (showRadio) {
                when {
                    list == null && loading -> item(key = "sk") { SkeletonRows() }
                    list == null && state.failed[c.a2] == true -> item(key = "fail") { EmptyNote(tr("לא הצלחנו לטעון את התחנות. כדאי לבדוק את החיבור.", "Could not load the stations. Check the connection."),
                        tr("לנסות שוב", "Try again")) { state.load(c.a2, force = true) } }
                    list != null && list.isEmpty() -> item(key = "none") { EmptyNote(tr("לא מצאנו תחנות במדינה הזאת.", "No stations found in this country.")) }
                    list != null && byCat -> {
                        if (mode == 0) item(key = "rch") { Spacer(Modifier.height(16.dp)); SectionHead(tr("רדיו", "Radio")) }
                        categorySections(radioCats, opened) { s, inside -> Box(Modifier.longPressItem(state, act, s, inside)) {
                            StationRow(s, stationSub(s, he), playingId == s.id, live, trailing = { RowMore(state, act, s, inside) }) { act.play(s, inside, state) } } }
                    }
                    list != null -> {
                        val open = state.visible(list)
                        val top = open.filter { it.canon == null }.sortedByDescending { it.clicks + it.votes }.take(12)
                        if (top.size >= 4) {
                            item(key = "th") { Spacer(Modifier.height(16.dp)); SectionHead(tr("הכי מאזינים", "Most listened")) }
                            item(key = "top") { CardRow(top, { state.countryName(c) }, playingId, live) { act.play(it, open, state) } }
                        }
                        item(key = "ah") { Spacer(Modifier.height(16.dp)); SectionHead(tr("כל התחנות", "All stations")) }
                        items(open.filter { it.canon == null }, key = { it.id }) { s ->
                            Box(Modifier.longPressItem(state, act, s, open)) { StationRow(s, stationSub(s, he), playingId == s.id, live, trailing = { RowMore(state, act, s, open) }) { act.play(s, open, state) } }
                        }
                    }
                }
            }
            // by category the headings come first, and the country panel closes the list
            if (mode == 0 && byCat) item(key = "info") { CountryInfo(state, act, c, Modifier.padding(horizontal = LG.Gutter, vertical = 16.dp)) }
        }
    }
}

/** the ⋯ at the end of a list row (`.card-more` in the site's list view) */
@Composable
private fun RowMore(state: AppState, act: Actions, s: Station, list: List<Station>?) =
    IconBtn(Icon.More, tr("עוד פעולות: ", "More actions: ") + s.name, { state.sheet = itemSheet(state, act, s, state.hebrew, list) }, 40.dp, 20.dp, tint = LG.Muted)

@Composable
fun bothCounts(tv: Int, radio: Int): String = when {
    tv > 0 && radio > 0 -> tr("${num(tv)} ערוצי טלוויזיה ו־${num(radio)} תחנות רדיו בשידור חי", "${num(tv)} live TV channels and ${num(radio)} radio stations")
    tv > 0 -> tr("${num(tv)} ערוצי טלוויזיה בשידור חי", "${num(tv)} live TV channels")
    else -> countLine(radio)
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
/** `.bar`: the radio bar. 68dp, surface, a 1px line on top, warm-white play button. Tap it for the full player. */
@Composable
fun MiniBar(state: AppState, radio: Radio, onOpen: () -> Unit) {
    val s = radio.station
    AnimatedVisibility(s != null, enter = expandVertically(tween(220)) + fadeIn(), exit = shrinkVertically(tween(180)) + fadeOut()) {
        if (s == null) return@AnimatedVisibility
        val he = LocalHebrew.current
        val sleep = rememberSleepLabel(state, he)
        val latestOpen by rememberUpdatedState(onOpen)
        // fx.js: swipe sideways for the next or previous station, swipe up for the full player
        Row(Modifier.fillMaxWidth().height(68.dp).background(LG.Surface.copy(alpha = .97f))
            .drawBehind { drawLine(LG.Line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
            .pointerInput(Unit) {
                var dx = 0f; var dy = 0f
                detectDragGestures(onDragStart = { dx = 0f; dy = 0f }, onDragEnd = {
                    val ax = kotlin.math.abs(dx); val ay = kotlin.math.abs(dy)
                    if (ax > 70.dp.toPx() && ay < 40.dp.toPx()) radio.step(if (dx < 0) 1 else -1)
                    else if (dy < -50.dp.toPx() && ax < 40.dp.toPx()) latestOpen()
                }) { ch, d -> ch.consume(); dx += d.x; dy += d.y }
            }
            .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).fillMaxHeight().press(onOpen, tr("פתיחת הנגן", "Open the player"), scaleTo = 0.99f), verticalAlignment = Alignment.CenterVertically) {
                // TV keeps playing in the bar with its live picture; radio shows its logo
                if (s.isTv && (!state.tvOpen || state.tvMini) && !state.pip && !state.tvMini) Box(Modifier.size(82.dp, 46.dp).clip(RoundedCornerShape(6.dp))) { VideoView(radio, state, Modifier.fillMaxSize()) }
                else Art(nameOf(s), logoOf(s), 46.dp, radius = 6.dp, wholeLogo = s.isTv)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    // a name too long for the bar scrolls (modes.js marquee), unless motion is reduced
                    val still = !LG.motion
                    Text(nameOf(s), style = T.NameBold, maxLines = 1, overflow = if (still) TextOverflow.Ellipsis else TextOverflow.Clip,
                        modifier = if (still) Modifier else Modifier.basicMarquee(iterations = Int.MAX_VALUE, repeatDelayMillis = 2500, initialDelayMillis = 1500, velocity = 30.dp))
                    val note = radio.note
                    if (note != null) Text(note, style = T.Sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    else Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f, fill = false)) { StatusLine(radio, maxLines = 1) }
                        // app.js setStatus: "בשידור חי · כיבוי בעוד 12 ד׳"
                        if (sleep.isNotEmpty()) Text(" · $sleep", style = T.Sub, maxLines = 1)
                    }
                }
            }
            val fav = state.library.isFavorite(s.id)
            IconBtn(if (fav) Icon.StarOn else Icon.Star, if (fav) tr("הסרה מהמועדפים", "Remove from favourites") else tr("הוספה למועדפים", "Add to favourites"),
                { toggleFav(state, s) }, tint = if (fav) LG.Accent else LG.Text)
            // the site's bar: next in the queue (skips what failed, wraps)
            IconBtn(Icon.Next, tr("התחנה הבאה", "Next station"), { radio.step(1) }, iconSize = 22.dp, tint = if (radio.canStep()) LG.Text else LG.Muted)
            Spacer(Modifier.width(4.dp))
            PlayButton(radio, 46.dp, big = false)
        }
    }
}

/** The status in a few words, as the site's bar and player head say it. */
@Composable
fun playingStatus(radio: Radio, short: Boolean = false): String {
    // a station that was playing and stopped to fill its buffer is loading, not connecting (app.js 'waiting')
    var heard by remember { mutableStateOf<String?>(null) }
    val id = radio.station?.id; val st = radio.status
    LaunchedEffect(id, st) { if (st == Radio.Status.LIVE) heard = id else if (st != Radio.Status.CONNECTING) heard = null }
    return when (st) {
        Radio.Status.CONNECTING -> if (id != null && heard == id) tr("טוען…", "Loading…") else tr("מתחבר…", "Connecting…")
        Radio.Status.LIVE -> tr("בשידור חי", "Live")
        Radio.Status.PAUSED -> tr("מושהה", "Paused")
        Radio.Status.RETRY -> if (short) tr("מתחבר מחדש…", "Reconnecting…") else tr("השידור נקטע, מתחבר מחדש (${radio.attempt})…", "Connection dropped, reconnecting (${radio.attempt})…")
        Radio.Status.DEAD, Radio.Status.BLOCKED -> tr("התחנה לא זמינה כרגע", "Not available right now")
        Radio.Status.IDLE -> tr("רדיו", "Radio")
    }
}

@Composable
fun StatusLine(radio: Radio, maxLines: Int = 3, center: Boolean = false) {
    // the bar has one short line: the same news in a few words, never a sentence cut in the middle
    val short = maxLines == 1
    val few = playingStatus(radio)
    val (text, color) = when (radio.status) {
        Radio.Status.CONNECTING -> few to LG.Muted
        Radio.Status.LIVE -> tr("בשידור חי", "Live") to LG.OnAir
        Radio.Status.PAUSED -> tr("מושהה", "Paused") to LG.Muted
        Radio.Status.RETRY -> if (short) tr("מתחבר מחדש…", "Reconnecting…") to LG.Muted else tr("השידור נקטע, מתחבר מחדש (${radio.attempt})…", "Connection dropped, reconnecting (${radio.attempt})…") to LG.Muted
        Radio.Status.DEAD -> if (short) (if (radio.isTv) tr("הערוץ לא משדר כרגע", "Not broadcasting now") else tr("התחנה לא משדרת כרגע", "Not broadcasting now")) to LG.Bad else tr("התחנה לא משדרת כרגע. ניסינו את כל הכתובות שיש לנו בשבילה.", "This station is not broadcasting right now. We tried every address we have for it.") to LG.Bad
        Radio.Status.BLOCKED -> if (short) tr("חסום באזור הזה", "Blocked in this region") to LG.Bad else tr("השידור חסום מחוץ לאזור שלו. מכאן אי אפשר לנגן אותו.", "This stream is blocked outside its own region. It can't be played from here.") to LG.Bad
        Radio.Status.IDLE -> "" to LG.Muted
    }
    Text(text, style = T.Sub.copy(color = color, textAlign = if (center) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start),
        maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/** Warm-white in the bar, amber and big in the full player, as on the site. Shows the buffering ring while it connects. */
@Composable
fun PlayButton(radio: Radio, size: androidx.compose.ui.unit.Dp, big: Boolean) {
    val playing = radio.status in setOf(Radio.Status.LIVE, Radio.Status.CONNECTING, Radio.Status.RETRY)
    val bg = if (big) LG.Accent else LG.Text
    val fg = if (big) LG.AccentInk else LG.Night
    Box(Modifier.size(size).clip(CircleShape).background(bg).press({ radio.toggle() }, if (playing) tr("השהיה", "Pause") else tr("ניגון", "Play"), CircleShape, 0.92f),
        contentAlignment = Alignment.Center) {
        if (radio.status == Radio.Status.CONNECTING || radio.status == Radio.Status.RETRY)
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(size * 0.46f), color = fg, strokeWidth = if (big) 3.dp else 2.5.dp, trackColor = fg.copy(alpha = .2f))
        else Ico(if (playing) Icon.Pause else Icon.Play, fg, size * 0.48f)
    }
}

/** `.tabbar`: four destinations with labels, so every part of the app is one tap from anywhere. */
/** `.tabbar`: the site's five tabs on phones: בית, גלו, חיפוש, ספרייה, עוד. */
@Composable
fun TabBar(state: AppState, act: Actions) {
    if (state.settings.kids) { Spacer(Modifier.fillMaxWidth().background(LG.Surface.copy(alpha = .97f)).navigationBarsPadding()); return }
    val current = if (state.feedOpen && state.pages.isEmpty()) 0 else tabOf(state.pages.lastOrNull())
    val he = LocalHebrew.current
    Row(Modifier.fillMaxWidth().background(LG.Surface.copy(alpha = .97f))
        .drawBehind { drawLine(LG.Line, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx()) }
        .navigationBarsPadding().height(58.dp)) {
        listOf(
            Triple(0, Icon.Home, tr("בית", "Home")), Triple(1, Icon.Compass, tr("גלו", "Discover")), Triple(2, Icon.Search, tr("חיפוש", "Search")),
            Triple(3, Icon.Star, tr("ספרייה", "Library")), Triple(4, Icon.More, tr("עוד", "More")),
        ).forEach { (i, ic, label) ->
            val on = current == i && (i != 0 || state.pages.isEmpty())
            Column(Modifier.weight(1f).fillMaxHeight().press({
                when (i) {
                    0 -> { val wasHome = state.pages.isEmpty() && !state.playerOpen; state.home(); if (wasHome) { if (state.selected != null) act.closeCountry() else state.feedOpen = !state.feedOpen } }
                    1 -> { state.pages.clear(); state.open(Page.Discover) }
                    2 -> { state.pages.clear(); state.open(Page.Search()) }
                    3 -> { state.pages.clear(); state.open(Page.Library()) }
                    else -> state.sheet = moreSheet(state, act, he)
                }
            }, label, RoundedCornerShape(0.dp), 0.95f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Ico(ic, if (on) LG.Text else LG.Muted, 24.dp)
                Spacer(Modifier.height(2.dp))
                Text(label, style = T.Tab.copy(color = if (on) LG.Text else LG.Muted))
            }
        }
    }
}

/** Play from a list: the list becomes the queue next and previous walk through, as on the site. */
fun Actions.play(s: Station, queue: List<Station>?, state: AppState? = null) { if (state != null && queue != null) state.queue = queue; queueHolder?.invoke(queue); play(s) }
var queueHolder: ((List<Station>?) -> Unit)? = null

/** A country's flag as emoji, for toasts (the site's flag()). */
fun flagOf(a2: String): String = if (a2.length != 2 || !a2.all { it in 'A'..'Z' || it in 'a'..'z' }) "" else
    a2.uppercase().map { String(Character.toChars(0x1F1E6 + (it - 'A'))) }.joinToString("")

private var surpriseJob: kotlinx.coroutines.Job? = null

/**
 * The site's surprise (app.js surprise): TV when the filter is TV, 30% TV when it is "all", else radio from anywhere;
 * then switches to the item's country and toasts "<flag> <country>: <name>". [kind] is the "במה להפתיע?" choice.
 */
fun surpriseNow(state: AppState, act: Actions, scope: kotlinx.coroutines.CoroutineScope, kind: String?, v: String?, toCountry: (Country) -> Unit) {
    val he = state.hebrew
    // one at a time: the site disables the button while it draws
    if (surpriseJob?.isActive == true) return
    surpriseJob = scope.launch {
        try {
            val cat = state.catalog
            val wantTv = kind == "tv" || (kind == null && (state.settings.filter == "tv" || (state.settings.filter == "all" && Math.random() < 0.3)))
            val list: List<Station> = state.busy {
                when {
                    // kids mode: only children's stations and channels
                    state.settings.kids -> state.visible(if (Math.random() < 0.5) state.radio.query(cat, mapOf("tag" to KIDS_TAGS.random()), "random", 0, 20)
                        else state.lists.load(cat, com.office212.liveglobe.data.ListDef("cat", "kids"), "random", 0, state.settings.saver).items.filter { !it.geoBlocked }.take(12))
                    kind == "favs" -> state.library.favorites.shuffled()
                    kind == "country" -> { val c = state.selected ?: state.focus ?: state.home; if (c == null) emptyList() else state.visible(state.radio.query(cat, mapOf("countrycode" to c.a2), "random", 0, 60)) }
                    kind == "continent" -> {
                        val c = cat.countries.filter { it.continent == v && (state.counts[it.a2] ?: 4) > 3 }.randomOrNull()
                        if (c == null) emptyList() else state.visible(state.radio.query(cat, mapOf("countrycode" to c.a2), "random", 0, 30))
                    }
                    kind == "tag" -> state.visible(state.radio.query(cat, mapOf("tag" to (v ?: "pop")), "random", 0, 14)).filter { cat.byA2[it.cc] != null }
                    wantTv -> state.visible(state.lists.load(cat, com.office212.liveglobe.data.ListDef("alltv"), "random", 0, state.settings.saver).items).filter { !it.geoBlocked && cat.byA2[it.cc] != null }.shuffled().take(12)
                    else -> state.visible(state.radio.query(cat, emptyMap(), "random", 0, 14)).filter { cat.byA2[it.cc] != null }
                }
            }
            if (list.isEmpty()) throw IllegalStateException("empty")
            val it = list[0]
            cat.byA2[it.cc]?.let { c -> toCountry(c) }
            state.toast(listOfNotNull(flagOf(it.cc).ifEmpty { null }, cat.byA2[it.cc]?.let { c -> state.countryName(c) + ":" }, state.library.nameOf(it)).joinToString(" "))
            act.play(it, list, state)
        } catch (e: kotlinx.coroutines.CancellationException) { throw e
        } catch (e: Exception) {
            state.toast(if (kind == "favs") (if (he) "אין עדיין מועדפים להגריל מהם" else "No favourites to pick from yet")
                else (if (he) "לא הצלחנו להגריל שידור. בדקו את החיבור ונסו שוב." else "Couldn't pick a broadcast. Check the connection and try again."))
        }
    }
}

/** Locate (app.js locate): the phone's coarse location, the country under it, selected; toasts when it can't tell. */
fun locateNow(state: AppState, act: Actions, scope: kotlinx.coroutines.CoroutineScope) {
    val he = state.hebrew
    scope.launch {
        val p = state.lastLocation() ?: state.busy { currentLocation(state.ctx) }
        val c = p?.let { (lat, lon) -> state.geo.countryAt(lat, lon) }?.let { state.catalog.byNum[it] }
        if (c != null) { state.home(); act.openCountry(c) }
        else state.toast(if (he) "לא הצלחנו לזהות את המדינה שלכם" else "We couldn't tell which country you're in")
    }
}

/** One fresh coarse fix, waiting at most 8 s (the site's timeout); null if none. */
@android.annotation.SuppressLint("MissingPermission")
private suspend fun currentLocation(ctx: android.content.Context): Pair<Double, Double>? = try {
    val lm = ctx.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
    val provider = listOf(android.location.LocationManager.NETWORK_PROVIDER, "fused", android.location.LocationManager.GPS_PROVIDER)
        .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
    if (provider == null || android.os.Build.VERSION.SDK_INT < 30) null
    else kotlinx.coroutines.withTimeoutOrNull(8000) {
        kotlinx.coroutines.suspendCancellableCoroutine<Pair<Double, Double>?> { k ->
            val cancel = android.os.CancellationSignal()
            k.invokeOnCancellation { cancel.cancel() }
            lm.getCurrentLocation(provider, cancel, ctx.mainExecutor) { loc -> if (k.isActive) k.resumeWith(Result.success(loc?.let { it.latitude to it.longitude })) }
        }
    }
} catch (e: Exception) { null }

/** `#globeLegend`: what the country colouring means. */
@Composable
private fun GlobeLegend(state: AppState, modifier: Modifier) {
    val mode = state.settings.colouring
    if (mode == "plain" || state.selected != null) return
    val n = if (mode == "visited") remember(state.stats.version, state.stats.passport.size) { state.visitedSet().size } else 0
    val text = if (mode == "heat") tr("ככל שהצבע חזק יותר, יש במדינה יותר תחנות רדיו", "The stronger the colour, the more radio stations the country has")
        else tr("מדינות שהאזנתם להן: $n", "Countries you've listened to: $n")
    Row(modifier.clip(RoundedCornerShape(LG.Radius)).background(LG.Night.copy(alpha = .78f)).border(1.dp, LG.Line, RoundedCornerShape(LG.Radius)).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(width = 22.dp, height = 8.dp).clip(CircleShape).background(Brush.horizontalGradient(listOf(LG.Accent.copy(alpha = .15f), LG.Accent))))
        Spacer(Modifier.width(8.dp))
        Text(text, style = T.Sub.copy(color = LG.Text), maxLines = 3)
    }
}

/** `.tour-bar`: amber bar while the world tour runs: "הנחיתה הבאה בעוד N שניות", "למדינה הבאה", "עצירה". */
@Composable
fun TourBar(state: AppState) {
    AnimatedVisibility(state.touring, enter = expandVertically(tween(200)) + fadeIn(), exit = shrinkVertically(tween(180)) + fadeOut()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = LG.Gutter, vertical = 8.dp).clip(RoundedCornerShape(12.dp)).background(LG.Accent).padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Ico(Icon.Compass, LG.AccentInk, 20.dp); Spacer(Modifier.width(8.dp))
            // with big text the two buttons go under the countdown
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(tr("הנחיתה הבאה בעוד ${state.tourLeft.coerceAtLeast(0)} שניות", "Next landing in ${state.tourLeft.coerceAtLeast(0)} seconds"),
                style = T.Chip.copy(color = LG.AccentInk), maxLines = 2, modifier = Modifier.align(Alignment.CenterVertically))
            Row { for ((label, run) in listOf(tr("למדינה הבאה", "Next country") to { state.tourNext() }, tr("עצירה", "Stop") to { state.stopTour() })) {
                Spacer(Modifier.width(6.dp))
                Text(label, style = T.Chip.copy(color = LG.AccentInk), maxLines = 1, modifier = Modifier.height(36.dp).clip(RoundedCornerShape(LG.Radius))
                    .background(LG.AccentInk.copy(alpha = .16f)).press(run, label).wrapContentHeight().padding(horizontal = 12.dp))
            } }
            }
        }
    }
}

/** `#net`: a 3dp accent line sliding across the very top while a request is in flight. Over the bare globe it stays away: the
 * loads that follow opening the app are not something the person asked for, and drawing it there cost the globe its first seconds. */
@Composable
private fun NetBar(busy: Boolean, modifier: Modifier) {
    // Stepped about 12 times a second and only for loads that last: an animation on every frame would redraw the
    // interface over the globe all through launch, just when the globe should be smoothest.
    var x by remember { mutableFloatStateOf(-1f) }
    LaunchedEffect(busy) {
        x = -1f; if (!busy) return@LaunchedEffect
        kotlinx.coroutines.delay(400)
        if (!LG.motion) { x = 0.3f; return@LaunchedEffect }
        x = -0.4f; while (true) { kotlinx.coroutines.delay(80); x = if (x > 1f) -0.4f else x + 0.1f }
    }
    if (!busy || x == -1f) return
    Box(modifier.fillMaxWidth().height(3.dp).drawBehind {
        drawRect(LG.Accent.copy(alpha = .18f))
        drawRect(LG.Accent, Offset(x * size.width, 0f), androidx.compose.ui.geometry.Size(size.width * 0.4f, size.height))
    })
}
