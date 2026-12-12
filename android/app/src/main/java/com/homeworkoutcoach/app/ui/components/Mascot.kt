package com.homeworkoutcoach.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** How Wick's flame looks: awake and smiling, or asleep (on a break). */
enum class Mood { HAPPY, SLEEPY }

private val Violet = Color(0xFFA77AF0)
private val Pink = Color(0xFFEBA8DD)
private val Gold = Color(0xFFFFE09A)
private val Glow = Color(0xFFFFF4CC)
private val Ink = Color(0xFF3B2A5A)
private val Blush = Color(0xFFFF9CC2)
private val RockTop = Color(0xFF7A5CCB)
private val RockBottom = Color(0xFF4A3394)
private val Leaf = Color(0xFF9B7DE6)
private val LeafDark = Color(0xFF7C4DDB)

/**
 * Wick's flame, the brand's little character: a soft flame from violet at the tip through pink to warm gold, with a
 * face when it is big enough to read (eyes, a smile, blushing cheeks).
 */
@Composable
fun Mascot(size: Dp, modifier: Modifier = Modifier, mood: Mood = Mood.HAPPY) {
    Canvas(modifier.size(size * 0.82f, size)) { drawMascot(Rect(Offset.Zero, this.size), mood, face = size >= 30.dp) }
}

/** Draws the flame into [r] (about 0.82 wide for 1 high). */
fun DrawScope.drawMascot(r: Rect, mood: Mood, face: Boolean = true) {
    val w = r.width
    val h = r.height
    fun x(f: Float) = r.left + w * f
    fun y(f: Float) = r.top + h * f
    val body = Path().apply {
        moveTo(x(0.55f), y(0f))
        cubicTo(x(0.66f), y(0.16f), x(0.98f), y(0.36f), x(0.95f), y(0.64f))
        cubicTo(x(0.93f), y(0.9f), x(0.74f), y(1f), x(0.5f), y(1f))
        cubicTo(x(0.26f), y(1f), x(0.05f), y(0.9f), x(0.05f), y(0.64f))
        cubicTo(x(0.05f), y(0.46f), x(0.18f), y(0.34f), x(0.28f), y(0.26f))
        cubicTo(x(0.27f), y(0.36f), x(0.33f), y(0.43f), x(0.41f), y(0.44f))
        cubicTo(x(0.36f), y(0.3f), x(0.44f), y(0.12f), x(0.55f), y(0f))
        close()
    }
    drawPath(body, Brush.verticalGradient(0f to Violet, 0.42f to Pink, 1f to Gold, startY = r.top, endY = r.bottom))
    // The warm glow at the heart of the flame.
    drawCircle(
        Brush.radialGradient(listOf(Glow.copy(alpha = 0.9f), Glow.copy(alpha = 0f)), center = Offset(x(0.5f), y(0.74f)), radius = w * 0.42f),
        radius = w * 0.42f, center = Offset(x(0.5f), y(0.74f)),
    )
    if (!face) return
    val eyeY = y(0.68f)
    val stroke = w * 0.045f
    when (mood) {
        Mood.HAPPY -> listOf(0.38f, 0.62f).forEach { ex ->
            drawOval(Ink, topLeft = Offset(x(ex) - w * 0.04f, eyeY - h * 0.035f), size = Size(w * 0.08f, h * 0.07f))
            drawCircle(Color.White, radius = w * 0.014f, center = Offset(x(ex) + w * 0.012f, eyeY - h * 0.014f))
        }
        Mood.SLEEPY -> listOf(0.38f, 0.62f).forEach { ex ->
            drawArc(Ink, 20f, 140f, false, topLeft = Offset(x(ex) - w * 0.05f, eyeY - h * 0.03f), size = Size(w * 0.1f, h * 0.05f), style = Stroke(stroke, cap = StrokeCap.Round))
        }
    }
    // A small smile and rosy cheeks.
    drawArc(Ink, 20f, 140f, false, topLeft = Offset(x(0.44f), y(0.73f)), size = Size(w * 0.12f, h * 0.06f), style = Stroke(stroke, cap = StrokeCap.Round))
    listOf(0.27f, 0.73f).forEach { bx -> drawCircle(Blush.copy(alpha = 0.55f), radius = w * 0.055f, center = Offset(x(bx), y(0.77f))) }
}

/**
 * The flame on its rock between two sprigs of lavender leaves, for the calm screens (morning, focus, break). With
 * [sleeping] the flame dozes and a "z Z" floats above it.
 */
@Composable
fun MascotScene(height: Dp, modifier: Modifier = Modifier, sleeping: Boolean = false) {
    Box(modifier.fillMaxWidth().height(height)) {
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val w = size.width
            val h = size.height
            val cx = w / 2
            // Soft ground shadow.
            drawOval(Leaf.copy(alpha = 0.18f), topLeft = Offset(cx - w * 0.36f, h * 0.86f), size = Size(w * 0.72f, h * 0.12f))
            // Leaves either side.
            sprig(Offset(cx - h * 0.62f, h * 0.92f), h * 0.55f, -18f)
            sprig(Offset(cx + h * 0.62f, h * 0.92f), h * 0.55f, 18f)
            // The rock.
            val rw = h * 0.95f
            val rock = Path().apply {
                moveTo(cx - rw / 2, h * 0.92f)
                cubicTo(cx - rw / 2, h * 0.7f, cx - rw * 0.3f, h * 0.6f, cx - rw * 0.05f, h * 0.62f)
                cubicTo(cx + rw * 0.2f, h * 0.58f, cx + rw / 2, h * 0.68f, cx + rw / 2, h * 0.92f)
                close()
            }
            drawPath(rock, Brush.verticalGradient(listOf(RockTop, RockBottom), startY = h * 0.58f, endY = h * 0.92f))
            drawLine(Color.White.copy(alpha = 0.18f), Offset(cx - rw * 0.25f, h * 0.68f), Offset(cx + rw * 0.05f, h * 0.66f), strokeWidth = h * 0.015f, cap = StrokeCap.Round)
            // The flame sitting on it.
            val fh = h * 0.56f
            val fw = fh * 0.82f
            drawMascot(Rect(Offset(cx - fw / 2, h * 0.66f - fh), Size(fw, fh)), if (sleeping) Mood.SLEEPY else Mood.HAPPY)
            if (sleeping) {
                zee(Offset(cx + fw * 0.55f, h * 0.2f), h * 0.07f)
                zee(Offset(cx + fw * 0.85f, h * 0.08f), h * 0.1f)
            }
        }
    }
}

/** A sprig of leaves: a stem and pairs of leaves, leaning [lean] degrees. */
private fun DrawScope.sprig(base: Offset, length: Float, lean: Float) {
    rotate(lean, base) {
        drawLine(LeafDark.copy(alpha = 0.6f), base, Offset(base.x, base.y - length), strokeWidth = length * 0.03f, cap = StrokeCap.Round)
        for (i in 0 until 4) {
            val at = base.y - length * (0.25f + i * 0.2f)
            val leaf = length * (0.3f - i * 0.04f)
            listOf(-1f, 1f).forEach { side ->
                rotate(side * 40f, Offset(base.x, at)) {
                    drawOval(
                        if (i % 2 == 0) Leaf.copy(alpha = 0.9f) else LeafDark.copy(alpha = 0.7f),
                        topLeft = Offset(base.x - leaf * 0.16f, at - leaf), size = Size(leaf * 0.32f, leaf),
                    )
                }
            }
        }
        drawOval(Leaf, topLeft = Offset(base.x - length * 0.05f, base.y - length * 1.08f), size = Size(length * 0.1f, length * 0.26f))
    }
}

/** A hand-drawn "z". */
private fun DrawScope.zee(at: Offset, s: Float) {
    val p = Path().apply {
        moveTo(at.x, at.y)
        lineTo(at.x + s, at.y)
        lineTo(at.x, at.y + s)
        lineTo(at.x + s, at.y + s)
    }
    drawPath(p, LeafDark, style = Stroke(s * 0.18f, cap = StrokeCap.Round))
}
