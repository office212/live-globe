package com.office212.liveglobe.globe

import android.content.res.AssetManager
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Country borders and country shapes, precomputed from the website's own vendor/countries-110m.json
 * (android/tools/make-geo.js), so both sides draw and pick the same countries.
 */
class Geo(val borders: List<FloatArray>, val shapes: Map<String, List<FloatArray>>) {

    /** Numeric country id (as in the catalog) under a point, or null over the sea. */
    fun countryAt(lat: Double, lon: Double): String? {
        val x = lon.toFloat(); val y = lat.toFloat()
        for ((id, rings) in shapes) {
            var inside = false
            for (r in rings) if (contains(r, x, y)) inside = !inside
            if (inside) return id
        }
        return null
    }

    private fun contains(r: FloatArray, x: Float, y: Float): Boolean {
        var c = false; val n = r.size / 2; var j = n - 1
        for (i in 0 until n) {
            val xi = r[i * 2]; val yi = r[i * 2 + 1]; val xj = r[j * 2]; val yj = r[j * 2 + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) c = !c
            j = i
        }
        return c
    }

    companion object {
        fun load(assets: AssetManager): Geo {
            val b = read(assets, "borders.bin")
            val borders = ArrayList<FloatArray>()
            repeat(b.int) { borders += line(b) } // country borders; coastlines follow and are not drawn (the texture has them)
            val s = read(assets, "shapes.bin")
            val shapes = LinkedHashMap<String, List<FloatArray>>()
            repeat(s.int) {
                val id = s.int.toString().padStart(3, '0'); val rings = s.int
                shapes[id] = List(rings) { line(s) }
            }
            return Geo(borders, shapes)
        }
        private fun read(a: AssetManager, name: String): ByteBuffer =
            ByteBuffer.wrap(a.open(name).use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
        private fun line(b: ByteBuffer): FloatArray { val n = b.int; return FloatArray(n * 2) { b.float } }
    }
}
