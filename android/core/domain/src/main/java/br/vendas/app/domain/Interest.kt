package br.vendas.app.domain

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * Interest on a sale in installments, as a percent of what the items cost. Mirrors
 * public.create_purchase and public.update_purchase in the database, which are the source of
 * truth (docs/adr/0018-interest-on-installments.md). Percents are kept in basis points
 * (1050 = 10.5%) so they stay exact, as numeric(5, 2) does on the server.
 */
object Interest {

    /** 100%, the most allowed. */
    const val MAX_BASIS_POINTS = 10_000

    private const val BASIS_POINTS_PER_UNIT = 10_000L
    private const val HALF = BASIS_POINTS_PER_UNIT / 2
    private val PLAIN_PERCENT = Regex("""^\d+([.,]\d{1,2})?$""")

    /** [subtotal] x the percent, rounded half up to the cent (as round(…, 2) in the database). */
    fun amount(subtotal: Money, basisPoints: Int): Money {
        require(basisPoints in 0..MAX_BASIS_POINTS) { "interest must be 0..100%, was $basisPoints bp" }
        return Money((subtotal.cents * basisPoints + HALF) / BASIS_POINTS_PER_UNIT)
    }

    /**
     * Reads a percent typed by a person: "10", "2,5", "2.5", "10%", " 3,75 % ". Empty means no
     * interest (0). Returns null for anything else: more than two decimals, above 100, negative.
     */
    fun parsePercent(text: String): Int? {
        val cleaned = text.replace("%", "").replace(" ", "").replace(" ", "").trim()
        if (cleaned.isEmpty()) return 0
        if (!PLAIN_PERCENT.matches(cleaned)) return null
        val basisPoints = BigDecimal(cleaned.replace(',', '.')).movePointRight(2).intValueExact()
        return basisPoints.takeIf { it <= MAX_BASIS_POINTS }
    }

    /** "10", "2,5" or "3,75" in pt-BR ("2.5" in English), without the % sign, as typed in a field. */
    fun formatPercent(basisPoints: Int, locale: Locale): String =
        DecimalFormat("0.##", DecimalFormatSymbols.getInstance(locale)).format(BigDecimal.valueOf(basisPoints.toLong(), 2))

    /** The percent as the database takes it, with two decimals: 10.50 (its toString never uses an exponent). */
    fun toDecimal(basisPoints: Int): BigDecimal = BigDecimal.valueOf(basisPoints.toLong(), 2)
}
