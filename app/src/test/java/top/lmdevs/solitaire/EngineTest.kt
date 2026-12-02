package top.lmdevs.solitaire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.lmdevs.solitaire.engine.Game
import top.lmdevs.solitaire.engine.GameType
import top.lmdevs.solitaire.engine.PileKind
import top.lmdevs.solitaire.engine.createGame
import kotlin.random.Random

class EngineTest {

    private fun total(g: Game) = g.piles.sumOf { it.cards.size }
    private fun dump(g: Game) = g.piles.map { it.cards.toList() }

    @Test
    fun deals_are_correct() {
        val k = createGame(GameType.KLONDIKE, 1, 1)
        assertEquals(52, total(k))
        assertEquals(24, k.piles[0].cards.size)
        for (i in 0 until 7) {
            val t = k.piles[6 + i]
            assertEquals(i + 1, t.cards.size)
            assertTrue(t.cards.last().faceUp)
        }
        val f = createGame(GameType.FREECELL, 1, 0)
        assertEquals(52, total(f))
        assertEquals(listOf(7, 7, 7, 7, 6, 6, 6, 6), (8 until 16).map { f.piles[it].cards.size })
        for (suits in listOf(1, 2, 4)) {
            val s = createGame(GameType.SPIDER, 1, suits)
            assertEquals(104, total(s))
            assertEquals(50, s.piles[0].cards.size)
        }
        val t = createGame(GameType.TRIPEAKS, 1, 0)
        assertEquals(52, total(t))
        assertEquals(23, t.piles[28].cards.size)
        assertEquals(1, t.piles[29].cards.size)
        assertEquals(10, (18 until 28).count { t.piles[it].cards[0].faceUp })
    }

    @Test
    fun random_play_keeps_cards_and_undo_restores_deal() {
        for (type in GameType.values()) {
            for (seed in 1L..60L) {
                val variant = when (type) { GameType.KLONDIKE -> 3; GameType.SPIDER -> 2; else -> 0 }
                val g = createGame(type, seed, variant)
                val start = dump(g)
                val total = total(g)
                val rnd = Random(seed)
                repeat(400) {
                    val p = g.piles[rnd.nextInt(g.piles.size)]
                    if (rnd.nextBoolean()) {
                        g.tap(p.id, rnd.nextInt(-1, p.cards.size))
                    } else {
                        val to = g.piles[rnd.nextInt(g.piles.size)]
                        if (p.cards.isNotEmpty()) g.moveTo(p.id, rnd.nextInt(p.cards.size), to.id)
                    }
                    assertEquals(total, total(g))
                }
                while (g.undo()) { /* undo everything */ }
                assertEquals(start, dump(g))
            }
        }
    }

    @Test
    fun klondike_draw_and_undo() {
        val g = createGame(GameType.KLONDIKE, 5, 3)
        g.tap(0, 0)
        assertEquals(21, g.piles[0].cards.size)
        assertEquals(3, g.piles[1].cards.size)
        assertTrue(g.undo())
        assertEquals(24, g.piles[0].cards.size)
        assertEquals(0, g.piles[1].cards.size)
    }

    @Test
    fun tripeaks_waste_always_faceup() {
        val g = createGame(GameType.TRIPEAKS, 9, 0)
        while (g.piles[28].cards.isNotEmpty()) g.tap(28, 0)
        assertTrue(g.piles[29].cards.all { it.faceUp })
        assertTrue(g.piles.none { it.kind == PileKind.STOCK && it.cards.isNotEmpty() })
    }

    @Test
    fun hints_are_legal_and_side_effect_free() {
        var found = 0
        for (type in GameType.values()) {
            for (seed in 1L..40L) {
                val variant = when (type) { GameType.KLONDIKE -> 3; GameType.SPIDER -> 2; else -> 0 }
                val g = createGame(type, seed, variant)
                val rnd = Random(seed)
                repeat(60) {
                    val before = dump(g)
                    val moves = g.moves
                    val undos = g.undos
                    val score = g.score
                    val h = g.findHint()
                    assertEquals(before, dump(g))
                    assertEquals(moves, g.moves)
                    assertEquals(undos, g.undos)
                    assertEquals(score, g.score)
                    if (h != null) {
                        found++
                        val ok = if (h.fromIndex < 0) g.tap(h.fromPile, 0) else g.moveTo(h.fromPile, h.fromIndex, h.toPile)
                        assertTrue("$type hint not playable", ok)
                    } else {
                        val p = g.piles[rnd.nextInt(g.piles.size)]
                        g.tap(p.id, rnd.nextInt(-1, p.cards.size))
                    }
                }
            }
        }
        assertTrue(found > 500)
    }
}
