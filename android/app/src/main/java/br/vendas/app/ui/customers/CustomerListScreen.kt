package br.vendas.app.ui.customers

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.R
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.CustomerBalance
import br.vendas.app.domain.Money
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.sum
import br.vendas.app.domain.today
import br.vendas.app.ui.common.AutoLoader
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.LoadStateContent
import br.vendas.app.ui.common.formatShort
import br.vendas.app.ui.design.AmountWithPill
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.CardShape
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PillShape
import br.vendas.app.ui.design.PillTabs
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SecondaryButton
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.navigation.CustomersRoute
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import java.text.Normalizer
import javax.inject.Inject

enum class CustomerFilter(@StringRes val label: Int) {
    ALL(R.string.filter_all),
    OVERDUE(R.string.filter_overdue),
    ON_TIME(R.string.on_time),
    SETTLED(R.string.filter_settled),
    ;

    fun accepts(customer: CustomerBalance): Boolean = when (this) {
        ALL -> true
        OVERDUE -> customer.isOverdue
        ON_TIME -> !customer.isOverdue && customer.openAmount > Money.ZERO
        SETTLED -> customer.openAmount == Money.ZERO
    }
}

@HiltViewModel
class CustomerListViewModel @Inject constructor(
    private val repository: SalesRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    val initialFilter = if (savedStateHandle.toRoute<CustomersRoute>().overdueOnly) CustomerFilter.OVERDUE else CustomerFilter.ALL

    val loader = AutoLoader(viewModelScope, repository.changes) { repository.customerBalances() }

    var refreshing by mutableStateOf(false)
        private set

    fun refresh() {
        refreshing = true
        viewModelScope.launch {
            try {
                repository.refresh()
            } catch (e: Exception) {
                // The offline banner already tells the user; the list keeps the saved data.
            } finally {
                refreshing = false
            }
        }
    }
}

private enum class CustomerSort(@StringRes val label: Int) { AMOUNT(R.string.sort_amount), NAME(R.string.sort_name) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerListScreen(
    onOpenCustomer: (String) -> Unit,
    onBack: (() -> Unit)? = null,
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
            ScreenHeader(stringResource(R.string.nav_customers), subtitle = ready?.size?.toString())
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

            PullToRefreshBox(isRefreshing = viewModel.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 190.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text(stringResource(R.string.customers_search)) },
                            leadingIcon = { Icon(AppIcons.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
                            singleLine = true,
                            shape = PillShape,
                            colors = fieldColors().copy(unfocusedIndicatorColor = AppTheme.colors.card),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
                            Text(stringResource(R.string.sort_label), style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted, modifier = Modifier.padding(end = 8.dp))
                            PillTabs(
                                options = CustomerSort.entries.map { it to stringResource(it.label) },
                                selected = sort,
                                onSelect = { sort = it },
                            )
                        }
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

/** One customer as a white card: initials, name, next due date, amount owed and status. */
@Composable
private fun CustomerCard(customer: CustomerBalance, today: java.time.LocalDate, onClick: () -> Unit) {
    val colors = AppTheme.colors
    val owes = customer.openAmount > Money.ZERO
    Row(
        Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(colors.card)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(
            customer.name,
            size = 44.dp,
            tone = when {
                customer.isOverdue -> Tone.DANGER
                owes -> null
                else -> Tone.NEUTRAL
            },
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(customer.name, style = MaterialTheme.typography.titleSmall, color = colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    customer.nextDueDate != null -> stringResource(R.string.installment_due, customer.nextDueDate.formatShort())
                    owes -> PhoneNumbers.format(customer.phone)
                    else -> stringResource(R.string.nothing_open)
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
            )
        }
        Spacer(Modifier.width(8.dp))
        when {
            customer.isOverdue -> AmountWithPill(
                customer.openAmount.format(),
                stringResource(R.string.amount_overdue, customer.overdueAmount.format()),
                Tone.DANGER,
            )
            owes -> AmountWithPill(customer.openAmount.format(), stringResource(R.string.on_time), Tone.SUCCESS)
            else -> Text(customer.openAmount.format(), style = AppTheme.type.amount, color = colors.muted)
        }
    }
}

private fun matches(customer: CustomerBalance, query: String): Boolean {
    if (query.isBlank()) return true
    val digits = query.filter { it.isDigit() }
    if (digits.length >= 3 && customer.phone.contains(digits)) return true
    return customer.name.withoutAccents().contains(query.trim().withoutAccents(), ignoreCase = true)
}

private fun String.withoutAccents(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
