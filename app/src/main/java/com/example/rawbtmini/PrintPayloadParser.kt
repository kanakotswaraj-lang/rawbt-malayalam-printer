package com.smilekart.pos.malayalam

import android.net.Uri
import android.util.Base64
import org.json.JSONObject

object PrintPayloadParser {

    fun extractReceiptText(uri: Uri?): String? {
        if (uri == null) return null
        if (!uri.scheme.equals("myprint", ignoreCase = true)) return null
        if (uri.host != null && !uri.host.equals("print", ignoreCase = true)) return null

        val directText = uri.getQueryParameter("text")
        if (!directText.isNullOrBlank()) {
            return directText.trim()
        }

        val encodedPayload = uri.getQueryParameter("payload") ?: return null
        if (encodedPayload.isBlank()) return null

        return try {
            val decodedBytes = Base64.decode(encodedPayload, Base64.DEFAULT)
            val rawText = String(decodedBytes, Charsets.UTF_8).trim()

            if (rawText.startsWith("{")) {
                formatJsonBill(JSONObject(rawText))
            } else {
                rawText
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatJsonBill(json: JSONObject): String {
        val sb = StringBuilder()
        val shop = json.optString("shop", "")
        val date = json.optString("date", "")
        val total = json.optString("total", "")

        if (shop.isNotEmpty()) sb.appendLine(shop)
        if (date.isNotEmpty()) sb.appendLine("തീയതി: $date")
        sb.appendLine("------------------------")

        val items = json.optJSONArray("items")
        if (items != null) {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val name = item.optString("name", "")
                val qty = item.optString("qty", "")
                val price = item.optString("price", "")
                sb.appendLine("$name x$qty = ₹$price")
            }
            sb.appendLine("------------------------")
        }

        if (total.isNotEmpty()) sb.appendLine("ആകെ തുക: ₹$total")
        return sb.toString().trim()
    }
}
