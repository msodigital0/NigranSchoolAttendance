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
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.UserProfile
import com.nigran.attendance.data.todayKey
import kotlinx.coroutines.launch

// ======================= عملہ (ایڈمن) =======================

@Composable
fun StaffScreen() {
    val ctx = LocalContext.current
    val me = LocalMe.current
    val scope = rememberCoroutineScope()
    val staff by remember { Repo.staff() }.collectAsState(initial = emptyList())
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val classChips = (CLASS_PRESETS + distinctClasses(students)).distinctBy { classKey(it) }

    var showAdd by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<UserProfile?>(null) }

    Screen(
        title = tr("عملہ", "Staff"),
        actions = { IconButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, contentDescription = null) } }
    ) {
        if (staff.isEmpty()) Empty(tr("کوئی عملہ نہیں", "No staff"))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(staff.sortedBy { it.name.lowercase() }, key = { it.uid }) { u ->
                Card(modifier = Modifier.fillMaxWidth().clickable { edit = u }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(u.name, fontWeight = FontWeight.Bold)
                            Text(u.email, style = MaterialTheme.typography.bodySmall)
                            if (u.role == "teacher") {
                                Text(
                                    tr("کلاسیں: ", "Classes: ") + if (u.classes.isEmpty()) tr("تمام", "All") else u.classes.joinToString("، "),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Pill(if (u.role == "admin") tr("ایڈمن", "Admin") else tr("استاد", "Teacher"), ColNavy)
                            if (!u.active) Pill(tr("غیر فعال", "Disabled"), ColRed)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var pass by remember { mutableStateOf("") }
        var role by remember { mutableStateOf("teacher") }
        var classes by remember { mutableStateOf(listOf<String>()) }
        var busy by remember { mutableStateOf(false) }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!busy) showAdd = false },
            title = { Text(tr("نیا عملہ", "Add staff")) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Field(name, { name = it }, tr("نام", "Name"))
                    Field(email, { email = it }, tr("ای میل", "Email"), keyboard = KeyboardType.Email)
                    Field(phone, { phone = it }, tr("فون", "Phone"), keyboard = KeyboardType.Phone)
                    Field(pass, { pass = it }, tr("عارضی پاس ورڈ (کم از کم 6 حرف)", "Temporary password (min 6)"))
                    Dd(
                        label = tr("کردار", "Role"),
                        options = listOf("teacher", "admin"),
                        selected = role,
                        onSelect = { role = it },
                        display = { if (it == "admin") tr("ایڈمن", "Admin") else tr("استاد", "Teacher") }
                    )
                    if (role == "teacher") {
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
                    }
                    if (err != null) Text(err ?: "", color = MaterialTheme.colorScheme.error)
                    if (busy) CircularProgressIndicator()
                }
            },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    if (name.isBlank() || email.isBlank() || pass.length < 6) {
                        err = trL(com.nigran.attendance.data.Prefs.lang(ctx), "نام، ای میل اور 6 حرف کا پاس ورڈ ضروری ہیں", "Name, email and a 6+ character password are required")
                    } else {
                        busy = true
                        scope.launch {
                            val e = Repo.createStaff(ctx, name, email, phone, pass, role, if (role == "teacher") classes else emptyList())
                            busy = false
                            if (e == null) showAdd = false else err = e
                        }
                    }
                }) { Text(tr("شامل کریں", "Add")) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { showAdd = false }) { Text(tr("منسوخ", "Cancel")) } }
        )
    }

    val u = edit
    if (u != null) {
        var name by remember(u.uid) { mutableStateOf(u.name) }
        var phone by remember(u.uid) { mutableStateOf(u.phone) }
        var classes by remember(u.uid) { mutableStateOf(u.classes) }
        var active by remember(u.uid) { mutableStateOf(u.active) }
        var info by remember(u.uid) { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { edit = null },
            title = { Text(u.email) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Field(name, { name = it }, tr("نام", "Name"))
                    Field(phone, { phone = it }, tr("فون", "Phone"), keyboard = KeyboardType.Phone)
                    if (u.role == "teacher") {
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
                    }
                    if (u.uid != me.uid) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Switch(checked = active, onCheckedChange = { active = it })
                            Text(tr("اکاؤنٹ فعال", "Account active"))
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch { info = Repo.resetPassword(u.email) ?: "✓ Email sent" }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("پاس ورڈ ری سیٹ ای میل", "Send password reset email")) }
                    if (info != null) Text(info ?: "")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    Repo.updateUser(u.uid, mapOf("name" to name.trim(), "phone" to phone.trim(), "classes" to classes, "active" to active))
                    Repo.audit("staff_edit", name)
                    edit = null
                }) { Text(tr("محفوظ کریں", "Save")) }
            },
            dismissButton = { TextButton(onClick = { edit = null }) { Text(tr("منسوخ", "Cancel")) } }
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
