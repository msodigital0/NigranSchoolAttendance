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
import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.nigran.attendance.data.IdPhotos
import com.nigran.attendance.sms.SmsQueue
import com.nigran.attendance.sms.SmsSender
import kotlinx.coroutines.launch
import com.nigran.attendance.data.dateKeyOf
import com.nigran.attendance.data.hmOf

@Composable
fun SettingsScreen() {
    val nav = LocalNav.current
    val me = LocalMe.current
    val school = LocalSchool.current
    val setLang = LocalSetLang.current
    val lang = LocalAppLanguage.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var s by remember(school) { mutableStateOf(school) }
    var saved by remember { mutableStateOf(false) }
    var smsGranted by remember { mutableStateOf(SmsSender.granted(ctx)) }
    var testPhone by remember { mutableStateOf("") }
    val smsLog by SmsQueue.log.collectAsState()
    val smsPending by SmsQueue.pending.collectAsState()

    val smsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { smsGranted = it }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val b = uriToBase64(ctx, uri, 300, 80)
                if (b.isNotBlank()) s = s.copy(logoBase64 = b)
            }
        }
    }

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

        SectionCard(tr("SMS کی اجازت (اس فون پر)", "SMS permission (this phone)")) {
            Text(
                if (smsGranted) tr("✓ اجازت دی جا چکی ہے", "✓ Permission granted") else tr("✗ اجازت نہیں دی گئی", "✗ Permission not granted"),
                color = if (smsGranted) ColGreen else ColRed, fontWeight = FontWeight.Bold
            )
            if (!smsGranted) {
                Button(onClick = { smsLauncher.launch(Manifest.permission.SEND_SMS) }, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("SMS کی اجازت دیں", "Allow SMS"))
                }
                Text(
                    tr("اگر اجازت کا ڈبہ نہ آئے تو: فون کی Settings، Apps، Nigran، تین نقطے (⋮) میں 'Allow restricted settings' آن کریں، پھر دوبارہ کوشش کریں۔",
                        "If the permission box does not appear: Settings, Apps, Nigran, tap the three dots (⋮) and turn on 'Allow restricted settings', then try again."),
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                tr("SMS اس فون کی ڈیفالٹ SMS والی SIM سے جاتے ہیں (فون Settings میں SIM کا انتخاب)۔",
                    "SMS are sent from this phone's default SMS SIM (choose it in phone Settings)."),
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (me.role == "admin") {
            SectionCard(tr("ادارے کی معلومات", "School profile")) {
                Field(s.name, { s = s.copy(name = it) }, tr("ادارے کا نام", "School name"))
                Field(s.address, { s = s.copy(address = it) }, tr("پتا", "Address"))
                Field(s.phone, { s = s.copy(phone = it) }, tr("فون", "Phone"))
            }

            SectionCard(tr("ادارے کا لوگو", "School logo")) {
                if (s.logoBase64.isNotBlank()) {
                    Base64Image(s.logoBase64, Modifier.height(110.dp).fillMaxWidth(), ContentScale.Fit)
                } else {
                    Text(tr("ابھی لوگو نہیں لگا (نگران کا لوگو دکھ رہا ہے)", "No logo set (the Nigran logo is shown)"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { logoPicker.launch("image/*") }) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                        SpaceW(6)
                        Text(tr("لوگو چنیں", "Choose logo"))
                    }
                    if (s.logoBase64.isNotBlank()) {
                        OutlinedButton(onClick = { s = s.copy(logoBase64 = "") }) { Text(tr("ہٹائیں", "Remove")) }
                    }
                }
                Text(
                    tr("لوگو چن کر نیچے 'ترتیبات محفوظ کریں' دبائیں۔", "After choosing, press 'Save settings' below."),
                    style = MaterialTheme.typography.bodySmall
                )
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
            }

            SectionCard(tr("والدین کو خودکار SMS", "Automatic SMS to parents")) {
                SwitchRow(tr("کارڈ اسکین ہوتے ہی خودکار SMS", "Send SMS automatically on scan"), s.smsAuto) { s = s.copy(smsAuto = it) }
                if (s.smsAuto) {
                    SwitchRow(tr("حاضر", "Present"), s.smsPresent) { s = s.copy(smsPresent = it) }
                    SwitchRow(tr("لیٹ", "Late"), s.smsLate) { s = s.copy(smsLate = it) }
                    SwitchRow(tr("غیر حاضر", "Absent"), s.smsAbsent) { s = s.copy(smsAbsent = it) }
                    SwitchRow(tr("رخصت", "Leave"), s.smsLeave) { s = s.copy(smsLeave = it) }
                }
                Text(tr("پیغام کی زبان", "Message language"), fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = s.msgLang == "ur", onClick = { s = s.copy(msgLang = "ur") }, label = { Text("اردو") })
                    FilterChip(selected = s.msgLang == "en", onClick = { s = s.copy(msgLang = "en") }, label = { Text("English") })
                }
                Text(
                    tr("اردو SMS میں ایک پیغام 70 حرف کا ہوتا ہے، لمبا ہو تو ایک سے زیادہ SMS کٹتے ہیں۔ پیغام مختصر رکھیں۔",
                        "Urdu SMS allow 70 characters per message; longer text uses several SMS. Keep messages short."),
                    style = MaterialTheme.typography.bodySmall
                )
                Field(testPhone, { testPhone = it }, tr("ٹیسٹ SMS کے لیے اپنا نمبر", "Your number for a test SMS"), keyboard = KeyboardType.Phone)
                OutlinedButton(
                    onClick = {
                        if (!SmsSender.granted(ctx)) {
                            smsLauncher.launch(Manifest.permission.SEND_SMS)
                        } else if (testPhone.isNotBlank()) {
                            SmsQueue.enqueue(ctx, "Test", testPhone, "Nigran test SMS ✓")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(tr("ٹیسٹ SMS بھیجیں", "Send test SMS")) }
                Text(
                    "${tr("قطار میں باقی", "Pending")}: $smsPending",
                    style = MaterialTheme.typography.bodySmall
                )
                smsLog.take(8).forEach { l ->
                    Text(SmsQueue.describe(l), style = MaterialTheme.typography.bodySmall, color = if (l.ok) ColGreen else ColRed)
                }
            }

            SectionCard(tr("پیغام کے ٹیمپلیٹ", "Message templates")) {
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

            SectionCard(tr("ID کارڈ کی تصاویر (اس فون پر)", "ID card photos (on this phone)")) {
                Text(
                    "${tr("محفوظ تصاویر", "Saved photos")}: ${IdPhotos.count(ctx)}",
                    fontWeight = FontWeight.Bold
                )
                Text(
                    tr("یہ تصاویر صرف اسی فون میں ہیں، Firebase پر نہیں جاتیں۔ بیک اپ زپ بنا کر محفوظ جگہ رکھ لیں۔",
                        "These photos stay on this phone only (not on Firebase). Make a backup zip and keep it safe."),
                    style = MaterialTheme.typography.bodySmall
                )
                PdfActions(mime = "application/zip") { IdPhotos.backupZip(ctx) }
            }

            OutlinedButton(onClick = { nav.push(Route.Audit) }, modifier = Modifier.fillMaxWidth()) {
                Text(tr("ریکارڈ میں تبدیلیوں کی تاریخ", "Change history (audit log)"))
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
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
