package com.office212.liveglobe.globe

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Build
import android.os.SystemClock
import android.view.MotionEvent
import android.view.Surface
import android.view.SurfaceHolder
import android.view.ViewConfiguration
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLDisplay
import kotlin.math.*

/**
 * The native globe: a GLSurfaceView with its own gesture handling.
 * One finger turns the earth and lets it glide on release; two fingers pinch to zoom; a double tap zooms in;
 * a tap picks a station, a country marker or the country under the finger.
 */
@SuppressLint("ViewConstructor")
class GlobeView(context: Context, geo: Geo, typeface: Typeface) : GLSurfaceView(context) {
    val cam = Camera()
    val renderer = GlobeRenderer(context, cam, geo, typeface)
    private val geo = geo
    private val density = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()

    var onCountryTap: (num: String?, cc: String?) -> Unit = { _, _ -> }
    var onStationTap: (id: String) -> Unit = {}
    /** whether the globe may start its slow idle spin (off while a panel is open) */
    var idleSpinAllowed = true
    var idleDelayMs = 9000L
    var spinEnabled = true
    var spinSpeed = 1.0
    /** animations off (Settings, or the phone's "remove animations"): no idle turning, no glide after a drag, flights land at once */
    var still = false
        set(v) { field = v; renderer.still = v; requestRender() }
    /** covered by a page or a player: no drawing that nobody sees (a phone would do it 120 times a second under the TV) */
    var hidden = false
        set(v) { if (field == v) return; field = v; renderer.hidden = v; if (!v) requestRender() }
    private fun land() { if (still) cam.land() }

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(MsaaChooser())
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
        renderer.requestRender = { requestRender() }
        // the globe turns from its first frame until it is touched, as on the site; after a touch it waits idleDelayMs
        cam.spinTarget = SPIN
        cam.lastInteraction = SystemClock.uptimeMillis() - idleDelayMs - 1
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); removeCallbacks(idleCheck); post(idleCheck) }
    override fun onDetachedFromWindow() { removeCallbacks(idleCheck); super.onDetachedFromWindow() }

    private val idleCheck = object : Runnable {
        override fun run() {
            val idle = SystemClock.uptimeMillis() - cam.lastInteraction
            synchronized(cam) {
                val want = if (spinEnabled && !still && idleSpinAllowed && !cam.touching && !cam.flying && idle > idleDelayMs) SPIN * spinSpeed else 0.0
                if (want != cam.spinTarget) { cam.spinTarget = want; if (!hidden) requestRender() }
            }
            postDelayed(this, 500)
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        super.surfaceCreated(holder)
        // ask for the display's highest refresh rate (120 Hz on the S25 Ultra) for this surface
        if (Build.VERSION.SDK_INT >= 30) {
            val max = display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 60f
            try { holder.surface.setFrameRate(max, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT) } catch (_: Exception) {}
        }
    }

    /** The + and - buttons: a short eased zoom toward the centre. */
    fun zoomStep(factor: Double) {
        synchronized(cam) { cam.flyTo(cam.lat, cam.lon, (1.0 + (cam.dist - 1.0) / factor).coerceIn(Camera.MIN_DIST, Camera.MAX_DIST), 0.35); land(); cam.lastInteraction = SystemClock.uptimeMillis() }
        requestRender()
    }

    fun spinTo(lat: Double, lon: Double, turns: Int) {
        synchronized(cam) { cam.spinTo(lat, lon, Camera.DEFAULT_DIST, turns, 3.2); land(); cam.lastInteraction = SystemClock.uptimeMillis() }
        requestRender()
    }
    fun geoCountry(lat: Double, lon: Double): String? = geo.countryAt(lat, lon)

    fun setScene(s: Scene) { renderer.scene = s; requestRender() }

    fun flyTo(lat: Double, lon: Double, dist: Double = Camera.COUNTRY_DIST) {
        synchronized(cam) { cam.flyTo(lat, lon, dist); land(); cam.lastInteraction = SystemClock.uptimeMillis() }
        requestRender()
    }

    // ---------------- gestures ----------------
    private var lastX = 0f; private var lastY = 0f
    private var downX = 0f; private var downY = 0f; private var downT = 0L
    private var pinchDist = 0f; private var moved = false; private var multi = false
    private var lastTapT = 0L; private var lastTapX = 0f; private var lastTapY = 0f
    private val samples = ArrayDeque<DoubleArray>() // time s, lat, lon

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        val now = SystemClock.uptimeMillis()
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                synchronized(cam) { cam.touching = true; cam.stopMotion(); cam.spinTarget = 0.0; cam.lastInteraction = now }
                lastX = e.x; lastY = e.y; downX = e.x; downY = e.y; downT = now
                moved = false; multi = false; samples.clear(); sample(now)
                requestRender()
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                multi = true; moved = true
                val (cx, cy) = centroid(e); lastX = cx; lastY = cy; pinchDist = spread(e)
            }
            MotionEvent.ACTION_POINTER_UP -> {
                // continue with the remaining finger without a jump
                val keep = if (e.actionIndex == 0) 1 else 0
                if (e.pointerCount - 1 >= 2) { val (cx, cy) = centroid(e, e.actionIndex); lastX = cx; lastY = cy; pinchDist = spread(e, e.actionIndex) }
                else { lastX = e.getX(keep); lastY = e.getY(keep) }
                samples.clear(); sample(now)
            }
            MotionEvent.ACTION_MOVE -> {
                val (cx, cy) = if (e.pointerCount >= 2) centroid(e) else Pair(e.x, e.y)
                if (!moved && hypot(e.x - downX, e.y - downY) > slop) moved = true
                if (moved) {
                    val dx = cx - lastX; val dy = cy - lastY
                    synchronized(cam) {
                        val f = renderer.focalPx(width, height)
                        val k = Math.toDegrees((cam.dist - 1.0) / f) // degrees of arc per pixel at the centre of the view
                        val cosLat = max(0.25, cos(Math.toRadians(cam.lat)))
                        cam.rotateBy(dy * k, -dx * k / cosLat)
                        if (e.pointerCount >= 2) {
                            val s = spread(e)
                            if (pinchDist > 0 && s > 0) cam.zoomBy((s / pinchDist).toDouble())
                            pinchDist = s
                        }
                        cam.lastInteraction = now
                    }
                    sample(now)
                    requestRender()
                }
                lastX = cx; lastY = cy
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                synchronized(cam) {
                    cam.touching = false; cam.lastInteraction = now
                    if (moved && e.actionMasked == MotionEvent.ACTION_UP) fling(now)
                }
                if (!moved && !multi && e.actionMasked == MotionEvent.ACTION_UP && now - downT < 400) tap(e.x, e.y, now)
                requestRender()
            }
        }
        return true
    }

    private fun sample(now: Long) {
        synchronized(cam) { samples.addLast(doubleArrayOf(now / 1000.0, cam.lat, cam.lon)) }
        while (samples.size > 2 && samples.last()[0] - samples.first()[0] > 0.1) samples.removeFirst()
    }

    /** Velocity from the last tenth of a second of movement; a finger that stopped before lifting does not fling. */
    private fun fling(now: Long) {
        if (still || samples.size < 2) return
        val a = samples.first(); val b = samples.last()
        val t = b[0] - a[0]
        if (t < 0.012 || now / 1000.0 - b[0] > 0.06) return
        cam.vLat = (b[1] - a[1]) / t
        cam.vLon = Camera.wrap(b[2] - a[2]) / t
        val maxV = 360.0 * (cam.dist - 1) / 2.6
        val sp = hypot(cam.vLat, cam.vLon)
        if (sp > maxV) { cam.vLat *= maxV / sp; cam.vLon *= maxV / sp }
    }

    private fun tap(x: Float, y: Float, now: Long) {
        val dbl = now - lastTapT < DOUBLE_TAP_MS && hypot(x - lastTapX, y - lastTapY) < 40 * density
        lastTapT = if (dbl) 0 else now; lastTapX = x; lastTapY = y
        val hit = pickSphere(x, y)
        removeCallbacks(pendingTap)
        if (dbl) {
            if (hit != null) synchronized(cam) { cam.flyTo(hit.first, hit.second, 1 + (cam.dist - 1) * 0.4, 0.55); land() }
            else synchronized(cam) { cam.zoomBy(2.0) }
            requestRender(); return
        }
        // a single tap waits out the double-tap window, so zooming in never also plays or opens something
        pendingTap = Runnable { singleTap(x, y, hit) }
        postDelayed(pendingTap, DOUBLE_TAP_MS)
    }

    private var pendingTap = Runnable {}

    private fun singleTap(x: Float, y: Float, hit: Pair<Double, Double>?) {
        // stations first when they are showing, then country markers, then the land under the finger
        val sc = renderer.scene
        val d = cam.dist
        val radius = 22 * density
        if (d < 1.5) nearest(sc.stations, x, y, radius)?.let { onStationTap(it.first.id); return }
        val near = sc.countries.mapNotNull { m -> screen(m, x, y)?.let { Pair(m, it) } }.filter { it.second < radius }.sortedBy { it.second }
        if (near.size >= 2 && d > 2.4 && near[1].second < radius * 0.6f && hit != null) {
            // a tight cluster from far away: zoom toward it instead of guessing
            synchronized(cam) { cam.flyTo(hit.first, hit.second, max(Camera.COUNTRY_DIST, 1 + (d - 1) * 0.45), 0.7); land() }
            requestRender(); return
        }
        if (near.isNotEmpty()) { onCountryTap(null, near[0].first.cc); return }
        // a world station light under the finger plays (the site's dot tap); only off the country markers and once zoomed in a little,
        // so taps from far away still pick countries as before
        if (renderer.showLights && d < 2.4) nearest(sc.lights, x, y, 12 * density)?.let { onStationTap(it.first.id); return }
        if (hit != null) onCountryTap(geo.countryAt(hit.first, hit.second), null)
    }

    private fun nearest(list: List<Marker>, x: Float, y: Float, r: Float): Pair<Marker, Float>? =
        list.mapNotNull { m -> screen(m, x, y)?.let { Pair(m, it) } }.filter { it.second < r }.minByOrNull { it.second }

    /** Screen distance from (x, y) to a marker on the visible side, or null if it is behind the earth. */
    private fun screen(m: Marker, x: Float, y: Float): Float? {
        val eye = renderer.pickEye
        val f = m.x * (eye[0] - m.x) + m.y * (eye[1] - m.y) + m.z * (eye[2] - m.z)
        if (f < 0.05f) return null
        val o = FloatArray(4); Matrix.multiplyMV(o, 0, renderer.pickVP, 0, floatArrayOf(m.x, m.y, m.z, 1f), 0)
        if (o[3] <= 0) return null
        val sx = (o[0] / o[3] * 0.5f + 0.5f) * renderer.pickW; val sy = (0.5f - o[1] / o[3] * 0.5f) * renderer.pickH
        return hypot(sx - x, sy - y)
    }

    /** The latitude and longitude under a screen point, or null when the finger is in space. */
    fun pickSphere(x: Float, y: Float): Pair<Double, Double>? {
        val inv = FloatArray(16); if (!Matrix.invertM(inv, 0, renderer.pickVP, 0)) return null
        val nx = x / renderer.pickW * 2 - 1; val ny = 1 - y / renderer.pickH * 2
        val a = FloatArray(4); val b = FloatArray(4)
        Matrix.multiplyMV(a, 0, inv, 0, floatArrayOf(nx, ny, -1f, 1f), 0)
        Matrix.multiplyMV(b, 0, inv, 0, floatArrayOf(nx, ny, 1f, 1f), 0)
        val o = DoubleArray(3) { (a[it] / a[3]).toDouble() }
        val dir = DoubleArray(3) { (b[it] / b[3] - a[it] / a[3]).toDouble() }
        val l = sqrt(dir.sumOf { it * it }); for (i in 0..2) dir[i] /= l
        val bq = o[0] * dir[0] + o[1] * dir[1] + o[2] * dir[2]
        val c = o.sumOf { it * it } - 1
        val disc = bq * bq - c; if (disc < 0) return null
        val t = -bq - sqrt(disc)
        val p = DoubleArray(3) { o[it] + dir[it] * t }
        return Pair(Math.toDegrees(asin(p[1].coerceIn(-1.0, 1.0))), Math.toDegrees(atan2(p[0], p[2])))
    }

    private fun centroid(e: MotionEvent, skip: Int = -1): Pair<Float, Float> {
        var sx = 0f; var sy = 0f; var n = 0
        for (i in 0 until e.pointerCount) if (i != skip) { sx += e.getX(i); sy += e.getY(i); n++ }
        return Pair(sx / n, sy / n)
    }
    private fun spread(e: MotionEvent, skip: Int = -1): Float {
        val idx = (0 until e.pointerCount).filter { it != skip }
        if (idx.size < 2) return 0f
        return hypot(e.getX(idx[0]) - e.getX(idx[1]), e.getY(idx[0]) - e.getY(idx[1]))
    }

    /** 4x multisampling where the GPU offers it (smooth limb and lines), plain RGB888 otherwise. */
    private class MsaaChooser : EGLConfigChooser {
        override fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig {
            val EGL_OPENGL_ES3_BIT = 0x40
            for (samples in intArrayOf(4, 0)) {
                val attrs = intArrayOf(
                    EGL10.EGL_RED_SIZE, 8, EGL10.EGL_GREEN_SIZE, 8, EGL10.EGL_BLUE_SIZE, 8,
                    EGL10.EGL_DEPTH_SIZE, 16, EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                    EGL10.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL10.EGL_SAMPLES, samples, EGL10.EGL_NONE)
                val n = IntArray(1); val cfgs = arrayOfNulls<EGLConfig>(1)
                if (egl.eglChooseConfig(display, attrs, cfgs, 1, n) && n[0] > 0 && cfgs[0] != null) return cfgs[0]!!
            }
            error("no EGL config for OpenGL ES 3")
        }
    }

    companion object {
        const val SPIN = -4.0
        val DOUBLE_TAP_MS = ViewConfiguration.getDoubleTapTimeout().toLong()
    } // negative: the surface drifts west to east, as the real earth turns
}
