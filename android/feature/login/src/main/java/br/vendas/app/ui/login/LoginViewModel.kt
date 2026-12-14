package br.vendas.app.ui.login

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.EmailNotConfirmedException
import br.vendas.app.di.AppConfig
import br.vendas.app.ui.common.AppText
import br.vendas.app.ui.common.friendlyError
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
    private val text: AppText,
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

    /** True when [error] came from "Continuar com Google", so it shows under that button instead of the form. */
    var errorFromGoogle by mutableStateOf(false)
        private set

    /** Good news shown above the form ("we sent a new code"). */
    var notice by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    /** True while [busy] is the Google sign-in, so the e-mail button does not show its loading dots. */
    var busyWithGoogle by mutableStateOf(false)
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
            error = text.get(R.string.login_fill_email_password)
            return
        }
        launchStep {
            try {
                auth.signIn(emailText, passwordText)
                done()
            } catch (e: EmailNotConfirmedException) {
                // The account exists but the code was never entered: send a fresh one.
                auth.resendSignUpCode(emailText)
                goToCode(AuthStep.CONFIRM_EMAIL, text.get(R.string.login_confirm_pending))
            }
        }
    }

    /** [requestToken] opens the account picker and returns null when it is closed. */
    fun signInWithGoogle(requestToken: suspend (webClientId: String) -> GoogleToken?) {
        launchStep(fromGoogle = true) {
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
            notice = text.get(R.string.login_new_code_sent, emailText)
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
        if (!ok) error = text.get(R.string.login_invalid_email)
        return ok
    }

    private fun validNewPassword(): Boolean {
        val ok = passwordText.length >= AuthGateway.MIN_PASSWORD_LENGTH
        if (!ok) error = text.get(R.string.password_too_short, AuthGateway.MIN_PASSWORD_LENGTH)
        return ok
    }

    private fun validCode(): Boolean {
        val ok = codeText.length >= 6
        if (!ok) error = text.get(R.string.login_code_needed)
        return ok
    }

    private fun launchStep(fromGoogle: Boolean = false, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        busyWithGoogle = fromGoogle
        error = null
        errorFromGoogle = fromGoogle
        viewModelScope.launch {
            try {
                block()
            } catch (e: Exception) {
                error = text.friendlyError(e)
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
