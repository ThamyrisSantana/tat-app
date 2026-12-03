package br.vendas.app.ui.common

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import br.vendas.app.R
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

/** WhatsApp, then WhatsApp Business: the first one installed is used. */
private val whatsAppPackages = listOf("com.whatsapp", "com.whatsapp.w4b")

/**
 * Opens the WhatsApp chat with [phone] with the image at [image] and [caption]
 * attached, so the seller only has to tap send. Returns false when no WhatsApp
 * app is installed, so the caller can fall back to the system share sheet.
 */
fun sendImageOnWhatsApp(context: Context, phone: String, image: Uri, caption: String): Boolean {
    for (app in whatsAppPackages) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            setPackage(app)
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, image)
            putExtra(Intent.EXTRA_TEXT, caption)
            putExtra("jid", PhoneNumbers.whatsAppJid(phone))
            clipData = ClipData.newRawUri(null, image)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(intent)
            return true
        } catch (e: ActivityNotFoundException) {
            // Not installed: try the next app.
        }
    }
    return false
}
