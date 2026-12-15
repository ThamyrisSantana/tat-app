package br.vendas.app.data

import br.vendas.app.domain.Installment
import br.vendas.app.domain.InstallmentPlan
import br.vendas.app.domain.Interest
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentAllocator
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseItem
import br.vendas.app.domain.PurchaseSource
import br.vendas.app.domain.SHOP_ZONE
import br.vendas.app.domain.sum
import java.time.LocalTime
import java.time.OffsetDateTime
import java.util.UUID

// Writes applied to a SalesSnapshot with the same rules as the database functions.
// Demo mode keeps its data this way, and the offline queue uses them to show a sale or
// payment on screen before the server has it (docs/adr/0009-offline-writes.md).

fun newId(): String = UUID.randomUUID().toString()

/**
 * The same id every time for installment [number] of [purchaseId]: a sale waiting in the queue is
 * built again on each read, and a payment chosen for one of its installments must still find it.
 */
fun installmentId(purchaseId: String, number: Int): String =
    UUID.nameUUIDFromBytes("$purchaseId/installment/$number".toByteArray()).toString()

/**
 * Same rules as public.create_purchase and public.update_purchase (interest included); [keptPrices] are the prices
 * of items already sold (an edit keeps them).
 * @throws NoSuchElementException when a product is missing or inactive and not kept.
 */
fun SalesSnapshot.buildPurchase(
    purchaseId: String,
    input: NewPurchase,
    source: PurchaseSource,
    keptPrices: Map<String, Money> = emptyMap(),
): Purchase {
    require(input.items.isNotEmpty()) { "A purchase needs at least one item" }
    val items = input.items.map { item ->
        val kept = keptPrices[item.productId]
        val product = products.first { it.id == item.productId && (it.active || kept != null) }
        val price = kept ?: product.price
        PurchaseItem(newId(), product.id, product.name, item.quantity, price, price * item.quantity)
    }
    // Interest only on installments, as the database does (a cash sale has none).
    val interestBasisPoints = if (input.installmentCount > 1) input.interestBasisPoints else 0
    val interest = Interest.amount(items.map { it.subtotal }.sum(), interestBasisPoints)
    val total = items.map { it.subtotal }.sum() + interest
    val installments = if (input.installmentCount > 1) {
        val firstDue = input.firstDueDate ?: InstallmentPlan.defaultFirstDueDate(input.purchaseDate)
        InstallmentPlan.calculate(total, input.installmentCount, firstDue).map {
            Installment(installmentId(purchaseId, it.number), purchaseId, it.number, it.amount, it.dueDate, paidAt = null)
        }
    } else {
        emptyList()
    }
    return Purchase(
        id = purchaseId,
        customerId = input.customerId,
        purchaseDate = input.purchaseDate,
        paymentType = if (input.installmentCount > 1) PaymentType.INSTALLMENTS else PaymentType.CASH,
        installmentCount = input.installmentCount,
        total = total,
        source = source,
        canceledAt = null,
        notes = input.notes,
        items = items,
        installments = installments,
        interestBasisPoints = interestBasisPoints,
        interest = interest,
    )
}

/**
 * The snapshot with a payment recorded as public.register_payment does it: [PaymentAllocator]
 * splits it over the open installments, which are marked paid when covered.
 * @throws br.vendas.app.domain.PaymentExceedsOpenAmountException when it is more than what is open.
 */
fun SalesSnapshot.withPayment(paymentId: String, input: NewPayment): SalesSnapshot {
    val allocations = PaymentAllocator.allocate(
        amount = input.amount,
        candidates = allocationCandidates(input.customerId, input.purchaseId),
        paidOn = input.paidOn,
        preferredInstallmentId = input.installmentId,
        chosenInstallmentIds = input.installmentIds.toSet(),
    )
    val received = allocations.associate { it.installmentId to it.amount }
    val noon = input.paidOn.atTime(LocalTime.NOON)
    val paidAt = OffsetDateTime.of(noon, SHOP_ZONE.rules.getOffset(noon))
    val payment = Payment(paymentId, input.customerId, input.amount, input.paidOn, input.notes, allocations)
    return copy(
        purchases = purchases.map { purchase ->
            purchase.copy(
                installments = purchase.installments.map { installment ->
                    val amount = received[installment.id] ?: return@map installment
                    val paid = installment.paidAmount + amount
                    installment.copy(paidAmount = paid, paidAt = if (paid >= installment.amount) paidAt else null)
                },
            )
        },
        payments = payments + payment,
    )
}
