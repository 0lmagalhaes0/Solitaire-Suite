package top.lmdevs.solitaire.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.delay
import top.lmdevs.solitaire.AppViewModel
import top.lmdevs.solitaire.data.Ranks
import top.lmdevs.solitaire.engine.GameType

private enum class Confirm { NEW, RESTART }

@Composable
fun GameScreen(vm: AppViewModel) {
    val game = vm.game ?: return
    val th = vm.theme
    val ver = vm.version
    val result = vm.result
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var showSummary by remember(result) { mutableStateOf(false) }
    LaunchedEffect(result) {
        if (result != null) {
            delay(4500)
            showSummary = true
        }
    }

    // game clock
    LaunchedEffect(game, result == null) {
        while (true) {
            delay(1000)
            vm.tick()
        }
    }
    LaunchedEffect(vm.hint) {
        if (vm.hint != null) {
            delay(4000)
            vm.clearHint()
        }
    }
    // auto-hide hints
    val toast = vm.toast
    LaunchedEffect(toast) {
        if (toast != null) {
            delay(2200)
            vm.clearToast()
        }
    }

    val variantText = when (game.type) {
        GameType.KLONDIKE -> if (game.variant == 3) "  ·  Draw 3" else "  ·  Draw 1"
        GameType.SPIDER -> if (game.variant == 1) "  ·  1 suit" else "  ·  ${game.variant} suits"
        else -> ""
    }

    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val header: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PillButton("‹", accent = th.accent) { vm.goMenu() }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    game.type.title + variantText,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    Ranks.all[Ranks.indexFor(vm.xp)].name + "  ·  " + vm.xp + " XP",
                    color = th.accent,
                    fontSize = 12.sp
                )
            }
        }
    }
    val stats: @Composable () -> Unit = {
        Stat("SCORE", game.score.toString())
        Stat("MOVES", game.moves.toString())
        Stat("TIME", formatTime(vm.seconds))
    }
    val actions: @Composable (Modifier, Boolean) -> Unit = { bm, cp ->
        PillButton(
            "Undo",
            bm,
            compact = cp,
            accent = th.accent,
            primary = true,
            enabled = game.canUndo && !vm.autoRunning && result == null
        ) { vm.undo() }
        PillButton("Hint", bm, compact = cp, accent = th.accent, enabled = !vm.autoRunning && result == null) { vm.showHint() }
        PillButton("New", bm, compact = cp, accent = th.accent, enabled = !vm.autoRunning) {
            if (game.moves > 0 && !game.isWon) confirm = Confirm.NEW else vm.newGame()
        }
        PillButton("Restart", bm, compact = cp, accent = th.accent, enabled = !vm.autoRunning) {
            if (game.moves > 0 && !game.isWon) confirm = Confirm.RESTART else vm.restart()
        }
        if (game.canAutoFinish()) {
            PillButton("Finish", bm, compact = cp, accent = th.accent, primary = true, enabled = !vm.autoRunning) {
                vm.autoFinish()
            }
        }
    }
    val board: @Composable (Modifier) -> Unit = { mod ->
        Box(mod) {
            BoardView(
                game = game,
                version = ver,
                theme = th,
                onTap = { pile, index -> vm.onTap(pile, index) },
                onMove = { from, index, to -> vm.onMove(from, index, to) },
                onBackgroundTap = { vm.clearSelection() },
                modifier = Modifier.fillMaxSize(),
                hint = vm.hint
            )
            if (toast != null) {
                Text(
                    toast,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp, start = 24.dp, end = 24.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xE6101418))
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (landscape) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .width(168.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    header()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Stat("SCORE", game.score.toString()); Stat("MOVES", game.moves.toString()) }
                        Stat("TIME", formatTime(vm.seconds))
                    }
                    actions(Modifier.fillMaxWidth(), false)
                }
                board(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) { header() }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) { stats() }
                board(Modifier.weight(1f).fillMaxWidth())
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) { actions(Modifier.weight(1f), true) }
            }
        }

        if (result != null) {
            WinCelebration(
                kind = result.animation,
                th = th,
                modifier = Modifier.fillMaxSize(),
                onTap = { showSummary = true }
            )
        }
    }

    // ------------------------------------------------------------ dialogs

    val c = confirm
    if (c != null) {
        Dialog(onDismissRequest = { confirm = null }) {
            DialogPanel {
                Text(
                    if (c == Confirm.NEW) "Start a new game?" else "Restart this deal?",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Your current progress in this game will be lost.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                PillButton("Yes", Modifier.fillMaxWidth(), accent = th.accent, primary = true) {
                    confirm = null
                    if (c == Confirm.NEW) vm.newGame() else vm.restart()
                }
                Spacer(Modifier.height(10.dp))
                PillButton("Cancel", Modifier.fillMaxWidth(), accent = th.accent) { confirm = null }
            }
        }
    }

    if (result != null && showSummary) {
        Dialog(onDismissRequest = {}) {
            DialogPanel {
                Text("You won!", color = th.accent, fontSize = 30.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(4.dp))
                Text(
                    "+${result.xpGained} XP",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(14.dp))
                RankSummary(vm.xp, th.accent)
                if (result.newRank > result.oldRank) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Rank up!  You are now ${Ranks.all[result.newRank].name}",
                        color = th.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        textAlign = TextAlign.Center
                    )
                    val unlocked = Themes.all.filter { it.minRank > result.oldRank && it.minRank <= result.newRank }
                    if (unlocked.isNotEmpty()) {
                        Text(
                            "New theme: " + unlocked.joinToString { it.name },
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Score ${result.score}  ·  ${result.moves} moves  ·  ${formatTime(result.seconds)}",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                PillButton("Play again", Modifier.fillMaxWidth(), accent = th.accent, primary = true) {
                    vm.newGame()
                }
                Spacer(Modifier.height(10.dp))
                PillButton("Menu", Modifier.fillMaxWidth(), accent = th.accent) { vm.goMenu() }
            }
        }
    }

    if (vm.stuck && result == null) {
        Dialog(onDismissRequest = { vm.dismissStuck() }) {
            DialogPanel {
                Text("No more moves", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Undo a few moves to try another path, or start a new deal.",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                PillButton("Undo", Modifier.fillMaxWidth(), accent = th.accent, primary = true) {
                    vm.dismissStuck()
                    vm.undo()
                }
                Spacer(Modifier.height(10.dp))
                PillButton("New game", Modifier.fillMaxWidth(), accent = th.accent) { vm.newGame() }
                Spacer(Modifier.height(10.dp))
                PillButton("Close", Modifier.fillMaxWidth(), accent = th.accent) { vm.dismissStuck() }
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp, letterSpacing = 1.5.sp)
        Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}
