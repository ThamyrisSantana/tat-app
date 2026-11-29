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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.R
import br.vendas.app.domain.Money
import br.vendas.app.ui.theme.AppTheme

val CardShape = RoundedCornerShape(18.dp)
val TileShape = RoundedCornerShape(16.dp)
val HeroShape = RoundedCornerShape(20.dp)
val ButtonShape = RoundedCornerShape(14.dp)
val PillShape = RoundedCornerShape(50)
val FieldShape = RoundedCornerShape(14.dp)
private val SquareButtonShape = RoundedCornerShape(12.dp)

/** Text fields: warm white with a clear border that turns green when focused. */
@Composable
fun fieldColors(): TextFieldColors {
    val colors = AppTheme.colors
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        disabledContainerColor = colors.card,
        errorContainerColor = colors.card,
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
 * Page title area. Main sections show a big green serif title; pages opened from
 * another show the back arrow on its own row and the title under it.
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
    Column(modifier.fillMaxWidth().statusBarsPadding()) {
        if (onBack != null) {
            Row(
                Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconAction(AppIcons.Back, "Voltar", onBack)
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp)) {
                Text(
                    title,
                    style = AppTheme.type.pageTitle,
                    color = colors.inverseCard,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() },
                )
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted, maxLines = 2) }
            }
        } else {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 24.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = AppTheme.type.screenTitle,
                        color = colors.inverseCard,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() },
                    )
                    subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.muted, maxLines = 1) }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
            }
        }
    }
}

/** The TAT logo (symbol and name), for headers. */
@Composable
fun BrandLogo(modifier: Modifier = Modifier, height: Dp = 26.dp, withTagline: Boolean = false) {
    Image(
        painterResource(if (withTagline) R.drawable.tat_logo_tagline else R.drawable.tat_logo),
        contentDescription = if (withTagline) "TAT, controle de vendas a prazo e cobrança" else "TAT",
        contentScale = ContentScale.FillHeight,
        modifier = modifier.height(height),
    )
}

/** "Feito com carinho para seu negócio." in handwriting, over the brand's colored shapes. */
@Composable
fun BrandFooter(modifier: Modifier = Modifier, showShapes: Boolean = true) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Feito com carinho para seu negócio.",
            style = AppTheme.type.handwritten,
            color = AppTheme.colors.inverseCard,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 6.dp),
        )
        if (showShapes) BrandShapes()
    }
}

/** The row of colored shapes (arches, leaves, pills) that closes the login and the receipt. */
@Composable
fun BrandShapes(modifier: Modifier = Modifier) {
    Image(
        painterResource(R.drawable.tat_shapes),
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        modifier = modifier.fillMaxWidth(),
    )
}

/** A rounded-square bordered icon button, like the settings button on the home screen. */
@Composable
fun CircleIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(44.dp)
            .clip(SquareButtonShape)
            .background(AppTheme.colors.card)
            .border(1.dp, AppTheme.colors.cardBorder, SquareButtonShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = AppTheme.colors.ink, modifier = Modifier.size(21.dp))
    }
}

/** Warm white rounded card with a hairline border. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppTheme.colors.card)
            .border(1.dp, AppTheme.colors.cardBorder, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content,
    )
}

/** Card title in the serif, with an optional caption and an action on the right. */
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

/** A text link in green, for actions such as "Últimos 6 meses" in a card header. */
@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
        color = AppTheme.colors.inverseCard,
        modifier = modifier.clip(SquareButtonShape).clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
    )
}

/**
 * Small upper-case label over a value. Screen readers (and tests) get the text as
 * written, since spelled-out capitals read worse.
 */
@Composable
fun Overline(text: String, modifier: Modifier = Modifier, color: Color = AppTheme.colors.muted) {
    Text(
        text.uppercase(),
        style = AppTheme.type.overline,
        color = color,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
    )
}

/**
 * The green card that leads a screen: a label, a big amount and a caption, with an
 * optional link ("Ver parcelas"), progress bar and extra content (e.g. two figures).
 */
@Composable
fun HeroCard(
    label: String,
    amount: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    actionLabel: String? = null,
    onClick: (() -> Unit)? = null,
    progress: Float? = null,
    progressCaption: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(HeroShape)
            .background(colors.inverseCard)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Overline(label, color = colors.onInverseMuted, modifier = Modifier.weight(1f))
            if (actionLabel != null) {
                Text(actionLabel, style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp), color = colors.onInverseMuted)
                Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.onInverseMuted, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            amount,
            style = AppTheme.type.heroAmount,
            color = colors.onInverseCard,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onInverseMuted) }
        if (progress != null) {
            Box(
                Modifier
                    .padding(top = 16.dp, bottom = 6.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(PillShape)
                    .background(colors.onInverseCard.copy(alpha = 0.18f)),
            ) {
                // At least a dot of gold, so "almost nothing received" still shows.
                Box(
                    Modifier
                        .widthIn(min = 6.dp)
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(6.dp)
                        .clip(PillShape)
                        .background(colors.gold),
                )
            }
            progressCaption?.let {
                Text(it, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.onInverseMuted)
            }
        }
        content?.let {
            HorizontalDivider(Modifier.padding(top = 14.dp), color = colors.onInverseMuted.copy(alpha = 0.25f))
            Column(Modifier.padding(top = 14.dp), content = it)
        }
    }
}

/** A label and a value on the green hero card, for side-by-side figures. */
@Composable
fun HeroFigure(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = AppTheme.colors.onInverseMuted)
        Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = AppTheme.colors.onInverseCard)
    }
}

enum class TileStyle { LIGHT, DARK, DANGER }

/** Side-by-side KPI tiles of equal height. Give each tile `Modifier.weight(1f)`. */
@Composable
fun KpiRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

/** A small card with an upper-case label, a value and a caption. */
@Composable
fun KpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    style: TileStyle = TileStyle.LIGHT,
    valueColor: Color? = null,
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
            .background(background)
            .then(if (style == TileStyle.LIGHT) Modifier.border(1.dp, colors.cardBorder, TileShape) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
    ) {
        Overline(label, color = secondary)
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            color = valueColor ?: foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
        caption?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = secondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

enum class Tone { NEUTRAL, INFO, SUCCESS, WARNING, DANGER }

/** Small rounded status label with a tinted background; overdue is solid terracotta. */
@Composable
fun StatusPill(text: String, tone: Tone, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val (background, foreground) = when (tone) {
        Tone.NEUTRAL -> colors.neutralBg to colors.neutralText
        Tone.INFO -> colors.infoBg to colors.infoText
        Tone.SUCCESS -> colors.successBg to colors.infoText
        Tone.WARNING -> colors.warningBg to colors.warningText
        Tone.DANGER -> colors.dangerSolid to colors.onDangerSolid
    }
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = foreground,
        maxLines = 1,
        modifier = modifier.clip(PillShape).background(background).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** The green call-to-action button. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
) {
    val colors = AppTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (danger) colors.dangerSolid else colors.inverseCard,
            contentColor = if (danger) colors.onDangerSolid else colors.onInverseCard,
            disabledContainerColor = colors.cardBorder,
            disabledContentColor = colors.faint,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 15.dp),
        modifier = modifier.heightIn(min = 50.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold), textAlign = TextAlign.Center)
    }
}

/** Warm white button with a border and green text. */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colors = AppTheme.colors
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        border = BorderStroke(1.dp, colors.fieldBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = colors.card,
            contentColor = colors.inverseCard,
            disabledContainerColor = colors.card,
            disabledContentColor = colors.faint,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 15.dp),
        modifier = modifier.heightIn(min = 50.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** Filter chips: the selected one is solid green, the others outlined. */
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
                    .clickable { onSelect(value) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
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
        Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { pills() }
    }
}

/** Options side by side in a recessed track, like "À vista | A prazo". */
@Composable
fun <T> SegmentedChoice(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AppTheme.colors
    Row(
        modifier.fillMaxWidth().clip(ButtonShape).background(colors.sunken).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) colors.inverseCard else Color.Transparent)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, color = if (isSelected) colors.onInverseCard else colors.ink)
            }
        }
    }
}

private enum class AvatarTone { PEACH, GREEN, AMBER }

/** Initials in a tinted circle; the tone follows the name so it stays the same everywhere. */
@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 40.dp, tone: Tone? = null) {
    val colors = AppTheme.colors
    val (background, foreground) = when (tone) {
        Tone.DANGER -> colors.peachBg to colors.peachText
        Tone.SUCCESS, Tone.INFO -> colors.successBg to colors.infoText
        Tone.WARNING -> colors.warningBg to colors.warningText
        Tone.NEUTRAL -> colors.neutralBg to colors.neutralText
        null -> when (AvatarTone.entries[Math.floorMod(name.hashCode(), AvatarTone.entries.size)]) {
            AvatarTone.PEACH -> colors.peachBg to colors.peachText
            AvatarTone.GREEN -> colors.successBg to colors.infoText
            AvatarTone.AMBER -> colors.warningBg to colors.warningText
        }
    }
    val initials = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        .let { parts -> (parts.firstOrNull()?.take(1).orEmpty() + (if (parts.size > 1) parts.last().take(1) else "")).uppercase() }
    Box(modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Text(
            initials,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = (size.value * 0.34f).sp),
            color = foreground,
        )
    }
}

/** Thin rounded progress bar on a warm track. */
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

/** A list row inside a Panel: leading content, title/subtitle, trailing content and an optional arrow. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    showArrow: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
        if (showArrow) {
            Icon(
                AppIcons.ChevronRight,
                contentDescription = null,
                tint = AppTheme.colors.muted,
                modifier = Modifier.padding(start = 6.dp).size(20.dp),
            )
        }
    }
}

/** Amount on the right of a row, with a status pill under it. */
@Composable
fun AmountWithPill(amount: String, pill: String?, tone: Tone, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(amount, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink, maxLines = 1)
        pill?.let { StatusPill(it, tone) }
    }
}

/** A tinted note with an icon, such as "Mudar o preço não altera compras já registradas." */
@Composable
fun NoteBox(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.INFO, icon: ImageVector = AppIcons.Info) {
    val colors = AppTheme.colors
    val (background, foreground) = when (tone) {
        Tone.WARNING -> colors.warningBg to colors.warningText
        Tone.DANGER -> colors.dangerBg to colors.peachText
        else -> colors.infoBg to colors.infoText
    }
    Row(
        modifier.fillMaxWidth().clip(SquareButtonShape).background(background).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(18.dp))
        Text(text, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = foreground)
    }
}

/**
 * Solid terracotta alert for customers who are late, meant to be impossible to miss.
 * Shows how many customers, how much and who.
 */
@Composable
fun OverdueAlert(
    customerCount: Int,
    total: Money,
    names: List<String>,
    modifier: Modifier = Modifier,
    actionLabel: String? = "Ver clientes atrasados",
    onClick: (() -> Unit)? = null,
) {
    val colors = AppTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .clip(HeroShape)
            .background(colors.dangerSolid)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(colors.onDangerSolid.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(AppIcons.Warning, contentDescription = null, tint = colors.onDangerSolid, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (customerCount == 1) "1 cliente com pagamento atrasado" else "$customerCount clientes com pagamento atrasado",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onDangerSolid,
                )
                Text(
                    names.take(3).joinToString() + if (names.size > 3) " e mais ${names.size - 3}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onDangerSolid.copy(alpha = 0.88f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            total.format(),
            style = AppTheme.type.heroAmount,
            color = colors.onDangerSolid,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text("em atraso", style = MaterialTheme.typography.bodySmall, color = colors.onDangerSolid.copy(alpha = 0.88f))
        if (actionLabel != null && onClick != null) {
            Row(
                Modifier
                    .padding(top = 14.dp)
                    .clip(PillShape)
                    .background(colors.onDangerSolid)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = colors.dangerSolid)
                Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.dangerSolid, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** A thin colored strip at the start of a row, to flag overdue customers in lists. */
@Composable
fun AccentStrip(color: Color, modifier: Modifier = Modifier) {
    Box(modifier.width(4.dp).height(40.dp).clip(PillShape).background(color))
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
    decreaseLabel: String = "Diminuir",
    increaseLabel: String = "Aumentar",
) {
    val colors = AppTheme.colors
    Row(
        modifier
            .clip(SquareButtonShape)
            .background(colors.canvas)
            .border(1.dp, colors.fieldBorder, SquareButtonShape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepperButton("−", decreaseLabel, canDecrease, onDecrease)
        Text(
            value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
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
            .clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            symbol,
            style = MaterialTheme.typography.titleLarge,
            color = if (enabled) AppTheme.colors.ink else AppTheme.colors.fieldBorder,
        )
    }
}
