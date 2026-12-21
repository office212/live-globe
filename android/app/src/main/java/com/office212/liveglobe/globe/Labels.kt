package com.office212.liveglobe.globe

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.opengl.GLES30.*
import android.opengl.GLUtils

/**
 * Text for the globe, drawn once per label by Android's own text engine (so Hebrew is shaped and ordered correctly)
 * into a shared texture atlas, then drawn as quads. Light text on a dark halo: readable over day, night and sea.
 */
internal class LabelAtlas(private val typeface: Typeface, private val density: Float) {
    class Entry(val u0: Float, val v0: Float, val u1: Float, val v1: Float, val w: Int, val h: Int)

    private val size = 2048
    var tex = 0; private set
    private val entries = HashMap<String, Entry>()
    private var x = 0; private var y = 0; private var rowH = 0
    private val pending = LinkedHashSet<String>()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.typeface = this@LabelAtlas.typeface; textAlign = Paint.Align.LEFT }
    private val halo = Paint(fill).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; color = Color.argb(225, 5, 8, 16) }

    fun init() {
        val t = IntArray(1); glGenTextures(1, t, 0); tex = t[0]
        glBindTexture(GL_TEXTURE_2D, tex)
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA, size, size, 0, GL_RGBA, GL_UNSIGNED_BYTE, null)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        clear()
    }

    private fun clear() {
        entries.clear(); x = 0; y = 0; rowH = 0
        val blank = Bitmap.createBitmap(size, 64, Bitmap.Config.ARGB_8888)
        glBindTexture(GL_TEXTURE_2D, tex)
        for (row in 0 until size step 64) GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, 0, row, blank)
        blank.recycle()
    }

    /** style: 0 country, 1 station, 2 highlighted (selected or playing) */
    fun get(text: String, style: Int): Entry? {
        val key = "$style|$text"
        entries[key]?.let { return it }
        pending += key
        return null
    }

    /** Renders a few waiting labels per frame, so a burst of new labels never costs a dropped frame. */
    fun pump(maxPerFrame: Int = 6) {
        var n = 0
        val it = pending.iterator()
        while (it.hasNext() && n < maxPerFrame) {
            val key = it.next(); it.remove()
            if (entries.containsKey(key)) continue
            val style = key.substringBefore('|').toInt(); val text = key.substringAfter('|')
            render(key, text, style); n++
        }
    }

    private fun render(key: String, text: String, style: Int) {
        val ts = (if (style == 0) 13.5f else 12.5f) * density
        fill.textSize = ts; halo.textSize = ts
        fill.color = when (style) { 2 -> Color.rgb(255, 205, 120); 1 -> Color.rgb(236, 240, 255); else -> Color.WHITE }
        fill.isFakeBoldText = false
        halo.strokeWidth = 3.2f * density
        val pad = (3 * density).toInt()
        val w = (fill.measureText(text) + pad * 2).toInt().coerceIn(4, 600)
        val fm = fill.fontMetricsInt
        val h = (fm.descent - fm.ascent + pad * 2)
        if (x + w > size) { x = 0; y += rowH + 2; rowH = 0 }
        if (y + h > size) { clear() }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val base = (pad - fm.ascent).toFloat()
        c.drawText(text, pad.toFloat(), base, halo)
        c.drawText(text, pad.toFloat(), base, fill)
        glBindTexture(GL_TEXTURE_2D, tex)
        GLUtils.texSubImage2D(GL_TEXTURE_2D, 0, x, y, bmp)
        bmp.recycle()
        entries[key] = Entry(x / size.toFloat(), y / size.toFloat(), (x + w) / size.toFloat(), (y + h) / size.toFloat(), w, h)
        x += w + 2; rowH = maxOf(rowH, h)
    }
}
