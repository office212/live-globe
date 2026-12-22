package com.office212.liveglobe.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.office212.liveglobe.AppState
import com.office212.liveglobe.data.ImportExport
import com.office212.liveglobe.data.Library
import com.office212.liveglobe.data.Station
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** work that should finish even when its page closes (imports, the health check), as on the site */
private val libScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

// ---------------------------------------------------------------- QR

/** A QR code drawn locally (zxing), error correction M with a 2-cell margin, as the site's vendor/qrcode.js. Null text = too long. */
@Composable
fun QrImage(text: String, modifier: Modifier = Modifier, maxSize: Dp = 280.dp) {
    val m = remember(text) {
        runCatching { QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M, EncodeHintType.MARGIN to 2)) }.getOrNull()
    }
    if (m == null) { Text(tr("הקישור ארוך מדי לקוד QR.", "The link is too long for a QR code."), style = T.Small, modifier = modifier); return }
    Canvas(modifier.widthIn(max = maxSize).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(LG.Radius)).background(Color.White)) {
        val cell = size.width / m.width
        for (y in 0 until m.height) for (x in 0 until m.width) if (m.get(x, y))
            drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
    }
}

// ---------------------------------------------------------------- sharing

/** Android hands text between apps through a buffer of 1 MB: past this length a link goes as a backup file instead */
const val LINK_LIMIT = 200_000

fun shareText(ctx: Context, text: String, title: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_SUBJECT, title)
    try { ctx.startActivity(Intent.createChooser(i, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
}

/** every setting, under the website's keys (W330), so a backup or a transfer link carries the whole setup both ways */
private fun settingsJson(state: AppState) = state.settings.toWeb()
private fun applySettings(state: AppState, d: JSONObject) {
    val s = d.optJSONObject("settings") ?: return
    val saver = state.settings.saver
    state.settings.fromWeb(s)
    if (saver != state.settings.saver) state.saverChanged()
    state.rebuildScene()
}
fun fullBackup(state: AppState): JSONObject = ImportExport.backup(state.library, settingsJson(state))

// ---------------------------------------------------------------- files (Storage Access Framework)

/** Save-as and open-file for the library, as the site's download() and file picker. */
class LibFiles(val export: (ImportExport.Format, List<Station>, String) -> Unit, val pickImport: () -> Unit)

@Composable
fun rememberLibFiles(state: AppState): LibFiles {
    val ctx = LocalContext.current
    val pending = remember { arrayOfNulls<String>(1) }
    fun l(h: String, e: String) = if (state.hebrew) h else e
    val savers = ImportExport.formats.associate { f ->
        f.ext to rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(f.mime)) { uri: Uri? ->
            val text = pending[0]; pending[0] = null
            if (uri != null && text != null) try {
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                state.toast(l("הקובץ נשמר", "File saved"))
            } catch (e: Exception) { state.toast(l("לא הצלחנו לשמור את הקובץ", "Could not save the file")) }
        }
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        libScope.launch {
            val got = withContext(Dispatchers.IO) {
                runCatching {
                    val name = ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                    val text = ctx.contentResolver.openInputStream(uri)?.use { s -> String(s.readBytes(), Charsets.UTF_8) } ?: ""
                    name to text
                }.getOrNull()
            }
            if (got == null) state.toast(l("לא הצלחנו לקרוא את הקובץ", "Could not read the file")) else importAndTell(state, got.second, got.first)
        }
    }
    return remember(savers, opener) {
        LibFiles({ f, items, name ->
            if (items.isEmpty() && f.ext != "json") state.toast(l("אין פריטים לייצא", "Nothing to export"))
            else { pending[0] = ImportExport.export(f.ext, items) { fullBackup(state) }; savers[f.ext]?.launch("${ImportExport.safeName(name)}.${f.ext}") }
        }, { opener.launch(arrayOf("*/*")) })
    }
}

/** the site's import messages */
fun importAndTell(state: AppState, text: String, fileName: String?) {
    val he = state.hebrew
    when (val r = ImportExport.importText(state.library, text, fileName)) {
        is ImportExport.Result.Backup -> { runCatching { applySettings(state, JSONObject(text)) }; state.toast(if (he) "הגיבוי נטען" else "Backup loaded") }
        is ImportExport.Result.Playlist -> state.toast(if (he) "יובאו ${r.n} שידורים לאוסף חדש" else "${r.n} streams imported into a new collection")
        ImportExport.Result.NotOurs -> state.toast(if (he) "הקובץ הזה אינו גיבוי של גלובוס חי" else "This file is not a Live Globe backup")
        ImportExport.Result.Empty -> state.toast(if (he) "לא מצאנו בקובץ שידורים בכתובת https" else "No https streams found in the file")
    }
}

/** "באיזה פורמט לייצא?" */
fun exportSheet(state: AppState, files: LibFiles, items: List<Station>, name: String): SheetSpec {
    val he = state.hebrew
    return SheetSpec(if (he) "באיזה פורמט לייצא?" else "Which format?", ImportExport.formats.map { f ->
        SheetItem(if (he) f.he else f.en, Icon.Share, ".${f.ext}") { files.export(f, items, name) }
    })
}

// ---------------------------------------------------------------- prompts and sheets used by the library and settings

/** "ניגון מכתובת": plays a pasted address without saving it (.m3u8 → TV) */
fun playUrlPrompt(state: AppState, act: Actions) {
    val he = state.hebrew
    state.ask(if (he) "כתובת שידור לניגון מיידי" else "A stream address to play now", "https://…/stream.m3u8") { u ->
        if (!Regex("^https?://\\S+$", RegexOption.IGNORE_CASE).matches(u)) { state.toast(if (he) "הכתובת צריכה להתחיל ב־https://" else "The address must start with https://"); return@ask }
        val tv = Regex("\\.m3u8(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(u)
        val s = Station("c:$u", if (he) "שידור מכתובת" else "Stream from an address", u, emptyList(), "", "", emptyList(), "", 0, null, null, 0, 0, null, Int.MAX_VALUE, kind = if (tv) "tv" else "radio")
        act.play(s, listOf(s))
    }
}

/** "ייבוא מכתובת": an M3U link fetched and imported as a collection */
fun importUrlPrompt(state: AppState) {
    val he = state.hebrew
    state.ask(if (he) "כתובת של פלייליסט M3U או קישור העברה" else "Address of an M3U playlist, or a transfer link", "https://…") { u ->
        // a transfer link made on the website or on another phone, pasted here: Android opens such links in the browser unless told otherwise
        if (handleImportLink(state, u)) return@ask
        if (!Regex("^https?://\\S+$", RegexOption.IGNORE_CASE).matches(u)) { state.toast(if (he) "הכתובת צריכה להתחיל ב־https://" else "The address must start with https://"); return@ask }
        libScope.launch {
            val text = withContext(Dispatchers.IO) { runCatching { ImportExport.fetchText(u) }.getOrNull() }
            if (text == null) state.toast(if (he) "לא הצלחנו לקרוא את הכתובת. אפשר להוריד את הקובץ ולייבא אותו מהמכשיר" else "Could not read that address. Download the file and import it instead")
            else importAndTell(state, text, runCatching { Uri.parse(u).lastPathSegment }.getOrNull())
        }
    }
}

/** "בדיקת תקינות": radio favourites against Radio Browser, moved addresses updated, silent ones dimmed, then a summary sheet */
fun runHealthCheck(state: AppState) {
    val he = state.hebrew
    val favs = state.library.favorites.toList()
    if (ImportExport.checkable(favs).isEmpty()) { state.toast(if (he) "אין במועדפים תחנות רדיו לבדיקה" else "No radio favourites to check"); return }
    state.toast(if (he) "בודקים את המועדפים מול המאגר…" else "Checking favourites against the directory…")
    libScope.launch {
        val h = withContext(Dispatchers.IO) { runCatching { ImportExport.healthCheck(favs) }.getOrNull() }
        if (h == null) { state.toast(if (he) "הבדיקה לא הושלמה. בדקו את החיבור" else "The check did not finish. Check the connection"); return@launch }
        state.library.applyHealth(h.newUrls)
        state.deadNow.removeAll { it in h.alive }; for (d in h.dead) if (d !in state.deadNow) state.deadNow.add(d)
        state.sheet = SheetSpec(if (he) "בדיקת המועדפים הסתיימה" else "Favourites checked", listOfNotNull(
            SheetItem(if (he) "${h.ok} תחנות תקינות" else "${h.ok} working", Icon.Check) {},
            if (h.bad > 0) SheetItem(if (he) "${h.bad} לא משדרות כרגע" else "${h.bad} silent now", Icon.Close, if (he) "סומנו בעמעום" else "dimmed") {} else null,
            if (h.moved > 0) SheetItem(if (he) "${h.moved} כתובות עודכנו" else "${h.moved} addresses updated", Icon.Share) {} else null,
            if (h.gone > 0) SheetItem(if (he) "${h.gone} כבר לא במאגר" else "${h.gone} no longer listed", Icon.Hide) {} else null,
        ))
    }
}

private fun dirSize(f: File): Long = if (f.isFile) f.length() else (f.listFiles()?.sumOf { dirSize(it) } ?: 0L)

/** Empties the cache but keeps its folders: the lists are written into them again, and a missing folder made every country fail until a restart. */
@OptIn(coil.annotation.ExperimentalCoilApi::class)
fun clearCache(ctx: Context) {
    // the image library keeps its own journal, so it clears its folder itself
    val images = runCatching { coil.Coil.imageLoader(ctx).let { it.memoryCache?.clear(); it.diskCache?.clear(); it.diskCache?.directory?.toFile() } }.getOrNull()
    ctx.cacheDir.listFiles()?.filter { images == null || it.absolutePath != images.absolutePath }?.forEach { f ->
        f.walkBottomUp().filter { it.isFile }.forEach { it.delete() }
    }
}

/** "אחסון במכשיר": library and settings size, cache size, "ניקוי המטמון" */
fun storageSheet(state: AppState, ctx: Context): SheetSpec {
    val he = state.hebrew
    val prefs = dirSize(File(ctx.applicationInfo.dataDir, "shared_prefs"))
    val cache = dirSize(ctx.cacheDir)
    return SheetSpec(if (he) "אחסון במכשיר" else "Storage on this phone", listOf(
        SheetItem(if (he) "הספרייה וההגדרות: %.1f ק\"ב".format(prefs / 1024.0) else "Library and settings: %.1f KB".format(prefs / 1024.0), Icon.Info) {},
        SheetItem(if (he) "מטמון האפליקציה: %.1f מ\"ב".format(cache / 1048576.0) else "App cache: %.1f MB".format(cache / 1048576.0), Icon.Info) {},
        SheetItem(if (he) "ניקוי המטמון" else "Clear the cache", Icon.Trash, if (he) "הלוגואים והרשימות יירדו מחדש" else "logos and lists download again", danger = true) {
            clearCache(ctx)
            state.toast(if (he) "המטמון נוקה" else "Cache cleared")
        },
    ))
}

/** The website's library group in Settings (W400), as one sheet: the library page's ⋯ opens it. */
fun libraryMenu(state: AppState, act: Actions, files: LibFiles, ctx: Context): SheetSpec {
    val he = state.hebrew
    fun l(h: String, e: String) = if (he) h else e
    val lib = state.library
    return SheetSpec(l("הספרייה שלי", "My library"), listOf(
        SheetItem(l("הוספת תחנה או ערוץ", "Add a station or channel"), Icon.Plus) { state.open(Page.AddStation()) },
        SheetItem(l("ניגון מכתובת", "Play from an address"), Icon.Play) { playUrlPrompt(state, act) },
        SheetItem(l("ייבוא", "Import"), Icon.Folder, l("גיבוי או M3U", "backup or M3U")) { files.pickImport() },
        SheetItem(l("ייבוא פלייליסט מכתובת", "Import a playlist from an address"), Icon.Share) { importUrlPrompt(state) },
        SheetItem(l("ייצוא", "Export"), Icon.Share, "M3U · PLS · CSV · OPML · JSON") { state.sheet = exportSheet(state, files, lib.favorites.toList(), "live-globe") },
        SheetItem(l("העברה למכשיר אחר", "Move to another device"), Icon.Qr) { state.open(Page.Transfer) },
        SheetItem(l("בדיקת המועדפים", "Check favourites"), Icon.Check) { runHealthCheck(state) },
        SheetItem(l("סטטיסטיקות, דרכון והישגים", "Statistics, passport and badges"), Icon.Chart) { state.open(Page.Stats) },
        SheetItem(l("אחסון", "Storage"), Icon.Info) { state.sheet = storageSheet(state, ctx) },
    ))
}

// ---------------------------------------------------------------- the import link

/**
 * A transfer link opened the app (`…/live-globe/#import=…`, from the website or another phone): asks
 * "לייבא ספרייה עם N פריטים למכשיר הזה?" and merges. Returns false when the address is not an import link.
 */
fun handleImportLink(state: AppState, url: String): Boolean {
    val part = ImportExport.importPart(url) ?: return false
    val he = state.hebrew
    // a library from elsewhere could bring settings that end kids mode
    if (state.settings.kids) { state.toast(if (he) "במצב ילדים אי אפשר לייבא" else "Importing is off in kids mode"); return true }
    val d = runCatching { ImportExport.unpack(part) }.getOrNull()
    if (d == null || d.optString("app") != "live-globe") { state.toast(if (he) "קישור הייבוא פגום" else "The import link is damaged"); return true }
    val n = ImportExport.count(d)
    state.sheet = SheetSpec(if (he) "לייבא ספרייה עם $n פריטים למכשיר הזה?" else "Import a library with $n items to this phone?", listOf(
        SheetItem(if (he) "ייבוא" else "Import", Icon.Check) {
            try { state.library.mergeBackup(d); applySettings(state, d); state.toast(if (he) "הספרייה יובאה" else "Library imported") }
            catch (e: Exception) { state.toast(if (he) "קישור הייבוא פגום" else "The import link is damaged") }
        },
        SheetItem(if (he) "ביטול" else "Cancel", Icon.Close) {},
    ))
    return true
}

/** the transfer link for one collection, as a sheet with the QR inside (the site's "שיתוף" in a collection) */
fun shareCollectionSheet(state: AppState, c: Library.Collection, ctx: Context, copy: (String) -> Unit): SheetSpec {
    val he = state.hebrew
    val link = ImportExport.link(ImportExport.collectionBackup(c))
    fun tooBig() = state.toast(if (he) "האוסף גדול מדי לקישור. אפשר לייצא אותו כקובץ M3U" else "The collection is too big for a link. Export it as an M3U file")
    return SheetSpec(if (he) "שיתוף האוסף \"${c.name}\"" else "Share \"${c.name}\"", listOf(
        SheetItem(if (he) "שיתוף הקישור" else "Share the link", Icon.Share) { if (link.length > LINK_LIMIT) tooBig() else shareText(ctx, link, c.name) },
        SheetItem(if (he) "העתקה" else "Copy", Icon.Check) { if (link.length > LINK_LIMIT) { tooBig(); return@SheetItem }; copy(link); state.toast(if (he) "הקישור הועתק" else "Link copied") },
    ), extra = {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            if (link.length < ImportExport.QR_LIMIT) QrImage(link, maxSize = 220.dp)
            else Text(tr("האוסף גדול מדי לקוד QR, אבל הקישור עובד.", "Too big for a QR code, but the link works."), style = T.Small)
        }
    })
}

// ---------------------------------------------------------------- the transfer page

@Composable
fun TransferScreen(state: AppState, act: Actions, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val files = rememberLibFiles(state)
    val lib = state.library
    val link = remember(lib.favorites.toList(), lib.collections.toList(), lib.custom.toList(), lib.pins.toList()) { ImportExport.link(fullBackup(state)) }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(tr("העברה למכשיר אחר", "Move to another device"), onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = LG.Gutter)) {
            Text(tr("פתחו את הקישור במכשיר השני והכול יעבור: מועדפים, אוספים, תחנות שהוספתם והגדרות. המידע נמצא בתוך הקישור עצמו ולא נשמר בשום שרת.",
                "Open the link on the other device and everything moves: favourites, collections, your own stations and settings. The data is inside the link itself and is not kept on any server."), style = T.Body.copy(color = LG.Muted))
            Spacer(Modifier.height(6.dp))
            Text(tr("${lib.favorites.size} מועדפים · ${lib.collections.size} אוספים · ${lib.custom.size} תחנות שהוספתם", "${lib.favorites.size} favourites · ${lib.collections.size} collections · ${lib.custom.size} own stations"), style = T.Sub)
            Spacer(Modifier.height(14.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val tooLong = link.length > LINK_LIMIT
                fun useFile() = state.toast(if (state.hebrew) "הספרייה גדולה מדי לקישור. אפשר להעביר אותה בקובץ גיבוי" else "The library is too big for a link. Move it with a backup file")
                Pill(tr("שיתוף הקישור", "Share the link"), Icon.Share, { if (tooLong) useFile() else shareText(ctx, link, if (state.hebrew) "הספרייה שלי בגלובוס חי" else "My Live Globe library") })
                Pill(tr("העתקה", "Copy"), Icon.Check, { if (tooLong) useFile() else { clip.setText(AnnotatedString(link)); state.toast(if (state.hebrew) "הקישור הועתק" else "Link copied") } })
                Pill(tr("קיבלתי קישור", "I have a link"), Icon.Folder, { importUrlPrompt(state) })
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (link.length < ImportExport.QR_LIMIT) QrImage(link)
                else Text(tr("הספרייה גדולה מדי לקוד QR, אבל הקישור עובד.", "The library is too big for a QR code, but the link works."), style = T.Body.copy(color = LG.Muted), textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(26.dp))
            Text(tr("גיבוי לקובץ", "Backup to a file"), style = T.RowHead)
            Spacer(Modifier.height(4.dp))
            Text(tr("קובץ JSON שאפשר לטעון כאן או באתר. אפשר גם לייבא פלייליסט M3U כאוסף חדש.", "A JSON file you can load here or on the website. An M3U playlist can also be imported as a new collection."), style = T.Sub)
            Spacer(Modifier.height(10.dp))
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(tr("שמירת גיבוי", "Save a backup"), Icon.Share, { files.export(ImportExport.formats.last(), emptyList(), "live-globe") })
                Pill(tr("ייבוא מקובץ", "Import a file"), Icon.Folder, { files.pickImport() })
                Pill(tr("ייבוא מכתובת", "Import from an address"), Icon.Share, { importUrlPrompt(state) })
                Pill(tr("ייצוא", "Export"), Icon.Share, { state.sheet = exportSheet(state, files, lib.favorites.toList(), "live-globe") })
            }
            Spacer(Modifier.height(28.dp + LocalFloatPad.current))
        }
    }
}
