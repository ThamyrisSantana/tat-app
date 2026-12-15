package br.vendas.app.ui.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * The TAT icon set: rounded 1.8 strokes on a 24x24 grid, taken from the design.
 * Tinted like any Icon. Circles and rectangles are written as path arcs.
 */
object AppIcons {

    val Home by icon("M3 10l9-7 9 7v10a2 2 0 0 1-2 2h-4v-7H9v7H5a2 2 0 0 1-2-2z")

    val Customers by icon(
        "M5.5 8a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0",
        "M2.5 20v-.5A5.5 5.5 0 0 1 8 14h2a5.5 5.5 0 0 1 5.5 5.5v.5",
        "M16 4.6a3.5 3.5 0 0 1 0 6.8M18 14.2a5.5 5.5 0 0 1 3.5 5.3v.5",
    )

    val Person by icon(
        "M8.5 7.5a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0",
        "M4.5 20.5v-.5A5.5 5.5 0 0 1 10 14.5h4a5.5 5.5 0 0 1 5.5 5.5v.5",
    )

    /** A person with a minus: a customer whose record was removed. */
    val PersonRemoved by icon(
        "M5.5 7.5a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0",
        "M1.5 20.5v-.5A5.5 5.5 0 0 1 7 14.5h4a5.5 5.5 0 0 1 5.5 5.5v.5",
        "M16 10.5h6",
    )

    private const val CALENDAR = "M5 4.5h14a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-13a2 2 0 0 1 2-2zM16 2.5v4M8 2.5v4M3 10h18"

    val Calendar by icon(CALENDAR)
    val Clock by icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M12 7v5l3 2")

    /** Installments to receive. */
    val CalendarCheck by icon(CALENDAR, "M9 15.5l2 2 4-4")

    val BarChart by icon("M3 3v18h18M8 17v-4M13 17V8M18 17v-7")

    val Tag by icon(
        "M20.6 13.4l-7.2 7.2a2 2 0 0 1-2.8 0L3 13V3h10l7.6 7.6a2 2 0 0 1 0 2.8z",
        "M6 7.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0 -3 0",
    )

    val Settings by icon(
        "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
    )

    /** A bell: the "Avisos" screen. */
    val Bell by icon("M18 8a6 6 0 0 0-12 0c0 7-3 9.5-3 9.5h18S18 15 18 8", "M10.3 21a1.9 1.9 0 0 0 3.4 0")

    /** A phone: the phone's own settings ("Notificações do TAT no celular"). */
    val Phone by icon("M8 2.5h8a2 2 0 0 1 2 2v15a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2v-15a2 2 0 0 1 2-2z", "M11 18h2")

    val Back by icon("M19 12H5M12 19l-7-7 7-7")
    val ChevronRight by icon("M9 18l6-6-6-6")
    val ChevronLeft by icon("M15 18l-6-6 6-6")
    val ChevronDown by icon("M6 9l6 6 6-6")
    val ChevronUp by icon("M6 15l6-6 6 6")
    val Plus by icon("M12 5v14M5 12h14")
    val Close by icon("M6 6l12 12M18 6L6 18")
    val Check by icon("M20 6L9 17l-5-5")
    val Search by icon("M3.5 11a7.5 7.5 0 1 0 15 0a7.5 7.5 0 1 0 -15 0", "M20.5 20.5l-4.2-4.2")

    /** Chat bubble, used for WhatsApp actions. */
    val Chat by icon("M21 11.5a8.4 8.4 0 0 1-12.3 7.5L3 21l2-5.6A8.4 8.4 0 1 1 21 11.5z")

    val Edit by icon("M12 20h9", "M16.5 3.5a2.1 2.1 0 0 1 3 3L7 19l-4 1 1-4z")
    val Trash by icon("M3 6h18M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2")
    val Share by icon(
        "M15 5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M3 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M15 19a3 3 0 1 0 6 0a3 3 0 1 0 -6 0",
        "M8.6 13.5l6.8 4M15.4 6.5l-6.8 4",
    )
    val Download by icon("M12 3v12M7 10l5 5 5-5M5 21h14")
    val Warning by icon("M10.3 3.9L1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z", "M12 9v4M12 17h.01")

    /** No connection: a Wi-Fi fan crossed out. */
    val WifiOff by icon(
        "M12 20h.01M8.5 16.4a5 5 0 0 1 7 0M5 12.9a10 10 0 0 1 5.2-2.7M19 12.9a10 10 0 0 0-2-1.5",
        "M2 8.8a15 15 0 0 1 4.2-2.6M22 8.8a15 15 0 0 0-11.3-3.8M2 2l20 20",
    )
    val Info by icon("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0", "M12 8h.01M11 12h1v4h1")
    val SignOut by icon("M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4M16 17l5-5-5-5M21 12H9")
    val Mail by icon("M4.5 4.5h15a2 2 0 0 1 2 2v11a2 2 0 0 1-2 2h-15a2 2 0 0 1-2-2v-11a2 2 0 0 1 2-2z", "M3 6l9 7 9-7")
    val Lock by icon("M6 10.5h12a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z", "M8 10.5V7a4 4 0 0 1 8 0v3.5")
    val Eye by icon("M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z", "M9 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0")
    val EyeOff by icon(
        "M3 3l18 18M10.6 5.1A10.6 10.6 0 0 1 12 5c6.5 0 10 7 10 7a17 17 0 0 1-3 3.9M6.6 6.6C3.8 8.4 2 12 2 12s3.5 7 10 7a9.7 9.7 0 0 0 5.4-1.6M9.9 9.9a3 3 0 0 0 4.2 4.2",
    )

    /** A paper slip with a torn edge: the receipt. */
    val Receipt by icon("M6 2h12v20l-3-2-3 2-3-2-3 2z", "M9 7h6M9 11h6M9 15h3")

    /** A sticky note with a folded corner: a note on a payment. */
    val Note by icon("M5 3.5h14a1.5 1.5 0 0 1 1.5 1.5v9.5l-6 6H5A1.5 1.5 0 0 1 3.5 19V5A1.5 1.5 0 0 1 5 3.5z", "M14.5 20.5v-6h6")

    /** A banknote: money received. */
    val Cash by icon(
        "M4 6h16a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2z",
        "M9.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0",
    )

    /** Wallet: money to receive. */
    val Wallet by icon(
        "M4 6h15a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a1 1 0 0 1 1-1z",
        "M16 13h.01M3 9h18",
    )

    private fun icon(vararg paths: String) = lazy {
        val name = paths.first().take(12)
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { data ->
                addPath(
                    pathData = addPathNodes(data),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 1.8f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()
    }
}
