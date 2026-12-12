package com.homeworkoutcoach.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.homeworkoutcoach.app.ui.theme.AppTheme

/** Soft lavender hills, three layers, paler further back: the ground Wick's flame sits on. */
@Composable
fun Hills(modifier: Modifier = Modifier) {
    val c = AppTheme.colors
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun hill(peakX: Float, peakY: Float, alpha: Float, color: androidx.compose.ui.graphics.Color) {
            val p = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.75f)
                cubicTo(w * 0.2f, h * 0.55f, peakX - w * 0.2f, peakY, peakX, peakY)
                cubicTo(peakX + w * 0.25f, peakY, w * 0.85f, h * 0.6f, w, h * 0.7f)
                lineTo(w, h)
                close()
            }
            drawPath(p, color.copy(alpha = alpha))
        }
        hill(w * 0.75f, h * 0.15f, 0.35f, c.coral)
        hill(w * 0.3f, h * 0.35f, 0.5f, c.coral)
        drawPath(
            Path().apply {
                moveTo(0f, h); lineTo(0f, h * 0.8f)
                cubicTo(w * 0.3f, h * 0.6f, w * 0.6f, h * 0.95f, w, h * 0.72f)
                lineTo(w, h); close()
            },
            Brush.verticalGradient(listOf(c.accentSoft, c.coral.copy(alpha = 0.6f)), startY = h * 0.6f, endY = h),
        )
        // A low rock for the flame to sit on.
        drawOval(c.accent.copy(alpha = 0.35f), topLeft = Offset(w * 0.36f, h * 0.68f), size = androidx.compose.ui.geometry.Size(w * 0.28f, h * 0.16f))
    }
}

/** The flame sitting on the hills, for the calm screens (morning, focus, break). */
@Composable
fun FlameScene(height: Dp, modifier: Modifier = Modifier, flame: @Composable (Dp) -> Unit) {
    Box(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(28.dp)), contentAlignment = Alignment.BottomCenter) {
        Hills(Modifier.fillMaxWidth().height(height))
        Box(Modifier.offset(y = -(height * 0.2f))) { flame(height * 0.5f) }
    }
}
