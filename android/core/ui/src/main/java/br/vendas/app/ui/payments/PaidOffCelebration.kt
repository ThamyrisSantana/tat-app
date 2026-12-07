package br.vendas.app.ui.payments

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.vendas.app.core.ui.R
import br.vendas.app.data.SalesSnapshot
import br.vendas.app.domain.Money
import br.vendas.app.domain.sum
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.theme.AppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

/** A payment just paid off [purchaseCount] purchases of [customerName], worth [total] together. */
data class PaidOff(val customerName: String, val purchaseCount: Int, val total: Money) {
    companion object {
        /** What [paymentId] paid off, or null when every purchase it touched still has something open. */
        fun of(snapshot: SalesSnapshot, paymentId: String): PaidOff? {
            val settled = snapshot.purchasesSettledBy(paymentId).ifEmpty { return null }
            val customer = snapshot.customer(settled.first().customerId)
            return PaidOff(customer.name, settled.size, settled.map { it.total }.sum())
        }
    }
}

private const val SHOW_FOR_MILLIS = 3_200L
private const val CONFETTI_MILLIS = 2_400

/**
 * Celebrates a purchase that was just paid off: the check pops in, confetti falls, and the phone
 * gives a short confirmation buzz. Closes by itself after a few seconds, or on a tap.
 */
@Composable
fun PaidOffCelebration(paidOff: PaidOff, onDone: () -> Unit) {
    val colors = AppTheme.colors
    val haptics = LocalHapticFeedback.current
    val done by rememberUpdatedState(onDone)
    val pop = remember { Animatable(0f) }
    val fall = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        launch { pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        launch { fall.animateTo(1f, tween(CONFETTI_MILLIS, easing = LinearEasing)) }
        delay(SHOW_FOR_MILLIS)
        done()
    }

    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDone),
            contentAlignment = Alignment.Center,
        ) {
            Confetti(
                progress = { fall.value },
                palette = listOf(colors.inverseCard, colors.successSolid, colors.gold, colors.tomato, colors.peachLight),
                modifier = Modifier.fillMaxSize(),
            )
            Column(
                Modifier
                    .padding(horizontal = 32.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = pop.value.coerceIn(0f, 1f)
                        scaleX = 0.85f + 0.15f * pop.value
                        scaleY = 0.85f + 0.15f * pop.value
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(colors.card)
                    .padding(horizontal = 24.dp, vertical = 28.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(72.dp).scale(pop.value).clip(CircleShape).background(colors.successSolid),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(AppIcons.Check, contentDescription = null, tint = colors.onInverseCard, modifier = Modifier.size(38.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text(
                    pluralStringResource(R.plurals.paid_off_title, paidOff.purchaseCount, paidOff.purchaseCount),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.paid_off_body, paidOff.customerName, paidOff.total.format()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private class Piece(val x: Float, val delay: Float, val drift: Float, val spin: Float, val width: Float, val color: Color)

/** Paper bits that fall from the top, sway and spin; [progress] goes from 0 to 1 once. */
@Composable
private fun Confetti(progress: () -> Float, palette: List<Color>, modifier: Modifier = Modifier) {
    val pieces = remember(palette) {
        val random = Random(seed = 7)
        List(70) {
            Piece(
                x = random.nextFloat(),
                delay = random.nextFloat() * 0.35f,
                drift = (random.nextFloat() - 0.5f) * 0.25f,
                spin = (random.nextFloat() - 0.5f) * 1_080f,
                width = 6f + random.nextFloat() * 6f,
                color = palette[it % palette.size],
            )
        }
    }
    Canvas(modifier) {
        val t = progress()
        pieces.forEach { piece ->
            val local = ((t - piece.delay) / (1f - piece.delay)).coerceIn(0f, 1f)
            if (local <= 0f || local >= 1f) return@forEach
            val x = (piece.x + piece.drift * local) * size.width
            // Falls faster as it goes, from just above the screen to past its bottom.
            val y = -20f + (size.height + 40f) * (local * local * 0.6f + local * 0.4f)
            val w = piece.width.dp.toPx() / 2
            rotate(piece.spin * local, pivot = Offset(x, y)) {
                drawRect(piece.color.copy(alpha = 1f - local * local), topLeft = Offset(x - w / 2, y - w), size = Size(w, w * 2))
            }
        }
    }
}
