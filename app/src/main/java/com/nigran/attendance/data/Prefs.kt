package com.nigran.attendance.data

import android.content.Context
import android.provider.Settings
import com.nigran.attendance.ui.AppLanguage

object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("nigran_prefs", Context.MODE_PRIVATE)

    // ---------- زبان ----------
    fun lang(ctx: Context): AppLanguage =
        if (sp(ctx).getString("lang", "ur") == "en") AppLanguage.ENGLISH else AppLanguage.URDU

    fun setLang(ctx: Context, l: AppLanguage) {
        sp(ctx).edit().putString("lang", if (l == AppLanguage.ENGLISH) "en" else "ur").apply()
    }

    // ---------- ڈیوائس کی پہچان ----------
    fun deviceId(ctx: Context): String {
        val a = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ANDROID_ID)
        return if (a.isNullOrBlank()) (sp(ctx).getString("devfallback", null) ?: java.util.UUID.randomUUID().toString().also {
            sp(ctx).edit().putString("devfallback", it).apply()
        }) else a
    }

    // ---------- لاگ ان سیشن ----------
    fun mode(ctx: Context) = sp(ctx).getString("mode", "") ?: ""          // admin | teacher | ""
    fun schoolId(ctx: Context) = sp(ctx).getString("schoolId", "") ?: ""
    fun licenseKey(ctx: Context) = sp(ctx).getString("licenseKey", "") ?: ""
    fun teacherId(ctx: Context) = sp(ctx).getString("teacherId", "") ?: ""
    fun teacherName(ctx: Context) = sp(ctx).getString("teacherName", "") ?: ""
    fun teacherClasses(ctx: Context): List<String> =
        (sp(ctx).getString("teacherClasses", "") ?: "").split("|").filter { it.isNotBlank() }

    fun saveAdminSession(ctx: Context, schoolId: String, key: String) {
        sp(ctx).edit().putString("mode", "admin").putString("schoolId", schoolId).putString("licenseKey", key)
            .putString("role", "admin").putString("uid", "admin").apply()
    }

    fun saveTeacherSession(ctx: Context, schoolId: String, id: String, name: String, classes: List<String>) {
        sp(ctx).edit().putString("mode", "teacher").putString("schoolId", schoolId)
            .putString("teacherId", id).putString("teacherName", name)
            .putString("teacherClasses", classes.joinToString("|"))
            .putString("role", "teacher").putString("uid", id).apply()
    }

    fun clearLogin(ctx: Context) {
        sp(ctx).edit().remove("mode").remove("teacherId").remove("teacherName").remove("teacherClasses")
            .remove("role").remove("uid").apply()
    }

    // ---------- استاد کے فون کا اسکول سے جوڑ (لاگ آؤٹ پر بھی رہتا ہے) ----------
    fun linkedSchool(ctx: Context) = sp(ctx).getString("linkedSchool", "") ?: ""
    fun linkedKey(ctx: Context) = sp(ctx).getString("linkedKey", "") ?: ""
    fun linkTeacherDevice(ctx: Context, schoolId: String, key: String) {
        sp(ctx).edit().putString("linkedSchool", schoolId).putString("linkedKey", key).apply()
    }
    fun unlinkTeacherDevice(ctx: Context) {
        sp(ctx).edit().remove("linkedSchool").remove("linkedKey").apply()
    }
    fun setLicenseKey(ctx: Context, key: String) {
        sp(ctx).edit().putString("licenseKey", key).apply()
    }

    // ---------- لائسنس کی آف لائن جانچ ----------
    fun lastVerified(ctx: Context) = sp(ctx).getLong("lastVerified", 0L)
    fun setLastVerified(ctx: Context, v: Long) { sp(ctx).edit().putLong("lastVerified", v).apply() }
    fun maxSeen(ctx: Context) = sp(ctx).getLong("maxSeen", 0L)
    fun setMaxSeen(ctx: Context, v: Long) { sp(ctx).edit().putLong("maxSeen", v).apply() }

    // ---------- اطلاعات کا ورکر ----------
    fun uid(ctx: Context) = sp(ctx).getString("uid", "") ?: ""
    fun role(ctx: Context) = sp(ctx).getString("role", "") ?: ""
    fun lastNotif(ctx: Context) = sp(ctx).getLong("lastNotif", 0L)
    fun setLastNotif(ctx: Context, v: Long) { sp(ctx).edit().putLong("lastNotif", v).apply() }
}
