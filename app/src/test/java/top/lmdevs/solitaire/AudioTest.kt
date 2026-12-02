package top.lmdevs.solitaire

import android.content.ContextWrapper
import org.junit.Assert.assertTrue
import org.junit.Test
import top.lmdevs.solitaire.audio.AudioEngine
import top.lmdevs.solitaire.audio.Sfx
import java.io.File
import kotlin.math.abs

class AudioTest {
    private val engine = AudioEngine(ContextWrapper(null))

    private fun check(name: String, pcm: ShortArray, minSec: Float, maxSec: Float) {
        val sec = pcm.size / 44100f
        assertTrue("$name length $sec", sec in minSec..maxSec)
        val peak = pcm.maxOf { abs(it.toInt()) }
        assertTrue("$name silent", peak > 4000)
        val clipped = pcm.count { abs(it.toInt()) >= 32767 }
        assertTrue("$name clipping $clipped", clipped == 0)
        val dir = File("/tmp/audio-check").apply { mkdirs() }
        File(dir, "$name.wav").writeBytes(engine.wav(pcm))
    }

    @Test
    fun effects_are_sane() {
        for (s in Sfx.values()) check(s.name, engine.synth(s), 0.05f, 2.5f)
    }

    @Test
    fun music_is_sane() {
        check("music", engine.composeMusic(), 30f, 45f)
    }
}
