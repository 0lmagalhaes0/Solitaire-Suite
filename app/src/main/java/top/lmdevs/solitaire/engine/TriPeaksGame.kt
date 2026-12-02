package top.lmdevs.solitaire.engine

import kotlin.math.abs
import kotlin.random.Random

/**
 * TriPeaks: clear all 28 peak cards by playing cards one rank above or below the
 * waste card (Ace and King wrap). Consecutive plays build a streak for bonus points.
 */
class TriPeaksGame(seed: Long) : Game(GameType.TRIPEAKS, seed) {

    override val cols: Float = 10f
    override val centerVertically: Boolean get() = true

    companion object {
        const val PEAK_COUNT = 28
        const val STOCK_ID = 28
        const val WASTE_ID = 29

        private fun adjacent(a: Int, b: Int): Boolean {
            val d = abs(a - b)
            return d == 1 || d == 12
        }
    }

    /** For every peak pile: the two piles lying on top of it (empty for the bottom row). */
    private val covers: Array<IntArray>

    init {
        // x positions doubled so they stay integers
        val rows = listOf(
            intArrayOf(3, 9, 15),
            intArrayOf(2, 4, 8, 10, 14, 16),
            intArrayOf(1, 3, 5, 7, 9, 11, 13, 15, 17),
            IntArray(10) { it * 2 }
        )
        val idOf = HashMap<Int, Int>()
        var id = 0
        for (r in rows.indices) {
            for (xx in rows[r]) {
                idOf[r * 100 + xx] = id
                piles.add(Pile(id, PileKind.PEAK, Slot(xx / 2f, r * 0.5f)))
                id++
            }
        }
        val cov = Array(PEAK_COUNT) { IntArray(0) }
        for (r in 0 until 3) {
            for (xx in rows[r]) {
                val a = idOf[(r + 1) * 100 + xx - 1]!!
                val b = idOf[(r + 1) * 100 + xx + 1]!!
                cov[idOf[r * 100 + xx]!!] = intArrayOf(a, b)
            }
        }
        covers = cov

        piles.add(Pile(STOCK_ID, PileKind.STOCK, Slot(3.5f, 2.9f)))
        piles.add(Pile(WASTE_ID, PileKind.WASTE, Slot(5.5f, 2.9f)))

        val deck = standardDeck()
        deck.shuffle(Random(seed))
        for (i in 0 until PEAK_COUNT) {
            val card = deck.removeAt(deck.size - 1)
            piles[i].cards.add(if (i >= 18) card.up() else card)
        }
        piles[WASTE_ID].cards.add(deck.removeAt(deck.size - 1).up())
        piles[STOCK_ID].cards.addAll(deck)
    }

    override val isWon: Boolean
        get() {
            for (i in 0 until PEAK_COUNT) if (!piles[i].isEmpty) return false
            return true
        }

    override fun canDrag(pileId: Int, index: Int): Boolean {
        val p = piles[pileId]
        return p.kind == PileKind.PEAK && p.top?.faceUp == true
    }

    override fun moveTo(fromPile: Int, fromIndex: Int, toPile: Int): Boolean {
        if (toPile != WASTE_ID || !canDrag(fromPile, fromIndex)) return false
        return tap(fromPile, fromIndex)
    }

    override fun tap(pileId: Int, index: Int): Boolean {
        message = null
        selection = null
        val p = piles[pileId]
        when (p.kind) {
            PileKind.STOCK -> {
                if (p.isEmpty) {
                    message = "The stock is empty"
                    return false
                }
                record()
                val waste = piles[WASTE_ID]
                waste.cards.add(p.cards.removeAt(p.cards.size - 1).up())
                streak = 0
                moves++
                return true
            }
            PileKind.PEAK -> {
                val c = p.top ?: return false
                if (!c.faceUp) return false
                val w = piles[WASTE_ID].top ?: return false
                if (!adjacent(c.rank, w.rank)) return false
                record()
                p.cards.removeAt(p.cards.size - 1)
                piles[WASTE_ID].cards.add(c)
                streak++
                score += 10 * streak
                if (pileId < 3) score += 100 // a peak is cleared
                moves++
                reveal()
                return true
            }
            else -> return false
        }
    }

    private fun reveal() {
        for (q in 0 until PEAK_COUNT) {
            val c = piles[q].top ?: continue
            if (c.faceUp) continue
            var free = true
            for (cv in covers[q]) if (!piles[cv].isEmpty) free = false
            if (free) piles[q].cards[0] = c.up()
        }
    }

    override fun isStuck(): Boolean {
        if (isWon) return false
        if (!piles[STOCK_ID].isEmpty) return false
        val w = piles[WASTE_ID].top ?: return true
        for (i in 0 until PEAK_COUNT) {
            val c = piles[i].top ?: continue
            if (c.faceUp && adjacent(c.rank, w.rank)) return false
        }
        return true
    }
}
