package com.office212.liveglobe

import com.office212.liveglobe.data.*
import org.junit.Assert.*
import org.junit.Test

/** Which category a station falls in: by hand for the known ones, by tags and name for the rest. */
class GroupsTest {
    private fun s(name: String, vararg tags: String, canon: String? = null, tv: Boolean = false, group: String = "", order: Int = Int.MAX_VALUE) =
        Station(name, name, "https://x.test/$name", emptyList(), "", "IL", tags.toList(), "MP3", 128, null, null, 0, 0, canon, order, kind = if (tv) "tv" else "radio", group = group)

    @Test fun radioByTagsAndName() {
        for ((want, st) in listOf(
            "hits" to s("גלגלצ", canon = "glglz"), "news" to s("גלי צה\"ל", "local music", "local news", canon = "galatz"),
            "religious" to s("קול משהו", "israel", "דתי"), "religious" to s("ברסלב פוריו", "jewish", "music"),
            "rock" to s("Radios 100FM - 100% Classic Rock", "classic rock"), "classical" to s("Radio Classical", "classical"),
            "jazz" to s("Radios 100FM - 100% Jazz", "jazz"), "kids" to s("Radios 100FM - 100% Kids", "kids"),
            "israeli" to s("נושמים מזרחית", "ilstations", "oriental", "מזרחי"), "oldies" to s("Radios 100FM - 100% 80s", "1980s", "80's"),
            "electronic" to s("Beat", "goa trance", "edm", "electronic", "ambient"), "country" to s("X", "country"),
            "hits" to s("X", "music"), "news" to s("X", "music", "news"), "other" to s("Radio Menta", "il", "israel", "middle-east"), "other" to s("Brooklyn", "waynesboro")))
            assertEquals("${st.name} ${st.tags}", want, Groups.of(st))
    }

    @Test fun channelsByPlaylistThenName() {
        assertEquals("sports", Groups.of(s("ONE", canon = "one", tv = true, group = "general")))
        assertEquals("movies", Groups.of(s("Some", tv = true, group = "movies")))
        assertEquals("cooking", Groups.of(s("FreeTV Food", tv = true))); assertEquals("other", Groups.of(s("Channel 16", tv = true)))
    }

    @Test fun everyStationOnceInASteadyOrder() {
        val l = listOf(s("a"), s("b", "jazz"), s("c", "news"), s("known", canon = "kan-bet", order = 1), s("t", tv = true, group = "news"))
        val sec = Groups.sections(l)
        assertEquals(listOf("tv:news", "r:news", "r:jazz", "r:other"), sec.map { it.key })
        assertEquals(l.map { it.id }.sorted(), sec.flatMap { it.items }.map { it.id }.sorted())
        assertEquals("known", sec[1].items[0].id)
        assertEquals("חדשות ואקטואליה", Groups.name("r:news", true)); assertEquals("More stations", Groups.name("r:other", false))
    }
}
