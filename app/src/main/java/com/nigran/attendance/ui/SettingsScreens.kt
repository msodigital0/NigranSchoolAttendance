package com.nigran.attendance.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.dateKeyOf
import com.nigran.attendance.data.hmOf

@Composable
fun SettingsScreen() {
    val nav = LocalNav.current
    val me = LocalMe.current
    val school = LocalSchool.current
    val setLang = LocalSetLang.current
    val lang = LocalAppLanguage.current
    var s by remember(school) { mutableStateOf(school) }
    var saved by remember { mutableStateOf(false) }

    val dayNames = listOf(
        1 to tr("اتوار", "Sun"), 2 to tr("پیر", "Mon"), 3 to tr("منگل", "Tue"), 4 to tr("بدھ", "Wed"),
        5 to tr("جمعرات", "Thu"), 6 to tr("جمعہ", "Fri"), 7 to tr("ہفتہ", "Sat")
    )

    Screen(tr("سیٹنگز", "Settings"), scroll = true) {
        SectionCard(tr("زبان", "Language")) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AppLanguage.entries.forEach { l ->
                    FilterChip(selected = lang == l, onClick = { setLang(l) }, label = { Text(l.label) })
                }
            }
        }

        if (me.role == "admin") {
            SectionCard(tr("ادارے کی معلومات", "School profile")) {
                Field(s.name, { s = s.copy(name = it) }, tr("ادارے کا نام", "School name"))
                Field(s.address, { s = s.copy(address = it) }, tr("پتا", "Address"))
                Field(s.phone, { s = s.copy(phone = it) }, tr("فون", "Phone"))
            }

            SectionCard(tr("حاضری کی ترتیب", "Attendance settings")) {
                TimeField(tr("اسکول شروع ہونے کا وقت", "School start time"), s.startTime) { s = s.copy(startTime = it) }
                TimeField(tr("اس وقت کے بعد لیٹ", "Late after"), s.lateAfter) { s = s.copy(lateAfter = it) }
                Text(tr("ہفتہ وار چھٹی", "Weekly off"), fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(dayNames) { (d, n) ->
                        FilterChip(
                            selected = d in s.weeklyOff,
                            onClick = {
                                s = s.copy(weeklyOff = if (d in s.weeklyOff) s.weeklyOff - d else s.weeklyOff + d)
                            },
                            label = { Text(n) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr("حاضر ہونے پر بھی والدین کو اطلاع کی قطار میں شامل کریں", "Also queue 'arrived' alerts to parents"),
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = s.autoPresentAlert, onCheckedChange = { s = s.copy(autoPresentAlert = it) })
                }
            }

            SectionCard(tr("واٹس ایپ پیغام کے ٹیمپلیٹ", "WhatsApp message templates")) {
                Text(
                    tr("خالی چھوڑیں تو ڈیفالٹ پیغام استعمال ہوگا۔ یہ الفاظ جگہ بدلیں گے: {name} {class} {date} {time} {school}",
                        "Leave blank for the default. Placeholders: {name} {class} {date} {time} {school}"),
                    style = MaterialTheme.typography.bodySmall
                )
                Field(s.tplPresent, { s = s.copy(tplPresent = it) }, tr("حاضر کا پیغام", "Present message"), singleLine = false)
                Field(s.tplAbsent, { s = s.copy(tplAbsent = it) }, tr("غیر حاضر کا پیغام", "Absent message"), singleLine = false)
                Field(s.tplLate, { s = s.copy(tplLate = it) }, tr("لیٹ کا پیغام", "Late message"), singleLine = false)
                Field(s.tplLeave, { s = s.copy(tplLeave = it) }, tr("رخصت کا پیغام", "Leave message"), singleLine = false)
            }

            Button(
                onClick = {
                    Repo.saveSchool(s)
                    Repo.audit("settings", s.name)
                    saved = true
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("ترتیبات محفوظ کریں", "Save settings")) }
            if (saved) Text(tr("محفوظ ہو گیا", "Saved"), color = MaterialTheme.colorScheme.primary)

            OutlinedButton(onClick = { nav.push(Route.Audit) }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("ریکارڈ میں تبدیلیوں کی تاریخ", "Change history (audit log)"))
            }
        }
    }
}

@Composable
fun AuditScreen() {
    val list by remember { Repo.audit() }.collectAsState(initial = emptyList())
    Screen(tr("تبدیلیوں کی تاریخ", "Audit log")) {
        val sorted = list.sortedByDescending { it.at }.take(200)
        if (sorted.isEmpty()) {
            Empty(tr("کوئی ریکارڈ نہیں", "No entries"))
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(sorted, key = { it.id }) { a ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("${a.action} — ${a.detail}", fontWeight = FontWeight.SemiBold)
                            Text(
                                "${a.by} • ${dateKeyOf(a.at)} ${hmOf(a.at)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}
