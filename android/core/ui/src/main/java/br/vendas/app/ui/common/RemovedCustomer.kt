package br.vendas.app.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import br.vendas.app.core.ui.R
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.StatusPill
import br.vendas.app.ui.design.Tone

/**
 * The amber "Cadastro removido" tag next to the name of a removed customer who still owes,
 * the same on every list (Clientes, Início, A receber) so the seller spots it at a glance.
 */
@Composable
fun RemovedCustomerTag(modifier: Modifier = Modifier) {
    StatusPill(stringResource(R.string.customer_removed), Tone.WARNING, modifier, icon = AppIcons.PersonRemoved)
}
