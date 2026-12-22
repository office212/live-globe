package com.office212.liveglobe.globe

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.opengl.GLES30.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Process
import android.os.SystemClock
import android.util.Log
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

/** What the globe shows. Built on the UI thread, swapped in whole, read by the GL thread. */
class Marker(
    val id: String, val cc: String, val lat: Double, val lon: Double,
    val label: String, val priority: Float, val size: Float, val color: Int,
    val isStation: Boolean, val fadesWithStations: Boolean,
) {
    val x = (cos(Math.toRadians(lat)) * sin(Math.toRadians(lon))).toFloat()
    val y = sin(Math.toRadians(lat)).toFloat()
    val z = (cos(Math.toRadians(lat)) * cos(Math.toRadians(lon))).toFloat()
}

class Scene(
    val countries: List<Marker> = emptyList(),
    val stations: List<Marker> = emptyList(),
    val selectedCc: String? = null,
    val selectedRings: List<FloatArray> = emptyList(),
    val playingId: String? = null,
    val version: Int = 0,
    /** the site's flight arc: from the home country to what plays */
    val arcFrom: Pair<Double, Double>? = null,
    val arcTo: Pair<Double, Double>? = null,
    /** the world's station lights (app.js loadDots): small dots at every zoom */
    val lights: List<Marker> = emptyList(),
    /** the country colouring over the land: numeric country id -> ARGB; redrawn only when fillKey changes */
    val fill: Map<String, Int> = emptyMap(),
    val fillKey: String = "",
    /** the playing station is heard right now: its dot pulses */
    val playingLive: Boolean = false,
)

class GlobeRenderer(private val ctx: Context, val cam: Camera, private val geo: Geo, private val typeface: Typeface) : GLSurfaceView.Renderer {
    @Volatile var scene = Scene()
    @Volatile var hudText = ""
    /** screen bands (px) covered by the app's bars: no globe labels there */
    @Volatile var blockTop = 0f; @Volatile var blockBottom = 0f
    /** where the globe's centre should sit: the middle of the area the app's bars and panels leave free (px from the top) */
    @Volatile var visibleCenterY = -1f
    /** other things floating over the globe (the zoom buttons): labels keep clear of them */
    @Volatile var blockRects: List<FloatArray> = emptyList()
    // the site's globe settings
    @Volatile var showStars = true
    @Volatile var showLabels = true
    @Volatile var showLights = true
    @Volatile var dayNight = true
    @Volatile var graticule = false
    @Volatile var lightSky = false
    /** the site's globe skins: 0 night (the photo, default), 1 ocean, 2 mono, 3 neon, 4 paper */
    @Volatile var skin = 0
    /** animations off: nothing pulses */
    @Volatile var still = false
    /** a page or a player covers the globe: it draws when something changes, but its movement waits until it is seen again */
    @Volatile var hidden = false
    /** the sun marker at the sub-solar point (only while day and night is on) */
    @Volatile var sunMark = true
    /** move the day/night line (the site's time shift, −12…+12 h) */
    @Volatile var timeShiftHours = 0f
    private var lastShift = 0f
    /** set to get the next frame as a bitmap (save the globe as a picture) */
    @Volatile var capture: ((android.graphics.Bitmap) -> Unit)? = null
    private var gratVbo = 0; private var gratCount = 0
    private var arcVbo = 0; private var arcCount = 0; private var arcKey = ""
    private var centerShift = 0f
    var onFrameStats: ((String) -> Unit)? = null
    var requestRender: () -> Unit = {}
    /** called on the GL thread when the first picture of the globe is drawn */
    var onFirstFrame: () -> Unit = {}

    private val density = ctx.resources.displayMetrics.density
    private var w = 1; private var h = 1
    private val proj = FloatArray(16); private val view = FloatArray(16); private val vp = FloatArray(16)
    private val rot = FloatArray(16)
    private val eye = FloatArray(3)
    /** last frame's matrices, for picking on the UI thread */
    @Volatile var pickVP = FloatArray(16); @Volatile var pickW = 1; @Volatile var pickH = 1
    @Volatile var pickEye = FloatArray(3)

    private var earthProg = 0; private var atmoProg = 0; private var starProg = 0; private var lineProg = 0
    private var markProg = 0; private var pulseProg = 0; private var textProg = 0; private var sunProg = 0
    private var sunVbo = 0; private val sunBuf: FloatBuffer = GL.floats(9); private var sunDirty = true
    private var fillTex = 0; private var fillOn = false; private var fillKey = ""
    @Volatile private var pendingFill: android.graphics.Bitmap? = null; @Volatile private var pendingFillOff = false
    private var earthVbo = 0; private var earthIbo = 0; private var earthCount = 0
    private var starVbo = 0; private var starCount = 0
    private var borderVbo = 0; private var borderCount = 0
    private var quadVbo = 0
    private var dayTex = 0; private var nightTex = 0
    private var hiRes = false
    private lateinit var labels: LabelAtlas

    // markers: rebuilt only when the scene changes
    private var markVbo = 0; private var markCountries = 0; private var markStations = 0; private var markLights = 0; private var builtVersion = -1
    private var outlineVbo = 0; private var outlineCount = 0
    private var pulseVbo = 0
    private var textVbo = 0
    private val textBuf: FloatBuffer = GL.floats(6 * 5 * MAX_LABELS)

    private var last = 0L
    private var sunAt = 0L
    private var sun: List<Float> = listOf(0f, 0f, 1f)
    private var first = true
    private val frameTimes = FloatArray(512); private var fi = 0; private var statStart = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GL.detectAnisotropy()
        earthProg = GL.program(Shaders.EARTH_VS, Shaders.EARTH_FS)
        atmoProg = GL.program(Shaders.ATMO_VS, Shaders.ATMO_FS)
        starProg = GL.program(Shaders.STAR_VS, Shaders.STAR_FS)
        lineProg = GL.program(Shaders.LINE_VS, Shaders.LINE_FS)
        markProg = GL.program(Shaders.MARK_VS, Shaders.MARK_FS)
        pulseProg = GL.program(Shaders.MARK_VS, Shaders.PULSE_FS)
        textProg = GL.program(Shaders.TEXT_VS, Shaders.TEXT_FS)
        sunProg = GL.program(Shaders.MARK_VS, Shaders.SUN_FS)
        sunVbo = IntArray(1).also { glGenBuffers(1, it, 0) }[0]; sunDirty = true
        fillTex = 0; fillOn = false; fillKey = ""
        buildEarth(); buildStars(); buildBorders()
        quadVbo = GL.buffer(GL_ARRAY_BUFFER, GL.floats(floatArrayOf(-1.4f, -1.4f, 1.4f, -1.4f, -1.4f, 1.4f, 1.4f, 1.4f)), 32)
        val b = IntArray(4); glGenBuffers(4, b, 0); markVbo = b[0]; outlineVbo = b[1]; pulseVbo = b[2]; textVbo = b[3]
        builtVersion = -1
        // quick small textures first, so the first frame is already the earth; full detail follows a moment later
        val opts = BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888 }
        ctx.assets.open("earth_day_small.jpg").use { s -> BitmapFactory.decodeStream(s, null, opts)!!.let { dayTex = GL.texture(it); it.recycle() } }
        ctx.assets.open("earth_night_water_small.jpg").use { s -> BitmapFactory.decodeStream(s, null, opts)!!.let { nightTex = GL.texture(it); it.recycle() } }
        hiRes = false; hiResStep = 0
        labels = LabelAtlas(typeface, density).also { it.init() }
        glClearColor(0.012f, 0.016f, 0.035f, 1f)
        first = true
    }

    private fun loadHiRes() {
        Thread({
            try {
                val opts = BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888 }
                val day = ctx.assets.open("earth_day.jpg").use { BitmapFactory.decodeStream(it, null, opts) }
                val night = ctx.assets.open("earth_night_water.jpg").use { BitmapFactory.decodeStream(it, null, opts) }
                pendingHiRes = Pair(day!!, night!!)
                requestRender()
            } catch (e: Throwable) { Log.w(TAG, "hi-res textures: $e") }
        }, "globe-textures").apply { priority = Thread.MIN_PRIORITY }.start()
    }
    @Volatile private var pendingHiRes: Pair<android.graphics.Bitmap, android.graphics.Bitmap>? = null
    private var hiResStep = 0

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        w = width; h = height
        glViewport(0, 0, w, h)
    }

    /** Horizontal and vertical field of view: 30 degrees across the narrower side of the screen. */
    fun focalPx(width: Int = w, height: Int = h): Double = (min(width, height) / 2.0) / tan(Math.toRadians(FOV_MIN / 2))

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (last == 0L) 1 / 60.0 else ((now - last) / 1e9).coerceIn(0.0, 0.05)
        if (last != 0L) recordFrame(((now - last) / 1e6).toFloat(), lastCpuMs)
        last = now

        // upload the detailed textures one per frame, so the swap never costs two big uploads at once
        pendingHiRes?.let { (d, n) ->
            if (hiResStep == 0) { GL.texture(d, dayTex); d.recycle(); hiResStep = 1 }
            else { GL.texture(n, nightTex); n.recycle(); pendingHiRes = null; hiRes = true
                Log.i(TAG, "GlobeHiRes ms_since_process_start=${SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()}") }
        }

        val animating: Boolean
        synchronized(cam) {
            cam.step(dt)
            animating = cam.moving || cam.touching
            val e = Camera.vec(cam.lat, cam.lon)
            eye[0] = (e[0] * cam.dist).toFloat(); eye[1] = (e[1] * cam.dist).toFloat(); eye[2] = (e[2] * cam.dist).toFloat()
        }
        val d = sqrt(eye[0] * eye[0] + eye[1] * eye[1] + eye[2] * eye[2]).toDouble()
        val aspect = w.toFloat() / h
        val fovY = if (w < h) Math.toDegrees(2 * atan(tan(Math.toRadians(FOV_MIN / 2)) / aspect)) else FOV_MIN
        Matrix.perspectiveM(proj, 0, fovY.toFloat(), aspect, ((d - 1) * 0.4).toFloat().coerceAtLeast(0.005f), (d + 1.5).toFloat())
        // slide the whole picture so the globe sits in the middle of the free area (eased, about a quarter second)
        val target = if (visibleCenterY >= 0f) visibleCenterY - h / 2f else 0f
        val shifting = abs(target - centerShift) > 0.5f
        centerShift += (target - centerShift) * min(1.0, dt * 9).toFloat()
        if (!shifting) centerShift = target
        val ty = -2f * centerShift / h
        for (k in 0..3) proj[k * 4 + 1] += ty * proj[k * 4 + 3]
        Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], 0f, 0f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        pickVP = vp.clone(); pickW = w; pickH = h; pickEye = eye.clone()

        val nowMs = System.currentTimeMillis()
        if (nowMs - sunAt > 10_000 || lastShift != timeShiftHours) { lastShift = timeShiftHours; sunAt = nowMs; val (sLat, sLon) = Sun.position(nowMs + (timeShiftHours * 3_600_000).toLong()); sun = Camera.vec(sLat, sLon).map { it.toFloat() }; sunDirty = true }
        val sk = SKINS[skin.coerceIn(0, SKINS.size - 1)]
        // the country colouring: a new fill is drawn off the GL thread and uploaded here in one go
        pendingFill?.let { b -> fillTex = GL.texture(b, fillTex); b.recycle(); pendingFill = null; fillOn = true }
        if (pendingFillOff) { pendingFillOff = false; fillOn = false }
        // day/night off: light the whole visible side
        val sun = if (dayNight) sun else listOf(eye[0], eye[1], eye[2]).let { e -> val n = sqrt(e[0] * e[0] + e[1] * e[1] + e[2] * e[2]); e.map { it / n } }
        if (lightSky) glClearColor(0.86f, 0.90f, 0.95f, 1f) else glClearColor(0.012f, 0.016f, 0.035f, 1f)

        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)

        // stars: rotation only, so they sit at infinity
        System.arraycopy(view, 0, rot, 0, 16); rot[12] = 0f; rot[13] = 0f; rot[14] = 0f
        glDisable(GL_DEPTH_TEST)
        glUseProgram(starProg)
        glUniformMatrix4fv(glGetUniformLocation(starProg, "uP"), 1, false, proj, 0)
        glUniformMatrix4fv(glGetUniformLocation(starProg, "uR"), 1, false, rot, 0)
        glUniform1f(glGetUniformLocation(starProg, "uPx"), density)
        glBindBuffer(GL_ARRAY_BUFFER, starVbo)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 20, 0)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 2, GL_FLOAT, false, 20, 12)
        if (showStars && !lightSky && skin != 4) glDrawArrays(GL_POINTS, 0, starCount)
        glDisableVertexAttribArray(1)

        // earth
        glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LEQUAL)
        glEnable(GL_CULL_FACE); glCullFace(GL_BACK); glFrontFace(GL_CCW)
        glDisable(GL_BLEND)
        glUseProgram(earthProg)
        glUniformMatrix4fv(glGetUniformLocation(earthProg, "uVP"), 1, false, vp, 0)
        glUniform3f(glGetUniformLocation(earthProg, "uSun"), sun[0], sun[1], sun[2])
        glUniform3f(glGetUniformLocation(earthProg, "uEye"), eye[0], eye[1], eye[2])
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, dayTex)
        glUniform1i(glGetUniformLocation(earthProg, "uDay"), 0)
        glActiveTexture(GL_TEXTURE1); glBindTexture(GL_TEXTURE_2D, nightTex)
        glUniform1i(glGetUniformLocation(earthProg, "uNight"), 1)
        glActiveTexture(GL_TEXTURE2); glBindTexture(GL_TEXTURE_2D, fillTex)
        glUniform1i(glGetUniformLocation(earthProg, "uFill"), 2)
        glUniform1f(glGetUniformLocation(earthProg, "uFillOn"), if (fillOn && fillTex != 0) 1f else 0f)
        glUniform1i(glGetUniformLocation(earthProg, "uSkin"), skin)
        glUniform3f(glGetUniformLocation(earthProg, "uLand"), sk[0], sk[1], sk[2])
        glUniform3f(glGetUniformLocation(earthProg, "uSea0"), sk[3], sk[4], sk[5])
        glUniform3f(glGetUniformLocation(earthProg, "uSea1"), sk[6], sk[7], sk[8])
        glUniform3f(glGetUniformLocation(earthProg, "uGlow"), sk[12], sk[13], sk[14])
        glUniform2f(glGetUniformLocation(earthProg, "uShadeCity"), sk[16], sk[17])
        glActiveTexture(GL_TEXTURE0)
        glBindBuffer(GL_ARRAY_BUFFER, earthVbo)
        glEnableVertexAttribArray(0); glVertexAttribPointer(0, 3, GL_FLOAT, false, 20, 0)
        glEnableVertexAttribArray(1); glVertexAttribPointer(1, 2, GL_FLOAT, false, 20, 12)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, earthIbo)
        glDrawElements(GL_TRIANGLES, earthCount, GL_UNSIGNED_SHORT, 0)
        glDisableVertexAttribArray(1)
        glDisable(GL_CULL_FACE)
        glEnable(GL_BLEND)

        // country borders, then the selected country's outline
        glDepthMask(false)
        glUseProgram(lineProg)
        glUniformMatrix4fv(glGetUniformLocation(lineProg, "uVP"), 1, false, vp, 0)
        glUniform3f(glGetUniformLocation(lineProg, "uEye"), eye[0], eye[1], eye[2])
        glLineWidth(max(1f, density * 0.75f))
        if (skin == 0) glUniform4f(glGetUniformLocation(lineProg, "uCol"), 0.85f, 0.9f, 1f, (0.16 + 0.22 * (1 - smooth(1.5, 4.0, d))).toFloat())
        else glUniform4f(glGetUniformLocation(lineProg, "uCol"), sk[9], sk[10], sk[11], (0.45 + 0.3 * (1 - smooth(1.5, 4.0, d))).toFloat())
        glBindBuffer(GL_ARRAY_BUFFER, borderVbo)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 12, 0)
        glDrawArrays(GL_LINES, 0, borderCount)
        if (graticule) {
            if (gratVbo == 0) buildGraticule()
            glUniform4f(glGetUniformLocation(lineProg, "uCol"), 0.8f, 0.85f, 1f, 0.10f)
            glBindBuffer(GL_ARRAY_BUFFER, gratVbo); glVertexAttribPointer(0, 3, GL_FLOAT, false, 12, 0)
            glDrawArrays(GL_LINES, 0, gratCount)
        }
        // the arc from home to what is playing (the site's flight arc)
        sceneArc(scene)
        if (arcCount > 0) {
            glLineWidth(max(1.5f, density * 1.2f))
            glUniform4f(glGetUniformLocation(lineProg, "uCol"), 1f, 0.71f, 0.28f, 0.75f)
            glBindBuffer(GL_ARRAY_BUFFER, arcVbo); glVertexAttribPointer(0, 3, GL_FLOAT, false, 12, 0)
            glDrawArrays(GL_LINES, 0, arcCount)
        }

        val sc = scene
        if (sc.version != builtVersion) buildMarkers(sc)
        if (outlineCount > 0) {
            glLineWidth(max(1.5f, density * 1.4f))
            glUniform4f(glGetUniformLocation(lineProg, "uCol"), 1f, 0.71f, 0.28f, 0.9f)
            glBindBuffer(GL_ARRAY_BUFFER, outlineVbo)
            glVertexAttribPointer(0, 3, GL_FLOAT, false, 12, 0)
            glDrawArrays(GL_LINES, 0, outlineCount)
        }
        glDisable(GL_DEPTH_TEST)

        // atmosphere rim, in the plane of the silhouette
        val rs = sqrt(1 - 1 / (d * d)); val zc = d - 1 / d
        val sunV = FloatArray(4); Matrix.multiplyMV(sunV, 0, view, 0, floatArrayOf(sun[0], sun[1], sun[2], 0f), 0)
        glUseProgram(atmoProg)
        glUniformMatrix4fv(glGetUniformLocation(atmoProg, "uP"), 1, false, proj, 0)
        glUniform1f(glGetUniformLocation(atmoProg, "uRs"), rs.toFloat())
        glUniform1f(glGetUniformLocation(atmoProg, "uZ"), zc.toFloat())
        glUniform1f(glGetUniformLocation(atmoProg, "uInvD"), (1 / d).toFloat())
        glUniform3f(glGetUniformLocation(atmoProg, "uSunV"), sunV[0], sunV[1], sunV[2])
        glUniform4f(glGetUniformLocation(atmoProg, "uGlowTint"), sk[12], sk[13], sk[14], if (skin == 0) 0f else 0.85f)
        glBindBuffer(GL_ARRAY_BUFFER, quadVbo)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 8, 0)
        glDrawArrays(GL_TRIANGLE_STRIP, 0, 4)

        // markers: countries far away, their stations up close
        // stations split out of their country only once they have room on screen; at country view the country stays one marker
        val stationsIn = (1 - smooth(1.3, 1.5, d)).toFloat()
        val zoomScale = (density * (1.0 + 0.35 * (1 - smooth(1.2, 4.0, d)))).toFloat()
        glUseProgram(markProg)
        markUniforms(markProg, zoomScale)
        glBindBuffer(GL_ARRAY_BUFFER, markVbo)
        glEnableVertexAttribArray(1); glEnableVertexAttribArray(2)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 36, 0)
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 36, 12)
        glVertexAttribPointer(2, 2, GL_FLOAT, false, 36, 28)
        // the world's station lights, under the country markers; their size follows the zoom as on the site (1.05·√zoom + .35)
        if (showLights && markLights > 0) {
            val z = (Camera.DEFAULT_DIST - 1) / max(0.05, d - 1)
            glUniform1f(glGetUniformLocation(markProg, "uScale"), (density * (1.05 * sqrt(z) + 0.35).coerceIn(1.2, 3.0)).toFloat())
            glUniform1f(glGetUniformLocation(markProg, "uFade"), 1f)
            glDrawArrays(GL_POINTS, markCountries + markStations, markLights)
            glUniform1f(glGetUniformLocation(markProg, "uScale"), zoomScale)
        }
        glUniform1f(glGetUniformLocation(markProg, "uFade"), 1f - stationsIn * 0.85f)
        if (showLights && markCountries > 0) glDrawArrays(GL_POINTS, 0, markCountries)
        if (showLights && markStations > 0 && stationsIn > 0.01f) {
            glUniform1f(glGetUniformLocation(markProg, "uFade"), stationsIn)
            glDrawArrays(GL_POINTS, markCountries, markStations)
        }
        if (dayNight && sunMark) drawSun()
        val pulsing = drawPulses(sc, zoomScale, stationsIn)
        glDisableVertexAttribArray(1); glDisableVertexAttribArray(2)

        if (showLabels) drawLabels(sc, d, stationsIn, dt)
        glDepthMask(true)

        capture?.let { cb ->
            capture = null
            val buf = java.nio.ByteBuffer.allocateDirect(w * h * 4).order(java.nio.ByteOrder.nativeOrder())
            glReadPixels(0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, buf)
            val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); buf.rewind(); bmp.copyPixelsFromBuffer(buf)
            val flip = android.graphics.Matrix().apply { preScale(1f, -1f) }
            cb(android.graphics.Bitmap.createBitmap(bmp, 0, 0, w, h, flip, false))
        }
        lastCpuMs = ((System.nanoTime() - now) / 1e6).toFloat()
        if (first) {
            first = false
            loadHiRes() // the detailed pictures take a processor core for a while: only once the globe is on screen
            onFirstFrame()
            Log.i(TAG, "GlobeFirstFrame ms_since_process_start=${SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()}")
        }
        if (!hidden && (animating || pulsing || labelsMoving || pendingHiRes != null || labelsPending || shifting)) requestRender()
        else last = 0L
    }

    private fun markUniforms(p: Int, scale: Float) {
        glUniformMatrix4fv(glGetUniformLocation(p, "uVP"), 1, false, vp, 0)
        glUniform3f(glGetUniformLocation(p, "uEye"), eye[0], eye[1], eye[2])
        glUniform1f(glGetUniformLocation(p, "uScale"), scale)
    }

    private fun drawSun() {
        if (sunDirty) {
            sunDirty = false
            sunBuf.position(0)
            sunBuf.put(sun[0] * 1.002f).put(sun[1] * 1.002f).put(sun[2] * 1.002f).put(1f).put(0.847f).put(0.42f).put(1f).put(22f).put(0f)
            sunBuf.position(0)
            glBindBuffer(GL_ARRAY_BUFFER, sunVbo); glBufferData(GL_ARRAY_BUFFER, 36, sunBuf, GL_DYNAMIC_DRAW)
        }
        glUseProgram(sunProg)
        markUniforms(sunProg, density)
        glUniform1f(glGetUniformLocation(sunProg, "uFade"), 1f)
        glBindBuffer(GL_ARRAY_BUFFER, sunVbo)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 36, 0)
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 36, 12)
        glVertexAttribPointer(2, 2, GL_FLOAT, false, 36, 28)
        glDrawArrays(GL_POINTS, 0, 1)
    }

    /** Paints the country colouring into an equirectangular picture (the earth's UV), on a worker thread. */
    private fun buildFill(fill: Map<String, Int>) {
        Thread({
            try {
                val W = 1024; val H = 512
                val bmp = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888)
                val cv = android.graphics.Canvas(bmp)
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { style = android.graphics.Paint.Style.FILL }
                for ((num, argb) in fill) {
                    val rings = geo.shapes[num] ?: continue
                    val path = android.graphics.Path().apply { fillType = android.graphics.Path.FillType.EVEN_ODD }
                    for (r in rings) {
                        val n = r.size / 2; if (n < 3) continue
                        var prev = r[0]
                        for (i in 0 until n) {
                            var lo = r[i * 2]; while (lo - prev > 180f) lo -= 360f; while (lo - prev < -180f) lo += 360f; prev = lo
                            val x = (lo + 180f) / 360f * W; val y = (90f - r[i * 2 + 1]) / 180f * H
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        path.close()
                    }
                    paint.color = argb
                    for (shift in intArrayOf(-W, 0, W)) { cv.save(); cv.translate(shift.toFloat(), 0f); cv.drawPath(path, paint); cv.restore() }
                }
                pendingFill?.recycle()
                pendingFill = bmp
                requestRender()
            } catch (e: Throwable) { Log.w(TAG, "country fill: $e") }
        }, "globe-fill").apply { priority = Thread.MIN_PRIORITY }.start()
    }

    private fun drawPulses(sc: Scene, scale: Float, stationsIn: Float): Boolean {
        val items = ArrayList<FloatArray>()
        sc.countries.firstOrNull { it.cc == sc.selectedCc }?.let { m -> items += floatArrayOf(m.x, m.y, m.z, 1f, 0.71f, 0.28f, 1f - stationsIn * 0.7f, 30f, 0f) }
        if (sc.playingLive && !still) sc.playingId?.let { id ->
            sc.lights.firstOrNull { it.id == id }?.let { m -> items += floatArrayOf(m.x, m.y, m.z, 1f, 0.3f, 0.3f, max(stationsIn, 0.6f), 26f, 0f) }
        }
        if (items.isEmpty()) return false
        val buf = GL.floats(items.flatMap { it.toList() }.toFloatArray())
        glBindBuffer(GL_ARRAY_BUFFER, pulseVbo)
        glBufferData(GL_ARRAY_BUFFER, items.size * 36, buf, GL_STREAM_DRAW)
        glUseProgram(pulseProg)
        markUniforms(pulseProg, scale)
        glUniform1f(glGetUniformLocation(pulseProg, "uFade"), 1f)
        glUniform1f(glGetUniformLocation(pulseProg, "uT"), ((SystemClock.uptimeMillis() % 1800) / 1800f))
        glVertexAttribPointer(0, 3, GL_FLOAT, false, 36, 0)
        glVertexAttribPointer(1, 4, GL_FLOAT, false, 36, 12)
        glVertexAttribPointer(2, 2, GL_FLOAT, false, 36, 28)
        glDrawArrays(GL_POINTS, 0, items.size)
        return !still
    }

    private fun buildMarkers(sc: Scene) {
        builtVersion = sc.version
        val all = sc.countries + sc.stations + sc.lights
        if (sc.fillKey != fillKey) { fillKey = sc.fillKey; if (fillKey.isEmpty()) pendingFillOff = true else buildFill(sc.fill) }
        val a = FloatArray(all.size * 9)
        for ((i, m) in all.withIndex()) {
            val o = i * 9; val c = m.color
            a[o] = m.x * 1.001f; a[o + 1] = m.y * 1.001f; a[o + 2] = m.z * 1.001f
            a[o + 3] = ((c shr 16) and 255) / 255f; a[o + 4] = ((c shr 8) and 255) / 255f; a[o + 5] = (c and 255) / 255f
            a[o + 6] = ((c ushr 24) and 255) / 255f
            a[o + 7] = m.size; a[o + 8] = if (m.fadesWithStations) 1f else 0f
        }
        glBindBuffer(GL_ARRAY_BUFFER, markVbo)
        glBufferData(GL_ARRAY_BUFFER, max(4, a.size * 4), GL.floats(a.copyOf(max(1, a.size))), GL_DYNAMIC_DRAW)
        markCountries = sc.countries.size; markStations = sc.stations.size; markLights = sc.lights.size
        // selected country outline
        val pts = ArrayList<Float>()
        for (r in sc.selectedRings) {
            val n = r.size / 2
            for (i in 0 until n) {
                val j = (i + 1) % n
                for (k in intArrayOf(i, j)) {
                    val la = Math.toRadians(r[k * 2 + 1].toDouble()); val lo = Math.toRadians(r[k * 2].toDouble())
                    pts += (cos(la) * sin(lo) * 1.0015).toFloat(); pts += (sin(la) * 1.0015).toFloat(); pts += (cos(la) * cos(lo) * 1.0015).toFloat()
                }
            }
        }
        outlineCount = pts.size / 3
        if (outlineCount > 0) {
            glBindBuffer(GL_ARRAY_BUFFER, outlineVbo)
            glBufferData(GL_ARRAY_BUFFER, pts.size * 4, GL.floats(pts.toFloatArray()), GL_DYNAMIC_DRAW)
        }
        labelAlpha.keys.retainAll(all.map { it.id }.toSet())
    }

    // ---------- labels: placed greedily by priority, never overlapping, faded in and out ----------
    private val labelAlpha = HashMap<String, Float>()
    private var labelsMoving = false
    private var labelsPending = false
    private val placed = ArrayList<FloatArray>()
    private val tmp = FloatArray(4); private val out = FloatArray(4)

    private fun drawLabels(sc: Scene, d: Double, stationsIn: Float, dt: Double) {
        val countryAlpha = 1f - stationsIn * 0.6f
        class Cand(val m: Marker, val sx: Float, val sy: Float, val pri: Float, val style: Int, val alpha: Float)
        val cands = ArrayList<Cand>(256)
        fun consider(m: Marker, baseAlpha: Float, style: Int) {
            if (baseAlpha < 0.05f) return
            val f = (m.x * (eye[0] - m.x) + m.y * (eye[1] - m.y) + m.z * (eye[2] - m.z)) /
                sqrt((eye[0] - m.x).pow(2) + (eye[1] - m.y).pow(2) + (eye[2] - m.z).pow(2))
            if (f < 0.12f) return
            tmp[0] = m.x; tmp[1] = m.y; tmp[2] = m.z; tmp[3] = 1f
            Matrix.multiplyMV(out, 0, vp, 0, tmp, 0)
            if (out[3] <= 0f) return
            val sx = (out[0] / out[3] * 0.5f + 0.5f) * w; val sy = (0.5f - out[1] / out[3] * 0.5f) * h
            if (sx < -100 || sx > w + 100 || sy < -50 || sy > h + 50) return
            val shown = (labelAlpha[m.id] ?: 0f) > 0.5f
            val pri = m.priority + (if (shown) 0.6f else 0f) + (if (style == 2) 100f else 0f)
            cands += Cand(m, sx, sy, pri, style, baseAlpha * smooth(0.12, 0.3, f.toDouble()).toFloat())
        }
        for (m in sc.countries) consider(m, if (m.fadesWithStations) countryAlpha else 1f, if (m.cc == sc.selectedCc) 2 else 0)
        if (stationsIn > 0.05f) for (m in sc.stations) consider(m, stationsIn, if (m.id == sc.playingId) 2 else 1)
        cands.sortByDescending { it.pri }

        placed.clear()
        textBuf.position(0)
        var quads = 0
        val k = min(1.0, dt * 9).toFloat()
        labelsMoving = false
        labelsPending = false
        val seen = HashSet<String>()
        val pad = 3 * density
        for (c in cands) {
            if (quads >= MAX_LABELS) break
            val e = labels.get(c.m.label, c.style)
            if (e == null) { labelsPending = true; continue }
            val off = c.m.size * density * 0.5f + 1 * density
            val x0 = c.sx - e.w / 2f; val y0 = c.sy + off; val x1 = x0 + e.w; val y1 = y0 + e.h
            val edge = 4 * density
            if (y0 < blockTop || (blockBottom > 0f && y1 > blockBottom) || x0 < edge || x1 > w - edge ||
                blockRects.any { r -> x0 < r[2] && x1 > r[0] && y0 < r[3] && y1 > r[1] }) { labelAlpha.remove(c.m.id); continue }
            val fits = placed.none { p -> x0 < p[2] + pad && x1 > p[0] - pad && y0 < p[3] + pad && y1 > p[1] - pad }
            val target = if (fits) 1f else 0f
            val cur = labelAlpha[c.m.id] ?: 0f
            val a = cur + (target - cur) * k
            labelAlpha[c.m.id] = a
            seen += c.m.id
            if (abs(target - a) > 0.02f) labelsMoving = true
            if (fits) placed += floatArrayOf(x0, y0, x1, y1)
            else if (a < 0.03f) continue
            else if (placed.any { p -> x0 < p[2] && x1 > p[0] && y0 < p[3] && y1 > p[1] }) continue
            val al = a * c.alpha
            if (al < 0.01f) continue
            putQuad(x0, y0, x1, y1, e, al); quads++
        }
        for (key in labelAlpha.keys.toList()) if (key !in seen) labelAlpha.remove(key)
        labels.pump()
        if (quads == 0) return
        textBuf.position(0)
        glUseProgram(textProg)
        glUniform2f(glGetUniformLocation(textProg, "uScreen"), w.toFloat(), h.toFloat())
        glActiveTexture(GL_TEXTURE0); glBindTexture(GL_TEXTURE_2D, labels.tex)
        glUniform1i(glGetUniformLocation(textProg, "uTex"), 0)
        glBindBuffer(GL_ARRAY_BUFFER, textVbo)
        glBufferData(GL_ARRAY_BUFFER, quads * 6 * 5 * 4, textBuf, GL_STREAM_DRAW)
        glEnableVertexAttribArray(1); glEnableVertexAttribArray(2)
        glVertexAttribPointer(0, 2, GL_FLOAT, false, 20, 0)
        glVertexAttribPointer(1, 2, GL_FLOAT, false, 20, 8)
        glVertexAttribPointer(2, 1, GL_FLOAT, false, 20, 16)
        glDrawArrays(GL_TRIANGLES, 0, quads * 6)
        glDisableVertexAttribArray(1); glDisableVertexAttribArray(2)
    }

    private fun putQuad(x0: Float, y0: Float, x1: Float, y1: Float, e: LabelAtlas.Entry, a: Float) {
        // snap to whole pixels so text stays crisp while the globe turns
        val sx0 = round(x0); val sy0 = round(y0); val sx1 = sx0 + (x1 - x0); val sy1 = sy0 + (y1 - y0)
        val v = floatArrayOf(
            sx0, sy0, e.u0, e.v0, a, sx1, sy0, e.u1, e.v0, a, sx0, sy1, e.u0, e.v1, a,
            sx1, sy0, e.u1, e.v0, a, sx1, sy1, e.u1, e.v1, a, sx0, sy1, e.u0, e.v1, a)
        textBuf.put(v)
    }

    private fun buildGraticule() {
        val pts = ArrayList<Float>()
        fun p(la: Double, lo: Double) { val a = Math.toRadians(la); val o = Math.toRadians(lo); pts += (cos(a) * sin(o) * 1.0006).toFloat(); pts += (sin(a) * 1.0006).toFloat(); pts += (cos(a) * cos(o) * 1.0006).toFloat() }
        for (la in -75..75 step 15) for (lo in -180 until 180 step 3) { p(la.toDouble(), lo.toDouble()); p(la.toDouble(), lo + 3.0) }
        for (lo in -180 until 180 step 15) for (la in -84 until 84 step 3) { p(la.toDouble(), lo.toDouble()); p(la + 3.0, lo.toDouble()) }
        gratVbo = GL.buffer(GL_ARRAY_BUFFER, GL.floats(pts.toFloatArray()), pts.size * 4); gratCount = pts.size / 3
    }

    private fun sceneArc(sc: Scene) {
        val a = sc.arcFrom; val b = sc.arcTo
        val key = if (a != null && b != null) "${a.first},${a.second},${b.first},${b.second}" else ""
        if (key == arcKey) return
        arcKey = key
        if (a == null || b == null) { arcCount = 0; return }
        val va = Camera.vec(a.first, a.second); val vb = Camera.vec(b.first, b.second)
        val n = 64; val pts = FloatArray(n * 2 * 3); var o = 0
        val ang = Camera.greatCircle(a.first, a.second, b.first, b.second)
        for (i in 0 until n) for (k in intArrayOf(i, i + 1)) {
            if (i % 2 == 1) { pts[o++] = 0f; pts[o++] = 0f; pts[o++] = 0f; continue } // dashed: every other segment collapses
            val t = k.toDouble() / n; val p = Camera.slerp(va, vb, t); val lift = 1.002 + sin(PI * t) * min(0.12, ang * 0.08)
            pts[o++] = (p[0] * lift).toFloat(); pts[o++] = (p[1] * lift).toFloat(); pts[o++] = (p[2] * lift).toFloat()
        }
        if (arcVbo == 0) arcVbo = IntArray(1).also { glGenBuffers(1, it, 0) }[0]
        glBindBuffer(GL_ARRAY_BUFFER, arcVbo); glBufferData(GL_ARRAY_BUFFER, pts.size * 4, GL.floats(pts), GL_DYNAMIC_DRAW); arcCount = n * 2
    }

    // ---------- static geometry ----------
    private fun buildEarth() {
        val lonSeg = 192; val latSeg = 96
        val v = FloatArray((lonSeg + 1) * (latSeg + 1) * 5)
        var o = 0
        for (j in 0..latSeg) {
            val lat = PI / 2 - PI * j / latSeg
            for (i in 0..lonSeg) {
                val lon = -PI + 2 * PI * i / lonSeg
                v[o++] = (cos(lat) * sin(lon)).toFloat(); v[o++] = sin(lat).toFloat(); v[o++] = (cos(lat) * cos(lon)).toFloat()
                v[o++] = i.toFloat() / lonSeg; v[o++] = j.toFloat() / latSeg
            }
        }
        val idx = ShortArray(lonSeg * latSeg * 6); o = 0
        for (j in 0 until latSeg) for (i in 0 until lonSeg) {
            val a = j * (lonSeg + 1) + i; val b = a + lonSeg + 1
            idx[o++] = a.toShort(); idx[o++] = b.toShort(); idx[o++] = (a + 1).toShort()
            idx[o++] = (a + 1).toShort(); idx[o++] = b.toShort(); idx[o++] = (b + 1).toShort()
        }
        earthVbo = GL.buffer(GL_ARRAY_BUFFER, GL.floats(v), v.size * 4)
        earthIbo = GL.buffer(GL_ELEMENT_ARRAY_BUFFER, GL.shorts(idx), idx.size * 2)
        earthCount = idx.size
    }

    private fun buildStars() {
        val rnd = java.util.Random(7)
        val n = 2600; val a = FloatArray(n * 5)
        for (i in 0 until n) {
            var x: Double; var y: Double; var z: Double; var l: Double
            do { x = rnd.nextGaussian(); y = rnd.nextGaussian(); z = rnd.nextGaussian(); l = sqrt(x * x + y * y + z * z) } while (l < 1e-6)
            val m = rnd.nextDouble()
            a[i * 5] = (x / l).toFloat(); a[i * 5 + 1] = (y / l).toFloat(); a[i * 5 + 2] = (z / l).toFloat()
            a[i * 5 + 3] = (1.2 + 2.4 * m.pow(6)).toFloat()
            a[i * 5 + 4] = (0.25 + 0.75 * m.pow(3)).toFloat()
        }
        starVbo = GL.buffer(GL_ARRAY_BUFFER, GL.floats(a), a.size * 4); starCount = n
    }

    private fun buildBorders() {
        val pts = ArrayList<Float>()
        for (l in geo.borders) {
            val n = l.size / 2
            for (i in 0 until n - 1) for (k in intArrayOf(i, i + 1)) {
                val la = Math.toRadians(l[k * 2 + 1].toDouble()); val lo = Math.toRadians(l[k * 2].toDouble())
                pts += (cos(la) * sin(lo) * 1.0008).toFloat(); pts += (sin(la) * 1.0008).toFloat(); pts += (cos(la) * cos(lo) * 1.0008).toFloat()
            }
        }
        borderVbo = GL.buffer(GL_ARRAY_BUFFER, GL.floats(pts.toFloatArray()), pts.size * 4); borderCount = pts.size / 3
    }

    // ---------- frame statistics ----------
    private var lastCpuMs = 0f
    private val cpuTimes = FloatArray(512)
    private fun recordFrame(ms: Float, cpu: Float) {
        cpuTimes[fi % cpuTimes.size] = cpu
        frameTimes[fi % frameTimes.size] = ms; fi++
        val now = SystemClock.uptimeMillis()
        if (statStart == 0L) statStart = now
        if (now - statStart >= 2000 && fi >= 30) {
            val n = min(fi, frameTimes.size)
            val s = frameTimes.copyOf(n).sorted()
            val avg = s.average()
            val p95 = s[(n * 0.95).toInt().coerceAtMost(n - 1)]
            val vsync = s[n / 2]
            val janks = s.count { it > vsync * 1.6f }
            val cpu = cpuTimes.copyOf(n).sorted()
            val line = "GlobeFPS fps=%.1f avg=%.2fms median=%.2fms p95=%.2fms max=%.2fms janks=%d frames=%d cpu_avg=%.2fms cpu_p95=%.2fms dist=%.2f hires=%b"
                .format(1000 / avg, avg, vsync, p95, s.last(), janks, n, cpu.average(), cpu[(n * 0.95).toInt().coerceAtMost(n - 1)], cam.dist, hiRes)
            Log.i(TAG, line)
            hudText = "%.0f fps · p95 %.1f ms · %d janks".format(1000 / avg, p95, janks)
            onFrameStats?.invoke(hudText)
            fi = 0; statStart = now
        }
    }

    companion object {
        const val TAG = "LiveGlobe"
        const val FOV_MIN = 30.0
        const val MAX_LABELS = 90
        private fun rgb(c: Int) = floatArrayOf(((c shr 16) and 255) / 255f, ((c shr 8) and 255) / 255f, (c and 255) / 255f)
        /** globe.js SKINS, per skin: land, sea (centre), sea (edge), border, glow, then (unused, night shade, city lights) */
        private fun skinOf(land: Int, sea0: Int, sea1: Int, border: Int, glow: Int, shade: Float, city: Float) =
            rgb(land) + rgb(sea0) + rgb(sea1) + rgb(border) + rgb(glow) + floatArrayOf(0f, shade, city)
        val SKINS = arrayOf(
            skinOf(0x26365f, 0x1b2b5e, 0x0b1124, 0xd9e6ff, 0x6082ff, 0.1f, 1f),           // night: the photo; only the rim and borders read these
            skinOf(0x86c995, 0x3d8fe0, 0x0e3f80, 0x3f8a57, 0x78beff, 0.5f, 0.55f),        // ocean
            skinOf(0x5a5d64, 0x2c2e33, 0x121316, 0x868a93, 0xc8c8d2, 0.5f, 0.5f),         // mono
            skinOf(0x0e1120, 0x0a0d22, 0x02030a, 0x5affe6, 0x5affe6, 0.62f, 0.85f),       // neon
            skinOf(0xcfc1a0, 0xf6f1e4, 0xe0d6bd, 0x8a7b5c, 0xaa966e, 0.78f, 0f),          // paper
        )
        val SKIN_IDS = listOf("night", "ocean", "mono", "neon", "paper")
        fun smooth(e0: Double, e1: Double, x: Double): Double { val t = ((x - e0) / (e1 - e0)).coerceIn(0.0, 1.0); return t * t * (3 - 2 * t) }
    }
}
