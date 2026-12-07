package br.vendas.app.ui.design

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme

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
