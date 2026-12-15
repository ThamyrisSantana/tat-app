package br.vendas.app.data

import br.vendas.app.domain.InstallmentNotOpenException
import br.vendas.app.domain.Money
import br.vendas.app.domain.NewPayment
import br.vendas.app.domain.NewPurchase
import br.vendas.app.domain.NewPurchaseItem
import br.vendas.app.domain.PaymentExceedsOpenAmountException
import br.vendas.app.domain.PurchaseSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate

/**
 * A sale or payment saved on the phone that the server has not confirmed yet
 * (docs/adr/0009-offline-writes.md). [id] is made on the phone and becomes the row's id on the
 * server, which ignores it the second time, so sending again never records it twice.
 */
sealed interface PendingWrite {
    val id: String
    val customerId: String
}

data class PendingSale(override val id: String, val input: NewPurchase) : PendingWrite {
    override val customerId: String get() = input.customerId
}

data class PendingPayment(override val id: String, val input: NewPayment) : PendingWrite {
    override val customerId: String get() = input.customerId
}

/** Why the server refused a write. The seller sees it and decides to discard the write. */
enum class Refusal { PAYMENT_EXCEEDS_OPEN_AMOUNT, INSTALLMENT_NOT_OPEN, NOT_FOUND, OTHER }

/** A write in the queue, oldest first. With a [refusal] it is not sent again and blocks the ones after it. */
data class PendingOperation(val write: PendingWrite, val createdAt: Instant, val refusal: Refusal? = null)

/** What the screens show about the queue: the writes not sent yet, and those the server refused. */
data class PendingWriteInfo(
    val id: String,
    val isPayment: Boolean,
    val customerName: String?,
    val amount: Money?,
    val refusal: Refusal?,
)

/**
 * The saved copy with the writes still in the queue applied on top, the way the server will
 * apply them, so a sale or payment shows at once. Refused writes, and writes that no longer fit
 * the data (a product removed meanwhile), are left out.
 */
fun SalesSnapshot.withPending(operations: List<PendingOperation>): SalesSnapshot =
    operations.filter { it.refusal == null }.fold(this) { snapshot, operation ->
        runCatching { snapshot.applying(operation.write) }.getOrElse { error ->
            if (error.isMismatch()) snapshot else throw error
        }
    }

/** The errors of a write that no longer fits the data, as the server would refuse it. */
private fun Throwable.isMismatch(): Boolean =
    this is NoSuchElementException || this is IllegalArgumentException ||
        this is PaymentExceedsOpenAmountException || this is InstallmentNotOpenException

fun SalesSnapshot.applying(write: PendingWrite): SalesSnapshot = when (write) {
    is PendingSale -> copy(purchases = purchases + buildPurchase(write.id, write.input, PurchaseSource.APP))
    is PendingPayment -> withPayment(write.id, write.input)
}

/** What the screens list about [operations], with amounts and names from [snapshot] (the copy with them applied). */
fun pendingInfo(operations: List<PendingOperation>, snapshot: SalesSnapshot): List<PendingWriteInfo> =
    operations.map { operation ->
        val write = operation.write
        val amount = when (write) {
            is PendingPayment -> write.input.amount
            is PendingSale -> snapshot.purchases.firstOrNull { it.id == write.id }?.total
        }
        PendingWriteInfo(
            id = write.id,
            isPayment = write is PendingPayment,
            customerName = snapshot.customerNames[write.customerId],
            amount = amount,
            refusal = operation.refusal,
        )
    }

/** Turns writes into text for the local queue and back. Dates are ISO-8601, money in cents. */
object PendingWriteCodec {
    const val SALE = "sale"
    const val PAYMENT = "payment"

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class SaleJson(
        val customerId: String,
        val items: List<ItemJson>,
        val installmentCount: Int,
        val purchaseDate: String,
        val firstDueDate: String? = null,
        val notes: String? = null,
        val interestBasisPoints: Int = 0,
    )

    @Serializable
    private data class ItemJson(val productId: String, val quantity: Int)

    @Serializable
    private data class PaymentJson(
        val customerId: String,
        val amountCents: Long,
        val paidOn: String,
        val purchaseId: String? = null,
        val installmentId: String? = null,
        val notes: String? = null,
        val installmentIds: List<String> = emptyList(),
    )

    fun kind(write: PendingWrite): String = when (write) {
        is PendingSale -> SALE
        is PendingPayment -> PAYMENT
    }

    fun encode(write: PendingWrite): String = when (write) {
        is PendingSale -> with(write.input) {
            json.encodeToString(
                SaleJson.serializer(),
                SaleJson(
                    customerId = customerId,
                    items = items.map { ItemJson(it.productId, it.quantity) },
                    installmentCount = installmentCount,
                    purchaseDate = purchaseDate.toString(),
                    firstDueDate = firstDueDate?.toString(),
                    notes = notes,
                    interestBasisPoints = interestBasisPoints,
                ),
            )
        }
        is PendingPayment -> with(write.input) {
            json.encodeToString(
                PaymentJson.serializer(),
                PaymentJson(customerId, amount.cents, paidOn.toString(), purchaseId, installmentId, notes, installmentIds),
            )
        }
    }

    /** @throws IllegalArgumentException for an unknown [kind] or a payload that does not parse. */
    fun decode(id: String, kind: String, payload: String): PendingWrite = when (kind) {
        SALE -> json.decodeFromString(SaleJson.serializer(), payload).let {
            PendingSale(
                id,
                NewPurchase(
                    customerId = it.customerId,
                    items = it.items.map { item -> NewPurchaseItem(item.productId, item.quantity) },
                    installmentCount = it.installmentCount,
                    purchaseDate = LocalDate.parse(it.purchaseDate),
                    firstDueDate = it.firstDueDate?.let(LocalDate::parse),
                    notes = it.notes,
                    interestBasisPoints = it.interestBasisPoints,
                ),
            )
        }
        PAYMENT -> json.decodeFromString(PaymentJson.serializer(), payload).let {
            PendingPayment(
                id,
                NewPayment(
                    customerId = it.customerId,
                    amount = Money(it.amountCents),
                    paidOn = LocalDate.parse(it.paidOn),
                    purchaseId = it.purchaseId,
                    installmentId = it.installmentId,
                    notes = it.notes,
                    installmentIds = it.installmentIds,
                ),
            )
        }
        else -> throw IllegalArgumentException("Unknown pending write kind: $kind")
    }
}
