package br.vendas.app.ui.design

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme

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
    /** A short number in a grey pill beside a top-level title ("Clientes 7"). */
    count: String? = null,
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
                count?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.neutralText,
                        maxLines = 1,
                        modifier = Modifier.padding(bottom = 4.dp).clip(PillShape).background(colors.neutralBg).padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }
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

/**
 * The arcs in violet and orange, large and translucent, cut by the top-right corner of a navy card
 * (the "Resumo do dia" look). Put it first inside the card's Box: it fills the card without
 * changing its size.
 */
@Composable
fun BoxScope.BrandColorWatermark(modifier: Modifier = Modifier, size: Dp = 200.dp, alpha: Float = 0.32f) {
    Box(modifier.matchParentSize()) {
        Image(
            painterResource(R.drawable.tat_symbol_arcs),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .wrapContentSize(Alignment.TopEnd, unbounded = true)
                .offset(x = size * 0.45f, y = -size * 0.34f)
                .size(size)
                .alpha(alpha),
        )
    }
}

/** A round white icon button (back, edit, settings), 48dp so a thumb hits it easily. */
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
            .size(48.dp)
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

/**
 * A grey upper-case label over a group of cards or fields ("ITENS", "SEU NEGÓCIO", "CONTA").
 * Read as a heading, so TalkBack can jump from group to group.
 */
@Composable
fun GroupTitle(text: String, modifier: Modifier = Modifier) {
    val locale = LocalLocale.current.platformLocale
    Text(
        text.uppercase(locale),
        style = AppTheme.type.overline.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.06.em),
        color = AppTheme.colors.muted,
        modifier = modifier.semantics { heading() },
    )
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
