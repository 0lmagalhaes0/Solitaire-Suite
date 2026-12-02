package top.lmdevs.solitaire.engine

import kotlin.random.Random

/** Spider with 1, 2 or 4 suits. Complete K..A runs of one suit are removed automatically. */
class SpiderGame(seed: Long, val suitCount: Int) : Game(GameType.SPIDER, seed) {

    override val cols: Float = 10f
    override val variant: Int get() = suitCount

    companion object {
        const val STOCK_ID = 0
        const val FND = 1   // 8 foundations: 1..8
        const val TAB = 9   // 10 tableau piles: 9..18
    }

    init {
        piles.add(Pile(STOCK_ID, PileKind.STOCK, Slot(0f, 0f)))
        for (i in 0 until 8) piles.add(Pile(FND + i, PileKind.FOUNDATION, Slot(2f + i, 0f)))
        for (i in 0 until 10) piles.add(Pile(TAB + i, PileKind.TABLEAU, Slot(i.toFloat(), 1.3f, Fan.DOWN)))

        val suits = when (suitCount) {
            2 -> listOf(0, 1)
            4 -> listOf(0, 1, 2, 3)
            else -> listOf(0)
        }
        val copies = 8 / suits.size
        val deck = ArrayList<Card>(104)
        for (k in 0 until copies) for (s in suits) for (r in 1..13) deck.add(Card(r, s))
        deck.shuffle(Random(seed))

        for (c in 0 until 10) {
            val n = if (c < 4) 6 else 5
            for (k in 0 until n) {
                val card = deck.removeAt(deck.size - 1)
                piles[TAB + c].cards.add(if (k == n - 1) card.up() else card)
            }
        }
        piles[STOCK_ID].cards.addAll(deck)
        score = 500
    }

    override val isWon: Boolean
        get() {
            var done = 0
            for (i in 0 until 8) if (piles[FND + i].cards.size == 13) done++
            return done == 8
        }

    override fun tap(pileId: Int, index: Int): Boolean {
        message = null
        val p = piles[pileId]
        if (p.kind == PileKind.STOCK) {
            selection = null
            return dealRow()
        }
        val sel = selection
        if (sel != null) {
            if (sel.pileId == pileId && sel.index == index) {
                selection = null
                return false
            }
            if (p.kind == PileKind.TABLEAU && sel.pileId != pileId && tryMove(sel, p)) {
                selection = null
                return true
            }
        }
        selection = if (p.kind == PileKind.TABLEAU && canSelect(p, index)) Selection(pileId, index) else null
        return false
    }

    private fun canSelect(p: Pile, index: Int): Boolean {
        if (index < 0 || index >= p.cards.size) return false
        if (!p.cards[index].faceUp) return false
        for (i in index until p.cards.size - 1) {
            val a = p.cards[i]
            val b = p.cards[i + 1]
            if (a.suit != b.suit || a.rank != b.rank + 1) return false
        }
        return true
    }

    private fun tryMove(sel: Selection, target: Pile): Boolean {
        val src = piles[sel.pileId]
        if (sel.index < 0 || sel.index >= src.cards.size) return false
        val first = src.cards[sel.index]
        val ok = target.isEmpty || target.top!!.rank == first.rank + 1
        if (!ok) return false

        record()
        val seq = ArrayList(src.cards.subList(sel.index, src.cards.size))
        while (src.cards.size > sel.index) src.cards.removeAt(src.cards.size - 1)
        target.cards.addAll(seq)
        afterRemove(src)
        completeRun(target)
        moves++
        score = maxOf(0, score - 1)
        return true
    }

    private fun dealRow(): Boolean {
        val stock = piles[STOCK_ID]
        if (stock.isEmpty) return false
        for (p in piles) {
            if (p.kind == PileKind.TABLEAU && p.isEmpty) {
                message = "Fill every empty column before dealing"
                return false
            }
        }
        record()
        for (p in piles) {
            if (p.kind == PileKind.TABLEAU) {
                val c = stock.cards.removeAt(stock.cards.size - 1)
                p.cards.add(c.up())
            }
        }
        for (p in piles) if (p.kind == PileKind.TABLEAU) completeRun(p)
        moves++
        score = maxOf(0, score - 1)
        return true
    }

    /** Removes a finished K..A run from the end of [p], if there is one. */
    private fun completeRun(p: Pile) {
        val c = p.cards
        val n = c.size
        if (n < 13) return
        val start = n - 13
        if (c[start].rank != 13) return
        for (i in start until n - 1) {
            val a = c[i]
            val b = c[i + 1]
            if (!a.faceUp || !b.faceUp || a.suit != b.suit || a.rank != b.rank + 1) return
        }
        var target: Pile? = null
        for (i in 0 until 8) {
            if (piles[FND + i].isEmpty) {
                target = piles[FND + i]
                break
            }
        }
        if (target == null) return
        for (i in 0 until 13) target.cards.add(c.removeAt(c.size - 1))
        flipTop(p)
        score += 100
    }
}
