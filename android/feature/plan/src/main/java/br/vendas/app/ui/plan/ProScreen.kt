package br.vendas.app.ui.plan

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.domain.Plan
import br.vendas.app.domain.PlanSource
import br.vendas.app.ui.common.LegalPages
import br.vendas.app.ui.common.openWebPage
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.NoteBox
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.TextLink
import br.vendas.app.ui.theme.AppTheme

/**
 * "TAT Pro": the plan the account has, what Pro adds, and the way to subscribe, restore or manage it.
 * Google Play asks for the price, the period, the automatic renewal and how to cancel to be here,
 * before the purchase.
 */
@Composable
fun ProScreen(onBack: () -> Unit, viewModel: ProViewModel = hiltViewModel()) {
    val plan by viewModel.plan.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.plan_pro), onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            PlanCard(plan)
            viewModel.notice?.let { NoteBox(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, icon = AppIcons.Check) }
            ProFeatures()
            if (plan.subscription != null) ManageSubscription(plan) else Subscribe(viewModel)
        }
    }
}

/** Month or year, the button, what renewing means, and restoring. */
@Composable
private fun Subscribe(viewModel: ProViewModel) {
    if (!viewModel.canSell) {
        NoteBox(stringResource(R.string.pro_unavailable))
        return
    }
    val activity = LocalActivity.current
    val offersError = viewModel.offersError
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (offersError != null) {
            ErrorText(offersError)
            SecondaryButton(stringResource(R.string.action_try_again), onClick = viewModel::loadOffers, outlined = true, modifier = Modifier.fillMaxWidth())
        } else {
            val offer = viewModel.selected
            OfferChoices(viewModel.offers, selected = offer, onSelect = { viewModel.choose(it.period) })
            viewModel.error?.let { ErrorText(it) }
            PrimaryButton(
                stringResource(R.string.pro_subscribe),
                onClick = { activity?.let { window -> viewModel.buy { window } } },
                enabled = offer != null && viewModel.action != ProViewModel.Action.RESTORING,
                loading = viewModel.loadingOffers || viewModel.action == ProViewModel.Action.BUYING,
                dark = true,
                modifier = Modifier.fillMaxWidth(),
            )
            offer?.let { RenewalTerms(it) }
        }
        SecondaryButton(
            stringResource(if (viewModel.action == ProViewModel.Action.RESTORING) R.string.pro_restoring else R.string.pro_restore),
            onClick = viewModel::restore,
            enabled = viewModel.action == null,
            outlined = true,
            modifier = Modifier.fillMaxWidth(),
        )
        LegalLinks()
    }
}

@Composable
private fun ManageSubscription(plan: Plan) {
    val context = LocalContext.current
    // One bought on an iPhone is managed there.
    if (plan.subscription?.source != PlanSource.PLAY) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PrimaryButton(
            stringResource(R.string.plan_manage),
            onClick = { openWebPage(context, PLAY_SUBSCRIPTIONS_URL) },
            dark = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.plan_manage_hint),
            style = MaterialTheme.typography.bodySmall,
            color = AppTheme.colors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun LegalLinks() {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextLink(stringResource(R.string.legal_terms), onClick = { openWebPage(context, LegalPages.TERMS) })
        TextLink(stringResource(R.string.legal_privacy), onClick = { openWebPage(context, LegalPages.PRIVACY) })
    }
}
