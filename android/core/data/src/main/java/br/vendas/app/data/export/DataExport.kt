package br.vendas.app.data.export

import br.vendas.app.data.SalesSnapshot
import br.vendas.app.domain.Money
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.PhoneNumbers
import br.vendas.app.domain.SHOP_ZONE
import java.io.OutputStream
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * File names, column titles and words of the export, in the app's language.
 * Each list of columns has the same order as the values [DataExport] writes.
 */
data class ExportLabels(
    /** Customers, products, sales, sale items, installments and payments, in this order. */
    val fileNames: List<String>,
    val customerColumns: List<String>,
    val productColumns: List<String>,
    val saleColumns: List<String>,
    val itemColumns: List<String>,
    val installmentColumns: List<String>,
    val paymentColumns: List<String>,
    val yes: String,
    val no: String,
    /** A customer's status: active, removed, anonymised. */
    val customerStatus: List<String>,
    /** A sale's payment type: cash, installments. */
    val paymentTypes: List<String>,
    /** Column separator: ';' where the decimal mark is a comma (Brazilian spreadsheets), ',' otherwise. */
    val separator: Char,
    val decimalMark: Char,
)

/**
 * The seller's data as spreadsheets (LGPD: the right to take her data elsewhere).
 * One CSV file per kind of record, in a .zip. Everything the phone has is included,
 * removed customers, inactive products and cancelled sales too. Built from the
 * local copy, so it works offline.
 */
object DataExport {

    /** Writes the .zip to [out]; does not close it. */
    fun write(snapshot: SalesSnapshot, labels: ExportLabels, out: OutputStream) {
        val zip = ZipOutputStream(out)
        files(snapshot, labels).forEach { (name, content) ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(content.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        zip.finish()
    }

    /** File name to content, in the order of [ExportLabels.fileNames]. */
    fun files(snapshot: SalesSnapshot, labels: ExportLabels): List<Pair<String, String>> {
        val csv = Csv(labels)
        val names = snapshot.customerNames
        val productNames = snapshot.products.associate { it.id to it.name }
        val tables = listOf(
            labels.customerColumns to snapshot.customers.map { record ->
                val c = record.customer
                val status = when {
                    c.isAnonymized -> labels.customerStatus[2]
                    record.active -> labels.customerStatus[0]
                    else -> labels.customerStatus[1]
                }
                listOf(c.id, c.name, c.phone.takeIf { it.isNotEmpty() }?.let(PhoneNumbers::format), c.notes, status)
            },
            labels.productColumns to snapshot.products.map {
                listOf(it.id, it.name, csv.money(it.price), csv.yesNo(it.active))
            },
            labels.saleColumns to snapshot.purchases.map {
                listOf(
                    it.id, it.customerId, names[it.customerId], it.purchaseDate.toString(),
                    labels.paymentTypes[if (it.paymentType == PaymentType.CASH) 0 else 1],
                    it.installmentCount.toString(), csv.money(it.subtotal), csv.money(it.interest), csv.money(it.total),
                    it.canceledAt?.let { moment -> day(moment) }, it.notes,
                )
            },
            labels.itemColumns to snapshot.purchases.flatMap { purchase ->
                purchase.items.map {
                    listOf(
                        purchase.id, it.productId, productNames[it.productId] ?: it.productName,
                        it.quantity.toString(), csv.money(it.unitPrice), csv.money(it.subtotal),
                    )
                }
            },
            labels.installmentColumns to snapshot.purchases.flatMap { purchase ->
                purchase.installments.map {
                    listOf(
                        purchase.id, it.number.toString(), it.dueDate.toString(), csv.money(it.amount),
                        csv.money(it.paidAmount), csv.money(it.remaining), it.paidAt?.let { moment -> day(moment) },
                    )
                }
            },
            labels.paymentColumns to snapshot.payments.sortedBy { it.paidOn }.map {
                listOf(it.id, it.customerId, names[it.customerId], it.paidOn.toString(), csv.money(it.amount), it.notes)
            },
        )
        return labels.fileNames.zip(tables) { name, (columns, rows) -> name to csv.table(columns, rows) }
    }

    /** The day in the shop's calendar, as the app shows it. */
    private fun day(moment: OffsetDateTime): String = moment.atZoneSameInstant(SHOP_ZONE).toLocalDate().toString()

    /** File name for the export made on [date], such as "tat-meus-dados-2026-12-08.zip". */
    fun fileName(prefix: String, date: LocalDate): String = "$prefix-$date.zip"
}

/** CSV as spreadsheets read it: quoted when needed, CRLF line ends, and a BOM so Excel sees UTF-8. */
private class Csv(private val labels: ExportLabels) {
    fun money(value: Money): String = value.toBigDecimal().toPlainString().replace('.', labels.decimalMark)

    fun yesNo(value: Boolean): String = if (value) labels.yes else labels.no

    fun table(columns: List<String>, rows: List<List<String?>>): String = buildString {
        append('\uFEFF')
        append(line(columns))
        rows.forEach { append(line(it)) }
    }

    private fun line(values: List<String?>): String =
        values.joinToString(labels.separator.toString(), postfix = "\r\n") { cell(it.orEmpty()) }

    private fun cell(value: String): String {
        val needsQuotes = value.any { it == labels.separator || it == '"' || it == '\n' || it == '\r' }
        // A cell that starts like a formula is read as text, so a note cannot run in the spreadsheet.
        val safe = if (value.isNotEmpty() && value[0] in FORMULA_STARTS) "'$value" else value
        return if (needsQuotes) "\"" + safe.replace("\"", "\"\"") + "\"" else safe
    }

    private companion object {
        val FORMULA_STARTS = setOf('=', '+', '-', '@')
    }
}
