package top.lmdevs.solitaire.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/** Card sounds. */
enum class Sfx { PLACE, DRAW, DEAL, FLIP, SHUFFLE, UNDO, ERROR, WIN }

/**
 * Sound effects and background music, both synthesised in code (no audio assets):
 * card sounds are shaped noise bursts (paper snap, riffle, slide); the music is a small
 * band of electric piano, vibraphone, bass and soft drums with a touch of reverb.
 */
class AudioEngine(private val context: Context) {

    private val rate = 44100
    private var pool: SoundPool? = null
    private val ids = HashMap<Sfx, Int>()
    private var track: AudioTrack? = null
    private var building = false
    private val rnd = Random(System.nanoTime())

    var sfxOn = true
    var musicOn = true
        private set
    private var inForeground = false

    // ------------------------------------------------------------ effects

    private fun ensurePool() {
        if (pool != null) return
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val p = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(attrs).build()
        pool = p
        for (s in Sfx.values()) {
            try {
                val f = File(context.cacheDir, "sfx2_${s.name}.wav")
                f.writeBytes(wav(synth(s)))
                ids[s] = p.load(f.absolutePath, 1)
            } catch (_: Exception) {
            }
        }
    }

    fun play(s: Sfx) {
        if (!sfxOn) return
        ensurePool()
        val id = ids[s] ?: return
        // slight random pitch so repeated cards never sound machine-like
        val r = if (s == Sfx.SHUFFLE || s == Sfx.WIN) 1f else 0.94f + rnd.nextFloat() * 0.12f
        pool?.play(id, 0.9f, 0.9f, 1, 0, r)
    }

    /** RBJ biquad (band-pass, constant peak gain). */
    private class Biquad {
        private var b0 = 0f; private var b1 = 0f; private var b2 = 0f; private var a1 = 0f; private var a2 = 0f
        private var x1 = 0f; private var x2 = 0f; private var y1 = 0f; private var y2 = 0f
        fun bandpass(rate: Int, f: Float, q: Float) {
            val w0 = 2f * PI.toFloat() * f.coerceIn(40f, rate * 0.45f) / rate
            val alpha = sin(w0) / (2f * q)
            val a0 = 1f + alpha
            b0 = alpha / a0; b1 = 0f; b2 = -alpha / a0
            a1 = -2f * cos(w0) / a0; a2 = (1f - alpha) / a0
        }
        fun run(x: Float): Float {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1; x1 = x; y2 = y1; y1 = y
            return y
        }
    }

    private class Buf(val n: Int) { val d = FloatArray(n) }

    private fun noiseBurst(b: Buf, at: Float, dur: Float, amp: Float, f0: Float, f1: Float, q: Float, r: Random, bell: Boolean) {
        val s0 = (at * rate).toInt()
        val len = (dur * rate).toInt()
        val bq = Biquad()
        for (i in 0 until len) {
            val idx = s0 + i
            if (idx >= b.n) break
            if (i % 32 == 0) bq.bandpass(rate, f0 + (f1 - f0) * i / len, q)
            val t = i / len.toFloat()
            val env = if (bell) sin(PI.toFloat() * t).pow(1.5f) else exp(-6f * t) * (if (i < 20) i / 20f else 1f)
            b.d[idx] += bq.run(r.nextFloat() * 2f - 1f) * env * amp * 3f
        }
    }

    private fun thump(b: Buf, at: Float, dur: Float, amp: Float, f0: Float, f1: Float) {
        val s0 = (at * rate).toInt()
        val len = (dur * rate).toInt()
        var ph = 0f
        for (i in 0 until len) {
            val idx = s0 + i
            if (idx >= b.n) break
            val t = i / len.toFloat()
            ph += 2f * PI.toFloat() * (f0 + (f1 - f0) * t) / rate
            b.d[idx] += sin(ph) * exp(-5f * t) * amp
        }
    }

    /** One card landing: a crisp paper snap on top of a soft body thud. */
    private fun cardTap(b: Buf, at: Float, amp: Float, r: Random) {
        noiseBurst(b, at, 0.030f, amp, 2600f, 2600f, 0.8f, r, false)
        noiseBurst(b, at + 0.002f, 0.014f, amp * 0.6f, 6200f, 6200f, 1.3f, r, false)
        thump(b, at, 0.05f, amp * 0.55f, 170f, 80f)
    }

    /** A card sliding off the deck: rising swish that ends in a tap. */
    private fun cardDeal(b: Buf, at: Float, amp: Float, r: Random) {
        noiseBurst(b, at, 0.075f, amp * 0.6f, 2200f, 6500f, 0.9f, r, true)
        cardTap(b, at + 0.065f, amp * 0.7f, r)
    }

    internal fun synth(s: Sfx): ShortArray {
        val r = Random(s.ordinal * 101L + 7)
        val len = when (s) {
            Sfx.PLACE -> 0.14f; Sfx.DRAW -> 0.2f; Sfx.DEAL -> 0.85f; Sfx.FLIP -> 0.12f
            Sfx.SHUFFLE -> 1.7f; Sfx.UNDO -> 0.18f; Sfx.ERROR -> 0.25f; Sfx.WIN -> 1.9f
        }
        val b = Buf((len * rate).toInt())
        when (s) {
            Sfx.PLACE -> cardTap(b, 0.0f, 1f, r)
            Sfx.DRAW -> cardDeal(b, 0.0f, 1f, r)
            Sfx.DEAL -> for (i in 0 until 10) cardDeal(b, i * 0.055f, 0.8f, r)
            Sfx.FLIP -> {
                noiseBurst(b, 0f, 0.05f, 0.9f, 3500f, 7500f, 1.0f, r, true)
                noiseBurst(b, 0.045f, 0.04f, 0.7f, 6500f, 3000f, 1.0f, r, true)
            }
            Sfx.UNDO -> {
                noiseBurst(b, 0f, 0.09f, 0.8f, 6500f, 2200f, 0.9f, r, true)
                cardTap(b, 0.085f, 0.6f, r)
            }
            Sfx.ERROR -> {
                thump(b, 0.0f, 0.07f, 0.7f, 120f, 85f)
                noiseBurst(b, 0.0f, 0.02f, 0.5f, 900f, 900f, 0.7f, r, false)
                thump(b, 0.1f, 0.07f, 0.55f, 115f, 80f)
                noiseBurst(b, 0.1f, 0.02f, 0.4f, 900f, 900f, 0.7f, r, false)
            }
            Sfx.SHUFFLE -> {
                fun riffle(start: Float, count: Int, gap0: Float, gap1: Float, amp: Float) {
                    var t = start
                    for (i in 0 until count) {
                        val k = i / count.toFloat()
                        noiseBurst(b, t, 0.009f, amp * (0.5f + 0.5f * sin(PI.toFloat() * k) + r.nextFloat() * 0.25f),
                            2800f + r.nextFloat() * 3200f, 0f + 2800f + r.nextFloat() * 3200f, 1.1f, r, false)
                        t += gap0 + (gap1 - gap0) * k
                    }
                }
                riffle(0.0f, 30, 0.032f, 0.011f, 0.9f)
                noiseBurst(b, 0.0f, 0.5f, 0.15f, 3500f, 5500f, 0.8f, r, true)
                riffle(0.62f, 26, 0.030f, 0.010f, 0.85f)
                noiseBurst(b, 0.62f, 0.45f, 0.12f, 3500f, 5500f, 0.8f, r, true)
                // squaring the deck
                cardTap(b, 1.28f, 1f, r)
                cardTap(b, 1.38f, 0.8f, r)
            }
            Sfx.WIN -> {
                // card cascade...
                var t = 0f
                for (i in 0 until 40) {
                    noiseBurst(b, t, 0.01f, 0.7f, 3000f + r.nextFloat() * 3000f, 4000f + r.nextFloat() * 3000f, 1.1f, r, false)
                    t += 0.016f
                }
                // ...and a bright chime
                val notes = floatArrayOf(784f, 988f, 1175f, 1568f)
                for ((k, f) in notes.withIndex()) {
                    val s0 = ((0.35f + k * 0.13f) * rate).toInt()
                    for (i in 0 until (1.2f * rate).toInt()) {
                        val idx = s0 + i
                        if (idx >= b.n) break
                        val tt = i / rate.toFloat()
                        b.d[idx] += (sin(2f * PI.toFloat() * f * tt) + 0.25f * sin(2f * PI.toFloat() * f * 3f * tt) * exp(-8f * tt)) *
                            exp(-3.2f * tt) * 0.16f
                    }
                }
            }
        }
        var peak = 0.0001f
        for (v in b.d) peak = max(peak, abs(v))
        val g = 0.85f / peak
        return ShortArray(b.n) { (b.d[it] * g * 32000).toInt().coerceIn(-32767, 32767).toShort() }
    }

    internal fun wav(pcm: ShortArray): ByteArray {
        val dataLen = pcm.size * 2
        val b = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + dataLen); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1)
        b.putInt(rate); b.putInt(rate * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(dataLen)
        for (v in pcm) b.putShort(v)
        return b.array()
    }

    // ------------------------------------------------------------ music

    fun setMusic(on: Boolean) {
        musicOn = on
        apply()
    }

    fun onForeground(fg: Boolean) {
        inForeground = fg
        apply()
    }

    private fun apply() {
        val t = track
        if (musicOn && inForeground) {
            if (t != null) {
                try { t.play() } catch (_: Exception) {}
            } else if (!building) {
                building = true
                Thread {
                    try {
                        val pcm = composeMusic()
                        val at = AudioTrack.Builder()
                            .setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_GAME)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
                            )
                            .setAudioFormat(
                                AudioFormat.Builder().setSampleRate(rate)
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                            )
                            .setTransferMode(AudioTrack.MODE_STATIC)
                            .setBufferSizeInBytes(pcm.size * 2)
                            .build()
                        at.write(pcm, 0, pcm.size)
                        at.setLoopPoints(0, pcm.size, -1)
                        at.setVolume(0.5f)
                        track = at
                        building = false
                        if (musicOn && inForeground) at.play()
                    } catch (_: Throwable) {
                        building = false
                    }
                }.start()
            }
        } else {
            try { t?.pause() } catch (_: Exception) {}
        }
    }

    fun release() {
        try { track?.release() } catch (_: Exception) {}
        track = null
        pool?.release()
        pool = null
    }

    /**
     * A bright, upbeat 16-bar loop in C major (I-V-vi-IV): electric piano arpeggios, a vibraphone
     * melody, warm pad, round bass, soft kick / rim / shaker, and a little room reverb.
     */
    internal fun composeMusic(): ShortArray {
        val bpm = 104f
        val beat = 60f / bpm
        val bars = 16
        val n = (rate * beat * 4f * bars).toInt()
        val buf = FloatArray(n)
        val r = Random(11)
        val tp = 2f * PI.toFloat()
        fun hz(m: Int) = 440f * 2f.pow((m - 69) / 12f)

        fun voice(start: Float, dur: Float, amp: Float, gen: (Float, Float) -> Float) {
            val s0 = (start * rate).toInt()
            val len = ((dur + 0.15f) * rate).toInt()
            for (i in 0 until len) {
                val t = i / rate.toFloat()
                val rel = if (t > dur) (1f - (t - dur) / 0.15f).coerceAtLeast(0f) else 1f
                buf[(s0 + i) % n] += gen(t, dur) * rel * amp
            }
        }
        // electric piano: two-operator FM with a bell-like tine
        fun epiano(start: Float, dur: Float, m: Int, amp: Float) {
            val f = hz(m)
            voice(start, dur, amp) { t, _ ->
                val att = (t / 0.004f).coerceAtMost(1f)
                val idx = 1.4f * exp(-5f * t) + 0.22f
                val body = sin(tp * f * t + idx * sin(tp * f * t)) * exp(-1.6f * t)
                val tine = sin(tp * f * 7f * t) * exp(-14f * t) * 0.12f
                (body + tine) * att
            }
        }
        // vibraphone
        fun vibes(start: Float, dur: Float, m: Int, amp: Float) {
            val f = hz(m)
            voice(start, dur, amp) { t, _ ->
                val att = (t / 0.003f).coerceAtMost(1f)
                val trem = 1f + 0.12f * sin(tp * 5.2f * t)
                (sin(tp * f * t) * exp(-1.7f * t) + 0.22f * sin(tp * f * 4f * t) * exp(-6f * t) +
                    0.06f * sin(tp * f * 10f * t) * exp(-18f * t)) * att * trem
            }
        }
        fun bass(start: Float, dur: Float, m: Int, amp: Float) {
            val f = hz(m)
            voice(start, dur, amp) { t, _ ->
                val att = (t / 0.006f).coerceAtMost(1f)
                (sin(tp * f * t) + 0.35f * sin(tp * 2f * f * t) * exp(-3f * t)) * exp(-2.4f * t) * att
            }
        }
        fun pad(start: Float, dur: Float, m: Int, amp: Float) {
            val f = hz(m)
            voice(start, dur, amp) { t, d ->
                val att = (t / 0.7f).coerceAtMost(1f)
                val rl = ((d - t) / 0.5f).coerceIn(0f, 1f)
                (sin(tp * f * 0.997f * t) + sin(tp * f * 1.003f * t) + 0.5f * sin(tp * f * 2f * t)) * att * rl
            }
        }
        fun kick(start: Float, amp: Float) {
            voice(start, 0.2f, amp) { t, _ ->
                val f = 45f + 85f * exp(-30f * t)
                sin(tp * f * t) * exp(-14f * t)
            }
        }
        fun rim(start: Float, amp: Float) {
            val bq = Biquad()
            bq.bandpass(rate, 1700f, 1.2f)
            voice(start, 0.06f, amp) { t, _ -> bq.run(r.nextFloat() * 2f - 1f) * exp(-55f * t) * 3f }
        }
        fun shaker(start: Float, amp: Float) {
            val bq = Biquad()
            bq.bandpass(rate, 8500f, 0.9f)
            voice(start, 0.05f, amp) { t, _ -> bq.run(r.nextFloat() * 2f - 1f) * exp(-45f * t) * (1f - exp(-t * 600f)) * 3f }
        }

        // C G Am F  C G F G   |   C G Am F  C G F G
        val rootsBass = intArrayOf(36, 43, 45, 41, 36, 43, 41, 43)
        val rootsMid = intArrayOf(48, 55, 57, 53, 48, 55, 53, 55)
        val minor = booleanArrayOf(false, false, true, false, false, false, false, false)
        // melody: (midi, beat in bar, length in beats)
        val bar1 = floatArrayOf(76f, 0f, 1f, 79f, 1f, 1f, 76f, 2f, .5f, 74f, 2.5f, .5f, 72f, 3f, 1f)
        val melody = arrayOf(
            bar1,
            floatArrayOf(71f, 0f, 1f, 74f, 1f, 1f, 79f, 2f, 1.5f, 74f, 3.5f, .5f),
            floatArrayOf(76f, 0f, 1.5f, 72f, 1.5f, .5f, 69f, 2f, 1f, 72f, 3f, 1f),
            floatArrayOf(77f, 0f, 1f, 76f, 1f, .5f, 74f, 1.5f, .5f, 72f, 2f, 2f),
            floatArrayOf(76f, 0f, .5f, 79f, .5f, .5f, 84f, 1f, 1.5f, 79f, 2.5f, .5f, 76f, 3f, 1f),
            floatArrayOf(74f, 0f, 1f, 79f, 1f, 1f, 74f, 2f, .5f, 71f, 2.5f, .5f, 67f, 3f, 1f),
            floatArrayOf(72f, 0f, 1f, 77f, 1f, 1f, 76f, 2f, .5f, 74f, 2.5f, .5f, 72f, 3f, 1f),
            floatArrayOf(74f, 0f, 2f, 71f, 2f, 1f, 67f, 3f, 1f)
        )
        val cmaj = ArrayList<Int>()
        for (o in 3..7) for (d in intArrayOf(0, 2, 4, 5, 7, 9, 11)) cmaj.add(12 * o + d)
        fun third(m: Int): Int {
            val i = cmaj.indexOf(m)
            return if (i >= 2) cmaj[i - 2] else m - 4
        }

        for (bar in 0 until bars) {
            val c = bar % 8
            val t0 = bar * 4 * beat
            val rm = rootsMid[c]
            val tri = intArrayOf(rm + 12, rm + 12 + (if (minor[c]) 3 else 4), rm + 12 + 7)
            // arpeggio, eighth notes
            val order = intArrayOf(0, 1, 2, 1, 0, 1, 2, 1)
            for (e in 0 until 8) epiano(t0 + e * beat / 2f, beat * 1.1f, tri[order[e]], 0.075f)
            // pad
            for (m in intArrayOf(rm, rm + (if (minor[c]) 3 else 4), rm + 7)) pad(t0, 4 * beat, m, 0.022f)
            // bass groove
            bass(t0, beat * 1.3f, rootsBass[c], 0.2f)
            bass(t0 + 1.5f * beat, beat * 0.45f, rootsBass[c], 0.14f)
            bass(t0 + 2f * beat, beat * 1.2f, rootsBass[c] + 7, 0.16f)
            bass(t0 + 3.5f * beat, beat * 0.45f, rootsBass[c] + 12, 0.1f)
            // drums
            kick(t0, 0.4f); kick(t0 + 2f * beat, 0.32f); kick(t0 + 3.5f * beat, 0.16f)
            rim(t0 + beat, 0.1f); rim(t0 + 3f * beat, 0.12f)
            for (e in 0 until 8) shaker(t0 + e * beat / 2f, if (e % 2 == 1) 0.05f else 0.025f)
            // melody (second half adds a harmony a third below)
            val m = melody[c]
            var k = 0
            while (k < m.size) {
                val note = m[k].toInt()
                val st = t0 + m[k + 1] * beat
                val dur = m[k + 2] * beat
                vibes(st, dur, note, 0.12f)
                if (bar >= 8) vibes(st, dur, third(note), 0.05f)
                k += 3
            }
        }

        // room reverb (circular so the loop stays seamless)
        val dry = FloatArray(n * 2)
        System.arraycopy(buf, 0, dry, 0, n)
        System.arraycopy(buf, 0, dry, n, n)
        val wet = FloatArray(n * 2)
        for (dl in intArrayOf(1687, 1601, 2053, 2251)) {
            val line = FloatArray(dl)
            var lp = 0f
            var p = 0
            for (i in dry.indices) {
                val y = line[p]
                lp += 0.35f * (y - lp)
                line[p] = dry[i] + lp * 0.80f
                wet[i] += y * 0.25f
                p = (p + 1) % dl
            }
        }
        for (dl in intArrayOf(556, 441)) {
            val line = FloatArray(dl)
            var p = 0
            for (i in wet.indices) {
                val x = wet[i]
                val y = line[p]
                val o = -0.5f * x + y
                line[p] = x + 0.5f * o
                wet[i] = o
                p = (p + 1) % dl
            }
        }
        val out = FloatArray(n)
        var peak = 0.0001f
        for (i in 0 until n) {
            out[i] = tanh((dry[n + i] + wet[n + i] * 0.55f) * 1.2f)
            peak = max(peak, abs(out[i]))
        }
        val g = 0.8f / peak
        return ShortArray(n) { (out[it] * g * 32000).toInt().toShort() }
    }
}
