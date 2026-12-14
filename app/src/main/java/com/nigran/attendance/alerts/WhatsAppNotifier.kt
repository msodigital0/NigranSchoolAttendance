package com.nigran.attendance.alerts

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.nigran.attendance.ui.AppLanguage

object WhatsAppNotifier {

    fun buildPresentMessage(language: AppLanguage, studentName: String): String {
        return when (language) {
            AppLanguage.URDU -> "نگران (Nigran): آپ کا بچہ ($studentName) آج مقررہ وقت پر اسکول/ادارے میں حاضر ہو گیا ہے۔"
            AppLanguage.ENGLISH -> "Nigran: Your child ($studentName) has arrived at school on time today."
        }
    }

    fun buildAbsentMessage(language: AppLanguage, absentTemplate: String, studentName: String): String {
        return when (language) {
            AppLanguage.URDU -> "نگران (Nigran): $absentTemplate ($studentName)"
            AppLanguage.ENGLISH -> "Nigran: $absentTemplate ($studentName)"
        }
    }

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

    fun openWhatsAppChat(context: Context, rawPhone: String, message: String): Boolean {
        val cleanedPhone = normalizePhone(rawPhone)
        if (cleanedPhone.isEmpty()) return false

        val encodedMessage = Uri.encode(message)
        val uri = Uri.parse("https://wa.me/$cleanedPhone?text=$encodedMessage")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
