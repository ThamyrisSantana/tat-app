package br.vendas.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.BuildConfig
import br.vendas.app.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.SettingsRepository
import br.vendas.app.data.ShopSettings
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.DialogConfirmButton
import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SectionHeader
import br.vendas.app.ui.design.fieldColors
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
        phoneError = if (normalized == null) AppText.get(R.string.phone_invalid) else null
        error = if (name.isBlank()) AppText.get(R.string.shop_name_required) else null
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
                AppText.get(R.string.password_too_short, AuthGateway.MIN_PASSWORD_LENGTH)
            newPassword != confirmPassword -> AppText.get(R.string.passwords_differ)
            else -> null
        }
        if (passwordError != null) return
        changingPassword = true
        viewModelScope.launch {
            try {
                auth.changePassword(newPassword)
                passwordNotice = AppText.get(if (hasPassword) R.string.password_changed else R.string.password_created)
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
        ScreenHeader(stringResource(R.string.settings_title), onBack = onBack)
        Column(
            Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Panel {
                SectionHeader(stringResource(R.string.settings_your_shop))
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = viewModel.name,
                    onValueChange = { viewModel.name = it },
                    label = { Text(stringResource(R.string.field_shop_name)) },
                    placeholder = { Text(stringResource(R.string.field_shop_name_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                Row(Modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(AppIcons.Receipt, contentDescription = null, tint = AppTheme.colors.muted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    val onReceipt = stringResource(R.string.settings_on_receipt)
                    val nameFallback = stringResource(R.string.settings_shop_name_fallback)
                    Text(
                        buildAnnotatedString {
                            append(onReceipt)
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = AppTheme.colors.inverseCard)) {
                                append(viewModel.name.trim().ifEmpty { nameFallback })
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
                    label = { Text(stringResource(R.string.field_shop_phone)) },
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
                        viewModel.saving -> stringResource(R.string.action_saving)
                        viewModel.saved -> stringResource(R.string.action_saved)
                        else -> stringResource(R.string.action_save)
                    },
                    onClick = viewModel::save,
                    enabled = !viewModel.saving,
                    icon = if (viewModel.saved && !viewModel.saving) AppIcons.Check else null,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
            }
            Panel(contentPadding = PaddingValues(top = 16.dp)) {
                SectionHeader(stringResource(R.string.settings_about), modifier = Modifier.padding(horizontal = 16.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BrandLogo(height = 34.dp)
                    Spacer(Modifier.weight(1f))
                    Text(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = AppTheme.colors.muted)
                }
                RowDivider()
                if (onSignOut != null) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { editPassword = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.Lock, contentDescription = null, tint = AppTheme.colors.ink, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                stringResource(if (viewModel.hasPassword) R.string.password_change else R.string.password_create),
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
                        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onSignOut).padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(AppIcons.SignOut, contentDescription = null, tint = AppTheme.colors.dangerText, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.settings_sign_out), color = AppTheme.colors.dangerText, style = MaterialTheme.typography.labelLarge)
                    }
                    if (onDeleteAccount != null) {
                        RowDivider()
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button) { confirmDelete = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(AppIcons.Trash, contentDescription = null, tint = AppTheme.colors.muted, modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.settings_delete_account), color = AppTheme.colors.muted, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                } else {
                    Text(
                        stringResource(R.string.settings_demo),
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
        title = { Text(stringResource(if (creating) R.string.password_create else R.string.password_change)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (creating) {
                    Text(
                        stringResource(R.string.password_create_explainer),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                OutlinedTextField(
                    shape = FieldShape,
                    colors = fieldColors(),
                    value = viewModel.newPassword,
                    onValueChange = { viewModel.newPassword = it },
                    label = { Text(stringResource(R.string.field_new_password)) },
                    supportingText = { Text(stringResource(R.string.password_hint, AuthGateway.MIN_PASSWORD_LENGTH)) },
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
                    label = { Text(stringResource(R.string.field_repeat_password)) },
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
                stringResource(R.string.password_save),
                onClick = { viewModel.changePassword(onDone) },
                enabled = viewModel.newPassword.isNotEmpty() && viewModel.confirmPassword.isNotEmpty(),
                busy = viewModel.changingPassword,
            )
        },
        dismissButton = { DialogDismissButton(stringResource(R.string.action_cancel), onClick = onDismiss, enabled = !viewModel.changingPassword) },
    )
}

@Composable
private fun DeleteAccountDialog(deleting: Boolean, error: String?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_account_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    stringResource(R.string.delete_account_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                error?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = AppTheme.colors.dangerText)
                }
            }
        },
        confirmButton = { DialogConfirmButton(stringResource(R.string.delete_account_confirm), onClick = onConfirm, busy = deleting, danger = true) },
        dismissButton = { DialogDismissButton(stringResource(R.string.action_cancel), onClick = onDismiss, enabled = !deleting) },
    )
}
