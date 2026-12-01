package br.vendas.app.data.supabase

import br.vendas.app.data.AuthGateway
import br.vendas.app.data.AuthState
import br.vendas.app.data.EmailDeliveryException
import br.vendas.app.data.EmailNotConfirmedException
import br.vendas.app.data.InvalidCodeException
import br.vendas.app.data.InvalidCredentialsException
import br.vendas.app.data.InvalidEmailException
import br.vendas.app.data.ProviderDisabledException
import br.vendas.app.data.ReauthenticationNeededException
import br.vendas.app.data.SignUpClosedException
import br.vendas.app.data.TooManyRequestsException
import br.vendas.app.data.WeakPasswordException
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.exception.AuthWeakPasswordException
import io.github.jan.supabase.auth.providers.Google
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.providers.builtin.IDToken
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.scan
import kotlinx.coroutines.flow.stateIn

class SupabaseAuthGateway(
    private val client: SupabaseClient,
    scope: CoroutineScope,
) : AuthGateway {

    override val state: StateFlow<AuthState> = client.auth.sessionStatus
        .scan(AuthState.LOADING, ::nextAuthState)
        .stateIn(scope, SharingStarted.Eagerly, AuthState.LOADING)

    override val userId: String?
        get() = client.auth.currentUserOrNull()?.id

    override suspend fun signIn(email: String, password: String) = translateErrors {
        client.auth.signInWith(Email) {
            this.email = email.normalizedEmail()
            this.password = password
        }
    }

    override suspend fun signOut() {
        client.auth.signOut()
    }

    override suspend fun signInWithGoogle(idToken: String, rawNonce: String) = translateErrors {
        client.auth.signInWith(IDToken) {
            this.idToken = idToken
            provider = Google
            nonce = rawNonce
        }
    }

    override suspend fun signUp(email: String, password: String) = translateErrors {
        client.auth.signUpWith(Email) {
            this.email = email.normalizedEmail()
            this.password = password
        }
        Unit
    }

    override suspend fun confirmSignUp(email: String, code: String) = translateErrors {
        client.auth.verifyEmailOtp(type = OtpType.Email.EMAIL, email = email.normalizedEmail(), token = code.trim())
        Unit
    }

    override suspend fun resendSignUpCode(email: String) = translateErrors {
        client.auth.resendEmail(OtpType.Email.SIGNUP, email.normalizedEmail())
    }

    override suspend fun sendPasswordReset(email: String) = translateErrors {
        client.auth.resetPasswordForEmail(email.normalizedEmail())
    }

    override suspend fun resetPassword(email: String, code: String, newPassword: String) = translateErrors {
        client.auth.verifyEmailOtp(type = OtpType.Email.RECOVERY, email = email.normalizedEmail(), token = code.trim())
        try {
            client.auth.updateUser { password = newPassword }
        } catch (e: AuthRestException) {
            // She typed her old password again: nothing to change, and she is signed in.
            if (e.errorCode != AuthErrorCode.SamePassword) throw e
        }
        Unit
    }

    override val hasPassword: Boolean
        get() = client.auth.currentUserOrNull()?.identities?.any { it.provider == "email" } ?: true

    override suspend fun changePassword(newPassword: String) = translateErrors {
        try {
            client.auth.updateUser { password = newPassword }
        } catch (e: AuthRestException) {
            when {
                // The same password again: nothing to change.
                e.errorCode == AuthErrorCode.SamePassword -> Unit
                // Only when "Secure password change" is on in Supabase and the session is old.
                e.error == "reauthentication_needed" -> throw ReauthenticationNeededException()
                else -> throw e
            }
        }
        Unit
    }

    override suspend fun deleteAccount() {
        client.postgrest.rpc("delete_my_account")
        // The account no longer exists on the server: only forget the session on the phone.
        client.auth.clearSession()
    }

    private fun String.normalizedEmail() = trim().lowercase()

    companion object {
        /**
         * Supabase goes back to [SessionStatus.Initializing] every time the app goes to the background and
         * reloads the session when it comes back. Treating that as "loading" would tear down every screen,
         * so after the first answer the last known state is kept until a real one arrives.
         */
        internal fun nextAuthState(previous: AuthState, status: SessionStatus): AuthState = when (status) {
            is SessionStatus.Authenticated -> AuthState.SIGNED_IN
            is SessionStatus.NotAuthenticated -> AuthState.SIGNED_OUT
            // The saved session exists but could not be refreshed (usually offline).
            is SessionStatus.RefreshFailure -> AuthState.SIGNED_IN
            SessionStatus.Initializing -> previous
        }
    }

    /** Turns Supabase Auth errors into the app's own exceptions, which have pt-BR messages. */
    private inline fun <T> translateErrors(block: () -> T): T = try {
        block()
    } catch (e: AuthWeakPasswordException) {
        throw WeakPasswordException()
    } catch (e: AuthRestException) {
        throw when {
            e.errorCode == AuthErrorCode.InvalidCredentials || e.error == "invalid_credentials" || e.error == "invalid_grant" ->
                InvalidCredentialsException()
            e.errorCode == AuthErrorCode.EmailNotConfirmed -> EmailNotConfirmedException()
            e.errorCode == AuthErrorCode.OtpExpired -> InvalidCodeException()
            e.errorCode == AuthErrorCode.WeakPassword -> WeakPasswordException()
            e.errorCode == AuthErrorCode.SignupDisabled || e.errorCode == AuthErrorCode.EmailProviderDisabled -> SignUpClosedException()
            e.errorCode == AuthErrorCode.OverEmailSendRateLimit || e.errorCode == AuthErrorCode.OverRequestRateLimit -> TooManyRequestsException()
            e.errorCode == AuthErrorCode.EmailAddressInvalid || e.errorCode == AuthErrorCode.ValidationFailed -> InvalidEmailException()
            e.errorCode == AuthErrorCode.EmailAddressNotAuthorized -> EmailDeliveryException()
            e.errorCode == AuthErrorCode.ProviderDisabled -> ProviderDisabledException()
            else -> e
        }
    }
}
