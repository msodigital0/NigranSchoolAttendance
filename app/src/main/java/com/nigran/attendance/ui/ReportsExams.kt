package com.nigran.attendance.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nigran.attendance.data.Exam
import com.nigran.attendance.data.Paper
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.Student
import com.nigran.attendance.data.fmtNum
import com.nigran.attendance.data.monthKeyOf
import com.nigran.attendance.data.lastMonths
import com.nigran.attendance.data.parseNum
import com.nigran.attendance.data.todayKey
import com.nigran.attendance.data.workingDays
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun dayNameOf(date: String, lang: AppLanguage): String {
    val cal = Calendar.getInstance()
    try {
        cal.time = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(date) ?: Date()
    } catch (e: Exception) {
    }
    val ur = listOf("", "اتوار", "پیر", "منگل", "بدھ", "جمعرات", "جمعہ", "ہفتہ")
    val en = listOf("", "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
    val i = cal.get(Calendar.DAY_OF_WEEK)
    return if (lang == AppLanguage.URDU) ur[i] else en[i]
}

private data class ReportRow(val s: Student, val p: Int, val l: Int, val a: Int, val v: Int, val pct: Double)

// ======================= ماہانہ رپورٹس =======================

@Composable
fun ReportsScreen() {
    val me = LocalMe.current
    val school = LocalSchool.current
    val lang = LocalAppLanguage.current
    val ctx = LocalContext.current
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val holidays by remember { Repo.holidays() }.collectAsState(initial = emptyList())
    var cls by remember { mutableStateOf("") }
    var month by remember { mutableStateOf(monthKeyOf()) }
    val records by remember(month) { Repo.attendanceBetween("$month-01", "$month-31") }.collectAsState(initial = emptyList())
    var detail by remember { mutableStateOf<ReportRow?>(null) }

    val visible = students.filter { it.status == "active" }.visibleTo(me)
    val classes = distinctClasses(visible)
    val shown = visible
        .filter { cls.isBlank() || classKey(it.className) == classKey(cls) }
        .sortedWith(Comparator { a, b ->
            val c = compareClassNames(a.className, b.className)
            if (c != 0) c else a.name.compareTo(b.name, true)
        })
    val days = workingDays(month, school, holidays)
    val rows = shown.map { s ->
        val r = records.filter { it.studentId == s.id }
        val p = r.count { it.status == "P" }
        val l = r.count { it.status == "L" }
        val a = r.count { it.status == "A" }
        val v = r.count { it.status == "V" }
        val pct = if (days.isEmpty()) 0.0 else (p + l) * 100.0 / days.size
        ReportRow(s, p, l, a, v, pct)
    }
    val low = rows.count { it.pct < 75.0 && days.isNotEmpty() }

    Screen(tr("ماہانہ حاضری رپورٹ", "Monthly attendance report")) {
        Dd(tr("کلاس", "Class"), listOf("") + classes, cls, { cls = it }, { if (it.isBlank()) tr("تمام", "All") else it })
        Dd(tr("مہینہ", "Month"), lastMonths(12), month, { month = it })
        Text(
            "${tr("کام کے دن", "Working days")}: ${days.size}  •  ${tr("کم حاضری (75% سے کم)", "Low attendance (<75%)")}: $low",
            style = MaterialTheme.typography.bodyMedium
        )
        PdfActions {
            val headers = listOf("#", trL(lang, "نام", "Name"), trL(lang, "ولدیت", "Father"), trL(lang, "حاضر", "P"),
                trL(lang, "لیٹ", "L"), trL(lang, "غیر حاضر", "A"), trL(lang, "رخصت", "V"), "%")
            val body = rows.mapIndexed { i, r ->
                listOf("${i + 1}", r.s.name, r.s.fatherName, "${r.p}", "${r.l}", "${r.a}", "${r.v}", fmtNum(Math.round(r.pct).toDouble()))
            }
            PdfKit.table(
                ctx, lang, school.name,
                trL(lang, "ماہانہ حاضری رپورٹ", "Monthly attendance report") + " — " + month,
                (if (cls.isBlank()) trL(lang, "تمام کلاسیں", "All classes") else classLabelPlain(cls, lang)) +
                    "  |  " + trL(lang, "کام کے دن", "Working days") + ": ${days.size}",
                headers, listOf(0.5f, 2.3f, 2.0f, 0.9f, 0.9f, 1.1f, 0.9f, 1.0f), body,
                listOf(trL(lang, "کم حاضری والے طلبہ", "Students below 75%") + ": $low"),
                "attendance_${cls.ifBlank { "all" }}_$month.pdf"
            )
        }
        if (rows.isEmpty()) Empty(tr("کوئی طالبعلم نہیں", "No students"))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(rows, key = { it.s.id }) { r ->
                Card(modifier = Modifier.fillMaxWidth().clickable { detail = r }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.s.name, fontWeight = FontWeight.Bold)
                            Text(
                                "${classLabel(r.s.className)} • ${tr("حاضر", "P")} ${r.p} • ${tr("لیٹ", "L")} ${r.l} • ${tr("غیر حاضر", "A")} ${r.a} • ${tr("رخصت", "V")} ${r.v}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Pill("${Math.round(r.pct)}%", if (r.pct < 75.0 && days.isNotEmpty()) ColRed else ColGreen)
                    }
                }
            }
        }
    }

    val d = detail
    if (d != null) {
        val recs = records.filter { it.studentId == d.s.id }.associateBy { it.date }
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(d.s.name) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${classLabel(d.s.className)} • $month")
                    Text("${tr("کام کے دن", "Working days")}: ${days.size}  •  ${Math.round(d.pct)}%", fontWeight = FontWeight.Bold)
                    days.forEach { day ->
                        val st = recs[day]?.status ?: ""
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("$day ${dayNameOf(day, lang)}", style = MaterialTheme.typography.bodySmall)
                            if (st.isNotEmpty()) Text(attLabel(st), color = attColor(st), style = MaterialTheme.typography.bodySmall)
                            else Text("—", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    PdfActions {
                        val lines = mutableListOf(
                            "${trL(lang, "نام", "Name")}: ${d.s.name}",
                            "${trL(lang, "ولدیت", "Father")}: ${d.s.fatherName}",
                            "${trL(lang, "کلاس", "Class")}: ${classLabelPlain(d.s.className, lang)}",
                            "${trL(lang, "مہینہ", "Month")}: $month",
                            "${trL(lang, "کام کے دن", "Working days")}: ${days.size}",
                            "${trL(lang, "حاضر", "Present")}: ${d.p}   ${trL(lang, "لیٹ", "Late")}: ${d.l}   ${trL(lang, "غیر حاضر", "Absent")}: ${d.a}   ${trL(lang, "رخصت", "Leave")}: ${d.v}",
                            "${trL(lang, "حاضری فیصد", "Attendance %")}: ${Math.round(d.pct)}%",
                            "—"
                        )
                        days.forEach { day ->
                            val st = recs[day]?.status ?: ""
                            val lbl = when (st) { "P" -> trL(lang, "حاضر", "Present"); "L" -> trL(lang, "لیٹ", "Late"); "A" -> trL(lang, "غیر حاضر", "Absent"); "V" -> trL(lang, "رخصت", "Leave"); else -> "—" }
                            lines.add("$day ${dayNameOf(day, lang)}: $lbl")
                        }
                        PdfKit.lines(ctx, lang, school.name, trL(lang, "انفرادی حاضری رپورٹ", "Individual attendance report"), lines, "student_${d.s.id}_$month.pdf")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { detail = null }) { Text(tr("بند", "Close")) } }
        )
    }
}

// ======================= امتحانات =======================

@Composable
fun examTypeLabel(t: String): String = when (t) {
    "monthly" -> tr("ماہانہ ٹیسٹ", "Monthly test")
    "midterm" -> tr("وسط مدتی", "Mid-term")
    "final" -> tr("سالانہ", "Final")
    else -> tr("دیگر", "Other")
}

@Composable
fun ExamsScreen(forResults: Boolean) {
    val nav = LocalNav.current
    val me = LocalMe.current
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val exams by remember { Repo.exams() }.collectAsState(initial = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    val allowed = me.allowedClassKeys()
    val shown = exams.filter { allowed == null || classKey(it.className) in allowed }.sortedByDescending { it.startDate }
    val admin = me.role == "admin"

    Screen(
        title = if (forResults) tr("نتائج — امتحان منتخب کریں", "Results — choose exam") else tr("امتحانات", "Exams"),
        actions = {
            if (admin && !forResults) {
                IconButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, contentDescription = null) }
            }
        }
    ) {
        if (shown.isEmpty()) Empty(tr("کوئی امتحان نہیں", "No exams"))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { e ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        nav.push(if (forResults) Route.Results(e.id) else Route.ExamDetail(e.id))
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(e.title, fontWeight = FontWeight.Bold)
                            Text("${examTypeLabel(e.type)} • ${classLabel(e.className)} • ${e.startDate}", style = MaterialTheme.typography.bodySmall)
                            Text("${tr("پرچے", "Papers")}: ${e.papers.size}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (e.published) Pill(tr("نتیجہ جاری", "Published"), ColGreen)
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("monthly") }
        var cls by remember { mutableStateOf("") }
        var start by remember { mutableStateOf(todayKey()) }
        val classes = distinctClasses(students)
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("نیا امتحان", "New exam")) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(title, { title = it }, tr("امتحان کا نام", "Exam title"))
                    Dd(tr("قسم", "Type"), listOf("monthly", "midterm", "final", "other"), type, { type = it }, { examTypeLabel(it) })
                    Dd(tr("کلاس", "Class"), classes, cls, { cls = it })
                    DateField(tr("شروع کی تاریخ", "Start date"), start) { start = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank() && cls.isNotBlank()) {
                        val id = Repo.newId("exams")
                        Repo.put("exams", id, Exam(id, title.trim(), type, cls, start, false, emptyList(), System.currentTimeMillis()))
                        Repo.audit("exam_add", "${title.trim()} ($cls)")
                        showAdd = false
                        nav.push(Route.ExamDetail(id))
                    }
                }) { Text(tr("بنائیں", "Create")) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("منسوخ", "Cancel")) } }
        )
    }
}

@Composable
fun ExamDetailScreen(id: String) {
    val nav = LocalNav.current
    val me = LocalMe.current
    val school = LocalSchool.current
    val lang = LocalAppLanguage.current
    val ctx = LocalContext.current
    val exams by remember { Repo.exams() }.collectAsState(initial = emptyList())
    val exam = exams.firstOrNull { it.id == id }
    var edit by remember { mutableStateOf<Int?>(null) }       // -1 = نیا پرچہ
    var confirmDelete by remember { mutableStateOf(false) }
    val admin = me.role == "admin"

    Screen(exam?.title ?: tr("امتحان", "Exam"), scroll = true) {
        if (exam == null) {
            Empty(tr("امتحان نہیں ملا", "Exam not found"))
            return@Screen
        }
        SectionCard {
            Text("${examTypeLabel(exam.type)} • ${classLabel(exam.className)}", fontWeight = FontWeight.Bold)
            Text("${tr("شروع", "Start")}: ${exam.startDate}")
            if (exam.published) Pill(tr("نتیجہ جاری", "Result published"), ColGreen)
        }

        SectionCard(tr("پرچے / ڈیٹ شیٹ", "Papers / date sheet")) {
            val papers = exam.papers.withIndex().sortedWith(compareBy<IndexedValue<Paper>>({ it.value.date }, { it.value.time }))
            if (papers.isEmpty()) Text(tr("ابھی کوئی پرچہ نہیں", "No papers yet"))
            papers.forEach { (idx, p) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.subject, fontWeight = FontWeight.Bold)
                        Text(
                            "${p.date} ${dayNameOf(p.date, lang)} ${p.time} • ${tr("کمرہ", "Room")}: ${p.room}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            "${tr("کل نمبر", "Total")}: ${fmtNum(p.totalMarks)} • ${tr("پاس", "Pass")}: ${fmtNum(p.passMarks)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (admin) {
                        IconButton(onClick = { edit = idx }) { Icon(Icons.Default.Edit, contentDescription = null) }
                        IconButton(onClick = {
                            Repo.put("exams", exam.id, exam.copy(papers = exam.papers.filterIndexed { i, _ -> i != idx }))
                        }) { Icon(Icons.Default.Delete, contentDescription = null, tint = ColRed) }
                    }
                }
            }
            if (admin) {
                OutlinedButton(onClick = { edit = -1 }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    SpaceW(6)
                    Text(tr("پرچہ شامل کریں", "Add paper"))
                }
            }
            if (exam.papers.isNotEmpty()) {
                PdfActions {
                    val sorted = exam.papers.sortedWith(compareBy<Paper>({ it.date }, { it.time }))
                    val headers = listOf("#", trL(lang, "مضمون", "Subject"), trL(lang, "تاریخ", "Date"), trL(lang, "دن", "Day"),
                        trL(lang, "وقت", "Time"), trL(lang, "کمرہ", "Room"), trL(lang, "کل نمبر", "Total"))
                    val rows = sorted.mapIndexed { i, p ->
                        listOf("${i + 1}", p.subject, p.date, dayNameOf(p.date, lang), p.time, p.room, fmtNum(p.totalMarks))
                    }
                    PdfKit.table(
                        ctx, lang, school.name, trL(lang, "ڈیٹ شیٹ", "Date sheet") + " — " + exam.title,
                        classLabelPlain(exam.className, lang), headers,
                        listOf(0.5f, 2.2f, 1.6f, 1.2f, 1.2f, 1.2f, 1.1f), rows, emptyList(), "datesheet_${exam.id}.pdf"
                    )
                }
            }
        }

        Button(onClick = { nav.push(Route.Marks(exam.id)) }, modifier = Modifier.fillMaxWidth()) {
            Text(tr("نمبر درج کریں", "Enter marks"))
        }
        OutlinedButton(onClick = { nav.push(Route.Results(exam.id)) }, modifier = Modifier.fillMaxWidth()) {
            Text(tr("نتیجہ دیکھیں", "View results"))
        }
        if (admin) {
            OutlinedButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ColRed)
            ) { Text(tr("امتحان حذف کریں", "Delete exam")) }
        }
    }

    val ei = edit
    if (ei != null && exam != null) {
        val cur = if (ei >= 0) exam.papers.getOrNull(ei) ?: Paper() else Paper(date = exam.startDate, time = "09:00")
        var subject by remember(ei) { mutableStateOf(cur.subject) }
        var date by remember(ei) { mutableStateOf(cur.date) }
        var time by remember(ei) { mutableStateOf(cur.time) }
        var room by remember(ei) { mutableStateOf(cur.room) }
        var total by remember(ei) { mutableStateOf(fmtNum(cur.totalMarks)) }
        var pass by remember(ei) { mutableStateOf(fmtNum(cur.passMarks)) }
        AlertDialog(
            onDismissRequest = { edit = null },
            title = { Text(tr("پرچہ", "Paper")) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(subject, { subject = it }, tr("مضمون", "Subject"))
                    DateField(tr("تاریخ", "Date"), date) { date = it }
                    TimeField(tr("وقت", "Time"), time) { time = it }
                    Field(room, { room = it }, tr("کمرہ", "Room"))
                    Field(total, { total = it }, tr("کل نمبر", "Total marks"), keyboard = KeyboardType.Number)
                    Field(pass, { pass = it }, tr("پاس نمبر", "Pass marks"), keyboard = KeyboardType.Number)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (subject.isNotBlank()) {
                        val p = Paper(subject.trim(), date, time, room.trim(), parseNum(total), parseNum(pass))
                        val list = if (ei >= 0) exam.papers.mapIndexed { i, x -> if (i == ei) p else x } else exam.papers + p
                        Repo.put("exams", exam.id, exam.copy(papers = list))
                        if (ei < 0) {
                            Repo.notify(
                                title = "ڈیٹ شیٹ / Date sheet", body = "${exam.title}: ${p.subject} (${p.date})",
                                audience = listOf("all"), route = "exam:${exam.id}"
                            )
                        }
                        edit = null
                    }
                }) { Text(tr("محفوظ کریں", "Save")) }
            },
            dismissButton = { TextButton(onClick = { edit = null }) { Text(tr("منسوخ", "Cancel")) } }
        )
    }

    if (confirmDelete && exam != null) {
        ConfirmDialog(
            title = tr("امتحان حذف کریں؟", "Delete exam?"), text = exam.title,
            onYes = {
                Repo.remove("exams", exam.id)
                Repo.audit("exam_delete", exam.title)
                confirmDelete = false
                nav.pop()
            },
            onNo = { confirmDelete = false }
        )
    }
}

// ======================= نمبروں کا اندراج =======================

@Composable
fun MarksScreen(examId: String) {
    val me = LocalMe.current
    val exams by remember { Repo.exams() }.collectAsState(initial = emptyList())
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val marks by remember(examId) { Repo.marksOf(examId) }.collectAsState(initial = emptyList())
    val exam = exams.firstOrNull { it.id == examId }
    var subject by remember { mutableStateOf("") }
    val edited = remember(subject) { mutableStateMapOf<String, String>() }
    val absentEdited = remember(subject) { mutableStateMapOf<String, Boolean>() }
    var msg by remember { mutableStateOf<String?>(null) }
    val sExceed = tr("⚠ کچھ نمبر کل نمبروں سے زیادہ ہیں", "⚠ Some marks exceed the total")
    val sSaved = tr("✓ محفوظ ہو گیا", "✓ Saved")

    Screen(tr("نمبر درج کریں", "Enter marks")) {
        if (exam == null) {
            Empty(tr("امتحان نہیں ملا", "Exam not found"))
            return@Screen
        }
        val locked = exam.published && me.role != "admin"
        val list = students
            .filter { it.status == "active" && classKey(it.className) == classKey(exam.className) }
            .visibleTo(me).sortedBy { it.name.lowercase() }
        val byStu = marks.associateBy { it.studentId }
        val paper = exam.papers.firstOrNull { it.subject == subject }

        Text("${exam.title} • ${classLabel(exam.className)}", fontWeight = FontWeight.Bold)
        if (exam.papers.isEmpty()) {
            Empty(tr("پہلے امتحان میں پرچے شامل کریں", "Add papers to the exam first"))
            return@Screen
        }
        Dd(tr("مضمون", "Subject"), exam.papers.map { it.subject }, subject, { subject = it; msg = null })
        if (locked) Text(tr("نتیجہ جاری ہو چکا، ترمیم ممکن نہیں", "Result is published; editing is locked"), color = ColRed)

        if (paper != null) {
            Text("${tr("کل نمبر", "Total")}: ${fmtNum(paper.totalMarks)} • ${tr("پاس", "Pass")}: ${fmtNum(paper.passMarks)}")
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(list, key = { it.id }) { s ->
                    val ex = byStu[s.id]
                    val text = edited[s.id] ?: ex?.marks?.get(subject)?.let { fmtNum(it) } ?: ""
                    val absent = absentEdited[s.id] ?: (ex?.absentSubjects?.contains(subject) == true)
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(s.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Field(
                                text, { edited[s.id] = it; msg = null }, tr("نمبر", "Marks"),
                                keyboard = KeyboardType.Number, enabled = !locked && !absent,
                                modifier = Modifier.weight(0.8f)
                            )
                            Checkbox(checked = absent, onCheckedChange = { absentEdited[s.id] = it; msg = null }, enabled = !locked)
                            Text(tr("غائب", "Abs"), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
            if (msg != null) Text(msg ?: "", color = MaterialTheme.colorScheme.primary)
            Button(
                enabled = !locked,
                onClick = {
                    var bad = false
                    list.forEach { s ->
                        val t = edited[s.id]
                        val a = absentEdited[s.id]
                        if (t != null || a != null) {
                            val ex = byStu[s.id]
                            val isAbs = a ?: (ex?.absentSubjects?.contains(subject) == true)
                            val v = if (t != null) (if (t.isBlank()) null else parseNum(t)) else ex?.marks?.get(subject)
                            if (!isAbs && v != null && v > paper.totalMarks) bad = true
                        }
                    }
                    if (bad) {
                        msg = sExceed
                    } else {
                        list.forEach { s ->
                            val t = edited[s.id]
                            val a = absentEdited[s.id]
                            if (t != null || a != null) {
                                val ex = byStu[s.id]
                                val isAbs = a ?: (ex?.absentSubjects?.contains(subject) == true)
                                val v = if (t != null) (if (t.isBlank()) null else parseNum(t)) else ex?.marks?.get(subject)
                                Repo.saveMark(examId, s, subject, v, isAbs)
                            }
                        }
                        edited.clear()
                        absentEdited.clear()
                        Repo.audit("marks_save", "${exam.title}: $subject")
                        msg = sSaved
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("نمبر محفوظ کریں", "Save marks")) }
        }
    }
}
