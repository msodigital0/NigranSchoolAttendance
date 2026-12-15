package com.nigran.attendance.ui

import androidx.compose.runtime.Composable
import com.nigran.attendance.data.Student
import com.nigran.attendance.data.UserProfile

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
    val students: List<Student>
)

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

fun classKey(className: String): String = normalizeDigits(className.trim()).lowercase()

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

fun groupStudentsByClass(students: List<Student>): List<ClassGroup> =
    students
        .groupBy { classKey(it.className) }
        .map { (key, list) ->
            ClassGroup(key, list.first().className.trim(), list.sortedBy { it.name.lowercase() })
        }
        .sortedWith(Comparator { a, b -> compareClassNames(a.displayName, b.displayName) })

/** کلاس کے نام ترتیب سے (بغیر تکرار) */
fun distinctClasses(students: List<Student>): List<String> =
    groupStudentsByClass(students).map { it.displayName }

fun UserProfile.allowedClassKeys(): Set<String>? =
    if (role == "teacher" && classes.isNotEmpty()) classes.map { classKey(it) }.toSet() else null

fun List<Student>.visibleTo(me: UserProfile): List<Student> {
    val keys = me.allowedClassKeys() ?: return this
    return filter { classKey(it.className) in keys }
}

@Composable
fun classLabel(cls: String): String {
    val n = normalizeDigits(cls.trim())
    return if (n.isNotEmpty() && n.all { it.isDigit() }) tr("کلاس ${cls.trim()}", "Class ${cls.trim()}") else cls.trim()
}
