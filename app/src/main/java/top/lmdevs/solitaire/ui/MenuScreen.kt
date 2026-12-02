package top.lmdevs.solitaire.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import top.lmdevs.solitaire.AppViewModel
import top.lmdevs.solitaire.engine.GameType

private fun tagline(t: GameType): String = when (t) {
    GameType.KLONDIKE -> "The classic. Build four stacks from Ace to King."
    GameType.FREECELL -> "Pure strategy. Almost every deal is winnable."
    GameType.SPIDER -> "Assemble full King-to-Ace runs."
    GameType.TRIPEAKS -> "Clear three peaks and chain streaks."
}

private fun suitOf(t: GameType): Int = when (t) {
    GameType.KLONDIKE -> 0
    GameType.FREECELL -> 1
    GameType.SPIDER -> 3
    GameType.TRIPEAKS -> 2
}

@Composable
fun MenuScreen(vm: AppViewModel) {
    val th = vm.theme
    var variantFor by remember { mutableStateOf<GameType?>(null) }
    val active = vm.game

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Text(
            "SOLITAIRE",
            color = Color.White,
            fontSize = 38.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 6.sp
        )
        Text(
            "SUITE  ·  by LMDevs",
            color = th.accent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 3.sp
        )
        Spacer(Modifier.height(18.dp))

        GlassPanel(Modifier.fillMaxWidth()) { RankSummary(vm.xp, th.accent) }
        Spacer(Modifier.height(16.dp))

        if (active != null && vm.hasActiveGame) {
            PillButton(
                "Continue ${active.type.title}",
                Modifier.fillMaxWidth(),
                accent = th.accent,
                primary = true
            ) { vm.resume() }
            Spacer(Modifier.height(16.dp))
        }

        val types = GameType.values()
        for (row in 0 until 2) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (col in 0 until 2) {
                    val type = types[row * 2 + col]
                    GameTile(
                        type = type,
                        wins = vm.wins(type),
                        played = vm.played(type),
                        th = th,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (type == GameType.KLONDIKE || type == GameType.SPIDER) variantFor = type
                        else vm.startGame(type)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        PillButton("Themes", Modifier.fillMaxWidth(), accent = th.accent) { vm.openThemes() }
        Spacer(Modifier.height(14.dp))
        GlassPanel(Modifier.fillMaxWidth()) {
            Text("Settings", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            SettingSwitch("Sound effects", vm.sfxOn, th.accent) { vm.setSfx(it) }
            SettingSwitch("Background music", vm.musicOn, th.accent) { vm.setMusic(it) }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Win games to earn XP, climb the ranks and unlock new themes.",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp
        )
    }

    val vf = variantFor
    if (vf != null) {
        Dialog(onDismissRequest = { variantFor = null }) {
            DialogPanel {
                Text(vf.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Choose a difficulty", color = Color.White.copy(alpha = 0.7f), fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                if (vf == GameType.KLONDIKE) {
                    VariantButton("Draw 1  ·  relaxed", th.accent) {
                        vm.setDraw3(false); variantFor = null; vm.startGame(vf)
                    }
                    VariantButton("Draw 3  ·  classic, +60% XP", th.accent) {
                        vm.setDraw3(true); variantFor = null; vm.startGame(vf)
                    }
                } else {
                    VariantButton("1 suit  ·  easy", th.accent) {
                        vm.chooseSpiderSuits(1); variantFor = null; vm.startGame(vf)
                    }
                    VariantButton("2 suits  ·  medium, 2× XP", th.accent) {
                        vm.chooseSpiderSuits(2); variantFor = null; vm.startGame(vf)
                    }
                    VariantButton("4 suits  ·  hard, 3.5× XP", th.accent) {
                        vm.chooseSpiderSuits(4); variantFor = null; vm.startGame(vf)
                    }
                }
            }
        }
    }
}

@Composable
private fun VariantButton(text: String, accent: Color, onClick: () -> Unit) {
    PillButton(text, Modifier.fillMaxWidth(), accent = accent, primary = true, onClick = onClick)
    Spacer(Modifier.height(10.dp))
}

@Composable
fun DialogPanel(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFF1C2127))
            .verticalScroll(rememberScrollState())
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) { content() }
}

@Composable
private fun GameTile(
    type: GameType,
    wins: Int,
    played: Int,
    th: CardTheme,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val iconColor = if (type == GameType.FREECELL || type == GameType.TRIPEAKS) th.red.copy(alpha = 1f) else Color.White
    Box(
        modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(0x40FFFFFF), Color(0x14000000))))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Column {
            SuitIcon(suitOf(type), if (iconColor == Color.White) Color.White else lighten(iconColor), 38.dp)
            Spacer(Modifier.height(10.dp))
            Text(type.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(tagline(type), color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(10.dp))
            Text(
                "Wins $wins  ·  Played $played",
                color = th.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private fun lighten(c: Color): Color = Color(
    red = c.red + (1f - c.red) * 0.35f,
    green = c.green + (1f - c.green) * 0.35f,
    blue = c.blue + (1f - c.blue) * 0.35f,
    alpha = 1f
)

@Composable
private fun SettingSwitch(label: String, checked: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color(0xFF1A1A1A))
        )
    }
}
