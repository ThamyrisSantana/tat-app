package br.vendas.app.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme
import kotlin.math.roundToInt

/**
 * The pill call-to-action button: violet by default, deep navy when [dark], red when [danger].
 *
 * While [loading], the label fades out, the button narrows to a short pill around three hopping
 * dots and taps are ignored; the button keeps its place, so nothing around it moves. When
 * [doneText] is set the pill widens again showing a check and that text ("Pagamento registrado");
 * with [celebrate] confetti bursts out of it as well. Keep confetti for the moments worth
 * celebrating (a payment, a debt paid off, a new sale) and use only [loading] everywhere else.
 * The screen decides how long the done state stays: [BUTTON_DONE_HOLD_MILLIS].
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    dark: Boolean = false,
    /** Smaller, for actions inside list rows ("Cobrar"). */
    compact: Boolean = false,
    loading: Boolean = false,
    doneText: String? = null,
    celebrate: Boolean = false,
    shape: Shape = ButtonShape,
) {
    val colors = AppTheme.colors
    val done = doneText != null
    val waiting = loading && !done
    val busy = loading || done
    val container = when {
        danger -> colors.dangerSolid
        dark -> colors.ink
        else -> colors.inverseCard
    }
    // On navy the dots and the check are lavender, as the brand blue is on the reference design.
    val accent = if (dark) colors.onDarkCardMuted else colors.onInverseCard
    val shrink by animateFloatAsState(
        targetValue = if (waiting) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "buttonShrink",
    )
    val labelAlpha by animateFloatAsState(if (busy) 0f else 1f, tween(160), label = "buttonLabel")
    // The dots come in once the label has faded; the done row pops in with a little bounce.
    // Both start shown when the button is first drawn in that state (previews, the catalog).
    val dotsIn = remember { Animatable(if (waiting) 1f else 0f) }
    LaunchedEffect(waiting) {
        if (waiting) dotsIn.animateTo(1f, tween(200, delayMillis = 120)) else dotsIn.snapTo(0f)
    }
    val doneIn = remember { Animatable(if (done) 1f else 0f) }
    LaunchedEffect(done) {
        if (done) doneIn.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) else doneIn.snapTo(0f)
    }
    val burst = rememberConfettiBurst(fire = done && celebrate)
    val loadingDescription = stringResource(R.string.button_loading)
    val minHeight = if (compact) 36.dp else 52.dp
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = container,
            contentColor = colors.onInverseCard,
            // Loading and done look enabled; only a button that cannot be used turns grey.
            disabledContainerColor = if (busy) container else colors.fieldBorder,
            disabledContentColor = if (busy) colors.onInverseCard else colors.faint,
        ),
        contentPadding = if (compact) PaddingValues(horizontal = 14.dp, vertical = 6.dp) else PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier
            .heightIn(min = minHeight)
            .semantics { if (waiting) stateDescription = loadingDescription }
            .drawWithContent {
                drawContent()
                with(burst) { draw() }
            }
            .narrowWhileLoading(shrink, narrowest = minHeight * 2),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = labelAlpha
                        val scale = 0.92f + 0.08f * labelAlpha
                        scaleX = scale
                        scaleY = scale
                    }
                    .then(if (done) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text,
                    style = if (compact) MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp) else MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
            if (waiting) {
                LoadingDots(accent, Modifier.graphicsLayer { alpha = dotsIn.value })
            }
            if (done) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .graphicsLayer {
                            alpha = doneIn.value
                            val scale = 0.85f + 0.15f * doneIn.value
                            scaleX = scale
                            scaleY = scale
                        }
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Icon(AppIcons.Check, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(doneText.orEmpty(), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}

/**
 * Lays the button out at its full width but draws it [fraction] of the way to [narrowest] wide,
 * centred, so the screen around it does not move while it narrows.
 */
private fun Modifier.narrowWhileLoading(fraction: Float, narrowest: Dp): Modifier = layout { measurable, constraints ->
    if (fraction == 0f) {
        val placeable = measurable.measure(constraints)
        return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }
    // Fixed by fillMaxWidth or a weight; otherwise as wide as its label wants.
    val full = if (constraints.hasFixedWidth) {
        constraints.maxWidth
    } else {
        measurable.maxIntrinsicWidth(constraints.maxHeight).coerceIn(constraints.minWidth, constraints.maxWidth)
    }
    val target = narrowest.roundToPx().coerceAtMost(full)
    val width = (full - (full - target) * fraction).roundToInt().coerceAtLeast(0)
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(full, placeable.height) { placeable.place((full - width) / 2, 0) }
}

/**
 * The "add" action of a main section ("+ Cliente", "+ Item"), on the right of its [ScreenHeader]
 * title: a compact deep navy button, the colour of the navigation bar. The short [text] is what
 * the screen shows; TalkBack reads [description] ("Cadastrar cliente") instead.
 */
@Composable
fun HeaderAddButton(text: String, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Button(
        onClick = onClick,
        shape = HeaderButtonShape,
        colors = ButtonDefaults.buttonColors(containerColor = colors.navBar, contentColor = colors.onInverseCard),
        contentPadding = PaddingValues(start = 12.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        modifier = modifier.heightIn(min = 40.dp).semantics { contentDescription = description },
    ) {
        Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically) {
            Icon(AppIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), maxLines = 1)
        }
    }
}

/** White pill button with dark text and a violet icon; [outlined] always draws its grey border. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    outlined: Boolean = false,
    shape: Shape = ButtonShape,
) {
    val colors = AppTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.card,
            contentColor = colors.ink,
            disabledContainerColor = colors.card,
            disabledContentColor = colors.faint,
        ),
        border = if (outlined || colors.card == colors.canvas) BorderStroke(1.dp, colors.fieldBorder) else null,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier.heightIn(min = 46.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (enabled) colors.inverseCard else colors.faint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), textAlign = TextAlign.Center)
    }
}

@Composable
fun IconAction(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = contentDescription, tint = AppTheme.colors.ink, modifier = Modifier.size(21.dp))
    }
}
