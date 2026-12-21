package com.office212.liveglobe

import com.office212.liveglobe.data.Catalog
import com.office212.liveglobe.data.Text
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The shared file must parse on the app side exactly as the website reads it. */
class CatalogTest {
    private val cat = Catalog.parse(File("../../data/catalog.json").readText(), Catalog.Source.BUNDLED)

    @Test fun countriesAndAliases() {
        assertEquals(250, cat.countries.size)
        assertEquals("ישראל", cat.byA2["IL"]!!.he)
        assertEquals("376", cat.byA2["IL"]!!.num)
        val kb = cat.aliases.first { it.id == "kol-barama" }
        assertTrue(kb.stream!!.startsWith("https://"))
        assertEquals("tv", cat.aliases.first { it.id == "kan-11" }.kind)
    }

    @Test fun dictionaryPatternsMatchLikeTheWebsite() {
        val glglz = cat.aliases.first { it.id == "glglz" }
        assertTrue(glglz.url!!.containsMatchIn(Text.urlKey("https://glzwizzlv.bynetcdn.com/glglz_mp3?awCollectionId=misc")))
        assertFalse(glglz.url!!.containsMatchIn(Text.urlKey("https://example.com/glglz_rock_mp3")))
        val kb = cat.aliases.first { it.id == "kol-barama" }
        assertTrue(kb.name!!.containsMatchIn(Text.words("Kol Barama")))
    }

    @Test fun normalisation() {
        assertEquals(Text.norm("גלי צה״ל"), Text.norm("גלי צהל"))
        assertEquals(Text.norm("גלגלץ"), Text.norm("גלגלצ"))
        assertEquals("Prayer Radio", Text.cleanName("????? ?????? - Prayer Radio"))
        assertEquals("", Text.cleanName("?????"))
        assertEquals("🇮🇱", Text.flag("IL"))
    }
}
