package com.office212.liveglobe

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.office212.liveglobe.globe.Geo
import com.office212.liveglobe.playback.Radio
import com.office212.liveglobe.ui.*
import kotlinx.coroutines.MainScope
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** "רישיונות קוד פתוח": nothing in the app is missing from the list, every licence is there word for word, and the way there and back works. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi", application = android.app.Application::class)
class LicensesTest {
    @get:Rule(order = -1) val notices = StateNotices()
    @get:Rule val compose = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private lateinit var state: AppState
    private lateinit var modes: InputModeManager

    @After fun look() { LG.palette = Palettes.night; LG.accentColor = androidx.compose.ui.graphics.Color(0xFFFFB547) }

    private fun show(he: Boolean, page: Page, font: Float = 1f) {
        state = AppState(ctx, MainScope(), Geo.load(ctx.assets)); state.homeOverride = "IL"; state.hebrew = he; state.focus = state.home
        state.radio.fake = { throw java.io.IOException("no directory here") } // its numbers, if they came in time, would push the button of the about page off the screen
        state.open(page)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            modes = LocalInputModeManager.current
            CompositionLocalProvider(LocalHebrew provides he, LocalLayoutDirection provides if (he) LayoutDirection.Rtl else LayoutDirection.Ltr, LocalDensity provides Density(LocalDensity.current.density, font)) {
                androidx.compose.material3.MaterialTheme { MainScreen(state, Radio(ctx), null, "", Actions({}, {}, {}, {}, {}, {}, {})) }
            }
        }
        settle()
    }
    /** What the test itself changed in the app's state is noticed first; only then the clock moves. */
    private fun settle() { compose.waitForIdle(); compose.mainClock.advanceTimeBy(1000); compose.waitForIdle() }

    // ---------------------------------------------------------------- the list

    /** The build names what it packs (app/build.gradle.kts). A new library without a line on the page stops here: give it one in Licenses.kt. */
    @Test fun everyLibraryInTheAppIsOnTheList() {
        val libraries = System.getProperty("app.libraries").orEmpty().split(',').filter { it.isNotEmpty() }
        assertTrue("the build's list did not arrive: $libraries", libraries.size > 50)
        val parts = Licenses.all.flatMap { p -> p.maven.split(' ').filter { it.isNotEmpty() }.map { it to p.name } }
        // the longest match wins: Media3 is an androidx library with a line of its own
        val owner = libraries.associateWith { lib -> parts.filter { lib.startsWith(it.first) }.maxByOrNull { it.first.length }?.second }
        assertEquals("no line in Licenses.kt", emptyList<String>(), owner.filterValues { it == null }.keys.toList())
        assertEquals("a line for a library that is no longer in the app", emptyList<String>(), Licenses.all.filter { it.maven.isNotEmpty() && it.name !in owner.values }.map { it.name })
    }

    @Test fun everyLicenceIsThereWordForWord() {
        val says = mapOf("Apache 2.0" to "Apache License Version 2.0, January 2004", "MPL 2.0" to "Mozilla Public License Version 2.0", "MIT" to "Permission is hereby granted, free of charge, to any person obtaining a copy of this software",
            "ISC" to "Permission to use, copy, modify, and/or distribute this software for any purpose with or without fee is hereby granted", "OFL 1.1" to "SIL OPEN FONT LICENSE Version 1.1 - 26 February 2007",
            "ODbL 1.0" to "ODC Open Database License (ODbL)", "NASA guidelines" to "NASA should be acknowledged as the source of the material.")
        fun words(s: String) = s.split(Regex("\\s+")).filter { it.isNotEmpty() && !it.matches(Regex("[-=*#]+")) }
        for (p in Licenses.all) {
            val file = ctx.assets.open("licenses/${p.file}.txt").bufferedReader().use { it.readText() }; val shown = Licenses.text(ctx.assets, p)
            assertEquals(p.name, words(file.substringAfterLast("-".repeat(78))), words(shown.joinToString("\n")))
            assertTrue("${p.name}: the text is not ${p.licence}", words(says.getValue(p.licence)).joinToString(" ") in words(shown.joinToString(" ")).joinToString(" "))
            assertTrue("${p.name}: whose is it?", "Copyright" in p.notice || shown.take(3).any { it.startsWith("Copyright") } || p.licence in listOf("MPL 2.0", "ODbL 1.0", "NASA guidelines") && p.notice.isNotEmpty())
            // what still breaks inside a paragraph is a heading over its text, never a sentence
            for (t in shown) for (line in t.lines().dropLast(1)) assertTrue("${p.name} breaks after \"$line\"", line.length < 45)
        }
        assertEquals("a text that no line opens", Licenses.all.map { it.file + ".txt" }.toSortedSet().toList(), ctx.assets.list("licenses")!!.sorted())
        assertEquals("names are the pages' addresses", Licenses.all.size, Licenses.all.map { it.name }.toSet().size)
    }

    /** OkHttp carries the list of website endings with a notice of its own; ours opens with it, word for word. */
    @Test fun theNoticeInsideOkHttpIsShown() {
        val theirs = javaClass.classLoader!!.getResource("okhttp3/internal/publicsuffix/NOTICE")!!.readText().trim()
        assertEquals(theirs, Licenses.all.first { it.licence == "MPL 2.0" }.notice.take(theirs.length))
    }

    // ---------------------------------------------------------------- the pages

    private fun thereAndBack(he: Boolean, title: String, row: String, back: String) {
        show(he, Page.About)
        compose.onNodeWithText(title).performClick(); settle()
        assertEquals(listOf(Page.About, Page.Licenses), state.pages.toList())
        compose.onNodeWithContentDescription(row).performClick(); settle()
        assertEquals(Page.License("Media3 ExoPlayer"), state.pages.last())
        compose.onNodeWithText("Copyright 2010 Bill Cox, Sonic Library", substring = true).assertIsDisplayed(); compose.onNodeWithText("Apache License\nVersion 2.0", substring = true).assertIsDisplayed()
        // English from the left edge, whichever way the page runs
        val text = compose.onNodeWithText("\"License\" shall mean", substring = true).fetchSemanticsNode(); val res = ArrayList<TextLayoutResult>()
        text.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(res)
        assertEquals(0f, res[0].getLineLeft(res[0].lineCount - 1), 1f); assertEquals(LayoutDirection.Ltr, res[0].layoutInput.layoutDirection)
        compose.onNodeWithContentDescription(back).performClick(); settle(); compose.onNodeWithContentDescription(row).assertIsDisplayed()
        compose.onNodeWithContentDescription(back).performClick(); settle(); assertEquals(listOf<Page>(Page.About), state.pages.toList())
    }
    @Test fun thereAndBackInHebrew() = thereAndBack(true, "רישיונות קוד פתוח", "Media3 ExoPlayer, ניגון הרדיו והטלוויזיה, Apache 2.0", "חזרה")
    @Test fun thereAndBackInEnglish() = thereAndBack(false, "Open-source licences", "Media3 ExoPlayer, Playing radio and TV, Apache 2.0", "Back")

    /** The settings and the command palette lead there too. */
    @Test fun theOtherWaysIn() {
        show(true, Page.Settings)
        // a page is measured only when the clock moves, so the list is turned group by group until the row is there
        fun row() = compose.onAllNodesWithContentDescription("רישיונות קוד פתוח")
        var group = 0
        while (row().fetchSemanticsNodes().isEmpty()) { compose.onNode(hasScrollToIndexAction()).performSemanticsAction(SemanticsActions.ScrollToIndex) { it(group++) }; settle() }
        row()[0].performSemanticsAction(SemanticsActions.OnClick); settle(); assertEquals(listOf(Page.Settings, Page.Licenses), state.pages.toList())
        state.pages.clear(); state.open(Page.Palette); settle()
        compose.onNode(hasSetTextAction()).performTextReplacement("רישיונ"); settle(); compose.onNode(hasSetTextAction()).performImeAction(); settle()
        assertEquals(listOf<Page>(Page.Licenses), state.pages.toList())
    }

    /** With a remote or a keyboard: a licence that a key opened is read on with the arrow, from its first line to its last. */
    @OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
    @Test fun theArrowReadsOn() {
        fun press(key: Key) { compose.onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }; settle() }
        show(true, Page.Licenses); compose.runOnUiThread { modes.requestInputMode(InputMode.Keyboard) }; settle()
        compose.onNodeWithContentDescription("AndroidX, Jetpack Compose", substring = true).requestFocus(); settle(); press(Key.Enter)
        assertEquals(Page.License("AndroidX, Jetpack Compose"), state.pages.last())
        compose.onNodeWithText("Apache 2.0 · המסכים והבסיס של האפליקציה").assertIsFocused()
        val last = Licenses.text(ctx.assets, Licenses.all.first { it.name == "AndroidX, Jetpack Compose" }).last(); var presses = 0
        while (compose.onAllNodes(hasText(last) and isFocused()).fetchSemanticsNodes().isEmpty()) { assertTrue("the arrow does not reach the end of the licence", presses++ < 60); press(Key.DirectionDown) }
        compose.onNodeWithText(last).assertIsDisplayed()
    }

    /** The whole list at once on a very tall screen, narrow and with large letters: every row is there, and no word is broken where a line ends. */
    private fun wholeList(he: Boolean, light: Boolean, name: String) {
        if (light) { LG.palette = Palettes.light; LG.accentColor = androidx.compose.ui.graphics.Color(0xFFA85800) }
        show(he, Page.Licenses, 1.3f)
        for (p in Licenses.all) compose.onNodeWithText(if (he) p.nameHe else p.name).assertIsDisplayed()
        for (n in compose.onAllNodes(SemanticsMatcher("has text") { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text) != null }, useUnmergedTree = true).fetchSemanticsNodes()) {
            val res = ArrayList<TextLayoutResult>(); n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(res)
            val r = res.firstOrNull() ?: continue; val t = r.layoutInput.text.text
            // a long Latin name keeps to the page's own edge, also in its second line
            if (he && r.lineCount > 1 && Licenses.all.any { it.nameHe == t }) for (i in 0 until r.lineCount) assertEquals("starts from the wrong edge: $t", r.size.width.toFloat(), r.getLineRight(i), 1f)
            for (i in 0 until r.lineCount - 1) { val e = r.getLineEnd(i); assertFalse("a word is broken: $t", e < t.length && t[e - 1].isLetter() && t[e].isLetter()) }
        }
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }
    @Test @Config(qualifiers = "w360dp-h3600dp-xhdpi") fun wholeListInHebrew() = wholeList(true, false, "he-licences")
    @Test @Config(qualifiers = "w360dp-h3600dp-xhdpi") fun wholeListInEnglish() = wholeList(false, true, "en-licences-light")
}
