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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import br.vendas.app.domain.SubscriptionStatus
import br.vendas.app.ui.common.LegalPages
import br.vendas.app.ui.common.openWebPage
import br.vendas.app.ui.common.today
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.AppSheet
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.FormField
import br.vendas.app.ui.design.GroupTitle
import br.vendas.app.ui.design.MenuRow
import br.vendas.app.ui.design.NoteBox
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.RowDivider
import br.vendas.app.ui.design.ScreenHeader
import br.vendas.app.ui.design.SheetActions
import br.vendas.app.ui.design.TextLink
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.plan.PLAY_SUBSCRIPTIONS_URL
import br.vendas.app.ui.plan.planName
import br.vendas.app.ui.plan.planStatusText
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
    onOpenPro: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val today = today()
    val plan by viewModel.plan.collectAsStateWithLifecycle()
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
            // Only one that would go on being charged.
            subscribed = plan.subscription?.let { it.status != SubscriptionStatus.CANCELED } == true,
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
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            SettingsGroup(stringResource(R.string.settings_your_shop)) {
                ShopPanel(viewModel)
            }
            if (plan.proEnabled) {
                SettingsGroup(stringResource(R.string.plan_section)) {
                    Panel(contentPadding = PaddingValues(0.dp)) {
                        MenuRow(
                            icon = AppIcons.Wallet,
                            label = planName(plan),
                            supporting = planStatusText(plan),
                            showArrow = true,
                            onClick = onOpenPro,
                        )
                    }
                }
            }
            SettingsGroup(stringResource(R.string.reminder_section)) {
                val reminder by viewModel.reminder.collectAsStateWithLifecycle()
                ReminderPanel(reminder, onEnabledChange = viewModel::setReminderEnabled, onHourChange = viewModel::changeReminderHour)
            }
            if (onSignOut != null) {
                SettingsGroup(stringResource(R.string.settings_account)) {
                    Panel(contentPadding = PaddingValues(0.dp)) {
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
                            supporting = viewModel.exportError ?: stringResource(R.string.settings_export_data_hint),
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
            }
            SettingsGroup(stringResource(R.string.settings_about)) {
                AboutPanel(viewModel.versionName, demo = onSignOut == null)
            }
        }
    }
}

/** A grey upper-case title ("SEU NEGÓCIO") over its white card, as in the owner's design. */
@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupTitle(title, Modifier.padding(start = 4.dp))
        content()
    }
}

/** The business name and WhatsApp that go on the receipt, with a grey line showing the name as it will appear. */
@Composable
private fun ShopPanel(viewModel: SettingsViewModel) {
    val colors = AppTheme.colors
    Panel {
        FormField(
            label = stringResource(R.string.field_shop_name),
            value = viewModel.name,
            onValueChange = { viewModel.name = it },
            placeholder = stringResource(R.string.field_shop_name_placeholder),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        )
        Row(
            Modifier
                .padding(top = 12.dp)
                .fillMaxWidth()
                .clip(FieldShape)
                .background(colors.sunken)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Receipt, contentDescription = null, tint = colors.inkSoft, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            val onReceipt = stringResource(R.string.settings_on_receipt)
            val nameFallback = stringResource(R.string.settings_shop_name_fallback)
            Text(
                buildAnnotatedString {
                    append(onReceipt)
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = colors.ink)) {
                        append(viewModel.name.trim().ifEmpty { nameFallback })
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                color = colors.inkSoft,
            )
        }
        FormField(
            label = stringResource(R.string.field_shop_phone),
            value = viewModel.phone,
            onValueChange = viewModel::updatePhone,
            error = viewModel.phoneError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.padding(top = 16.dp),
        )
        viewModel.error?.let { ErrorText(it, Modifier.padding(start = 4.dp, top = 8.dp)) }
        PrimaryButton(
            stringResource(if (viewModel.saved) R.string.action_saved else R.string.action_save),
            onClick = viewModel::save,
            loading = viewModel.saving,
            dark = true,
            icon = if (viewModel.saved && !viewModel.saving) AppIcons.Check else null,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )
    }
}

/** The logo, the brand line and the version, then the terms and the privacy policy. */
@Composable
private fun AboutPanel(versionName: String, demo: Boolean) {
    val context = LocalContext.current
    val colors = AppTheme.colors
    Panel(contentPadding = PaddingValues(0.dp)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandLogo(height = 34.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                stringResource(R.string.brand_line),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                modifier = Modifier.weight(1f),
            )
            Text(stringResource(R.string.settings_version, versionName), style = MaterialTheme.typography.labelMedium, color = colors.muted)
        }
        if (demo) {
            Text(
                stringResource(R.string.settings_demo),
                style = MaterialTheme.typography.bodySmall,
                color = colors.muted,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
        RowDivider()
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

@Composable
private fun ChangePasswordDialog(viewModel: SettingsViewModel, onDismiss: () -> Unit, onDone: () -> Unit) {
    val creating = !viewModel.hasPassword
    AppSheet(
        title = stringResource(if (creating) R.string.password_create else R.string.password_change),
        onDismiss = onDismiss,
        dismissible = !viewModel.changingPassword,
        footer = {
            SheetActions(
                dismissText = stringResource(R.string.action_cancel),
                onDismiss = onDismiss,
                confirmText = stringResource(R.string.password_save),
                onConfirm = { viewModel.changePassword(onDone) },
                confirmEnabled = viewModel.newPassword.isNotEmpty() && viewModel.confirmPassword.isNotEmpty(),
                busy = viewModel.changingPassword,
            )
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (creating) {
                Text(
                    stringResource(R.string.password_create_explainer),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppTheme.colors.muted,
                )
            }
            FormField(
                label = stringResource(R.string.field_new_password),
                value = viewModel.newPassword,
                onValueChange = { viewModel.newPassword = it },
                hint = stringResource(R.string.password_hint, AuthGateway.MIN_PASSWORD_LENGTH),
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            FormField(
                label = stringResource(R.string.field_repeat_password),
                value = viewModel.confirmPassword,
                onValueChange = { viewModel.confirmPassword = it },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            )
            viewModel.passwordError?.let { ErrorText(it) }
        }
    }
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
private fun DeleteAccountDialog(
    deleting: Boolean,
    error: String?,
    subscribed: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ConfirmDialog(
        title = stringResource(R.string.delete_account_title),
        message = stringResource(R.string.delete_account_body),
        confirmText = stringResource(R.string.delete_account_confirm),
        dismissText = stringResource(R.string.action_cancel),
        icon = AppIcons.Trash,
        busy = deleting,
        error = error,
        summary = if (subscribed) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    NoteBox(stringResource(R.string.delete_account_subscription), tone = Tone.WARNING, icon = AppIcons.Warning)
                    TextLink(stringResource(R.string.plan_manage), onClick = { openWebPage(context, PLAY_SUBSCRIPTIONS_URL) })
                }
            }
        } else {
            null
        },
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}
