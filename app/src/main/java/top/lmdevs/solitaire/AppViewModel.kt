package top.lmdevs.solitaire

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.lmdevs.solitaire.audio.AudioEngine
import top.lmdevs.solitaire.audio.Sfx
import top.lmdevs.solitaire.data.Ranks
import top.lmdevs.solitaire.data.Scoring
import top.lmdevs.solitaire.engine.Game
import top.lmdevs.solitaire.engine.GameType
import top.lmdevs.solitaire.engine.Hint
import top.lmdevs.solitaire.engine.createGame
import androidx.compose.runtime.mutableStateMapOf
import top.lmdevs.solitaire.ui.CardTheme
import top.lmdevs.solitaire.ui.Element
import top.lmdevs.solitaire.ui.Themes
import kotlin.random.Random

enum class Screen { MENU, GAME, THEMES }

class WinResult(
    val xpGained: Int,
    val oldRank: Int,
    val newRank: Int,
    val score: Int,
    val moves: Int,
    val seconds: Int,
    val animation: Int = 0
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs: SharedPreferences =
        app.getSharedPreferences("solitaire_prefs", Context.MODE_PRIVATE)

    var screen by mutableStateOf(Screen.MENU)
        private set
    var game by mutableStateOf<Game?>(null)
        private set

    /** Bumped after every change of the (non-observable) game object to trigger redraws. */
    var version by mutableIntStateOf(0)
        private set
    var seconds by mutableIntStateOf(0)
        private set
    var xp by mutableIntStateOf(prefs.getInt("xp", 0))
        private set
    var themeId by mutableIntStateOf(prefs.getInt("theme", 0))
        private set
    var klondikeDraw3 by mutableStateOf(prefs.getBoolean("draw3", false))
        private set
    var spiderSuits by mutableIntStateOf(prefs.getInt("spider", 1))
        private set
    var result by mutableStateOf<WinResult?>(null)
        private set
    var stuck by mutableStateOf(false)
        private set
    var toast by mutableStateOf<String?>(null)
        private set
    var autoRunning by mutableStateOf(false)
        private set
    var hint by mutableStateOf<Hint?>(null)
        private set
    private var statsVersion by mutableIntStateOf(0)

    /** Per-element theme overrides (element -> theme id); only unlocked themes are ever stored. */
    private val overrides = mutableStateMapOf<Element, Int>().also { m ->
        for (e in Element.values()) {
            val id = prefs.getInt("el_${e.name}", -1)
            if (id >= 0) m[e] = id
        }
    }

    val audio = AudioEngine(app)

    var sfxOn by mutableStateOf(prefs.getBoolean("sfx", true))
        private set
    var musicOn by mutableStateOf(prefs.getBoolean("music", true))
        private set

    init {
        audio.sfxOn = sfxOn
        audio.setMusic(musicOn)
    }

    fun setSfx(on: Boolean) {
        sfxOn = on
        audio.sfxOn = on
        prefs.edit().putBoolean("sfx", on).apply()
        if (on) audio.play(Sfx.PLACE)
    }

    fun setMusic(on: Boolean) {
        musicOn = on
        audio.setMusic(on)
        prefs.edit().putBoolean("music", on).apply()
    }

    override fun onCleared() {
        audio.release()
    }

    val baseTheme: CardTheme get() = Themes.byId(themeId)

    /** The theme in use: the selected one with any customised elements swapped in. */
    val theme: CardTheme
        get() = Themes.resolve(baseTheme, overrides.filterValues { id ->
            Themes.all.any { it.id == id && isThemeUnlocked(it) }
        })

    /** Theme id supplying [e], or -1 when it follows the selected theme. */
    fun elementSource(e: Element): Int = overrides[e] ?: -1

    fun setElement(e: Element, source: CardTheme?) {
        if (source == null || source.id == themeId) {
            overrides.remove(e)
            prefs.edit().remove("el_${e.name}").apply()
        } else if (isThemeUnlocked(source)) {
            overrides[e] = source.id
            prefs.edit().putInt("el_${e.name}", source.id).apply()
        }
    }

    fun resetElements() {
        overrides.clear()
        val ed = prefs.edit()
        for (e in Element.values()) ed.remove("el_${e.name}")
        ed.apply()
    }

    val hasActiveGame: Boolean
        get() {
            val g = game
            return g != null && !g.isWon
        }

    fun wins(type: GameType): Int {
        statsVersion // read for recomposition
        return prefs.getInt("wins_${type.name}", 0)
    }

    fun played(type: GameType): Int {
        statsVersion
        return prefs.getInt("played_${type.name}", 0)
    }

    // ------------------------------------------------------------ navigation

    fun goMenu() {
        screen = Screen.MENU
    }

    fun openThemes() {
        screen = Screen.THEMES
    }

    fun resume() {
        if (game != null) screen = Screen.GAME
    }

    // ------------------------------------------------------------ settings

    fun setDraw3(value: Boolean) {
        klondikeDraw3 = value
        prefs.edit().putBoolean("draw3", value).apply()
    }

    fun chooseSpiderSuits(value: Int) {
        spiderSuits = value
        prefs.edit().putInt("spider", value).apply()
    }

    fun isThemeUnlocked(t: CardTheme): Boolean = t.minRank <= Ranks.indexFor(xp)

    fun selectTheme(t: CardTheme) {
        if (!isThemeUnlocked(t)) return
        themeId = t.id
        prefs.edit().putInt("theme", t.id).apply()
    }

    // ------------------------------------------------------------ game flow

    fun startGame(type: GameType) {
        val variant = when (type) {
            GameType.KLONDIKE -> if (klondikeDraw3) 3 else 1
            GameType.SPIDER -> spiderSuits
            else -> 0
        }
        launchGame(createGame(type, Random.nextLong(), variant), countPlayed = true)
    }

    fun newGame() {
        val g = game ?: return
        launchGame(createGame(g.type, Random.nextLong(), g.variant), countPlayed = true)
    }

    fun restart() {
        val g = game ?: return
        launchGame(createGame(g.type, g.seed, g.variant), countPlayed = false)
    }

    private fun launchGame(g: Game, countPlayed: Boolean) {
        if (countPlayed) {
            val key = "played_${g.type.name}"
            prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
            statsVersion++
        }
        audio.play(Sfx.SHUFFLE)
        game = g
        seconds = 0
        result = null
        stuck = false
        toast = null
        autoRunning = false
        hint = null
        screen = Screen.GAME
        version++
    }

    fun onTap(pileId: Int, index: Int) {
        val g = game ?: return
        if (autoRunning || result != null) return
        val before = g.moves
        val faceUps = faceUpCount(g)
        val stock = g.piles[pileId].kind == top.lmdevs.solitaire.engine.PileKind.STOCK
        g.tap(pileId, index)
        if (g.moves != before) {
            if (stock) audio.play(if (g.type == GameType.SPIDER) Sfx.DEAL else Sfx.DRAW)
            else playPlace(g, faceUps)
        } else if (g.message != null) audio.play(Sfx.ERROR)
        afterAction(g)
    }

    /** Drag and drop. Returns true if the move was legal and has been played. */
    fun onMove(fromPile: Int, fromIndex: Int, toPile: Int): Boolean {
        val g = game ?: return false
        if (autoRunning || result != null) return false
        val faceUps = faceUpCount(g)
        if (!g.moveTo(fromPile, fromIndex, toPile)) {
            toast = g.message
            if (g.message != null) audio.play(Sfx.ERROR)
            return false
        }
        playPlace(g, faceUps)
        afterAction(g)
        return true
    }

    private fun faceUpCount(g: Game): Int = g.piles.sumOf { p -> p.cards.count { it.faceUp } }

    /** The card lands; if that uncovered a card, its flip is heard just after. */
    private fun playPlace(g: Game, faceUpsBefore: Int) {
        audio.play(Sfx.PLACE)
        if (faceUpCount(g) > faceUpsBefore) {
            viewModelScope.launch {
                delay(110)
                audio.play(Sfx.FLIP)
            }
        }
    }

    fun showHint() {
        val g = game ?: return
        if (autoRunning || result != null) return
        val h = g.findHint()
        hint = h
        toast = if (h == null) "No moves available" else null
        version++
    }

    fun clearHint() {
        hint = null
    }

    fun clearSelection() {
        val g = game ?: return
        g.clearSelection()
        version++
    }

    fun undo() {
        val g = game ?: return
        if (autoRunning || result != null) return
        if (g.undo()) {
            audio.play(Sfx.UNDO)
            afterAction(g)
        }
    }

    fun tick() {
        val g = game ?: return
        if (result == null && !g.isWon && !autoRunning) seconds++
    }

    fun dismissStuck() {
        stuck = false
    }

    fun clearToast() {
        toast = null
    }

    fun autoFinish() {
        val g = game ?: return
        if (autoRunning || result != null || !g.canAutoFinish()) return
        autoRunning = true
        viewModelScope.launch {
            while (game === g && g.autoStep()) {
                version++
                delay(60)
            }
            if (game === g) {
                autoRunning = false
                afterAction(g)
            }
        }
    }

    private fun afterAction(g: Game) {
        hint = null
        toast = g.message
        stuck = g.isStuck()
        version++
        if (g.isWon && result == null) onWin(g)
    }

    private fun onWin(g: Game) {
        val gained = Scoring.xpForWin(g.type, g.variant, seconds, g.undos)
        val oldRank = Ranks.indexFor(xp)
        xp += gained
        val newRank = Ranks.indexFor(xp)
        val winKey = "wins_${g.type.name}"
        val bestKey = "best_${g.type.name}"
        prefs.edit()
            .putInt("xp", xp)
            .putInt(winKey, prefs.getInt(winKey, 0) + 1)
            .putInt(bestKey, maxOf(prefs.getInt(bestKey, 0), g.score))
            .apply()
        statsVersion++
        stuck = false
        audio.play(Sfx.WIN)
        result = WinResult(
            gained, oldRank, newRank, g.score, g.moves, seconds,
            Random.nextInt(top.lmdevs.solitaire.ui.WinAnimations.COUNT)
        )
    }
}
