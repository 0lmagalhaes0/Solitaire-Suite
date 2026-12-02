package top.lmdevs.solitaire

import org.junit.Assert.assertTrue
import org.junit.Test
import top.lmdevs.solitaire.engine.GameType
import top.lmdevs.solitaire.engine.createGame
import top.lmdevs.solitaire.ui.computeLayout

class LayoutTest {
    private fun check(type: GameType, variant: Int, w: Float, h: Float) {
        val g = createGame(type, 3, variant)
        val l = computeLayout(g, w, h, 1f)
        for (r in l.slots) {
            assertTrue("$type slot outside ${w}x$h: $r", r.left >= 0f && r.right <= w && r.top >= 0f && r.bottom <= h)
        }
        for (rs in l.cards) for (r in rs) {
            assertTrue("$type card outside ${w}x$h: $r", r.left >= -0.5f && r.right <= w + 0.5f && r.top >= -0.5f && r.bottom <= h + 0.5f)
        }
    }

    @Test
    fun boards_fit_portrait_and_landscape() {
        for (t in GameType.values()) {
            val v = if (t == GameType.SPIDER) 4 else 3
            check(t, v, 360f, 520f)
            check(t, v, 640f, 340f)
            check(t, v, 800f, 300f)
        }
    }
}
