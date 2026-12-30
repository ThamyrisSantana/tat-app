package br.vendas.app.ui.purchases

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import br.vendas.app.core.ui.R
import br.vendas.app.ui.common.ErrorBox
import br.vendas.app.ui.common.LoadingBox
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BUTTON_DONE_HOLD_MILLIS
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.ConfirmSummary
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import kotlinx.coroutines.delay

@Composable
fun NewPurchaseScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: NewPurchaseViewModel = hiltViewModel(),
) {
    var picking by remember { mutableStateOf(false) }
    var pickingCustomer by remember { mutableStateOf(false) }
    // A sale started from the home screen opens the customer picker once, right away.
    var askedForCustomer by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel.saved) {
        if (viewModel.saved) {
            // A new sale shows "Venda salva" with confetti on its button for a moment first.
            if (!viewModel.isEditing) delay(BUTTON_DONE_HOLD_MILLIS)
            onSaved()
        }
    }
    LaunchedEffect(viewModel.loading) {
        if (!viewModel.loading && viewModel.canChangeCustomer && viewModel.customer == null && !askedForCustomer) {
            askedForCustomer = true
            pickingCustomer = true
        }
    }

    var showNotes by rememberSaveable { mutableStateOf(false) }
    val colors = AppTheme.colors

    // Leaving with products or other details filled in asks first, whether through the X, the
    // back button or the back gesture. While the sale is being saved, back does nothing.
    // The pickers are dialogs and handle back on their own.
    var confirmingDiscard by remember { mutableStateOf(false) }
    val leave: () -> Unit = {
        when {
            viewModel.saving || viewModel.saved -> Unit
            viewModel.hasUnsavedChanges -> confirmingDiscard = true
            else -> onBack()
        }
    }
    BackHandler(enabled = viewModel.hasUnsavedChanges || viewModel.saving || viewModel.saved, onBack = leave)

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(AppIcons.Close, stringResource(R.string.close_without_saving), leave)
            Text(
                stringResource(if (viewModel.isEditing) R.string.sale_edit_title else R.string.add_sale),
                style = AppTheme.type.pageTitle,
                color = colors.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Spacer(Modifier.width(44.dp))
        }
        when {
            viewModel.loadFailure != null -> ErrorBox(viewModel.loadFailure!!, viewModel::load)
            viewModel.loading -> LoadingBox()
            else -> {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (viewModel.locked) LockedNotice()

                    WhoAndWhen(viewModel, onPickCustomer = { pickingCustomer = true })
                    CartPanel(viewModel, onAddProduct = { picking = true })
                    PaymentPanel(viewModel)
                    if (showNotes || viewModel.notes.isNotEmpty()) {
                        OutlinedTextField(
                            shape = FieldShape,
                            colors = fieldColors(),
                            value = viewModel.notes,
                            onValueChange = { viewModel.notes = it },
                            label = { Text(stringResource(R.string.field_notes)) },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        AddNoteRow(onClick = { showNotes = true })
                    }
                    viewModel.saveError?.let { ErrorText(it) }
                    Spacer(Modifier.height(8.dp))
                }

                TotalBar(viewModel)
            }
        }
    }

    if (confirmingDiscard) {
        ConfirmDialog(
            title = stringResource(if (viewModel.isEditing) R.string.sale_edit_discard_title else R.string.sale_discard_title),
            message = stringResource(if (viewModel.isEditing) R.string.sale_edit_discard_body else R.string.sale_discard_body),
            confirmText = stringResource(R.string.sale_discard_confirm),
            dismissText = stringResource(R.string.sale_discard_keep),
            icon = AppIcons.Trash,
            onConfirm = {
                confirmingDiscard = false
                onBack()
            },
            onDismiss = { confirmingDiscard = false },
            messageBesideIcon = true,
            summary = if (viewModel.customer != null || viewModel.cart.isNotEmpty()) {
                { DiscardSummary(viewModel) }
            } else {
                null
            },
        )
    }

    if (picking) {
        ProductPicker(
            products = viewModel.products,
            onPick = {
                viewModel.add(it)
                picking = false
            },
            creating = viewModel.creatingProduct,
            createError = viewModel.createProductError,
            onCreate = { name, price -> viewModel.createProductAndAdd(name, price) { picking = false } },
            onClearCreateError = viewModel::clearCreateProductError,
            onDismiss = { picking = false },
        )
    }

    if (pickingCustomer) {
        CustomerPicker(
            customers = viewModel.customers,
            onPick = {
                viewModel.selectCustomer(it)
                pickingCustomer = false
            },
            creating = viewModel.creatingCustomer,
            createError = viewModel.createCustomerError,
            onCreate = { name, phone -> viewModel.createCustomerAndSelect(name, phone) { pickingCustomer = false } },
            onClearCreateError = viewModel::clearCreateCustomerError,
            onDismiss = { pickingCustomer = false },
        )
    }
}

/** What leaving would lose, under the question: who buys, how many items, how they pay and the total. */
@Composable
private fun DiscardSummary(viewModel: NewPurchaseViewModel) {
    val units = viewModel.cart.sumOf { it.quantity }
    val name = viewModel.customer?.name
    val title = listOfNotNull(name, if (units > 0) pluralStringResource(R.plurals.items_count, units, units) else null).joinToString(" · ")
    ConfirmSummary(
        title = title,
        subtitle = if (viewModel.onInstallments) {
            stringResource(R.string.sale_plan_installments, viewModel.installmentCount)
        } else {
            stringResource(R.string.payment_cash)
        },
        amount = viewModel.total.format(),
        avatarName = name,
    )
}
