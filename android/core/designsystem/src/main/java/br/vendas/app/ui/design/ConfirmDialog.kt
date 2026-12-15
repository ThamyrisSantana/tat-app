package br.vendas.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.theme.AppTheme

/**
 * Asks before doing something that is hard to undo ("Remover pagamento?", "Cancelar compra?"),
 * in a panel from the bottom ([AppSheet]): an icon in a tinted circle beside the question, what
 * will happen, and the two choices side by side, the action on the right.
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
) {
    AppSheet(
        title = title,
        onDismiss = onDismiss,
        dismissible = !busy,
        leading = { IconBadge(icon, if (danger) Tone.DANGER else Tone.INFO, size = 44.dp) },
        footer = { SheetActions(dismissText, onDismiss, confirmText, onConfirm, busy = busy, danger = danger) },
    ) {
        ConfirmBody(message, error)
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
) {
    SheetCard(
        title = title,
        onClose = if (busy) null else onDismiss,
        leading = { IconBadge(icon, if (danger) Tone.DANGER else Tone.INFO, size = 44.dp) },
        footer = { SheetActions(dismissText, onDismiss, confirmText, onConfirm, busy = busy, danger = danger) },
    ) {
        ConfirmBody(message, error)
    }
}

/** A sheet as [AppSheet] draws it, without its window: for previews and the component catalog. */
@Composable
fun SheetCard(
    title: String,
    onClose: (() -> Unit)?,
    leading: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SheetShape)
            .background(AppTheme.colors.card)
            .padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 16.dp),
    ) {
        SheetTitle(title, onClose = onClose, leading = leading)
        Column(Modifier.padding(top = 16.dp), content = content)
        if (footer != null) {
            Spacer(Modifier.height(20.dp))
            footer()
        }
    }
}
