package com.nigran.attendance.data

import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** استاد کے پاس ورڈ سادہ متن میں نہیں رکھے جاتے، نمک (salt) کے ساتھ ہیش ہوتے ہیں */
object Crypto {
    fun newSalt(): String {
        val b = ByteArray(16)
        SecureRandom().nextBytes(b)
        return Base64.encodeToString(b, Base64.NO_WRAP)
    }

    fun hash(password: String, salt: String): String {
        val spec = PBEKeySpec(password.toCharArray(), Base64.decode(salt, Base64.NO_WRAP), 20000, 256)
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        return Base64.encodeToString(f.generateSecret(spec).encoded, Base64.NO_WRAP)
    }

    fun verify(password: String, salt: String, expected: String): Boolean =
        try {
            hash(password, salt) == expected
        } catch (e: Exception) {
            false
        }

    /** اسکول کوڈ: 8 حرف (الجھانے والے حروف کے بغیر) */
    fun schoolCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val r = SecureRandom()
        return (1..8).map { chars[r.nextInt(chars.length)] }.joinToString("")
    }
}
