package br.vendas.app.ui.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.core.ui.R
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.friendlyError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** First access: the new account names its shop. */
@HiltViewModel
class ShopSetupViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val text: AppText,
) : ViewModel() {
    var name by mutableStateOf("")
    var phone by mutableStateOf("")
    var nameError by mutableStateOf<String?>(null)
        private set
    var phoneError by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** Typing again clears an error as soon as the field holds a valid value, without waiting for Save. */
    fun updateName(value: String) {
        name = value
        if (nameError != null && value.isNotBlank()) nameError = null
    }

    fun updatePhone(value: String) {
        phone = value
        if (phoneError != null && (value.isBlank() || PhoneNumbers.normalize(value) != null)) phoneError = null
    }

    fun save() {
        nameError = if (name.isBlank()) text.get(R.string.shop_name_required) else null
        val normalized = if (phone.isBlank()) "" else PhoneNumbers.normalize(phone)
        phoneError = if (normalized == null) text.get(R.string.phone_invalid) else null
        if (nameError != null || normalized == null || busy) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                // Once saved, the app opens on its own.
                settings.save(ShopSettings(name = name, phone = normalized))
            } catch (e: Exception) {
                error = text.friendlyError(e)
            } finally {
                busy = false
            }
        }
    }
}
