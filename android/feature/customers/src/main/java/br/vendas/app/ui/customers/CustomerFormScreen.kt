package br.vendas.app.ui.customers

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import br.vendas.app.core.ui.R
import br.vendas.app.ui.common.ErrorBox
import br.vendas.app.ui.common.LoadingBox
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.Avatar
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.ConfirmDialog
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.FormField
import br.vendas.app.ui.design.IconBadge
import br.vendas.app.ui.design.Panel
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.plan.PlanLimitDialog
import br.vendas.app.ui.theme.AppTheme

/**
 * Creates a customer or edits one, depending on the route. [onSaved] gets the
 * customer id; [onRemoved] is called after the customer is removed.
 */
@Composable
fun CustomerFormScreen(
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    onRemoved: () -> Unit,
    onOpenPro: () -> Unit,
    viewModel: CustomerFormViewModel = hiltViewModel(),
) {
    val customerId = viewModel.customerId
    var confirmRemove by remember { mutableStateOf(false) }
    var confirmAnonymize by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel.finished) {
        when (val result = viewModel.finished) {
            null -> Unit
            "" -> onRemoved()
            else -> onSaved(result)
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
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
        viewModel.loadFailure?.let {
            ErrorBox(it, viewModel::load)
            return@Column
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            PreviewCard(viewModel.name)
            Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                FormField(
                    label = stringResource(R.string.field_name),
                    value = viewModel.name,
                    onValueChange = viewModel::updateName,
                    placeholder = stringResource(R.string.customer_name_placeholder),
                    error = viewModel.nameError,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                FormField(
                    label = stringResource(R.string.field_whatsapp),
                    value = viewModel.phone,
                    onValueChange = viewModel::updatePhone,
                    placeholder = stringResource(R.string.field_whatsapp_placeholder),
                    hint = stringResource(R.string.customer_phone_hint),
                    error = viewModel.phoneError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    leading = { CountryCodeBox() },
                )
                FormField(
                    label = stringResource(R.string.field_notes),
                    labelNote = stringResource(R.string.field_optional),
                    value = viewModel.notes,
                    onValueChange = { viewModel.notes = it },
                    placeholder = stringResource(R.string.customer_notes_placeholder),
                    minLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
            if (customerId != null) {
                OtherActions(
                    enabled = !viewModel.saving,
                    onRemove = { confirmRemove = true },
                    onAnonymize = { confirmAnonymize = true },
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
            viewModel.generalError?.let { ErrorText(it, Modifier.padding(top = 12.dp)) }
            Spacer(Modifier.height(20.dp))
        }
        SaveBar(
            text = stringResource(if (customerId == null) R.string.customer_save else R.string.customer_save_changes),
            onClick = viewModel::save,
            loading = viewModel.saving,
        )
    }

    if (viewModel.limitReached) {
        PlanLimitDialog(
            onSeePro = {
                viewModel.dismissLimit()
                onOpenPro()
            },
            onDismiss = viewModel::dismissLimit,
        )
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

    if (confirmAnonymize) {
        ConfirmDialog(
            title = stringResource(R.string.customer_anonymize_title, viewModel.name.trim()),
            message = stringResource(R.string.customer_anonymize_body),
            confirmText = stringResource(R.string.customer_anonymize_confirm),
            dismissText = stringResource(R.string.action_cancel),
            icon = AppIcons.Trash,
            busy = viewModel.saving,
            error = viewModel.generalError,
            onConfirm = viewModel::anonymize,
            onDismiss = { if (!viewModel.saving) confirmAnonymize = false },
        )
    }
}

/** How the customer shows in the list: the initials (or "?" while there is no name yet), the name and a caption. */
@Composable
private fun PreviewCard(name: String) {
    val colors = AppTheme.colors
    Panel(Modifier.semantics(mergeDescendants = true) {}) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (name.isBlank()) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(colors.infoBg), contentAlignment = Alignment.Center) {
                    Text("?", style = MaterialTheme.typography.titleLarge, color = colors.infoText)
                }
            } else {
                Avatar(name, size = 56.dp)
            }
            Column(Modifier.padding(start = 14.dp)) {
                Text(
                    name.trim().ifEmpty { stringResource(R.string.customer_new_name) },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (name.isBlank()) colors.muted else colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(R.string.customer_preview_hint), style = MaterialTheme.typography.bodySmall, color = colors.muted)
            }
        }
    }
}

/**
 * The "+55" beside the WhatsApp field. Only a reminder that the number is Brazilian: what is typed
 * is still checked by [br.vendas.app.domain.PhoneNumbers], which also accepts "+55 21 …".
 */
@Composable
private fun CountryCodeBox() {
    val colors = AppTheme.colors
    Box(
        Modifier
            .heightIn(min = 56.dp)
            .clip(FieldShape)
            .background(colors.card)
            .border(1.dp, colors.fieldBorder, FieldShape)
            .padding(horizontal = 16.dp)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text("+55", style = MaterialTheme.typography.bodyLarge, color = colors.muted, modifier = Modifier.padding(vertical = 16.dp))
    }
}

/** "OUTRAS AÇÕES": removing the customer and erasing their personal data, each with what it does. */
@Composable
private fun OtherActions(enabled: Boolean, onRemove: () -> Unit, onAnonymize: () -> Unit, modifier: Modifier = Modifier) {
    val locale = LocalLocale.current.platformLocale
    Column(modifier) {
        // Same look as GroupTitle in Nova venda (moving to the design system in the Ajustes PR).
        Text(
            stringResource(R.string.customer_other_actions).uppercase(locale),
            style = AppTheme.type.overline.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.06.em),
            color = AppTheme.colors.muted,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() },
        )
        Panel(contentPadding = PaddingValues(0.dp)) {
            DangerActionRow(
                icon = AppIcons.PersonRemoved,
                title = stringResource(R.string.customer_remove),
                subtitle = stringResource(R.string.customer_remove_summary),
                enabled = enabled,
                onClick = onRemove,
            )
            HorizontalDivider(color = AppTheme.colors.track)
            DangerActionRow(
                icon = AppIcons.Trash,
                title = stringResource(R.string.customer_anonymize),
                subtitle = stringResource(R.string.customer_anonymize_summary),
                enabled = enabled,
                onClick = onAnonymize,
            )
        }
    }
}

@Composable
private fun DangerActionRow(icon: ImageVector, title: String, subtitle: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, Tone.DANGER, size = 40.dp)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = colors.dangerText)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted)
        }
        Icon(AppIcons.ChevronRight, contentDescription = null, tint = colors.faint, modifier = Modifier.size(20.dp))
    }
}

/** The save button on a flat white bar at the bottom, above the keyboard, as in Nova venda. */
@Composable
private fun SaveBar(text: String, onClick: () -> Unit, loading: Boolean) {
    val colors = AppTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .shadow(12.dp, RectangleShape, ambientColor = colors.ink, spotColor = colors.ink)
            .background(colors.card)
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
    ) {
        PrimaryButton(
            text = text,
            onClick = onClick,
            loading = loading,
            dark = true,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        )
    }
}
