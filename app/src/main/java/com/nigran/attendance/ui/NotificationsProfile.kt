package com.nigran.attendance.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nigran.attendance.data.Prefs
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.dateKeyOf
import com.nigran.attendance.data.hmOf
import kotlinx.coroutines.launch

fun routeFor(s: String): Route? = when {
    s == "complaints" -> Route.Complaints
    s == "notices" -> Route.Notices
    s == "calendar" -> Route.Calendar
    s == "fees" -> Route.Fees
    s.startsWith("results:") -> Route.Results(s.removePrefix("results:"))
    s.startsWith("exam:") -> Route.ExamDetail(s.removePrefix("exam:"))
    else -> null
}

@Composable
fun NotificationsScreen() {
    val nav = LocalNav.current
    val me = LocalMe.current
    val list = LocalNotifs.current.sortedByDescending { it.createdAt }
    Scaffold(bottomBar = { BottomBar(1) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(tr("اطلاعات", "Notifications"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = {
                    list.filter { me.uid !in it.readBy }.forEach { Repo.markRead(it.id) }
                }) { Text(tr("سب پڑھ لیں", "Mark all read")) }
            }
            if (list.isEmpty()) {
                Empty(tr("کوئی اطلاع نہیں", "No notifications"))
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(list, key = { it.id }) { n ->
                        val unread = me.uid !in n.readBy
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                Repo.markRead(n.id)
                                routeFor(n.route)?.let { nav.push(it) }
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (unread) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(n.title, fontWeight = FontWeight.Bold)
                                Text(n.body, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${dateKeyOf(n.createdAt)} ${hmOf(n.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen() {
    val ctx = LocalContext.current
    val me = LocalMe.current
    val school = LocalSchool.current
    val lic by Repo.license.collectAsState()
    val admin = me.role == "admin"

    Scaffold(bottomBar = { BottomBar(2) }) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(tr("پروفائل", "Profile"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            SectionCard {
                Text(me.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (me.phone.isNotBlank()) Text(me.phone)
                Text(tr("کردار: ", "Role: ") + if (admin) tr("ایڈمن", "Admin") else tr("استاد", "Teacher"))
                Text(tr("ادارہ: ", "School: ") + school.name)
                if (!admin) {
                    Text(
                        tr("کلاسیں: ", "Classes: ") +
                            if (me.classes.isEmpty()) tr("تمام", "All") else me.classes.joinToString("، ")
                    )
                }
            }

            if (admin) {
                SectionCard(tr("لائسنس", "License")) {
                    val l = lic
                    if (l != null) {
                        val k = l.key
                        Text(tr("لائسنس کی: ", "License key: ") + (if (k.length > 4) "••••" + k.takeLast(4) else k))
                        if (l.type == "permanent") {
                            Text(
                                tr("یہ لائسنس کی پرمننٹ ہے اور یہ ایکسپائر نہیں ہوگا۔", "This license key is permanent and will not expire."),
                                color = ColGreen, fontWeight = FontWeight.Bold
                            )
                        } else {
                            val now = maxOf(System.currentTimeMillis(), Prefs.maxSeen(ctx))
                            val ms = (l.expiresAt?.time ?: 0L) - now
                            if (ms <= 0L) {
                                Text(tr("لائسنس ایکسپائر ہو چکا ہے", "License has expired"), color = ColRed, fontWeight = FontWeight.Bold)
                            } else {
                                val days = ms / 86400000L
                                val hours = (ms % 86400000L) / 3600000L
                                Text(
                                    tr("ایکسپائر ہونے میں باقی وقت: $days دن، $hours گھنٹے", "Time left before expiry: $days days, $hours hours"),
                                    color = if (days <= 7) ColRed else ColGreen, fontWeight = FontWeight.Bold
                                )
                                if (days <= 7) {
                                    Text(
                                        tr("براہ کرم وقت پر چارجز ادا کر کے لائسنس کی تجدید کرائیں۔", "Please renew the license on time."),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    } else {
                        Text(tr("لائسنس کی معلومات لوڈ ہو رہی ہیں…", "Loading license info…"))
                    }
                    HorizontalDividerSpace()
                    Text(tr("اسکول کوڈ (اساتذہ کے فون جوڑنے کے لیے):", "School code (to link teacher phones):"))
                    Text(school.code, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "Nigran — ${school.name}\nSchool code: ${school.code}")
                        }
                        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }) { Text(tr("اسکول کوڈ شیئر کریں", "Share school code")) }
                }
            }

            SectionCard(tr("اہم نوٹس", "Important notice")) {
                Text(
                    tr(
                        "اگر کمپنی کے اصول و ضوابط کے خلاف کوئی بھی کام کیا گیا تو ایپ کے لائسنس کینسل ہو سکتے ہیں۔",
                        "If any action is taken against the company's terms and conditions, the app licenses may be cancelled."
                    ),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = { Repo.logout(ctx) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ColRed)
            ) { Text(tr("لاگ آؤٹ", "Logout")) }
        }
    }
}

@Composable
private fun HorizontalDividerSpace() {
    androidx.compose.material3.HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
}
