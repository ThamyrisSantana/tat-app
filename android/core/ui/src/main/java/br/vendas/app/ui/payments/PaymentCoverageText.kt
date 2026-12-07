package br.vendas.app.ui.payments

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import br.vendas.app.core.ui.R
import br.vendas.app.domain.PaymentCoverage
import br.vendas.app.domain.sum

/**
 * What a payment paid, in one line:
 * "Pagou parcela 2", "Pagou parcelas 1 e 2", "Pagou parcela 2 e R$ 7,50 da parcela 3",
 * "Pagou parcela 2 e R$ 15,00 dividido entre as parcelas 3 a 5", or "Sem parcela vinculada".
 */
@Composable
fun paymentCoverageText(coverage: List<PaymentCoverage>): String {
    if (coverage.isEmpty()) return stringResource(R.string.payment_covered_none)
    val and = stringResource(R.string.list_last_separator)
    val rangeFormat = stringResource(R.string.number_range)
    val numbers = { parts: List<PaymentCoverage> ->
        joinNumbers(parts.map { it.installmentNumber }, and) { from, to -> rangeFormat.format(from, to) }
    }

    val whole = coverage.filter { it.whole }
    val partial = coverage.filterNot { it.whole }
    val pieces = buildList {
        when (whole.size) {
            0 -> Unit
            1 -> add(stringResource(R.string.payment_covered_whole, whole.single().installmentNumber))
            else -> add(stringResource(R.string.payment_covered_whole_many, numbers(whole)))
        }
        when (partial.size) {
            0 -> Unit
            1 -> add(stringResource(R.string.payment_covered_part, partial.single().amount.format(), partial.single().installmentNumber))
            else -> add(stringResource(R.string.payment_covered_split, partial.map { it.amount }.sum().format(), numbers(partial)))
        }
    }
    return stringResource(R.string.payment_covered, pieces.joinToString(and))
}

/**
 * "3", "3 e 5", "1, 3 e 5", or a range ("3 a 7") when three or more numbers follow each other.
 * Repeated numbers (installments of different purchases) are listed once.
 */
internal fun joinNumbers(numbers: List<Int>, lastSeparator: String, range: (Int, Int) -> String): String {
    val sorted = numbers.distinct().sorted()
    if (sorted.size >= 3 && sorted.last() - sorted.first() == sorted.size - 1) return range(sorted.first(), sorted.last())
    val text = sorted.map(Int::toString)
    return if (text.size == 1) text.single() else text.dropLast(1).joinToString(", ") + lastSeparator + text.last()
}
