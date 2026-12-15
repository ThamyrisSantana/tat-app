package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.design.PillTabs
import br.vendas.app.ui.design.SearchField
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.Stepper
import br.vendas.app.ui.theme.AppTheme

private val periods = listOf(1 to "Hoje", 2 to "Semana", 3 to "Mês", 4 to "Ano", 5 to "Tudo")

@Composable
private fun Choices(fontScale: Float) = Specimen(fontScale) {
    StateLabel("PillTabs · rolando de lado")
    PillTabs(periods, selected = 3, onSelect = {})
    StateLabel("PillTabs · quebrando linha (wrap)")
    PillTabs(periods, selected = 1, onSelect = {}, wrap = true)
    StateLabel("SegmentedChoice")
    SegmentedChoice(listOf(true to "À vista", false to "A prazo"), selected = false, onSelect = {})
    StateLabel("Stepper · no meio, no mínimo, no máximo")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Stepper("3", onDecrease = {}, onIncrease = {})
        Stepper("1", onDecrease = {}, onIncrease = {}, canDecrease = false)
        Stepper("12", onDecrease = {}, onIncrease = {}, canIncrease = false)
    }
    StateLabel("Stepper · branco, sobre um cartão (Nova venda)")
    Stepper("3x", onDecrease = {}, onIncrease = {}, background = AppTheme.colors.card)
    StateLabel("SearchField · vazio e com texto")
    SearchField("", onQueryChange = {}, placeholder = "Buscar cliente")
    SearchField("Ana", onQueryChange = {}, placeholder = "Buscar cliente")
    StateLabel("SearchField · cinza, dentro de um painel (escolher cliente ou item)")
    SearchField("", onQueryChange = {}, placeholder = "Buscar por nome ou número", filled = true)
}

@Preview(name = "Escolhas e busca", group = CatalogGroup.CHOICES, widthDp = PREVIEW_WIDTH)
@Composable
fun ChoicesPreview() = Choices(fontScale = 1f)

@Preview(name = "Escolhas e busca · fonte 200%", group = CatalogGroup.CHOICES, widthDp = PREVIEW_WIDTH)
@Composable
fun ChoicesLargeFontPreview() = Choices(fontScale = LARGE_FONT)
