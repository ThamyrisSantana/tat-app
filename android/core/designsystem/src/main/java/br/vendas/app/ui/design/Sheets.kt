package br.vendas.app.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme

/**
 * Every modal of the app (forms, pickers, confirmations, the calendar) is a panel that slides up
 * from the bottom over the screen, after the owner's reference of 2026-12-14: the drag handle, the
 * bold title with an X in a grey rounded square, the [content], and an optional [footer] (usually
 * [SheetActions]). It opens fully, scrolls when it is taller than the screen and stays above the
 * keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSheet(
    title: String,
    onDismiss: () -> Unit,
    /** False while saving: the X goes away and swiping, back or tapping outside do nothing. */
    dismissible: Boolean = true,
    /** Drawn before the title, on its left ([ConfirmDialog]'s icon). */
    leading: (@Composable () -> Unit)? = null,
    /**
     * Drawn instead of the title row, without the X (back, swiping down and tapping outside still
     * close it): [ConfirmDialog] with the message under the title.
     */
    header: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null,
    /** A grey line under the title (the calendar's chosen date). */
    subtitle: String? = null,
    /** The X in a grey circle instead of a rounded square (the calendar, after the owner's design). */
    roundClose: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val canDismiss by rememberUpdatedState(dismissible)
    ModalBottomSheet(
        onDismissRequest = { if (canDismiss) onDismiss() },
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { canDismiss || it != SheetValue.Hidden },
        ),
        shape = SheetShape,
        containerColor = AppTheme.colors.card,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        ) {
            if (header != null) {
                header()
            } else {
                SheetTitle(title, onClose = if (dismissible) onDismiss else null, leading = leading, subtitle = subtitle, roundClose = roundClose)
            }
            Column(Modifier.padding(top = 16.dp), content = content)
            if (footer != null) {
                Box(Modifier.fillMaxWidth().padding(top = 20.dp)) { footer() }
            }
        }
    }
}

/**
 * The sheet's bold title, with the X in a grey rounded square on the right ([onClose] null hides
 * it, while saving), or in a grey circle with [roundClose]; [subtitle] is a grey line under the
 * title. Public so the component catalog can draw a sheet without its window.
 */
@Composable
fun SheetTitle(
    text: String,
    onClose: (() -> Unit)?,
    leading: (@Composable () -> Unit)? = null,
    subtitle: String? = null,
    roundClose: Boolean = false,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                text,
                style = sheetTitleStyle(),
                color = AppTheme.colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = AppTheme.colors.muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (onClose != null) {
            Spacer(Modifier.width(8.dp))
            SheetCloseButton(
                AppIcons.Close,
                stringResource(R.string.action_close),
                onClose,
                shape = if (roundClose) CircleShape else SheetButtonShape,
            )
        }
    }
}

/** The sheet title is a little smaller than a screen's (22 instead of 24). */
private const val SHEET_TITLE_SCALE = 0.92f

@Composable
internal fun sheetTitleStyle() = AppTheme.type.screenTitle.copy(fontSize = AppTheme.type.screenTitle.fontSize * SHEET_TITLE_SCALE)

/** The X: a 44dp grey rounded square (or circle) inside a 48dp touch target. */
@Composable
private fun SheetCloseButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, shape: Shape) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Box(
            Modifier.size(44.dp).clip(shape).background(AppTheme.colors.sunken),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = contentDescription, tint = AppTheme.colors.ink, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * The buttons at the bottom of a sheet: the way out outlined on the left ("Cancelar", "Voltar")
 * and the action on the right, twice as wide unless [evenSplit], deep navy like the navigation
 * bar ([danger] makes it red). With large text they stack, the action on top, so neither label gets cut.
 */
@Composable
fun SheetActions(
    dismissText: String,
    onDismiss: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    /** While the action runs: the action shows its loading dots and the way out is off. */
    busy: Boolean = false,
    danger: Boolean = false,
    doneText: String? = null,
    celebrate: Boolean = false,
    /** Both buttons the same width, for a long way out ("Continuar editando"). */
    evenSplit: Boolean = false,
    /** Pill-shaped buttons instead of the 14dp corners (the calendar, after the owner's design). */
    pill: Boolean = false,
) {
    val shape = if (pill) PillShape else SheetButtonShape
    val stacked = LocalDensity.current.fontScale > STACK_FROM_FONT_SCALE
    val confirm = @Composable { modifier: Modifier ->
        PrimaryButton(
            confirmText,
            onClick = onConfirm,
            enabled = confirmEnabled,
            loading = busy,
            danger = danger,
            dark = !danger,
            doneText = doneText,
            celebrate = celebrate,
            shape = shape,
            modifier = modifier,
        )
    }
    val dismiss = @Composable { modifier: Modifier ->
        SecondaryButton(
            dismissText,
            onClick = onDismiss,
            enabled = !busy && doneText == null,
            outlined = true,
            shape = shape,
            modifier = modifier.heightIn(min = 52.dp),
        )
    }
    if (stacked) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            confirm(Modifier.fillMaxWidth())
            dismiss(Modifier.fillMaxWidth())
        }
    } else {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            dismiss(Modifier.weight(1f))
            confirm(Modifier.weight(if (evenSplit) 1f else 2f))
        }
    }
}

/** From this text size the sheet's buttons stack instead of sharing a row. */
private const val STACK_FROM_FONT_SCALE = 1.3f
