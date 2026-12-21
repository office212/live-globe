package com.office212.liveglobe

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import com.office212.liveglobe.data.TvRepo

/** the streamed reader of iptv-org's logo list picks the logo the website picks (app.js loadLogos) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class LogoListTest {
    @Test fun bestLogoPerChannel() {
        val json = """[{"channel":"A.il","feed":null,"in_use":true,"tags":["x"],"width":1000,"height":10,"format":"JPEG","url":"https://a/wide.jpg"},
          {"channel":"A.il","feed":null,"in_use":true,"tags":[],"width":400,"height":10,"format":"PNG","url":"https://a/good.png"},
          {"channel":"A.il","feed":"SD","in_use":true,"tags":[],"width":400,"height":10,"format":"PNG","url":"https://a/feed.png"},
          {"channel":"A.il","feed":null,"in_use":false,"tags":[],"width":400,"height":10,"format":"SVG","url":"https://a/old.svg"},
          {"channel":"B.il","feed":null,"in_use":true,"tags":[],"width":null,"height":null,"format":null,"url":"https://b/only"},
          {"channel":"C.il","url":"http://c/insecure.png"}]"""
        val m = TvRepo(RuntimeEnvironment.getApplication()).parseLogos(json.reader())
        assertEquals("https://a/good.png", m.getString("A.il")); assertEquals("https://b/only", m.getString("B.il")); assertTrue(!m.has("C.il"))
    }
}
