package com.nigran.attendance.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

enum class AppLanguage(val label: String) {
    URDU("اردو"),
    ENGLISH("English")
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.URDU }

/** اردو یا انگلش متن: tr("اردو", "English") */
@Composable
fun tr(ur: String, en: String): String =
    if (LocalAppLanguage.current == AppLanguage.URDU) ur else en

fun trL(lang: AppLanguage, ur: String, en: String): String =
    if (lang == AppLanguage.URDU) ur else en
