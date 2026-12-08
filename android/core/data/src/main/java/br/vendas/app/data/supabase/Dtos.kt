package br.vendas.app.data.supabase

import br.vendas.app.data.CustomerRecord
import br.vendas.app.domain.Customer
import br.vendas.app.domain.Installment
import br.vendas.app.domain.Money
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentAllocation
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseItem
import br.vendas.app.domain.PurchaseSource
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.OffsetDateTime

// Row shapes as PostgREST returns them. Column names follow the database (snake_case).

@Serializable
internal data class CustomerDto(
    val id: String,
    val name: String,
    val phone: String,
    val notes: String? = null,
    @SerialName("deleted_at") val deletedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDomain() = Customer(id, name, phone, notes)

    fun toRecord() = CustomerRecord(toDomain(), active = deletedAt == null)
}

@Serializable
internal data class CustomerWriteDto(
    val name: String,
    val phone: String,
    val notes: String?,
)

@Serializable
internal data class ProductDto(
    val id: String,
    val name: String,
    @Serializable(with = MoneySerializer::class) val price: Money,
    val active: Boolean,
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDomain() = Product(id, name, price, active)
}

@Serializable
internal data class ProductWriteDto(
    val name: String,
    @Serializable(with = MoneySerializer::class) val price: Money,
    val active: Boolean,
)

@Serializable
internal data class ProductNameDto(val name: String)

@Serializable
internal data class PurchaseItemDto(
    val id: String,
    @SerialName("product_id") val productId: String,
    val quantity: Int,
    @SerialName("unit_price") @Serializable(with = MoneySerializer::class) val unitPrice: Money,
    @Serializable(with = MoneySerializer::class) val subtotal: Money,
    val products: ProductNameDto? = null,
) {
    fun toDomain() = PurchaseItem(id, productId, products?.name.orEmpty(), quantity, unitPrice, subtotal)
}

@Serializable
internal data class InstallmentDto(
    val id: String,
    @SerialName("purchase_id") val purchaseId: String,
    val number: Int,
    @Serializable(with = MoneySerializer::class) val amount: Money,
    @SerialName("due_date") @Serializable(with = LocalDateSerializer::class) val dueDate: LocalDate,
    @SerialName("paid_at") @Serializable(with = OffsetDateTimeSerializer::class) val paidAt: OffsetDateTime? = null,
    @SerialName("paid_amount") @Serializable(with = MoneySerializer::class) val paidAmount: Money = Money.ZERO,
) {
    fun toDomain() = Installment(id, purchaseId, number, amount, dueDate, paidAt, paidAmount)
}

@Serializable
internal data class PaymentAllocationDto(
    @SerialName("installment_id") val installmentId: String,
    @Serializable(with = MoneySerializer::class) val amount: Money,
)

@Serializable
internal data class PaymentDto(
    val id: String,
    @SerialName("customer_id") val customerId: String,
    @Serializable(with = MoneySerializer::class) val amount: Money,
    @SerialName("paid_on") @Serializable(with = LocalDateSerializer::class) val paidOn: LocalDate,
    val notes: String? = null,
    @SerialName("payment_allocations") val allocations: List<PaymentAllocationDto> = emptyList(),
    /** Null when the server lacks migration 9 (incremental sync). */
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDomain() = Payment(
        id = id,
        customerId = customerId,
        amount = amount,
        paidOn = paidOn,
        notes = notes,
        allocations = allocations.map { PaymentAllocation(it.installmentId, it.amount) },
    )
}

@Serializable
internal data class PurchaseDto(
    val id: String,
    @SerialName("customer_id") val customerId: String,
    @SerialName("purchase_date") @Serializable(with = LocalDateSerializer::class) val purchaseDate: LocalDate,
    @SerialName("payment_type") val paymentType: String,
    @SerialName("installment_count") val installmentCount: Int,
    @SerialName("total_amount") @Serializable(with = MoneySerializer::class) val totalAmount: Money,
    /**
     * numeric(5, 2), read like money: 10.50 (percent) becomes 1050, which is the basis points.
     * Zero when the server lacks migration 12 (interest).
     */
    @SerialName("interest_percent") @Serializable(with = MoneySerializer::class) val interestPercent: Money = Money.ZERO,
    @SerialName("interest_amount") @Serializable(with = MoneySerializer::class) val interestAmount: Money = Money.ZERO,
    val source: String,
    @SerialName("canceled_at") @Serializable(with = OffsetDateTimeSerializer::class) val canceledAt: OffsetDateTime? = null,
    val notes: String? = null,
    @SerialName("purchase_items") val items: List<PurchaseItemDto> = emptyList(),
    val installments: List<InstallmentDto> = emptyList(),
    @SerialName("created_at") val createdAt: String? = null,
    /** Null when the server lacks migration 9 (incremental sync). */
    @SerialName("updated_at") val updatedAt: String? = null,
) {
    fun toDomain() = Purchase(
        id = id,
        customerId = customerId,
        purchaseDate = purchaseDate,
        paymentType = if (paymentType == "installments") PaymentType.INSTALLMENTS else PaymentType.CASH,
        installmentCount = installmentCount,
        total = totalAmount,
        source = if (source == "whatsapp") PurchaseSource.WHATSAPP else PurchaseSource.APP,
        canceledAt = canceledAt,
        notes = notes,
        items = items.map { it.toDomain() },
        installments = installments.map { it.toDomain() }.sortedBy { it.number },
        interestBasisPoints = interestPercent.cents.toInt(),
        interest = interestAmount,
    )
}

/** A row deleted for good (public.deleted_rows), so the local copy can drop it too. */
@Serializable
internal data class DeletedRowDto(
    @SerialName("table_name") val tableName: String,
    @SerialName("row_id") val rowId: String,
    @SerialName("deleted_at") val deletedAt: String,
)
