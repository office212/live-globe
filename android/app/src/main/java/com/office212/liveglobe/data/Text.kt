package com.office212.liveglobe.data

import java.text.Normalizer

/** Ports of the website's normalisation (js/search.js), so names and duplicates are judged the same way on both sides. */
object Text {
    private val finals = mapOf('ך' to 'כ', 'ם' to 'מ', 'ן' to 'נ', 'ף' to 'פ', 'ץ' to 'צ')
    private val marks = Regex("[\\u0300-\\u036f\\u0591-\\u05c7]")
    private val quotes = Regex("['\"`´\\u2018\\u2019\\u201c\\u201d\\u05f3\\u05f4]")

    fun fold(s: String?): String {
        val n = Normalizer.normalize((s ?: "").lowercase(), Normalizer.Form.NFKD).replace(marks, "")
        return buildString(n.length) { for (c in n) append(finals[c] ?: c) }
    }

    /** letters and digits only */
    fun norm(s: String?): String {
        // plain ASCII needs no unicode folding: most of the world TV list, on every search
        if (s != null && s.all { it.code < 128 }) return buildString(s.length) { for (c in s) if (c in 'a'..'z' || c in '0'..'9') append(c) else if (c in 'A'..'Z') append(c + 32) }
        return fold(s).filter { it.isLetterOrDigit() }
    }

    // compiled once: building a country's list runs these on every one of its hundreds of stations
    private val notWord = Regex("[^\\p{L}\\p{N}.]+")
    private val looseDot = Regex("\\s*\\.\\s*(?!\\d)")
    private val scheme = Regex("^https?://")
    private val www = Regex("^www\\.")
    private val port443 = Regex(":443(?=/|$)")
    private val stwHost = Regex("^\\d+\\.live\\.streamtheworld\\.com/")
    private val stwRedirect = Regex("^playerservices\\.streamtheworld\\.com/api/livestream-redirect/")
    private val playlistTail = Regex("/(icecast\\.audio|playlist\\.m3u8|index\\.m3u8|master\\.m3u8|chunklist\\.m3u8)$")
    private val slashTail = Regex("/+$")
    private val control = Regex("[\\u0000-\\u001f\\ufffd]")
    private val unreadable = Regex("\\?{2,}|\\ufffd")
    private val manyMarks = Regex("\\?{2,}")
    private val loneMark = Regex("(^|\\s)\\?(?=\\s|$)")
    private val edges = Regex("^[\\s\\-–—|:,.·]+|[\\s\\-–—|:,.·]+$")
    private val spaces = Regex("\\s+")

    fun words(s: String?): String = fold(s).replace(quotes, "")
        .replace(notWord, " ")
        .replace(looseDot, " ").trim()

    private val keepParam = Regex("^(id|sid|station|stream|channel|ch|mount|s|c|name|radio)$", RegexOption.IGNORE_CASE)

    fun urlKey(url: String?): String {
        var u = (url ?: "").trim(); var query = ""
        val qi = u.indexOfFirst { it == '?' || it == '#' }
        if (qi >= 0) { query = u.substring(qi + 1).substringBefore('#'); u = u.substring(0, qi) }
        u = u.lowercase().replace(scheme, "").replace(www, "").replace(port443, "")
            .replace(stwHost, "stw/")
            .replace(stwRedirect, "stw/")
            .replace(playlistTail, "")
            .replace(slashTail, "")
        val keep = query.split('&').filter { p -> p.contains('=') && keepParam.matches(p.substringBefore('=')) }.sorted()
        return if (keep.isNotEmpty()) u + "?" + keep.joinToString("&").lowercase() else u
    }

    /** "????? ?????? - Prayer Radio" keeps its readable half; a name with nothing readable comes back empty. */
    fun cleanName(name: String?): String {
        val raw = name ?: ""
        var n = raw.replace(control, " ")
        if (unreadable.containsMatchIn(raw)) {
            n = n.replace(manyMarks, " ").replace(loneMark, " ")
                .replace(edges, "")
        }
        n = n.replace(spaces, " ").trim()
        return if (norm(n).length >= 2) n else ""
    }

    fun isHebrew(s: String?) = s?.any { it in '\u05d0'..'\u05ea' } == true

    /** Regional-indicator flag for a two-letter country code. */
    fun flag(a2: String): String {
        if (a2.length != 2 || !a2.all { it in 'A'..'Z' }) return ""
        return String(Character.toChars(0x1F1E6 + (a2[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (a2[1] - 'A')))
    }
}
