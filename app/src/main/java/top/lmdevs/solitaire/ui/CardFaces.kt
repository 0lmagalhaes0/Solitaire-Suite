package top.lmdevs.solitaire.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import top.lmdevs.solitaire.engine.Card

private fun rankLabel(r: Int): String = when (r) {
    1 -> "A"
    11 -> "J"
    12 -> "Q"
    13 -> "K"
    else -> r.toString()
}

private fun typefaceFor(s: FaceStyle): Typeface = when (s) {
    FaceStyle.CLASSIC, FaceStyle.ELEGANT -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
    FaceStyle.VINTAGE -> Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
    FaceStyle.NEON -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    else -> Typeface.DEFAULT_BOLD
}

/** Pip positions (x, y in 0..1 of the pip area) for ranks 2..10, as on a traditional card. */
private val pipLayouts: Array<FloatArray> = arrayOf(
    floatArrayOf(), floatArrayOf(),
    floatArrayOf(.5f, 0f, .5f, 1f),
    floatArrayOf(.5f, 0f, .5f, .5f, .5f, 1f),
    floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f),
    floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f, .5f, .5f),
    floatArrayOf(0f, 0f, 1f, 0f, 0f, .5f, 1f, .5f, 0f, 1f, 1f, 1f),
    floatArrayOf(0f, 0f, 1f, 0f, 0f, .5f, 1f, .5f, 0f, 1f, 1f, 1f, .5f, .25f),
    floatArrayOf(0f, 0f, 1f, 0f, 0f, .5f, 1f, .5f, 0f, 1f, 1f, 1f, .5f, .25f, .5f, .75f),
    floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f / 3f, 1f, 1f / 3f, 0f, 2f / 3f, 1f, 2f / 3f, 0f, 1f, 1f, 1f, .5f, .5f),
    floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f / 3f, 1f, 1f / 3f, 0f, 2f / 3f, 1f, 2f / 3f, 0f, 1f, 1f, 1f, .5f, 1f / 6f, .5f, 5f / 6f)
)

internal fun DrawScope.drawFace(r: Rect, c: Card, th: CardTheme, paint: Paint, d: Float) {
    val w = r.width
    val style = th.faceStyle
    val cr = CornerRadius(w * 0.12f)
    val col = if (c.isRed) th.red else th.black
    val label = rankLabel(c.rank)
    val nc = drawContext.canvas.nativeCanvas

    // ---- card body, different for every style
    drawRoundRect(Color(0x55000000), Offset(r.left, r.top + 1.5f * d), r.size, cr)
    drawRoundRect(th.face, r.topLeft, r.size, cr)
    when (style) {
        FaceStyle.CLASSIC -> drawRoundRect(th.faceBorder, r.topLeft, r.size, cr, style = Stroke(1f * d))
        FaceStyle.MODERN -> {
            drawRoundRect(col.copy(alpha = 0.06f), Offset(r.left, r.top + r.height * 0.55f), Size(w, r.height * 0.45f), cr)
            drawRoundRect(th.faceBorder.copy(alpha = 0.5f), r.topLeft, r.size, cr, style = Stroke(0.7f * d))
        }
        FaceStyle.ELEGANT -> {
            drawRoundRect(th.faceBorder, r.topLeft, r.size, cr, style = Stroke(1f * d))
            val ins = w * 0.045f
            drawRoundRect(
                col.copy(alpha = 0.35f), Offset(r.left + ins, r.top + ins),
                Size(w - 2 * ins, r.height - 2 * ins), CornerRadius(w * 0.08f), style = Stroke(0.8f * d)
            )
        }
        FaceStyle.ROUNDED -> drawRoundRect(th.faceBorder, r.topLeft, r.size, cr, style = Stroke(1.2f * d))
        FaceStyle.VINTAGE -> {
            drawRoundRect(th.faceBorder, r.topLeft, r.size, cr, style = Stroke(2f * d))
            val ins = w * 0.055f
            drawRoundRect(
                th.faceBorder, Offset(r.left + ins, r.top + ins),
                Size(w - 2 * ins, r.height - 2 * ins), CornerRadius(w * 0.06f), style = Stroke(0.8f * d)
            )
        }
        FaceStyle.NEON -> {
            drawRoundRect(th.faceBorder.copy(alpha = 0.22f), r.topLeft, r.size, cr, style = Stroke(5f * d))
            drawRoundRect(th.faceBorder, r.topLeft, r.size, cr, style = Stroke(1.6f * d))
        }
    }

    paint.typeface = typefaceFor(style)

    // ---- corner index: rank and suit side by side so it stays readable on fanned cards
    fun index() {
        val ts = w * (if (c.rank == 10) 0.38f else 0.44f)
        paint.textSize = ts
        paint.textAlign = Paint.Align.LEFT
        val tx = r.left + w * 0.07f
        val base = r.top + w * 0.05f + ts * 0.74f
        val tw = paint.measureText(label)
        val ss = w * 0.34f
        if (style == FaceStyle.ROUNDED) {
            val rad = ts * 0.62f
            drawCircle(col.copy(alpha = 0.13f), rad * 1.45f, Offset(tx + (tw + ss) / 2f + w * 0.02f, base - ts * 0.3f))
        }
        paint.color = col.toArgb()
        nc.drawText(label, tx, base, paint)
        drawSuit(c.suit, tx + tw + w * 0.03f, base - ss * 0.88f, ss, col)
    }
    index()

    val area = Rect(r.left + w * 0.14f, r.top + r.height * 0.33f, r.right - w * 0.14f, r.bottom - r.height * 0.33f)
    val traditional = style == FaceStyle.CLASSIC || style == FaceStyle.ELEGANT || style == FaceStyle.VINTAGE
    when {
        c.rank >= 11 -> {
            drawCourt(Rect(r.left + w * 0.13f, r.top + r.height * 0.34f, r.right - w * 0.13f, r.bottom - r.height * 0.05f), c, th, col, d)
        }
        traditional && c.rank == 1 -> {
            val s = w * 0.62f
            drawSuit(c.suit, r.center.x - s / 2f, r.center.y - s / 2f + r.height * 0.08f, s, col)
        }
        traditional -> {
            rotate(180f, r.center) { index() }
            val pips = pipLayouts[c.rank]
            val cols = (area.width - w * 0.2f)
            val ps = when {
                c.rank >= 9 -> w * 0.19f
                c.rank >= 6 -> w * 0.22f
                else -> w * 0.27f
            }
            val x0 = area.left + w * 0.10f
            val aw = cols
            val h0 = area.top + ps / 2f
            val ah = area.height - ps
            var i = 0
            while (i < pips.size) {
                val px = x0 + pips[i] * aw
                val py = h0 + pips[i + 1] * ah
                if (pips[i + 1] > 0.5f) {
                    rotate(180f, Offset(px, py)) { drawSuit(c.suit, px - ps / 2f, py - ps / 2f, ps, col) }
                } else {
                    drawSuit(c.suit, px - ps / 2f, py - ps / 2f, ps, col)
                }
                i += 2
            }
        }
        else -> {
            // modern styles: one big, easy to read suit symbol
            val s = if (c.rank == 1) w * 0.78f else w * 0.6f
            drawSuit(c.suit, r.center.x - s / 2f, r.top + r.height * 0.68f - s / 2f, s, col)
        }
    }
}

// ------------------------------------------------------------------ court cards

private val skin = Color(0xFFF3CFA6)
private val gold = Color(0xFFE3B341)
private val goldDark = Color(0xFFB98A1E)
private val ink = Color(0xFF2A2A2A)

/** Draws a stylised King, Queen or Jack bust inside [box]. */
private fun DrawScope.drawCourt(box: Rect, c: Card, th: CardTheme, col: Color, d: Float) {
    val frameR = CornerRadius(box.width * 0.07f)
    drawRoundRect(col.copy(alpha = 0.09f), box.topLeft, box.size, frameR)
    drawRoundRect(col.copy(alpha = 0.6f), box.topLeft, box.size, frameR, style = Stroke(1f * d))

    val side = minOf(box.width, box.height) * 0.98f
    val ox = box.left + (box.width - side) / 2f
    val oy = box.top + (box.height - side) / 2f
    val sw = (1.1f * d) / side // one-ish pixel stroke in unit space
    val hairKing = Color(0xFFC9C9C9)
    val hairQueen = Color(0xFFD9A233)
    val hairJack = Color(0xFF7A4A24)
    val robe2 = if (c.isRed) Color(0xFFFFFFFF) else gold

    fun p(build: Path.() -> Unit) = Path().apply(build)

    translate(ox, oy) {
        scale(side, side, Offset.Zero) {
            // held item first, so the robe overlaps its lower end
            when (c.rank) {
                13 -> { // sword
                    drawRect(Color(0xFFD9DEE3), Offset(0.175f, 0.20f), Size(0.04f, 0.62f))
                    drawRect(ink.copy(alpha = 0.7f), Offset(0.175f, 0.20f), Size(0.04f, 0.62f), style = Stroke(sw))
                    drawRect(gold, Offset(0.12f, 0.80f), Size(0.15f, 0.03f))
                    drawRect(Color(0xFF6B4423), Offset(0.185f, 0.83f), Size(0.02f, 0.12f))
                    drawCircle(gold, 0.022f, Offset(0.195f, 0.20f))
                }
                12 -> { // flower
                    drawLine(Color(0xFF3E8E41), Offset(0.82f, 0.50f), Offset(0.82f, 0.95f), 0.02f)
                    for (k in 0 until 5) {
                        val a = k * 1.2566f
                        drawCircle(
                            col, 0.042f,
                            Offset(0.82f + kotlin.math.cos(a) * 0.045f, 0.46f + kotlin.math.sin(a) * 0.045f)
                        )
                    }
                    drawCircle(gold, 0.03f, Offset(0.82f, 0.46f))
                }
                else -> { // halberd
                    drawLine(Color(0xFF6B4423), Offset(0.83f, 0.18f), Offset(0.83f, 0.98f), 0.022f)
                    drawPath(p {
                        moveTo(0.83f, 0.18f); lineTo(0.95f, 0.26f); lineTo(0.83f, 0.40f); close()
                    }, Color(0xFFD9DEE3))
                    drawPath(p {
                        moveTo(0.83f, 0.18f); lineTo(0.95f, 0.26f); lineTo(0.83f, 0.40f); close()
                    }, ink.copy(alpha = 0.7f), style = Stroke(sw))
                }
            }

            // queen's long hair sits behind the shoulders
            if (c.rank == 12) {
                drawPath(p {
                    moveTo(0.50f, 0.20f)
                    cubicTo(0.18f, 0.22f, 0.22f, 0.70f, 0.20f, 0.80f)
                    lineTo(0.80f, 0.80f)
                    cubicTo(0.78f, 0.70f, 0.82f, 0.22f, 0.50f, 0.20f)
                    close()
                }, hairQueen)
            }

            // robe
            val robe = p {
                moveTo(0.10f, 1.0f)
                cubicTo(0.12f, 0.80f, 0.26f, 0.69f, 0.38f, 0.66f)
                lineTo(0.62f, 0.66f)
                cubicTo(0.74f, 0.69f, 0.88f, 0.80f, 0.90f, 1.0f)
                close()
            }
            drawPath(robe, col)
            drawPath(robe, ink.copy(alpha = 0.7f), style = Stroke(sw))
            // collar and trim
            drawPath(p { moveTo(0.38f, 0.66f); lineTo(0.50f, 0.84f); lineTo(0.62f, 0.66f); close() }, robe2)
            drawLine(gold, Offset(0.50f, 0.84f), Offset(0.50f, 1.0f), 0.025f)
            drawRect(gold, Offset(0.105f, 0.935f), Size(0.79f, 0.045f))
            for (k in 0 until 3) drawCircle(gold, 0.018f, Offset(0.5f, 0.88f + k * 0.04f))
            drawCircle(gold, 0.03f, Offset(0.26f, 0.84f))
            drawCircle(gold, 0.03f, Offset(0.74f, 0.84f))

            // neck, face
            drawRect(skin, Offset(0.45f, 0.56f), Size(0.10f, 0.12f))
            val face = Rect(0.36f, 0.34f, 0.64f, 0.66f)
            if (c.rank == 13) { // beard behind the chin
                drawPath(p {
                    moveTo(0.36f, 0.52f)
                    cubicTo(0.34f, 0.80f, 0.66f, 0.80f, 0.64f, 0.52f)
                    close()
                }, hairKing)
            }
            drawOval(skin, face.topLeft, face.size)
            drawOval(ink.copy(alpha = 0.7f), face.topLeft, face.size, style = Stroke(sw))
            // eyes, brows, nose, mouth
            drawCircle(ink, 0.013f, Offset(0.45f, 0.49f))
            drawCircle(ink, 0.013f, Offset(0.55f, 0.49f))
            drawLine(ink.copy(alpha = 0.7f), Offset(0.42f, 0.45f), Offset(0.48f, 0.445f), sw * 1.4f)
            drawLine(ink.copy(alpha = 0.7f), Offset(0.52f, 0.445f), Offset(0.58f, 0.45f), sw * 1.4f)
            drawLine(ink.copy(alpha = 0.45f), Offset(0.50f, 0.50f), Offset(0.49f, 0.54f), sw)
            drawLine(Color(0xFFB5453A), Offset(0.465f, 0.585f), Offset(0.535f, 0.585f), sw * 1.8f)
            if (c.rank == 13) { // moustache
                drawPath(p {
                    moveTo(0.50f, 0.555f)
                    cubicTo(0.46f, 0.52f, 0.41f, 0.55f, 0.40f, 0.58f)
                    cubicTo(0.44f, 0.56f, 0.47f, 0.57f, 0.50f, 0.565f)
                    cubicTo(0.53f, 0.57f, 0.56f, 0.56f, 0.60f, 0.58f)
                    cubicTo(0.59f, 0.55f, 0.54f, 0.52f, 0.50f, 0.555f)
                    close()
                }, hairKing)
            }

            // headwear
            when (c.rank) {
                13 -> {
                    val crown = p {
                        moveTo(0.34f, 0.40f); lineTo(0.31f, 0.16f); lineTo(0.43f, 0.27f)
                        lineTo(0.50f, 0.10f); lineTo(0.57f, 0.27f); lineTo(0.69f, 0.16f)
                        lineTo(0.66f, 0.40f); close()
                    }
                    drawPath(crown, gold)
                    drawPath(crown, goldDark, style = Stroke(sw * 1.3f))
                    drawRect(goldDark, Offset(0.34f, 0.36f), Size(0.32f, 0.045f))
                    drawCircle(col, 0.02f, Offset(0.50f, 0.20f))
                    drawCircle(Color.White, 0.013f, Offset(0.31f, 0.16f))
                    drawCircle(Color.White, 0.013f, Offset(0.69f, 0.16f))
                }
                12 -> {
                    val crown = p {
                        moveTo(0.36f, 0.39f); lineTo(0.34f, 0.24f); lineTo(0.42f, 0.31f)
                        lineTo(0.50f, 0.19f); lineTo(0.58f, 0.31f); lineTo(0.66f, 0.24f)
                        lineTo(0.64f, 0.39f); close()
                    }
                    drawPath(crown, gold)
                    drawPath(crown, goldDark, style = Stroke(sw * 1.3f))
                    drawCircle(Color.White, 0.016f, Offset(0.34f, 0.235f))
                    drawCircle(Color.White, 0.016f, Offset(0.50f, 0.185f))
                    drawCircle(Color.White, 0.016f, Offset(0.66f, 0.235f))
                    drawCircle(col, 0.014f, Offset(0.50f, 0.34f))
                    // hair framing the face
                    drawPath(p {
                        moveTo(0.36f, 0.40f); cubicTo(0.34f, 0.55f, 0.36f, 0.62f, 0.34f, 0.68f)
                        lineTo(0.38f, 0.60f); cubicTo(0.37f, 0.52f, 0.39f, 0.46f, 0.36f, 0.40f); close()
                    }, hairQueen)
                    drawPath(p {
                        moveTo(0.64f, 0.40f); cubicTo(0.66f, 0.55f, 0.64f, 0.62f, 0.66f, 0.68f)
                        lineTo(0.62f, 0.60f); cubicTo(0.63f, 0.52f, 0.61f, 0.46f, 0.64f, 0.40f); close()
                    }, hairQueen)
                }
                else -> {
                    // hair under a feathered cap
                    drawPath(p {
                        moveTo(0.34f, 0.46f); cubicTo(0.33f, 0.60f, 0.35f, 0.62f, 0.36f, 0.64f)
                        lineTo(0.38f, 0.48f); close()
                    }, hairJack)
                    drawPath(p {
                        moveTo(0.66f, 0.46f); cubicTo(0.67f, 0.60f, 0.65f, 0.62f, 0.64f, 0.64f)
                        lineTo(0.62f, 0.48f); close()
                    }, hairJack)
                    val cap = p {
                        moveTo(0.32f, 0.43f)
                        cubicTo(0.30f, 0.20f, 0.70f, 0.18f, 0.68f, 0.43f)
                        cubicTo(0.60f, 0.38f, 0.40f, 0.38f, 0.32f, 0.43f)
                        close()
                    }
                    drawPath(cap, col)
                    drawPath(cap, ink.copy(alpha = 0.7f), style = Stroke(sw))
                    drawRect(gold, Offset(0.325f, 0.395f), Size(0.35f, 0.025f))
                    val feather = p {
                        moveTo(0.62f, 0.27f); quadraticBezierTo(0.80f, 0.05f, 0.92f, 0.30f)
                        quadraticBezierTo(0.80f, 0.18f, 0.64f, 0.32f); close()
                    }
                    drawPath(feather, Color(0xFFF4F4F4))
                    drawPath(feather, ink.copy(alpha = 0.6f), style = Stroke(sw))
                }
            }
        }
    }
}
