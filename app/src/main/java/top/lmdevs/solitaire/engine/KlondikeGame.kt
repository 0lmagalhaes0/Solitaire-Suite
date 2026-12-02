package top.lmdevs.solitaire.engine

import kotlin.random.Random

/** Classic Solitaire (Klondike), draw 1 or draw 3, unlimited redeals. */
class KlondikeGame(seed: Long, val drawCount: Int) : Game(GameType.KLONDIKE, seed) {

    override val cols: Float = 7f
    override val variant: Int get() = drawCount

    companion object {
        const val STOCK_ID = 0
        const val WASTE_ID = 1
        const val FND = 2   // 4 foundations: 2..5
        const val TAB = 6   // 7 tableau piles: 6..12
    }

    init {
        piles.add(Pile(STOCK_ID, PileKind.STOCK, Slot(0f, 0f)))
        piles.add(Pile(WASTE_ID, PileKind.WASTE, Slot(1f, 0f, Fan.RIGHT, if (drawCount == 3) 3 else 1)))
        for (i in 0 until 4) piles.add(Pile(FND + i, PileKind.FOUNDATION, Slot(3f + i, 0f)))
        for (i in 0 until 7) piles.add(Pile(TAB + i, PileKind.TABLEAU, Slot(i.toFloat(), 1.3f, Fan.DOWN)))

        val deck = standardDeck()
        deck.shuffle(Random(seed))
        for (c in 0 until 7) {
            for (r in 0..c) {
                val card = deck.removeAt(deck.size - 1)
                piles[TAB + c].cards.add(if (r == c) card.up() else card)
            }
        }
        piles[STOCK_ID].cards.addAll(deck)
    }

    override val isWon: Boolean
        get() {
            var n = 0
            for (i in 0 until 4) n += piles[FND + i].cards.size
            return n == 52
        }

    override fun tap(pileId: Int, index: Int): Boolean {
        message = null
        val p = piles[pileId]
        if (p.kind == PileKind.STOCK) {
            selection = null
            return drawFromStock()
        }
        val sel = selection
        if (sel != null) {
            if (sel.pileId == pileId && sel.index == index) {
                // second tap on the selected card: send it home if it fits
                val ok = index == p.cards.size - 1 && toFoundation(pileId, FND, 4)
                selection = null
                return ok
            }
            if ((p.kind == PileKind.FOUNDATION || p.kind == PileKind.TABLEAU) && sel.pileId != pileId) {
                if (tryMove(sel, p)) {
                    selection = null
                    return true
                }
            }
        }
        selection = if (canSelect(p, index)) Selection(pileId, index) else null
        return false
    }

    private fun canSelect(p: Pile, index: Int): Boolean {
        if (index < 0 || index >= p.cards.size) return false
        return when (p.kind) {
            PileKind.WASTE, PileKind.FOUNDATION -> index == p.cards.size - 1
            PileKind.TABLEAU -> p.cards[index].faceUp
            else -> false
        }
    }

    private fun tryMove(sel: Selection, target: Pile): Boolean {
        val src = piles[sel.pileId]
        if (sel.index < 0 || sel.index >= src.cards.size) return false
        val count = src.cards.size - sel.index
        val first = src.cards[sel.index]

        if (target.kind == PileKind.FOUNDATION) {
            if (count != 1) return false
            return toFoundation(src.id, FND, 4)
        }

        val ok = if (target.isEmpty) {
            first.rank == 13
        } else {
            val t = target.top!!
            t.faceUp && t.isRed != first.isRed && t.rank == first.rank + 1
        }
        if (!ok) return false

        record()
        val seq = ArrayList(src.cards.subList(sel.index, src.cards.size))
        while (src.cards.size > sel.index) src.cards.removeAt(src.cards.size - 1)
        target.cards.addAll(seq)
        afterRemove(src)
        if (src.kind == PileKind.WASTE) score += 5
        if (src.kind == PileKind.FOUNDATION) score = maxOf(0, score - 15)
        moves++
        return true
    }

    private fun drawFromStock(): Boolean {
        val stock = piles[STOCK_ID]
        val waste = piles[WASTE_ID]
        if (stock.isEmpty && waste.isEmpty) return false
        record()
        if (stock.isEmpty) {
            while (waste.cards.isNotEmpty()) {
                stock.cards.add(waste.cards.removeAt(waste.cards.size - 1).down())
            }
            score = maxOf(0, score - if (drawCount == 1) 50 else 20)
        } else {
            val n = minOf(drawCount, stock.cards.size)
            for (i in 0 until n) {
                waste.cards.add(stock.cards.removeAt(stock.cards.size - 1).up())
            }
        }
        moves++
        return true
    }

    override fun canAutoFinish(): Boolean {
        if (isWon) return false
        if (!piles[STOCK_ID].isEmpty || !piles[WASTE_ID].isEmpty) return false
        for (i in 0 until 7) {
            for (c in piles[TAB + i].cards) if (!c.faceUp) return false
        }
        return true
    }

    override fun autoStep(): Boolean {
        selection = null
        if (toFoundation(WASTE_ID, FND, 4)) return true
        for (i in 0 until 7) if (toFoundation(TAB + i, FND, 4)) return true
        return false
    }
}
