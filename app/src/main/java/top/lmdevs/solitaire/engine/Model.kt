package top.lmdevs.solitaire.engine

enum class GameType(val title: String) {
    KLONDIKE("Klondike"),
    FREECELL("FreeCell"),
    SPIDER("Spider"),
    TRIPEAKS("TriPeaks")
}

/** suit: 0 = spades, 1 = hearts, 2 = diamonds, 3 = clubs. rank: 1 (ace) .. 13 (king). */
data class Card(val rank: Int, val suit: Int, val faceUp: Boolean = false) {
    val isRed: Boolean get() = suit == 1 || suit == 2
    fun up(): Card = if (faceUp) this else copy(faceUp = true)
    fun down(): Card = if (!faceUp) this else copy(faceUp = false)
}

enum class PileKind { STOCK, WASTE, FOUNDATION, TABLEAU, FREECELL, PEAK }

/** How the cards of a pile are laid out on screen. */
enum class Fan { NONE, DOWN, RIGHT }

/** Position of a pile in "column units" (x) and "card-height units" (y). */
class Slot(val x: Float, val y: Float, val fan: Fan = Fan.NONE, val window: Int = 1)

class Pile(
    val id: Int,
    val kind: PileKind,
    val slot: Slot,
    val cards: MutableList<Card> = ArrayList()
) {
    fun copyPile(): Pile = Pile(id, kind, slot, ArrayList(cards))
    val top: Card? get() = if (cards.isEmpty()) null else cards[cards.size - 1]
    val isEmpty: Boolean get() = cards.isEmpty()
}

class Selection(val pileId: Int, val index: Int)
