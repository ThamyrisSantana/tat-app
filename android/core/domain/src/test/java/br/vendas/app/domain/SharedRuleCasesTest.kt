package br.vendas.app.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Runs the cases in shared/rule-cases against the app's mirror of the database rules.
 * supabase/tests/shared-cases.test.mjs runs the same files against the SQL functions,
 * so a rule that changes on one side only fails one of the two suites.
 */
class SharedRuleCasesTest {

    private val today = LocalDate.of(2026, 12, 1)

    @Test
    fun `installment plan matches the shared cases`() {
        cases("installment-plan.json").forEach { case ->
            val name = case.string("name")
            val count = case.getValue("count").jsonPrimitive.int
            val purchaseDate = LocalDate.parse(case.string("purchase_date"))
            val firstDue = case.stringOrNull("first_due")?.let(LocalDate::parse)
                ?: InstallmentPlan.defaultFirstDueDate(purchaseDate)

            val got = InstallmentPlan.calculate(money(case.string("total")), count, firstDue)
                .map { it.amount to it.dueDate }

            val expect = case["expect"]
            if (expect != null) {
                assertEquals(name, expect.jsonArray.map { it.jsonObject.planned() }, got)
            } else {
                assertEquals(name, count, got.size)
                assertEquals(name, case.getValue("expect_first").jsonObject.planned(), got.first())
                assertEquals(name, case.getValue("expect_last").jsonObject.planned(), got.last())
            }
        }
    }

    @Test
    fun `interest matches the shared cases`() {
        cases("interest.json").forEach { case ->
            val name = case.string("name")
            val count = case.getValue("count").jsonPrimitive.int
            val subtotal = money(case.string("subtotal"))
            val basisPoints = Interest.parsePercent(case.string("percent")) ?: error("$name: bad percent")

            val interest = Interest.amount(subtotal, basisPoints)
            val total = subtotal + interest
            val got = InstallmentPlan.calculate(total, count, LocalDate.of(2026, 4, 10)).map { it.amount }

            assertEquals(name, money(case.string("expect_interest")), interest)
            assertEquals(name, money(case.string("expect_total")), total)
            assertEquals(name, case.getValue("expect").jsonArray.map { money(it.jsonPrimitive.content) }, got)
        }
    }

    @Test
    fun `payment split matches the shared cases`() {
        cases("payments.json").forEach { case ->
            val name = case.string("name")
            val sale = case.getValue("sale").jsonObject
            val total = money(sale.string("unit_price")) * sale.getValue("quantity").jsonPrimitive.int
            val firstDue = sale.intOrNull("first_due_in_days")?.let { today.plusDays(it.toLong()) }
                ?: InstallmentPlan.defaultFirstDueDate(today)
            val plan = InstallmentPlan.calculate(total, sale.getValue("installments").jsonPrimitive.int, firstDue)
            val paid = LongArray(plan.size)

            case.getValue("payments").jsonArray.forEachIndexed { index, element ->
                val payment = element.jsonObject
                val candidates = plan.map {
                    AllocationCandidate(
                        installmentId = "i${it.number}",
                        remaining = Money(it.amount.cents - paid[it.number - 1]),
                        dueDate = it.dueDate,
                        purchaseOrder = 0,
                        number = it.number,
                    )
                }
                PaymentAllocator.allocate(
                    amount = money(payment.string("amount")),
                    candidates = candidates,
                    paidOn = today,
                    preferredInstallmentId = payment.intOrNull("installment")?.let { "i$it" },
                    chosenInstallmentIds = payment["installments"]?.jsonArray.orEmpty()
                        .map { "i${it.jsonPrimitive.int}" }.toSet(),
                ).forEach { allocation ->
                    paid[allocation.installmentId.removePrefix("i").toInt() - 1] += allocation.amount.cents
                }

                val expected = payment.getValue("expect_paid").jsonArray.map { money(it.jsonPrimitive.content).cents }
                assertEquals("$name (payment ${index + 1})", expected, paid.toList())
            }
        }
    }

    private fun cases(file: String): List<JsonObject> {
        val root = generateSequence(File("").absoluteFile) { it.parentFile }
            .firstOrNull { File(it, "shared/rule-cases").isDirectory }
            ?: error("shared/rule-cases not found above ${File("").absolutePath}")
        val json = Json.parseToJsonElement(File(root, "shared/rule-cases/$file").readText())
        return json.jsonObject.getValue("cases").jsonArray.map { it.jsonObject }
    }

    private fun money(text: String) = Money.fromBigDecimal(BigDecimal(text))

    private fun JsonObject.planned() = money(string("amount")) to LocalDate.parse(string("due"))

    private fun JsonObject.string(key: String) = getValue(key).jsonPrimitive.content

    private fun JsonObject.stringOrNull(key: String): String? = this[key].takeUnless { it == null || it is JsonNull }?.jsonPrimitive?.content

    private fun JsonObject.intOrNull(key: String): Int? = this[key].takeUnless { it == null || it is JsonNull }?.jsonPrimitive?.int
}
