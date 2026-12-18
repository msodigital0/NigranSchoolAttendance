package com.nigran.attendance.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class School(
    val id: String = "",
    val name: String = "",
    val address: String = "",
    val phone: String = "",
    val ownerUid: String = "",
    val weeklyOff: List<Int> = listOf(1),      // Calendar.SUNDAY = 1 ... SATURDAY = 7
    val startTime: String = "08:00",
    val lateAfter: String = "08:30",
    val autoPresentAlert: Boolean = false,
    val tplPresent: String = "",
    val tplAbsent: String = "",
    val tplLate: String = "",
    val tplLeave: String = "",
    val code: String = "",                  // اساتذہ کے فون جوڑنے کا اسکول کوڈ
    val licenseKey: String = "",
    val logoBase64: String = "",
    val msgLang: String = "ur",             // والدین کے پیغام کی زبان: ur | en
    val smsAuto: Boolean = false,
    val smsPresent: Boolean = true,
    val smsLate: Boolean = true,
    val smsAbsent: Boolean = true,
    val smsLeave: Boolean = true
)

data class UserProfile(
    val uid: String = "",
    val schoolId: String = "",
    val role: String = "teacher",             // admin | teacher
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val classes: List<String> = emptyList(),
    val active: Boolean = true
)

data class Student(
    val id: String = "",                    // = idKey(idNumber)
    val name: String = "",
    val fatherName: String = "",
    val className: String = "",
    val section: String = "",
    val gender: String = "",
    val dob: String = "",
    val admissionNo: String = "",
    val idNumber: String = "",
    val parentPhone: String = "",
    val address: String = "",
    val status: String = "active",            // active | left | passed
    val feeDiscount: Double = 0.0,
    val qrPrinted: Boolean = false,
    val createdAt: Long = 0L
)

data class Attendance(
    val id: String = "",
    val date: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val status: String = "P",                 // P present, L late, A absent, V leave
    val time: Long = 0L,
    val markedBy: String = "",
    val manual: Boolean = false,
    val notified: Boolean = false
)

data class Closure(
    val id: String = "",
    val date: String = "",
    val className: String = "",
    val by: String = ""
)

data class StaffAtt(
    val id: String = "",
    val date: String = "",
    val uid: String = "",
    val name: String = "",
    val status: String = "P",
    val time: Long = 0L
)

data class Holiday(
    val id: String = "",
    val title: String = "",
    val startDate: String = "",
    val endDate: String = "",
    val kind: String = "holiday"              // holiday | event | exam
)

data class Paper(
    val subject: String = "",
    val date: String = "",
    val time: String = "",
    val room: String = "",
    val totalMarks: Double = 100.0,
    val passMarks: Double = 33.0
)

data class Exam(
    val id: String = "",
    val title: String = "",
    val type: String = "monthly",
    val className: String = "",
    val startDate: String = "",
    val published: Boolean = false,
    val papers: List<Paper> = emptyList(),
    val createdAt: Long = 0L
)

data class Mark(
    val id: String = "",
    val examId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val marks: Map<String, Double> = emptyMap(),
    val absentSubjects: List<String> = emptyList()
)

data class ComplaintEvent(
    val status: String = "",
    val note: String = "",
    val by: String = "",
    val at: Long = 0L
)

data class Complaint(
    val id: String = "",
    val type: String = "other",
    val regarding: String = "",
    val description: String = "",
    val photoBase64: String = "",
    val status: String = "submitted",         // submitted | review | approved | rejected | resolved
    val createdBy: String = "",
    val createdByName: String = "",
    val createdAt: Long = 0L,
    val adminNote: String = "",
    val history: List<ComplaintEvent> = emptyList()
)

data class Notice(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val targetClass: String = "",             // "" = all
    val createdBy: String = "",
    val createdAt: Long = 0L
)

data class Notif(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val audience: List<String> = emptyList(),
    val route: String = "",
    val createdAt: Long = 0L,
    val by: String = "",
    val readBy: List<String> = emptyList()
)

data class FeeHead(
    val name: String = "",
    val amount: Double = 0.0
)

data class FeeStructure(
    val id: String = "",
    val className: String = "",
    val heads: List<FeeHead> = emptyList()
)

data class Payment(
    val date: String = "",
    val amount: Double = 0.0,
    val by: String = "",
    val receiptNo: String = ""
)

data class Voucher(
    val id: String = "",
    val month: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val fatherName: String = "",
    val className: String = "",
    val base: Double = 0.0,
    val discount: Double = 0.0,
    val arrears: Double = 0.0,
    val total: Double = 0.0,
    val paid: Double = 0.0,
    val status: String = "unpaid",            // unpaid | partial | paid
    val payments: List<Payment> = emptyList(),
    val createdAt: Long = 0L
)

data class License(
    val key: String = "",
    val schoolName: String = "",
    val schoolId: String = "",
    val status: String = "active",           // active | blocked | inactive
    val type: String = "timed",              // timed | permanent
    val expiresAt: java.util.Date? = null,
    val deviceId: String = "",
    val activatedAt: Long = 0L,
    val maxTeacherDevices: Int = 5,
    val offlineGraceDays: Int = 7,
    val note: String = ""
)

data class TeacherDoc(
    val id: String = "",
    val name: String = "",
    val salt: String = "",
    val hash: String = "",
    val phone: String = "",
    val classes: List<String> = emptyList(),
    val active: Boolean = true,
    val createdAt: Long = 0L
)

data class DeviceDoc(
    val role: String = "",                   // admin | teacher
    val deviceId: String = "",
    val licenseKey: String = "",
    val schoolCode: String = "",
    val createdAt: Long = 0L
)

data class AuditEntry(
    val id: String = "",
    val action: String = "",
    val detail: String = "",
    val by: String = "",
    val at: Long = 0L
)

// ---------------- helpers ----------------

/** ID نمبر سے محفوظ دستاویز آئی ڈی (طالبعلم کی شناخت) */
fun idKey(s: String): String = s.trim().replace(Regex("[^\\p{L}\\p{N}_-]"), "_")

/** استاد کے نام سے دستاویز آئی ڈی */
fun nameKey(s: String): String = idKey(s.trim().lowercase().replace(Regex("\\s+"), " "))

private val US = Locale.US

fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", US).format(Date())
fun dateKeyOf(ms: Long): String = SimpleDateFormat("yyyy-MM-dd", US).format(Date(ms))
fun nowHm(): String = SimpleDateFormat("HH:mm", US).format(Date())
fun hmOf(ms: Long): String = SimpleDateFormat("HH:mm", US).format(Date(ms))
fun monthKeyOf(ms: Long = System.currentTimeMillis()): String = SimpleDateFormat("yyyy-MM", US).format(Date(ms))

fun lastMonths(n: Int): List<String> {
    val cal = Calendar.getInstance()
    val f = SimpleDateFormat("yyyy-MM", US)
    return (0 until n).map {
        val s = f.format(cal.time)
        cal.add(Calendar.MONTH, -1)
        s
    }
}

fun prevMonth(month: String): String {
    val cal = Calendar.getInstance()
    cal.clear()
    cal.set(month.substring(0, 4).toInt(), month.substring(5, 7).toInt() - 1, 1)
    cal.add(Calendar.MONTH, -1)
    return SimpleDateFormat("yyyy-MM", US).format(cal.time)
}

fun fmtNum(d: Double): String =
    if (d % 1.0 == 0.0) d.toLong().toString() else String.format(US, "%.1f", d)

fun parseNum(s: String): Double = s.trim().replace(',', '.').toDoubleOrNull() ?: 0.0

fun isHoliday(date: String, holidays: List<Holiday>): Holiday? =
    holidays.firstOrNull { it.kind == "holiday" && date >= it.startDate && date <= it.endDate }

fun isWeeklyOff(date: String, school: School): Boolean {
    val cal = Calendar.getInstance()
    return try {
        cal.time = SimpleDateFormat("yyyy-MM-dd", US).parse(date) ?: Date()
        cal.get(Calendar.DAY_OF_WEEK) in school.weeklyOff
    } catch (e: Exception) {
        false
    }
}

/** مہینے کے کام کے دن (آج تک): ہفتہ وار چھٹی اور سرکاری چھٹیاں نکال کر */
fun workingDays(month: String, school: School, holidays: List<Holiday>): List<String> {
    val cal = Calendar.getInstance()
    cal.clear()
    cal.set(month.substring(0, 4).toInt(), month.substring(5, 7).toInt() - 1, 1)
    val max = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val today = todayKey()
    val f = SimpleDateFormat("yyyy-MM-dd", US)
    val out = mutableListOf<String>()
    for (d in 1..max) {
        cal.set(Calendar.DAY_OF_MONTH, d)
        val key = f.format(cal.time)
        if (key > today) break
        if (cal.get(Calendar.DAY_OF_WEEK) in school.weeklyOff) continue
        if (isHoliday(key, holidays) != null) continue
        out.add(key)
    }
    return out
}
