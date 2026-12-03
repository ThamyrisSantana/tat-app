package br.vendas.app.ui.customers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.R
import br.vendas.app.data.DuplicatePhoneException
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.LoadingBox
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.navigation.CustomerFormRoute
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CustomerFormViewModel @Inject constructor(
    private val repository: SalesRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    /** Null when creating a customer. */
    val customerId: String? = savedStateHandle.toRoute<CustomerFormRoute>().customerId

    var name by mutableStateOf("")
    var phone by mutableStateOf("")
    var notes by mutableStateOf("")
    var nameError by mutableStateOf<String?>(null)
    var phoneError by mutableStateOf<String?>(null)
    var generalError by mutableStateOf<String?>(null)

    /** Typing again clears an error as soon as the field holds a valid value, without waiting for Save. */
    fun updateName(value: String) {
        name = value
        if (nameError != null && value.isNotBlank()) nameError = null
    }

    fun updatePhone(value: String) {
        phone = value
        if (phoneError != null && PhoneNumbers.normalize(value) != null) phoneError = null
    }
    var loading by mutableStateOf(customerId != null)
    var saving by mutableStateOf(false)

    /** Set after a successful save or removal: the id of the saved customer, or "" when removed. */
    var finished by mutableStateOf<String?>(null)

    init {
        if (customerId != null) {
            viewModelScope.launch {
                try {
                    val customer = repository.customer(customerId)
                    name = customer.name
                    phone = PhoneNumbers.format(customer.phone)
                    notes = customer.notes.orEmpty()
                } catch (e: Exception) {
                    generalError = friendlyError(e)
                } finally {
                    loading = false
                }
            }
        }
    }

    fun save() {
        nameError = if (name.isBlank()) AppText.get(R.string.name_required) else null
        val normalizedPhone = PhoneNumbers.normalize(phone)
        phoneError = if (normalizedPhone == null) AppText.get(R.string.phone_invalid) else null
        if (nameError != null || normalizedPhone == null) return

        val input = CustomerInput(name.trim(), normalizedPhone, notes.trim().ifEmpty { null })
        saving = true
        generalError = null
        viewModelScope.launch {
            try {
                finished = if (customerId == null) {
                    repository.createCustomer(input).id
                } else {
                    repository.updateCustomer(customerId, input)
                    customerId
                }
            } catch (e: DuplicatePhoneException) {
                phoneError = friendlyError(e)
            } catch (e: Exception) {
                generalError = friendlyError(e)
            } finally {
                saving = false
            }
        }
    }

    fun remove() {
        val id = customerId ?: return
        saving = true
        viewModelScope.launch {
            try {
                repository.deactivateCustomer(id)
                finished = ""
            } catch (e: Exception) {
                generalError = friendlyError(e)
            } finally {
                saving = false
            }
        }
    }
}

/**
 * Creates a customer or edits one, depending on the route. [onSaved] gets the
 * customer id; [onRemoved] is called after the customer is removed.
 */
@Composable
fun CustomerFormScreen(
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    onRemoved: () -> Unit,
    viewModel: CustomerFormViewModel = hiltViewModel(),
) {
    val customerId = viewModel.customerId
    var confirmRemove by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel.finished) {
        when (val result = viewModel.finished) {
            null -> Unit
            "" -> onRemoved()
            else -> onSaved(result)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircleIconButton(AppIcons.Close, stringResource(R.string.close_without_saving), onBack)
            Text(
                stringResource(if (customerId == null) R.string.add_customer else R.string.customer_edit),
                style = AppTheme.type.pageTitle,
                color = AppTheme.colors.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Spacer(Modifier.width(44.dp))
        }
        if (viewModel.loading) {
            LoadingBox()
            return@Column
        }
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (viewModel.name.isBlank()) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(AppTheme.colors.infoBg), contentAlignment = Alignment.Center) {
                        Icon(AppIcons.Person, contentDescription = null, tint = AppTheme.colors.infoText, modifier = Modifier.size(30.dp))
                    }
                } else {
                    Avatar(viewModel.name, size = 72.dp)
                }
                Text(
                    stringResource(R.string.customer_initials_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.colors.muted,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = viewModel.name,
                    onValueChange = viewModel::updateName,
                    label = { Text(stringResource(R.string.field_name_required)) },
                    isError = viewModel.nameError != null,
                    supportingText = viewModel.nameError?.let { { Text(it) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = viewModel.phone,
                    onValueChange = viewModel::updatePhone,
                    label = { Text(stringResource(R.string.field_whatsapp_required)) },
                    placeholder = { Text("11 99999-8888") },
                    isError = viewModel.phoneError != null,
                    supportingText = {
                        Text(viewModel.phoneError ?: stringResource(R.string.customer_phone_hint))
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = viewModel.notes,
                    onValueChange = { viewModel.notes = it },
                    label = { Text(stringResource(R.string.field_notes)) },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            viewModel.generalError?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp))
            }
            PrimaryButton(
                text = stringResource(if (customerId == null) R.string.customer_save else R.string.action_save),
                onClick = viewModel::save,
                enabled = !viewModel.saving,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp).heightIn(min = 56.dp),
            )
            if (customerId != null) {
                TextButton(
                    onClick = { confirmRemove = true },
                    enabled = !viewModel.saving,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                ) { Text(stringResource(R.string.customer_remove), color = AppTheme.colors.dangerText) }
            }
        }
    }

    if (confirmRemove) {
        ConfirmDialog(
            title = stringResource(R.string.customer_remove_title),
            message = stringResource(R.string.customer_remove_body),
            confirmText = stringResource(R.string.action_remove),
            dismissText = stringResource(R.string.action_cancel),
            icon = AppIcons.Trash,
            onConfirm = {
                confirmRemove = false
                viewModel.remove()
            },
            onDismiss = { confirmRemove = false },
        )
    }
}
