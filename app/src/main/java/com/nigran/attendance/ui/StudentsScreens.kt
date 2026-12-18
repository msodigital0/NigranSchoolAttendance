package com.nigran.attendance.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.QrCode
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
import coil.compose.AsyncImage
import com.nigran.attendance.camera.IdCardCamera
import com.nigran.attendance.data.IdPhotos
import com.nigran.attendance.data.Prefs
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.Student
import com.nigran.attendance.data.fmtNum
import com.nigran.attendance.data.idKey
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
                it.idNumber.contains(q, true) || it.admissionNo.contains(q, true)
        }
        .sortedWith(Comparator { a, b ->
            val c = compareClassNames(a.className, b.className)
            if (c != 0) c else a.name.compareTo(b.name, true)
        })

    Screen(
        title = tr("طلبہ", "Students"),
        actions = {
            IconButton(onClick = { nav.push(Route.QrCards) }) { Icon(Icons.Default.QrCode, contentDescription = "QR") }
            if (me.role == "admin") {
                IconButton(onClick = {
                    fun esc(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
                    val head = "ID,Name,Father,Class,Section,Gender,DOB,Admission,Phone,Address,Status"
                    val body = filtered.joinToString("\n") { s ->
                        listOf(s.idNumber, s.name, s.fatherName, s.className, s.section, s.gender, s.dob, s.admissionNo,
                            s.parentPhone, s.address, s.status).joinToString(",") { esc(it) }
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
                                Text("ID: ${s.idNumber}", style = MaterialTheme.typography.bodySmall)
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
    val existing = students.firstOrNull { it.id == id }
    var f by remember(existing?.id) { mutableStateOf(existing ?: Student()) }
    var discText by remember(existing?.id) {
        mutableStateOf(if (existing != null && existing.feeDiscount > 0) fmtNum(existing.feeDiscount) else "")
    }
    var pending by remember { mutableStateOf<Uri?>(null) }       // نئی لی گئی تصویر (ابھی محفوظ نہیں)
    var camOpen by remember { mutableIntStateOf(0) }              // 0 بند، 1 کھلا
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val sid = idKey(f.idNumber)
    val localPhoto = if (sid.isNotBlank() && IdPhotos.exists(ctx, sid)) IdPhotos.file(ctx, sid) else null

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            pending = uri
            error = null
        }
    }

    val classChips = (CLASS_PRESETS + distinctClasses(students)).distinctBy { classKey(it) }

    Screen(
        title = if (existing == null) tr("طالبعلم کا اندراج کریں", "Add student") else tr("طالبعلم کی ترمیم", "Edit student"),
        scroll = true
    ) {
        // ---------- 1. ID نمبر اور QR ----------
        SectionCard(tr("1. ID نمبر اور QR", "1. ID number and QR")) {
            Field(
                f.idNumber, { f = f.copy(idNumber = it); error = null },
                tr("ID نمبر (اسکول کا دیا ہوا)", "ID number (given by school)"),
                enabled = existing == null
            )
            if (sid.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    QrPreview(f.idNumber.trim(), 120.dp)
                    Column {
                        Text("${f.name.ifBlank { "—" }} s/o ${f.fatherName.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                        Text("Class ${f.className.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                        Text("Id no : ${f.idNumber.trim()}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                Text(tr("QR بنانے سے پہلے نیچے نام، ولدیت اور کلاس بھر لیں۔", "Fill name, father and class below before generating the QR."),
                    style = MaterialTheme.typography.bodySmall)
                PdfActions {
                    PdfKit.qrSheet(ctx, listOf(qrItemOf(f.copy(idNumber = f.idNumber.trim()))), "qr_$sid.pdf")
                }
            }
        }

        // ---------- 2. ID کارڈ کی تصویر (صرف اس فون میں) ----------
        SectionCard(tr("2. ID کارڈ کی تصویر (صرف اس فون میں محفوظ)", "2. ID card photo (stored on this phone only)")) {
            if (camOpen == 1 && cam.granted) {
                IdCardCamera(
                    modifier = Modifier.fillMaxWidth().height(340.dp),
                    captureLabel = tr("تصویر لیں", "Take photo"),
                    onCaptured = { uri ->
                        pending = uri
                        camOpen = 0
                        error = null
                    }
                )
                OutlinedButton(onClick = { camOpen = 0 }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("کیمرہ بند کریں", "Close camera"))
                }
            } else {
                val p = pending
                if (p != null) {
                    AsyncImage(model = p, contentDescription = null, modifier = Modifier.fillMaxWidth().height(200.dp), contentScale = ContentScale.Fit)
                } else if (localPhoto != null) {
                    AsyncImage(model = localPhoto, contentDescription = null, modifier = Modifier.fillMaxWidth().height(200.dp), contentScale = ContentScale.Fit)
                }
                OutlinedButton(
                    onClick = { if (!cam.granted) cam.request() else camOpen = 1 },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Badge, contentDescription = null)
                    SpaceW(8)
                    Text(if (pending != null || localPhoto != null) tr("دوبارہ لیں", "Retake") else tr("ID کارڈ اسکین کریں", "Scan ID card"))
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
            Field(
                f.parentPhone, { f = f.copy(parentPhone = it); error = null },
                tr("سرپرست کا نمبر (SMS اسی پر جائے گا)", "Guardian number (SMS goes here)"), keyboard = KeyboardType.Phone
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
                val idn = f.idNumber.trim()
                val key = idKey(idn)
                val allowed = me.allowedClassKeys()
                val L = Prefs.lang(ctx)
                error = when {
                    idn.isEmpty() -> trL(L, "ID نمبر درج کریں", "Enter the ID number")
                    isNew && students.any { it.id == key } -> trL(L, "یہ ID نمبر پہلے سے رجسٹر ہے", "This ID number is already registered")
                    isNew && pending == null && localPhoto == null -> trL(L, "پہلے ID کارڈ کی تصویر لیں", "Take the ID card photo first")
                    f.name.isBlank() -> trL(L, "طالبعلم کا نام درج کریں", "Enter the student's name")
                    f.fatherName.isBlank() -> trL(L, "ولدیت درج کریں", "Enter the father's name")
                    f.className.isBlank() -> trL(L, "کلاس درج کریں یا منتخب کریں", "Enter or choose a class")
                    allowed != null && classKey(f.className) !in allowed -> trL(L, "آپ کو یہ کلاس تفویض نہیں", "This class is not assigned to you")
                    f.parentPhone.filter { c -> c.isDigit() }.length < 10 ->
                        trL(L, "درست نمبر درج کریں (مثال: 03001234567)", "Enter a valid number (e.g. 03001234567)")
                    else -> null
                }
                if (error == null) {
                    val saved = f.copy(
                        id = key, idNumber = idn, name = f.name.trim(), fatherName = f.fatherName.trim(),
                        className = f.className.trim(), parentPhone = f.parentPhone.trim(),
                        feeDiscount = if (me.role == "admin") parseNum(discText) else f.feeDiscount,
                        createdAt = if (f.createdAt == 0L) System.currentTimeMillis() else f.createdAt
                    )
                    val p = pending
                    scope.launch {
                        if (p != null) IdPhotos.saveFromUri(ctx, p, key)
                        Repo.put("students", key, saved)
                        Repo.audit(if (isNew) "student_add" else "student_edit", "${saved.name} (${saved.className})")
                        nav.pop()
                    }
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
                IdPhotos.delete(ctx, f.id)
                Repo.audit("student_delete", "${f.name} (${f.className})")
                confirmDelete = false
                nav.pop()
            },
            onNo = { confirmDelete = false }
        )
    }
}
