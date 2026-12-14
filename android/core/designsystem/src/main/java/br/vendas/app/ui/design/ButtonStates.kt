package br.vendas.app.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.theme.AppTheme
import kotlin.random.Random

/**
 * How long a button shows its done state ("Pagamento registrado", with the check and, where it
 * celebrates, the confetti) before the screen moves on: close the sheet, go back.
 */
const val BUTTON_DONE_HOLD_MILLIS = 1_200L

private const val DOT_BOUNCE_MILLIS = 900
private const val DOT_STAGGER_MILLIS = 120
private const val BURST_MILLIS = 1_100
private const val BURST_PIECES = 36

/** Three dots that hop one after the other: the wait inside a button while its action runs. */
@Composable
fun LoadingDots(color: Color, modifier: Modifier = Modifier, dotSize: Dp = 6.dp) {
    val transition = rememberInfiniteTransition(label = "loadingDots")
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(dotSize * 0.8f), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { index ->
            val hop by transition.animateFloat(
                initialValue = 0f,
                targetValue = 0f,
                animationSpec = infiniteRepeatable(
                    animation = keyframes {
                        durationMillis = DOT_BOUNCE_MILLIS
                        val start = index * DOT_STAGGER_MILLIS
                        0f at start using FastOutSlowInEasing
                        1f at start + 180 using FastOutSlowInEasing
                        0f at start + 360
                    },
                    repeatMode = RepeatMode.Restart,
                ),
                label = "dot$index",
            )
            Canvas(
                Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        translationY = -hop * dotSize.toPx() * 0.9f
                        alpha = 0.55f + 0.45f * hop
                    },
            ) { drawCircle(color) }
        }
    }
}

private class BurstPiece(
    /** Where along the button it starts, 0 (left) to 1 (right). */
    val x: Float,
    /** Starting speed, in button heights over the whole burst. */
    val vx: Float,
    val vy: Float,
    val spin: Float,
    val width: Float,
    val color: Color,
)

/**
 * Paper bits that burst out of a button when [fire] turns true, fly up and fall around it, with a
 * short confirmation buzz. [ConfettiBurst.draw] paints them over the button and outside its bounds
 * (nothing is clipped here), so the button's parents decide how far the bits can go.
 */
@Composable
internal fun rememberConfettiBurst(fire: Boolean): ConfettiBurst {
    val colors = AppTheme.colors
    val haptics = LocalHapticFeedback.current
    val burst = remember {
        ConfettiBurst(listOf(colors.inverseCard, colors.successSolid, colors.gold, colors.peachLight, colors.onDarkCardMuted))
    }
    LaunchedEffect(fire) {
        if (fire) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            burst.progress.snapTo(0f)
            burst.progress.animateTo(1f, tween(BURST_MILLIS, easing = LinearEasing))
        } else {
            burst.progress.snapTo(0f)
        }
    }
    return burst
}

internal class ConfettiBurst(palette: List<Color>) {
    val progress = Animatable(0f)
    private val pieces = Random(seed = 11).let { random ->
        List(BURST_PIECES) {
            BurstPiece(
                x = 0.15f + random.nextFloat() * 0.7f,
                vx = (random.nextFloat() - 0.5f) * 5f,
                vy = -(2.5f + random.nextFloat() * 3f),
                spin = (random.nextFloat() - 0.5f) * 900f,
                width = 5f + random.nextFloat() * 4f,
                color = palette[it % palette.size],
            )
        }
    }

    /** Paints the bits where they are now; nothing while the burst is not running. */
    fun DrawScope.draw() {
        val t = progress.value
        if (t <= 0f || t >= 1f) return
        val unit = size.height
        pieces.forEach { piece ->
            val x = piece.x * size.width + piece.vx * unit * t
            val y = size.height / 2 + piece.vy * unit * t + GRAVITY * unit * t * t / 2
            val w = piece.width.dp.toPx() / 2
            rotate(piece.spin * t, pivot = Offset(x, y)) {
                drawRect(piece.color.copy(alpha = 1f - t * t), topLeft = Offset(x - w / 2, y - w), size = Size(w, w * 2))
            }
        }
    }
}

/** Pulls the bits down, in button heights per burst squared: they rise about one height, then fall. */
private const val GRAVITY = 9f
