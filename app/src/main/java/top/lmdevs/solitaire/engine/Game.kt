package top.lmdevs.solitaire.engine

/**
 * Base class of all games. Every game is a list of piles; the UI only needs
 * [piles], [selection], [tap], [undo] and a few status flags, so all four games
 * share one board renderer.
 *
 * Undo works with full snapshots taken right before every state-changing move.
 */
abstract class Game(val type: GameType, val seed: Long) {

    /** Width of the board in column units. */
    abstract val cols: Float

    open val centerVertically: Boolean get() = false

    /** Klondike: cards per draw (1/3). Spider: suit count (1/2/4). Others: 0. */
    open val variant: Int get() = 0

    val piles: ArrayList<Pile> = ArrayList()

    var moves: Int = 0
        protected set
    var score: Int = 0
        protected set
    var undos: Int = 0
        private set
    var selection: Selection? = null
        protected set

    /** Transient hint for the UI (e.g. why a move was refused). Rewritten on every tap. */
    var message: String? = null
        protected set

    protected var streak: Int = 0

    private class Snapshot(val piles: List<Pile>, val moves: Int, val score: Int, val streak: Int)

    private val history = ArrayList<Snapshot>()

    val canUndo: Boolean get() = history.isNotEmpty()

    protected fun record() {
        val copy = ArrayList<Pile>(piles.size)
        for (p in piles) copy.add(p.copyPile())
        history.add(Snapshot(copy, moves, score, streak))
        if (history.size > 1000) history.removeAt(0)
    }

    fun undo(): Boolean {
        if (history.isEmpty()) return false
        val s = history.removeAt(history.size - 1)
        piles.clear()
        piles.addAll(s.piles)
        moves = s.moves
        score = s.score
        streak = s.streak
        selection = null
        message = null
        undos++
        return true
    }

    fun clearSelection() {
        selection = null
    }

    abstract val isWon: Boolean

    /**
     * Handles a tap. [index] is the tapped card inside the pile, or -1 for an empty pile.
     * A tap on a movable card plays it to the best available destination.
     */
    abstract fun tap(pileId: Int, index: Int): Boolean

    /** Drag and drop: moves card [fromIndex] (and everything on top of it) to [toPile] if legal. */
    abstract fun moveTo(fromPile: Int, fromIndex: Int, toPile: Int): Boolean

    /** True if the card at [index] may be picked up and dragged. */
    abstract fun canDrag(pileId: Int, index: Int): Boolean

    /**
     * Suggests the most useful legal move (unlimited, free). Candidates are found by playing each
     * move and undoing it again, so the hint always agrees with the real rules.
     */
    fun findHint(): Hint? {
        val savedSel = selection
        val savedMsg = message
        var best: Hint? = null
        var bestScore = 0f
        val pileCount = piles.size
        for (pid in 0 until pileCount) {
            // undo() swaps in fresh Pile objects, so always re-read the pile
            var p = piles[pid]
            if (p.kind == PileKind.STOCK || p.kind == PileKind.FOUNDATION) continue
            val cardCount = p.cards.size
            for (i in 0 until cardCount) {
                p = piles[pid]
                if (i >= p.cards.size || !canDrag(p.id, i)) continue
                val card = p.cards[i]
                val count = p.cards.size - i
                val reveals = p.kind == PileKind.TABLEAU && i > 0 && !p.cards[i - 1].faceUp
                val wholeColumn = p.kind == PileKind.TABLEAU && i == 0
                val before = moves
                val undosBefore = undos
                tap(p.id, i)
                if (moves != before) {
                    var dest: Pile? = null
                    for (q in piles) if (q.id != p.id && q.cards.any { it.uid == card.uid }) dest = q
                    var score = 0f
                    if (dest != null) {
                        val joinsSuit = dest.kind == PileKind.TABLEAU && dest.cards.size > count &&
                            dest.cards[dest.cards.size - count - 1].suit == card.suit
                        score = when {
                            dest.kind == PileKind.FOUNDATION -> 5f
                            reveals -> 4f
                            p.kind == PileKind.PEAK -> 2f
                            p.kind == PileKind.WASTE -> 3f
                            type == GameType.SPIDER && joinsSuit -> 2f
                            type == GameType.SPIDER -> 0f
                            p.kind == PileKind.FREECELL -> 2.5f
                            dest.kind == PileKind.FREECELL -> 0.2f
                            wholeColumn -> 1.5f
                            type == GameType.FREECELL -> 0.6f
                            else -> 0f // shuffling a face-up run sideways achieves nothing
                        }
                        if (score > bestScore) {
                            bestScore = score
                            best = Hint(p.id, i, dest.id)
                        }
                    }
                    undo()
                    undos = undosBefore
                }
            }
        }
        if (best == null) {
            for (pid in 0 until pileCount) {
                if (piles[pid].kind != PileKind.STOCK) continue
                val before = moves
                val undosBefore = undos
                tap(pid, 0)
                if (moves != before) {
                    best = Hint(pid, -1, pid)
                    undo()
                    undos = undosBefore
                    break
                }
            }
        }
        selection = savedSel
        message = savedMsg
        return best
    }

    open fun isStuck(): Boolean = false
    open fun canAutoFinish(): Boolean = false
    open fun autoStep(): Boolean = false

    // ---------------------------------------------------------------- helpers

    protected fun standardDeck(): MutableList<Card> {
        val l = ArrayList<Card>(52)
        for (s in 0..3) for (r in 1..13) l.add(Card(r, s, false, s * 13 + r))
        return l
    }

    /** Turns the top card face-up. Returns true if something was flipped. */
    protected fun flipTop(p: Pile): Boolean {
        val t = p.top ?: return false
        if (t.faceUp) return false
        p.cards[p.cards.size - 1] = t.up()
        return true
    }

    protected open fun afterRemove(src: Pile) {
        if (src.kind == PileKind.TABLEAU && flipTop(src)) score += 5
    }

    /** Finds the foundation (ids first until first+count) that accepts [card], or null. */
    protected fun foundationFor(card: Card, first: Int, count: Int): Pile? {
        for (i in 0 until count) {
            val f = piles[first + i]
            val t = f.top
            if (t != null && t.suit == card.suit && t.rank == card.rank - 1) return f
        }
        if (card.rank == 1) {
            for (i in 0 until count) {
                val f = piles[first + i]
                if (f.isEmpty) return f
            }
        }
        return null
    }

    /** Moves the top card of [fromId] to a foundation if possible. */
    protected fun toFoundation(fromId: Int, first: Int, count: Int): Boolean {
        val src = piles[fromId]
        if (src.kind == PileKind.FOUNDATION) return false
        val card = src.top ?: return false
        if (!card.faceUp) return false
        val f = foundationFor(card, first, count) ?: return false
        record()
        src.cards.removeAt(src.cards.size - 1)
        f.cards.add(card)
        afterRemove(src)
        score += 10
        moves++
        return true
    }
}

fun createGame(type: GameType, seed: Long, variant: Int): Game = when (type) {
    GameType.KLONDIKE -> KlondikeGame(seed, if (variant == 3) 3 else 1)
    GameType.FREECELL -> FreeCellGame(seed)
    GameType.SPIDER -> SpiderGame(seed, if (variant == 2 || variant == 4) variant else 1)
    GameType.TRIPEAKS -> TriPeaksGame(seed)
}
