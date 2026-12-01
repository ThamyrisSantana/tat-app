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

/** The account picker failed, usually because of the Google Cloud setup (package name or SHA-1). */
class GoogleSignInFailedException(cause: Throwable?) : Exception("Google sign-in failed", cause)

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
        return null
    } catch (e: NoCredentialException) {
        throw NoGoogleAccountException()
    } catch (e: GetCredentialException) {
        Log.w("Vendas", "Google sign-in failed: ${e.type}", e)
        throw GoogleSignInFailedException(e)
    }
    if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        throw GoogleSignInFailedException(null)
    }
    return try {
        GoogleToken(GoogleIdTokenCredential.createFrom(credential.data).idToken, rawNonce)
    } catch (e: GoogleIdTokenParsingException) {
        throw GoogleSignInFailedException(e)
    }
}
