package com.nigran.attendance.data

import android.content.Context
import com.nigran.attendance.ui.AppLanguage

object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("nigran_prefs", Context.MODE_PRIVATE)

    fun lang(ctx: Context): AppLanguage =
        if (sp(ctx).getString("lang", "ur") == "en") AppLanguage.ENGLISH else AppLanguage.URDU

    fun setLang(ctx: Context, l: AppLanguage) {
        sp(ctx).edit().putString("lang", if (l == AppLanguage.ENGLISH) "en" else "ur").apply()
    }

    // پس منظر میں اطلاعات چیک کرنے والے ورکر کے لیے
    fun saveSession(ctx: Context, uid: String, schoolId: String, role: String) {
        sp(ctx).edit().putString("uid", uid).putString("schoolId", schoolId).putString("role", role).apply()
    }

    fun clearSession(ctx: Context) {
        sp(ctx).edit().remove("uid").remove("schoolId").remove("role").apply()
    }

    fun uid(ctx: Context) = sp(ctx).getString("uid", "") ?: ""
    fun schoolId(ctx: Context) = sp(ctx).getString("schoolId", "") ?: ""
    fun role(ctx: Context) = sp(ctx).getString("role", "") ?: ""

    fun lastNotif(ctx: Context) = sp(ctx).getLong("lastNotif", 0L)
    fun setLastNotif(ctx: Context, v: Long) {
        sp(ctx).edit().putLong("lastNotif", v).apply()
    }
}
