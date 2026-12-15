package br.vendas.app.ui.common

import android.util.Log
import br.vendas.app.core.ui.R
import br.vendas.app.crash.CrashReporting
import br.vendas.app.data.AuthGateway
import br.vendas.app.data.CustomerHasOpenBalanceException
import br.vendas.app.data.DuplicatePhoneException
import br.vendas.app.data.DuplicateProductException
import br.vendas.app.data.EmailDeliveryException
import br.vendas.app.data.EmailNotConfirmedException
import br.vendas.app.data.InvalidCodeException
import br.vendas.app.data.InvalidCredentialsException
import br.vendas.app.data.InvalidEmailException
import br.vendas.app.data.NotFoundException
import br.vendas.app.data.ProductInUseException
import br.vendas.app.data.ProviderDisabledException
import br.vendas.app.data.PurchaseHasPaymentsException
import br.vendas.app.data.ReauthenticationNeededException
import br.vendas.app.data.SignUpClosedException
import br.vendas.app.data.TooManyRequestsException
import br.vendas.app.data.WaitingToBeSentException
import br.vendas.app.data.WeakPasswordException
import br.vendas.app.data.isNetworkError
import br.vendas.app.domain.InstallmentNotOpenException
import br.vendas.app.domain.PaymentExceedsOpenAmountException

private const val TAG = "Vendas"

/**
 * What kind of failure a message is about, so a screen can say the right thing and offer the right way out:
 * - [OFFLINE]: no connection. Trying again once online usually works.
 * - [GONE]: the record no longer exists (deleted on another phone, or just now). Trying again cannot help.
 * - [PROBLEM]: anything else (server error, a rule refused the change, an expired session). Worth another try.
 */
enum class ErrorKind { OFFLINE, GONE, PROBLEM }

fun errorKind(error: Throwable): ErrorKind = when {
    error is NotFoundException -> ErrorKind.GONE
    error.isNetworkError() -> ErrorKind.OFFLINE
    else -> ErrorKind.PROBLEM
}

/** Turns an exception into a message for the person using the app, in the app's language. */
fun AppText.friendlyError(error: Throwable): String = when (error) {
    is DuplicatePhoneException ->
        error.existingCustomerName
            ?.let { get(R.string.error_duplicate_phone_named, it) }
            ?: get(R.string.error_duplicate_phone)
    is DuplicateProductException -> get(R.string.error_duplicate_product)
    is InvalidCredentialsException -> get(R.string.error_invalid_credentials)
    is EmailNotConfirmedException -> get(R.string.error_email_not_confirmed)
    is InvalidCodeException -> get(R.string.error_invalid_code)
    is WeakPasswordException -> get(R.string.error_weak_password, AuthGateway.MIN_PASSWORD_LENGTH)
    is SignUpClosedException -> get(R.string.error_signup_closed)
    is TooManyRequestsException -> get(R.string.error_too_many_requests)
    is NoGoogleAccountException -> get(R.string.error_no_google_account)
    is GoogleSignInFailedException -> get(R.string.error_google_failed, error.code)
    is ReauthenticationNeededException -> get(R.string.error_reauthentication)
    is ProviderDisabledException -> get(R.string.error_provider_disabled)
    is InvalidEmailException -> get(R.string.error_invalid_email)
    is EmailDeliveryException -> get(R.string.error_email_delivery)
    is PurchaseHasPaymentsException -> get(R.string.error_purchase_has_payments)
    is CustomerHasOpenBalanceException -> get(R.string.error_customer_has_open_balance)
    is ProductInUseException -> get(R.string.error_product_in_use)
    is WaitingToBeSentException -> get(R.string.error_waiting_to_be_sent)
    is PaymentExceedsOpenAmountException ->
        error.openAmount
            ?.let { get(R.string.error_payment_exceeds_amount, it.format()) }
            ?: get(R.string.error_payment_exceeds)
    is InstallmentNotOpenException -> get(R.string.error_installment_not_open)
    is NotFoundException -> get(R.string.error_not_found)
    else -> if (error.isNetworkError()) {
        get(R.string.error_offline)
    } else {
        Log.e(TAG, "Unexpected error", error)
        CrashReporting.report(error)
        get(R.string.error_unexpected)
    }
}
