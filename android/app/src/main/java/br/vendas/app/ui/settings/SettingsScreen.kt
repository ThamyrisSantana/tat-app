package br.vendas.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import br.vendas.app.BuildConfig
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandFooter
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val repository: SettingsRepository) : ViewModel() {
    private val current = repository.settings.value
    var name by mutableStateOf(current.name)
    var phone by mutableStateOf(current.phone.takeIf { it.isNotBlank() }?.let(PhoneNumbers::format).orEmpty())
    var phoneError by mutableStateOf<String?>(null)
        private set
    var saved by mutableStateOf(false)
        private set

    fun save() {
        val normalized = if (phone.isBlank()) "" else PhoneNumbers.normalize(phone)
        if (normalized == null) {
            phoneError = "Número inválido. Use DDD + número, ex.: 11 99999-8888."
            return
        }
        phoneError = null
        repository.save(ShopSettings(name = name, phone = normalized))
        saved = true
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignOut: (() -> Unit)?,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Ajustes", onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Panel {
                SectionHeader("Sua loja")
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = viewModel.name,
                    onValueChange = { viewModel.name = it },
                    label = { Text("Nome da loja") },
                    placeholder = { Text("Ex.: Loja da Ana") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.Receipt, contentDescription = null, tint = AppTheme.colors.muted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        buildAnnotatedString {
                            append("No comprovante: ")
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = AppTheme.colors.inverseCard)) {
                                append(viewModel.name.trim().ifEmpty { "nome da sua loja" })
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.muted,
                    )
                }
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = viewModel.phone,
                    onValueChange = { viewModel.phone = it },
                    label = { Text("WhatsApp da loja (opcional)") },
                    isError = viewModel.phoneError != null,
                    supportingText = viewModel.phoneError?.let { { Text(it) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                PrimaryButton(
                    if (viewModel.saved) "Salvo" else "Salvar",
                    onClick = viewModel::save,
                    icon = if (viewModel.saved) AppIcons.Check else null,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
            Panel(contentPadding = PaddingValues(top = 16.dp)) {
                SectionHeader("Sobre", modifier = Modifier.padding(horizontal = 16.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandLogo(height = 34.dp)
                    Spacer(Modifier.weight(1f))
                    Text("Versão ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = AppTheme.colors.muted)
                }
                RowDivider()
                if (onSignOut != null) {
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onSignOut).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.SignOut, contentDescription = null, tint = AppTheme.colors.dangerText, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Sair da conta", color = AppTheme.colors.dangerText, style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Text(
                        "Modo demonstração: conecte o Supabase para guardar os dados de verdade.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.muted,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            BrandFooter(showShapes = false, modifier = Modifier.padding(top = 12.dp))
        }
    }
}
