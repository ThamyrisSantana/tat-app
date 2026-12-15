package br.vendas.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme

/** Test tag of the [Toast], so UI tests can find its X among other "Fechar" buttons. */
const val TOAST_TAG = "toast"

/**
 * The app's message at the top of the screen ("Venda salva", "Pagamento registrado"): a navy bar
 * with white text and a close (X) at the end, so the message can be put away without waiting for
 * it to go by itself. It sits at the top so it never covers the buttons at the bottom of a screen
 * (a save button's loading state, the payment celebration). The navy is slightly see-through
 * ([TOAST_ALPHA]), so the bar feels lighter over the screen; white text keeps over 12:1 contrast
 * even over a white card.
 */
@Composable
fun Toast(message: String, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    Row(
        modifier
            .testTag(TOAST_TAG)
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .shadow(8.dp, ToastShape)
            .clip(ToastShape)
            .background(colors.snackbar.copy(alpha = TOAST_ALPHA))
            .padding(start = 18.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            message,
            modifier = Modifier.weight(1f).padding(vertical = 14.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSnackbar,
        )
        IconButton(onClick = onClose) {
            Icon(
                AppIcons.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = colors.onSnackbar,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** How opaque the toast's navy is: 90%, a touch of what is behind shows through. */
private const val TOAST_ALPHA = 0.9f

/** [Toast] for a message shown through a `SnackbarHost`: the X dismisses it. */
@Composable
fun Toast(data: SnackbarData, modifier: Modifier = Modifier) {
    Toast(message = data.visuals.message, onClose = data::dismiss, modifier = modifier)
}
