package br.vendas.app.ui.login

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import br.vendas.app.core.ui.R
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.AuthState
import br.vendas.app.data.EmailNotConfirmedException
import br.vendas.app.data.InvalidCodeException
import br.vendas.app.data.InvalidCredentialsException
import br.vendas.app.data.ProviderDisabledException
import br.vendas.app.di.AppConfig
import br.vendas.app.testing.FakeAuthGateway
import br.vendas.app.testing.MainDispatcherRule
import br.vendas.app.testing.TestTexts
import br.vendas.app.testing.TestTexts.text
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The screens before signing in: sign in, sign up with an e-mail code, new password with an e-mail code, Google. */
@OptIn(ExperimentalCoroutinesApi::class) // advanceUntilIdle, advanceTimeBy, runCurrent
class LoginViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val auth = FakeAuthGateway()
    private val viewModel = LoginViewModel(auth, AppConfig(isDemo = false, googleWebClientId = "web-client"), TestTexts)

    private fun type(email: String = "ana@email.com", password: String = "senha-boa-1", code: String = "") {
        viewModel.email.setTextAndPlaceCursorAtEnd(email)
        viewModel.password.setTextAndPlaceCursorAtEnd(password)
        viewModel.code.setTextAndPlaceCursorAtEnd(code)
    }

    @Test
    fun `the Google button shows only when the build has a Google client`() {
        assertTrue(viewModel.googleEnabled)
        assertFalse(LoginViewModel(auth, AppConfig(isDemo = false), TestTexts).googleEnabled)
    }

    @Test
    fun `signing in with e-mail and password signs in and leaves the form clean for next time`() = runTest {
        type(email = "  ana@email.com ")

        viewModel.signIn()
        assertTrue(viewModel.busy)
        advanceUntilIdle()

        assertEquals(listOf("signIn:ana@email.com"), auth.calls)
        assertEquals(AuthState.SIGNED_IN, auth.state.value)
        assertEquals("", viewModel.password.text.toString())
        assertEquals(AuthStep.SIGN_IN, viewModel.step)
        assertFalse(viewModel.busy)
        assertNull(viewModel.error)
    }

    @Test
    fun `an empty e-mail or password asks to fill them in without calling the server`() = runTest {
        type(password = "")

        viewModel.signIn()
        advanceUntilIdle()

        assertEquals(text(R.string.login_fill_email_password), viewModel.error)
        assertTrue(auth.calls.isEmpty())
    }

    @Test
    fun `a wrong password shows the message under the form and keeps what was typed`() = runTest {
        type()
        auth.failNext = InvalidCredentialsException()

        viewModel.signIn()
        advanceUntilIdle()

        assertEquals(text(R.string.error_invalid_credentials), viewModel.error)
        assertFalse(viewModel.errorFromGoogle)
        assertFalse(viewModel.busy)
        assertEquals("senha-boa-1", viewModel.password.text.toString())
        assertEquals(AuthState.SIGNED_OUT, auth.state.value)
    }

    @Test
    fun `a second tap while signing in calls the server once`() = runTest {
        type()

        viewModel.signIn()
        viewModel.signIn()
        advanceUntilIdle()

        assertEquals(1, auth.calls.size)
    }

    @Test
    fun `an account whose e-mail was never confirmed gets a fresh code and goes to the code step`() = runTest {
        type()
        auth.onCall = { if (it == "signIn") throw EmailNotConfirmedException() }

        viewModel.signIn()
        runCurrent()

        assertEquals(listOf("signIn:ana@email.com", "resendSignUpCode:ana@email.com"), auth.calls)
        assertEquals(AuthStep.CONFIRM_EMAIL, viewModel.step)
        assertEquals(text(R.string.login_confirm_pending), viewModel.notice)
        assertEquals(60, viewModel.resendIn)
        assertNull(viewModel.error)
    }

    @Test
    fun `sign up checks the e-mail and the password length before calling the server`() = runTest {
        type(email = "ana@email")
        viewModel.signUp()
        assertEquals(text(R.string.login_invalid_email), viewModel.error)

        type(password = "curta")
        viewModel.signUp()
        assertEquals(text(R.string.password_too_short, AuthGateway.MIN_PASSWORD_LENGTH), viewModel.error)

        advanceUntilIdle()
        assertTrue(auth.calls.isEmpty())
    }

    @Test
    fun `sign up goes to the code step, and the right code signs in`() = runTest {
        viewModel.open(AuthStep.SIGN_UP)
        type(code = "999")

        viewModel.signUp()
        runCurrent()

        assertEquals(AuthStep.CONFIRM_EMAIL, viewModel.step)
        assertEquals("", viewModel.code.text.toString())
        assertNull(viewModel.notice)

        viewModel.code.setTextAndPlaceCursorAtEnd("12345")
        viewModel.confirmEmail()
        assertEquals(text(R.string.login_code_needed), viewModel.error)

        viewModel.code.setTextAndPlaceCursorAtEnd(" 123456 ")
        viewModel.confirmEmail()
        runCurrent()

        assertEquals(listOf("signUp:ana@email.com", "confirmSignUp:ana@email.com:123456"), auth.calls)
        assertEquals(AuthState.SIGNED_IN, auth.state.value)
        assertEquals(AuthStep.SIGN_IN, viewModel.step)
        assertEquals("", viewModel.code.text.toString())
    }

    @Test
    fun `a wrong code keeps the code step with its message`() = runTest {
        type(code = "123456")
        viewModel.signUp()
        runCurrent()
        viewModel.code.setTextAndPlaceCursorAtEnd("654321")
        auth.failNext = InvalidCodeException()

        viewModel.confirmEmail()
        runCurrent()

        assertEquals(text(R.string.error_invalid_code), viewModel.error)
        assertEquals(AuthStep.CONFIRM_EMAIL, viewModel.step)
    }

    @Test
    fun `another code can be asked for only after the 60-second wait`() = runTest {
        type()
        viewModel.signUp()
        runCurrent()

        viewModel.resendCode()
        runCurrent()
        assertEquals(listOf("signUp:ana@email.com"), auth.calls)

        advanceTimeBy(30_000)
        runCurrent()
        assertEquals(30, viewModel.resendIn)

        advanceTimeBy(30_000)
        runCurrent()
        assertEquals(0, viewModel.resendIn)

        viewModel.resendCode()
        runCurrent()

        assertEquals(listOf("signUp:ana@email.com", "resendSignUpCode:ana@email.com"), auth.calls)
        assertEquals(text(R.string.login_new_code_sent, "ana@email.com"), viewModel.notice)
        assertEquals(60, viewModel.resendIn)
    }

    @Test
    fun `forgot password sends a code, and the code with a new password signs in`() = runTest {
        viewModel.open(AuthStep.FORGOT_PASSWORD)
        type(password = "")

        viewModel.sendResetCode()
        runCurrent()
        assertEquals(AuthStep.RESET_PASSWORD, viewModel.step)

        viewModel.code.setTextAndPlaceCursorAtEnd("123456")
        viewModel.password.setTextAndPlaceCursorAtEnd("senha-nova-1")
        viewModel.resetPassword()
        runCurrent()

        assertEquals(listOf("sendPasswordReset:ana@email.com", "resetPassword:ana@email.com:123456"), auth.calls)
        assertEquals("senha-nova-1", auth.lastPassword)
        assertEquals(AuthState.SIGNED_IN, auth.state.value)
        assertEquals(AuthStep.SIGN_IN, viewModel.step)
    }

    @Test
    fun `asking for another code on the new-password step sends a new reset code`() = runTest {
        type()
        viewModel.sendResetCode()
        advanceUntilIdle()

        viewModel.resendCode()
        runCurrent()

        assertEquals(listOf("sendPasswordReset:ana@email.com", "sendPasswordReset:ana@email.com"), auth.calls)
    }

    @Test
    fun `Google signs in with the token from the account picker`() = runTest {
        var askedFor: String? = null

        viewModel.signInWithGoogle { clientId ->
            askedFor = clientId
            GoogleToken("id-token", "nonce")
        }
        advanceUntilIdle()

        assertEquals("web-client", askedFor)
        assertEquals(listOf("signInWithGoogle:id-token:nonce"), auth.calls)
        assertEquals(AuthState.SIGNED_IN, auth.state.value)
    }

    @Test
    fun `closing the account picker does nothing`() = runTest {
        viewModel.signInWithGoogle { null }
        advanceUntilIdle()

        assertTrue(auth.calls.isEmpty())
        assertNull(viewModel.error)
        assertFalse(viewModel.busy)
    }

    @Test
    fun `a Google error shows under the Google button`() = runTest {
        auth.failNext = ProviderDisabledException()

        viewModel.signInWithGoogle { GoogleToken("id-token", "nonce") }
        advanceUntilIdle()

        assertEquals(text(R.string.error_provider_disabled), viewModel.error)
        assertTrue(viewModel.errorFromGoogle)
    }

    @Test
    fun `back goes to the step before, and from sign-in leaves the screen`() {
        assertFalse(viewModel.back())

        viewModel.open(AuthStep.RESET_PASSWORD)
        assertTrue(viewModel.back())
        assertEquals(AuthStep.FORGOT_PASSWORD, viewModel.step)

        assertTrue(viewModel.back())
        assertEquals(AuthStep.SIGN_IN, viewModel.step)
    }

    @Test
    fun `switching to sign up clears the password and the last error`() {
        type(password = "")
        viewModel.signIn()
        assertEquals(text(R.string.login_fill_email_password), viewModel.error)
        viewModel.password.setTextAndPlaceCursorAtEnd("senha-boa-1")

        viewModel.open(AuthStep.SIGN_UP)

        assertNull(viewModel.error)
        assertEquals("", viewModel.password.text.toString())
        assertEquals(AuthStep.SIGN_UP, viewModel.step)
    }
}
