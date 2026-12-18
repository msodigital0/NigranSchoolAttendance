package com.nigran.attendance.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nigran.attendance.data.Holiday
import com.nigran.attendance.data.Crypto
import com.nigran.attendance.data.Prefs
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.TeacherDoc
import com.nigran.attendance.data.nameKey
import com.nigran.attendance.data.todayKey
import kotlinx.coroutines.launch

// ======================= عملہ (ایڈمن) =======================

@Composable
fun StaffScreen() {
    val ctx = LocalContext.current
    val teachers by remember { Repo.teachers() }.collectAsState(initial = emptyList())
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val classChips = (CLASS_PRESETS + distinctClasses(students)).distinctBy { classKey(it) }

    var showAdd by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<TeacherDoc?>(null) }
    var confirmDelete by remember { mutableStateOf<TeacherDoc?>(null) }

    Screen(
        title = tr("اساتذہ", "Teachers"),
        actions = { IconButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, contentDescription = null) } }
    ) {
        Text(
            tr("استاد کو صرف نام اور پاس ورڈ دیں۔ استاد کے فون کو جوڑنے کے لیے پروفائل میں موجود اسکول کوڈ دیں۔",
                "Give the teacher just a name and password. To link a teacher's phone, share the school code shown in Profile."),
            style = MaterialTheme.typography.bodySmall
        )
        if (teachers.isEmpty()) Empty(tr("ابھی کوئی استاد شامل نہیں", "No teachers yet"))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(teachers.sortedBy { it.name.lowercase() }, key = { it.id }) { u ->
                Card(modifier = Modifier.fillMaxWidth().clickable { edit = u }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(u.name, fontWeight = FontWeight.Bold)
                            Text(
                                tr("کلاسیں: ", "Classes: ") + if (u.classes.isEmpty()) tr("تمام", "All") else u.classes.joinToString("، "),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (!u.active) Pill(tr("بند", "Disabled"), ColRed)
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var pass by remember { mutableStateOf("") }
        var classes by remember { mutableStateOf(listOf<String>()) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("نیا استاد", "Add teacher")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Field(name, { name = it }, "Teacher name")
                    Field(pass, { pass = it }, "Password")
                    Field(phone, { phone = it }, tr("فون (اختیاری)", "Phone (optional)"), keyboard = KeyboardType.Phone)
                    Text(tr("تفویض شدہ کلاسیں (خالی = تمام)", "Assigned classes (empty = all)"))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(classChips) { c ->
                            FilterChip(
                                selected = c in classes,
                                onClick = { classes = if (c in classes) classes - c else classes + c },
                                label = { Text(c) }
                            )
                        }
                    }
                    if (err != null) Text(err ?: "", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val L = Prefs.lang(ctx)
                    when {
                        name.isBlank() || pass.length < 4 ->
                            err = trL(L, "نام اور کم از کم 4 حرف کا پاس ورڈ درکار ہے", "Name and a password of at least 4 characters are required")
                        teachers.any { it.id == nameKey(name) } ->
                            err = trL(L, "اس نام کا استاد پہلے سے موجود ہے", "A teacher with this name already exists")
                        else -> {
                            Repo.saveTeacher(Repo.newTeacher(name, pass, phone, classes))
                            Repo.audit("teacher_add", name.trim())
                            showAdd = false
                        }
                    }
                }) { Text(tr("شامل کریں", "Add")) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("منسوخ", "Cancel")) } }
        )
    }

    val u = edit
    if (u != null) {
        var phone by remember(u.id) { mutableStateOf(u.phone) }
        var classes by remember(u.id) { mutableStateOf(u.classes) }
        var active by remember(u.id) { mutableStateOf(u.active) }
        var newPass by remember(u.id) { mutableStateOf("") }
        var err by remember(u.id) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { edit = null },
            title = { Text(u.name) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Field(newPass, { newPass = it }, tr("نیا پاس ورڈ (بدلنا ہو تو)", "New password (to change)"))
                    Field(phone, { phone = it }, tr("فون", "Phone"), keyboard = KeyboardType.Phone)
                    Text(tr("تفویض شدہ کلاسیں (خالی = تمام)", "Assigned classes (empty = all)"))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(classChips) { c ->
                            FilterChip(
                                selected = c in classes,
                                onClick = { classes = if (c in classes) classes - c else classes + c },
                                label = { Text(c) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Switch(checked = active, onCheckedChange = { active = it })
                        Text(tr("اکاؤنٹ فعال", "Account active"))
                    }
                    OutlinedButton(onClick = { confirmDelete = u; edit = null }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("استاد حذف کریں", "Delete teacher"), color = ColRed)
                    }
                    if (err != null) Text(err ?: "", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newPass.isNotEmpty() && newPass.length < 4) {
                        err = trL(Prefs.lang(ctx), "پاس ورڈ کم از کم 4 حرف", "Password must be at least 4 characters")
                    } else {
                        var t = u.copy(phone = phone.trim(), classes = classes, active = active)
                        if (newPass.isNotEmpty()) {
                            val salt = Crypto.newSalt()
                            t = t.copy(salt = salt, hash = Crypto.hash(newPass, salt))
                        }
                        Repo.saveTeacher(t)
                        Repo.audit("teacher_edit", u.name)
                        edit = null
                    }
                }) { Text(tr("محفوظ کریں", "Save")) }
            },
            dismissButton = { TextButton(onClick = { edit = null }) { Text(tr("منسوخ", "Cancel")) } }
        )
    }

    val del = confirmDelete
    if (del != null) {
        ConfirmDialog(
            title = tr("استاد حذف کریں؟", "Delete teacher?"), text = del.name,
            onYes = {
                Repo.remove("teachers", del.id)
                Repo.audit("teacher_delete", del.name)
                confirmDelete = null
            },
            onNo = { confirmDelete = null }
        )
    }
}

// ======================= چھٹیوں کا کیلنڈر =======================

@Composable
fun CalendarScreen() {
    val me = LocalMe.current
    val school = LocalSchool.current
    val holidays by remember { Repo.holidays() }.collectAsState(initial = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Holiday?>(null) }

    Screen(
        title = tr("چھٹیوں کا کیلنڈر", "Holiday calendar"),
        actions = {
            if (me.role == "admin") {
                IconButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, contentDescription = null) }
            }
        }
    ) {
        val names = mapOf(1 to tr("اتوار", "Sun"), 2 to tr("پیر", "Mon"), 3 to tr("منگل", "Tue"), 4 to tr("بدھ", "Wed"),
            5 to tr("جمعرات", "Thu"), 6 to tr("جمعہ", "Fri"), 7 to tr("ہفتہ", "Sat"))
        Text(
            tr("ہفتہ وار چھٹی: ", "Weekly off: ") + school.weeklyOff.sorted().joinToString("، ") { names[it] ?: "" },
            style = MaterialTheme.typography.bodyMedium
        )
        val sorted = holidays.sortedBy { it.startDate }
        if (sorted.isEmpty()) Empty(tr("کوئی چھٹی درج نہیں", "No holidays added"))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(sorted, key = { it.id }) { h ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(h.title, fontWeight = FontWeight.Bold)
                            Text(
                                if (h.startDate == h.endDate) h.startDate else "${h.startDate} → ${h.endDate}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Pill(
                            when (h.kind) {
                                "holiday" -> tr("چھٹی", "Holiday")
                                "exam" -> tr("امتحان", "Exam")
                                else -> tr("تقریب", "Event")
                            },
                            if (h.kind == "holiday") ColOrange else ColBlue
                        )
                        if (me.role == "admin") {
                            IconButton(onClick = { del = h }) { Icon(Icons.Default.Delete, contentDescription = null, tint = ColRed) }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var kind by remember { mutableStateOf("holiday") }
        var start by remember { mutableStateOf(todayKey()) }
        var end by remember { mutableStateOf(todayKey()) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("نئی چھٹی / تقریب", "Add holiday / event")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(title, { title = it }, tr("عنوان", "Title"))
                    Dd(
                        label = tr("قسم", "Type"),
                        options = listOf("holiday", "event", "exam"),
                        selected = kind,
                        onSelect = { kind = it },
                        display = {
                            when (it) {
                                "holiday" -> tr("چھٹی", "Holiday")
                                "exam" -> tr("امتحان", "Exam")
                                else -> tr("تقریب", "Event")
                            }
                        }
                    )
                    DateField(tr("شروع", "From"), start) { start = it; if (end < it) end = it }
                    DateField(tr("اختتام", "To"), end) { end = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        val id = Repo.newId("holidays")
                        Repo.put("holidays", id, Holiday(id, title.trim(), start, if (end < start) start else end, kind))
                        Repo.notify(
                            title = if (kind == "holiday") "چھٹی / Holiday" else "تقریب / Event",
                            body = "${title.trim()} ($start)", audience = listOf("all"), route = "calendar"
                        )
                        Repo.audit("holiday_add", title.trim())
                        showAdd = false
                    }
                }) { Text(tr("محفوظ کریں", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("منسوخ", "Cancel")) } }
        )
    }

    val d = del
    if (d != null) {
        ConfirmDialog(
            title = tr("حذف کریں؟", "Delete?"),
            text = d.title,
            onYes = {
                Repo.remove("holidays", d.id)
                Repo.audit("holiday_delete", d.title)
                del = null
            },
            onNo = { del = null }
        )
    }
}
