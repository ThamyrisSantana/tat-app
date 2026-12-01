package br.vendas.app.domain

import java.time.LocalDate

/** An installment that can still receive money, in the order the shop wants it paid. */
data class AllocationCandidate(
    val installmentId: String,
    val remaining: Money,
    val dueDate: LocalDate,
    /** Position of its purchase in creation order (older purchases first on the same due date). */
    val purchaseOrder: Int,
    val number: Int,
)

/**
 * Spreads a payment over open installments. Mirrors public.register_payment in
 * the database (the source of truth); used by the demo mode and the preview.
 */
object PaymentAllocator {

    /**
     * 1. What is due now is paid in full, in order: [preferredInstallmentId] (or, without it,
     *    the oldest open installment) and every installment already overdue on [paidOn].
     *    Paying less than that leaves the installment partly open.
     * 2. Whatever is left is split equally over the future installments, so all of them get
     *    smaller. One that needs less than its share is settled and the others share the rest;
     *    cents that do not divide evenly go to the earliest ones.
     *
     * @throws PaymentExceedsOpenAmountException when [amount] is more than what is open.
     */
    fun allocate(
        amount: Money,
        candidates: List<AllocationCandidate>,
        paidOn: LocalDate,
        preferredInstallmentId: String? = null,
    ): List<PaymentAllocation> {
        require(amount > Money.ZERO) { "amount must be positive" }
        val open = candidates.filter { it.remaining > Money.ZERO }
        val totalOpen = open.map { it.remaining }.sum()
        if (amount > totalOpen) throw PaymentExceedsOpenAmountException(totalOpen)

        val ordered = open.sortedWith(
            compareByDescending<AllocationCandidate> { it.installmentId == preferredInstallmentId }
                .thenBy { it.dueDate }
                .thenBy { it.purchaseOrder }
                .thenBy { it.number },
        )
        val remaining = ordered.map { it.remaining.cents }
        val taken = LongArray(ordered.size)
        var left = amount.cents

        // 1. Due now, in full.
        ordered.forEachIndexed { index, candidate ->
            if (left > 0 && (index == 0 || candidate.dueDate.isBefore(paidOn))) {
                taken[index] = minOf(left, remaining[index])
                left -= taken[index]
            }
        }

        // 2. The rest, split equally over the future installments, smallest balance first.
        var pending = ordered.indices
            .filter { it > 0 && !ordered[it].dueDate.isBefore(paidOn) }
            .sortedWith(compareBy({ remaining[it] }, { it }))
        while (left > 0 && pending.isNotEmpty()) {
            val smallest = pending.first()
            val share = left / pending.size
            if (remaining[smallest] <= share) {
                taken[smallest] = remaining[smallest]
                left -= remaining[smallest]
                pending = pending.drop(1)
            } else {
                var extra = left - share * pending.size
                pending.sorted().forEach { index ->
                    taken[index] = share + if (extra > 0) 1 else 0
                    if (extra > 0) extra--
                }
                left = 0
            }
        }

        return ordered.indices
            .filter { taken[it] > 0 }
            .map { PaymentAllocation(ordered[it].installmentId, Money(taken[it])) }
    }
}
