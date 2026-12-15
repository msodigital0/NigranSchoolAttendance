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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.nigran.attendance.data.FeeHead
import com.nigran.attendance.data.FeeStructure
import com.nigran.attendance.data.Mark
import com.nigran.attendance.data.Payment
import com.nigran.attendance.data.Prefs
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.Student
import com.nigran.attendance.data.Voucher
import com.nigran.attendance.data.fmtNum
import com.nigran.attendance.data.lastMonths
import com.nigran.attendance.data.monthKeyOf
import com.nigran.attendance.data.parseNum
import com.nigran.attendance.data.todayKey

// ======================= نتائج =======================

private data class SubjRes(val subject: String, val text: String, val total: Double, val ok: Boolean)
private data class ResRow(
    val s: Student, val obtained: Double, val max: Double, val pct: Double,
    val grade: String, val pass: Boolean, val pos: Int, val subs: List<SubjRes>
)

private fun gradeOf(p: Double): String = when {
    p >= 90 -> "A+"
    p >= 80 -> "A"
    p >= 70 -> "B"
    p >= 60 -> "C"
    p >= 50 -> "D"
    p >= 40 -> "E"
    else -> "F"
}

private fun computeRows(exam: Exam, students: List<Student>, marks: List<Mark>, lang: AppLanguage): List<ResRow> {
    val byStu = marks.associateBy { it.studentId }
    val raw = students.map { s ->
        val m = byStu[s.id]
        var ob = 0.0
        var mx = 0.0
        var pass = true
        val subs = exam.papers.map { p ->
            mx += p.totalMarks
            val absent = m?.absentSubjects?.contains(p.subject) == true
            val v = m?.marks?.get(p.subject)
            when {
                absent -> { pass = false; SubjRes(p.subject, trL(lang, "غائب", "Absent"), p.totalMarks, false) }
                v == null -> { pass = false; SubjRes(p.subject, "—", p.totalMarks, false) }
                else -> {
                    ob += v
                    val ok = v >= p.passMarks
                    if (!ok) pass = false
                    SubjRes(p.subject, fmtNum(v), p.totalMarks, ok)
                }
            }
        }
        val pct = if (mx > 0) ob * 100.0 / mx else 0.0
        ResRow(s, ob, mx, pct, if (pass || exam.papers.isEmpty()) gradeOf(pct) else if (gradeOf(pct) == "F") "F" else gradeOf(pct), pass, 0, subs)
    }
    val sorted = raw.sortedByDescending { it.obtained }
    var pos = 0
    var prev = -1.0
    return sorted.mapIndexed { i, r ->
        if (r.obtained != prev) { pos = i + 1; prev = r.obtained }
        r.copy(pos = pos)
    }
}

@Composable
fun ResultsScreen(examId: String) {
    val me = LocalMe.current
    val school = LocalSchool.current
    val lang = LocalAppLanguage.current
    val ctx = LocalContext.current
    val exams by remember { Repo.exams() }.collectAsState(initial = emptyList())
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val marks by remember(examId) { Repo.marksOf(examId) }.collectAsState(initial = emptyList())
    val exam = exams.firstOrNull { it.id == examId }
    var detail by remember { mutableStateOf<ResRow?>(null) }
    var confirmPublish by remember { mutableStateOf(false) }
    var queue by remember { mutableStateOf<List<AlertItem>?>(null) }

    Screen(exam?.title ?: tr("نتیجہ", "Result")) {
        if (exam == null) {
            Empty(tr("امتحان نہیں ملا", "Exam not found"))
            return@Screen
        }
        val list = students
            .filter { it.status == "active" && classKey(it.className) == classKey(exam.className) }
            .visibleTo(me)
        val rows = computeRows(exam, list, marks, lang)
        val passed = rows.count { it.pass }

        fun message(r: ResRow): String =
            trL(lang, "نتیجہ — ${exam.title}\n${r.s.name} (${classLabelPlain(r.s.className, lang)})\nکل نمبر: ${fmtNum(r.obtained)}/${fmtNum(r.max)} (${Math.round(r.pct)}%)\nگریڈ: ${r.grade} — ${if (r.pass) "کامیاب" else "ناکام"}\n${school.name}",
                "Result — ${exam.title}\n${r.s.name} (${classLabelPlain(r.s.className, lang)})\nMarks: ${fmtNum(r.obtained)}/${fmtNum(r.max)} (${Math.round(r.pct)}%)\nGrade: ${r.grade} — ${if (r.pass) "Pass" else "Fail"}\n${school.name}")

        Text("${classLabel(exam.className)} • ${examTypeLabel(exam.type)}", fontWeight = FontWeight.Bold)
        Text(
            "${tr("کامیاب", "Pass")}: $passed  •  ${tr("ناکام", "Fail")}: ${rows.size - passed}  •  ${tr("کل", "Total")}: ${rows.size}",
            style = MaterialTheme.typography.bodyMedium
        )
        if (exam.published) Pill(tr("نتیجہ جاری", "Published"), ColGreen) else Pill(tr("ابھی جاری نہیں ہوا", "Not published"), ColOrange)

        if (me.role == "admin") {
            Button(onClick = { confirmPublish = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (exam.published) tr("نتیجہ روک دیں", "Unpublish result") else tr("نتیجہ جاری کریں", "Publish result"))
            }
        }
        if (exam.published && rows.isNotEmpty()) {
            OutlinedButton(
                onClick = {
                    queue = rows.filter { it.s.parentPhone.isNotBlank() }
                        .map { AlertItem(it.s.name, it.s.parentPhone, message(it)) }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("والدین کو نتائج واٹس ایپ پر بھیجیں", "Send results to parents (WhatsApp)")) }
        }
        PdfActions {
            val subjects = exam.papers.map { it.subject }
            val headers = listOf(trL(lang, "پوزیشن", "Pos"), trL(lang, "نام", "Name")) + subjects +
                listOf(trL(lang, "کل", "Total"), "%", trL(lang, "گریڈ", "Grade"), trL(lang, "نتیجہ", "Result"))
            val weights = listOf(0.8f, 2.3f) + subjects.map { 1.0f } + listOf(1.2f, 0.9f, 0.9f, 1.1f)
            val body = rows.map { r ->
                listOf("${r.pos}", r.s.name) + r.subs.map { it.text } +
                    listOf("${fmtNum(r.obtained)}/${fmtNum(r.max)}", "${Math.round(r.pct)}", r.grade,
                        if (r.pass) trL(lang, "کامیاب", "Pass") else trL(lang, "ناکام", "Fail"))
            }
            PdfKit.table(
                ctx, lang, school.name, trL(lang, "نتیجہ شیٹ", "Result sheet") + " — " + exam.title,
                classLabelPlain(exam.className, lang), headers, weights, body,
                listOf("${trL(lang, "کامیاب", "Pass")}: $passed / ${rows.size}"), "result_${exam.id}.pdf"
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
                            Text("${r.pos}. ${r.s.name}", fontWeight = FontWeight.Bold)
                            Text(
                                "${fmtNum(r.obtained)}/${fmtNum(r.max)} • ${Math.round(r.pct)}% • ${r.grade}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Pill(if (r.pass) tr("کامیاب", "Pass") else tr("ناکام", "Fail"), if (r.pass) ColGreen else ColRed)
                    }
                }
            }
        }

        val d = detail
        if (d != null) {
            AlertDialog(
                onDismissRequest = { detail = null },
                title = { Text(d.s.name) },
                text = {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        d.subs.forEach { sr ->
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(sr.subject)
                                Text("${sr.text} / ${fmtNum(sr.total)}", color = if (sr.ok) ColGreen else ColRed)
                            }
                        }
                        Text(
                            "${tr("کل", "Total")}: ${fmtNum(d.obtained)}/${fmtNum(d.max)} • ${Math.round(d.pct)}% • ${d.grade}",
                            fontWeight = FontWeight.Bold
                        )
                        Text("${tr("پوزیشن", "Position")}: ${d.pos}")
                        PdfActions {
                            val lines = mutableListOf(
                                "${trL(lang, "نام", "Name")}: ${d.s.name}",
                                "${trL(lang, "ولدیت", "Father")}: ${d.s.fatherName}",
                                "${trL(lang, "کلاس", "Class")}: ${classLabelPlain(d.s.className, lang)}",
                                "${trL(lang, "امتحان", "Exam")}: ${exam.title}",
                                "—"
                            )
                            d.subs.forEach { sr -> lines.add("${sr.subject}: ${sr.text} / ${fmtNum(sr.total)}") }
                            lines.add("—")
                            lines.add("${trL(lang, "کل نمبر", "Total")}: ${fmtNum(d.obtained)} / ${fmtNum(d.max)}")
                            lines.add("${trL(lang, "فیصد", "Percentage")}: ${Math.round(d.pct)}%   ${trL(lang, "گریڈ", "Grade")}: ${d.grade}")
                            lines.add("${trL(lang, "پوزیشن", "Position")}: ${d.pos}")
                            lines.add("${trL(lang, "نتیجہ", "Result")}: ${if (d.pass) trL(lang, "کامیاب", "Pass") else trL(lang, "ناکام", "Fail")}")
                            PdfKit.lines(ctx, lang, school.name, trL(lang, "رزلٹ کارڈ", "Result card"), lines, "resultcard_${d.s.id}_${exam.id}.pdf")
                        }
                        if (exam.published && d.s.parentPhone.isNotBlank()) {
                            OutlinedButton(
                                onClick = { queue = listOf(AlertItem(d.s.name, d.s.parentPhone, message(d))); detail = null },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(tr("والدین کو واٹس ایپ", "WhatsApp to parent")) }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { detail = null }) { Text(tr("بند", "Close")) } }
            )
        }

        if (confirmPublish) {
            ConfirmDialog(
                title = if (exam.published) tr("نتیجہ روکیں؟", "Unpublish?") else tr("نتیجہ جاری کریں؟", "Publish result?"),
                text = exam.title,
                onYes = {
                    Repo.put("exams", exam.id, exam.copy(published = !exam.published))
                    if (!exam.published) {
                        Repo.notify(
                            title = "نتیجہ جاری / Result published", body = "${exam.title} (${exam.className})",
                            audience = listOf("all"), route = "results:${exam.id}"
                        )
                    }
                    Repo.audit(if (exam.published) "result_unpublish" else "result_publish", exam.title)
                    confirmPublish = false
                },
                onNo = { confirmPublish = false }
            )
        }
        val q = queue
        if (q != null) AlertQueueDialog(items = q, onDismiss = { queue = null })
    }
}

// ======================= فیس ماڈیول (ایڈمن) =======================

private fun balanceOf(v: Voucher): Double = maxOf(0.0, v.total - v.paid)

@Composable
fun FeesScreen() {
    val me = LocalMe.current
    val school = LocalSchool.current
    val lang = LocalAppLanguage.current
    val ctx = LocalContext.current
    if (me.role != "admin") {
        Screen(tr("فیس", "Fees")) { Empty(tr("یہ صفحہ صرف ایڈمن کے لیے ہے", "Admin only")) }
        return
    }
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val structures by remember { Repo.feeStructures() }.collectAsState(initial = emptyList())
    val vouchers by remember { Repo.vouchers() }.collectAsState(initial = emptyList())
    var tab by remember { mutableIntStateOf(0) }
    var month by remember { mutableStateOf(monthKeyOf()) }
    var cls by remember { mutableStateOf("") }
    var sel by remember { mutableStateOf<Voucher?>(null) }
    var queue by remember { mutableStateOf<List<AlertItem>?>(null) }
    val active = students.filter { it.status == "active" }
    val classes = distinctClasses(active)
    val stuMap = students.associateBy { it.id }

    Screen(tr("فیس", "Fees"), scroll = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text(tr("فیس کی ساخت", "Structure")) })
            FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text(tr("چالان", "Vouchers")) })
            FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text(tr("بقایا جات", "Defaulters")) })
        }

        if (tab == 0) {
            var scls by remember { mutableStateOf("") }
            val st = structures.firstOrNull { classKey(it.className) == classKey(scls) }
            val defName = tr("ماہانہ فیس", "Monthly fee")
            var names by remember(scls, st?.id) { mutableStateOf(st?.heads?.map { it.name } ?: listOf(defName)) }
            var amounts by remember(scls, st?.id) { mutableStateOf(st?.heads?.map { fmtNum(it.amount) } ?: listOf("")) }
            SectionCard(tr("کلاس کی فیس", "Class fee structure")) {
                Dd(tr("کلاس", "Class"), classes, scls, { scls = it })
                if (scls.isNotBlank()) {
                    names.indices.forEach { i ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Field(names[i], { v -> names = names.toMutableList().also { it[i] = v } }, tr("مد", "Head"), modifier = Modifier.weight(1f))
                            Field(amounts[i], { v -> amounts = amounts.toMutableList().also { it[i] = v } }, tr("رقم", "Amount"),
                                keyboard = KeyboardType.Number, modifier = Modifier.weight(0.8f))
                            IconButton(onClick = {
                                names = names.filterIndexed { j, _ -> j != i }
                                amounts = amounts.filterIndexed { j, _ -> j != i }
                            }) { Icon(Icons.Default.Delete, contentDescription = null, tint = ColRed) }
                        }
                    }
                    OutlinedButton(onClick = { names = names + ""; amounts = amounts + "" }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        SpaceW(6)
                        Text(tr("مد شامل کریں", "Add head"))
                    }
                    Text("${tr("کل ماہانہ", "Monthly total")}: ${fmtNum(amounts.sumOf { parseNum(it) })}", fontWeight = FontWeight.Bold)
                    Button(onClick = {
                        val heads = names.zip(amounts).filter { it.first.isNotBlank() }.map { FeeHead(it.first.trim(), parseNum(it.second)) }
                        val id = classKey(scls)
                        Repo.put("feeStructures", id, FeeStructure(id, scls, heads))
                        Repo.audit("fee_structure", scls)
                    }, modifier = Modifier.fillMaxWidth()) { Text(tr("محفوظ کریں", "Save")) }
                }
            }
        }

        if (tab == 1 || tab == 2) {
            Dd(tr("مہینہ", "Month"), lastMonths(12), month, { month = it })
        }

        if (tab == 1) {
            Dd(tr("کلاس", "Class"), listOf("") + classes, cls, { cls = it }, { if (it.isBlank()) tr("تمام", "All") else it })
            Button(onClick = {
                var created = 0
                var noStruct = 0
                active.filter { cls.isBlank() || classKey(it.className) == classKey(cls) }.forEach { s ->
                    val id = "${month}_${s.id}"
                    if (vouchers.any { it.id == id }) return@forEach
                    val struct = structures.firstOrNull { classKey(it.className) == classKey(s.className) }
                    if (struct == null) { noStruct++; return@forEach }
                    val base = struct.heads.sumOf { it.amount }
                    val prev = vouchers.filter { it.studentId == s.id && it.month < month }.maxByOrNull { it.month }
                    val arrears = if (prev != null) balanceOf(prev) else 0.0
                    val total = maxOf(0.0, base - s.feeDiscount) + arrears
                    Repo.put(
                        "vouchers", id,
                        Voucher(id, month, s.id, s.name, s.fatherName, s.className, base, s.feeDiscount, arrears, total, 0.0,
                            if (total <= 0.0) "paid" else "unpaid", emptyList(), System.currentTimeMillis())
                    )
                    created++
                }
                Repo.audit("vouchers_generate", "$month ($created)")
                toast(ctx, trL(Prefs.lang(ctx), "نئے چالان: $created • بغیر فیس ساخت کے کلاس کے طلبہ: $noStruct", "New vouchers: $created • skipped (no fee structure): $noStruct"))
            }, modifier = Modifier.fillMaxWidth()) { Text(tr("اس مہینے کے چالان بنائیں", "Generate vouchers for this month")) }

            val list = vouchers.filter { it.month == month && (cls.isBlank() || classKey(it.className) == classKey(cls)) }
                .sortedWith(Comparator { a, b ->
                    val c = compareClassNames(a.className, b.className)
                    if (c != 0) c else a.studentName.compareTo(b.studentName, true)
                })
            val expected = list.sumOf { it.total }
            val collected = list.sumOf { it.paid }
            SectionCard(tr("خلاصہ", "Summary")) {
                Text("${tr("کل واجب", "Expected")}: ${fmtNum(expected)}")
                Text("${tr("وصول", "Collected")}: ${fmtNum(collected)}", color = ColGreen)
                Text("${tr("باقی", "Pending")}: ${fmtNum(expected - collected)}", color = ColRed)
            }
            if (list.isNotEmpty()) {
                PdfActions {
                    val headers = listOf("#", trL(lang, "نام", "Name"), trL(lang, "کلاس", "Class"), trL(lang, "واجب", "Due"),
                        trL(lang, "وصول", "Paid"), trL(lang, "باقی", "Balance"))
                    val body = list.mapIndexed { i, v ->
                        listOf("${i + 1}", v.studentName, classLabelPlain(v.className, lang), fmtNum(v.total), fmtNum(v.paid), fmtNum(balanceOf(v)))
                    }
                    PdfKit.table(
                        ctx, lang, school.name, trL(lang, "ماہانہ فیس رپورٹ", "Monthly fee report") + " — " + month,
                        if (cls.isBlank()) trL(lang, "تمام کلاسیں", "All classes") else classLabelPlain(cls, lang),
                        headers, listOf(0.5f, 2.4f, 1.4f, 1.2f, 1.2f, 1.2f), body,
                        listOf("${trL(lang, "کل واجب", "Expected")}: ${fmtNum(expected)}   ${trL(lang, "وصول", "Collected")}: ${fmtNum(collected)}   ${trL(lang, "باقی", "Pending")}: ${fmtNum(expected - collected)}"),
                        "fees_${cls.ifBlank { "all" }}_$month.pdf"
                    )
                }
            }
            list.forEach { v ->
                Card(modifier = Modifier.fillMaxWidth().clickable { sel = v }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(v.studentName, fontWeight = FontWeight.Bold)
                            Text(
                                "${classLabel(v.className)} • ${fmtNum(v.paid)} / ${fmtNum(v.total)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Pill(
                            when (v.status) { "paid" -> tr("ادا", "Paid"); "partial" -> tr("جزوی", "Partial"); else -> tr("باقی", "Unpaid") },
                            when (v.status) { "paid" -> ColGreen; "partial" -> ColOrange; else -> ColRed }
                        )
                    }
                }
            }
        }

        if (tab == 2) {
            val latest = vouchers.filter { it.month <= month }.groupBy { it.studentId }
                .mapNotNull { (_, l) -> l.maxByOrNull { it.month } }
                .filter { balanceOf(it) > 0.0 }
                .sortedWith(Comparator { a, b ->
                    val c = compareClassNames(a.className, b.className)
                    if (c != 0) c else a.studentName.compareTo(b.studentName, true)
                })
            Text("${tr("بقایا والے طلبہ", "Students with dues")}: ${latest.size}  •  ${tr("کل بقایا", "Total due")}: ${fmtNum(latest.sumOf { balanceOf(it) })}", fontWeight = FontWeight.Bold)
            if (latest.isNotEmpty()) {
                OutlinedButton(onClick = {
                    queue = latest.mapNotNull { v ->
                        val phone = stuMap[v.studentId]?.parentPhone ?: ""
                        if (phone.isBlank()) null
                        else AlertItem(
                            v.studentName, phone,
                            trL(lang, "السلام علیکم! ${school.name}: آپ کے بچے ${v.studentName} (${classLabelPlain(v.className, lang)}) کے ذمے ${fmtNum(balanceOf(v))} روپے فیس باقی ہے (${v.month})۔ برائے مہربانی ادا کر دیں۔",
                                "Assalam o Alaikum! ${school.name}: fee of Rs. ${fmtNum(balanceOf(v))} is pending for ${v.studentName} (${classLabelPlain(v.className, lang)}) — ${v.month}. Please pay at your earliest.")
                        )
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text(tr("والدین کو یاد دہانی بھیجیں", "Send reminders to parents")) }
            }
            latest.forEach { v ->
                Card(modifier = Modifier.fillMaxWidth().clickable { sel = v }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(v.studentName, fontWeight = FontWeight.Bold)
                            Text("${classLabel(v.className)} • ${v.month}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(fmtNum(balanceOf(v)), color = ColRed, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    val s0 = sel
    if (s0 != null) {
        val v = vouchers.firstOrNull { it.id == s0.id } ?: s0
        var amount by remember(v.id, v.paid) { mutableStateOf(fmtNum(balanceOf(v))) }
        AlertDialog(
            onDismissRequest = { sel = null },
            title = { Text(v.studentName) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${classLabel(v.className)} • ${v.month}")
                    Text("${tr("بنیادی فیس", "Base fee")}: ${fmtNum(v.base)}")
                    if (v.discount > 0) Text("${tr("رعایت", "Discount")}: -${fmtNum(v.discount)}")
                    if (v.arrears > 0) Text("${tr("پچھلا بقایا", "Arrears")}: +${fmtNum(v.arrears)}")
                    Text("${tr("کل واجب", "Total due")}: ${fmtNum(v.total)}", fontWeight = FontWeight.Bold)
                    Text("${tr("ادا شدہ", "Paid")}: ${fmtNum(v.paid)}  •  ${tr("باقی", "Balance")}: ${fmtNum(balanceOf(v))}")
                    v.payments.forEach { p ->
                        Text("• ${p.date}: ${fmtNum(p.amount)} (${p.receiptNo})", style = MaterialTheme.typography.bodySmall)
                    }
                    if (balanceOf(v) > 0.0) {
                        Field(amount, { amount = it }, tr("وصول شدہ رقم", "Amount received"), keyboard = KeyboardType.Number)
                        Button(onClick = {
                            val amt = parseNum(amount)
                            if (amt > 0.0) {
                                val pay = Payment(todayKey(), amt, me.name, "R" + (System.currentTimeMillis() / 1000 % 1000000))
                                val paid = v.paid + amt
                                val status = if (paid >= v.total) "paid" else "partial"
                                Repo.patch("vouchers", v.id, mapOf("paid" to paid, "status" to status, "payments" to (v.payments + pay)))
                                Repo.audit("fee_payment", "${v.studentName} ${fmtNum(amt)}")
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(tr("رقم وصول کریں", "Receive payment")) }
                    }
                    if (v.payments.isNotEmpty()) {
                        PdfActions {
                            val p = v.payments.last()
                            val lines = listOf(
                                "${trL(lang, "رسید نمبر", "Receipt no.")}: ${p.receiptNo}",
                                "${trL(lang, "تاریخ", "Date")}: ${p.date}",
                                "${trL(lang, "نام", "Name")}: ${v.studentName}",
                                "${trL(lang, "ولدیت", "Father")}: ${v.fatherName}",
                                "${trL(lang, "کلاس", "Class")}: ${classLabelPlain(v.className, lang)}",
                                "${trL(lang, "مہینہ", "Month")}: ${v.month}",
                                "—",
                                "${trL(lang, "وصول شدہ رقم", "Amount received")}: ${fmtNum(p.amount)}",
                                "${trL(lang, "کل واجب", "Total due")}: ${fmtNum(v.total)}",
                                "${trL(lang, "کل ادا شدہ", "Total paid")}: ${fmtNum(v.paid)}",
                                "${trL(lang, "باقی", "Balance")}: ${fmtNum(balanceOf(v))}",
                                "${trL(lang, "وصول کنندہ", "Received by")}: ${p.by}"
                            )
                            PdfKit.lines(ctx, lang, school.name, trL(lang, "فیس کی رسید", "Fee receipt"), lines, "receipt_${p.receiptNo}.pdf")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { sel = null }) { Text(tr("بند", "Close")) } }
        )
    }

    val q = queue
    if (q != null) AlertQueueDialog(items = q, onDismiss = { queue = null })
}
