package br.vendas.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.vendas.app.ui.theme.AppTheme

/**
 * Asks before doing something that is hard to undo ("Remover pagamento?", "Cancelar compra?").
 * The app's own card: an icon in a tinted circle, the question, what will happen, and the two
 * choices as full-width pill buttons, the action on top.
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
    /** While the action runs: both buttons are disabled and the dialog stays open. */
    busy: Boolean = false,
    error: String? = null,
) {
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !busy, dismissOnClickOutside = !busy),
    ) {
        ConfirmDialogCard(title, message, confirmText, dismissText, onConfirm, onDismiss, icon, danger, busy, error)
    }
}

/**
 * The card inside [ConfirmDialog], without the dialog window, so previews and the component
 * catalog can draw it in place.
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
    val colors = AppTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconBadge(icon, if (danger) Tone.DANGER else Tone.INFO)
        Spacer(Modifier.height(16.dp))
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.muted, textAlign = TextAlign.Center)
        error?.let {
            Spacer(Modifier.height(12.dp))
            Text(
                it,
                style = AppTheme.type.message,
                color = colors.dangerText,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PrimaryButton(
                text = confirmText,
                onClick = onConfirm,
                enabled = !busy,
                danger = danger,
                modifier = Modifier.fillMaxWidth(),
            )
            DialogDismissButton(
                text = dismissText,
                onClick = onDismiss,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
        }
    }
}
