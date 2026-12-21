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
}
