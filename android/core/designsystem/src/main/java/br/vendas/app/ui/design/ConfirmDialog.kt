package br.vendas.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.ui.theme.AppTheme

/**
 * Asks before doing something that is hard to undo ("Remover pagamento?", "Cancelar compra?"),
 * in a panel from the bottom ([AppSheet]): an icon in a tinted circle beside the question, what
 * will happen, and the two choices side by side, the action on the right.
 *
 * With [messageBesideIcon] it follows the owner's "Descartar esta venda?" design of 2026-12-15:
 * the message sits under the question, both beside the icon, with no X (back, swiping down and
 * tapping outside still close it), an optional [summary] of what will be lost below, and two
 * buttons of the same width.
 */
@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    icon: ImageVector = AppIcons.Warning,
    /** Red, for actions that remove or cancel something. */
    danger: Boolean = true,
    /** While the action runs: both buttons are disabled and the sheet stays open. */
    busy: Boolean = false,
    error: String? = null,
    messageBesideIcon: Boolean = false,
    /** Drawn under the message, such as [ConfirmSummary]. */
    summary: (@Composable () -> Unit)? = null,
) {
    val footer = @Composable {
        SheetActions(dismissText, onDismiss, confirmText, onConfirm, busy = busy, danger = danger, evenSplit = messageBesideIcon)
    }
    if (messageBesideIcon) {
        AppSheet(
            title = title,
            onDismiss = onDismiss,
            dismissible = !busy,
            header = { IconHeader(title, message, icon, danger) },
            footer = footer,
        ) {
            SummaryAndError(summary, error)
        }
    } else {
        AppSheet(
            title = title,
            onDismiss = onDismiss,
            dismissible = !busy,
            leading = { IconBadge(icon, if (danger) Tone.DANGER else Tone.INFO, size = 44.dp) },
            footer = footer,
        ) {
            ConfirmBody(message, error)
            summary?.let {
                Spacer(Modifier.height(16.dp))
                it()
            }
        }
    }
}

@Composable
private fun ConfirmBody(message: String, error: String?) {
    Text(message, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted)
    error?.let {
        Spacer(Modifier.height(12.dp))
        Text(it, style = AppTheme.type.message, color = AppTheme.colors.dangerText)
    }
}

/** The icon on the left, the question and under it the message on the right. */
@Composable
private fun IconHeader(title: String, message: String, icon: ImageVector, danger: Boolean) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.Top) {
        IconBadge(icon, if (danger) Tone.DANGER else Tone.INFO, size = 48.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = sheetTitleStyle(), color = AppTheme.colors.ink, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted)
        }
    }
}

@Composable
private fun SummaryAndError(summary: (@Composable () -> Unit)?, error: String?) {
    summary?.invoke()
    error?.let {
        Spacer(Modifier.height(12.dp))
        Text(it, style = AppTheme.type.message, color = AppTheme.colors.dangerText)
    }
}

/**
 * What a confirmation would lose, in a grey rounded strip: initials, a bold line ("Lita · 1
 * item"), a grey line under it ("A prazo em 7x") and the amount on the right.
 */
@Composable
fun ConfirmSummary(title: String, subtitle: String?, amount: String, avatarName: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AppTheme.colors.sunken)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (avatarName != null) {
            Avatar(avatarName, size = 40.dp)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted) }
        }
        Spacer(Modifier.width(12.dp))
        Text(amount, style = AppTheme.type.amountStrong.copy(fontSize = 16.sp, lineHeight = 22.sp), color = AppTheme.colors.ink)
    }
}

/**
 * What [ConfirmDialog] draws, without the sheet's window, so previews and the component catalog
 * can draw it in place.
 */
@Composable
internal fun ConfirmDialogCard(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    icon: ImageVector = AppIcons.Warning,
    danger: Boolean = true,
    busy: Boolean = false,
    error: String? = null,
    messageBesideIcon: Boolean = false,
    summary: (@Composable () -> Unit)? = null,
) {
    val footer = @Composable {
        SheetActions(dismissText, onDismiss, confirmText, onConfirm, busy = busy, danger = danger, evenSplit = messageBesideIcon)
    }
    if (messageBesideIcon) {
        SheetCard(title = title, onClose = null, header = { IconHeader(title, message, icon, danger) }, footer = footer) {
            SummaryAndError(summary, error)
        }
    } else {
        SheetCard(
            title = title,
            onClose = if (busy) null else onDismiss,
            leading = { IconBadge(icon, if (danger) Tone.DANGER else Tone.INFO, size = 44.dp) },
            footer = footer,
        ) {
            ConfirmBody(message, error)
            summary?.let {
                Spacer(Modifier.height(16.dp))
                it()
            }
        }
    }
}

/** A sheet as [AppSheet] draws it, without its window: for previews and the component catalog. */
@Composable
fun SheetCard(
    title: String,
    onClose: (() -> Unit)?,
    leading: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    roundClose: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SheetShape)
            .background(AppTheme.colors.card)
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
    ) {
        if (header != null) {
            header()
        } else {
            SheetTitle(title, onClose = onClose, leading = leading, subtitle = subtitle, roundClose = roundClose)
        }
        Column(Modifier.padding(top = 16.dp), content = content)
        if (footer != null) {
            Spacer(Modifier.height(20.dp))
            footer()
        }
    }
}
