package top.lmdevs.solitaire.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import top.lmdevs.solitaire.engine.Card
import top.lmdevs.solitaire.engine.Fan
import top.lmdevs.solitaire.engine.Game
import top.lmdevs.solitaire.engine.GameType
import top.lmdevs.solitaire.engine.Pile
import top.lmdevs.solitaire.engine.PileKind
import kotlin.math.max

// ------------------------------------------------------------------ suit shapes

/** Suit symbols as vector paths in a unit square, so they look identical on every device. */
object Suits {
    val shapes: List<List<Path>> by lazy { listOf(spade(), heart(), diamond(), club()) }

    private fun spade(): List<Path> = listOf(Path().apply {
        moveTo(0.5f, 0.03f)
        cubicTo(0.5f, 0.03f, 0.05f, 0.45f, 0.05f, 0.62f)
        cubicTo(0.05f, 0.78f, 0.30f, 0.84f, 0.45f, 0.70f)
        cubicTo(0.45f, 0.85f, 0.40f, 0.92f, 0.30f, 0.97f)
        lineTo(0.70f, 0.97f)
        cubicTo(0.60f, 0.92f, 0.55f, 0.85f, 0.55f, 0.70f)
        cubicTo(0.70f, 0.84f, 0.95f, 0.78f, 0.95f, 0.62f)
        cubicTo(0.95f, 0.45f, 0.5f, 0.03f, 0.5f, 0.03f)
        close()
    })

    private fun heart(): List<Path> = listOf(Path().apply {
        moveTo(0.5f, 0.92f)
        cubicTo(0.5f, 0.92f, 0.05f, 0.62f, 0.05f, 0.32f)
        cubicTo(0.05f, 0.14f, 0.20f, 0.06f, 0.30f, 0.06f)
        cubicTo(0.40f, 0.06f, 0.47f, 0.12f, 0.5f, 0.22f)
        cubicTo(0.53f, 0.12f, 0.60f, 0.06f, 0.70f, 0.06f)
        cubicTo(0.80f, 0.06f, 0.95f, 0.14f, 0.95f, 0.32f)
        cubicTo(0.95f, 0.62f, 0.5f, 0.92f, 0.5f, 0.92f)
        close()
    })

    private fun diamond(): List<Path> = listOf(Path().apply {
        moveTo(0.5f, 0.02f)
        lineTo(0.88f, 0.5f)
        lineTo(0.5f, 0.98f)
        lineTo(0.12f, 0.5f)
        close()
    })

    // Separate paths (drawn in the same colour) so path winding can never punch holes.
    private fun club(): List<Path> = listOf(
        Path().apply { addOval(Rect(0.28f, 0.04f, 0.72f, 0.48f)) },
        Path().apply { addOval(Rect(0.05f, 0.38f, 0.49f, 0.82f)) },
        Path().apply { addOval(Rect(0.51f, 0.38f, 0.95f, 0.82f)) },
        Path().apply {
            moveTo(0.5f, 0.45f)
            lineTo(0.64f, 0.97f)
            lineTo(0.36f, 0.97f)
            close()
        }
    )
}

fun DrawScope.drawSuit(suit: Int, left: Float, top: Float, size: Float, color: Color) {
    translate(left, top) {
        scale(scaleX = size, scaleY = size, pivot = Offset.Zero) {
            for (p in Suits.shapes[suit]) drawPath(p, color)
        }
    }
}

// ------------------------------------------------------------------ layout

class BoardLayout(
    val cardW: Float,
    val cardH: Float,
    val cards: List<List<Rect>>,
    val slots: List<Rect>
) {
    /** Returns (pileId, cardIndex) of the topmost thing under [pt]; index -1 means an empty pile. */
    fun hit(game: Game, pt: Offset): Pair<Int, Int>? {
        for (pi in game.piles.indices.reversed()) {
            val rs = cards[pi]
            for (i in rs.indices.reversed()) {
                if (rs[i].contains(pt)) return Pair(pi, i)
            }
            val p = game.piles[pi]
            if (rs.isEmpty() && p.kind != PileKind.PEAK && slots[pi].contains(pt)) return Pair(pi, -1)
        }
        return null
    }
}

fun computeLayout(game: Game, w: Float, h: Float, d: Float): BoardLayout {
    val margin = 6f * d
    val pitch = (w - 2f * margin) / game.cols
    val cw = pitch * 0.9f
    val ch = cw * 1.42f
    val top = 8f * d
    val bottomPad = 8f * d
    val gapX = (pitch - cw) / 2f

    val slotRects = ArrayList<Rect>()
    val cardRects = ArrayList<List<Rect>>()
    for (p in game.piles) {
        val s = p.slot
        val x0 = margin + s.x * pitch + gapX
        val y0 = top + s.y * ch
        slotRects.add(Rect(x0, y0, x0 + cw, y0 + ch))
        val n = p.cards.size
        val list = ArrayList<Rect>(n)
        when (s.fan) {
            Fan.NONE -> {
                for (i in 0 until n) list.add(Rect(x0, y0, x0 + cw, y0 + ch))
            }
            Fan.RIGHT -> {
                val step = cw * 0.24f
                val firstShown = max(0, n - s.window)
                for (i in 0 until n) {
                    val k = max(0, i - firstShown)
                    val x = x0 + k * step
                    list.add(Rect(x, y0, x + cw, y0 + ch))
                }
            }
            Fan.DOWN -> {
                val avail = h - y0 - ch - bottomPad
                val steps = FloatArray(n)
                var total = 0f
                for (i in 0 until n - 1) {
                    steps[i] = if (p.cards[i].faceUp) ch * 0.26f else ch * 0.11f
                    total += steps[i]
                }
                var scale = 1f
                if (total > avail && total > 0f) scale = (max(avail, 0f) / total).coerceAtLeast(0.4f)
                var y = y0
                for (i in 0 until n) {
                    list.add(Rect(x0, y, x0 + cw, y + ch))
                    y += steps[i] * scale
                }
            }
        }
        cardRects.add(list)
    }

    if (game.centerVertically) {
        var maxBottom = 0f
        for (r in slotRects) maxBottom = max(maxBottom, r.bottom)
        val dy = max(0f, (h - maxBottom - bottomPad) / 2f)
        if (dy > 0f) {
            for (i in slotRects.indices) slotRects[i] = slotRects[i].translate(0f, dy)
            for (i in cardRects.indices) cardRects[i] = cardRects[i].map { it.translate(0f, dy) }
        }
    }
    return BoardLayout(cw, ch, cardRects, slotRects)
}

// ------------------------------------------------------------------ composable

@Composable
fun BoardView(
    game: Game,
    version: Int,
    theme: CardTheme,
    onTap: (Int, Int) -> Unit,
    onBackgroundTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val d = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    val layout = remember(game, version, size) {
        computeLayout(game, size.width.toFloat(), size.height.toFloat(), d)
    }
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    }
    Canvas(
        modifier
            .onSizeChanged { size = it }
            .pointerInput(layout) {
                detectTapGestures { off ->
                    val hit = layout.hit(game, off)
                    if (hit != null) onTap(hit.first, hit.second) else onBackgroundTap()
                }
            }
    ) {
        drawBoard(game, layout, theme, paint, d)
    }
}

// ------------------------------------------------------------------ drawing

private fun rankLabel(r: Int): String = when (r) {
    1 -> "A"
    11 -> "J"
    12 -> "Q"
    13 -> "K"
    else -> r.toString()
}

private fun DrawScope.drawBoard(game: Game, lay: BoardLayout, th: CardTheme, paint: Paint, d: Float) {
    val sel = game.selection

    for (p in game.piles) {
        if (p.kind == PileKind.PEAK) continue
        drawSlot(lay.slots[p.id], p, game, th, paint, d)
    }

    for (p in game.piles) {
        val rects = lay.cards[p.id]
        val n = p.cards.size
        if (n == 0) continue
        val from = when (p.slot.fan) {
            Fan.NONE -> n - 1
            Fan.RIGHT -> max(0, n - p.slot.window)
            Fan.DOWN -> 0
        }
        for (i in from until n) {
            val selected = sel != null && sel.pileId == p.id && i >= sel.index
            drawCard(rects[i], p.cards[i], th, paint, d, selected)
        }
        if (p.kind == PileKind.STOCK) {
            val count = when (game.type) {
                GameType.SPIDER -> n / 10
                GameType.TRIPEAKS -> n
                else -> 0
            }
            if (count > 0) drawBadge(rects[n - 1], count.toString(), paint)
        }
    }
}

private fun DrawScope.drawBadge(r: Rect, text: String, paint: Paint) {
    val rad = r.width * 0.22f
    val c = Offset(r.right - rad * 0.9f, r.bottom - rad * 0.9f)
    drawCircle(Color(0xD9000000), rad, c)
    paint.color = android.graphics.Color.WHITE
    paint.textSize = rad * 1.1f
    paint.textAlign = Paint.Align.CENTER
    drawContext.canvas.nativeCanvas.drawText(text, c.x, c.y + rad * 0.38f, paint)
}

private fun DrawScope.drawSlot(r: Rect, p: Pile, game: Game, th: CardTheme, paint: Paint, d: Float) {
    val cr = CornerRadius(r.width * 0.12f)
    val col = th.slot.copy(alpha = 0.35f)
    drawRoundRect(
        col, r.topLeft, r.size, cr,
        style = Stroke(width = 1.5f * d, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f * d, 6f * d), 0f))
    )
    val isFoundationWithAce = p.kind == PileKind.FOUNDATION &&
        (game.type == GameType.KLONDIKE || game.type == GameType.FREECELL)
    if (isFoundationWithAce) {
        paint.color = th.slot.copy(alpha = 0.4f).toArgb()
        paint.textSize = r.width * 0.5f
        paint.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText("A", r.center.x, r.center.y + r.width * 0.18f, paint)
    }
    if (p.kind == PileKind.STOCK && game.type == GameType.KLONDIKE) {
        val rad = r.width * 0.2f
        drawArc(
            color = th.slot.copy(alpha = 0.55f),
            startAngle = 40f,
            sweepAngle = 280f,
            useCenter = false,
            topLeft = Offset(r.center.x - rad, r.center.y - rad),
            size = Size(rad * 2f, rad * 2f),
            style = Stroke(width = 2.5f * d, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawCard(r: Rect, c: Card, th: CardTheme, paint: Paint, d: Float, selected: Boolean) {
    if (c.faceUp) drawFace(r, c, th, paint, d) else drawBack(r, th, d)
    if (selected) {
        val cr = CornerRadius(r.width * 0.12f)
        drawRoundRect(th.accent.copy(alpha = 0.28f), r.topLeft, r.size, cr)
        drawRoundRect(th.accent, r.topLeft, r.size, cr, style = Stroke(2.5f * d))
    }
}

internal fun DrawScope.drawFace(r: Rect, c: Card, th: CardTheme, paint: Paint, d: Float) {
    val w = r.width
    val cr = CornerRadius(w * 0.12f)
    drawRoundRect(Color(0x55000000), Offset(r.left, r.top + 1.5f * d), r.size, cr)
    drawRoundRect(th.face, r.topLeft, r.size, cr)
    drawRoundRect(th.faceBorder, r.topLeft, r.size, cr, style = Stroke(1f * d))

    val col = if (c.isRed) th.red else th.black
    val label = rankLabel(c.rank)
    val nc = drawContext.canvas.nativeCanvas
    val ts = w * (if (c.rank == 10) 0.30f else 0.34f)
    paint.color = col.toArgb()
    paint.textSize = ts
    paint.textAlign = Paint.Align.LEFT
    val tx = r.left + w * 0.09f
    val base = r.top + w * 0.07f + ts * 0.74f
    nc.drawText(label, tx, base, paint)
    val tw = paint.measureText(label)
    val ss = ts * 0.78f
    drawSuit(c.suit, tx + tw + w * 0.04f, base - ss * 0.9f, ss, col)

    val cx = r.center.x
    if (c.rank >= 11) {
        val ix = r.left + w * 0.16f
        val iy = r.top + r.height * 0.36f
        val iw = w * 0.68f
        val ih = r.height * 0.54f
        val ir = CornerRadius(w * 0.06f)
        drawRoundRect(col.copy(alpha = 0.08f), Offset(ix, iy), Size(iw, ih), ir)
        drawRoundRect(col.copy(alpha = 0.55f), Offset(ix, iy), Size(iw, ih), ir, style = Stroke(1f * d))
        val s2 = w * 0.28f
        drawSuit(c.suit, cx - s2 / 2f, iy + w * 0.06f, s2, col)
        paint.color = col.toArgb()
        paint.textSize = w * 0.36f
        paint.textAlign = Paint.Align.CENTER
        nc.drawText(label, cx, iy + ih - w * 0.07f, paint)
    } else {
        val s = if (c.rank == 1) w * 0.62f else w * 0.5f
        drawSuit(c.suit, cx - s / 2f, r.top + r.height * 0.66f - s / 2f, s, col)
    }
}

internal fun DrawScope.drawBack(r: Rect, th: CardTheme, d: Float) {
    val w = r.width
    val cr = CornerRadius(w * 0.12f)
    drawRoundRect(Color(0x55000000), Offset(r.left, r.top + 1.5f * d), r.size, cr)
    drawRoundRect(
        Brush.verticalGradient(listOf(th.back1, th.back2), startY = r.top, endY = r.bottom),
        r.topLeft, r.size, cr
    )
    drawRoundRect(Color.White.copy(alpha = 0.85f), r.topLeft, r.size, cr, style = Stroke(1.2f * d))

    val inset = w * 0.1f
    val inner = Rect(r.left + inset, r.top + inset, r.right - inset, r.bottom - inset)
    val ir = CornerRadius(w * 0.07f)
    val clip = Path().apply { addRoundRect(RoundRect(inner, ir)) }
    val lc = th.backAccent.copy(alpha = 0.32f)
    val sw = max(1f, 0.9f * d)
    val st = w * 0.2f
    val iw = inner.width
    val ih = inner.height
    clipPath(clip) {
        when (th.backStyle) {
            BackStyle.DIAMONDS, BackStyle.STRIPES -> {
                var t = 0f
                while (t < iw + ih) {
                    drawLine(lc, Offset(inner.left + t, inner.top), Offset(inner.left + t - ih, inner.bottom), sw)
                    if (th.backStyle == BackStyle.DIAMONDS) {
                        drawLine(lc, Offset(inner.left + t - ih, inner.top), Offset(inner.left + t, inner.bottom), sw)
                    }
                    t += st
                }
            }
            BackStyle.DOTS -> {
                var y = inner.top + st / 2f
                while (y < inner.bottom) {
                    var x = inner.left + st / 2f
                    while (x < inner.right) {
                        drawCircle(lc, sw * 1.3f, Offset(x, y))
                        x += st
                    }
                    y += st
                }
            }
            BackStyle.GRID -> {
                var x = inner.left
                while (x < inner.right) {
                    drawLine(lc, Offset(x, inner.top), Offset(x, inner.bottom), sw)
                    x += st
                }
                var y = inner.top
                while (y < inner.bottom) {
                    drawLine(lc, Offset(inner.left, y), Offset(inner.right, y), sw)
                    y += st
                }
            }
        }
    }
    drawRoundRect(th.backAccent.copy(alpha = 0.7f), inner.topLeft, inner.size, ir, style = Stroke(1f * d))

    val e = w * 0.17f
    val c = r.center
    val gem = Path().apply {
        moveTo(c.x, c.y - e * 1.3f)
        lineTo(c.x + e, c.y)
        lineTo(c.x, c.y + e * 1.3f)
        lineTo(c.x - e, c.y)
        close()
    }
    drawPath(gem, th.backAccent.copy(alpha = 0.9f))
    drawPath(gem, th.back2, style = Stroke(1f * d))
}
