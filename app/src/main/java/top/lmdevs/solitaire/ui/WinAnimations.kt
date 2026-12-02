package top.lmdevs.solitaire.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as GfxCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import top.lmdevs.solitaire.engine.Card
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Victory animations. One is picked at random for every win. */
object WinAnimations {
    const val COUNT = 5
    val names = listOf("Cascade", "Fountain", "Fireworks", "Spiral", "Card rain")
}

private fun cardAt(k: Int): Card = Card(13 - (k / 4) % 13, k % 4, true)

@Composable
fun WinCelebration(kind: Int, th: CardTheme, modifier: Modifier = Modifier, onTap: () -> Unit) {
    var time by remember { mutableLongStateOf(0L) }
    LaunchedEffect(kind) {
        val t0 = androidx.compose.runtime.withFrameNanos { it }
        while (true) androidx.compose.runtime.withFrameNanos { time = it - t0 }
    }
    val d = LocalDensity.current.density
    val paint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD } }
    val cascade = remember(kind) { CascadeState() }

    Canvas(modifier.pointerInput(Unit) { detectTapGestures { onTap() } }) {
        val t = time / 1e9f
        drawRect(Brush.verticalGradient(listOf(th.tableTop, th.tableBottom)))
        val cw = min(size.width * 0.15f, size.height * 0.2f)
        when (kind) {
            0 -> drawCascade(cascade, t, cw, th, paint, d)
            1 -> drawFountain(t, cw, th, paint, d)
            2 -> drawFireworks(t, th)
            3 -> drawSpiral(t, cw, th, paint, d)
            else -> drawRain(t, cw, th, paint, d)
        }
    }
}

private fun DrawScope.cardRect(cx: Float, cy: Float, cw: Float): Rect {
    val ch = cw * 1.42f
    return Rect(cx - cw / 2f, cy - ch / 2f, cx + cw / 2f, cy + ch / 2f)
}

// ------------------------------------------------------------------ 0: classic bouncing cascade

private class CascadeState {
    var bmp: ImageBitmap? = null
    var canvas: GfxCanvas? = null
    var size = IntSize.Zero
    val lastX = FloatArray(52) { Float.NaN }
    val lastY = FloatArray(52) { Float.NaN }
    val scope = CanvasDrawScope()
}

private fun bounceY(tau: Float, y0: Float, vy0: Float, g: Float, floor: Float, e: Float): Float {
    var t = tau
    var y = y0
    var v = vy0
    repeat(60) {
        val disc = v * v + 2f * g * (floor - y)
        val tf = (-v + sqrt(disc)) / g
        if (t <= tf) return y + v * t + 0.5f * g * t * t
        t -= tf
        v = -(v + g * tf) * e
        y = floor
        if (abs(v) < 40f) return floor
    }
    return floor
}

private fun DrawScope.drawCascade(st: CascadeState, t: Float, cw: Float, th: CardTheme, paint: Paint, d: Float) {
    val w = size.width
    val h = size.height
    val isz = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1))
    if (st.bmp == null || st.size != isz) {
        val b = ImageBitmap(isz.width, isz.height)
        st.bmp = b
        st.canvas = GfxCanvas(b)
        st.size = isz
        st.lastX.fill(Float.NaN)
    }
    val ch = cw * 1.42f
    val floor = h - ch / 2f
    val g = h * 2.4f
    val d4 = w / 4f
    val bmp = st.bmp!!
    st.scope.draw(this, layoutDirection, st.canvas!!, size) {
        for (k in 0 until 52) {
            val tau = t - k * 0.42f
            if (tau < 0f) continue
            val rnd = Random(k * 7919L + 13)
            val dir = if (rnd.nextBoolean()) 1f else -1f
            val vx = dir * (w * 0.28f + rnd.nextFloat() * w * 0.2f)
            val x0 = d4 * ((k % 4) + 0.5f)
            val x = x0 + vx * tau
            if (x < -cw || x > w + cw) continue
            val y = bounceY(tau, ch / 2f + 4f * d, -h * 0.25f * rnd.nextFloat(), g, floor, 0.8f)
            val lx = st.lastX[k]
            val ly = st.lastY[k]
            if (lx.isNaN() || abs(x - lx) + abs(y - ly) > cw * 0.14f) {
                drawFace(cardRect(x, y, cw), cardAt(k), th, paint, d)
                st.lastX[k] = x
                st.lastY[k] = y
            }
        }
    }
    drawImage(bmp)
}

// ------------------------------------------------------------------ 1: fountain

private fun DrawScope.drawFountain(t: Float, cw: Float, th: CardTheme, paint: Paint, d: Float) {
    val w = size.width
    val h = size.height
    val period = 3.6f
    val g = h * 1.25f
    for (k in 0 until 44) {
        val tau0 = t - k * 0.11f
        if (tau0 < 0f) continue
        val tau = tau0 % period
        val rnd = Random(k * 31L + 5)
        val vx = (rnd.nextFloat() - 0.5f) * w * 0.9f
        val vy = -h * (0.85f + rnd.nextFloat() * 0.45f)
        val x = w / 2f + vx * tau
        val y = h + cw + vy * tau + 0.5f * g * tau * tau
        val rot = rnd.nextFloat() * 360f + (rnd.nextFloat() - 0.5f) * 700f * tau
        rotate(rot, Offset(x, y)) { drawFace(cardRect(x, y, cw), cardAt(rnd.nextInt(52)), th, paint, d) }
    }
}

// ------------------------------------------------------------------ 2: suit fireworks

private fun DrawScope.drawFireworks(t: Float, th: CardTheme) {
    val w = size.width
    val h = size.height
    val gap = 0.75f
    val life = 2.0f
    val cur = (t / gap).toInt()
    val palette = listOf(th.red, th.accent, Color.White, th.black.copy(alpha = 1f), Color(0xFF64B5F6), Color(0xFF81C784))
    for (b in maxOf(0, cur - 3)..cur) {
        val tau = t - b * gap
        if (tau < 0f || tau > life) continue
        val rnd = Random(b * 977L + 3)
        val cx = w * (0.15f + rnd.nextFloat() * 0.7f)
        val cy = h * (0.15f + rnd.nextFloat() * 0.5f)
        val col = palette[rnd.nextInt(palette.size)]
        val col2 = palette[rnd.nextInt(palette.size)]
        val power = min(w, h) * (0.45f + rnd.nextFloat() * 0.25f)
        val n = 18
        val fade = (1f - tau / life).coerceIn(0f, 1f)
        for (i in 0 until n) {
            val a = (i.toFloat() / n) * 2f * PI.toFloat() + rnd.nextFloat() * 0.2f
            val sp = power * (0.55f + rnd.nextFloat() * 0.45f)
            val k = 2.2f
            val dist = sp * (1f - exp(-k * tau)) / k
            val x = cx + cos(a) * dist
            val y = cy + sin(a) * dist + 0.5f * h * 0.35f * tau * tau
            val s = min(w, h) * 0.075f * (0.6f + 0.4f * fade)
            val c = (if (i % 2 == 0) col else col2).copy(alpha = fade)
            drawSuit(i % 4, x - s / 2f, y - s / 2f, s, c)
        }
    }
}

// ------------------------------------------------------------------ 3: spiral

private fun DrawScope.drawSpiral(t: Float, cw: Float, th: CardTheme, paint: Paint, d: Float) {
    val w = size.width
    val h = size.height
    val c = Offset(w / 2f, h / 2f)
    val reach = sqrt(w * w + h * h) / 2f + cw
    val life = 5.2f
    for (k in 0 until 40) {
        val tau0 = t - k * 0.13f
        if (tau0 < 0f) continue
        val tau = tau0 % life
        val f = tau / life
        val r = reach * f * f
        val a = k * 2.3999f + tau * 1.1f
        val x = c.x + cos(a) * r
        val y = c.y + sin(a) * r
        val s = 0.35f + 0.9f * f
        val rot = a * 57.2958f + 90f
        val rect = cardRect(x, y, cw)
        rotate(rot, Offset(x, y)) {
            scale(s, s, Offset(x, y)) { drawFace(rect, cardAt(k), th, paint, d) }
        }
    }
}

// ------------------------------------------------------------------ 4: tumbling card rain

private fun DrawScope.drawRain(t: Float, cw: Float, th: CardTheme, paint: Paint, d: Float) {
    val w = size.width
    val h = size.height
    val ch = cw * 1.42f
    val n = 34
    for (k in 0 until n) {
        val rnd = Random(k * 53L + 11)
        val speed = h * (0.22f + rnd.nextFloat() * 0.25f)
        val phase = rnd.nextFloat() * (h + 2f * ch)
        val y = ((t * speed + phase) % (h + 2f * ch)) - ch
        val baseX = w * ((k % 9) + 0.5f) / 9f
        val x = baseX + sin(t * (0.8f + rnd.nextFloat()) + k) * cw * 0.45f
        val rot = sin(t * 0.9f + k * 1.7f) * 22f
        val flip = cos(t * (1.2f + rnd.nextFloat() * 1.5f) + k)
        val rect = cardRect(x, y, cw)
        rotate(rot, Offset(x, y)) {
            scale(scaleX = abs(flip).coerceAtLeast(0.03f), scaleY = 1f, pivot = Offset(x, y)) {
                if (flip >= 0f) drawFace(rect, cardAt(k * 5), th, paint, d) else drawBack(rect, th, d)
            }
        }
    }
}
