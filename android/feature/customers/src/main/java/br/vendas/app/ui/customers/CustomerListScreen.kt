package br.vendas.app.ui.customers

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.Money
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.RemovedCustomerTag
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.common.matchesSearch
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AmountWithPill
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.HeaderAddButton
import br.vendas.app.ui.design.OverdueStrip
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SearchField
import br.vendas.app.ui.design.SegmentedChoice
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.theme.AppTheme

private enum class CustomerSort(@StringRes val label: Int) { AMOUNT(R.string.sort_amount), NAME(R.string.sort_name) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerListScreen(
    onOpenCustomer: (String) -> Unit,
    onBack: (() -> Unit)? = null,
    onAddCustomer: () -> Unit = {},
    onOpenOverdue: () -> Unit = {},
    viewModel: CustomerListViewModel = hiltViewModel(),
) {
    val state by viewModel.loader.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(viewModel.initialFilter) }
    var sort by rememberSaveable { mutableStateOf(CustomerSort.AMOUNT) }
    val today = today()

    Column(Modifier.fillMaxSize()) {
        val ready = (state as? LoadState.Ready)?.data
        if (onBack != null) {
            ScreenHeader(stringResource(R.string.customers_overdue_title), subtitle = ready?.count { it.isOverdue }?.let { pluralStringResource(R.plurals.customers_overdue_subtitle, it, it) }, onBack = onBack)
        } else {
            ScreenHeader(stringResource(R.string.nav_customers), count = ready?.size?.toString()) {
                HeaderAddButton(stringResource(R.string.add_customer_short), stringResource(R.string.add_customer), onAddCustomer)
            }
        }
        LoadStateContent(state, onRetry = viewModel.loader::retry) { all ->
            val visible = remember(all, query, filter, sort) {
                all.filter { matches(it, query) }
                    .filter { filter.accepts(it) }
                    .let { list ->
                        when (sort) {
                            CustomerSort.AMOUNT -> list.sortedWith(
                                compareByDescending<CustomerBalance> { it.openAmount }.thenBy { it.name.lowercase() },
                            )
                            CustomerSort.NAME -> list.sortedBy { it.name.lowercase() }
                        }
                    }
            }

            // The strip shows on the main list only: the late customers' own list is what it opens.
            val late = remember(all) { all.filter { it.isOverdue } }
            val lateTotal = remember(late) { late.fold(Money.ZERO) { sum, customer -> sum + customer.overdueAmount } }

            PullToRefreshBox(isRefreshing = viewModel.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        SearchField(query, onQueryChange = { query = it }, placeholder = stringResource(R.string.customers_search))
                    }
                    if (onBack == null && late.isNotEmpty()) {
                        item {
                            OverdueStrip(late.size, lateTotal, onClick = onOpenOverdue)
                        }
                    }
                    item {
                        SegmentedChoice(
                            options = CustomerSort.entries.map { it to stringResource(it.label) },
                            selected = sort,
                            onSelect = { sort = it },
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                    if (visible.isEmpty()) {
                        item {
                            Panel {
                                Text(
                                    stringResource(if (all.isEmpty()) R.string.customers_empty else R.string.customers_none_found),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AppTheme.colors.muted,
                                )
                            }
                        }
                    }
                    items(visible, key = { it.customerId }) { customer ->
                        CustomerCard(customer, today, onClick = { onOpenCustomer(customer.customerId) })
                    }
                }
            }
        }
    }
}

/**
 * One customer as a white card: initials, name, next due date, amount owed and status, and the
 * "Cadastro removido" tag under it all for a removed customer who still owes.
 */
@Composable
private fun CustomerCard(customer: CustomerBalance, today: java.time.LocalDate, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val owes = customer.openAmount > Money.ZERO
    Column(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(
                customer.name,
                size = AVATAR_SIZE,
                tone = when {
                    customer.isOverdue -> Tone.DANGER
                    owes -> null
                    else -> Tone.NEUTRAL
                },
            )
            Spacer(Modifier.width(AVATAR_GAP))
            val nextDueDate = customer.nextDueDate
            val lateSince = customer.oldestOverdueDate?.takeIf { customer.isOverdue }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(customer.name, style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    when {
                        lateSince != null -> stringResource(R.string.customer_was_due, lateSince.formatShort())
                        nextDueDate != null -> stringResource(R.string.customer_next_due, nextDueDate.formatShort())
                        owes -> PhoneNumbers.format(customer.phone)
                        else -> stringResource(R.string.nothing_open)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (lateSince != null) colors.dangerText else colors.muted,
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                customer.isOverdue -> AmountWithPill(
                    customer.openAmount.format(),
                    stringResource(R.string.amount_late, customer.overdueAmount.format()),
                    Tone.DANGER,
                    dot = true,
                )
                owes -> AmountWithPill(customer.openAmount.format(), stringResource(R.string.on_time), Tone.SUCCESS, dot = true)
                else -> Text(customer.openAmount.format(), style = AppTheme.type.amount, color = colors.muted)
            }
        }
        // Under the whole row, lined up with the name: beside it, the tag would squeeze a long name out.
        if (customer.removed) RemovedCustomerTag(Modifier.padding(start = AVATAR_SIZE + AVATAR_GAP))
    }
}

private val AVATAR_SIZE = 44.dp
private val AVATAR_GAP = 12.dp

private fun matches(customer: CustomerBalance, query: String): Boolean {
    if (query.isBlank()) return true
    val digits = query.filter { it.isDigit() }
    if (digits.length >= 3 && customer.phone.contains(digits)) return true
    return matchesSearch(customer.name, query)
}
