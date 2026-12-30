package br.vendas.app.ui.plan

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Plan
import br.vendas.app.domain.PlanSource
import br.vendas.app.domain.SubscriptionStatus
import br.vendas.app.domain.shopDate
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.StatusPill
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme
import br.vendas.app.ui.theme.VendasTheme

/** Google Play's page for changing the card, changing between month and year, or cancelling. */
const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions?package=app.tat"

@Composable
fun planName(plan: Plan): String = stringResource(if (plan.pro) R.string.plan_pro else R.string.plan_free)

/** The line under the plan's name: until when it lasts, or how much of the free plan is used. */
@Composable
fun planStatusText(plan: Plan): String? {
    val subscription = plan.subscription
    val end = plan.expiresAt
    val limit = plan.customerLimit
    return when {
        subscription != null -> when (subscription.status) {
            SubscriptionStatus.ACTIVE -> stringResource(R.string.plan_renews_on, subscription.paidUntil.shopDate().formatShort())
            SubscriptionStatus.CANCELED -> stringResource(R.string.plan_ends_on, subscription.paidUntil.shopDate().formatShort())
            SubscriptionStatus.PAYMENT_PROBLEM -> stringResource(R.string.plan_payment_problem)
        }
        plan.pro && end != null -> stringResource(
            if (plan.source == PlanSource.TRIAL) R.string.plan_trial_until else R.string.plan_gift_until,
            end.shopDate().formatShort(),
        )
        limit != null -> stringResource(R.string.plan_free_usage, plan.customerCount, limit)
        else -> null
    }
}

/** Stands where a Pro feature would be on the free plan: what it is, and the way to TAT Pro. */
@Composable
fun ProLockedCard(title: String, body: String, onSeePro: () -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier) {
        StatusPill(stringResource(R.string.pro_locked), Tone.INFO, icon = AppIcons.Lock)
        Text(
            title,
            style = AppTheme.type.sectionTitle,
            color = AppTheme.colors.ink,
            modifier = Modifier.padding(top = 10.dp).semantics { heading() },
        )
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = AppTheme.colors.muted,
            modifier = Modifier.padding(top = 4.dp, bottom = 14.dp),
        )
        SecondaryButton(stringResource(R.string.pro_see), onClick = onSeePro, outlined = true, modifier = Modifier.fillMaxWidth())
    }
}

/** The free plan has no room for one more customer. What was typed stays in the form behind it. */
@Composable
fun PlanLimitDialog(onSeePro: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.plan_limit_title),
        message = stringResource(R.string.plan_limit_body),
        confirmText = stringResource(R.string.pro_see),
        dismissText = stringResource(R.string.plan_not_now),
        icon = AppIcons.Customers,
        danger = false,
        onConfirm = onSeePro,
        onDismiss = onDismiss,
    )
}

@Preview(name = "Recurso do Pro", showBackground = true)
@Composable
private fun ProLockedCardPreview() {
    VendasTheme {
        ProLockedCard(stringResource(R.string.reports_locked_year), stringResource(R.string.reports_locked_year_body), onSeePro = {})
    }
}
