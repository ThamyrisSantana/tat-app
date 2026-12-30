package br.vendas.app.ui.design.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.domain.Money
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.HeroFigure
import br.vendas.app.ui.design.HeroStat
import br.vendas.app.ui.design.HeroStyle
import br.vendas.app.ui.design.KpiRow
import br.vendas.app.ui.design.KpiTile
import br.vendas.app.ui.design.OverdueAlert
import br.vendas.app.ui.design.OverdueStrip
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.StatusPill
import br.vendas.app.ui.design.TileStyle
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme

@Composable
private fun HeroCards(fontScale: Float) = Specimen(fontScale) {
    StateLabel("HeroCard · VIOLET, com ação e progresso")
    HeroCard(
        label = "A receber este mês",
        amount = "R$ 2.480,00",
        caption = "12 parcelas de 7 clientes",
        actionLabel = "Ver tudo",
        onAction = {},
        progress = 0.62f,
        progressCaption = "62% já recebido",
    )
    StateLabel("HeroCard · NAVY, com números lado a lado")
    HeroCard(label = "Total a receber", amount = "R$ 12.345,67", style = HeroStyle.NAVY) {
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            HeroFigure("Atrasado", "R$ 540,00")
            HeroFigure("Esta semana", "R$ 820,00")
        }
    }
    StateLabel("HeroCard · NAVY_CIRCLES + HeroStat")
    HeroCard(label = "Total a receber", amount = "R$ 625,00", actionLabel = "Relatório", actionIcon = AppIcons.BarChart, onAction = {}, style = HeroStyle.NAVY_CIRCLES) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HeroStat("Em atraso", "R$ 102,50", AppTheme.colors.gold, Modifier.weight(1f), caption = "3 parcelas", onClick = {})
            HeroStat("Em 7 dias", "R$ 42,50", AppTheme.colors.onInverseCard, Modifier.weight(1f), caption = "1 parcela", onClick = {})
            HeroStat("Depois", "R$ 480,00", AppTheme.colors.onDarkCardMuted, Modifier.weight(1f), caption = "a vencer", onClick = {})
        }
    }
}

@Composable
private fun Tiles(fontScale: Float) = Specimen(fontScale) {
    StateLabel("KpiRow + KpiTile · LIGHT, DARK, DANGER")
    KpiRow {
        KpiTile("Recebido hoje", "R$ 180,00", Modifier.weight(1f), caption = "3 pagamentos", icon = AppIcons.Cash)
        KpiTile("Vendas no mês", "R$ 3.200,00", Modifier.weight(1f), style = TileStyle.DARK, caption = "18 vendas")
    }
    KpiRow {
        KpiTile("Atrasado", "R$ 540,00", Modifier.weight(1f), style = TileStyle.DANGER, caption = "2 clientes")
        KpiTile("Um valor bem longo", "R$ 1.234.567,89", Modifier.weight(1f), caption = "encolhe para caber")
    }
    StateLabel("StatusPill · cada tom")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusPill("Paga", Tone.SUCCESS)
        StatusPill("Vence hoje", Tone.WARNING)
        StatusPill("Atrasada", Tone.DANGER)
        StatusPill("Em aberto", Tone.INFO)
        StatusPill("Cancelada", Tone.NEUTRAL)
        StatusPill("Cadastro removido", Tone.WARNING, icon = AppIcons.PersonRemoved)
        StatusPill("Em dia", Tone.SUCCESS, dot = true)
        StatusPill("R$ 42,50 atrasado", Tone.DANGER, dot = true)
    }
    StateLabel("Panel")
    Panel {
        Text("Um cartão branco para agrupar linhas e números.", style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.ink)
    }
    StateLabel("OverdueAlert")
    OverdueAlert(
        customerCount = 4,
        total = Money(98_000),
        names = listOf("Ana Souza", "Bruno Lima", "Carla Dias", "Davi Rocha"),
        onClick = {},
    )
    StateLabel("OverdueStrip")
    OverdueStrip(customerCount = 2, total = Money(10_250), onClick = {})
}

@Preview(name = "HeroCard", group = CatalogGroup.CARDS, widthDp = PREVIEW_WIDTH)
@Composable
fun HeroCardPreview() = HeroCards(fontScale = 1f)

@Preview(name = "HeroCard · fonte 200%", group = CatalogGroup.CARDS, widthDp = PREVIEW_WIDTH)
@Composable
fun HeroCardLargeFontPreview() = HeroCards(fontScale = LARGE_FONT)

@Preview(name = "Blocos, etiquetas e alerta", group = CatalogGroup.CARDS, widthDp = PREVIEW_WIDTH)
@Composable
fun TilesPreview() = Tiles(fontScale = 1f)

@Preview(name = "Blocos, etiquetas e alerta · fonte 200%", group = CatalogGroup.CARDS, widthDp = PREVIEW_WIDTH)
@Composable
fun TilesLargeFontPreview() = Tiles(fontScale = LARGE_FONT)
