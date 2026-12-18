package com.nigran.attendance.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage
import com.nigran.attendance.camera.FrontCameraQrScanner
import com.nigran.attendance.data.IdPhotos
import com.nigran.attendance.data.idKey
import com.nigran.attendance.data.TeacherDoc
import com.nigran.attendance.sms.SmsQueue
import com.nigran.attendance.sms.SmsSender
import com.nigran.attendance.data.Attendance
import com.nigran.attendance.data.Closure
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.StaffAtt
import com.nigran.attendance.data.Student
import com.nigran.attendance.data.hmOf
import com.nigran.attendance.data.isHoliday
import com.nigran.attendance.data.isWeeklyOff
import com.nigran.attendance.data.monthKeyOf
import com.nigran.attendance.data.nowHm
import com.nigran.attendance.data.todayKey
import kotlinx.coroutines.delay

@Composable
fun AttClassesScreen() {
    val nav = LocalNav.current
    val me = LocalMe.current
    val school = LocalSchool.current
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val today by remember { Repo.attendanceOn(todayKey()) }.collectAsState(initial = emptyList())
    val closures by remember { Repo.closuresOn(todayKey()) }.collectAsState(initial = emptyList())
    val holidays by remember { Repo.holidays() }.collectAsState(initial = emptyList())
    val groups = groupStudentsByClass(students.filter { it.status == "active" }.visibleTo(me))
    val hol = isHoliday(todayKey(), holidays)

    Screen(tr("حاضری — کلاس منتخب کریں", "Attendance — choose class")) {
        if (hol != null || isWeeklyOff(todayKey(), school)) {
            Pill(
                if (hol != null) tr("آج چھٹی: ", "Holiday today: ") + hol.title else tr("آج ہفتہ وار چھٹی ہے", "Weekly off today"),
                ColOrange
            )
        }
        if (groups.isEmpty()) {
            Empty(tr("ابھی کوئی طالبعلم رجسٹر نہیں ہے", "No students registered yet"))
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(groups, key = { it.key }) { g ->
                    val ids = g.students.map { it.id }.toSet()
                    val present = today.count { it.studentId in ids && (it.status == "P" || it.status == "L") }
                    val closed = closures.any { classKey(it.className) == g.key }
                    Button(
                        onClick = { nav.push(Route.AttClass(g.displayName)) },
                        modifier = Modifier.fillMaxWidth().height(58.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(classLabel(g.displayName), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(
                                (if (closed) "✓ " else "") + "$present / ${g.students.size}",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AttClassScreen(className: String) {
    val me = LocalMe.current
    val school = LocalSchool.current
    val cam = LocalCamera.current
    val voice = LocalVoice.current
    val lang = LocalAppLanguage.current
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val today by remember { Repo.attendanceOn(todayKey()) }.collectAsState(initial = emptyList())
    val closures by remember { Repo.closuresOn(todayKey()) }.collectAsState(initial = emptyList())

    val key = classKey(className)
    val list = students.filter { it.status == "active" && classKey(it.className) == key }.sortedBy { it.name.lowercase() }
    val ids = list.map { it.id }.toSet()
    val byStu = today.filter { it.studentId in ids }.associateBy { it.studentId }
    val closed = closures.any { classKey(it.className) == key }

    var flashed by remember { mutableStateOf<Student?>(null) }
    var banner by remember { mutableStateOf<String?>(null) }
    var showManual by remember { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }
    var pick by remember { mutableStateOf<Student?>(null) }
    val ctx = LocalContext.current
    val msgL = Templates.msgLang(school)
    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LaunchedEffect(school.smsAuto) {
        if (school.smsAuto && !SmsSender.granted(ctx)) smsLauncher.launch(Manifest.permission.SEND_SMS)
    }

    LaunchedEffect(flashed) {
        if (flashed != null) {
            delay(2000L)
            flashed = null
        }
    }

    fun smsAllowed(status: String): Boolean =
        school.smsAuto && SmsSender.granted(ctx) && when (status) {
            "P" -> school.smsPresent
            "L" -> school.smsLate
            "A" -> school.smsAbsent
            else -> school.smsLeave
        }

    fun sendSms(s: Student, status: String, timeMs: Long) {
        val kind = when (status) { "A" -> "absent"; "L" -> "late"; "V" -> "leave"; else -> "present" }
        val msg = Templates.render(school, kind, msgL, s.name, classLabelPlain(s.className, msgL), todayKey(), hmOf(timeMs))
        SmsQueue.enqueue(ctx, s.name, s.parentPhone, msg)
    }

    fun mark(s: Student, status: String, manual: Boolean) {
        val date = todayKey()
        val ex = byStu[s.id]
        val now = System.currentTimeMillis()
        val already = ex != null && ex.status == status && ex.notified
        val will = !already && s.parentPhone.isNotBlank() && smsAllowed(status)
        val rec = Attendance(
            id = "${date}_${s.id}", date = date, studentId = s.id, studentName = s.name,
            className = s.className, status = status, time = now,
            markedBy = me.uid, manual = manual, notified = already || will
        )
        Repo.put("attendance", rec.id, rec)
        if (will) sendSms(s, status, now)
        if (manual) Repo.audit("attendance_manual", "${s.name}: $status")
    }

    /** جن کو SMS نہیں گیا (مثلاً اجازت یا خودکار آپشن بند تھا) انہیں اب بھیجتا ہے */
    fun resendPending() {
        var n = 0
        if (!SmsSender.granted(ctx)) {
            smsLauncher.launch(Manifest.permission.SEND_SMS)
            return
        }
        list.forEach { s ->
            val ex = byStu[s.id]
            if (ex != null && !ex.notified && s.parentPhone.isNotBlank() && (ex.status != "P" || school.smsPresent)) {
                sendSms(s, ex.status, ex.time)
                Repo.patch("attendance", ex.id, mapOf("notified" to true))
                n++
            }
        }
        banner = trL(msgL, "SMS قطار میں شامل: $n", "SMS queued: $n")
    }

    val presentCount = list.count { byStu[it.id]?.status == "P" }
    val lateCount = list.count { byStu[it.id]?.status == "L" }
    val absentCount = list.count { byStu[it.id]?.status == "A" }
    val leaveCount = list.count { byStu[it.id]?.status == "V" }

    Screen(classLabel(className)) {
        Text(
            "${tr("شروع", "Start")}: ${school.startTime}  •  ${tr("لیٹ کے بعد", "Late after")}: ${school.lateAfter}",
            style = MaterialTheme.typography.bodySmall
        )

        Card(
            modifier = Modifier.fillMaxWidth().height(230.dp),
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (cam.granted && !closed) {
                    FrontCameraQrScanner(
                        isScanningEnabled = flashed == null,
                        onQrDetected = { code ->
                            val s = list.firstOrNull { it.id == idKey(code) }
                            if (s != null) {
                                val ex = byStu[s.id]
                                val already = ex != null && (ex.status == "P" || ex.status == "L")
                                if (!already) {
                                    mark(s, if (nowHm() > school.lateAfter) "L" else "P", false)
                                    voice?.announceAttendance(lang, trL(lang, "حاضر", "Present"))
                                }
                                flashed = s
                                banner = "${s.name} • ${trL(lang, "حاضر", "Present")}"
                            } else {
                                banner = "${trL(lang, "یہ QR اس کلاس میں رجسٹر نہیں", "This QR is not in this class")}: $code"
                            }
                        }
                    )
                } else if (!cam.granted) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(tr("QR اسکین کے لیے کیمرے کی اجازت ضروری ہے", "Camera permission is needed"))
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(onClick = cam.request) { Text(tr("اجازت دیں", "Allow camera")) }
                    }
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(tr("آج کی حاضری مکمل ہو چکی", "Today's attendance is closed"), fontWeight = FontWeight.Bold)
                    }
                }
                val fl = flashed
                if (fl != null) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.85f)).padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val ph = IdPhotos.file(ctx, fl.id)
                            if (ph.exists()) {
                                AsyncImage(model = ph, contentDescription = null, modifier = Modifier.fillMaxWidth().height(140.dp), contentScale = ContentScale.Fit)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50))
                                Text(
                                    "${fl.name} — ${tr("حاضر", "Present")}",
                                    color = Color.White, fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        if (banner != null) {
            Text(banner ?: "", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { showManual = true },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Icon(Icons.Default.HowToReg, contentDescription = null)
                Text(tr("مینول", "Manual"), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { resendPending() },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                Text("SMS", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!closed) {
                Button(
                    onClick = { showEnd = true },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ColRed)
                ) { Text(tr("حاضری ختم", "End"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            } else if (me.role == "admin") {
                Button(
                    onClick = { Repo.remove("closures", "${todayKey()}_$key") },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) { Text(tr("دوبارہ کھولیں", "Reopen"), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }

        Text(
            "${tr("حاضر", "P")}: $presentCount | ${tr("لیٹ", "L")}: $lateCount | ${tr("غیر حاضر", "A")}: $absentCount | ${tr("رخصت", "V")}: $leaveCount | ${tr("کل", "Total")}: ${list.size}",
            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold
        )

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(list, key = { it.id }) { s ->
                val st = byStu[s.id]?.status ?: ""
                Card(modifier = Modifier.fillMaxWidth().clickable { pick = s }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.name, fontWeight = FontWeight.Bold)
                            Text(s.fatherName, style = MaterialTheme.typography.bodySmall)
                        }
                        if (st.isNotEmpty()) Pill(attLabel(st), attColor(st))
                    }
                }
            }
        }
    }

    if (showManual) {
        AlertDialog(
            onDismissRequest = { showManual = false },
            title = { Text(tr("مینول حاضری", "Manual attendance")) },
            text = {
                LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(list, key = { it.id }) { s ->
                        OutlinedButton(
                            onClick = { pick = s; showManual = false },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(s.name) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showManual = false }) { Text(tr("بند", "Close")) } }
        )
    }

    val p = pick
    if (p != null) {
        AlertDialog(
            onDismissRequest = { pick = null },
            title = { Text(p.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("P", "L", "A", "V").forEach { st ->
                        OutlinedButton(
                            onClick = {
                                mark(p, st, true)
                                if (st == "P" || st == "L") flashed = p
                                pick = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(attLabel(st)) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pick = null }) { Text(tr("بند", "Close")) } }
        )
    }

    if (showEnd) {
        val missing = list.filter { byStu[it.id] == null }
        ConfirmDialog(
            title = tr("حاضری ختم کریں؟", "End attendance?"),
            text = tr("اس کلاس کے بقیہ ${missing.size} طلبہ غیر حاضر شمار ہوں گے۔", "${missing.size} remaining students will be marked absent."),
            onYes = {
                showEnd = false
                missing.forEach { mark(it, "A", false) }
                val d = todayKey()
                Repo.put("closures", "${d}_$key", Closure("${d}_$key", d, className, me.uid))
                Repo.audit("attendance_end", className)
            },
            onNo = { showEnd = false }
        )
    }

}

/** کمپوزیبل کے باہر کلاس کا نام */
fun classLabelPlain(cls: String, lang: AppLanguage): String {
    val n = normalizeDigits(cls.trim())
    return if (n.isNotEmpty() && n.all { it.isDigit() }) trL(lang, "کلاس ${cls.trim()}", "Class ${cls.trim()}") else cls.trim()
}

@Composable
fun StaffAttScreen() {
    val me = LocalMe.current
    val school = LocalSchool.current
    val admin = me.role == "admin"
    var date by remember { mutableStateOf(todayKey()) }
    val recs by remember(date) { Repo.staffAttOn(date) }.collectAsState(initial = emptyList())
    val month = monthKeyOf()
    val monthRecs by remember { Repo.staffAttBetween("$month-01", "$month-31") }.collectAsState(initial = emptyList())
    val staff by remember { if (admin) Repo.teachers() else kotlinx.coroutines.flow.flowOf(emptyList<TeacherDoc>()) }
        .collectAsState(initial = emptyList<TeacherDoc>())
    var pick by remember { mutableStateOf<TeacherDoc?>(null) }

    fun setStatus(uid: String, name: String, st: String) {
        val rec = StaffAtt("${date}_$uid", date, uid, name, st, System.currentTimeMillis())
        Repo.put("staffAttendance", rec.id, rec)
        if (uid != me.uid) Repo.audit("staff_attendance", "$name: $st")
    }

    Screen(tr("عملے کی حاضری", "Staff attendance")) {
        if (admin) {
            DateField(tr("تاریخ", "Date"), date) { date = it }
        } else {
            val mine = recs.firstOrNull { it.uid == me.uid }
            SectionCard(tr("میری حاضری — ", "My attendance — ") + date) {
                if (mine != null) {
                    Pill(attLabel(mine.status), attColor(mine.status))
                    Text("${tr("وقت", "Time")}: ${hmOf(mine.time)}")
                } else if (date == todayKey()) {
                    Button(
                        onClick = { setStatus(me.uid, me.name, if (nowHm() > school.lateAfter) "L" else "P") },
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) { Text(tr("حاضری لگائیں", "Mark my attendance")) }
                }
                val mm = monthRecs.filter { it.uid == me.uid }
                Text(
                    "${tr("اس مہینے", "This month")}: ${tr("حاضر", "P")} ${mm.count { it.status == "P" }} • ${tr("لیٹ", "L")} ${mm.count { it.status == "L" }} • ${tr("غیر حاضر", "A")} ${mm.count { it.status == "A" }}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (admin) {
            if (staff.isEmpty()) Empty(tr("کوئی عملہ نہیں", "No staff"))
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(staff, key = { it.id }) { u ->
                    val r = recs.firstOrNull { it.uid == u.id }
                    Card(modifier = Modifier.fillMaxWidth().clickable { pick = u }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.name, fontWeight = FontWeight.Bold)
                                Text(u.phone, style = MaterialTheme.typography.bodySmall)
                            }
                            if (r != null) Pill(attLabel(r.status), attColor(r.status))
                        }
                    }
                }
            }
        }
    }

    val u = pick
    if (u != null) {
        AlertDialog(
            onDismissRequest = { pick = null },
            title = { Text(u.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("P", "L", "A", "V").forEach { st ->
                        OutlinedButton(
                            onClick = { setStatus(u.id, u.name, st); pick = null },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(attLabel(st)) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pick = null }) { Text(tr("بند", "Close")) } }
        )
    }
}
