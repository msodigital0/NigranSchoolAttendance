package com.nigran.attendance.alerts

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.nigran.attendance.ui.AppLanguage

object WhatsAppNotifier {

    fun buildPresentMessage(language: AppLanguage, qrCode: String): String {
        return when (language) {
            AppLanguage.URDU -> "نگران (Nigran): آپ کا بچہ ($qrCode) آج مقررہ وقت پر اسکول/ادارے میں حاضر ہو گیا ہے۔"
            AppLanguage.ENGLISH -> "Nigran: Your child ($qrCode) has arrived at school on time today."
        }
    }

    fun buildAbsentMessage(language: AppLanguage, absentTemplate: String, qrCode: String): String {
        return when (language) {
            AppLanguage.URDU -> "نگران (Nigran): $absentTemplate ($qrCode)"
            AppLanguage.ENGLISH -> "Nigran: $absentTemplate ($qrCode)"
        }
    }

    fun openWhatsAppChat(context: Context, rawPhone: String, message: String): Boolean {
        val cleanedPhone = rawPhone.filter { it.isDigit() }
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
