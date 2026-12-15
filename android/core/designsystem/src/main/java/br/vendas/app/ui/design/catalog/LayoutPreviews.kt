package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.HeaderAddButton
import br.vendas.app.ui.design.Overline
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.design.TextLink

@Composable
private fun Headers(fontScale: Float) = Specimen(fontScale) {
    StateLabel("ScreenHeader · tela principal")
    ScreenHeader("Clientes", subtitle = "24") {
        HeaderAddButton("Cliente", description = "Cadastrar cliente", onClick = {})
    }
    StateLabel("ScreenHeader · página aberta de outra (voltar)")
    ScreenHeader("Detalhes da venda", subtitle = "Ana Souza", onBack = {}) {
        CircleIconButton(AppIcons.Edit, contentDescription = "Editar", onClick = {})
    }
    StateLabel("SectionHeader · com legenda e ação")
    SectionHeader("Parcelas atrasadas", subtitle = "3 clientes", action = { TextLink("Ver todas", onClick = {}) })
    StateLabel("Overline")
    Overline("Total devido")
    StateLabel("BrandLogo")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        BrandLogo(height = 32.dp)
        BrandLogo(height = 56.dp)
    }
}

@Preview(name = "Cabeçalhos e marca", group = CatalogGroup.LAYOUT, widthDp = PREVIEW_WIDTH)
@Composable
fun HeadersPreview() = Headers(fontScale = 1f)

@Preview(name = "Cabeçalhos e marca · fonte 200%", group = CatalogGroup.LAYOUT, widthDp = PREVIEW_WIDTH)
@Composable
fun HeadersLargeFontPreview() = Headers(fontScale = LARGE_FONT)
