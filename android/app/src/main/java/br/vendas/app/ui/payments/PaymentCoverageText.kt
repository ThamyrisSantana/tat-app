package br.vendas.app.ui.payments

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import br.vendas.app.R
import br.vendas.app.domain.PaymentCoverage

/** "Pagou parcela 2 e R$ 7,50 da parcela 3", or "Sem parcela vinculada" when it paid none. */
@Composable
fun paymentCoverageText(coverage: List<PaymentCoverage>): String {
    if (coverage.isEmpty()) return stringResource(R.string.payment_covered_none)
    val parts = coverage.map { part ->
        if (part.whole) {
            stringResource(R.string.payment_covered_whole, part.installmentNumber)
        } else {
            stringResource(R.string.payment_covered_part, part.amount.format(), part.installmentNumber)
        }
    }
    val list = if (parts.size == 1) parts.single() else parts.dropLast(1).joinToString(", ") + stringResource(R.string.list_last_separator) + parts.last()
    return stringResource(R.string.payment_covered, list)
}
