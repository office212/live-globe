package com.office212.liveglobe.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.playback.Eq
import com.office212.liveglobe.playback.NoiseEngine
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.playback.SoundLevels
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/* The website's sound pages (js/fx.js): the equaliser and effects page, the background noise sheet, the visualiser. */

/** `.group-title`: 17 bold, 22 above and 10 below. */
@Composable
private fun GroupTitle(text: String) {
    Text(text, style = T.NameBold.copy(fontSize = 17.sp), modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
}

/** `.settings` box: rows on surface, 1px line between them, radius 10, a line border. */
@Composable
private fun SetBox(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, LG.Line, RoundedCornerShape(10.dp)).background(LG.Surface), content = content)
}

@Composable
private fun RowLine() = Box(Modifier.fillMaxWidth().height(1.dp).background(LG.Line))

/** `.set-row` with a control at the end (a switch). */
@Composable
private fun SwitchRow(title: String, help: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.Name)
            if (help.isNotEmpty()) Text(help, style = T.Sub)
        }
        Spacer(Modifier.width(12.dp))
        LgSwitch(on, onChange, title)
    }
}

/** `.set-row` with a range: on a phone the range goes under the text, at full width, with its value at the end (`.range-val`). */
@Composable
private fun RangeRow(title: String, help: String, value: Float, range: ClosedFloatingPointRange<Float>, label: String, ltr: Boolean = false, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 6.dp)) {
        Text(title, style = T.Name)
        if (help.isNotEmpty()) Text(help, style = T.Sub)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                // left and right are places, not reading order: the balance slider keeps left on the left in Hebrew too
                if (ltr) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { LgSlider(value, onChange, range) }
                else LgSlider(value, onChange, range)
            }
            Spacer(Modifier.width(10.dp))
            Text(label, style = T.Small, maxLines = 1, modifier = Modifier.widthIn(min = 52.dp))
        }
    }
}

/** The site's `.seg`, wrapped onto two lines on a phone so none of the seven presets is cut off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WrapSeg(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().clip(RoundedCornerShape(LG.Radius)).background(LG.Surface).border(1.dp, LG.Line, RoundedCornerShape(LG.Radius)).padding(2.dp)) {
        options.forEachIndexed { i, o ->
            val on = i == selected
            Text(o, style = T.Chip.copy(color = if (on) LG.Text else LG.Muted), maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(6.dp))
                .background(if (on) LG.Raised else Color.Transparent).press({ onSelect(i) }, shape = RoundedCornerShape(6.dp)).padding(horizontal = 12.dp, vertical = 7.dp))
        }
    }
}

/** One band of `.eq`: a vertical range −12…+12 dB, 150 high, its value above and its name under it. */
@Composable
private fun EqBand(value: Int, name: String, freq: String, desc: String, onChange: (Int) -> Unit) {
    val cur by rememberUpdatedState(value)
    val set by rememberUpdatedState(onChange)
    val line = LG.Line; val accent = LG.Accent; val ink = LG.AccentInk
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text((if (value > 0) "+" else "") + value, style = T.Sub.copy(fontSize = 12.sp, color = if (value != 0) LG.Accent else LG.Muted))
        Spacer(Modifier.height(8.dp))
        Box(Modifier.size(40.dp, 170.dp)
            .semantics {
                contentDescription = desc; stateDescription = "$cur dB"
                progressBarRangeInfo = ProgressBarRangeInfo(cur.toFloat(), -12f..12f, 23)
                setProgress { v -> set(v.roundToInt().coerceIn(-12, 12)); true }
            }
            .pointerInput(Unit) {
                val pad = 12.dp.toPx()
                fun at(y: Float) = (12 - (y - pad) / (size.height - 2 * pad) * 24).roundToInt().coerceIn(-12, 12)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    at(down.position.y).let { if (it != cur) set(it) }
                    drag(down.id) { ch -> ch.consume(); at(ch.position.y).let { if (it != cur) set(it) } }
                }
            }) {
            Canvas(Modifier.fillMaxSize()) {
                val pad = 12.dp.toPx(); val cx = size.width / 2; val tw = 4.dp.toPx()
                fun yOf(v: Int) = pad + (12 - v) / 24f * (size.height - 2 * pad)
                drawRoundRect(line, Offset(cx - tw / 2, pad), Size(tw, size.height - 2 * pad), CornerRadius(tw / 2))
                // the 0 dB mark, and the amber part from it to the thumb
                drawLine(line, Offset(cx - 9.dp.toPx(), yOf(0)), Offset(cx + 9.dp.toPx(), yOf(0)), 2.dp.toPx(), StrokeCap.Round)
                val y0 = yOf(0); val y1 = yOf(cur)
                drawRoundRect(accent, Offset(cx - tw / 2, minOf(y0, y1)), Size(tw, kotlin.math.abs(y1 - y0)), CornerRadius(tw / 2))
                drawCircle(accent, 10.dp.toPx(), Offset(cx, y1))
                drawCircle(ink, 3.dp.toPx(), Offset(cx, y1))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(name, style = T.Sub.copy(fontSize = 13.sp, color = LG.Text))
        // the bands sit in a left-to-right row; the Hebrew unit still reads right to left ("60 הרץ")
        Text(freq, style = T.Sub.copy(fontSize = 11.sp, lineHeight = 14.sp, textDirection = if (LocalHebrew.current) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Ltr))
    }
}

private fun hz(f: Int, he: Boolean) = if (f >= 1000) (if (he) "${f / 1000} קה״ץ" else "${f / 1000} kHz") else (if (he) "$f הרץ" else "$f Hz")

/** fx.js openEq: "אקולייזר ואפקטים". */
@Composable
fun EqualizerScreen(state: AppState, radio: Radio, onBack: () -> Unit) {
    val st = state.settings
    val he = LocalHebrew.current
    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("אקולייזר ואפקטים", "Equaliser and effects"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = LG.Gutter).padding(top = 8.dp, bottom = 24.dp + LocalFloatPad.current)) {
            SetBox {
                // the site warns that some stations refuse processing; on the phone every station and channel takes the effects
                SwitchRow(tr("אפקטים קוליים", "Sound effects"),
                    tr("אקולייזר, מגבר וויזואלייזר. חלים על כל תחנה וערוץ שמתנגנים", "Equaliser, booster and visualiser. They apply to every station and channel that plays"),
                    st.fx) { st.fx = it }
            }
            // off: the controls are there, dimmed, so the page shows what the switch brings; a tap says how to turn them on
            Box { Column(if (st.fx) Modifier else Modifier.alpha(.42f).clearAndSetSemantics {}) {
            GroupTitle(tr("אקולייזר", "Equaliser"))
            val keys = Eq.PRESETS.keys.toList()
            WrapSeg(Eq.PRESETS.values.map { if (he) it.first else it.second }, keys.indexOf(st.eqPreset)) { i ->
                st.eqPreset = keys[i]; st.eq = Eq.format(Eq.PRESETS.getValue(keys[i]).third)
            }
            val eq = Eq.parse(st.eq)
            // `.eq { direction: ltr }`: bass on the left in both languages, like any equaliser
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Eq.BANDS.forEachIndexed { i, (f, _, names) ->
                        val name = if (he) names.first else names.second
                        EqBand(eq[i], name, hz(f, he), if (he) "$name, $f הרץ" else "$name, $f Hz") { v ->
                            val n = Eq.parse(st.eq); n[i] = v; st.eq = Eq.format(n); st.eqPreset = ""
                        }
                    }
                }
            }

            GroupTitle(tr("עוצמה וערוצים", "Volume and channels"))
            SetBox {
                RangeRow(tr("מגבר עוצמה", "Volume booster"), tr("עד פי שניים מהעוצמה הרגילה", "Up to twice the normal volume"),
                    st.boost, 0.5f..2f, "${(st.boost * 100).roundToInt()}%") { st.boost = (it * 20).roundToInt() / 20f }
                RowLine()
                val p = st.pan
                RangeRow(tr("איזון ימין ושמאל", "Left and right balance"), "", p, -1f..1f,
                    when { p == 0f -> tr("מרכז", "Centre"); p < 0 -> tr("שמאל", "Left"); else -> tr("ימין", "Right") }, ltr = true) { st.pan = (it * 10).roundToInt() / 10f }
                RowLine()
                SwitchRow(tr("מונו", "Mono"), tr("שני הערוצים מתאחדים, נוח לאוזנייה אחת", "Both channels as one, handy with a single earbud"), st.mono) { st.mono = it }
            }
            }
            if (!st.fx) Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, null, onClickLabel = tr("הפעלת האפקטים", "Turn the effects on")) {
                state.toast(if (he) "קודם מפעילים את \"אפקטים קוליים\" למעלה" else "Turn on \"Sound effects\" above first") }
                .semantics { contentDescription = if (he) "אקולייזר, עוצמה וערוצים. כבוי עד שמפעילים אפקטים קוליים" else "Equaliser, volume and channels. Off until sound effects are on" })
            }
        }
    }
}

/** The background noise as it plays now (the site keeps the choice but does not restart it after a reload, so neither do we). */
fun noiseLabel(he: Boolean) = NoiseEngine.label(NoiseEngine.current, he)

/** fx.js noiseSheet: "רעש רקע מרגיע", the seven choices and a volume of its own. */
fun noiseSheet(state: AppState, he: Boolean): SheetSpec {
    val items = NoiseEngine.KINDS.map { (k, h, e) ->
        val label = if (he) h else e
        SheetItem(label, if (k.isEmpty()) Icon.Close else Icon.Wave, on = NoiseEngine.current == k) {
            NoiseEngine.set(k, state.settings.noiseVol); state.settings.noise = k
            state.toast(if (k.isNotEmpty()) (if (he) "$label מתנגן ברקע" else "$label is playing in the background") else (if (he) "רעש הרקע כובה" else "Background noise is off"))
        }
    }
    return SheetSpec(if (he) "רעש רקע מרגיע" else "Calming background noise", items, extra = {
        var v by remember { mutableFloatStateOf(state.settings.noiseVol) }
        // `.sheet-range`
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (he) "עוצמה" else "Volume", style = T.Body, modifier = Modifier.widthIn(min = 72.dp))
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f).semantics { contentDescription = if (he) "עוצמת רעש הרקע" else "Background noise volume" }) {
                LgSlider(v, { v = it; state.settings.noiseVol = it; NoiseEngine.volume(it) })
            }
        }
    })
}

/** The visualiser under the full player's controls: bars, wave or ring; a tap moves to the next style, which is remembered. */
@Composable
fun Visualizer(state: AppState, radio: Radio, modifier: Modifier = Modifier) {
    val st = state.settings
    if (!st.fx) return
    VizCanvas(st.viz, { val order = listOf("bars", "wave", "ring"); st.viz = order[(order.indexOf(st.viz) + 1) % 3] }, modifier)
}

/** The drawing itself, as fx.js drawViz on its 96px canvas, in the accent colour. */
@Composable
fun VizCanvas(style: String, onTap: () -> Unit, modifier: Modifier = Modifier) {
    var frame by remember { mutableLongStateOf(0L) }
    // draws every frame while sound comes through and while the bars settle, then rests
    LaunchedEffect(Unit) {
        var quiet = 0
        while (true) {
            if (SoundLevels.live()) quiet = 0 else quiet++
            if (quiet < 40) withFrameNanos { frame = it } else kotlinx.coroutines.delay(250)
        }
    }
    val shown = remember { FloatArray(128) }
    val wave = remember { FloatArray(128) { 0.5f } }
    val accent = LG.Accent
    val desc = tr("ויזואלייזר. לחיצה מחליפה את סגנון התצוגה", "Visualiser. Tap to change its style")
    Canvas(modifier.fillMaxWidth().widthIn(max = 420.dp).height(96.dp)
        .press(onTap, desc, RoundedCornerShape(LG.Radius), 0.98f)) {
        frame // redraw every frame
        val live = SoundLevels.live()
        for (i in shown.indices) shown[i] = if (live) SoundLevels.freq[i] else shown[i] * 0.9f
        for (i in wave.indices) wave[i] = if (live) SoundLevels.wave[i] else 0.5f + (wave[i] - 0.5f) * 0.9f
        val w = size.width; val h = size.height
        when (style) {
            "wave" -> {
                val p = Path()
                for (i in wave.indices) { val x = i / 127f * w; val y = wave[i] * h; if (i == 0) p.moveTo(x, y) else p.lineTo(x, y) }
                drawPath(p, accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            "ring" -> {
                val n = 48; val r0 = h * 0.22f
                for (i in 0 until n) {
                    val v = shown[(i * 1.6f).toInt()]
                    val a = i / n.toFloat() * 2 * PI.toFloat(); val r1 = r0 + v * h * 0.26f
                    drawLine(accent, Offset(w / 2 + cos(a) * r0, h / 2 + sin(a) * r0), Offset(w / 2 + cos(a) * r1, h / 2 + sin(a) * r1), 2.5.dp.toPx())
                }
            }
            else -> {
                val n = 48; val bw = w / n
                for (i in 0 until n) {
                    val v = shown[(i * 1.6f).toInt()]
                    val bh = maxOf(2.dp.toPx(), v * h)
                    drawRect(accent.copy(alpha = 0.45f + v * 0.55f), Offset(i * bw + 1.dp.toPx(), h - bh), Size(bw - 2.dp.toPx(), bh))
                }
            }
        }
    }
}

/** Everything the site puts in the full player's `#nowExtra`: the visualiser and the "אקולייזר" and "רעש רקע" pills. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoundTools(state: AppState, radio: Radio) {
    val he = LocalHebrew.current
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Visualizer(state, radio, Modifier.padding(top = 14.dp))
        Spacer(Modifier.height(12.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill(tr("אקולייזר", "Equaliser"), Icon.Sliders, { state.open(Page.Equalizer) }, on = state.settings.fx)
            Pill(if (NoiseEngine.current.isEmpty()) tr("רעש רקע", "Background noise") else noiseLabel(he), Icon.Wave, { state.sheet = noiseSheet(state, he) }, on = NoiseEngine.current.isNotEmpty())
        }
    }
}

