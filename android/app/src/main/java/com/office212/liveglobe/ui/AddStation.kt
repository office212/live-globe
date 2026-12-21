package com.office212.liveglobe.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.ImportExport
import com.office212.liveglobe.data.Station
import com.office212.liveglobe.playback.Radio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** one row of a settings-style form: a muted label over a bare text field */
@Composable
private fun FormRow(label: String, value: String, onChange: (String) -> Unit, hint: String, ltr: Boolean = false, max: Int = 400) {
    Column(Modifier.fillMaxWidth().background(LG.Surface).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(label, style = T.Sub)
        Spacer(Modifier.height(4.dp))
        val field: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth()) {
                if (value.isEmpty()) Text(hint, style = T.Body.copy(color = LG.Muted.copy(alpha = .75f)), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicTextField(value, { onChange(it.take(max)) }, singleLine = true, cursorBrush = SolidColor(LG.Accent),
                    textStyle = T.Body.copy(textDirection = if (ltr) TextDirection.Ltr else TextDirection.Content),
                    keyboardOptions = KeyboardOptions(keyboardType = if (ltr) KeyboardType.Uri else KeyboardType.Text), modifier = Modifier.fillMaxWidth().semantics { if (value.isEmpty()) contentDescription = label })
            }
        }
        if (ltr) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { field() } else field()
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(LG.Line))
}

/**
 * "הוספת תחנה" / "עריכת תחנה" (library.js editCustom): name (≤60), stream address, logo, country or none, radio or TV,
 * "בדיקת השידור", and "שמירה" which plays a new station and adds it to "התחנות שלי" on the home page.
 */
@Composable
fun AddStationScreen(state: AppState, radio: Radio, act: Actions, edit: Station?, onBack: () -> Unit) {
    val he = LocalHebrew.current
    fun l(h: String, e: String) = if (he) h else e
    val scope = rememberCoroutineScope()
    var name by remember(edit) { mutableStateOf(edit?.name ?: "") }
    var url by remember(edit) { mutableStateOf(edit?.url ?: "") }
    var logo by remember(edit) { mutableStateOf(edit?.logo ?: "") }
    var cc by remember(edit) { mutableStateOf(edit?.cc ?: "") }
    var tv by remember(edit) { mutableStateOf(edit?.isTv ?: false) }
    var testing by remember { mutableStateOf(false) }
    val okUrl = { u: String -> Regex("^https?://\\S+$", RegexOption.IGNORE_CASE).matches(u) }

    fun pickCountry() {
        val col = java.text.Collator.getInstance(if (he) java.util.Locale("iw") else java.util.Locale.ENGLISH)
        val all = state.catalog.countries.sortedWith { a, b -> col.compare(a.name(he), b.name(he)) }
        state.sheet = SheetSpec(l("מדינה", "Country"), listOf(SheetItem(l("בלי מדינה", "No country"), Icon.Close, on = cc.isEmpty()) { cc = "" }) +
            all.map { c -> SheetItem(c.name(he), Icon.Globe, c.a2, on = c.a2 == cc) { cc = c.a2 } })
    }
    fun test() {
        val u = url.trim()
        if (!okUrl(u)) { state.toast(l("הכתובת צריכה להתחיל ב־https://", "The address must start with https://")); return }
        state.toast(l("בודקים…", "Checking…")); testing = true
        scope.launch {
            val r = withContext(Dispatchers.IO) { ImportExport.probe(u) }
            testing = false
            state.toast(when (r) {
                ImportExport.Probe.OK -> l("השידור עונה ונראה תקין", "The stream answers and looks fine")
                ImportExport.Probe.NOT_STREAM -> l("הכתובת עונה, אבל לא נראית כמו שידור", "The address answers, but does not look like a stream")
                ImportExport.Probe.TIMEOUT -> l("השידור לא ענה בזמן", "The stream did not answer in time")
                ImportExport.Probe.DEAD -> l("השידור לא עלה. בדקו את הכתובת", "The stream did not start. Check the address")
                ImportExport.Probe.UNKNOWN -> l("לא הצלחנו לבדוק מכאן. ייתכן שהשידור עדיין ינגן", "Could not check from here. It may still play")
            })
        }
    }
    fun save() {
        val u = url.trim(); val n = name.trim()
        if (n.isEmpty()) { state.toast(l("צריך לתת לתחנה שם", "Give the station a name")); return }
        if (!okUrl(u)) { state.toast(l("הכתובת צריכה להתחיל ב־https://", "The address must start with https://")); return }
        val lg = logo.trim().takeIf { it.startsWith("https://", true) } ?: ""
        val next = Station("c:$u", n.take(60), u, emptyList(), lg, cc, emptyList(), "", 0, null, null, 0, 0, null, Int.MAX_VALUE, kind = if (tv) "tv" else "radio")
        val lib = state.library
        if (edit != null && edit.id != next.id) lib.deleteCustom(edit)
        lib.saveCustom(next)
        state.toast(if (edit != null) l("התחנה עודכנה", "Station updated") else l("נוסף לתחנות שלי", "Added to my stations"))
        onBack()
        if (edit == null) act.play(next, lib.custom.toList())
    }

    Column(Modifier.fillMaxSize()) {
        OverlayHead(if (edit != null) l("עריכת תחנה", "Edit station") else l("הוספת תחנה", "Add a station"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = LG.Gutter, vertical = 8.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(1.dp, LG.Line, RoundedCornerShape(10.dp))) {
                FormRow(l("שם", "Name"), name, { name = it }, l("שם התחנה", "Station name"), max = 60)
                FormRow(l("כתובת השידור", "Stream address"), url, { url = it.trim() }, "https://…", ltr = true)
                FormRow(l("לוגו (לא חובה)", "Logo (optional)"), logo, { logo = it.trim() }, "https://…/logo.png", ltr = true)
                Row(Modifier.fillMaxWidth().background(LG.Surface).press(::pickCountry, l("מדינה", "Country"), RoundedCornerShape(0.dp), .99f).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(l("מדינה", "Country"), style = T.Sub)
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (cc.isNotEmpty()) { Flag(cc, 20.dp); Spacer(Modifier.width(8.dp)) }
                            Text(state.catalog.byA2[cc]?.name(he) ?: l("בלי מדינה", "No country"), style = T.Body)
                        }
                    }
                    Ico(LibIcon.Open, LG.Muted, 20.dp, mirrorInLtr = true)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(LG.Line))
                Row(Modifier.fillMaxWidth().background(LG.Surface).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(l("סוג", "Kind"), style = T.Name, modifier = Modifier.weight(1f))
                    Seg(listOf(l("רדיו", "Radio"), l("טלוויזיה", "TV")), if (tv) 1 else 0) { tv = it == 1 }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(l("כתובת של קובץ m3u8 מתאימה גם לרדיו וגם לטלוויזיה. האפליקציה מנגנת גם http, אבל באתר יעבדו רק כתובות https.",
                "An m3u8 address works for both radio and TV. The app plays http too, but only https addresses work on the website."), style = T.Sub)
            Spacer(Modifier.height(16.dp))
            @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn(l("שמירה", "Save"), ::save, icon = Icon.Check)
                Btn(if (testing) l("בודקים…", "Checking…") else l("בדיקת השידור", "Test the stream"), ::test, primary = false)
            }
            if (edit != null) {
                Spacer(Modifier.height(22.dp))
                Text(l("מחיקת התחנה", "Delete the station"), style = T.Name.copy(color = LG.OnAir), modifier = Modifier.press({
                    state.confirm(l("למחוק את ${edit.name}?", "Delete ${edit.name}?"), l("מחיקה", "Delete")) { state.library.deleteCustom(edit); onBack() }
                }).padding(vertical = 8.dp))
            }
            Spacer(Modifier.height(24.dp + LocalFloatPad.current))
        }
    }
}
