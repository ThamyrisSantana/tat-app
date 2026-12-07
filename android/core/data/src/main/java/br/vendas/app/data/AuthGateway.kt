package br.vendas.app.data

import kotlinx.coroutines.flow.StateFlow

enum class AuthState { LOADING, SIGNED_IN, SIGNED_OUT }

/**
 * Accounts. E-mail confirmation and password reset use a numeric code sent by
 * e-mail (not a link), so they work without a website and on any phone.
 */
interface AuthGateway {
    val state: StateFlow<AuthState>

    /** Id of the signed-in account, or null. */
    val userId: String?

    /**
     * @throws InvalidCredentialsException when the e-mail or password is wrong.
     * @throws EmailNotConfirmedException when the account exists but the e-mail code was never entered.
     */
    suspend fun signIn(email: String, password: String)

    suspend fun signOut()

    /**
     * Signs in with a Google ID token from the phone's account picker; creates the account the
     * first time. [rawNonce] is the value whose SHA-256 went into the token request.
     * @throws ProviderDisabledException when Google sign-in is off on the server.
     */
    suspend fun signInWithGoogle(idToken: String, rawNonce: String)

    /**
     * Creates an account and e-mails a confirmation code; the account is signed in by [confirmSignUp].
     * @throws WeakPasswordException, SignUpClosedException, TooManyRequestsException
     */
    suspend fun signUp(email: String, password: String)

    /** Signs in once the code is right. @throws InvalidCodeException */
    suspend fun confirmSignUp(email: String, code: String)

    suspend fun resendSignUpCode(email: String)

    /** E-mails a code to choose a new password. Says nothing about whether the e-mail has an account. */
    suspend fun sendPasswordReset(email: String)

    /** Checks the code, sets the new password and signs in. @throws InvalidCodeException, WeakPasswordException */
    suspend fun resetPassword(email: String, code: String, newPassword: String)

    /**
     * True when the signed-in account was created with e-mail and password; false when it only
     * signs in with Google (it can still get a password through [changePassword]).
     */
    val hasPassword: Boolean

    /**
     * Sets a new password for the signed-in account, with no e-mail step: the session already
     * proves who she is. Also gives a Google-only account a password.
     * @throws WeakPasswordException, ReauthenticationNeededException
     */
    suspend fun changePassword(newPassword: String)

    /** Deletes the account and all of its data on the server, then signs out. */
    suspend fun deleteAccount()

    companion object {
        const val MIN_PASSWORD_LENGTH = 8
    }
}

class InvalidCredentialsException : Exception("Invalid e-mail or password")

class EmailNotConfirmedException : Exception("E-mail not confirmed")

class InvalidCodeException : Exception("Invalid or expired code")

class WeakPasswordException : Exception("Weak password")

class SignUpClosedException : Exception("Sign-up is turned off")

class TooManyRequestsException : Exception("Too many requests")

class InvalidEmailException : Exception("Invalid e-mail address")

/** The server could not send the e-mail (for example, its mail settings do not allow this address). */
class EmailDeliveryException : Exception("E-mail could not be sent")

/** The server asks for a recent sign-in before changing the password. */
class ReauthenticationNeededException : Exception("Recent sign-in needed")

/** The sign-in method (Google) is turned off on the server. */
class ProviderDisabledException : Exception("Sign-in provider disabled")
