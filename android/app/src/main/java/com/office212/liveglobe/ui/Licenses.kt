package com.office212.liveglobe.ui

import android.content.res.AssetManager
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.office212.liveglobe.AppState
import kotlinx.coroutines.delay

/**
 * Something in the app that comes with a licence: its name, what it does here (Hebrew, English), the licence, and the file with its whole text.
 * [notice] says whose it is where that text does not. [maven] is how a library's name begins in the build, so LicensesTest can tell when one is missing here.
 */
class Part(val name: String, val does: Pair<String, String>, val licence: String, val file: String, val notice: String = "", val maven: String = "", val nameHe: String = name, val licenceHe: String = licence)

/** Everything in the app that other people made. A new library, picture, font or table gets its line here. */
object Licenses {
    /** What the Apache projects ask to be shown where their code went on into others. */
    private fun apache(project: String, years: String) = "\n$project\nCopyright $years The Apache Software Foundation\nThis product includes software developed at The Apache Software Foundation (http://www.apache.org/)."
    private fun lib(name: String, maven: String, he: String, en: String, vararg whose: String) = Part(name, he to en, "Apache 2.0", "apache-2.0", whose.joinToString("\n"), maven)

    val groups: List<Pair<Pair<String, String>, List<Part>>> = listOf(
        ("האפליקציה" to "The app") to listOf(
            Part("Live Globe", "הקוד של האפליקציה ושל האתר" to "The code of the app and the website", "MIT", "live-globe", nameHe = "גלובוס חי")),
        ("ספריות קוד" to "Code libraries") to listOf(
            lib("AndroidX, Jetpack Compose", "androidx.", "המסכים והבסיס של האפליקציה", "The screens and the foundations of the app",
                "Copyright 2006-2024 The Android Open Source Project", "Copyright 2016-2020 JetBrains s.r.o.", "Copyright 2014 Google Inc. (FlatBuffers)", "Parts adapted from fast_float and fast_double_parser"),
            lib("Media3 ExoPlayer", "androidx.media3:", "ניגון הרדיו והטלוויזיה", "Playing radio and TV",
                "Copyright 2014-2024 The Android Open Source Project", "Copyright 2010 Bill Cox, Sonic Library", "Copyright 2011 Google Inc. (Roboto, the digits)"),
            lib("Kotlin", "org.jetbrains.kotlin: org.jetbrains:annotations", "השפה שבה האפליקציה כתובה", "The language the app is written in",
                "Copyright 2010-2024 JetBrains s.r.o. and Kotlin Programming Language contributors", "Copyright 2007 Google Inc. (GWT)", "Copyright 2011 The Guava Authors"),
            lib("kotlinx.coroutines", "org.jetbrains.kotlinx:kotlinx-coroutines", "עבודה ברקע", "Work in the background", "Copyright 2016-2023 JetBrains s.r.o."),
            lib("Coil", "io.coil-kt:", "טעינת לוגואים ותמונות", "Loading logos and pictures", "Copyright 2024 Coil Contributors", "Copyright 2011 The Android Open Source Project"),
            lib("OkHttp", "com.squareup.okhttp3:", "הורדת לוגואים ותמונות", "Downloading logos and pictures",
                "Copyright 2012-2020 Square, Inc.", "Copyright 2010-2012 The Android Open Source Project", "Copyright 2013 Twitter, Inc.", apache("Apache Harmony", "2006, 2010")),
            // first, word for word, what OkHttp says about the list it carries
            Part("Public Suffix List", "סיומות של כתובות אתרים, בתוך OkHttp" to "Website address endings, inside OkHttp", "MPL 2.0", "mpl-2.0",
                "Note that publicsuffixes.gz is compiled from The Public Suffix List:\nhttps://publicsuffix.org/list/public_suffix_list.dat\n\n" +
                    "It is subject to the terms of the Mozilla Public License, v. 2.0:\nhttps://mozilla.org/MPL/2.0/\n\n" +
                    "The copy in the app is older than today's list. Older versions are in the history at\nhttps://github.com/publicsuffix/list"),
            lib("Okio", "com.squareup.okio:", "קריאה וכתיבה של נתונים", "Reading and writing data", "Copyright 2014-2024 Square, Inc.", apache("Apache Harmony", "2006, 2010"),
                "Portions of Apache Harmony were originally developed by Intel Corporation and are licensed to the Apache Software Foundation under the \"Software Grant and Corporate Contribution License Agreement\" " +
                    "and for which the following copyright notices apply", "(C) Copyright 2005 Intel Corporation", "(C) Copyright 2005-2006 Intel Corporation", "(C) Copyright 2006 Intel Corporation"),
            lib("AndroidSVG", "com.caverock:androidsvg", "ציור הדגלים", "Drawing the flags", "Copyright 2013-2018 Paul LeBeau, Cave Rock Software Ltd.", apache("Apache Batik", "1999-2007")),
            lib("Accompanist", "com.google.accompanist:", "הצגת תמונות", "Showing pictures", "Copyright 2021 The Android Open Source Project"),
            lib("Guava", "com.google.guava:", "כלי עזר של הנגן", "Helpers of the player", "Copyright 2005-2024 The Guava Authors", "Copyright 2011 Google Inc."),
            lib("ZXing", "com.google.zxing:", "ציור קודי QR", "Drawing QR codes", "Copyright 2007-2022 ZXing authors", "Copyright 2006-2007 Jeremias Maerki")),
        ("תמונות, מפות ונתונים" to "Pictures, maps and data") to listOf(
            // the credits as NASA words them; its pictures have no licence, and the text behind this line is what NASA says about using them
            Part("NASA Blue Marble, Black Marble", "כדור הארץ ביום ובלילה" to "The earth by day and by night", "NASA guidelines", "nasa",
                "Blue Marble: Next Generation was produced by Reto Stöckli, NASA Earth Observatory (NASA Goddard Space Flight Center).\n\n" +
                    "Black Marble 2016: NASA Earth Observatory images by Joshua Stevens, using Suomi NPP VIIRS data from Miguel Román, NASA GSFC.\n\n" +
                    "Below is the beginning of NASA's guidelines. The whole text, with the rules for commercial use:\nhttps://www.nasa.gov/nasa-brand-center/images-and-media/", licenceHe = "הנחיות NASA"),
            Part("three-globe", "הקבצים של תמונת כדור הארץ ביום ושל מפת הים והיבשה" to "The files of the daytime earth picture and of the map of sea and land", "MIT", "three-globe"),
            Part("world-atlas, Natural Earth", "גבולות המדינות" to "The borders of the countries", "ISC", "world-atlas",
                "Made with Natural Earth. Free vector and raster map data @ naturalearthdata.com.\n\nThe map data is in the public domain. The licence here is that of world-atlas, which packs it."),
            Part("country-flag-icons", "הדגלים" to "The flags", "MIT", "country-flag-icons"),
            // the table of countries in data/catalog.json; each of its columns is the same as in one of these four
            Part("world-countries", "נתוני המדינות: בירה, מטבע, שפות, קידומת, מיקום ושכנות" to "Facts about the countries: capital, currency, languages, dialling code, position and neighbours", "ODbL 1.0", "world-countries",
                "Contains information from mledoze/countries (https://github.com/mledoze/countries), which is made available here under the Open Database License (ODbL): https://opendatacommons.org/licenses/odbl/1.0/\n\n" +
                    "The table as the app uses it:\nhttps://github.com/office212/live-globe/blob/main/data/catalog.json"),
            Part("i18n-iso-countries", "שמות המדינות" to "The names of the countries", "MIT", "i18n-iso-countries"),
            Part("countries-and-timezones", "אזורי הזמן של המדינות" to "The time zones of the countries", "MIT", "countries-and-timezones"),
            Part("countries-list", "היבשת של כל מדינה" to "The continent of each country", "MIT", "countries-list"),
            Part("Feather", "סמל ההגדרות" to "The settings icon", "MIT", "feather")),
        ("גופנים" to "Fonts") to listOf(
            Part("Heebo", "הגופן של הטקסטים" to "The font of the text", "OFL 1.1", "heebo"),
            Part("Karantina", "הגופן של הכותרות" to "The font of the titles", "OFL 1.1", "karantina")))

    val all = groups.flatMap { it.second }

    fun text(assets: AssetManager, p: Part) = flow(assets.open("licenses/${p.file}.txt").bufferedReader().use { it.readText() })

    /**
     * A licence is typed for a page 80 letters wide. Here its lines flow to the width of the screen: each runs on into the next,
     * unless it ended early, as a heading or an address does. What our copy says about itself, above a line of 78 dashes, is left out,
     * and so are the stars, dashes and number signs that only draw the page.
     */
    fun flow(text: String): List<String> = text.substringAfterLast("-".repeat(78)).split(Regex("\n[ \t*]*\n")).mapNotNull { p ->
        val lines = p.lines().map { it.trim().removeSurrounding("*").trimStart('#').trim() }.filter { it.isNotEmpty() && !it.matches(Regex("[-=*]+")) }
        lines.zipWithNext().fold(lines.firstOrNull()) { s, (a, b) -> s + (if (a.length + 1 + b.substringBefore(' ').length > 60) " " else "\n") + b }
    }
}

private fun l(he: Boolean, t: Pair<String, String>) = if (he) t.first else t.second

/** Open-source licences: everything in the app that other people made, and what it does here. A row opens the licence itself. */
@Composable
fun LicensesScreen(state: AppState, onBack: () -> Unit) {
    val he = LocalHebrew.current
    Column(Modifier.fillMaxSize()) {
        OverlayHead(l(he, "רישיונות קוד פתוח" to "Open-source licences"), onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 30.dp + LocalFloatPad.current)) {
            item { Text(l(he, "האפליקציה נבנתה בעזרת הקוד, התמונות, הנתונים והגופנים שכאן. לחיצה על שורה פותחת את הרישיון המלא, באנגלית." to
                "The app is built with the code, pictures, data and fonts listed here. Tap a row for its full licence."), style = T.Small, modifier = Modifier.padding(start = LG.Gutter, top = LG.Gutter, end = LG.Gutter)) }
            items(Licenses.groups) { (title, parts) -> Group(l(he, title)) { for (p in parts) {
                val name = if (he) p.nameHe else p.name; val licence = if (he) p.licenceHe else p.licence
                SRow(name, l(he, p.does), { Text(licence, style = T.Chip.copy(color = LG.Accent)) }, "$name, ${l(he, p.does)}, $licence") { state.open(Page.License(p.name)) }
            } } }
        }
    }
}

/** One licence: what it covers, whose it is, and the whole text as published (of NASA's guidelines, the beginning), in English and left to right in both languages. */
@Composable
fun LicenseScreen(name: String, onBack: () -> Unit) {
    val he = LocalHebrew.current
    val assets = LocalContext.current.assets
    val part = remember(name) { Licenses.all.first { it.name == name } }
    val text = remember(name) { Licenses.text(assets, part) }
    // the arrows of a remote or a keyboard read on: every paragraph takes the focus, and a page opened by a key starts at its first line
    val first = remember { FocusRequester() }
    val keys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    LaunchedEffect(Unit) { if (keys) { delay(250); runCatching { first.requestFocus() } } }
    Column(Modifier.fillMaxSize()) {
        OverlayHead(if (he) part.nameHe else part.name, onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = LG.Gutter, top = LG.Gutter, end = LG.Gutter, bottom = 30.dp + LocalFloatPad.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // the licence first: next to a Latin name at the end of a Hebrew line the two would run together
            item { Text((if (he) part.licenceHe else part.licence) + " · " + l(he, part.does), style = T.Small, modifier = Modifier.focusRequester(first).focusable()) }
            if (part.notice.isNotEmpty()) item { English(part.notice, T.Body) }
            items(text) { English(it, T.Small) }
        }
    }
}

@Composable
private fun English(t: String, style: TextStyle) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Text(t, style = style, modifier = Modifier.fillMaxWidth().focusable()) }
