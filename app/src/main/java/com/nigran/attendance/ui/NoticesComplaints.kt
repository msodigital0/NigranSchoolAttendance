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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nigran.attendance.data.Complaint
import com.nigran.attendance.data.ComplaintEvent
import com.nigran.attendance.data.Notice
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.dateKeyOf
import com.nigran.attendance.data.hmOf
import kotlinx.coroutines.launch

// ======================= نوٹس بورڈ =======================

@Composable
fun NoticesScreen() {
    val me = LocalMe.current
    val school = LocalSchool.current
    val lang = LocalAppLanguage.current
    val notices by remember { Repo.notices() }.collectAsState(initial = emptyList())
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    var showAdd by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Notice?>(null) }
    var queue by remember { mutableStateOf<List<AlertItem>?>(null) }
    val admin = me.role == "admin"

    fun parentQueue(n: Notice): List<AlertItem> {
        val key = classKey(n.targetClass)
        return students
            .filter { it.status == "active" && it.parentPhone.isNotBlank() && (n.targetClass.isBlank() || classKey(it.className) == key) }
            .map {
                AlertItem(
                    name = it.name, phone = it.parentPhone,
                    message = "${school.name}\n${n.title}\n${n.body}"
                )
            }
    }

    Screen(
        title = tr("نوٹس بورڈ", "Notice board"),
        actions = {
            if (admin) IconButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, contentDescription = null) }
        }
    ) {
        val sorted = notices.sortedByDescending { it.createdAt }
        if (sorted.isEmpty()) Empty(tr("کوئی نوٹس نہیں", "No notices"))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sorted, key = { it.id }) { n ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(n.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            if (admin) {
                                IconButton(onClick = { del = n }) { Icon(Icons.Default.Delete, contentDescription = null, tint = ColRed) }
                            }
                        }
                        Text(n.body)
                        Text(
                            (if (n.targetClass.isBlank()) tr("تمام کلاسیں", "All classes") else classLabel(n.targetClass)) +
                                " • ${dateKeyOf(n.createdAt)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (admin) {
                            OutlinedButton(onClick = { queue = parentQueue(n) }) {
                                Text(tr("والدین کو واٹس ایپ پر بھیجیں", "Send to parents on WhatsApp"))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        val classes = distinctClasses(students)
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("نیا نوٹس", "New notice")) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Field(title, { title = it }, tr("عنوان", "Title"))
                    Field(body, { body = it }, tr("نوٹس کا متن", "Notice text"), singleLine = false)
                    Dd(
                        label = tr("کلاس", "Class"),
                        options = listOf("") + classes,
                        selected = target,
                        onSelect = { target = it },
                        display = { if (it.isBlank()) tr("تمام", "All") else it }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank() && body.isNotBlank()) {
                        val id = Repo.newId("notices")
                        val n = Notice(id, title.trim(), body.trim(), target, me.uid, System.currentTimeMillis())
                        Repo.put("notices", id, n)
                        Repo.notify(title = title.trim(), body = body.trim(), audience = listOf("all"), route = "notices")
                        Repo.audit("notice_add", title.trim())
                        showAdd = false
                        queue = parentQueue(n)
                    }
                }) { Text(tr("شائع کریں", "Publish")) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("منسوخ", "Cancel")) } }
        )
    }

    val d = del
    if (d != null) {
        ConfirmDialog(
            title = tr("حذف کریں؟", "Delete?"), text = d.title,
            onYes = { Repo.remove("notices", d.id); Repo.audit("notice_delete", d.title); del = null },
            onNo = { del = null }
        )
    }
    val q = queue
    if (q != null) AlertQueueDialog(items = q, onDismiss = { queue = null })
}

// ======================= شکایت سیل =======================

private val COMPLAINT_TYPES = listOf("academic", "discipline", "staff", "facilities", "fee", "other")

@Composable
fun complaintType(t: String): String = when (t) {
    "academic" -> tr("تعلیمی", "Academic")
    "discipline" -> tr("نظم و ضبط", "Discipline")
    "staff" -> tr("عملہ", "Staff")
    "facilities" -> tr("سہولیات", "Facilities")
    "fee" -> tr("فیس", "Fee")
    else -> tr("دیگر", "Other")
}

@Composable
fun complaintStatus(s: String): String = when (s) {
    "submitted" -> tr("جمع شدہ", "Submitted")
    "review" -> tr("زیر غور", "Under review")
    "approved" -> tr("منظور", "Approved")
    "rejected" -> tr("مسترد", "Rejected")
    "resolved" -> tr("حل شدہ", "Resolved")
    else -> s
}

private fun complaintColor(s: String) = when (s) {
    "submitted" -> ColGray
    "review" -> ColOrange
    "approved" -> ColBlue
    "rejected" -> ColRed
    "resolved" -> ColGreen
    else -> ColGray
}

@Composable
fun ComplaintsScreen() {
    val me = LocalMe.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val admin = me.role == "admin"
    val list by remember { Repo.complaints() }.collectAsState(initial = emptyList())
    var filter by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var open by remember { mutableStateOf<Complaint?>(null) }

    Screen(
        title = tr("شکایت سیل", "Complaint cell"),
        actions = { IconButton(onClick = { showAdd = true }) { Icon(Icons.Default.Add, contentDescription = null) } }
    ) {
        if (admin) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("", "submitted", "review", "approved", "rejected", "resolved")) { st ->
                    FilterChip(
                        selected = filter == st,
                        onClick = { filter = st },
                        label = { Text(if (st.isBlank()) tr("تمام", "All") else complaintStatus(st)) }
                    )
                }
            }
        }
        val shown = list.filter { filter.isBlank() || it.status == filter }.sortedByDescending { it.createdAt }
        if (shown.isEmpty()) Empty(tr("کوئی شکایت نہیں", "No complaints"))
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { c ->
                Card(modifier = Modifier.fillMaxWidth().clickable { open = c }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${complaintType(c.type)} — ${c.regarding}", fontWeight = FontWeight.Bold)
                            Text(c.description, maxLines = 2, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${c.createdByName} • ${dateKeyOf(c.createdAt)}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Pill(complaintStatus(c.status), complaintColor(c.status))
                    }
                }
            }
        }
    }

    if (showAdd) {
        var type by remember { mutableStateOf("other") }
        var regarding by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var photo by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) scope.launch { photo = uriToBase64(ctx, uri, 700, 60) }
        }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("نئی شکایت", "New complaint")) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dd(
                        label = tr("قسم", "Type"), options = COMPLAINT_TYPES, selected = type,
                        onSelect = { type = it }, display = { complaintType(it) }
                    )
                    Field(regarding, { regarding = it }, tr("کس کے بارے میں (طالبعلم/استاد/موضوع)", "Regarding (student/staff/topic)"))
                    Field(desc, { desc = it }, tr("تفصیل", "Description"), singleLine = false)
                    OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        SpaceW(8)
                        Text(tr("ثبوت کی تصویر (اختیاری)", "Photo evidence (optional)"))
                    }
                    if (photo.isNotBlank()) Base64Image(photo, Modifier.fillMaxWidth().height(140.dp), ContentScale.Fit)
                    if (err != null) Text(err ?: "", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (regarding.isBlank() || desc.isBlank()) {
                        err = com.nigran.attendance.data.Prefs.lang(ctx).let { trL(it, "موضوع اور تفصیل ضروری ہیں", "Regarding and description are required") }
                    } else {
                        val id = Repo.newId("complaints")
                        val now = System.currentTimeMillis()
                        Repo.put(
                            "complaints", id,
                            Complaint(
                                id, type, regarding.trim(), desc.trim(), photo, "submitted", me.uid, me.name, now, "",
                                listOf(ComplaintEvent("submitted", "", me.name, now))
                            )
                        )
                        Repo.notify(
                            title = "نئی شکایت / New complaint",
                            body = "${me.name}: ${regarding.trim()}",
                            audience = listOf("role:admin"), route = "complaints"
                        )
                        Repo.audit("complaint_add", regarding.trim())
                        showAdd = false
                    }
                }) { Text(tr("جمع کرائیں", "Submit")) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("منسوخ", "Cancel")) } }
        )
    }

    val c = open
    if (c != null) {
        // تازہ ترین حالت (فہرست سے)
        val cur = list.firstOrNull { it.id == c.id } ?: c
        var note by remember(c.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text("${complaintType(cur.type)} — ${cur.regarding}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(complaintStatus(cur.status), complaintColor(cur.status))
                    Text(cur.description)
                    if (cur.photoBase64.isNotBlank()) Base64Image(cur.photoBase64, Modifier.fillMaxWidth().height(180.dp), ContentScale.Fit)
                    Text("${cur.createdByName} • ${dateKeyOf(cur.createdAt)}", style = MaterialTheme.typography.bodySmall)
                    if (cur.adminNote.isNotBlank()) {
                        Text(tr("ایڈمن کا نوٹ: ", "Admin note: ") + cur.adminNote, fontWeight = FontWeight.SemiBold)
                    }
                    Text(tr("تاریخ:", "History:"), fontWeight = FontWeight.Bold)
                    cur.history.forEach { e ->
                        Text(
                            "• ${complaintStatus(e.status)} — ${e.by} (${dateKeyOf(e.at)} ${hmOf(e.at)})" +
                                if (e.note.isNotBlank()) ": ${e.note}" else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (admin) {
                        Field(note, { note = it }, tr("ایڈمن کا نوٹ", "Admin note"), singleLine = false)
                        listOf("review", "approved", "rejected", "resolved").forEach { st ->
                            if (st != cur.status) {
                                OutlinedButton(
                                    onClick = {
                                        val ev = ComplaintEvent(st, note.trim(), me.name, System.currentTimeMillis())
                                        Repo.patch(
                                            "complaints", cur.id,
                                            mapOf(
                                                "status" to st,
                                                "adminNote" to if (note.isBlank()) cur.adminNote else note.trim(),
                                                "history" to (cur.history + ev)
                                            )
                                        )
                                        Repo.notify(
                                            title = "شکایت کی حالت / Complaint update",
                                            body = "${cur.regarding}: $st",
                                            audience = listOf("uid:${cur.createdBy}"), route = "complaints"
                                        )
                                        Repo.audit("complaint_$st", cur.regarding)
                                        open = null
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(complaintStatus(st)) }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = null }) { Text(tr("بند", "Close")) } }
        )
    }
}
