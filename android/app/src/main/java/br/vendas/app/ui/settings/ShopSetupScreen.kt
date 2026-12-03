package br.vendas.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.R
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.TextLink
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** First access: the new account names its shop. */
@HiltViewModel
class ShopSetupViewModel @Inject constructor(private val settings: SettingsRepository) : ViewModel() {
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
        nameError = if (name.isBlank()) AppText.get(R.string.shop_name_required) else null
        val normalized = if (phone.isBlank()) "" else PhoneNumbers.normalize(phone)
        phoneError = if (normalized == null) AppText.get(R.string.phone_invalid) else null
        if (nameError != null || normalized == null || busy) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                // Once saved, the app opens on its own.
                settings.save(ShopSettings(name = name, phone = normalized))
            } catch (e: Exception) {
                error = friendlyError(e)
            } finally {
                busy = false
            }
        }
    }
}

@Composable
fun ShopSetupScreen(onSignOut: () -> Unit, viewModel: ShopSetupViewModel = hiltViewModel()) {
    val colors = AppTheme.colors
    // With the keyboard open on the WhatsApp field, scroll so the start button shows above it.
    // Re-run while the keyboard slides in, since the space only frees up as it animates.
    val startButton = remember { BringIntoViewRequester() }
    var phoneFocused by remember { mutableStateOf(false) }
    val keyboardHeight = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(phoneFocused, keyboardHeight) {
        if (phoneFocused && keyboardHeight > 0) startButton.bringIntoView()
    }
    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BrandLogo(height = 40.dp)
        Text(
            stringResource(R.string.setup_title),
            style = AppTheme.type.screenTitle,
            color = colors.ink,
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        )
        Text(
            stringResource(R.string.setup_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.muted,
        )
        Panel {
            OutlinedTextField(
                shape = FieldShape,
                colors = fieldColors(),
                value = viewModel.name,
                onValueChange = viewModel::updateName,
                label = { Text(stringResource(R.string.field_shop_name)) },
                placeholder = { Text(stringResource(R.string.field_shop_name_placeholder)) },
                isError = viewModel.nameError != null,
                supportingText = viewModel.nameError?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                shape = FieldShape,
                colors = fieldColors(),
                value = viewModel.phone,
                onValueChange = viewModel::updatePhone,
                label = { Text(stringResource(R.string.field_shop_phone)) },
                isError = viewModel.phoneError != null,
                supportingText = { Text(viewModel.phoneError ?: stringResource(R.string.field_shop_phone_hint)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                // The keyboard's OK starts, like the button.
                keyboardActions = KeyboardActions(onDone = { viewModel.save() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .onFocusChanged { phoneFocused = it.isFocused },
            )
        }
        viewModel.error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = colors.dangerText)
        }
        PrimaryButton(
            text = stringResource(if (viewModel.busy) R.string.action_saving else R.string.setup_start),
            onClick = viewModel::save,
            enabled = !viewModel.busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).bringIntoViewRequester(startButton),
        )
        TextLink(stringResource(R.string.setup_other_account), onClick = onSignOut, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}
