package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.HeaderAddButton
import br.vendas.app.ui.design.IconAction
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.TextLink

@Composable
private fun Buttons(fontScale: Float) = Specimen(fontScale) {
    StateLabel("PrimaryButton")
    PrimaryButton("Registrar pagamento", onClick = {}, modifier = Modifier.fillMaxWidth(), icon = AppIcons.Cash)
    PrimaryButton("Enviar comprovante", onClick = {}, modifier = Modifier.fillMaxWidth(), dark = true)
    PrimaryButton("Apagar venda", onClick = {}, modifier = Modifier.fillMaxWidth(), danger = true, icon = AppIcons.Trash)
    PrimaryButton("Salvar", onClick = {}, modifier = Modifier.fillMaxWidth(), enabled = false)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton("Cobrar", onClick = {}, compact = true)
        PrimaryButton("Cobrar", onClick = {}, compact = true, enabled = false)
        PrimaryButton("Cobrar", onClick = {}, compact = true, loading = true)
    }
    StateLabel("PrimaryButton · carregando e concluído")
    PrimaryButton("Salvar venda", onClick = {}, modifier = Modifier.fillMaxWidth(), dark = true, loading = true)
    PrimaryButton("Salvar", onClick = {}, modifier = Modifier.fillMaxWidth(), loading = true)
    PrimaryButton("Registrar R$ 50,00", onClick = {}, modifier = Modifier.fillMaxWidth(), dark = true, doneText = "Pagamento registrado", celebrate = true)
    PrimaryButton("Salvar venda", onClick = {}, modifier = Modifier.fillMaxWidth(), doneText = "Venda salva")
    StateLabel("SecondaryButton")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton("Compartilhar", onClick = {}, icon = AppIcons.Share)
        SecondaryButton("Editar", onClick = {}, icon = AppIcons.Edit, enabled = false)
    }
    StateLabel("HeaderAddButton, CircleIconButton, IconAction, TextLink")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        HeaderAddButton("Cliente", description = "Cadastrar cliente", onClick = {})
        CircleIconButton(AppIcons.Edit, contentDescription = "Editar", onClick = {})
        IconAction(AppIcons.Search, contentDescription = "Buscar", onClick = {})
    }
    TextLink("Ver todas", onClick = {})
}

@Preview(name = "Botões", group = CatalogGroup.BUTTONS, widthDp = PREVIEW_WIDTH)
@Composable
fun ButtonsPreview() = Buttons(fontScale = 1f)

@Preview(name = "Botões · fonte 200%", group = CatalogGroup.BUTTONS, widthDp = PREVIEW_WIDTH)
@Composable
fun ButtonsLargeFontPreview() = Buttons(fontScale = LARGE_FONT)
