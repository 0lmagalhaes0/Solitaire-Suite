package top.lmdevs.solitaire.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.lmdevs.solitaire.AppViewModel
import top.lmdevs.solitaire.data.Ranks
import top.lmdevs.solitaire.engine.Card

@Composable
fun ThemeScreen(vm: AppViewModel) {
    val current = vm.theme
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PillButton("‹  Back", accent = current.accent) { vm.goMenu() }
            Spacer(Modifier.width(14.dp))
            Text("Themes & customise", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Rank up to unlock more themes.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp
        )
        Spacer(Modifier.height(16.dp))

        Text("Your cards", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        LivePreview(current)
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Customise",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            PillButton("Reset", accent = current.accent) { vm.resetElements() }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Mix elements from any theme you have unlocked.",
            color = Color.White.copy(alpha = 0.65f),
            fontSize = 13.sp
        )
        Spacer(Modifier.height(12.dp))
        val unlockedThemes = Themes.all.filter { vm.isThemeUnlocked(it) }
        for (e in Element.values()) {
            Text(e.label, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            val src = vm.elementSource(e)
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (t in unlockedThemes) {
                    val chosen = if (src < 0) t.id == vm.baseTheme.id else t.id == src
                    val shape = RoundedCornerShape(14.dp)
                    Column(
                        Modifier
                            .clip(shape)
                            .border(if (chosen) 2.dp else 1.dp, if (chosen) current.accent else Color(0x33FFFFFF), shape)
                            .clickable { vm.setElement(e, t) }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ElementChip(e, t)
                        Spacer(Modifier.height(4.dp))
                        Text(t.name, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text("Themes", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        for (t in Themes.all) {
            val unlocked = vm.isThemeUnlocked(t)
            val selected = t.id == current.id
            val shape = RoundedCornerShape(22.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Color(0x30000000))
                    .border(
                        if (selected) 2.dp else 1.dp,
                        if (selected) current.accent else Color(0x22FFFFFF),
                        shape
                    )
                    .clickable(enabled = unlocked) { vm.selectTheme(t) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ThemePreview(t, unlocked)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        when {
                            selected -> "Selected"
                            unlocked -> "Tap to use"
                            else -> "Unlocks at rank ${t.minRank + 1} · ${Ranks.all[t.minRank].name}"
                        },
                        color = if (selected) current.accent else Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp
                    )
                }
                if (!unlocked) Text("🔒", fontSize = 20.sp)
            }
            Spacer(Modifier.height(12.dp))
        }

    }
}

@Composable
private fun ElementChip(e: Element, t: CardTheme) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD } }
    val d = LocalDensity.current.density
    Canvas(Modifier.size(width = 64.dp, height = 56.dp).clip(RoundedCornerShape(10.dp))) {
        val cw = size.height * 0.56f
        val ch = cw * 1.42f
        val r = Rect((size.width - cw) / 2f, (size.height - ch) / 2f, (size.width + cw) / 2f, (size.height + ch) / 2f)
        when (e) {
            Element.TABLE -> drawRect(Brush.verticalGradient(listOf(t.tableTop, t.tableBottom)))
            Element.FACE -> {
                drawRect(Color(0xFF30343A))
                drawFace(r, Card(1, 0, true), t, paint, d)
            }
            Element.BACK -> {
                drawRect(Color(0xFF30343A))
                drawBack(r, t, d)
            }
            Element.SUITS -> {
                drawRect(t.face)
                drawSuit(1, size.width * 0.12f, size.height * 0.28f, size.height * 0.44f, t.red)
                drawSuit(0, size.width * 0.54f, size.height * 0.28f, size.height * 0.44f, t.black)
            }
        }
    }
}

@Composable
private fun ThemePreview(t: CardTheme, unlocked: Boolean) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD } }
    val d = LocalDensity.current.density
    Box(Modifier.size(width = 112.dp, height = 76.dp).clip(RoundedCornerShape(14.dp))) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(listOf(t.tableTop, t.tableBottom)))
            val cw = size.height * 0.5f
            val ch = cw * 1.42f
            val y = (size.height - ch) / 2f
            val x0 = size.width * 0.08f
            val backRect = Rect(x0, y, x0 + cw, y + ch)
            val faceRect = Rect(x0 + cw * 0.8f, y, x0 + cw * 1.8f, y + ch)
            val faceRect2 = Rect(x0 + cw * 1.6f, y, x0 + cw * 2.6f, y + ch)
            drawBack(backRect, t, d)
            drawFace(faceRect, Card(12, 1, true), t, paint, d)
            drawFace(faceRect2, Card(1, 0, true), t, paint, d)
            if (!unlocked) drawRect(Color(0x99000000), Offset.Zero, size)
        }
    }
}

/** Shows the theme exactly as it will appear in game, including any customised elements. */
@Composable
private fun LivePreview(t: CardTheme) {
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD } }
    val d = LocalDensity.current.density
    Canvas(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp))) {
        drawRect(Brush.verticalGradient(listOf(t.tableTop, t.tableBottom)))
        val ch = size.height * 0.78f
        val cw = ch / 1.42f
        val y = (size.height - ch) / 2f
        val cards = listOf(Card(1, 1, true), Card(7, 0, true), Card(12, 1, true), Card(13, 3, true), Card(11, 2, true))
        val gap = cw * 0.18f
        val total = (cards.size + 1) * cw + cards.size * gap
        var x = (size.width - total) / 2f
        drawBack(Rect(x, y, x + cw, y + ch), t, d)
        x += cw + gap
        for (c in cards) {
            drawFace(Rect(x, y, x + cw, y + ch), c, t, paint, d)
            x += cw + gap
        }
    }
}
