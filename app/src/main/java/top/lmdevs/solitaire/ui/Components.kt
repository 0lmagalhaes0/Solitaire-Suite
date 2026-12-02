package top.lmdevs.solitaire.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.lmdevs.solitaire.data.Ranks
import java.util.Locale
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun PillButton(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFFFFD54F),
    primary: Boolean = false,
    enabled: Boolean = true,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val bg = if (primary) accent else Color(0x33FFFFFF)
    val fg = if (primary) Color(0xFF1A1A1A) else Color.White
    val k = if (enabled) 1f else 0.4f
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(bg.copy(alpha = bg.alpha * k))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = if (compact) 4.dp else 18.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg.copy(alpha = k), fontWeight = FontWeight.SemiBold, fontSize = if (compact) 13.sp else 15.sp, maxLines = 1)
    }
}

@Composable
fun GlassPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .clip(shape)
            .background(Color(0x30000000))
            .border(1.dp, Color(0x22FFFFFF), shape)
            .padding(16.dp),
        content = content
    )
}

@Composable
fun SuitIcon(suit: Int, color: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        drawSuit(suit, 0f, 0f, this.size.minDimension, color)
    }
}

@Composable
fun RankBadge(rankIndex: Int, accent: Color, size: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.55f))))
            .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            (rankIndex + 1).toString(),
            color = Color(0xFF1A1A1A),
            fontWeight = FontWeight.Black,
            fontSize = (size.value * 0.46f).sp
        )
    }
}

@Composable
fun ProgressBar(fraction: Float, accent: Color, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Box(modifier.height(10.dp).clip(shape).background(Color(0x33FFFFFF))) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                .clip(shape)
                .background(Brush.horizontalGradient(listOf(accent.copy(alpha = 0.7f), accent)))
        )
    }
}

@Composable
fun RankSummary(xp: Int, accent: Color) {
    val idx = Ranks.indexFor(xp)
    val rank = Ranks.all[idx]
    Row(verticalAlignment = Alignment.CenterVertically) {
        RankBadge(idx, accent, 52.dp)
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(rank.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(
                "$xp XP" + if (Ranks.isMax(xp)) "  ·  max rank" else "",
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 13.sp
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    ProgressBar(Ranks.progress(xp), accent, Modifier.fillMaxWidth())
    if (!Ranks.isMax(xp)) {
        Spacer(Modifier.height(6.dp))
        Text(
            "${Ranks.xpToNext(xp)} XP to ${Ranks.all[idx + 1].name}",
            color = Color.White.copy(alpha = 0.7f),
            fontSize = 12.sp
        )
    }
}

fun formatTime(totalSeconds: Int): String {
    val m = totalSeconds / 60
    val s = totalSeconds % 60
    return String.format(Locale.US, "%d:%02d", m, s)
}

private class Piece(val x: Float, val y0: Float, val speed: Int, val phase: Float, val color: Int)

/** Falling confetti, drawn full-size behind the win dialog. */
@Composable
fun Confetti(colors: List<Color>, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "confetti")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing), RepeatMode.Restart),
        label = "t"
    )
    val pieces = remember {
        val r = Random(7)
        List(90) {
            Piece(
                x = r.nextFloat(),
                y0 = r.nextFloat(),
                speed = if (r.nextBoolean()) 1 else 2,
                phase = r.nextFloat() * 6.28f,
                color = r.nextInt(colors.size)
            )
        }
    }
    Canvas(modifier) {
        for (p in pieces) {
            val prog = (p.y0 + t * p.speed) % 1f
            val x = p.x * size.width + sin(t * 6.2832f * p.speed + p.phase) * 22f
            val y = prog * (size.height + 40f) - 20f
            rotate(degrees = t * 360f * p.speed + p.phase * 57f, pivot = Offset(x, y)) {
                drawRect(colors[p.color], Offset(x - 6f, y - 3.5f), Size(12f, 7f))
            }
        }
    }
}
