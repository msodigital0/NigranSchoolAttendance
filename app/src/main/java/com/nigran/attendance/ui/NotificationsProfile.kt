package com.nigran.attendance.ui

import androidx.compose.foundation.clickable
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
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf<String?>(null) }
    Scaffold(bottomBar = { BottomBar(2) }) { pad ->
        Column(
            modifier = Modifier.fillMaxSize().padding(pad).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(tr("پروفائل", "Profile"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            SectionCard {
                Text(me.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(me.email)
                if (me.phone.isNotBlank()) Text(me.phone)
                Text(tr("کردار: ", "Role: ") + if (me.role == "admin") tr("ایڈمن", "Admin") else tr("استاد", "Teacher"))
                Text(tr("ادارہ: ", "School: ") + school.name)
                if (me.role == "teacher") {
                    Text(
                        tr("کلاسیں: ", "Classes: ") +
                            if (me.classes.isEmpty()) tr("تمام", "All") else me.classes.joinToString("، ")
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val err = Repo.resetPassword(me.email)
                        msg = err ?: trL(
                            Prefs.lang(ctx),
                            "پاس ورڈ بدلنے کا ای میل بھیج دیا گیا",
                            "Password change email sent"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("پاس ورڈ بدلیں (ای میل)", "Change password (email)")) }
            if (msg != null) Text(msg ?: "", color = MaterialTheme.colorScheme.primary)
            Button(
                onClick = {
                    Prefs.clearSession(ctx)
                    Repo.logout()
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ColRed)
            ) { Text(tr("لاگ آؤٹ", "Logout")) }
        }
    }
}
