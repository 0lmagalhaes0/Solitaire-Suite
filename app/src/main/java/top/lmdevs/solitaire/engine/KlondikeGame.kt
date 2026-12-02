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
        selection = null
        val p = piles[pileId]
        if (p.kind == PileKind.STOCK) return drawFromStock()
        if (!canSelect(p, index)) return false
        return autoMove(p, index)
    }

    override fun canDrag(pileId: Int, index: Int): Boolean = canSelect(piles[pileId], index)

    override fun moveTo(fromPile: Int, fromIndex: Int, toPile: Int): Boolean {
        message = null
        selection = null
        if (fromPile == toPile) return false
        val src = piles[fromPile]
        val dst = piles[toPile]
        if (!canSelect(src, fromIndex)) return false
        if (dst.kind != PileKind.FOUNDATION && dst.kind != PileKind.TABLEAU) return false
        return tryMove(Selection(fromPile, fromIndex), dst)
    }

    /** Foundation first, then the tableau pile where the card fits best. */
    private fun autoMove(src: Pile, index: Int): Boolean {
        val sel = Selection(src.id, index)
        if (src.cards.size - index == 1 && src.kind != PileKind.FOUNDATION && toFoundation(src.id, FND, 4)) return true
        val first = src.cards[index]
        val reveals = src.kind == PileKind.TABLEAU && index > 0 && !src.cards[index - 1].faceUp
        var best: Pile? = null
        var bestScore = -1
        for (i in 0 until 7) {
            val t = piles[TAB + i]
            if (t.id == src.id) continue
            val ok = if (t.isEmpty) first.rank == 13 && !(src.kind == PileKind.TABLEAU && index == 0)
            else t.top!!.faceUp && t.top!!.isRed != first.isRed && t.top!!.rank == first.rank + 1
            if (!ok) continue
            val sc = (if (t.isEmpty) 0 else 2) + (if (reveals) 1 else 0)
            if (sc > bestScore) {
                best = t
                bestScore = sc
            }
        }
        return best != null && tryMove(sel, best)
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
