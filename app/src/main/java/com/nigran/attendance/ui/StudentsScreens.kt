package com.nigran.attendance.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nigran.attendance.camera.FrontCameraQrScanner
import com.nigran.attendance.camera.IdCardCamera
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.Student
import com.nigran.attendance.data.fmtNum
import com.nigran.attendance.data.parseNum
import kotlinx.coroutines.launch

@Composable
fun statusLabel(s: String): String = when (s) {
    "active" -> tr("فعال", "Active")
    "left" -> tr("چھوڑ گیا", "Left")
    "passed" -> tr("پاس آؤٹ", "Passed out")
    else -> s
}

@Composable
fun StudentsScreen() {
    val nav = LocalNav.current
    val me = LocalMe.current
    val ctx = LocalContext.current
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    var q by remember { mutableStateOf("") }
    var cls by remember { mutableStateOf("") }
    val mine = students.visibleTo(me)
    val classes = distinctClasses(mine)
    val filtered = mine
        .filter { cls.isBlank() || classKey(it.className) == classKey(cls) }
        .filter {
            q.isBlank() || it.name.contains(q, true) || it.fatherName.contains(q, true) ||
                it.idNumber.contains(q, true) || it.qrCode.contains(q, true) || it.admissionNo.contains(q, true)
        }
        .sortedWith(Comparator { a, b ->
            val c = compareClassNames(a.className, b.className)
            if (c != 0) c else a.name.compareTo(b.name, true)
        })

    Screen(
        title = tr("طلبہ", "Students"),
        actions = {
            if (me.role == "admin") {
                IconButton(onClick = {
                    fun esc(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
                    val head = "Name,Father,Class,Section,Gender,DOB,Admission,ID,Phone,Address,Status,QR"
                    val body = filtered.joinToString("\n") { s ->
                        listOf(s.name, s.fatherName, s.className, s.section, s.gender, s.dob, s.admissionNo,
                            s.idNumber, s.parentPhone, s.address, s.status, s.qrCode).joinToString(",") { esc(it) }
                    }
                    try {
                        PdfKit.share(ctx, PdfKit.csv(ctx, "students.csv", head + "\n" + body), "text/csv")
                    } catch (e: Exception) {
                        toast(ctx, e.localizedMessage ?: "Error")
                    }
                }) { Icon(Icons.Default.Download, contentDescription = null) }
            }
            IconButton(onClick = { nav.push(Route.StudentForm(null)) }) {
                Icon(Icons.Default.Add, contentDescription = null)
            }
        }
    ) {
        SearchBar(q) { q = it }
        Dd(
            label = tr("کلاس", "Class"),
            options = listOf("") + classes,
            selected = cls,
            onSelect = { cls = it },
            display = { if (it.isBlank()) tr("تمام", "All") else it }
        )
        Text("${tr("کل", "Total")}: ${filtered.size}", style = MaterialTheme.typography.labelLarge)
        if (filtered.isEmpty()) {
            Empty(tr("کوئی طالبعلم نہیں ملا", "No students found"))
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(filtered, key = { it.id }) { s ->
                    Card(modifier = Modifier.fillMaxWidth().clickable { nav.push(Route.StudentForm(s.id)) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(s.name, fontWeight = FontWeight.Bold)
                                Text(
                                    "${tr("ولد", "S/O")}: ${s.fatherName} • ${classLabel(s.className)} ${s.section}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(s.parentPhone, style = MaterialTheme.typography.bodySmall)
                            }
                            if (s.status != "active") Pill(statusLabel(s.status), ColGray)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentFormScreen(id: String?) {
    val nav = LocalNav.current
    val me = LocalMe.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val cam = LocalCamera.current
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val newId = remember { Repo.newId("students") }
    val existing = students.firstOrNull { it.id == id }
    var f by remember(existing?.id) { mutableStateOf(existing ?: Student(id = id ?: newId)) }
    var discText by remember(existing?.id) { mutableStateOf(if (existing != null && existing.feeDiscount > 0) fmtNum(existing.feeDiscount) else "") }
    var active by remember { mutableIntStateOf(0) }       // 0 کوئی نہیں، 1 QR، 2 ID کارڈ
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val b = uriToBase64(ctx, uri)
                if (b.isNotBlank()) f = f.copy(idCardBase64 = b)
            }
        }
    }

    fun toggleCam(target: Int) {
        if (!cam.granted) cam.request() else active = if (active == target) 0 else target
    }

    val classChips = (CLASS_PRESETS + distinctClasses(students)).distinctBy { classKey(it) }

    Screen(
        title = if (existing == null) tr("طالبعلم کا اندراج کریں", "Add student") else tr("طالبعلم کی ترمیم", "Edit student"),
        scroll = true
    ) {
        // ---------- 1. QR ----------
        SectionCard(tr("1. QR کوڈ", "1. QR code")) {
            if (f.qrCode.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ColGreen)
                    SpaceW(8)
                    Text(f.qrCode, fontWeight = FontWeight.SemiBold)
                }
            }
            Field(f.qrCode, { f = f.copy(qrCode = it); error = null }, tr("QR کوڈ", "QR code"))
            OutlinedButton(onClick = { toggleCam(1) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                SpaceW(8)
                Text(if (active == 1) tr("کیمرہ بند کریں", "Close camera") else tr("QR کوڈ اسکین کریں", "Scan QR code"))
            }
            if (active == 1 && cam.granted) {
                Card(
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    FrontCameraQrScanner(onQrDetected = { code ->
                        f = f.copy(qrCode = code)
                        active = 0
                        error = null
                    })
                }
            }
        }

        // ---------- 2. ID کارڈ ----------
        SectionCard(tr("2. ID کارڈ", "2. ID card")) {
            if (active == 2 && cam.granted) {
                IdCardCamera(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    captureLabel = tr("تصویر لیں", "Take photo"),
                    onCaptured = { uri ->
                        scope.launch {
                            val b = uriToBase64(ctx, uri)
                            if (b.isNotBlank()) f = f.copy(idCardBase64 = b)
                            active = 0
                            error = null
                        }
                    }
                )
                OutlinedButton(onClick = { active = 0 }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("کیمرہ بند کریں", "Close camera"))
                }
            } else {
                if (f.idCardBase64.isNotBlank()) {
                    Base64Image(f.idCardBase64, Modifier.fillMaxWidth().height(190.dp), ContentScale.Fit)
                }
                OutlinedButton(onClick = { toggleCam(2) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Badge, contentDescription = null)
                    SpaceW(8)
                    Text(if (f.idCardBase64.isNotBlank()) tr("دوبارہ لیں", "Retake") else tr("ID کارڈ اسکین کریں", "Scan ID card"))
                }
                OutlinedButton(onClick = { galleryLauncher.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    SpaceW(8)
                    Text(tr("گیلری سے چنیں", "Pick from gallery"))
                }
            }
        }

        // ---------- 3. تفصیل ----------
        SectionCard(tr("3. طالبعلم کی تفصیل", "3. Student details")) {
            Field(f.name, { f = f.copy(name = it); error = null }, tr("نام طالبعلم", "Student name"))
            Field(f.fatherName, { f = f.copy(fatherName = it); error = null }, tr("ولدیت", "Father's name"))
            Field(f.className, { f = f.copy(className = it); error = null }, tr("کلاس", "Class"))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(classChips) { c ->
                    FilterChip(
                        selected = classKey(f.className) == classKey(c),
                        onClick = { f = f.copy(className = c); error = null },
                        label = { Text(c) }
                    )
                }
            }
            Field(f.section, { f = f.copy(section = it) }, tr("سیکشن (اختیاری)", "Section (optional)"))
            Dd(
                label = tr("جنس", "Gender"),
                options = listOf("", "male", "female"),
                selected = f.gender,
                onSelect = { f = f.copy(gender = it) },
                display = {
                    when (it) {
                        "male" -> tr("طالبعلم (لڑکا)", "Male")
                        "female" -> tr("طالبہ (لڑکی)", "Female")
                        else -> "—"
                    }
                }
            )
            DateField(tr("تاریخ پیدائش", "Date of birth"), f.dob) { f = f.copy(dob = it) }
            Field(f.admissionNo, { f = f.copy(admissionNo = it) }, tr("داخلہ نمبر", "Admission no."))
            Field(f.idNumber, { f = f.copy(idNumber = it); error = null }, tr("ID نمبر", "ID number"))
            Field(
                f.parentPhone, { f = f.copy(parentPhone = it); error = null },
                tr("سرپرست کا واٹس ایپ نمبر", "Guardian WhatsApp number"), keyboard = KeyboardType.Phone
            )
            Field(f.address, { f = f.copy(address = it) }, tr("پتا", "Address"), singleLine = false)
            Dd(
                label = tr("حالت", "Status"),
                options = listOf("active", "left", "passed"),
                selected = f.status,
                onSelect = { f = f.copy(status = it) },
                display = { statusLabel(it) }
            )
            if (me.role == "admin") {
                Field(discText, { discText = it }, tr("ماہانہ فیس میں رعایت (روپے)", "Monthly fee discount"), keyboard = KeyboardType.Number)
            }
        }

        if (error != null) Text(error ?: "", color = MaterialTheme.colorScheme.error)

        Button(
            onClick = {
                val isNew = existing == null
                val qr = f.qrCode.trim()
                val idn = f.idNumber.trim()
                val allowed = me.allowedClassKeys()
                error = when {
                    isNew && qr.isEmpty() -> trL(LocalLangOf(ctx), "پہلے QR کوڈ اسکین کریں", "Scan the QR code first")
                    qr.isNotEmpty() && students.any { it.id != f.id && it.qrCode.equals(qr, true) } ->
                        trL(LocalLangOf(ctx), "یہ QR کوڈ پہلے سے رجسٹر ہے", "This QR code is already registered")
                    isNew && f.idCardBase64.isBlank() -> trL(LocalLangOf(ctx), "پہلے ID کارڈ کی تصویر لیں", "Take the ID card photo first")
                    f.name.isBlank() -> trL(LocalLangOf(ctx), "طالبعلم کا نام درج کریں", "Enter the student's name")
                    f.fatherName.isBlank() -> trL(LocalLangOf(ctx), "ولدیت درج کریں", "Enter the father's name")
                    f.className.isBlank() -> trL(LocalLangOf(ctx), "کلاس درج کریں یا منتخب کریں", "Enter or choose a class")
                    allowed != null && classKey(f.className) !in allowed ->
                        trL(LocalLangOf(ctx), "آپ کو یہ کلاس تفویض نہیں", "This class is not assigned to you")
                    idn.isEmpty() -> trL(LocalLangOf(ctx), "ID نمبر درج کریں", "Enter the ID number")
                    students.any { it.id != f.id && it.idNumber.equals(idn, true) } ->
                        trL(LocalLangOf(ctx), "یہ ID نمبر پہلے سے رجسٹر ہے", "This ID number is already registered")
                    f.parentPhone.filter { c -> c.isDigit() }.length < 10 ->
                        trL(LocalLangOf(ctx), "درست واٹس ایپ نمبر درج کریں (مثال: 03001234567)", "Enter a valid WhatsApp number")
                    else -> null
                }
                if (error == null) {
                    val saved = f.copy(
                        qrCode = qr, idNumber = idn, name = f.name.trim(), fatherName = f.fatherName.trim(),
                        className = f.className.trim(), parentPhone = f.parentPhone.trim(),
                        feeDiscount = if (me.role == "admin") parseNum(discText) else f.feeDiscount,
                        createdAt = if (f.createdAt == 0L) System.currentTimeMillis() else f.createdAt
                    )
                    Repo.put("students", saved.id, saved)
                    Repo.audit(if (isNew) "student_add" else "student_edit", "${saved.name} (${saved.className})")
                    nav.pop()
                }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null)
            SpaceW(8)
            Text(tr("محفوظ کریں", "Save"), fontWeight = FontWeight.Bold)
        }

        if (existing != null && me.role == "admin") {
            OutlinedButton(
                onClick = { confirmDelete = true },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = ColRed)
            ) { Text(tr("طالبعلم حذف کریں", "Delete student")) }
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = tr("حذف کریں؟", "Delete?"),
            text = tr("یہ ریکارڈ ہمیشہ کے لیے مٹ جائے گا۔", "This record will be permanently removed."),
            onYes = {
                Repo.remove("students", f.id)
                Repo.audit("student_delete", "${f.name} (${f.className})")
                confirmDelete = false
                nav.pop()
            },
            onNo = { confirmDelete = false }
        )
    }
}

/** غیر کمپوزیبل جگہوں کے لیے موجودہ زبان */
fun LocalLangOf(ctx: android.content.Context): AppLanguage = com.nigran.attendance.data.Prefs.lang(ctx)
