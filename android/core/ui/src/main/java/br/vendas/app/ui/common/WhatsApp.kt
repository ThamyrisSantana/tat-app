package br.vendas.app.ui.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import br.vendas.app.core.ui.R
import br.vendas.app.domain.PhoneNumbers
import java.net.URLEncoder

/** Opens WhatsApp (or the browser) with [message] ready to send to [phone]. Sends nothing by itself. */
fun openWhatsApp(context: Context, phone: String, message: String) {
    val text = URLEncoder.encode(message, "UTF-8").replace("+", "%20")
    val uri = Uri.parse("https://wa.me/${PhoneNumbers.waMeDigits(phone)}?text=$text")
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.whatsapp_missing), Toast.LENGTH_LONG).show()
    }
}

/**
 * WhatsApp apps tried in order. Business comes first: a seller who has both
 * usually talks to her customers from the business number.
 */
private val WhatsAppPackages = listOf("com.whatsapp.w4b", "com.whatsapp")

/**
 * Opens the WhatsApp chat with [phone] with the image at [image] attached and
 * [caption] as its text, ready to send. Sends nothing by itself. Returns false
 * when no WhatsApp app could take it, so the caller can fall back to the
 * system share sheet.
 */
fun sendImageOnWhatsApp(context: Context, phone: String, image: Uri, caption: String): Boolean {
    for (packageName in WhatsAppPackages) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            setPackage(packageName)
            putExtra(Intent.EXTRA_STREAM, image)
            putExtra(Intent.EXTRA_TEXT, caption)
            putExtra("jid", PhoneNumbers.whatsAppJid(phone))
            clipData = ClipData.newRawUri(caption, image)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
            return true
        } catch (e: ActivityNotFoundException) {
            // Try the next app.
        }
    }
    return false
}
