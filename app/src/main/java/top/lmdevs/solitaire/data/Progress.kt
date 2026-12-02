package top.lmdevs.solitaire.data

import top.lmdevs.solitaire.engine.GameType

object Ranks {
    class Rank(val name: String, val minXp: Int)

    val all: List<Rank> = listOf(
        Rank("Rookie", 0),
        Rank("Apprentice", 150),
        Rank("Player", 400),
        Rank("Challenger", 800),
        Rank("Strategist", 1400),
        Rank("Expert", 2200),
        Rank("Master", 3300),
        Rank("Grandmaster", 4800),
        Rank("Legend", 7000),
        Rank("Solitaire Sage", 10000)
    )

    fun indexFor(xp: Int): Int {
        var idx = 0
        for (i in all.indices) if (xp >= all[i].minXp) idx = i
        return idx
    }

    fun isMax(xp: Int): Boolean = indexFor(xp) == all.size - 1

    /** 0..1 progress inside the current rank. */
    fun progress(xp: Int): Float {
        val i = indexFor(xp)
        if (i == all.size - 1) return 1f
        val a = all[i].minXp
        val b = all[i + 1].minXp
        return ((xp - a).toFloat() / (b - a).toFloat()).coerceIn(0f, 1f)
    }

    fun xpToNext(xp: Int): Int {
        val i = indexFor(xp)
        return if (i == all.size - 1) 0 else all[i + 1].minXp - xp
    }
}

object Scoring {
    /**
     * XP for a win: a base value per game and difficulty, a speed bonus of up to +50 %,
     * minus a small penalty per undo (never below half of the base).
     */
    fun xpForWin(type: GameType, variant: Int, seconds: Int, undos: Int): Int {
        val base = when (type) {
            GameType.KLONDIKE -> if (variant == 3) 160 else 100
            GameType.FREECELL -> 120
            GameType.SPIDER -> when (variant) {
                4 -> 350
                2 -> 200
                else -> 100
            }
            GameType.TRIPEAKS -> 90
        }
        val par = when (type) {
            GameType.TRIPEAKS -> 300
            GameType.SPIDER -> 1200
            else -> 600
        }
        val speed = (1f - seconds.toFloat() / par.toFloat()).coerceIn(0f, 1f)
        val bonus = (base * 0.5f * speed).toInt()
        val penalty = minOf(undos * 4, base / 3)
        return maxOf(base / 2, base + bonus - penalty)
    }
}
