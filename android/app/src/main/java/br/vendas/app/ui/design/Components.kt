package br.vendas.app.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.R
import br.vendas.app.domain.Money
import br.vendas.app.ui.theme.AppTheme

val CardShape = RoundedCornerShape(22.dp)
val TileShape = RoundedCornerShape(24.dp)
val HeroShape = RoundedCornerShape(28.dp)
val ButtonShape = RoundedCornerShape(50)
val PillShape = RoundedCornerShape(50)
val FieldShape = RoundedCornerShape(16.dp)
private val ChipShape = RoundedCornerShape(10.dp)

/** Text fields: white with a light border that turns violet when focused. */
@Composable
fun fieldColors(): TextFieldColors {
    val colors = AppTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        disabledContainerColor = colors.card,
        errorContainerColor = AppTheme.colors.dangerBg,
        focusedBorderColor = colors.inverseCard,
        unfocusedBorderColor = colors.fieldBorder,
        errorBorderColor = colors.dangerSolid,
        focusedLabelColor = colors.inverseCard,
        unfocusedLabelColor = colors.muted,
        errorLabelColor = colors.dangerText,
        cursorColor = colors.inverseCard,
        errorSupportingTextColor = colors.dangerText,
    )
}

/**
 * Page title area. Main sections show a big bold title (with an optional count
 * beside it and actions on the right); pages opened from another show round
 * back and action buttons with a small centered title between them.
 */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = AppTheme.colors
    if (onBack != null) {
        Row(
            modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(AppIcons.ChevronLeft, stringResource(R.string.action_back), onBack)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    title,
                    style = AppTheme.type.pageTitle,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = colors.muted, maxLines = 1, textAlign = TextAlign.Center)
                }
            }
            // Keeps the title centered when there is no action.
            Row(Modifier.widthIn(min = 44.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    } else {
        Row(
            modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    title,
                    style = AppTheme.type.screenTitle,
                    color = colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 1, modifier = Modifier.padding(bottom = 5.dp))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
    }
}

/** The TAT symbol: two linked arcs in violet and orange. */
@Composable
fun BrandLogo(modifier: Modifier = Modifier, height: Dp = 40.dp) {
    Image(
        painterResource(R.drawable.tat_symbol),
        contentDescription = "TAT",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(height),
    )
}

/** The arcs in white, faint, peeking from a corner of a violet surface. */
@Composable
fun BrandWatermark(modifier: Modifier = Modifier, size: Dp = 170.dp, alpha: Float = 0.16f) {
    Image(
        painterResource(R.drawable.tat_symbol_outline),
        contentDescription = null,
        modifier = modifier.size(size).alpha(alpha),
    )
}

/** A round white icon button (back, edit, settings). */
@Composable
fun CircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = AppTheme.colors.card,
    tint: Color = AppTheme.colors.ink,
) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(background)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** White rounded card. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppTheme.colors.card)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** Section title, with an optional caption and an action or count on the right. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = AppTheme.type.sectionTitle, color = AppTheme.colors.ink, modifier = Modifier.semantics { heading() })
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted) }
        }
        action?.invoke()
    }
}

/** A text link in violet. */
@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
        color = AppTheme.colors.inverseCard,
        modifier = modifier.clip(ChipShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
    )
}

/** Small label over a value ("Total devido"). */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = AppTheme.colors.muted) {
    Text(text, style = AppTheme.type.overline, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

/**
 * The violet card that leads a screen: a label, a big amount and a caption, with an
 * optional action pill, progress bar and extra content (e.g. a segmented bar).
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
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    Box(
        modifier
            .fillMaxWidth()
            .clip(HeroShape)
            .background(colors.inverseCard)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
    ) {
        BrandWatermark(Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = (-50).dp))
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = colors.onInverseMuted, modifier = Modifier.weight(1f))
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
            caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onInverseMuted) }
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
                progressCaption?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.onInverseMuted) }
            }
            content?.invoke(this)
        }
    }
}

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

/** Small rounded status label with a tinted background. */
@Composable
fun StatusPill(text: String, tone: Tone, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val (background, foreground) = when (tone) {
        Tone.NEUTRAL -> colors.neutralBg to colors.neutralText
        Tone.INFO -> colors.infoBg to colors.infoText
        Tone.SUCCESS -> colors.successBg to colors.successText
        Tone.WARNING -> colors.warningBg to colors.warningText
        Tone.DANGER -> colors.dangerBg to colors.dangerText
    }
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = foreground,
        maxLines = 1,
        modifier = modifier.clip(ChipShape).background(background).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** The pill call-to-action button: violet by default, deep navy when [dark]. */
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
) {
    val colors = AppTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = when {
                danger -> colors.dangerSolid
                dark -> colors.ink
                else -> colors.inverseCard
            },
            contentColor = colors.onInverseCard,
            disabledContainerColor = colors.fieldBorder,
            disabledContentColor = colors.faint,
        ),
        contentPadding = if (compact) PaddingValues(horizontal = 14.dp, vertical = 6.dp) else PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        modifier = modifier.heightIn(min = if (compact) 36.dp else 52.dp),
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
}

/** A dialog's title with, when [onClose] is given, a close (X) button at the top right. */
@Composable
fun DialogTitle(text: String, onClose: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, modifier = Modifier.weight(1f).semantics { heading() })
        if (onClose != null) {
            IconButton(onClick = onClose, modifier = Modifier.offset(x = 12.dp)) {
                Icon(AppIcons.Close, contentDescription = stringResource(R.string.action_close), tint = AppTheme.colors.muted)
            }
        }
    }
}

/** A dialog's main action: violet text, grey while disabled, and a small spinner while [busy]. */
@Composable
fun DialogConfirmButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    busy: Boolean = false,
    /** Red, for actions that remove or cancel something. */
    danger: Boolean = false,
) {
    val colors = AppTheme.colors
    TextButton(
        onClick = onClick,
        enabled = enabled && !busy,
        colors = ButtonDefaults.textButtonColors(
            contentColor = if (danger) colors.dangerText else colors.inverseCard,
            disabledContentColor = colors.faint,
        ),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(16.dp), color = colors.faint, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** A dialog's way out ("Cancelar", "Voltar", "Fechar"): grey text. */
@Composable
fun DialogDismissButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = AppTheme.colors
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        colors = ButtonDefaults.textButtonColors(contentColor = colors.muted, disabledContentColor = colors.faint),
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * The "add" action of a main screen ("Nova venda", "Novo cliente", "Novo produto"). Every screen
 * shows it in the same place: bottom right, just above the navigation bar.
 */
@Composable
fun AddButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(AppIcons.Plus, contentDescription = null, modifier = Modifier.size(22.dp)) },
        text = { Text(text, style = MaterialTheme.typography.labelLarge) },
        shape = PillShape,
        containerColor = AppTheme.colors.inverseCard,
        contentColor = AppTheme.colors.onInverseCard,
        modifier = modifier,
    )
}

/** White pill button with dark text and a violet icon. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = AppTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.card,
            contentColor = colors.ink,
            disabledContainerColor = colors.card,
            disabledContentColor = colors.faint,
        ),
        border = if (colors.card == colors.canvas) BorderStroke(1.dp, colors.fieldBorder) else null,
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

/** Chips: the selected one is solid violet, the others white and outlined. */
@Composable
fun <T> PillTabs(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    /** Break into more lines instead of scrolling sideways, so no option is hidden past the edge. */
    wrap: Boolean = false,
) {
    val colors = AppTheme.colors
    val pills: @Composable () -> Unit = {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                Modifier
                    .heightIn(min = 36.dp)
                    .clip(PillShape)
                    .background(if (isSelected) colors.inverseCard else colors.card)
                    .border(1.dp, if (isSelected) colors.inverseCard else colors.fieldBorder, PillShape)
                    .selectable(selected = isSelected, role = Role.Tab) { onSelect(value) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (isSelected) colors.onInverseCard else colors.ink,
                )
            }
        }
    }
    if (wrap) {
        FlowRow(
            modifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { pills() }
    } else {
        Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { pills() }
    }
}

/** Options side by side in a recessed track; the chosen one is a white pill. */
@Composable
fun <T> SegmentedChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(AppTheme.colors.track).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSelected) colors.card else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = if (isSelected) colors.ink else colors.muted)
            }
        }
    }
}

/** Initials in a tinted circle: violet normally, red when late, gray when nothing is open. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 40.dp, tone: Tone? = null) {
    val colors = AppTheme.colors
    val (background, foreground) = when (tone) {
        Tone.DANGER -> colors.dangerBg to colors.dangerText
        Tone.SUCCESS -> colors.successBg to colors.successText
        Tone.WARNING -> colors.warningBg to colors.warningText
        Tone.NEUTRAL -> colors.neutralBg to colors.neutralText
        Tone.INFO, null -> colors.infoBg to colors.infoText
    }
    // Letters only: "Thamyris2 (filha)" gives "TF", not "T(".
    val initials = name.split(Regex("[^\\p{L}]+")).filter { it.isNotEmpty() }
        .let { parts -> (parts.firstOrNull()?.take(1).orEmpty() + (if (parts.size > 1) parts.last().take(1) else "")).uppercase() }
        .ifEmpty { name.trim().take(1).uppercase() }
    Box(modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(
            initials,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = (size.value * 0.34f).sp),
            color = foreground,
        )
    }
}

/** Thin rounded progress bar. */
@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier, color: Color = AppTheme.colors.inverseCard, height: Dp = 6.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(PillShape).background(AppTheme.colors.track)) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height)
                .clip(PillShape)
                .background(color),
        )
    }
}

@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = 1.dp, color = AppTheme.colors.divider)
}

/** A list row: leading content, title/subtitle, trailing content and an optional arrow. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showArrow: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = subtitleColor ?: AppTheme.colors.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (showArrow) {
            Icon(AppIcons.ChevronRight, contentDescription = null, tint = AppTheme.colors.faint, modifier = Modifier.padding(start = 6.dp).size(20.dp))
        }
    }
}

/** Amount on the right of a row, with an optional status pill under it. */
@Composable
fun AmountWithPill(amount: String, pill: String?, tone: Tone, modifier: Modifier = Modifier, amountColor: Color? = null) {
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(amount, style = AppTheme.type.amount, color = amountColor ?: AppTheme.colors.ink, maxLines = 1)
        pill?.let { StatusPill(it, tone) }
    }
}

/** A tinted note with an icon. */
@Composable
fun NoteBox(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.INFO, icon: ImageVector = AppIcons.Info) {
    val colors = AppTheme.colors
    val (background, foreground) = when (tone) {
        Tone.WARNING -> colors.warningBg to colors.warningText
        Tone.DANGER -> colors.dangerBg to colors.dangerText
        else -> colors.infoBg to colors.infoText
    }
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(background).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = foreground)
    }
}

/**
 * Red alert for customers who are late, meant to be impossible to miss.
 * Shows how many customers, how much and who.
 */
@Composable
fun OverdueAlert(
    customerCount: Int,
    total: Money,
    names: List<String>,
    modifier: Modifier = Modifier,
    actionLabel: String? = stringResource(R.string.overdue_see_customers),
    onClick: (() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(TileShape)
            .background(colors.dangerBg)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(colors.card), contentAlignment = Alignment.Center) {
                Icon(AppIcons.Warning, contentDescription = null, tint = colors.dangerText, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    pluralStringResource(R.plurals.overdue_customers_count, customerCount, customerCount),
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.dangerText,
                )
                Text(
                    if (names.size > 3) stringResource(R.string.names_and_more, names.take(3).joinToString(), names.size - 3) else names.joinToString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(total.format(), style = AppTheme.type.amount, color = colors.dangerText)
        }
        if (actionLabel != null && onClick != null) {
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp), color = colors.dangerText)
                Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.dangerText, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun IconAction(icon: ImageVector, contentDescription: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(icon, contentDescription = contentDescription, tint = AppTheme.colors.ink, modifier = Modifier.size(21.dp))
    }
}

/** − value + in a bordered group, for quantities and number of installments. */
@Composable
fun Stepper(
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
    canDecrease: Boolean = true,
    canIncrease: Boolean = true,
    decreaseLabel: String = stringResource(R.string.stepper_decrease),
    increaseLabel: String = stringResource(R.string.stepper_increase),
) {
    val colors = AppTheme.colors
    Row(
        modifier
            .clip(PillShape)
            .background(colors.sunken)
            .border(1.dp, colors.fieldBorder, PillShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperButton("−", decreaseLabel, canDecrease, onDecrease)
        Text(
            value,
            style = AppTheme.type.amount,
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 24.dp),
        )
        StepperButton("+", increaseLabel, canIncrease, onIncrease)
    }
}

@Composable
private fun StepperButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clickable(role = Role.Button, enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) AppTheme.colors.inverseCard else AppTheme.colors.fieldBorder,
        )
    }
}
