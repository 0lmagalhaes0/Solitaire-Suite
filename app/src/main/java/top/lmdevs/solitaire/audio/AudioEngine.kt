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
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { PLACE, DRAW, FLIP, UNDO, ERROR, WIN }

/**
 * Sound effects and background music, both synthesised in code (no audio assets).
 * Effects go through a [SoundPool]; the music is one looping [AudioTrack].
 */
class AudioEngine(private val context: Context) {

    private val rate = 22050
    private var pool: SoundPool? = null
    private val ids = HashMap<Sfx, Int>()
    private var track: AudioTrack? = null
    private var building = false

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
        val p = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(attrs).build()
        pool = p
        for (s in Sfx.values()) {
            try {
                val f = File(context.cacheDir, "sfx_${s.name}.wav")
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
        pool?.play(id, 0.9f, 0.9f, 1, 0, 1f)
    }

    private fun envExp(i: Int, n: Int, k: Float): Float = exp(-k * i / n.toFloat())

    private fun synth(s: Sfx): ShortArray {
        val rnd = Random(s.ordinal + 1)
        fun make(sec: Float, f: (Int, Int) -> Float): ShortArray {
            val n = (rate * sec).toInt()
            return ShortArray(n) { i -> (f(i, n).coerceIn(-1f, 1f) * 32000).toInt().toShort() }
        }
        return when (s) {
            Sfx.PLACE -> {
                var lp = 0f
                make(0.09f) { i, n ->
                    lp += 0.35f * ((rnd.nextFloat() * 2f - 1f) - lp)
                    val t = i / rate.toFloat()
                    (lp * 0.9f + sin(2 * PI * 170 * t).toFloat() * 0.6f) * envExp(i, n, 7f) * 0.8f
                }
            }
            Sfx.DRAW -> make(0.11f) { i, n ->
                val t = i / rate.toFloat()
                val fl = if (t < 0.05f) 1f else 0.7f
                var x = (rnd.nextFloat() * 2f - 1f) * 0.5f
                x *= (1f - (i % 90) / 90f)
                x * fl * envExp(i, n, 5f)
            }
            Sfx.FLIP -> {
                var prev = 0f
                make(0.12f) { i, n ->
                    val x = rnd.nextFloat() * 2f - 1f
                    val hp = x - prev
                    prev = x
                    hp * 0.5f * sin(PI * i / n).toFloat()
                }
            }
            Sfx.UNDO -> make(0.2f) { i, n ->
                val t = i / rate.toFloat()
                val f = if (t < 0.09f) 660f else 495f
                sin(2 * PI * f * t).toFloat() * 0.45f * envExp(i % (n / 2), n / 2, 5f)
            }
            Sfx.ERROR -> make(0.14f) { i, n ->
                val t = i / rate.toFloat()
                val sq = if (sin(2 * PI * 130 * t) > 0) 1f else -1f
                sq * 0.25f * envExp(i, n, 4f)
            }
            Sfx.WIN -> {
                val notes = floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f, 1318.5f)
                make(1.5f) { i, _ ->
                    val t = i / rate.toFloat()
                    var v = 0f
                    for ((k, fr) in notes.withIndex()) {
                        val t0 = k * 0.14f
                        if (t >= t0) {
                            val tt = t - t0
                            v += sin(2 * PI * fr * tt).toFloat() * exp(-3f * tt) * 0.3f
                        }
                    }
                    v
                }
            }
        }
    }

    private fun wav(pcm: ShortArray): ByteArray {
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
                        at.setVolume(0.45f)
                        track = at
                        building = false
                        if (musicOn && inForeground) at.play()
                    } catch (_: Exception) {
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

    /** A calm, looping 32-beat piece: soft pad, bass and a plucked pentatonic melody. */
    private fun composeMusic(): ShortArray {
        val beat = 0.75f
        val beats = 32
        val n = (rate * beat * beats).toInt()
        val buf = FloatArray(n)
        fun hz(m: Int) = 440f * 2f.pow((m - 69) / 12f)
        // Am F C G, twice (MIDI roots and triads)
        val roots = intArrayOf(57, 53, 60, 55)
        val minor = booleanArrayOf(true, false, false, false)
        val pent = intArrayOf(0, 2, 4, 7, 9)
        val rnd = Random(2024)

        fun add(startSec: Float, durSec: Float, f: Float, amp: Float, pluck: Boolean) {
            val s0 = (startSec * rate).toInt()
            val len = (durSec * rate).toInt()
            for (i in 0 until len) {
                val idx = (s0 + i) % n // wrap so the loop is seamless
                val t = i / rate.toFloat()
                val env = if (pluck) exp(-4.5f * t) else {
                    val a = (t / 0.4f).coerceAtMost(1f)
                    val r = ((durSec - t) / 0.5f).coerceIn(0f, 1f)
                    a * r
                }
                val w = sin(2 * PI * f * t).toFloat() + (if (pluck) 0.3f * sin(2 * PI * 2 * f * t).toFloat() else 0f)
                buf[idx] += w * env * amp
            }
        }

        for (c in 0 until 8) {
            val chord = c % 4
            val r = roots[chord]
            val t0 = c * 4 * beat
            val third = if (minor[chord]) 3 else 4
            for (m in intArrayOf(r + 12, r + 12 + third, r + 12 + 7)) add(t0, 4 * beat, hz(m), 0.05f, false)
            add(t0, 2 * beat, hz(r - 12), 0.16f, true)
            add(t0 + 2 * beat, 2 * beat, hz(r - 12), 0.12f, true)
            // melody on eighth notes
            var step = rnd.nextInt(5)
            for (e in 0 until 8) {
                if (rnd.nextFloat() < 0.62f) {
                    step = (step + rnd.nextInt(3) - 1).coerceIn(0, 9)
                    val note = r + 24 + pent[step % 5] + 12 * (step / 5) - 12
                    add(t0 + e * beat / 2, 1.2f, hz(note), 0.11f, true)
                }
            }
        }
        return ShortArray(n) { (buf[it].coerceIn(-0.95f, 0.95f) * 32000).toInt().toShort() }
    }
}
