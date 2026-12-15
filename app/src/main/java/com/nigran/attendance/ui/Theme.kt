package com.nigran.attendance.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.isSpecified
import com.nigran.attendance.R

val NooriFont = FontFamily(Font(R.font.jameel_noori_nastaleeq))

private fun TextStyle.nastaleeq(): TextStyle = copy(
    fontFamily = NooriFont,
    lineHeight = if (fontSize.isSpecified) fontSize * 1.9f else lineHeight
)

/** اردو میں جمیل نوری نستعلیق، انگلش میں ڈیفالٹ فونٹ */
fun nigranTypography(lang: AppLanguage): Typography {
    val b = Typography()
    if (lang == AppLanguage.ENGLISH) return b
    return b.copy(
        displayLarge = b.displayLarge.nastaleeq(),
        displayMedium = b.displayMedium.nastaleeq(),
        displaySmall = b.displaySmall.nastaleeq(),
        headlineLarge = b.headlineLarge.nastaleeq(),
        headlineMedium = b.headlineMedium.nastaleeq(),
        headlineSmall = b.headlineSmall.nastaleeq(),
        titleLarge = b.titleLarge.nastaleeq(),
        titleMedium = b.titleMedium.nastaleeq(),
        titleSmall = b.titleSmall.nastaleeq(),
        bodyLarge = b.bodyLarge.nastaleeq(),
        bodyMedium = b.bodyMedium.nastaleeq(),
        bodySmall = b.bodySmall.nastaleeq(),
        labelLarge = b.labelLarge.nastaleeq(),
        labelMedium = b.labelMedium.nastaleeq(),
        labelSmall = b.labelSmall.nastaleeq()
    )
}
