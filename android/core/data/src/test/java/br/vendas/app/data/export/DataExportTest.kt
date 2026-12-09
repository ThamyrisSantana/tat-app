package br.vendas.app.data.export

import br.vendas.app.data.CustomerRecord
import br.vendas.app.data.SalesSnapshot
import br.vendas.app.domain.Customer
import br.vendas.app.domain.Installment
import br.vendas.app.domain.Money
import br.vendas.app.domain.Payment
import br.vendas.app.domain.PaymentType
import br.vendas.app.domain.Product
import br.vendas.app.domain.Purchase
import br.vendas.app.domain.PurchaseItem
import br.vendas.app.domain.PurchaseSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.util.zip.ZipInputStream

class DataExportTest {

    private val labels = ExportLabels(
        fileNames = listOf("clientes.csv", "produtos.csv", "vendas.csv", "itens.csv", "parcelas.csv", "pagamentos.csv"),
        customerColumns = listOf("ID", "Nome", "WhatsApp", "Observações", "Situação"),
        productColumns = listOf("ID", "Nome", "Preço", "Ativo"),
        saleColumns = listOf("ID", "ID cliente", "Cliente", "Data", "Forma", "Parcelas", "Produtos", "Juros", "Total", "Cancelada em", "Observações"),
        itemColumns = listOf("ID venda", "ID produto", "Produto", "Quantidade", "Preço", "Subtotal"),
        installmentColumns = listOf("ID venda", "Parcela", "Vencimento", "Valor", "Pago", "Falta", "Paga em"),
        paymentColumns = listOf("ID", "ID cliente", "Cliente", "Data", "Valor", "Observações"),
        yes = "Sim",
        no = "Não",
        customerStatus = listOf("Ativo", "Removido", "Anônimo"),
        paymentTypes = listOf("À vista", "Parcelado"),
        separator = ';',
        decimalMark = ',',
    )

    private val ana = Customer("c1", "Ana; \"Aninha\"", "+5521977776666", "=HYPERLINK(\"x\")")
    private val gone = Customer("c2", Customer.ANONYMIZED_NAME, "", null)
    private val bloco = Product("p1", "Bloco", Money(3000), active = false)
    private val sale = Purchase(
        id = "s1", customerId = "c1", purchaseDate = LocalDate.of(2026, 12, 1), paymentType = PaymentType.INSTALLMENTS,
        installmentCount = 2, total = Money(6600), source = PurchaseSource.APP, canceledAt = null, notes = "Linha 1\nLinha 2",
        items = listOf(PurchaseItem("i1", "p1", "Bloco", 2, Money(3000), Money(6000))),
        installments = listOf(
            Installment("n1", "s1", 1, Money(3300), LocalDate.of(2027, 1, 1), paidAt = null, paidAmount = Money(1000)),
            Installment("n2", "s1", 2, Money(3300), LocalDate.of(2027, 2, 1), paidAt = null),
        ),
        interestBasisPoints = 1000,
        interest = Money(600),
    )
    private val payment = Payment("pay1", "c1", Money(1000), LocalDate.of(2026, 12, 5), null, emptyList())
    private val snapshot = SalesSnapshot(
        customers = listOf(CustomerRecord(ana, active = true), CustomerRecord(gone, active = false)),
        products = listOf(bloco),
        purchases = listOf(sale),
        payments = listOf(payment),
    )

    /** Writes the expected CSV with ~ for each double quote, so it reads without escapes. */
    private fun String.q() = replace('~', '"')

    private fun lines(file: String) = DataExport.files(snapshot, labels).toMap().getValue(file).removePrefix("\uFEFF").split("\r\n")

    @Test
    fun `one file per kind of record, each starting with a BOM and its column titles`() {
        val files = DataExport.files(snapshot, labels)
        assertEquals(labels.fileNames, files.map { it.first })
        assertTrue(files.all { it.second.startsWith("\uFEFF") })
        assertEquals("ID;Nome;WhatsApp;Observações;Situação", lines("clientes.csv")[0])
    }

    @Test
    fun `separators, quotes and line breaks are quoted, and formulas are written as text`() {
        assertEquals("c1;~Ana; ~~Aninha~~~;(21) 97777-6666;~'=HYPERLINK(~~x~~)~;Ativo".q(), lines("clientes.csv")[1])
        assertEquals("c2;Cliente anônimo;;;Anônimo", lines("clientes.csv")[2])
        assertTrue(DataExport.files(snapshot, labels).toMap().getValue("vendas.csv").contains("~Linha 1\nLinha 2~".q()))
    }

    @Test
    fun `amounts use the decimal mark and keep every sale, item, installment and payment`() {
        assertEquals("p1;Bloco;30,00;Não", lines("produtos.csv")[1])
        assertTrue(lines("vendas.csv")[1].startsWith("s1;c1;~Ana; ~~Aninha~~~;2026-12-01;Parcelado;2;60,00;6,00;66,00;;".q()))
        assertEquals("s1;p1;Bloco;2;30,00;60,00", lines("itens.csv")[1])
        assertEquals("s1;1;2027-01-01;33,00;10,00;23,00;", lines("parcelas.csv")[1])
        assertEquals(4, lines("parcelas.csv").size) // titles, 2 installments, the empty end
        assertEquals("pay1;c1;~Ana; ~~Aninha~~~;2026-12-05;10,00;".q(), lines("pagamentos.csv")[1])
    }

    @Test
    fun `the zip holds the six files`() {
        val out = ByteArrayOutputStream()
        DataExport.write(snapshot, labels, out)
        val names = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            generateSequence { zip.nextEntry }.forEach { names += it.name }
        }
        assertEquals(labels.fileNames, names)
    }
}
