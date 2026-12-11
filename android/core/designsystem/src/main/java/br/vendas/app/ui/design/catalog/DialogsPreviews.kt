package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.ConfirmDialogCard
import br.vendas.app.ui.design.DialogConfirmButton
import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.design.DialogTitle
import br.vendas.app.ui.theme.AppTheme

// The dialogs are drawn without their window (ConfirmDialogCard), so they sit in the page
// like any other component instead of covering the catalog.

@Composable
private fun Confirmations(fontScale: Float) = Specimen(fontScale) {
    StateLabel("ConfirmDialog · ação que apaga (danger)")
    ConfirmDialogCard(
        title = "Apagar esta venda?",
        message = "As parcelas somem e o valor sai dos relatórios.",
        confirmText = "Apagar venda",
        dismissText = "Voltar",
        onConfirm = {},
        onDismiss = {},
        icon = AppIcons.Trash,
    )
    StateLabel("ConfirmDialog · neutro, ocupado e com erro")
    ConfirmDialogCard(
        title = "Sair da conta?",
        message = "Os dados ficam guardados e voltam quando você entrar de novo.",
        confirmText = "Sair",
        dismissText = "Voltar",
        onConfirm = {},
        onDismiss = {},
        icon = AppIcons.SignOut,
        danger = false,
        busy = true,
        error = "Sem internet. Tente de novo em instantes.",
    )
}

@Composable
private fun FormDialog(fontScale: Float) = Specimen(fontScale) {
    StateLabel("DialogTitle + DialogConfirmButton + DialogDismissButton")
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AppTheme.colors.card).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ProvideTextStyle(MaterialTheme.typography.titleLarge.copy(color = AppTheme.colors.ink)) {
            DialogTitle("Novo produto", onClose = {})
        }
        Text("O conteúdo do formulário fica aqui.", style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DialogDismissButton("Cancelar", onClick = {})
            DialogConfirmButton("Salvar", onClick = {})
        }
        StateLabel("Salvando (busy) e ação que apaga (danger)")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DialogConfirmButton("Salvando", onClick = {}, busy = true)
            DialogConfirmButton("Remover", onClick = {}, danger = true)
        }
    }
}

@Preview(name = "ConfirmDialog", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun ConfirmDialogPreview() = Confirmations(fontScale = 1f)

@Preview(name = "ConfirmDialog · fonte 200%", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun ConfirmDialogLargeFontPreview() = Confirmations(fontScale = LARGE_FONT)

@Preview(name = "Diálogo de formulário", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun FormDialogPreview() = FormDialog(fontScale = 1f)

@Preview(name = "Diálogo de formulário · fonte 200%", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun FormDialogLargeFontPreview() = FormDialog(fontScale = LARGE_FONT)
