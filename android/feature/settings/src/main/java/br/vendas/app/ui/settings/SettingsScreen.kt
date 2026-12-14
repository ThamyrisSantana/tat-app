package br.vendas.app.ui.settings

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.export.DataExport
import br.vendas.app.data.export.ExportLabels
import br.vendas.app.ui.common.LegalPages
import br.vendas.app.ui.common.openWebPage
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.ButtonShape
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.DialogConfirmButton
import br.vendas.app.ui.design.DialogDismissButton
import br.vendas.app.ui.design.DialogTitle
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.FormField
import br.vendas.app.ui.design.GroupLabel
import br.vendas.app.ui.design.MenuRow
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import java.io.File
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.util.Locale

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSignOut: (() -> Unit)?,
    /** Null in demo mode. Calls back with a message when the deletion fails. */
    onDeleteAccount: (((String) -> Unit) -> Unit)?,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val today = today()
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
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            GroupLabel(stringResource(R.string.settings_your_shop))
            Panel(contentPadding = PaddingValues(16.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                FormField(
                    label = stringResource(R.string.field_shop_name),
                    value = viewModel.name,
                    onValueChange = { viewModel.name = it },
                    placeholder = stringResource(R.string.field_shop_name_placeholder),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                ReceiptNamePreview(viewModel.name, Modifier.padding(top = 12.dp))
                FormField(
                    label = stringResource(R.string.field_shop_phone_label),
                    optionalNote = stringResource(R.string.field_optional),
                    value = viewModel.phone,
                    onValueChange = viewModel::updatePhone,
                    error = viewModel.phoneError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.padding(top = 14.dp),
                )
                viewModel.error?.let { ErrorText(it, Modifier.padding(start = 4.dp, top = 8.dp)) }
                PrimaryButton(
                    when {
                        viewModel.saving -> stringResource(R.string.action_saving)
                        viewModel.saved -> stringResource(R.string.action_saved)
                        else -> stringResource(R.string.action_save)
                    },
                    onClick = viewModel::save,
                    enabled = !viewModel.saving,
                    icon = if (viewModel.saved && !viewModel.saving) AppIcons.Check else null,
                    dark = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                )
            }
            val reminder by viewModel.reminder.collectAsStateWithLifecycle()
            GroupLabel(stringResource(R.string.reminder_section))
            ReminderPanel(
                reminder,
                onEnabledChange = viewModel::setReminderEnabled,
                onHourChange = viewModel::changeReminderHour,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            if (onSignOut != null) {
                GroupLabel(stringResource(R.string.settings_account))
                Panel(contentPadding = PaddingValues(vertical = 4.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                    MenuRow(
                        icon = AppIcons.Lock,
                        label = stringResource(if (viewModel.hasPassword) R.string.password_change else R.string.password_create),
                        supporting = viewModel.passwordNotice,
                        showArrow = true,
                        onClick = { editPassword = true },
                    )
                    RowDivider()
                    MenuRow(
                        icon = AppIcons.Download,
                        label = stringResource(if (viewModel.exporting) R.string.settings_exporting else R.string.settings_export_data),
                        supporting = viewModel.exportError,
                        showArrow = true,
                        onClick = { exportData(context, viewModel, today) },
                    )
                    RowDivider()
                    MenuRow(icon = AppIcons.SignOut, label = stringResource(R.string.settings_sign_out), tone = Tone.DANGER, onClick = onSignOut)
                    if (onDeleteAccount != null) {
                        RowDivider()
                        MenuRow(
                            icon = AppIcons.Trash,
                            label = stringResource(R.string.settings_delete_account),
                            tone = Tone.NEUTRAL,
                            onClick = { confirmDelete = true },
                        )
                    }
                }
            }
            GroupLabel(stringResource(R.string.settings_about))
            Panel {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BrandLogo(height = 34.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        stringResource(R.string.brand_line),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.muted,
                        modifier = Modifier.weight(1f),
                    )
                    Text(stringResource(R.string.settings_version, viewModel.versionName), style = MaterialTheme.typography.labelMedium, color = AppTheme.colors.muted)
                }
                if (onSignOut == null) {
                    Text(
                        stringResource(R.string.settings_demo),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppTheme.colors.muted,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            Panel(contentPadding = PaddingValues(vertical = 4.dp)) {
                MenuRow(
                    icon = AppIcons.Info,
                    label = stringResource(R.string.legal_terms),
                    showArrow = true,
                    onClick = { openWebPage(context, LegalPages.TERMS) },
                )
                RowDivider()
                MenuRow(
                    icon = AppIcons.Lock,
                    label = stringResource(R.string.legal_privacy),
                    showArrow = true,
                    onClick = { openWebPage(context, LegalPages.PRIVACY) },
                )
            }
        }
    }
}

/** "No comprovante aparece: Ateliê da Ana", in a grey box under the business name. */
@Composable
private fun ReceiptNamePreview(name: String, modifier: Modifier = Modifier) {
    val colors = AppTheme.colors
    val onReceipt = stringResource(R.string.settings_on_receipt)
    val nameFallback = stringResource(R.string.settings_shop_name_fallback)
    Row(
        modifier.fillMaxWidth().clip(ButtonShape).background(colors.sunken).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(AppIcons.Receipt, contentDescription = null, tint = colors.inverseCard, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            buildAnnotatedString {
                append(onReceipt)
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.ink)) {
                    append(name.trim().ifEmpty { nameFallback })
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.muted,
        )
    }
}

@Composable
private fun ChangePasswordDialog(viewModel: SettingsViewModel, onDismiss: () -> Unit, onDone: () -> Unit) {
    val creating = !viewModel.hasPassword
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppTheme.colors.card,
        title = {
            DialogTitle(
                stringResource(if (creating) R.string.password_create else R.string.password_change),
                onClose = if (viewModel.changingPassword) null else onDismiss,
            )
        },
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
                viewModel.passwordError?.let { ErrorText(it) }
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

/** Builds the .zip of spreadsheets in the app's cache and opens the share sheet with it. */
private fun exportData(context: Context, viewModel: SettingsViewModel, today: LocalDate) {
    val res = context.resources
    val (yes, no) = res.getStringArray(R.array.export_yes_no)
    val labels = ExportLabels(
        fileNames = res.getStringArray(R.array.export_file_names).toList(),
        customerColumns = res.getStringArray(R.array.export_customer_columns).toList(),
        productColumns = res.getStringArray(R.array.export_product_columns).toList(),
        saleColumns = res.getStringArray(R.array.export_sale_columns).toList(),
        itemColumns = res.getStringArray(R.array.export_item_columns).toList(),
        installmentColumns = res.getStringArray(R.array.export_installment_columns).toList(),
        paymentColumns = res.getStringArray(R.array.export_payment_columns).toList(),
        yes = yes,
        no = no,
        customerStatus = res.getStringArray(R.array.export_customer_status).toList(),
        paymentTypes = res.getStringArray(R.array.export_payment_types).toList(),
        // Spreadsheets that write 1,50 expect columns split by ';'.
        separator = if (DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator == ',') ';' else ',',
        decimalMark = DecimalFormatSymbols.getInstance(Locale.getDefault()).decimalSeparator,
    )
    val fileName = DataExport.fileName(context.getString(R.string.export_file_prefix), today)
    viewModel.export(File(context.cacheDir, "exports"), fileName, labels) { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.export_share)))
    }
}

@Composable
private fun DeleteAccountDialog(deleting: Boolean, error: String?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.delete_account_title),
        message = stringResource(R.string.delete_account_body),
        confirmText = stringResource(R.string.delete_account_confirm),
        dismissText = stringResource(R.string.action_cancel),
        icon = AppIcons.Trash,
        busy = deleting,
        error = error,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
