# Inserts the same launch probe into any version of the app: stage times, main-thread blocking, and tap-to-frame time.
import sys, re
R = 'android/app/src/main/java/com/office212/liveglobe/'
open(R + 'Probe.kt', 'w').write('''package com.office212.liveglobe
import android.os.*
import android.util.Log
import android.view.*
object Probe {
    private var t0 = 0L; private val blocks = ArrayList<Pair<Long, Long>>(); private var msg = 0L; private var last = 0L; private var txt = ""; private val named = ArrayList<String>()
    private fun now() = SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()
    fun mark(s: String) { val n = now(); Log.i("LiveGlobe", "PROBE stage $s at=$n took=${n - last}"); last = n }
    private var g = 0L
    fun gl(s: String) { val n = now(); Log.i("LiveGlobe", "PROBE stage gl-$s at=$n took=${n - g}"); g = n }
    fun start(a: android.app.Activity) {
        last = 0; mark("process-to-activity")
        Looper.getMainLooper().setMessageLogging { l -> if (l.startsWith(">")) { msg = SystemClock.uptimeMillis(); txt = l } else { val d = SystemClock.uptimeMillis() - msg; if (d >= 32) blocks += now() to d; if (d >= 100) named += "end=${now()} ms=$d ${txt.substringAfter("to ").take(150)}" } }
        val h = Handler(Looper.getMainLooper())
        h.postDelayed({ val cb = a.window.callback; a.window.callback = object : Window.Callback by cb {
            override fun dispatchTouchEvent(e: MotionEvent): Boolean {
                if (e.actionMasked == MotionEvent.ACTION_UP) { val up = e.eventTime; Choreographer.getInstance().postFrameCallback { Choreographer.getInstance().postFrameCallback {
                    Log.i("LiveGlobe", "PROBE tap at=${now()} answered_ms=${SystemClock.uptimeMillis() - up}") } } }
                return cb.dispatchTouchEvent(e)
            } } }, 300)
        for ((name, at) in listOf("5s" to 5000L, "10s" to 10000L, "20s" to 20000L)) h.postDelayed({
            Log.i("LiveGlobe", "PROBE main blocked until $name: total=${blocks.sumOf { it.second }} longest=${blocks.maxOfOrNull { it.second } ?: 0} over100=${blocks.count { it.second >= 100 }}"); if (name == "10s") named.forEach { Log.i("LiveGlobe", "PROBE_BLOCK $it") } }, at)
    }
}
''')
p = R + 'MainActivity.kt'; s = open(p).read()
i = s.index('override fun onCreate(savedInstanceState: Bundle?) {'); a = 'super.onCreate(savedInstanceState)\n'; i = s.index(a, i) + len(a)
s = s[:i] + '        Probe.start(this)\n' + s[i:]
for anchor, name in (('        globe = GlobeView(', 'geo-and-font'), ('        radio = Radio(this)', 'globe-view'), ('        state = AppState(', 'radio-connect'), ('        state.onScene =', 'app-state'), ('        state.start(', 'globe-hooks'), ('        val act = Actions(', 'state-start'), ('        setContent {', 'rest-of-create')):
    if anchor in s: s = s.replace(anchor, '        Probe.mark("' + name + '")\n' + anchor, 1)
    else: print('no anchor', name)
open(p, 'w').write(s)

# lab only: readable names, and tracing allowed from the shell
if len(sys.argv) > 1:
    m = 'android/app/src/main/AndroidManifest.xml'; t = open(m).read()
    open(m, 'w').write(t.replace('        <activity\n', '        <profileable android:shell="true" />\n        <activity\n', 1))
    open('android/app/proguard-rules.pro', 'a').write('\n-dontobfuscate\n')

# the GL thread's own start, step by step
g = R + 'globe/GlobeRenderer.kt'; s = open(g).read(); K = 'com.office212.liveglobe.Probe.gl('
i = s.index('override fun onSurfaceCreated'); h, s = s[:i], s[i:]
for anchor, name in (('        GL.detectAnisotropy()', 'surface-ready'), ('        buildEarth(); buildStars()', 'shaders'), ('        quadVbo = GL.buffer', 'geometry'), ('        hiRes = false', 'first-textures'), ('        glClearColor(0.012f', 'label-atlas')):
    if anchor in s: s = s.replace(anchor, '        ' + K + '"' + name + '")\n' + anchor, 1)
    else: print('no anchor', name)
s = s.replace('            first = false\n', '            first = false; ' + K + '"first-draw")\n', 1)
open(g, 'w').write(h + s)
