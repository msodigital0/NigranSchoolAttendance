package com.nigran.attendance.ui

import com.nigran.attendance.data.StudentEntity

/** کلاس چننے کے لیے فوری بٹن (کوئی اور کلاس ہاتھ سے لکھی جا سکتی ہے) */
val CLASS_PRESETS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "10")

private val EARLY_CLASSES = listOf(
    "پلے گروپ", "play group", "playgroup",
    "نرسری", "nursery",
    "پریپ", "prep",
    "کے جی", "kg"
)

data class ClassGroup(
    val key: String,
    val displayName: String,
    val students: List<StudentEntity>
)

/** اردو/عربی ہندسوں کو انگریزی ہندسوں میں بدلتا ہے (۷ -> 7) */
fun normalizeDigits(text: String): String {
    val sb = StringBuilder()
    for (ch in text) {
        when (ch) {
            in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
            in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
            else -> sb.append(ch)
        }
    }
    return sb.toString()
}

fun classKey(className: String): String =
    normalizeDigits(className.trim()).lowercase()

private data class ClassRank(val group: Int, val number: Int, val text: String)

private fun rankOf(raw: String): ClassRank {
    val key = classKey(raw)
    val early = EARLY_CLASSES.indexOf(key)
    if (early >= 0) return ClassRank(0, early, key)
    val number = Regex("\\d+").find(key)?.value?.toIntOrNull()
    if (number != null) return ClassRank(1, number, key)
    return ClassRank(2, 0, key)
}

fun compareClassNames(a: String, b: String): Int {
    val ra = rankOf(a)
    val rb = rankOf(b)
    if (ra.group != rb.group) return ra.group.compareTo(rb.group)
    if (ra.number != rb.number) return ra.number.compareTo(rb.number)
    return ra.text.compareTo(rb.text)
}

/** طلبہ کو کلاس کے حساب سے گروپ کرتا ہے: 2 پھر 10، اور ہر کلاس میں نام کی ترتیب */
fun groupStudentsByClass(students: List<StudentEntity>): List<ClassGroup> {
    return students
        .groupBy { classKey(it.className) }
        .map { (key, list) ->
            ClassGroup(
                key = key,
                displayName = list.first().className.trim(),
                students = list.sortedBy { it.name.lowercase() }
            )
        }
        .sortedWith(Comparator { a, b -> compareClassNames(a.displayName, b.displayName) })
}

/** صرف عدد ہو تو "کلاس 7"، ورنہ جو لکھا گیا وہی */
fun displayClassName(className: String, classWord: String): String {
    val normalized = normalizeDigits(className.trim())
    return if (normalized.isNotEmpty() && normalized.all { it.isDigit() }) {
        "$classWord ${className.trim()}"
    } else {
        className.trim()
    }
}
