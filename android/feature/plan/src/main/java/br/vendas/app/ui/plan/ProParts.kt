package br.vendas.app.ui.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.billing.BillingPeriod
import br.vendas.app.billing.ProOffer
import br.vendas.app.billing.yearlySavingPercent
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Plan
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.HeroCard
import br.vendas.app.ui.design.HeroStyle
import br.vendas.app.ui.design.IconTile
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.StatusPill
import br.vendas.app.ui.design.TileShape
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme

/** The navy card on top: "Seu plano", its name and until when it lasts or how much of it is used. */
@Composable
internal fun PlanCard(plan: Plan) {
    val limit = plan.customerLimit
    HeroCard(
        label = stringResource(R.string.plan_section),
        amount = planName(plan),
        caption = planStatusText(plan),
        progress = if (limit != null && limit > 0) plan.customerCount.toFloat() / limit else null,
        style = HeroStyle.NAVY,
    )
}

@Composable
internal fun ProFeatures() {
    Panel {
        Text(stringResource(R.string.pro_includes), style = AppTheme.type.sectionTitle, color = AppTheme.colors.ink)
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Feature(AppIcons.Customers, stringResource(R.string.pro_feature_customers), stringResource(R.string.pro_feature_customers_hint))
            Feature(AppIcons.BarChart, stringResource(R.string.pro_feature_reports), stringResource(R.string.pro_feature_reports_hint))
            Feature(AppIcons.Tag, stringResource(R.string.pro_feature_rankings), stringResource(R.string.pro_feature_rankings_hint))
        }
    }
}

@Composable
private fun Feature(icon: ImageVector, title: String, hint: String) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(icon)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted)
        }
    }
}

/** The year first, with how much it saves. */
@Composable
internal fun OfferChoices(offers: List<ProOffer>, selected: ProOffer?, onSelect: (ProOffer) -> Unit) {
    val saving = yearlySavingPercent(offers)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        offers.sortedByDescending { it.period }.forEach { offer ->
            OfferRow(offer, saving.takeIf { offer.period == BillingPeriod.YEARLY }, offer == selected, onClick = { onSelect(offer) })
        }
    }
}

@Composable
private fun OfferRow(offer: ProOffer, saving: Int?, selected: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val yearly = offer.period == BillingPeriod.YEARLY
    Row(
        Modifier
            .fillMaxWidth()
            .clip(TileShape)
            .background(colors.card)
            .border(if (selected) BorderStroke(2.dp, colors.ink) else BorderStroke(1.dp, colors.fieldBorder), TileShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(if (yearly) R.string.pro_yearly else R.string.pro_monthly),
                style = MaterialTheme.typography.titleSmall,
                color = colors.ink,
            )
            saving?.let { StatusPill(stringResource(R.string.pro_saving, it), Tone.SUCCESS) }
        }
        // The full price is the big one: it is what the card pays at once.
        Column(horizontalAlignment = Alignment.End) {
            Text(
                stringResource(if (yearly) R.string.pro_per_year else R.string.pro_per_month, offer.price),
                style = AppTheme.type.amount,
                color = colors.ink,
            )
            offer.pricePerMonth?.let {
                Text(stringResource(R.string.pro_equals_per_month, it), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }
    }
}

@Composable
internal fun RenewalTerms(offer: ProOffer) {
    Text(
        stringResource(if (offer.period == BillingPeriod.YEARLY) R.string.pro_terms_year else R.string.pro_terms_month, offer.price),
        style = MaterialTheme.typography.bodySmall,
        color = AppTheme.colors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Preview(name = "TAT Pro", showBackground = true)
@Composable
private fun ProPartsPreview() {
    val offers = listOf(
        ProOffer(BillingPeriod.MONTHLY, "R$ 14,90", 14_900_000),
        ProOffer(BillingPeriod.YEARLY, "R$ 119,90", 119_900_000, pricePerMonth = "R$ 9,99"),
    )
    VendasTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PlanCard(Plan(proEnabled = true, pro = false, customerLimit = 30, customerCount = 12))
            ProFeatures()
            OfferChoices(offers, selected = offers.last(), onSelect = {})
            RenewalTerms(offers.last())
        }
    }
}
