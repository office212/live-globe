package com.office212.liveglobe.playback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/*
 * The website's sound (js/fx.js), done natively. The site builds a Web Audio graph:
 *   source → 5 biquads → gain (boost) → mono → stereo panner → analyser → speakers
 * Here the same chain runs as a Media3 AudioProcessor inside the player, so it applies to every station
 * (the site has to fall back to plain playback for stations that refuse cross-origin processing; a phone never does).
 * The filters use the Web Audio formulas, so a preset sounds the same in both.
 */

/** The five bands of the site: frequency, filter type, Hebrew and English name. */
object Eq {
    val BANDS = listOf(Triple(60, "lowshelf", "בס" to "Bass"), Triple(250, "peaking", "נמוכים" to "Low"), Triple(1000, "peaking", "אמצע" to "Mid"),
        Triple(4000, "peaking", "גבוהים" to "High"), Triple(12000, "highshelf", "טרבל" to "Treble"))
    /** fx.js PRESETS, in the site's order, with its exact Hebrew names */
    val PRESETS = linkedMapOf(
        "flat" to Triple("ללא", "None", intArrayOf(0, 0, 0, 0, 0)),
        "bass" to Triple("בס מוגבר", "Bass boost", intArrayOf(7, 4, 0, 0, 1)),
        "vocal" to Triple("דיבור ברור", "Clear speech", intArrayOf(-3, -1, 4, 5, 1)),
        "treble" to Triple("טרבל מוגבר", "Treble boost", intArrayOf(0, 0, 1, 4, 7)),
        "rock" to Triple("רוק", "Rock", intArrayOf(5, 2, -2, 3, 5)),
        "night" to Triple("לילה שקט", "Quiet night", intArrayOf(-5, -2, 1, 1, -3)),
        "classic" to Triple("קלאסי", "Classical", intArrayOf(3, 1, 0, 2, 4)),
    )
    fun parse(s: String): IntArray { val p = s.split(',').map { it.trim().toFloatOrNull()?.toInt() ?: 0 }; return IntArray(5) { (p.getOrElse(it) { 0 }).coerceIn(-12, 12) } }
    fun format(v: IntArray) = v.joinToString(",")
}

/** A biquad with the Web Audio API's coefficient formulas (transposed direct form II, one state per channel). */
class Biquad(channels: Int = 2) {
    private var b0 = 1.0; private var b1 = 0.0; private var b2 = 0.0; private var a1 = 0.0; private var a2 = 0.0
    private val z1 = DoubleArray(channels); private val z2 = DoubleArray(channels)
    var bypass = true; private set

    fun set(type: String, freq: Double, sampleRate: Int, gainDb: Double = 0.0, q: Double = 1.0) {
        val f = min(freq, sampleRate * 0.45)
        val w0 = 2 * PI * f / sampleRate; val cw = cos(w0); val sw = sin(w0)
        val a = 10.0.pow(gainDb / 40)
        var nb0: Double; var nb1: Double; var nb2: Double; var na0: Double; var na1: Double; var na2: Double
        when (type) {
            "peaking" -> { val al = sw / (2 * q); nb0 = 1 + al * a; nb1 = -2 * cw; nb2 = 1 - al * a; na0 = 1 + al / a; na1 = -2 * cw; na2 = 1 - al / a }
            "lowshelf" -> { val al = sw / 2 * sqrt(2.0); val s = 2 * sqrt(a) * al
                nb0 = a * ((a + 1) - (a - 1) * cw + s); nb1 = 2 * a * ((a - 1) - (a + 1) * cw); nb2 = a * ((a + 1) - (a - 1) * cw - s)
                na0 = (a + 1) + (a - 1) * cw + s; na1 = -2 * ((a - 1) + (a + 1) * cw); na2 = (a + 1) + (a - 1) * cw - s }
            "highshelf" -> { val al = sw / 2 * sqrt(2.0); val s = 2 * sqrt(a) * al
                nb0 = a * ((a + 1) + (a - 1) * cw + s); nb1 = -2 * a * ((a - 1) + (a + 1) * cw); nb2 = a * ((a + 1) + (a - 1) * cw - s)
                na0 = (a + 1) - (a - 1) * cw + s; na1 = 2 * ((a - 1) - (a + 1) * cw); na2 = (a + 1) - (a - 1) * cw - s }
            "bandpass" -> { val al = sw / (2 * q); nb0 = al; nb1 = 0.0; nb2 = -al; na0 = 1 + al; na1 = -2 * cw; na2 = 1 - al }
            "highpass" -> { val al = sw / (2 * 10.0.pow(q / 20)); nb0 = (1 + cw) / 2; nb1 = -(1 + cw); nb2 = (1 + cw) / 2; na0 = 1 + al; na1 = -2 * cw; na2 = 1 - al }
            else -> { nb0 = 1.0; nb1 = 0.0; nb2 = 0.0; na0 = 1.0; na1 = 0.0; na2 = 0.0 }
        }
        b0 = nb0 / na0; b1 = nb1 / na0; b2 = nb2 / na0; a1 = na1 / na0; a2 = na2 / na0
        bypass = (type == "peaking" || type.endsWith("shelf")) && gainDb == 0.0
    }

    fun process(x: Double, ch: Int = 0): Double {
        val y = b0 * x + z1[ch]
        z1[ch] = b1 * x - a1 * y + z2[ch]
        z2[ch] = b2 * x - a2 * y
        return y
    }
    fun clear() { z1.fill(0.0); z2.fill(0.0) }
}

/**
 * What the visualiser draws, published by the player's audio thread for the full player in the same process.
 * Values are 0..1 like the site's analyser bytes / 255: [freq] from getByteFrequencyData (fftSize 256, smoothing .82,
 * −100..−30 dB), [wave] from getByteTimeDomainData (0.5 = silence).
 */
object SoundLevels {
    val freq = FloatArray(128)
    val wave = FloatArray(128) { 0.5f }
    @Volatile var stamp = 0L
    /** something arrived in the last half second */
    fun live() = System.nanoTime() - stamp < 500_000_000L
    /** fills in a still frame (screenshots, previews) */
    fun demo() {
        for (i in freq.indices) freq[i] = (0.86f - i / 150f + 0.12f * sin(i * 0.7f)).coerceIn(0f, 1f) * if (i < 90) 1f else 0.2f
        for (i in wave.indices) wave[i] = 0.5f + 0.3f * sin(i / 128f * 2 * PI.toFloat() * 3) * sin(i / 128f * PI.toFloat())
        stamp = System.nanoTime() + 3_600_000_000_000L
    }
}

/** The effect chain inside ExoPlayer: equaliser, boost, mono, balance, the 0.9 s fade-in, and the analyser tap. */
@androidx.annotation.OptIn(UnstableApi::class)
class FxProcessor : BaseAudioProcessor() {
    /** the visualiser refreshes by this clock; a test drives it by the sound's own time */
    internal var clock: () -> Long = System::nanoTime
    @Volatile var enabled = false
    @Volatile var boost = 1f
    @Volatile var pan = 0f
    @Volatile var mono = false
    @Volatile private var gains = IntArray(5)
    @Volatile private var version = 0
    @Volatile private var fadeArmed = false
    @Volatile var fadeOn = true

    private var applied = -1
    private var filters: List<Biquad> = emptyList()
    private var fadePos = Int.MAX_VALUE; private var fadeLen = 1

    // analyser
    private val ring = FloatArray(256); private var ringPos = 0; private var lastFft = 0L
    private val re = DoubleArray(256); private val im = DoubleArray(256); private val smooth = DoubleArray(128)
    private val window = DoubleArray(256) { val a = 0.16; val x = 2 * PI * it / 256; (1 - a) / 2 - 0.5 * cos(x) + a / 2 * cos(2 * x) }

    fun setEq(g: IntArray) { gains = g.copyOf(); version++ }
    /** the next sound to come through starts from silence and rises over 0.9 s (fx.js ramp(0, volume, 900)) */
    fun armFade() { if (fadeOn) fadeArmed = true }

    override fun onConfigure(f: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (f.encoding != C.ENCODING_PCM_16BIT && f.encoding != C.ENCODING_PCM_FLOAT) return AudioProcessor.AudioFormat.NOT_SET
        return f
    }

    override fun onFlush() {
        val f = inputAudioFormat
        filters = List(5) { Biquad(max(1, f.channelCount)) }; applied = -1
        fadeLen = max(1, (f.sampleRate * 0.9).toInt())
    }

    override fun queueInput(input: ByteBuffer) {
        val f = inputAudioFormat
        val n = input.remaining()
        if (n == 0) return
        val out = replaceOutputBuffer(n)
        val ch = f.channelCount
        val float = f.encoding == C.ENCODING_PCM_FLOAT
        val frames = n / f.bytesPerFrame
        if (applied != version || filters.size != 5) {
            if (filters.size != 5) filters = List(5) { Biquad(max(1, ch)) }
            val g = gains
            Eq.BANDS.forEachIndexed { i, b -> filters[i].set(b.second, b.first.toDouble(), f.sampleRate, g[i].toDouble(), 1.0) }
            applied = version
        }
        if (fadeArmed) { fadeArmed = false; fadePos = 0; fadeLen = max(1, (f.sampleRate * 0.9).toInt()) }
        val on = enabled; val boostV = boost.toDouble(); val panV = pan.toDouble(); val monoV = mono && ch == 2
        val s = DoubleArray(ch)
        for (fr in 0 until frames) {
            for (c in 0 until ch) s[c] = if (float) input.float.toDouble() else input.short / 32768.0
            if (on) {
                for (c in 0 until ch) {
                    var x = s[c]
                    for (b in filters) if (!b.bypass) x = b.process(x, c)
                    s[c] = x * boostV
                }
                if (ch == 2) {
                    if (monoV) { val m = (s[0] + s[1]) / 2; s[0] = m; s[1] = m }
                    if (panV != 0.0) { // Web Audio StereoPannerNode, stereo input
                        val l = s[0]; val r = s[1]
                        if (panV <= 0) { val x = (panV + 1) * PI / 2; s[0] = l + r * cos(x); s[1] = r * sin(x) }
                        else { val x = panV * PI / 2; s[0] = l * cos(x); s[1] = r + l * sin(x) }
                    }
                }
            }
            if (fadePos < fadeLen) { val g = fadePos.toDouble() / fadeLen; for (c in 0 until ch) s[c] *= g; fadePos++ }
            if (on) { var m = 0.0; for (c in 0 until ch) m += s[c]; tap((m / ch).toFloat()) }
            for (c in 0 until ch) {
                val v = s[c].coerceIn(-1.0, 1.0)
                if (float) out.putFloat(v.toFloat()) else out.putShort((v * 32767).toInt().toShort())
            }
        }
        input.position(input.limit())
        out.flip()
    }

    private fun tap(v: Float) {
        ring[ringPos] = v; ringPos = (ringPos + 1) and 255
        if (ringPos != 0) return
        val now = clock()
        if (now - lastFft < 15_000_000L) return
        lastFft = now
        for (i in 0 until 256) { re[i] = ring[i] * window[i]; im[i] = 0.0 }
        fft(re, im)
        val fq = SoundLevels.freq
        for (k in 0 until 128) {
            val mag = sqrt(re[k] * re[k] + im[k] * im[k]) / 256
            smooth[k] = 0.82 * smooth[k] + 0.18 * mag
            val db = 20 * log10(max(smooth[k], 1e-12))
            fq[k] = ((db + 100) / 70).coerceIn(0.0, 1.0).toFloat()
        }
        val w = SoundLevels.wave
        for (i in 0 until 128) w[i] = (0.5f + ring[128 + i] / 2).coerceIn(0f, 1f)
        SoundLevels.stamp = now
    }

    override fun onReset() { fadePos = Int.MAX_VALUE; smooth.fill(0.0) }

    companion object {
        /** in-place radix-2 FFT */
        fun fft(re: DoubleArray, im: DoubleArray) {
            val n = re.size
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
                j = j xor bit
                if (i < j) { var t = re[i]; re[i] = re[j]; re[j] = t; t = im[i]; im[i] = im[j]; im[j] = t }
            }
            var len = 2
            while (len <= n) {
                val ang = -2 * PI / len; val wr = cos(ang); val wi = sin(ang)
                var i = 0
                while (i < n) {
                    var cr = 1.0; var ci = 0.0
                    for (k in 0 until len / 2) {
                        val ur = re[i + k]; val ui = im[i + k]
                        val vr = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                        val vi = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                        re[i + k] = ur + vr; im[i + k] = ui + vi
                        re[i + k + len / 2] = ur - vr; im[i + k + len / 2] = ui - vi
                        val nr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = nr
                    }
                    i += len
                }
                len = len shl 1
            }
        }
    }
}

/** Noise of the kinds fx.js makes: white, pink (Paul Kellet's filter), brown (leaky integrator). */
class NoiseGen(private val type: String, seed: Long = System.nanoTime()) {
    private var b0 = 0.0; private var b1 = 0.0; private var b2 = 0.0; private var last = 0.0
    private val rnd = Random(seed)
    fun next(): Double {
        val w = rnd.nextDouble() * 2 - 1
        return when (type) {
            "pink" -> { b0 = 0.99765 * b0 + w * 0.099046; b1 = 0.963 * b1 + w * 0.2965164; b2 = 0.57 * b2 + w * 1.0526913; (b0 + b1 + b2 + w * 0.1848) * 0.2 }
            "brown" -> { last = (last + 0.02 * w) / 1.02; last * 3.2 }
            else -> w * 0.5
        }
    }
}

private fun mediaAttrs() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
private const val RATE = 44100

/** The tuning sound: half a second of dial static, a band-pass sweeping 500 → 4200 Hz (fx.js tuneSound). */
object TuneSound {
    fun render(volume: Float): ShortArray {
        val n = (RATE * 0.42).toInt()
        val out = ShortArray(n)
        val g = NoiseGen("white"); val bp = Biquad(1)
        val v = max(0.001, 0.18 * volume.toDouble())
        for (i in 0 until n) {
            val t = i.toDouble() / RATE
            if (i % 32 == 0) bp.set("bandpass", 500 * (4200.0 / 500).pow(min(1.0, t / 0.32)), RATE, q = 1.4)
            // exponential ramps: 0.0001 → v in 50 ms, then down to 0.0001 at 380 ms
            val env = if (t < 0.05) 0.0001 * (v / 0.0001).pow(t / 0.05) else if (t < 0.38) v * (0.0001 / v).pow((t - 0.05) / 0.33) else 0.0001
            out[i] = (bp.process(g.next()) * env * 32767).coerceIn(-32767.0, 32767.0).toInt().toShort()
        }
        return out
    }

    fun play(volume: Float) {
        Thread {
            try {
                val pcm = render(volume)
                val t = AudioTrack.Builder().setAudioAttributes(mediaAttrs())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size * 2).build()
                t.write(pcm, 0, pcm.size); t.play()
                Thread.sleep(600); t.release()
            } catch (_: Exception) { /* sound effects are optional */ }
        }.apply { isDaemon = true }.start()
    }
}

/**
 * The background noise mixer (fx.js setNoise): white, pink, brown, rain, sea waves, wind, generated on the phone and
 * played on its own track beside the radio, so it carries on with the screen off. One per app process.
 */
object NoiseEngine {
    /** fx.js NOISES, in order: key, Hebrew, English */
    val KINDS = listOf(Triple("", "כבוי", "Off"), Triple("white", "רעש לבן", "White noise"), Triple("pink", "רעש ורוד", "Pink noise"),
        Triple("brown", "רעש חום", "Brown noise"), Triple("rain", "גשם", "Rain"), Triple("ocean", "גלי ים", "Sea waves"), Triple("wind", "רוח", "Wind"))
    fun label(key: String, he: Boolean) = KINDS.firstOrNull { it.first == key }?.let { if (he) it.second else it.third } ?: (if (he) "כבוי" else "Off")

    /** what plays now ("" = nothing); Compose state, changed on the main thread */
    var current by mutableStateOf(""); private set
    @Volatile private var vol = 0.35f
    @Volatile private var track: AudioTrack? = null
    @Volatile private var worker: Thread? = null

    fun volume(v: Float) { vol = v.coerceIn(0f, 1f); try { track?.setVolume(vol) } catch (_: Exception) {} }

    fun set(type: String, volume: Float) {
        stopWorker()
        current = type; vol = volume.coerceIn(0f, 1f)
        if (type.isEmpty()) return
        val th = Thread({ run(type) }, "lg-noise").apply { isDaemon = true; priority = Thread.MAX_PRIORITY }
        worker = th; th.start()
    }

    fun stop() = set("", vol)

    /** the worker owns its track: it is silenced here at once and released by the worker within one block (~50 ms) */
    private fun stopWorker() {
        worker = null
        track?.let { t -> try { t.setVolume(0f) } catch (_: Exception) {} }
        track = null
    }

    /** one endless voice of the given kind, sample by sample */
    class Voice(private val type: String, seed: Long = System.nanoTime()) {
        private val gen = NoiseGen(when (type) { "rain" -> "pink"; "ocean" -> "brown"; "wind" -> "white"; else -> type }, seed)
        private val filter = Biquad(1)
        private var i = 0L
        init { if (type == "rain") filter.set("highpass", 900.0, RATE, q = 1.0) }
        fun next(): Double {
            val t = i++.toDouble() / RATE
            val x = gen.next()
            return when (type) {
                "rain" -> filter.process(x)
                "wind" -> { if (i % 64 == 1L) filter.set("bandpass", 420 + 260 * sin(2 * PI * 0.09 * t), RATE, q = 0.7); filter.process(x) }
                "ocean" -> x * (0.55 + 0.45 * sin(2 * PI * 0.11 * t))
                else -> x
            }
        }
        /** what is written to the speaker: the site's formulas peak a little above 1, so leave headroom instead of clipping */
        fun out(): Double { val x = next() * HEADROOM; val a = kotlin.math.abs(x)
            // a gentle knee instead of a hard clip for the rare peak
            return if (a < 0.9) x else kotlin.math.sign(x) * (0.9 + 0.1 * kotlin.math.tanh((a - 0.9) / 0.1)) }
    }
    private const val HEADROOM = 0.5

    private fun run(type: String) {
        val me = Thread.currentThread()
        var t: AudioTrack? = null
        try {
            val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            t = AudioTrack.Builder().setAudioAttributes(mediaAttrs())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(max(min * 2, 8192)).build()
            if (worker !== me) return
            track = t; t.setVolume(vol); t.play()
            val voice = Voice(type)
            val buf = ShortArray(2048)
            while (worker === me) {
                for (k in buf.indices) buf[k] = (voice.out() * 32767).coerceIn(-32767.0, 32767.0).toInt().toShort()
                if (t.write(buf, 0, buf.size) < 0) break
            }
        } catch (_: Exception) { /* the noise is optional; a missing audio device just means silence */ }
        finally { try { t?.stop(); t?.release() } catch (_: Exception) {} }
    }
}
