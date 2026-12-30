package br.vendas.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.designsystem.R
import br.vendas.app.domain.Money
import br.vendas.app.ui.theme.AppTheme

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
    /**
     * A small tag on a line of its own under the row, lined up with the title, such as "Cadastro removido".
     * Under the whole row (not beside the name) so neither the name nor the tag is cut on a narrow phone.
     */
    tag: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    var leadingWidth by remember { mutableIntStateOf(0) }
    Column(
        modifier
            .fillMaxWidth()
            // A one-line row is 46dp from padding and text alone; tappable rows need 48dp.
            .heightIn(min = 48.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                Box(Modifier.onSizeChanged { leadingWidth = it.width }) { leading() }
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
        if (tag != null) {
            val indent = if (leading != null) with(LocalDensity.current) { leadingWidth.toDp() } + 12.dp else 0.dp
            Box(Modifier.padding(start = indent)) { tag() }
        }
    }
}

/** Amount on the right of a row, with an optional status pill under it. */
@Composable
fun AmountWithPill(amount: String, pill: String?, tone: Tone, modifier: Modifier = Modifier, amountColor: Color? = null, dot: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(amount, style = AppTheme.type.amount, color = amountColor ?: AppTheme.colors.ink, maxLines = 1)
        pill?.let { StatusPill(it, tone, dot = dot) }
    }
}

/** A tinted note with an icon. */
@Composable
fun NoteBox(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.INFO, icon: ImageVector = AppIcons.Info, title: String? = null) {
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
        if (title == null) {
            Text(text, style = AppTheme.type.message, color = foreground)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = foreground, modifier = Modifier.semantics { heading() })
                Text(text, style = AppTheme.type.message, color = foreground)
            }
        }
    }
}

/**
 * A failed action's message, under the form or list that caused it ("Sem conexão…", "Número já cadastrado…").
 * TalkBack reads it as soon as it appears, so a seller who cannot see the screen also hears why nothing saved.
 */
@Composable
fun ErrorText(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = AppTheme.type.message,
        color = AppTheme.colors.dangerText,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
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

/**
 * A light red strip over the Clientes list: a clock in a white circle, how many customers are late
 * and how much is past due, and an arrow; the whole strip opens the late customers.
 */
@Composable
fun OverdueStrip(customerCount: Int, total: Money, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(TileShape)
            .background(colors.dangerBg)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(colors.card), contentAlignment = Alignment.Center) {
            Icon(AppIcons.Clock, contentDescription = null, tint = colors.dangerText, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                pluralStringResource(R.plurals.customers_with_overdue, customerCount, customerCount),
                style = MaterialTheme.typography.titleSmall,
                color = colors.dangerText,
            )
            Text(stringResource(R.string.amount_past_due, total.format()), style = MaterialTheme.typography.bodySmall, color = colors.dangerText)
        }
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.dangerText, modifier = Modifier.size(20.dp))
    }
}

/**
 * A row of a settings menu: icon in a grey square, label (with an optional line under it) and,
 * when it opens something, an arrow. [tone] DANGER paints it red, NEUTRAL grey (for "Excluir conta").
 */
@Composable
fun MenuRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    tone: Tone? = null,
    showArrow: Boolean = false,
) {
    val colors = AppTheme.colors
    val color = when (tone) {
        Tone.DANGER -> colors.dangerText
        Tone.NEUTRAL -> colors.muted
        else -> colors.ink
    }
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tone = tone)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = color, style = MaterialTheme.typography.bodyLarge)
            supporting?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.muted) }
        }
        if (showArrow) Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.faint, modifier = Modifier.size(20.dp))
    }
}

/** Where a settings row's text starts: past the [IconTile] and its gap, for lines under a row. */
val MenuRowTextStart = 16.dp + 36.dp + 12.dp
