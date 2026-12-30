package br.vendas.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.ui.theme.AppTheme

/** The look of a [HeroCard]. */
enum class HeroStyle {
    /** Brand violet with the white arcs faint in the corner. */
    VIOLET,

    /** Deep navy with the coloured arcs large and translucent in the corner ("Resumo do dia"). */
    NAVY,

    /** Deep navy with an orange and a violet circle, translucent, cut by the right edge (Início). */
    NAVY_CIRCLES,
}

/**
 * The card that leads a screen: a label, a big amount and a caption, with an
 * optional action pill, progress bar and extra content (e.g. a segmented bar).
 * Content inside it uses the onInverse* colours, which read on both styles.
 */
@Composable
fun HeroCard(
    label: String,
    amount: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    actionLabel: String? = null,
    actionIcon: ImageVector? = null,
    onAction: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    progress: Float? = null,
    progressCaption: String? = null,
    style: HeroStyle = HeroStyle.VIOLET,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    val navy = style != HeroStyle.VIOLET
    val secondary = if (navy) colors.onDarkCardMuted else colors.onInverseMuted
    Box(
        modifier
            .fillMaxWidth()
            .clip(HeroShape)
            .background(if (navy) colors.darkCard else colors.inverseCard)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
    ) {
        when (style) {
            HeroStyle.VIOLET -> BrandWatermark(Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = (-50).dp))
            HeroStyle.NAVY -> BrandColorWatermark()
            HeroStyle.NAVY_CIRCLES -> HeroCircles()
        }
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = secondary, modifier = Modifier.weight(1f))
                if (actionLabel != null) {
                    Row(
                        Modifier
                            .heightIn(min = 34.dp)
                            .clip(PillShape)
                            .background(colors.onInverseCard.copy(alpha = 0.18f))
                            .then(if (onAction != null) Modifier.clickable(role = Role.Button, onClick = onAction) else Modifier)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(actionIcon ?: AppIcons.ChevronRight, contentDescription = null, tint = colors.onInverseCard, modifier = Modifier.size(15.dp))
                        Text(actionLabel, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp), color = colors.onInverseCard)
                    }
                }
            }
            BasicText(
                amount,
                style = AppTheme.type.heroAmount.copy(color = colors.onInverseCard),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 32.sp, stepSize = 1.sp),
            )
            caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = secondary) }
            if (progress != null) {
                Box(Modifier.fillMaxWidth().height(8.dp).clip(PillShape).background(colors.onInverseCard.copy(alpha = 0.3f))) {
                    Box(
                        Modifier
                            .widthIn(min = 8.dp)
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(8.dp)
                            .clip(PillShape)
                            .background(colors.gold),
                    )
                }
                progressCaption?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = secondary) }
            }
            content?.invoke(this)
        }
    }
}

/** The two translucent circles of [HeroStyle.NAVY_CIRCLES]; fills the card without changing its size. */
@Composable
private fun BoxScope.HeroCircles() {
    val orange = AppTheme.colors.gold.copy(alpha = 0.34f)
    val violet = AppTheme.colors.inverseCard.copy(alpha = 0.42f)
    Canvas(Modifier.matchParentSize()) {
        drawCircle(violet, radius = 130.dp.toPx(), center = Offset(size.width, size.height))
        drawCircle(orange, radius = 36.dp.toPx(), center = Offset(size.width - 4.dp.toPx(), size.height * 0.6f))
    }
}

/**
 * A small translucent tile on a navy [HeroCard]: a coloured dot and a label, a value and a caption.
 * Several sit side by side, each with `Modifier.weight(1f)`, in a row of `IntrinsicSize.Min` height.
 */
@Composable
fun HeroStat(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    caption: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    Column(
        modifier
            .fillMaxHeight()
            .clip(HeroStatShape)
            .background(colors.onInverseCard.copy(alpha = 0.08f))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dotColor))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = colors.onDarkCardMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        // Three tiles share the row: the amount shrinks to fit instead of being cut.
        BasicText(
            value,
            style = AppTheme.type.amount.copy(color = colors.onInverseCard, fontWeight = FontWeight.Bold),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 16.sp, stepSize = 0.5.sp),
        )
        caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onDarkCardMuted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

private val HeroStatShape = RoundedCornerShape(16.dp)

/** A label and a value on the violet hero card, for side-by-side figures. */
@Composable
fun HeroFigure(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium), color = AppTheme.colors.onInverseMuted)
        Text(value, style = AppTheme.type.amount.copy(fontSize = 17.sp), color = AppTheme.colors.onInverseCard)
    }
}

enum class TileStyle { LIGHT, DARK, DANGER }

/** Side-by-side KPI tiles of equal height. Give each tile `Modifier.weight(1f)`. */
@Composable
fun KpiRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** A rounded tile with a label (and optional round icon), a big value and a caption. */
@Composable
fun KpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    style: TileStyle = TileStyle.LIGHT,
    valueColor: Color? = null,
    icon: ImageVector? = null,
    iconTint: Color = AppTheme.colors.inverseCard,
    iconBackground: Color = AppTheme.colors.infoBg,
    containerColor: Color? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    val (background, foreground, secondary) = when (style) {
        TileStyle.LIGHT -> Triple(colors.card, colors.ink, colors.muted)
        TileStyle.DARK -> Triple(colors.inverseCard, colors.onInverseCard, colors.onInverseMuted)
        TileStyle.DANGER -> Triple(colors.dangerSolid, colors.onDangerSolid, colors.onDangerSolid.copy(alpha = 0.88f))
    }
    Column(
        modifier
            // In a KpiRow, tiles stretch to the tallest one so labels that wrap keep the row even.
            .fillMaxHeight()
            .clip(TileShape)
            .background(containerColor ?: background)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = foreground, maxLines = 2, modifier = Modifier.weight(1f))
            if (icon != null) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(iconBackground), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(16.dp))
                }
            }
        }
        // Shrinks to fit instead of cutting the amount ("R$ 1.08…").
        BasicText(
            value,
            style = MaterialTheme.typography.headlineSmall.copy(color = valueColor ?: foreground),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 20.sp, stepSize = 1.sp),
        )
        caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = secondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

enum class Tone { NEUTRAL, INFO, SUCCESS, WARNING, DANGER }

/** Small rounded status label with a tinted background, and an optional icon before the text. */
@Composable
fun StatusPill(text: String, tone: Tone, modifier: Modifier = Modifier, icon: ImageVector? = null, dot: Boolean = false) {
    val colors = AppTheme.colors
    val (background, foreground) = when (tone) {
        Tone.NEUTRAL -> colors.neutralBg to colors.neutralText
        Tone.INFO -> colors.infoBg to colors.infoText
        Tone.SUCCESS -> colors.successBg to colors.successText
        Tone.WARNING -> colors.warningBg to colors.warningText
        Tone.DANGER -> colors.dangerBg to colors.dangerText
    }
    if (dot) {
        Row(
            modifier.clip(ChipShape).background(background).padding(start = 8.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(foreground))
            Text(text, style = MaterialTheme.typography.labelMedium, color = foreground, maxLines = 1)
        }
    } else if (icon == null) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = foreground,
            maxLines = 1,
            modifier = modifier.clip(ChipShape).background(background).padding(horizontal = 8.dp, vertical = 2.dp),
        )
    } else {
        Row(
            modifier.clip(ChipShape).background(background).padding(start = 6.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, color = foreground, maxLines = 1)
        }
    }
}
