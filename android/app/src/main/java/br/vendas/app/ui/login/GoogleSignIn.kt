package br.vendas.app.ui.login

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.MessageDigest
import java.util.UUID

/** A Google ID token and the nonce it was requested with (Supabase checks that they match). */
class GoogleToken(val idToken: String, val rawNonce: String)

/** The phone has no Google account (or no Google Play services). */
class NoGoogleAccountException : Exception("No Google account on this device")

/**
 * The account picker failed, usually because of the Google Cloud setup (package name, SHA-1, or the
 * Android and Web clients living in different projects). [code] is shown to the person so a report
 * can tell the causes apart.
 */
class GoogleSignInFailedException(val code: String, cause: Throwable?) : Exception("Google sign-in failed ($code)", cause)

/**
 * Opens the phone's "Sign in with Google" account picker. [context] must be an Activity.
 * Returns null when the person closes it without choosing.
 */
suspend fun requestGoogleToken(context: Context, webClientId: String): GoogleToken? {
    val rawNonce = UUID.randomUUID().toString()
    val hashedNonce = MessageDigest.getInstance("SHA-256")
        .digest(rawNonce.toByteArray())
        .joinToString("") { "%02x".format(it) }
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).setNonce(hashedNonce).build())
        .build()
    val credential = try {
        CredentialManager.create(context).getCredential(context, request).credential
    } catch (e: GetCredentialCancellationException) {
        // Google reports a setup mismatch after an account is picked as "[16] Account reauth failed",
        // with the same type as closing the picker. Only a real close is silent.
        val message = e.errorMessage?.toString().orEmpty()
        if ("[16]" in message || message.contains("reauth", ignoreCase = true)) {
            Log.w("Vendas", "Google sign-in rejected: $message", e)
            throw GoogleSignInFailedException("16", e)
        }
        return null
    } catch (e: NoCredentialException) {
        throw NoGoogleAccountException()
    } catch (e: GetCredentialException) {
        Log.w("Vendas", "Google sign-in failed: ${e.type}", e)
        throw GoogleSignInFailedException(e.type.substringAfterLast('.').take(40), e)
    }
    if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        throw GoogleSignInFailedException("type", null)
    }
    return try {
        GoogleToken(GoogleIdTokenCredential.createFrom(credential.data).idToken, rawNonce)
    } catch (e: GoogleIdTokenParsingException) {
        throw GoogleSignInFailedException("token", e)
    }
}
