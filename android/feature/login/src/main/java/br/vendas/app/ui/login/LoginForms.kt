package br.vendas.app.ui.login

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.then
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.ui.common.LegalPages
import br.vendas.app.ui.common.openWebPage
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.ButtonShape
import br.vendas.app.ui.design.ErrorText
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.NoteBox
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.TextLink
import br.vendas.app.ui.design.Tone
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme

/** Error in red, or good news in a blue box. A Google error shows under the Google button instead. */
@Composable
private fun Feedback(viewModel: LoginViewModel) {
    viewModel.error?.takeUnless { viewModel.errorFromGoogle }?.let { ErrorText(it) }
    if (viewModel.error == null) viewModel.notice?.let { NoteBox(it) }
}

@Composable
private fun SubmitButton(text: String, busyText: String, viewModel: LoginViewModel, onClick: () -> Unit) {
    PrimaryButton(
        text = if (viewModel.busy) busyText else text,
        onClick = onClick,
        enabled = !viewModel.busy,
        dark = true,
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 56.dp),
    )
}

/** "Ao continuar, você concorda com…" with links to the terms of use and the privacy policy. */
@Composable
private fun LegalLine() {
    val context = LocalContext.current
    Text(
        stringResource(R.string.legal_agree),
        style = MaterialTheme.typography.bodySmall,
        color = AppTheme.colors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        TextLink(stringResource(R.string.legal_terms), onClick = { openWebPage(context, LegalPages.TERMS) })
        TextLink(stringResource(R.string.legal_privacy), onClick = { openWebPage(context, LegalPages.PRIVACY) })
    }
}

/** "Ainda não tem conta? Criar conta" */
@Composable
private fun SwitchLine(question: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(question, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted)
        TextLink(action, onClick = onClick)
    }
}

@Composable
internal fun ColumnScope.SignInForm(viewModel: LoginViewModel) {
    FormTitle(stringResource(R.string.signin_title))
    GoogleOption(viewModel, dividerText = stringResource(R.string.signin_divider))
    EmailField(viewModel.email, ImeAction.Next)
    PasswordField(viewModel.password, stringResource(R.string.field_password), onDone = viewModel::signIn)
    TextLink(
        stringResource(R.string.forgot_link),
        onClick = { viewModel.open(AuthStep.FORGOT_PASSWORD) },
        modifier = Modifier.align(Alignment.End).offset(y = (-6).dp),
    )
    Feedback(viewModel)
    SubmitButton(stringResource(R.string.signin_button), stringResource(R.string.signin_busy), viewModel, viewModel::signIn)
    SwitchLine(stringResource(R.string.signin_no_account), stringResource(R.string.signin_create_account)) { viewModel.open(AuthStep.SIGN_UP) }
    LegalLine()
}

@Composable
internal fun ColumnScope.SignUpForm(viewModel: LoginViewModel) {
    FormTitle(stringResource(R.string.signup_form_title))
    GoogleOption(viewModel, dividerText = stringResource(R.string.signup_divider))
    EmailField(viewModel.email, ImeAction.Next)
    PasswordField(
        viewModel.password,
        stringResource(R.string.field_create_password),
        onDone = viewModel::signUp,
        hint = stringResource(R.string.password_hint, AuthGateway.MIN_PASSWORD_LENGTH),
    )
    Feedback(viewModel)
    SubmitButton(stringResource(R.string.signup_button), stringResource(R.string.signup_busy), viewModel, viewModel::signUp)
    SwitchLine(stringResource(R.string.signup_has_account), stringResource(R.string.signin_button)) { viewModel.open(AuthStep.SIGN_IN) }
    LegalLine()
}

@Composable
internal fun ColumnScope.ForgotPasswordForm(viewModel: LoginViewModel) {
    FormTitle(stringResource(R.string.forgot_form_title))
    EmailField(viewModel.email, ImeAction.Done, onDone = viewModel::sendResetCode)
    Feedback(viewModel)
    SubmitButton(stringResource(R.string.forgot_send_code), stringResource(R.string.forgot_sending), viewModel, viewModel::sendResetCode)
}

/** Code from the e-mail, plus the new password when resetting it. */
@Composable
internal fun ColumnScope.CodeForm(viewModel: LoginViewModel, askNewPassword: Boolean) {
    val submit = if (askNewPassword) viewModel::resetPassword else viewModel::confirmEmail
    FormTitle(stringResource(R.string.code_form_title))
    OutlinedTextField(
        shape = FieldShape,
        colors = fieldColors(),
        state = viewModel.code,
        placeholder = { Text("000000", textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
        textStyle = AppTheme.type.heroAmount.copy(fontSize = 26.sp, letterSpacing = 6.sp, textAlign = TextAlign.Center, color = AppTheme.colors.ink),
        lineLimits = TextFieldLineLimits.SingleLine,
        inputTransformation = InputTransformation.maxLength(10).then(DigitsOnly),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = if (askNewPassword) ImeAction.Next else ImeAction.Done,
        ),
        onKeyboardAction = { if (askNewPassword) it() else submit() },
        modifier = Modifier.fillMaxWidth(),
    )
    if (askNewPassword) {
        PasswordField(
            viewModel.password,
            stringResource(R.string.field_new_password),
            onDone = submit,
            hint = stringResource(R.string.password_hint, AuthGateway.MIN_PASSWORD_LENGTH),
        )
    }
    Feedback(viewModel)
    SubmitButton(
        stringResource(if (askNewPassword) R.string.code_save_password else R.string.code_confirm),
        stringResource(R.string.code_checking),
        viewModel,
        submit,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        if (viewModel.resendIn > 0) {
            Text(
                stringResource(R.string.code_resend_in, viewModel.resendIn),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = AppTheme.colors.muted,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        } else {
            TextLink(stringResource(R.string.code_resend), onClick = viewModel::resendCode)
        }
    }
    Text(
        stringResource(R.string.code_spam_hint),
        style = MaterialTheme.typography.bodySmall,
        color = AppTheme.colors.muted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * "Continuar com Google" at the top of the form, then a divider ([dividerText]) before the e-mail
 * fields. Shows only when the build has a Google client ID.
 */
@Composable
private fun GoogleOption(viewModel: LoginViewModel, dividerText: String) {
    if (!viewModel.googleEnabled) return
    val context = LocalContext.current
    val colors = AppTheme.colors
    OutlinedButton(
        onClick = { viewModel.signInWithGoogle { clientId -> requestGoogleToken(context, clientId) } },
        enabled = !viewModel.busy,
        shape = ButtonShape,
        border = BorderStroke(1.dp, colors.fieldBorder),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.card, contentColor = colors.ink),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        Image(painterResource(R.drawable.ic_google), contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.google_continue), style = MaterialTheme.typography.labelLarge)
    }
    // Right under the button that was tapped, in a red box, so it is seen without scrolling.
    viewModel.error?.takeIf { viewModel.errorFromGoogle }?.let {
        NoteBox(
            it,
            tone = Tone.DANGER,
            icon = AppIcons.Warning,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f).height(1.dp).background(colors.divider))
        Text(dividerText, style = MaterialTheme.typography.bodySmall, color = colors.muted, modifier = Modifier.padding(horizontal = 12.dp))
        Box(Modifier.weight(1f).height(1.dp).background(colors.divider))
    }
}

/** Keeps only digits, so a pasted "123 456" still works. */
private val DigitsOnly = InputTransformation {
    val digits = asCharSequence().filter(Char::isDigit).toString()
    if (digits.length != length) replace(0, length, digits)
}
