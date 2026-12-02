package top.lmdevs.solitaire.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.detectDragGestures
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
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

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

    /** The whole area a pile occupies (slot plus every card), used as a drop zone. */
    fun zone(pi: Int): Rect {
        var r = slots[pi]
        for (c in cards[pi]) r = Rect(min(r.left, c.left), min(r.top, c.top), max(r.right, c.right), max(r.bottom, c.bottom))
        return r
    }
}

fun computeLayout(game: Game, w: Float, h: Float, d: Float): BoardLayout {
    val margin = 6f * d
    val top = 8f * d
    val bottomPad = 8f * d

    // Fit the board to both width and height, so it also works in landscape.
    var maxY = 0f
    var hasFan = false
    for (p in game.piles) {
        maxY = max(maxY, p.slot.y)
        if (p.slot.fan == Fan.DOWN) hasFan = true
    }
    val rows = maxY + 1f + (if (hasFan) 2.4f else 0f)
    val pitchW = (w - 2f * margin) / game.cols
    val pitchH = ((h - top - bottomPad) / rows) / (0.9f * 1.42f)
    val pitch = max(1f, min(pitchW, pitchH))
    val xBase = (w - pitch * game.cols) / 2f
    val cw = pitch * 0.9f
    val ch = cw * 1.42f
    val gapX = (pitch - cw) / 2f

    val slotRects = ArrayList<Rect>()
    val cardRects = ArrayList<List<Rect>>()
    for (p in game.piles) {
        val s = p.slot
        val x0 = xBase + s.x * pitch + gapX
        val y0 = top + s.y * ch
        slotRects.add(Rect(x0, y0, x0 + cw, y0 + ch))
        val n = p.cards.size
        val list = ArrayList<Rect>(n)
        when (s.fan) {
            Fan.NONE -> {
                for (i in 0 until n) list.add(Rect(x0, y0, x0 + cw, y0 + ch))
            }
            Fan.RIGHT -> {
                val step = cw * 0.30f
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
                    steps[i] = if (p.cards[i].faceUp) ch * 0.32f else ch * 0.12f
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

// ------------------------------------------------------------------ animation

private const val MOVE_MS = 240f
private const val STAGGER_MS = 55f

private class Snap(val left: Float, val top: Float, val faceUp: Boolean, val pile: Int)

private class Anim(
    val fromX: Float, val fromY: Float,
    val toX: Float, val toY: Float,
    val start: Long, val delayMs: Float,
    val flips: Boolean, val oldFace: Boolean
)

/** What to draw for one card at one moment. */
private class Frame(val rect: Rect, val faceUp: Boolean, val scaleX: Float, val flying: Boolean, val start: Long)

/**
 * Tracks where every card (by uid) was drawn last and slides / flips it to its new place
 * whenever the game state changes.
 */
private class CardAnimator {
    private val last = HashMap<Int, Snap>()
    private val anims = HashMap<Int, Anim>()
    private var gameRef: Game? = null
    private var sizeKey = IntSize.Zero

    private fun ease(t: Float): Float {
        val u = 1f - t
        return 1f - u * u * u
    }

    private fun progress(a: Anim, now: Long): Float =
        (((now - a.start) / 1_000_000f - a.delayMs) / MOVE_MS).coerceIn(0f, 1f)

    private fun currentPos(uid: Int, now: Long): Pair<Float, Float>? {
        val a = anims[uid]
        if (a != null) {
            val e = ease(progress(a, now))
            return Pair(a.fromX + (a.toX - a.fromX) * e, a.fromY + (a.toY - a.fromY) * e)
        }
        val s = last[uid] ?: return null
        return Pair(s.left, s.top)
    }

    fun sync(game: Game, layout: BoardLayout, size: IntSize, now: Long) {
        val reset = game !== gameRef || size != sizeKey
        gameRef = game
        sizeKey = size
        if (reset) {
            anims.clear()
            last.clear()
        }
        var order = 0
        val next = HashMap<Int, Snap>()
        for (p in game.piles) {
            val rects = layout.cards[p.id]
            for (i in p.cards.indices) {
                val c = p.cards[i]
                val r = rects[i]
                val prev = last[c.uid]
                if (prev != null) {
                    val moved = abs(prev.left - r.left) > 0.5f || abs(prev.top - r.top) > 0.5f
                    val flipped = prev.faceUp != c.faceUp
                    if (moved || flipped) {
                        val from = currentPos(c.uid, now) ?: Pair(prev.left, prev.top)
                        val fromStock = game.piles[prev.pile].kind == PileKind.STOCK && game.type == GameType.SPIDER
                        val delay = if (fromStock && moved) (order++) * STAGGER_MS else 0f
                        anims[c.uid] = Anim(from.first, from.second, r.left, r.top, now, delay, flipped, prev.faceUp)
                    }
                }
                next[c.uid] = Snap(r.left, r.top, c.faceUp, p.id)
            }
        }
        last.clear()
        last.putAll(next)
    }

    /** Pretend the card was last seen at the given spot (used after a drag, so it glides from there). */
    fun placeAt(uid: Int, left: Float, top: Float) {
        val s = last[uid] ?: return
        anims.remove(uid)
        last[uid] = Snap(left, top, s.faceUp, s.pile)
    }

    fun hasActive(now: Long): Boolean {
        val it = anims.entries.iterator()
        var active = false
        while (it.hasNext()) {
            val a = it.next().value
            if ((now - a.start) / 1_000_000f < a.delayMs + MOVE_MS) active = true else it.remove()
        }
        return active
    }

    fun frame(uid: Int, target: Rect, faceUp: Boolean, now: Long): Frame {
        val a = anims[uid] ?: return Frame(target, faceUp, 1f, false, 0L)
        val t = progress(a, now)
        if (t >= 1f) return Frame(target, faceUp, 1f, false, 0L)
        val e = ease(t)
        val x = a.fromX + (a.toX - a.fromX) * e
        val y = a.fromY + (a.toY - a.fromY) * e
        var face = faceUp
        var sx = 1f
        if (a.flips) {
            sx = abs(1f - 2f * t).coerceAtLeast(0.02f)
            face = if (t < 0.5f) a.oldFace else faceUp
        }
        return Frame(Rect(x, y, x + target.width, y + target.height), face, sx, true, a.start)
    }
}

private class DragState(val pile: Int, val index: Int, val grab: Offset, val pos: Offset)

// ------------------------------------------------------------------ composable

@Composable
fun BoardView(
    game: Game,
    version: Int,
    theme: CardTheme,
    onTap: (Int, Int) -> Unit,
    onMove: (Int, Int, Int) -> Boolean,
    onBackgroundTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val d = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    val animator = remember { CardAnimator() }
    var tick by remember { mutableLongStateOf(0L) }
    var kick by remember { mutableIntStateOf(0) }
    var drag by remember { mutableStateOf<DragState?>(null) }

    val layout = remember(game, version, size) {
        val l = computeLayout(game, size.width.toFloat(), size.height.toFloat(), d)
        animator.sync(game, l, size, System.nanoTime())
        l
    }
    LaunchedEffect(layout, kick) {
        while (true) {
            withFrameNanos { tick = it }
            if (!animator.hasActive(System.nanoTime())) break
        }
    }
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD }
    }

    fun finishDrag() {
        val dg = drag ?: return
        drag = null
        val src = layout.cards[dg.pile]
        if (dg.index >= src.size) return
        val base = src[dg.index]
        val dx = dg.pos.x - dg.grab.x - base.left
        val dy = dg.pos.y - dg.grab.y - base.top
        for (i in dg.index until src.size) {
            animator.placeAt(game.piles[dg.pile].cards[i].uid, src[i].left + dx, src[i].top + dy)
        }
        val moving = Rect(base.left + dx, base.top + dy, base.right + dx, base.bottom + dy)
        val cands = ArrayList<Pair<Int, Float>>()
        for (q in game.piles.indices) {
            if (q == dg.pile || game.piles[q].kind == PileKind.PEAK && game.type != GameType.TRIPEAKS) continue
            val z = layout.zone(q)
            val w = min(moving.right, z.right) - max(moving.left, z.left)
            val h = min(moving.bottom, z.bottom) - max(moving.top, z.top)
            if (w > 0f && h > 0f && w * h > 0.08f * layout.cardW * layout.cardH) cands.add(Pair(q, w * h))
        }
        cands.sortByDescending { it.second }
        for (c in cands) if (onMove(dg.pile, dg.index, c.first)) return
        // nothing accepted the card: glide it back
        animator.sync(game, layout, size, System.nanoTime())
        kick++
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
            .pointerInput(layout) {
                detectDragGestures(
                    onDragStart = { off ->
                        val hit = layout.hit(game, off)
                        if (hit != null && hit.second >= 0 && game.canDrag(hit.first, hit.second)) {
                            val r = layout.cards[hit.first][hit.second]
                            drag = DragState(hit.first, hit.second, off - r.topLeft, off)
                        }
                    },
                    onDrag = { change, amount ->
                        val dg = drag
                        if (dg != null) {
                            change.consume()
                            drag = DragState(dg.pile, dg.index, dg.grab, dg.pos + amount)
                        }
                    },
                    onDragEnd = { finishDrag() },
                    onDragCancel = { drag = null }
                )
            }
    ) {
        tick.let { }
        drawBoard(game, layout, theme, paint, d, animator, System.nanoTime(), drag)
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

private fun DrawScope.drawBoard(
    game: Game, lay: BoardLayout, th: CardTheme, paint: Paint, d: Float,
    anim: CardAnimator, now: Long, drag: DragState?
) {
    val sel = game.selection

    for (p in game.piles) {
        if (p.kind == PileKind.PEAK) continue
        drawSlot(lay.slots[p.id], p, game, th, paint, d)
    }

    class Fly(val card: Card, val f: Frame, val selected: Boolean)
    val flying = ArrayList<Fly>()

    for (p in game.piles) {
        val rects = lay.cards[p.id]
        val n = p.cards.size
        if (n == 0) continue
        val from = when (p.slot.fan) {
            Fan.NONE -> max(0, n - 2)
            Fan.RIGHT -> max(0, n - p.slot.window - 1)
            Fan.DOWN -> 0
        }
        for (i in from until n) {
            if (drag != null && drag.pile == p.id && i >= drag.index) continue
            val c = p.cards[i]
            val selected = sel != null && sel.pileId == p.id && i >= sel.index
            val f = anim.frame(c.uid, rects[i], c.faceUp, now)
            if (f.flying) flying.add(Fly(c, f, selected)) else drawCardFrame(f, c, th, paint, d, selected)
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
    flying.sortBy { it.f.start }
    for (fl in flying) drawCardFrame(fl.f, fl.card, th, paint, d, fl.selected)

    if (drag != null) {
        val p = game.piles[drag.pile]
        val rects = lay.cards[drag.pile]
        if (drag.index < rects.size) {
            val base = rects[drag.index]
            val dx = drag.pos.x - drag.grab.x - base.left
            val dy = drag.pos.y - drag.grab.y - base.top
            for (i in drag.index until p.cards.size) {
                val r = rects[i].translate(dx, dy)
                // lifted shadow
                drawRoundRect(
                    Color(0x44000000), Offset(r.left + 3f * d, r.top + 6f * d), r.size,
                    CornerRadius(r.width * 0.12f)
                )
                drawCard(r, p.cards[i], th, paint, d, false)
            }
        }
    }
}

private fun DrawScope.drawCardFrame(f: Frame, c: Card, th: CardTheme, paint: Paint, d: Float, selected: Boolean) {
    val shown = c.copy(faceUp = f.faceUp)
    if (f.scaleX < 0.999f) {
        scale(scaleX = f.scaleX, scaleY = 1f, pivot = f.rect.center) {
            drawCard(f.rect, shown, th, paint, d, selected)
        }
    } else {
        drawCard(f.rect, shown, th, paint, d, selected)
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

internal fun DrawScope.drawCard(r: Rect, c: Card, th: CardTheme, paint: Paint, d: Float, selected: Boolean) {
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
    // large corner index: rank and suit side by side so it stays readable on fanned cards
    val ts = w * (if (c.rank == 10) 0.38f else 0.44f)
    paint.color = col.toArgb()
    paint.textSize = ts
    paint.textAlign = Paint.Align.LEFT
    val tx = r.left + w * 0.07f
    val base = r.top + w * 0.05f + ts * 0.74f
    nc.drawText(label, tx, base, paint)
    val tw = paint.measureText(label)
    val ss = w * 0.34f
    drawSuit(c.suit, tx + tw + w * 0.03f, base - ss * 0.88f, ss, col)

    val cx = r.center.x
    if (c.rank >= 11) {
        val ix = r.left + w * 0.14f
        val iy = r.top + r.height * 0.40f
        val iw = w * 0.72f
        val ih = r.height * 0.50f
        val ir = CornerRadius(w * 0.06f)
        drawRoundRect(col.copy(alpha = 0.08f), Offset(ix, iy), Size(iw, ih), ir)
        drawRoundRect(col.copy(alpha = 0.55f), Offset(ix, iy), Size(iw, ih), ir, style = Stroke(1f * d))
        val s2 = w * 0.34f
        drawSuit(c.suit, cx - s2 / 2f, iy + w * 0.05f, s2, col)
        paint.color = col.toArgb()
        paint.textSize = w * 0.42f
        paint.textAlign = Paint.Align.CENTER
        nc.drawText(label, cx, iy + ih - w * 0.07f, paint)
    } else {
        val s = if (c.rank == 1) w * 0.72f else w * 0.58f
        drawSuit(c.suit, cx - s / 2f, r.top + r.height * 0.68f - s / 2f, s, col)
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
