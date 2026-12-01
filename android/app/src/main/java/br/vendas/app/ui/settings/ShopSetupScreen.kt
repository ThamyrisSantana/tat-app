package br.vendas.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.TextLink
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

    fun save() {
        nameError = if (name.isBlank()) "Digite o nome da loja." else null
        val normalized = if (phone.isBlank()) "" else PhoneNumbers.normalize(phone)
        phoneError = if (normalized == null) "Número inválido. Use DDD + número, ex.: 11 99999-8888." else null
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
            "Como se chama a sua loja?",
            style = AppTheme.type.screenTitle,
            color = colors.ink,
            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
        )
        Text(
            "O nome aparece nos comprovantes e nas mensagens de cobrança. Dá para mudar depois em Ajustes.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.muted,
        )
        Panel {
            OutlinedTextField(
                shape = FieldShape,
                colors = fieldColors(),
                value = viewModel.name,
                onValueChange = { viewModel.name = it },
                label = { Text("Nome da loja") },
                placeholder = { Text("Ex.: Loja da Ana") },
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
                onValueChange = { viewModel.phone = it },
                label = { Text("WhatsApp da loja (opcional)") },
                isError = viewModel.phoneError != null,
                supportingText = { Text(viewModel.phoneError ?: "Sai no comprovante, para a cliente falar com você.") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        viewModel.error?.let {
            Text(it, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = colors.dangerText)
        }
        PrimaryButton(
            text = if (viewModel.busy) "Salvando..." else "Começar a usar",
            onClick = viewModel::save,
            enabled = !viewModel.busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        )
        TextLink("Entrar com outra conta", onClick = onSignOut, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}
