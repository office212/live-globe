package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.AppState

/** The site's range input: a round amber thumb on a thin track. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LgSlider(value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float> = 0f..1f, modifier: Modifier = Modifier) {
    Slider(value, onChange, modifier, valueRange = range,
        thumb = { Box(Modifier.size(20.dp).background(LG.Accent, CircleShape)) },
        track = { st ->
            val frac = ((st.value - st.valueRange.start) / (st.valueRange.endInclusive - st.valueRange.start)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(4.dp).background(LG.Line, CircleShape)) {
                Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(LG.Accent, CircleShape))
            }
        })
}

fun sleepLabel(state: AppState, he: Boolean): String {
    if (state.sleepUntil == 0L) return ""
    val m = maxOf(1, Math.ceil((state.sleepUntil - System.currentTimeMillis()) / 60000.0).toInt())
    return if (he) "כיבוי בעוד $m ד׳" else "Stops in $m min"
}

/** Sleep timer, as app.js sleepSheet: 15–120 minutes, until the end of the hour, or any number of minutes. */
fun sleepSheet(state: AppState, he: Boolean): SheetSpec {
    fun l(h: String, e: String) = if (he) h else e
    val items = ArrayList<SheetItem>()
    if (state.sleepUntil > 0) items += SheetItem(l("ביטול הטיימר", "Cancel the timer"), Icon.Close, sleepLabel(state, he)) { state.setSleep(0.0, he) }
    for (m in listOf(15, 30, 45, 60, 90, 120)) items += SheetItem(l("בעוד $m דקות", "In $m minutes"), Icon.Moon) { state.setSleep(m.toDouble(), he) }
    items += SheetItem(l("עד סוף השעה", "Until the end of the hour"), Icon.Clock) {
        val c = java.util.Calendar.getInstance(); state.setSleep(60 - c.get(java.util.Calendar.MINUTE) - c.get(java.util.Calendar.SECOND) / 60.0, he)
    }
    return SheetSpec(l("עצירת הניגון", "Stop playing"), items, extra = {
        var v by remember { mutableStateOf("") }
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).heightIn(min = 44.dp).background(LG.Surface, androidx.compose.foundation.shape.RoundedCornerShape(LG.Radius)).padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                if (v.isEmpty()) Text(l("מספר דקות אחר, למשל 25", "Other minutes, e.g. 25"), style = T.Body.copy(color = LG.Muted))
                BasicTextField(v, { t -> v = t.filter { it.isDigit() }.take(3) }, singleLine = true, textStyle = T.Body, cursorBrush = SolidColor(LG.Accent),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth().semantics { if (v.isEmpty()) contentDescription = l("מספר דקות אחר", "Other minutes") })
            }
            Spacer(Modifier.width(8.dp))
            Btn(l("הפעלה", "Set"), { v.toIntOrNull()?.takeIf { it > 0 }?.let { state.setSleep(minOf(it, 720).toDouble(), he); state.sheet = null } })
        }
    })
}
