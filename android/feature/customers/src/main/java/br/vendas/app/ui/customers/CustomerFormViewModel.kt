package br.vendas.app.ui.customers

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import br.vendas.app.core.ui.R
import br.vendas.app.data.DuplicatePhoneException
import br.vendas.app.data.PlanLimitException
import br.vendas.app.data.SalesRepository
import br.vendas.app.domain.CustomerInput
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.LoadState
import br.vendas.app.ui.common.failureOf
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.navigation.CustomerFormRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CustomerFormViewModel internal constructor(
    private val repository: SalesRepository,
    /** Null when creating a customer. */
    val customerId: String?,
    private val text: AppText,
) : ViewModel() {
    /** Reads the customer from the route the screen was opened with; unit tests pass the id directly. */
    @Inject
    constructor(
        repository: SalesRepository,
        savedStateHandle: SavedStateHandle,
        text: AppText,
    ) : this(repository, savedStateHandle.toRoute<CustomerFormRoute>().customerId, text)

    var name by mutableStateOf("")
    var phone by mutableStateOf("")
    var notes by mutableStateOf("")
    var nameError by mutableStateOf<String?>(null)
    var phoneError by mutableStateOf<String?>(null)
    var generalError by mutableStateOf<String?>(null)

    /** The free plan has no room for this customer: the screen offers TAT Pro and keeps what was typed. */
    var limitReached by mutableStateOf(false)
        private set

    fun dismissLimit() {
        limitReached = false
    }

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

    /** Set after a successful save or removal: the id of the saved customer, or "" when removed or anonymised. */
    var finished by mutableStateOf<String?>(null)

    /** Set when the customer being edited could not be loaded: the screen shows it with "Tentar de novo". */
    var loadFailure by mutableStateOf<LoadState.Failed?>(null)
        private set

    init {
        load()
    }

    /** Loads the customer being edited (nothing to load for a new one). */
    fun load() {
        if (customerId == null) return
        loadFailure = null
        loading = true
        viewModelScope.launch {
            try {
                val customer = repository.customer(customerId)
                name = customer.name
                phone = PhoneNumbers.format(customer.phone)
                notes = customer.notes.orEmpty()
            } catch (e: Exception) {
                loadFailure = failureOf(e, text)
            } finally {
                loading = false
            }
        }
    }

    fun save() {
        nameError = if (name.isBlank()) text.get(R.string.name_required) else null
        val normalizedPhone = PhoneNumbers.normalize(phone)
        phoneError = if (normalizedPhone == null) text.get(R.string.phone_invalid) else null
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
                phoneError = text.friendlyError(e)
            } catch (ignored: PlanLimitException) {
                limitReached = true
            } catch (e: Exception) {
                generalError = text.friendlyError(e)
            } finally {
                saving = false
            }
        }
    }

    /** Erases the customer's personal data for good (LGPD); the amounts stay. */
    fun anonymize() {
        val id = customerId ?: return
        saving = true
        generalError = null
        viewModelScope.launch {
            try {
                repository.anonymizeCustomer(id)
                finished = ""
            } catch (e: Exception) {
                generalError = text.friendlyError(e)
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
                generalError = text.friendlyError(e)
            } finally {
                saving = false
            }
        }
    }
}
