package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.ConfirmDialogCard
import br.vendas.app.ui.design.ConfirmSummary
import br.vendas.app.ui.design.FormField
import br.vendas.app.ui.design.MonthCalendar
import br.vendas.app.ui.design.PillTabs
import br.vendas.app.ui.design.SheetActions
import br.vendas.app.ui.design.SheetCard
import br.vendas.app.ui.theme.AppTheme
import java.time.LocalDate
import java.time.YearMonth

// Every modal is a panel from the bottom (AppSheet). The previews draw what it holds without its
// window (SheetCard, ConfirmDialogCard), so they sit in the page like any other component.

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
    StateLabel("ConfirmDialog · texto ao lado do ícone, com resumo")
    ConfirmDialogCard(
        title = "Descartar esta venda?",
        message = "Os itens e as informações que você adicionou serão perdidos.",
        confirmText = "Descartar",
        dismissText = "Continuar editando",
        onConfirm = {},
        onDismiss = {},
        icon = AppIcons.Trash,
        messageBesideIcon = true,
        summary = { ConfirmSummary("Lita · 1 item", "A prazo em 7x", "R$ 25,00", avatarName = "Lita") },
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
private fun FormSheet(fontScale: Float) = Specimen(fontScale) {
    StateLabel("AppSheet · SheetTitle + FormField + SheetActions")
    SheetCard(
        title = "Editar item",
        onClose = {},
        footer = { SheetActions("Cancelar", onDismiss = {}, confirmText = "Salvar", onConfirm = {}) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FormField("Nome", value = "Bloco de notas", onValueChange = {})
            FormField(
                "Preço",
                value = "25,00",
                onValueChange = {},
                prefix = "R$",
                hint = "Mudar o preço não altera vendas já registradas.",
            )
        }
    }
    StateLabel("Salvando (busy), sem o X")
    SheetCard(
        title = "Novo item",
        onClose = null,
        footer = { SheetActions("Cancelar", onDismiss = {}, confirmText = "Salvar", onConfirm = {}, busy = true) },
    ) {
        Text("O conteúdo do formulário fica aqui.", style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted)
    }
    StateLabel("FormField · com erro")
    FormField("Nome", value = "", onValueChange = {}, error = "Informe o nome.")
    StateLabel("FormField · leading (+55) e várias linhas com labelNote")
    FormField(
        "WhatsApp com DDD",
        value = "(21) 97777-6666",
        onValueChange = {},
        hint = "As cobranças vão para este número.",
        leading = { Text("+55", color = AppTheme.colors.muted) },
    )
    FormField(
        "Observações",
        labelNote = "(opcional)",
        value = "",
        onValueChange = {},
        placeholder = "Ex.: prefere receber lembrete à noite",
        minLines = 3,
    )
}

@Preview(name = "ConfirmDialog", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun ConfirmDialogPreview() = Confirmations(fontScale = 1f)

@Preview(name = "ConfirmDialog · fonte 200%", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun ConfirmDialogLargeFontPreview() = Confirmations(fontScale = LARGE_FONT)

@Preview(name = "Painel de formulário", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun FormDialogPreview() = FormSheet(fontScale = 1f)

@Preview(name = "Painel de formulário · fonte 200%", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun FormDialogLargeFontPreview() = FormSheet(fontScale = LARGE_FONT)

private val previewToday = LocalDate.of(2026, 12, 15)

@Composable
private fun DateSheet(fontScale: Float) = Specimen(fontScale) {
    StateLabel("AppSheet · calendário (subtitle, X redondo, botões pílula)")
    SheetCard(
        title = "Data da venda",
        subtitle = "Terça, 15 de dezembro de 2026",
        roundClose = true,
        onClose = {},
        footer = { SheetActions("Cancelar", onDismiss = {}, confirmText = "Usar hoje, 15/12", onConfirm = {}, pill = true) },
    ) {
        PillTabs(listOf(previewToday to "Hoje", previewToday.minusDays(1) to "Ontem"), selected = previewToday, onSelect = {})
        Spacer(Modifier.height(16.dp))
        MonthCalendar(
            month = YearMonth.from(previewToday),
            onMonthChange = {},
            selected = previewToday,
            onSelect = {},
            today = previewToday,
            monthTitle = { "Dezembro de 2026" },
            dayDescription = { it.toString() },
        )
    }
    StateLabel("MonthCalendar · outro dia escolhido (hoje com contorno)")
    MonthCalendar(
        month = YearMonth.from(previewToday),
        onMonthChange = {},
        selected = previewToday.minusDays(5),
        onSelect = {},
        today = previewToday,
        monthTitle = { "Dezembro de 2026" },
        dayDescription = { it.toString() },
    )
}

@Preview(name = "Painel de data", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun DateSheetPreview() = DateSheet(fontScale = 1f)

@Preview(name = "Painel de data · fonte 200%", group = CatalogGroup.DIALOGS, widthDp = PREVIEW_WIDTH)
@Composable
fun DateSheetLargeFontPreview() = DateSheet(fontScale = LARGE_FONT)
