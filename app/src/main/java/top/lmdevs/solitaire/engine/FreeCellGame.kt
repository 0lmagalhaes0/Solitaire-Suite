package top.lmdevs.solitaire.engine

import kotlin.random.Random

/** FreeCell: 4 free cells, 4 foundations, 8 open columns. Sequences move limited by free space. */
class FreeCellGame(seed: Long) : Game(GameType.FREECELL, seed) {

    override val cols: Float = 8f

    companion object {
        const val FC = 0   // free cells 0..3
        const val FND = 4  // foundations 4..7
        const val TAB = 8  // tableau 8..15
    }

    init {
        for (i in 0 until 4) piles.add(Pile(FC + i, PileKind.FREECELL, Slot(i.toFloat(), 0f)))
        for (i in 0 until 4) piles.add(Pile(FND + i, PileKind.FOUNDATION, Slot(4f + i, 0f)))
        for (i in 0 until 8) piles.add(Pile(TAB + i, PileKind.TABLEAU, Slot(i.toFloat(), 1.3f, Fan.DOWN)))
        val deck = standardDeck()
        deck.shuffle(Random(seed))
        for (i in deck.indices) piles[TAB + i % 8].cards.add(deck[i].up())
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
        if (!canSelect(p, index)) return false
        return autoMove(p, index)
    }

    override fun canDrag(pileId: Int, index: Int): Boolean = canSelect(piles[pileId], index)

    override fun moveTo(fromPile: Int, fromIndex: Int, toPile: Int): Boolean {
        message = null
        selection = null
        if (fromPile == toPile || !canSelect(piles[fromPile], fromIndex)) return false
        return tryMove(Selection(fromPile, fromIndex), piles[toPile])
    }

    private fun capacity(targetId: Int): Int {
        var freeCells = 0
        for (i in 0 until 4) if (piles[FC + i].isEmpty) freeCells++
        var emptyCols = 0
        for (i in 0 until 8) if (piles[TAB + i].isEmpty && TAB + i != targetId) emptyCols++
        return (freeCells + 1) shl emptyCols
    }

    /** Order: foundation, a column it builds on, an empty column, a free cell. */
    private fun autoMove(src: Pile, index: Int): Boolean {
        val sel = Selection(src.id, index)
        val count = src.cards.size - index
        val first = src.cards[index]
        if (count == 1 && toFoundation(src.id, FND, 4)) return true
        var tooMany = false
        for (i in 0 until 8) {
            val t = piles[TAB + i]
            if (t.id == src.id || t.isEmpty) continue
            val top = t.top!!
            if (top.rank == first.rank + 1 && top.isRed != first.isRed) {
                if (count <= capacity(t.id)) return tryMove(sel, t)
                tooMany = true
            }
        }
        if (!(src.kind == PileKind.TABLEAU && index == 0)) {
            for (i in 0 until 8) {
                val t = piles[TAB + i]
                if (t.id == src.id || !t.isEmpty) continue
                if (count <= capacity(t.id)) return tryMove(sel, t)
                tooMany = true
                break
            }
        }
        if (count == 1 && src.kind == PileKind.TABLEAU) {
            for (i in 0 until 4) if (piles[FC + i].isEmpty) return tryMove(sel, piles[FC + i])
        }
        if (tooMany) message = "Not enough free cells to move that many cards"
        return false
    }

    private fun isSequence(p: Pile, from: Int): Boolean {
        for (i in from until p.cards.size - 1) {
            val a = p.cards[i]
            val b = p.cards[i + 1]
            if (a.rank != b.rank + 1 || a.isRed == b.isRed) return false
        }
        return true
    }

    private fun canSelect(p: Pile, index: Int): Boolean {
        if (index < 0 || index >= p.cards.size) return false
        return when (p.kind) {
            PileKind.FREECELL -> true
            PileKind.TABLEAU -> isSequence(p, index)
            else -> false
        }
    }

    private fun tryMove(sel: Selection, target: Pile): Boolean {
        val src = piles[sel.pileId]
        if (sel.index < 0 || sel.index >= src.cards.size) return false
        val count = src.cards.size - sel.index
        val first = src.cards[sel.index]

        when (target.kind) {
            PileKind.FOUNDATION -> {
                if (count != 1) return false
                return toFoundation(src.id, FND, 4)
            }
            PileKind.FREECELL -> {
                if (count != 1 || !target.isEmpty || src.kind == PileKind.FREECELL) return false
                record()
                src.cards.removeAt(src.cards.size - 1)
                target.cards.add(first)
                moves++
                return true
            }
            PileKind.TABLEAU -> {
                val ok = if (target.isEmpty) {
                    true
                } else {
                    val t = target.top!!
                    t.rank == first.rank + 1 && t.isRed != first.isRed
                }
                if (!ok) return false

                var freeCells = 0
                for (i in 0 until 4) if (piles[FC + i].isEmpty) freeCells++
                var emptyCols = 0
                for (i in 0 until 8) if (piles[TAB + i].isEmpty && TAB + i != target.id) emptyCols++
                val max = (freeCells + 1) shl emptyCols
                if (count > max) {
                    message = if (max == 1) "Only one card can be moved right now"
                    else "Only $max cards can be moved right now"
                    return false
                }

                record()
                val seq = ArrayList(src.cards.subList(sel.index, src.cards.size))
                while (src.cards.size > sel.index) src.cards.removeAt(src.cards.size - 1)
                target.cards.addAll(seq)
                moves++
                return true
            }
            else -> return false
        }
    }

    /** True once every column is ordered high-to-low, so everything can go home by itself. */
    override fun canAutoFinish(): Boolean {
        if (isWon) return false
        for (i in 0 until 8) {
            val c = piles[TAB + i].cards
            for (k in 0 until c.size - 1) if (c[k].rank < c[k + 1].rank) return false
        }
        return true
    }

    override fun autoStep(): Boolean {
        selection = null
        for (i in 0 until 4) if (toFoundation(FC + i, FND, 4)) return true
        for (i in 0 until 8) if (toFoundation(TAB + i, FND, 4)) return true
        return false
    }
}
