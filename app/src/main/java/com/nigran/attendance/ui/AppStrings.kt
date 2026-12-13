package com.nigran.attendance.ui

enum class AppLanguage(val code: String, val label: String) {
    URDU("ur", "اردو"),
    ENGLISH("en", "English")
}

data class LocalizedStrings(
    val appName: String,
    val languageLabel: String,
    val startAttendance: String,
    val addStudent: String,
    val attendanceTimeTitle: String,
    val startingTimeLabel: String,
    val endingTimeLabel: String,
    val endAttendanceButton: String,
    val manualAttendanceButton: String,
    val scanQrCodeButton: String,
    val scanStudentIdCardButton: String,
    val parentWhatsappLabel: String,
    val saveStudentButton: String,
    val spokenPresentWord: String,
    val presentStatus: String,
    val absentStatus: String,
    val absentMessageTemplate: String
)

fun stringsFor(language: AppLanguage): LocalizedStrings {
    return when (language) {
        AppLanguage.URDU -> LocalizedStrings(
            appName = "Nigran",
            languageLabel = "زبان: اردو / English",
            startAttendance = "حاضری شروع کریں",
            addStudent = "طالبعلم کا اندراج",
            attendanceTimeTitle = "حاضری کا وقت",
            startingTimeLabel = "ابتدائے وقت",
            endingTimeLabel = "انتہائے وقت",
            endAttendanceButton = "حاضری ختم کریں",
            manualAttendanceButton = "مینول حاضری",
            scanQrCodeButton = "Scan QR Code",
            scanStudentIdCardButton = "Scan Student ID Card",
            parentWhatsappLabel = "والد یا سرپرست کا واٹس ایپ نمبر",
            saveStudentButton = "اندراج محفوظ کریں",
            spokenPresentWord = "حاضر",
            presentStatus = "حاضر",
            absentStatus = "غیر حاضر",
            absentMessageTemplate = "آپ کا بچہ آج اسکول نہیں آیا"
        )

        AppLanguage.ENGLISH -> LocalizedStrings(
            appName = "Nigran",
            languageLabel = "Language: Urdu / English",
            startAttendance = "Start Attendance",
            addStudent = "Add Student",
            attendanceTimeTitle = "Attendance Time",
            startingTimeLabel = "Starting Time",
            endingTimeLabel = "Ending Time",
            endAttendanceButton = "End Attendance",
            manualAttendanceButton = "Manual Attendance",
            scanQrCodeButton = "Scan QR Code",
            scanStudentIdCardButton = "Scan Student ID Card",
            parentWhatsappLabel = "Parent / Guardian WhatsApp Number",
            saveStudentButton = "Save Student",
            spokenPresentWord = "Present",
            presentStatus = "Present",
            absentStatus = "Absent",
            absentMessageTemplate = "Your child did not come to school today"
        )
    }
}
