package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.design.AmountWithPill
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.ListRow
import br.vendas.app.ui.design.MenuRow
import br.vendas.app.ui.design.NoteBox
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.ProgressLine
import br.vendas.app.ui.design.RowDivider
<<<<<<< HEAD
import br.vendas.app.ui.design.StatusPill
=======
import br.vendas.app.ui.design.Toast
>>>>>>> origin/release/v0.13.3
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme

@Composable
private fun Rows(fontScale: Float) = Specimen(fontScale) {
    StateLabel("ListRow + Avatar + AmountWithPill")
    Panel(contentPadding = PaddingValues(0.dp)) {
        ListRow(
            "Ana Souza",
            subtitle = "2 parcelas em aberto",
            leading = { Avatar("Ana Souza") },
            trailing = { AmountWithPill("R$ 120,00", "Em aberto", Tone.INFO) },
            onClick = {},
        )
        RowDivider()
        ListRow(
            "Bruno Lima",
            subtitle = "Atrasada há 5 dias",
            subtitleColor = AppTheme.colors.dangerText,
            leading = { Avatar("Bruno Lima", tone = Tone.DANGER) },
            trailing = { AmountWithPill("R$ 80,00", "Atrasada", Tone.DANGER, amountColor = AppTheme.colors.dangerText) },
            onClick = {},
        )
        RowDivider()
        ListRow(
            "Carla Dias",
            subtitle = "Tudo pago",
            leading = { Avatar("Carla Dias", tone = Tone.NEUTRAL) },
            showArrow = true,
            onClick = {},
        )
        RowDivider()
        ListRow(
            "Fernanda Albuquerque Siqueira",
            subtitle = "Atrasada há 12 dias",
            subtitleColor = AppTheme.colors.dangerText,
            leading = { Avatar("Fernanda Albuquerque Siqueira", tone = Tone.DANGER) },
            tag = { StatusPill("Cadastro removido", Tone.WARNING, icon = AppIcons.PersonRemoved) },
            trailing = { AmountWithPill("R$ 60,00", "Atrasada", Tone.DANGER) },
            onClick = {},
        )
    }
    StateLabel("Avatar · cada tom")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Avatar("Ana Souza")
        Avatar("Bruno Lima", tone = Tone.DANGER)
        Avatar("Carla Dias", tone = Tone.SUCCESS)
        Avatar("Davi Rocha", tone = Tone.WARNING)
        Avatar("Eva", tone = Tone.NEUTRAL)
    }
    StateLabel("MenuRow · normal, NEUTRAL, DANGER")
    Panel(contentPadding = PaddingValues(0.dp)) {
        MenuRow(AppIcons.Bell, "Lembrete diário", onClick = {}, supporting = "Todo dia às 9h", showArrow = true)
        RowDivider()
        MenuRow(AppIcons.SignOut, "Sair", onClick = {}, tone = Tone.NEUTRAL)
        RowDivider()
        MenuRow(AppIcons.Trash, "Excluir conta", onClick = {}, tone = Tone.DANGER)
    }
}

@Composable
private fun Notices(fontScale: Float) = Specimen(fontScale) {
    StateLabel("NoteBox · INFO, WARNING, DANGER")
    NoteBox("O comprovante vai pelo WhatsApp do cliente.")
    NoteBox("Sem internet: a venda fica guardada e é enviada depois.", tone = Tone.WARNING, icon = AppIcons.WifiOff)
    NoteBox("Esta venda tem pagamentos e não pode ser apagada.", tone = Tone.DANGER, icon = AppIcons.Warning)
    NoteBox(
        "Continua na lista até quitar o que está em aberto. Não aceita novas vendas.",
        tone = Tone.WARNING,
        icon = AppIcons.PersonRemoved,
        title = "Cadastro removido",
    )
    StateLabel("ErrorText")
    ErrorText("Não deu para salvar. Confira a internet e tente de novo.")
    StateLabel("ProgressLine · 0%, 40%, 100%")
    ProgressLine(0f)
    ProgressLine(0.4f)
    ProgressLine(1f, color = AppTheme.colors.successSolid)
    StateLabel("Toast · só a mensagem, com Desfazer, texto longo")
    Toast("Venda salva", onClose = {})
    Toast("Pagamento registrado", onClose = {}, actionLabel = "Desfazer")
    Toast("Sem internet: a venda fica guardada e é enviada quando a conexão voltar.", onClose = {})
}

@Preview(name = "Linhas de lista", group = CatalogGroup.LISTS, widthDp = PREVIEW_WIDTH)
@Composable
fun RowsPreview() = Rows(fontScale = 1f)

@Preview(name = "Linhas de lista · fonte 200%", group = CatalogGroup.LISTS, widthDp = PREVIEW_WIDTH)
@Composable
fun RowsLargeFontPreview() = Rows(fontScale = LARGE_FONT)

@Preview(name = "Avisos e progresso", group = CatalogGroup.LISTS, widthDp = PREVIEW_WIDTH)
@Composable
fun NoticesPreview() = Notices(fontScale = 1f)

@Preview(name = "Avisos e progresso · fonte 200%", group = CatalogGroup.LISTS, widthDp = PREVIEW_WIDTH)
@Composable
fun NoticesLargeFontPreview() = Notices(fontScale = LARGE_FONT)
