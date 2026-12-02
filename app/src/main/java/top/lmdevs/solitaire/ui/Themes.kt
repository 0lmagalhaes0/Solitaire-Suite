package top.lmdevs.solitaire.ui

import androidx.compose.ui.graphics.Color

enum class BackStyle { DIAMONDS, STRIPES, DOTS, GRID }

/** Each theme has its own card face design. */
enum class FaceStyle { CLASSIC, MODERN, ELEGANT, ROUNDED, VINTAGE, NEON }

class CardTheme(
    val id: Int,
    val name: String,
    /** Rank index (see Ranks) needed to unlock the theme. */
    val minRank: Int,
    val tableTop: Color,
    val tableBottom: Color,
    val face: Color,
    val faceBorder: Color,
    val back1: Color,
    val back2: Color,
    val backAccent: Color,
    val red: Color,
    val black: Color,
    val accent: Color,
    val slot: Color,
    val backStyle: BackStyle,
    val faceStyle: FaceStyle
)

object Themes {
    val all: List<CardTheme> = listOf(
        CardTheme(
            id = 0, name = "Classic Felt", minRank = 0,
            tableTop = Color(0xFF1B7A4B), tableBottom = Color(0xFF0B4A2C),
            face = Color(0xFFFDFCF7), faceBorder = Color(0xFFB8B2A0),
            back1 = Color(0xFF2458B3), back2 = Color(0xFF122E66), backAccent = Color(0xFFBBD2FF),
            red = Color(0xFFD32F2F), black = Color(0xFF1A1A1A),
            accent = Color(0xFFFFD54F), slot = Color.White, backStyle = BackStyle.DIAMONDS, faceStyle = FaceStyle.CLASSIC
        ),
        CardTheme(
            id = 1, name = "Midnight", minRank = 0,
            tableTop = Color(0xFF2A2766), tableBottom = Color(0xFF0B0A24),
            face = Color(0xFFF4F4FA), faceBorder = Color(0xFF9A9AB8),
            back1 = Color(0xFF7B4BD6), back2 = Color(0xFF3B1F7A), backAccent = Color(0xFFE0D2FF),
            red = Color(0xFFE53966), black = Color(0xFF1C1C2E),
            accent = Color(0xFF7CF5FF), slot = Color(0xFFCFC6FF), backStyle = BackStyle.STRIPES, faceStyle = FaceStyle.MODERN
        ),
        CardTheme(
            id = 2, name = "Sunset", minRank = 2,
            tableTop = Color(0xFFE8663D), tableBottom = Color(0xFF6E1B55),
            face = Color(0xFFFFF8EE), faceBorder = Color(0xFFD9B99B),
            back1 = Color(0xFF9C2F63), back2 = Color(0xFF4A1442), backAccent = Color(0xFFFFD9A8),
            red = Color(0xFFC62828), black = Color(0xFF2B1B17),
            accent = Color(0xFFFFE082), slot = Color(0xFFFFE9D0), backStyle = BackStyle.DOTS, faceStyle = FaceStyle.ELEGANT
        ),
        CardTheme(
            id = 3, name = "Ocean", minRank = 3,
            tableTop = Color(0xFF1E88A8), tableBottom = Color(0xFF0A3D62),
            face = Color(0xFFF7FCFF), faceBorder = Color(0xFFA5C4D4),
            back1 = Color(0xFF00897B), back2 = Color(0xFF004D40), backAccent = Color(0xFFB2FFF2),
            red = Color(0xFFD84315), black = Color(0xFF0D2B3A),
            accent = Color(0xFFFFF176), slot = Color(0xFFD6F4FF), backStyle = BackStyle.GRID, faceStyle = FaceStyle.ROUNDED
        ),
        CardTheme(
            id = 4, name = "Kraft", minRank = 4,
            tableTop = Color(0xFF9C7A54), tableBottom = Color(0xFF50391F),
            face = Color(0xFFFFFBF2), faceBorder = Color(0xFFC9B79A),
            back1 = Color(0xFF3F5560), back2 = Color(0xFF1C2A30), backAccent = Color(0xFFD7E3E8),
            red = Color(0xFFC62828), black = Color(0xFF212121),
            accent = Color(0xFFFFB74D), slot = Color(0xFFFFEFD5), backStyle = BackStyle.DIAMONDS, faceStyle = FaceStyle.VINTAGE
        ),
        CardTheme(
            id = 5, name = "Neon", minRank = 5,
            tableTop = Color(0xFF191930), tableBottom = Color(0xFF050508),
            face = Color(0xFF1A1A2C), faceBorder = Color(0xFF00E5FF),
            back1 = Color(0xFF2B0A4D), back2 = Color(0xFF0A0014), backAccent = Color(0xFFFF2BD6),
            red = Color(0xFFFF4D8D), black = Color(0xFF39FF14),
            accent = Color(0xFFFFEA00), slot = Color(0xFF00E5FF), backStyle = BackStyle.GRID, faceStyle = FaceStyle.NEON
        )
    )

    fun byId(id: Int): CardTheme = all.firstOrNull { it.id == id } ?: all[0]

    /**
     * Builds the theme actually used on screen: [base] with individual elements swapped for the
     * ones of other themes. [overrides] maps an element to a theme id; unknown ids are ignored.
     */
    fun resolve(base: CardTheme, overrides: Map<Element, Int>): CardTheme {
        fun pick(e: Element): CardTheme = overrides[e]?.let { id -> all.firstOrNull { it.id == id } } ?: base
        val table = pick(Element.TABLE)
        val face = pick(Element.FACE)
        val back = pick(Element.BACK)
        val suits = pick(Element.SUITS)
        return CardTheme(
            id = base.id, name = base.name, minRank = base.minRank,
            tableTop = table.tableTop, tableBottom = table.tableBottom, slot = table.slot,
            face = face.face, faceBorder = face.faceBorder, faceStyle = face.faceStyle,
            back1 = back.back1, back2 = back.back2, backAccent = back.backAccent, backStyle = back.backStyle,
            red = suits.red, black = suits.black,
            accent = base.accent
        )
    }
}

/** The parts of a theme the player can mix and match. */
enum class Element(val label: String) {
    TABLE("Background"),
    FACE("Card faces"),
    BACK("Card backs"),
    SUITS("Suit colours")
}
