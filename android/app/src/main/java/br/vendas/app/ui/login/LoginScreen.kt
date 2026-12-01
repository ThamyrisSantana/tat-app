package br.vendas.app.ui.login

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.EmailNotConfirmedException
import br.vendas.app.di.AppConfig
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.friendlyError
import br.vendas.app.ui.design.AppIcons
import br.vendas.app.ui.design.BrandLogo
import br.vendas.app.ui.design.BrandWatermark
import br.vendas.app.ui.design.ButtonShape
import br.vendas.app.ui.design.CircleIconButton
import br.vendas.app.ui.design.FieldShape
import br.vendas.app.ui.design.NoteBox
import br.vendas.app.ui.design.PrimaryButton
import br.vendas.app.ui.design.TextLink
import br.vendas.app.ui.design.fieldColors
import br.vendas.app.ui.theme.AppTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The screens shown before signing in. */
enum class AuthStep { SIGN_IN, SIGN_UP, CONFIRM_EMAIL, FORGOT_PASSWORD, RESET_PASSWORD }

/**
 * Sign in, sign up with an e-mail code, and password reset with an e-mail code.
 * Scoped to the activity, so a step that signs in finishes even after this screen goes away.
 */
@HiltViewModel
class LoginViewModel @Inject constructor(
    private val auth: AuthGateway,
    private val config: AppConfig,
) : ViewModel() {
    /** "Continuar com Google" shows only when the build has a Google client ID. */
    val googleEnabled = config.googleWebClientId.isNotBlank()

    val email = TextFieldState()
    val password = TextFieldState()
    val code = TextFieldState()

    var step by mutableStateOf(AuthStep.SIGN_IN)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Good news shown above the form ("we sent a new code"). */
    var notice by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** Seconds until another code can be requested. */
    var resendIn by mutableIntStateOf(0)
        private set
    private var countdown: Job? = null

    private val emailText get() = email.text.toString().trim()
    private val passwordText get() = password.text.toString()
    private val codeText get() = code.text.toString().trim()

    fun open(next: AuthStep) {
        error = null
        notice = null
        if (next == AuthStep.SIGN_UP || next == AuthStep.SIGN_IN) password.clearText()
        step = next
    }

    /** Returns false when there is nowhere to go back to (the sign-in screen). */
    fun back(): Boolean {
        open(
            when (step) {
                AuthStep.SIGN_IN -> return false
                AuthStep.RESET_PASSWORD -> AuthStep.FORGOT_PASSWORD
                else -> AuthStep.SIGN_IN
            },
        )
        return true
    }

    fun signIn() {
        if (emailText.isBlank() || passwordText.isBlank()) {
            error = AppText.get(R.string.login_fill_email_password)
            return
        }
        launchStep {
            try {
                auth.signIn(emailText, passwordText)
                done()
            } catch (e: EmailNotConfirmedException) {
                // The account exists but the code was never entered: send a fresh one.
                auth.resendSignUpCode(emailText)
                goToCode(AuthStep.CONFIRM_EMAIL, AppText.get(R.string.login_confirm_pending))
            }
        }
    }

    /** [requestToken] opens the account picker and returns null when it is closed. */
    fun signInWithGoogle(requestToken: suspend (webClientId: String) -> GoogleToken?) {
        launchStep {
            val token = requestToken(config.googleWebClientId) ?: return@launchStep
            auth.signInWithGoogle(token.idToken, token.rawNonce)
            done()
        }
    }

    fun signUp() {
        if (!validEmail() || !validNewPassword()) return
        launchStep {
            auth.signUp(emailText, passwordText)
            goToCode(AuthStep.CONFIRM_EMAIL, null)
        }
    }

    fun confirmEmail() {
        if (!validCode()) return
        launchStep {
            auth.confirmSignUp(emailText, codeText)
            done()
        }
    }

    fun sendResetCode() {
        if (!validEmail()) return
        launchStep {
            auth.sendPasswordReset(emailText)
            password.clearText()
            goToCode(AuthStep.RESET_PASSWORD, null)
        }
    }

    fun resetPassword() {
        if (!validCode() || !validNewPassword()) return
        launchStep {
            auth.resetPassword(emailText, codeText, passwordText)
            done()
        }
    }

    fun resendCode() {
        if (resendIn > 0) return
        launchStep {
            if (step == AuthStep.RESET_PASSWORD) auth.sendPasswordReset(emailText) else auth.resendSignUpCode(emailText)
            notice = AppText.get(R.string.login_new_code_sent, emailText)
            startCountdown()
        }
    }

    private fun goToCode(next: AuthStep, message: String?) {
        code.clearText()
        error = null
        notice = message
        step = next
        startCountdown()
    }

    /** Signed in: leave the screen clean for the next time it shows (after signing out). */
    private fun done() {
        password.clearText()
        code.clearText()
        error = null
        notice = null
        step = AuthStep.SIGN_IN
    }

    private fun startCountdown() {
        countdown?.cancel()
        resendIn = RESEND_SECONDS
        countdown = viewModelScope.launch {
            while (resendIn > 0) {
                delay(1_000)
                resendIn--
            }
        }
    }

    private fun validEmail(): Boolean {
        val ok = EMAIL.matches(emailText)
        if (!ok) error = AppText.get(R.string.login_invalid_email)
        return ok
    }

    private fun validNewPassword(): Boolean {
        val ok = passwordText.length >= AuthGateway.MIN_PASSWORD_LENGTH
        if (!ok) error = AppText.get(R.string.password_too_short, AuthGateway.MIN_PASSWORD_LENGTH)
        return ok
    }

    private fun validCode(): Boolean {
        val ok = codeText.length >= 6
        if (!ok) error = AppText.get(R.string.login_code_needed)
        return ok
    }

    private fun launchStep(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                error = friendlyError(e)
            } finally {
                busy = false
            }
        }
    }

    private companion object {
        const val RESEND_SECONDS = 60
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}

@Composable
fun LoginScreen(viewModel: LoginViewModel = hiltViewModel()) {
    BackHandler(enabled = viewModel.step != AuthStep.SIGN_IN) { viewModel.back() }
    val email = viewModel.email.text.toString().trim()
    when (viewModel.step) {
        AuthStep.SIGN_IN -> AuthLayout(hero = { BrandHero() }) { SignInForm(viewModel) }
        AuthStep.SIGN_UP -> AuthLayout(
            hero = {
                StepHero(
                    title = stringResource(R.string.signup_title),
                    subtitle = stringResource(R.string.signup_subtitle),
                    onBack = { viewModel.back() },
                )
            },
        ) { SignUpForm(viewModel) }
        AuthStep.CONFIRM_EMAIL -> AuthLayout(
            hero = { StepHero(stringResource(R.string.confirm_title), stringResource(R.string.confirm_subtitle, email), onBack = { viewModel.back() }) },
        ) { CodeForm(viewModel, askNewPassword = false) }
        AuthStep.FORGOT_PASSWORD -> AuthLayout(
            hero = {
                StepHero(
                    title = stringResource(R.string.forgot_title),
                    subtitle = stringResource(R.string.forgot_subtitle),
                    onBack = { viewModel.back() },
                )
            },
        ) { ForgotPasswordForm(viewModel) }
        AuthStep.RESET_PASSWORD -> AuthLayout(
            hero = { StepHero(stringResource(R.string.reset_title), stringResource(R.string.reset_subtitle, email), onBack = { viewModel.back() }) },
        ) { CodeForm(viewModel, askNewPassword = true) }
    }
}

/** Violet screen with the form on a white sheet at the bottom; scrolls above the keyboard. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthLayout(hero: @Composable ColumnScope.() -> Unit, form: @Composable ColumnScope.() -> Unit) {
    val colors = AppTheme.colors
    LightStatusBarIcons()
    BoxWithConstraints(Modifier.fillMaxSize().background(colors.inverseCard).imePadding()) {
        val scroll = rememberScrollState()
        val keyboardOpen = WindowInsets.isImeVisible
        LaunchedEffect(keyboardOpen, scroll.maxValue) {
            if (keyboardOpen) scroll.animateScrollTo(scroll.maxValue)
        }
        BrandWatermark(Modifier.align(Alignment.TopEnd).offset(x = 150.dp, y = (-90).dp), size = 420.dp, alpha = 0.12f)
        Column(Modifier.fillMaxSize().verticalScroll(scroll).heightIn(min = maxHeight)) {
            Column(
                Modifier.statusBarsPadding().padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                content = hero,
            )
            Spacer(Modifier.weight(1f))
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .background(colors.card)
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = form,
            )
        }
    }
}

@Composable
private fun BrandHero() {
    val colors = AppTheme.colors
    Box(Modifier.size(68.dp).clip(RoundedCornerShape(22.dp)).background(colors.card), contentAlignment = Alignment.Center) {
        BrandLogo(height = 48.dp)
    }
    val line1 = stringResource(R.string.hero_line1)
    val line2 = stringResource(R.string.hero_line2)
    Text(
        buildAnnotatedString {
            append(line1)
            withStyle(SpanStyle(color = colors.peachLight)) { append(line2) }
        },
        style = AppTheme.type.heroAmount.copy(fontSize = 32.sp, lineHeight = 36.sp),
        color = colors.onInverseCard,
        modifier = Modifier.semantics { heading() },
    )
    Text(
        stringResource(R.string.hero_tagline),
        style = MaterialTheme.typography.bodyLarge,
        color = colors.onInverseMuted,
    )
}

@Composable
private fun StepHero(title: String, subtitle: String, onBack: () -> Unit) {
    val colors = AppTheme.colors
    CircleIconButton(AppIcons.Back, contentDescription = stringResource(R.string.action_back), onClick = onBack)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            title,
            style = AppTheme.type.heroAmount.copy(fontSize = 28.sp, lineHeight = 34.sp),
            color = colors.onInverseCard,
            modifier = Modifier.semantics { heading() },
        )
        Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = colors.onInverseMuted)
    }
}

@Composable
private fun FormTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), color = AppTheme.colors.ink)
}

@Composable
private fun EmailField(state: TextFieldState, imeAction: ImeAction, onDone: () -> Unit = {}) {
    OutlinedTextField(
        shape = FieldShape,
        colors = fieldColors(),
        state = state,
        label = { Text(stringResource(R.string.field_email)) },
        placeholder = { Text(stringResource(R.string.field_email_placeholder)) },
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = imeAction),
        onKeyboardAction = { if (imeAction == ImeAction.Done) onDone() else it() },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PasswordField(state: TextFieldState, label: String, onDone: () -> Unit, hint: String? = null) {
    var visible by remember { mutableStateOf(false) }
    OutlinedSecureTextField(
        shape = FieldShape,
        colors = fieldColors(),
        state = state,
        label = { Text(label) },
        supportingText = hint?.let { { Text(it) } },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) AppIcons.EyeOff else AppIcons.Eye,
                    contentDescription = stringResource(if (visible) R.string.password_hide else R.string.password_show),
                    modifier = Modifier.size(21.dp),
                )
            }
        },
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        onKeyboardAction = { onDone() },
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Error in red, or good news in a blue box. */
@Composable
private fun Feedback(viewModel: LoginViewModel) {
    viewModel.error?.let {
        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium), color = AppTheme.colors.dangerText)
    }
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

/** "Ainda não tem conta? Criar conta" */
@Composable
private fun SwitchLine(question: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(question, style = MaterialTheme.typography.bodyMedium, color = AppTheme.colors.muted)
        TextLink(action, onClick = onClick)
    }
}

@Composable
private fun ColumnScope.SignInForm(viewModel: LoginViewModel) {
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
}

@Composable
private fun ColumnScope.SignUpForm(viewModel: LoginViewModel) {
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
}

@Composable
private fun ColumnScope.ForgotPasswordForm(viewModel: LoginViewModel) {
    FormTitle(stringResource(R.string.forgot_form_title))
    EmailField(viewModel.email, ImeAction.Done, onDone = viewModel::sendResetCode)
    Feedback(viewModel)
    SubmitButton(stringResource(R.string.forgot_send_code), stringResource(R.string.forgot_sending), viewModel, viewModel::sendResetCode)
}

/** Code from the e-mail, plus the new password when resetting it. */
@Composable
private fun ColumnScope.CodeForm(viewModel: LoginViewModel, askNewPassword: Boolean) {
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

/** White status bar icons while this screen shows, since it sits on violet. */
@Composable
private fun LightStatusBarIcons() {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        onDispose { controller?.isAppearanceLightStatusBars = true }
    }
}
