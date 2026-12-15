package com.nigran.attendance.alerts

import android.content.Context
import android.content.Intent
import android.net.Uri

object WhatsAppNotifier {

    /** 03001234567 -> 923001234567 ، 0092300... -> 92300... */
    fun normalizePhone(rawPhone: String): String {
        var digits = rawPhone.filter { it.isDigit() }
        digits = when {
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") -> "92" + digits.drop(1)
            else -> digits
        }
        return digits
    }

    fun open(context: Context, rawPhone: String, message: String): Boolean {
        val phone = normalizePhone(rawPhone)
        if (phone.isEmpty()) return false
        val uri = Uri.parse("https://wa.me/$phone?text=${Uri.encode(message)}")
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
