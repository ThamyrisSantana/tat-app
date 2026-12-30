package br.vendas.app.ui.common

import android.text.format.DateFormat
import androidx.annotation.VisibleForTesting
import br.vendas.app.core.ui.R
import br.vendas.app.domain.SHOP_ZONE
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/**
 * The locale's date pattern for a skeleton such as "ddMM": Android's DateFormat. JVM unit tests have
 * no Android, so MainDispatcherRule puts a plain one here; setting it drops the formats built so far.
 */
@VisibleForTesting
var bestDatePattern: (Locale, String) -> String = DateFormat::getBestDateTimePattern
    set(value) {
        field = value
        formats = null
    }

/** Date formats of the language the app is showing, built once per language. */
private class DateFormats(val locale: Locale) {
    private fun best(skeleton: String) = DateTimeFormatter.ofPattern(bestDatePattern(locale, skeleton), locale)

    /** "25/11/2026" / "11/25/26" */
    val full: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)

    /** "25/11" / "11/25" */
    val short: DateTimeFormatter = best("ddMM")

    /** "quarta-feira, 25 de novembro" / "Wednesday, November 25" */
    val long: DateTimeFormatter = best("EEEEdMMMM")

    /** "terça-feira, 15 de dezembro de 2026" / "Tuesday, December 15, 2026" */
    val withWeekday: DateTimeFormatter = best("EEEEdMMMMyyyy")

    /** "novembro de 2026" / "November 2026" */
    val monthYear: DateTimeFormatter = best("MMMMyyyy")
}

@Volatile
private var formats: DateFormats? = null

private fun formats(): DateFormats {
    val locale = Locale.getDefault()
    return formats?.takeIf { it.locale == locale } ?: DateFormats(locale).also { formats = it }
}

fun LocalDate.formatFull(): String = format(formats().full)

fun LocalDate.formatShort(): String = format(formats().short)

/** "Quarta-feira, 25 de novembro" */
fun LocalDate.formatLong(): String = format(formats().long).replaceFirstChar { it.uppercase() }

/**
 * "Terça, 15 de dezembro de 2026" / "Tuesday, December 15, 2026": the calendar's chosen date. The
 * Portuguese weekday drops "-feira", as in the owner's design of 2026-12-15.
 */
fun LocalDate.formatWithWeekday(): String = format(formats().withWeekday).replace("-feira", "").replaceFirstChar { it.uppercase() }

fun OffsetDateTime.formatFull(): String = atZoneSameInstant(SHOP_ZONE).toLocalDate().formatFull()

/** "Nov" */
fun YearMonth.shortName(): String =
    month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).removeSuffix(".").replaceFirstChar { it.uppercase() }

/** "Novembro de 2026" */
fun YearMonth.longName(): String = atDay(1).format(formats().monthYear).replaceFirstChar { it.uppercase() }

/** "nov/2026" */
fun YearMonth.compactName(): String =
    month.getDisplayName(TextStyle.SHORT, Locale.getDefault()).removeSuffix(".") + "/$year"

/** "R$ 1,2 mil" for tight spots such as chart labels. */
fun br.vendas.app.domain.Money.formatCompact(text: AppText): String {
    val reais = cents / 100.0
    val locale = Locale.getDefault()
    return when {
        reais >= 1_000_000 -> text.get(R.string.money_compact_millions, "%.1f".format(locale, reais / 1_000_000))
        reais >= 1_000 -> text.get(R.string.money_compact_thousands, "%.1f".format(locale, reais / 1_000))
        else -> "R$ %.0f".format(locale, reais)
    }
}
