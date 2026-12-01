package br.vendas.app.ui.settings

import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.design.DialogConfirmButton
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.BuildConfig
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.AppIcons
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
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val auth: AuthGateway,
) : ViewModel() {
    private val current = repository.settings.value
    var name by mutableStateOf(current.name)
    var phone by mutableStateOf(current.phone.takeIf { it.isNotBlank() }?.let(PhoneNumbers::format).orEmpty())
    var phoneError by mutableStateOf<String?>(null)
        private set
    var saved by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun save() {
        val normalized = if (phone.isBlank()) "" else PhoneNumbers.normalize(phone)
        phoneError = if (normalized == null) "Número inválido. Use DDD + número, ex.: 11 99999-8888." else null
        error = if (name.isBlank()) "Digite o nome da loja." else null
        if (normalized == null || error != null || saving) return
        saving = true
        viewModelScope.launch {
            try {
                repository.save(ShopSettings(name = name, phone = normalized))
                saved = true
            } catch (e: Exception) {
                error = friendlyError(e)
            } finally {
                saving = false
            }
        }
    }

    /** "Trocar senha", or "Criar senha" for an account that only signs in with Google. */
    var hasPassword by mutableStateOf(auth.hasPassword)
        private set
    var newPassword by mutableStateOf("")
    var confirmPassword by mutableStateOf("")
    var passwordError by mutableStateOf<String?>(null)
        private set
    var changingPassword by mutableStateOf(false)
        private set
    /** Shown under the row after a change, until the screen closes. */
    var passwordNotice by mutableStateOf<String?>(null)
        private set

    fun resetPasswordForm() {
        newPassword = ""
        confirmPassword = ""
        passwordError = null
    }

    fun changePassword(onDone: () -> Unit) {
        if (changingPassword) return
        passwordError = when {
            newPassword.length < AuthGateway.MIN_PASSWORD_LENGTH ->
                "A senha precisa ter pelo menos ${AuthGateway.MIN_PASSWORD_LENGTH} caracteres."
            newPassword != confirmPassword -> "As duas senhas não são iguais."
            else -> null
        }
        if (passwordError != null) return
        changingPassword = true
        viewModelScope.launch {
            try {
                auth.changePassword(newPassword)
                passwordNotice = if (hasPassword) "Senha trocada." else "Senha criada. Agora você também pode entrar com e-mail e senha."
                hasPassword = true
                resetPasswordForm()
                onDone()
            } catch (e: Exception) {
                passwordError = friendlyError(e)
            } finally {
                changingPassword = false
            }
        }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignOut: (() -> Unit)?,
    /** Null in demo mode. Calls back with a message when the deletion fails. */
    onDeleteAccount: (((String) -> Unit) -> Unit)?,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var editPassword by remember { mutableStateOf(false) }
    if (editPassword) {
        ChangePasswordDialog(viewModel, onDismiss = {
            if (!viewModel.changingPassword) {
                editPassword = false
                viewModel.resetPasswordForm()
            }
        }, onDone = { editPassword = false })
    }
    var deleting by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    if (confirmDelete && onDeleteAccount != null) {
        DeleteAccountDialog(
            deleting = deleting,
            error = deleteError,
            onConfirm = {
                deleting = true
                deleteError = null
                onDeleteAccount { message ->
                    deleting = false
                    deleteError = message
                }
            },
            onDismiss = { if (!deleting) confirmDelete = false },
        )
    }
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
                viewModel.error?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = AppTheme.colors.dangerText,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    )
                }
                PrimaryButton(
                    when {
                        viewModel.saving -> "Salvando..."
                        viewModel.saved -> "Salvo"
                        else -> "Salvar"
                    },
                    onClick = viewModel::save,
                    enabled = !viewModel.saving,
                    icon = if (viewModel.saved && !viewModel.saving) AppIcons.Check else null,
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
                        Modifier.fillMaxWidth().clickable { editPassword = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.Lock, contentDescription = null, tint = AppTheme.colors.ink, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (viewModel.hasPassword) "Trocar senha" else "Criar senha",
                                color = AppTheme.colors.ink,
                                style = MaterialTheme.typography.labelLarge,
                            )
                            viewModel.passwordNotice?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted)
                            }
                        }
                        Icon(AppIcons.ChevronRight, contentDescription = null, tint = AppTheme.colors.muted, modifier = Modifier.size(18.dp))
                    }
                    RowDivider()
                    Row(
                        Modifier.fillMaxWidth().clickable(onClick = onSignOut).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.SignOut, contentDescription = null, tint = AppTheme.colors.dangerText, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Sair da conta", color = AppTheme.colors.dangerText, style = MaterialTheme.typography.labelLarge)
                    }
                    if (onDeleteAccount != null) {
                        RowDivider()
                        Row(
                            Modifier.fillMaxWidth().clickable { confirmDelete = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(AppIcons.Trash, contentDescription = null, tint = AppTheme.colors.muted, modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Excluir conta", color = AppTheme.colors.muted, style = MaterialTheme.typography.labelLarge)
                        }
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
        }
    }
}

@Composable
private fun ChangePasswordDialog(viewModel: SettingsViewModel, onDismiss: () -> Unit, onDone: () -> Unit) {
    val creating = !viewModel.hasPassword
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (creating) "Criar senha" else "Trocar senha") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (creating) {
                    Text(
                        "Com uma senha, você também pode entrar com o seu e-mail, além do Google.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = viewModel.newPassword,
                    onValueChange = { viewModel.newPassword = it },
                    label = { Text("Nova senha") },
                    supportingText = { Text("Pelo menos ${AuthGateway.MIN_PASSWORD_LENGTH} caracteres") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = viewModel.confirmPassword,
                    onValueChange = { viewModel.confirmPassword = it },
                    label = { Text("Repita a nova senha") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth(),
                )
                viewModel.passwordError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = AppTheme.colors.dangerText)
                }
            }
        },
        confirmButton = {
            DialogConfirmButton(
                "Salvar senha",
                onClick = { viewModel.changePassword(onDone) },
                enabled = viewModel.newPassword.isNotEmpty() && viewModel.confirmPassword.isNotEmpty(),
                busy = viewModel.changingPassword,
            )
        },
        dismissButton = { DialogDismissButton("Cancelar", onClick = onDismiss, enabled = !viewModel.changingPassword) },
    )
}

@Composable
private fun DeleteAccountDialog(deleting: Boolean, error: String?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Excluir sua conta?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Isso apaga para sempre a sua loja, clientes, vendas, pagamentos e produtos. Não dá para desfazer.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = AppTheme.colors.dangerText)
                }
            }
        },
        confirmButton = { DialogConfirmButton("Excluir para sempre", onClick = onConfirm, busy = deleting, danger = true) },
        dismissButton = { DialogDismissButton("Cancelar", onClick = onDismiss, enabled = !deleting) },
    )
}
