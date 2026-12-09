package br.vendas.app.ui.login

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import br.vendas.app.core.ui.R
import br.vendas.app.data.demo.DemoAuthGateway
import br.vendas.app.di.AppConfig
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.rememberAppText
import br.vendas.app.ui.theme.VendasTheme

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

/** A real [LoginViewModel] over the demo sign-in, so the previews show the forms as the app does. */
private fun previewViewModel(step: AuthStep, text: AppText) = LoginViewModel(DemoAuthGateway(), AppConfig(isDemo = true, googleWebClientId = "preview"), text).apply {
    email.setTextAndPlaceCursorAtEnd("ana@exemplo.com")
    if (step != AuthStep.SIGN_IN) open(step)
}

@Preview(name = "Entrar", showSystemUi = true)
@Composable
private fun SignInPreview() {
    VendasTheme { LoginScreen(previewViewModel(AuthStep.SIGN_IN, rememberAppText())) }
}

@Preview(name = "Criar conta", showSystemUi = true)
@Composable
private fun SignUpPreview() {
    VendasTheme { LoginScreen(previewViewModel(AuthStep.SIGN_UP, rememberAppText())) }
}

@Preview(name = "Esqueci a senha", showSystemUi = true)
@Composable
private fun ForgotPasswordPreview() {
    VendasTheme { LoginScreen(previewViewModel(AuthStep.FORGOT_PASSWORD, rememberAppText())) }
}

@Preview(name = "Código do e-mail", showSystemUi = true)
@Composable
private fun ConfirmEmailPreview() {
    VendasTheme { LoginScreen(previewViewModel(AuthStep.CONFIRM_EMAIL, rememberAppText())) }
}
