package br.vendas.app.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme

/**
 * A panel that slides up from the bottom to pick something (a customer, a product) or create it
 * on the spot, or to edit a catalog item: the bold title with an X in a grey rounded square, the
 * [content], and an optional [footer] of buttons (on the right, or across when they take a weight).
 * It opens fully and stays above the keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerSheet(
    title: String,
    onDismiss: () -> Unit,
    /** False while saving: the X goes away and swiping or tapping outside does nothing. */
    dismissible: Boolean = true,
    footer: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val canDismiss by rememberUpdatedState(dismissible)
    ModalBottomSheet(
        onDismissRequest = { if (dismissible) onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { canDismiss || it != SheetValue.Hidden }),
        containerColor = AppTheme.colors.card,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        ) {
            SheetTitle(title, onClose = if (dismissible) onDismiss else null)
            Column(Modifier.padding(top = 12.dp), content = content)
            if (footer != null) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    content = footer,
                )
            }
        }
    }
}

/** The sheet's bold title, with the X in a grey rounded square on the right ([onClose] null hides it, while saving). */
@Composable
private fun SheetTitle(text: String, onClose: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = AppTheme.type.screenTitle,
            color = AppTheme.colors.ink,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (onClose != null) {
            IconActionButton(
                AppIcons.Close,
                stringResource(R.string.action_close),
                onClose,
                modifier = Modifier.offset(x = 4.dp),
                background = AppTheme.colors.sunken,
            )
        }
    }
}
