package br.vendas.app.ui.common

// Thrown by the Google sign-in in the login feature and turned into messages by friendlyError.

/** The phone has no Google account (or no Google Play services). */
class NoGoogleAccountException : Exception("No Google account on this device")

/**
 * The account picker failed, usually because of the Google Cloud setup (package name, SHA-1, or the
 * Android and Web clients living in different projects). [code] is shown to the person so a report
 * can tell the causes apart.
 */
class GoogleSignInFailedException(val code: String, cause: Throwable?) : Exception("Google sign-in failed ($code)", cause)
