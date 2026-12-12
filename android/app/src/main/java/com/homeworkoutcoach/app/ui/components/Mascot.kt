package com.homeworkoutcoach.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.homeworkoutcoach.app.R

/** Wick's flame, the brand character, in the poses its artwork comes in. */
enum class Pose(@DrawableRes val res: Int) {
    /** Awake and smiling: the morning, a paused session. */
    IDLE(R.drawable.wick_flame_focus_idle),

    /** Eyes closed, concentrating: a running focus session. */
    FOCUS(R.drawable.wick_flame_focus_active),

    /** Asleep with a "zzz": the break. */
    SLEEP(R.drawable.wick_flame_break_sleepy),

    /** Beaming with sparkles: a finished session. */
    SUCCESS(R.drawable.wick_flame_success),
}

/** The small flame (no face) used beside numbers; grey when the streak or day isn't lit yet. */
@Composable
fun Mascot(size: Dp, modifier: Modifier = Modifier, lit: Boolean = true) {
    Image(
        painterResource(if (lit) R.drawable.wick_flame_glyph else R.drawable.wick_flame_inactive_glyph), null,
        modifier.size(size * 0.86f, size), contentScale = ContentScale.Fit,
    )
}

/**
 * The flame on its rock between lavender leaves. Some of the artwork is cropped tight at the sides and bottom, so the
 * edges fade out instead of ending in a hard line.
 */
@Composable
fun MascotScene(height: Dp, modifier: Modifier = Modifier, pose: Pose = Pose.IDLE) {
    Image(
        painterResource(pose.res), null,
        modifier.fillMaxWidth().height(height)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                // Where the picture actually sits inside the box (centred and fitted to the height).
                val w = size.height * 1.04f
                val left = (size.width - w) / 2
                drawRect(
                    Brush.horizontalGradient(
                        0f to Color.Transparent, 0.1f to Color.Black, 0.9f to Color.Black, 1f to Color.Transparent,
                        startX = left, endX = left + w,
                    ),
                    blendMode = BlendMode.DstIn,
                )
                drawRect(
                    Brush.verticalGradient(0.9f to Color.Black, 1f to Color.Transparent, startY = 0f, endY = size.height),
                    blendMode = BlendMode.DstIn,
                )
            },
        contentScale = ContentScale.Fit,
    )
}
