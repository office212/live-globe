package com.office212.liveglobe

import com.office212.liveglobe.data.Catalog
import com.office212.liveglobe.data.TvRepo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class TvTest {
    @Test fun israelList() {
        val cat = Catalog.parse(File("../../data/catalog.json").readText(), Catalog.Source.BUNDLED)
        val text = javaClass.classLoader!!.getResource("il.m3u").readText()
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val list = TvRepo(ctx).parse(cat, text)
        val entries = Regex("#EXTINF").findAll(text).count()
        println("TV Israel: $entries entries in the list, ${list.size} channels after merging; first: " + list.take(6).joinToString { "${it.name} ${it.quality}" })
        assertEquals("כאן 11", list[0].name)
        assertEquals("1080p", list[0].quality)
        assertTrue(list[0].url.contains("kan11"))
        assertEquals(list.size, list.map { it.id }.toSet().size)
        assertTrue(list.take(4).map { it.name }.containsAll(listOf("כאן 11", "קשת 12", "רשת 13", "עכשיו 14")))
    }

    /** כאן 11 answers 403 outside Israel: one address gets one second chance, several are each tried, then the answer is final. */
    @Test fun aRefusalIsFinalQuickly() {
        val r = com.office212.liveglobe.playback.Refusals()
        r.add(0); org.junit.Assert.assertFalse(r.final(1)); r.add(0); org.junit.Assert.assertTrue(r.final(1))
        r.clear(); r.add(0); r.add(1); org.junit.Assert.assertFalse(r.final(3)); r.add(2); org.junit.Assert.assertFalse(r.final(3)); r.add(0); org.junit.Assert.assertTrue(r.final(3))
        r.clear(); r.add(0); r.add(0); org.junit.Assert.assertFalse("the other address was never tried", r.final(2))
    }
}
