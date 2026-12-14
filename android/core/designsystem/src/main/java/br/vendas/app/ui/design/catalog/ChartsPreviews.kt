package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.ui.design.Bar
import br.vendas.app.ui.design.BarChart
import br.vendas.app.ui.design.DonutChart
import br.vendas.app.ui.design.Legend
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.RankedBar
import br.vendas.app.ui.design.Slice
import br.vendas.app.ui.theme.AppTheme

private val months = listOf("jul" to 120_000L, "ago" to 95_000L, "set" to 180_000L, "out" to 0L, "nov" to 210_000L, "dez" to 160_000L)

@Composable
private fun Charts(fontScale: Float) = Specimen(fontScale) {
    StateLabel("BarChart · o mês atual em destaque, um mês sem vendas")
    Panel {
        BarChart(
            bars = months.mapIndexed { index, (label, cents) ->
                Bar(label, cents, "${cents / 100_000}k", highlighted = index == months.lastIndex)
            },
            onBarClick = {},
        )
    }
    StateLabel("DonutChart + Legend")
    Panel {
        val colors = AppTheme.colors
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            DonutChart(
                slices = listOf(Slice("A prazo", 70, colors.inverseCard), Slice("À vista", 30, colors.gold)),
                centerValue = "R$ 3,2 mil",
                centerLabel = "no mês",
                size = 130.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Legend(colors.inverseCard, "A prazo · 70%", "R$ 2.240,00")
                Legend(colors.gold, "À vista · 30%", "R$ 960,00")
            }
        }
    }
    StateLabel("RankedBar")
    Panel {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            RankedBar(1, "Kit de maquiagem", "14 vendidos", "R$ 840,00", 1f)
            RankedBar(2, "Perfume 100 ml", "6 vendidos", "R$ 540,00", 0.64f)
            RankedBar(3, "Escova de cabelo", "9 vendidos", "R$ 180,00", 0.21f)
        }
    }
}

@Preview(name = "Gráficos", group = CatalogGroup.CHARTS, widthDp = PREVIEW_WIDTH)
@Composable
fun ChartsPreview() = Charts(fontScale = 1f)

@Preview(name = "Gráficos · fonte 200%", group = CatalogGroup.CHARTS, widthDp = PREVIEW_WIDTH)
@Composable
fun ChartsLargeFontPreview() = Charts(fontScale = LARGE_FONT)
