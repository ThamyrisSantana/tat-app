package br.vendas.app.billing

import com.revenuecat.purchases.PurchasesErrorCode
import org.junit.Assert.assertEquals
import org.junit.Test

/** Which message each RevenueCat error leads to. */
class RevenueCatProblemTest {
    @Test
    fun `the errors a person can act on are told apart, the rest is a store problem`() {
        assertEquals(BillingProblem.OFFLINE, problemOf(PurchasesErrorCode.NetworkError))
        assertEquals(BillingProblem.OTHER_ACCOUNT, problemOf(PurchasesErrorCode.ReceiptAlreadyInUseError))
        assertEquals(BillingProblem.NOT_ALLOWED, problemOf(PurchasesErrorCode.PurchaseNotAllowedError))
        assertEquals(BillingProblem.STORE, problemOf(PurchasesErrorCode.StoreProblemError))
        assertEquals(BillingProblem.STORE, problemOf(PurchasesErrorCode.ConfigurationError))
    }
}
