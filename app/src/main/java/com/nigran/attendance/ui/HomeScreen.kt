package com.nigran.attendance.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.nigran.attendance.R
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.isHoliday
import com.nigran.attendance.data.isWeeklyOff
import com.nigran.attendance.data.todayKey

private data class TileDef(val label: String, val icon: ImageVector, val color: Color, val route: Route)

/** نیچے کی پٹی: 0 = ہوم، 1 = اطلاعات، 2 = پروفائل */
@Composable
fun BottomBar(selected: Int) {
    val nav = LocalNav.current
    val me = LocalMe.current
    val unread = LocalNotifs.current.count { me.uid !in it.readBy && it.by != me.uid }
    NavigationBar {
        NavigationBarItem(
            selected = selected == 0,
            onClick = { nav.tab(Route.Home) },
            icon = { Icon(Icons.Default.Home, contentDescription = null) },
            label = { Text(tr("ہوم", "Home")) }
        )
        NavigationBarItem(
            selected = selected == 1,
            onClick = { nav.tab(Route.Notifications) },
            icon = {
                BadgedBox(badge = { if (unread > 0) Badge { Text("$unread") } }) {
                    Icon(Icons.Default.Notifications, contentDescription = null)
                }
            },
            label = { Text(tr("اطلاعات", "Notifications")) }
        )
        NavigationBarItem(
            selected = selected == 2,
            onClick = { nav.tab(Route.Profile) },
            icon = { Icon(Icons.Default.Person, contentDescription = null) },
            label = { Text(tr("پروفائل", "Profile")) }
        )
    }
}

@Composable
fun HomeScreen() {
    val nav = LocalNav.current
    val me = LocalMe.current
    val school = LocalSchool.current
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    val today by remember { Repo.attendanceOn(todayKey()) }.collectAsState(initial = emptyList())
    val holidays by remember { Repo.holidays() }.collectAsState(initial = emptyList())

    val myStudents = students.filter { it.status == "active" }.visibleTo(me)
    val ids = myStudents.map { it.id }.toSet()
    val presentToday = today.count { it.studentId in ids && (it.status == "P" || it.status == "L") }

    val admin = me.role == "admin"
    val tiles = buildList {
        add(TileDef(tr("حاضری", "Attendance"), Icons.Default.EventAvailable, ColBlue, Route.AttClasses))
        add(TileDef(tr("طلبہ", "Students"), Icons.Default.People, ColTeal, Route.Students))
        add(TileDef(tr("امتحانات", "Exams"), Icons.Default.Quiz, ColGreen, Route.Exams(false)))
        add(TileDef(tr("نتائج", "Results"), Icons.Default.BarChart, ColOrange, Route.Exams(true)))
        add(TileDef(tr("رپورٹس", "Reports"), Icons.Default.Description, ColPurple, Route.Reports))
        if (admin) add(TileDef(tr("فیس", "Fees"), Icons.Default.AccountBalanceWallet, ColGreen, Route.Fees))
        add(TileDef(tr("شکایت سیل", "Complaints"), Icons.Default.ReportProblem, ColRed, Route.Complaints))
        add(TileDef(tr("نوٹس", "Notices"), Icons.Default.Campaign, ColOrange, Route.Notices))
        add(TileDef(tr("کیلنڈر", "Calendar"), Icons.Default.Today, ColNavy, Route.Calendar))
        if (admin) add(TileDef(tr("عملہ", "Staff"), Icons.Default.SupervisorAccount, ColTeal, Route.Staff))
        add(TileDef(tr("عملے کی حاضری", "Staff attendance"), Icons.Default.HowToReg, ColPurple, Route.StaffAtt))
        add(TileDef(tr("سیٹنگز", "Settings"), Icons.Default.Settings, ColNavy, Route.Settings))
    }

    val todayHoliday = isHoliday(todayKey(), holidays)
    val off = isWeeklyOff(todayKey(), school)

    Scaffold(bottomBar = { BottomBar(0) }) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (school.logoBase64.isNotBlank()) {
                Base64Image(school.logoBase64, Modifier.height(110.dp), ContentScale.Fit)
            } else {
                Image(
                    painter = painterResource(id = R.drawable.nigran_logo),
                    contentDescription = "Nigran",
                    modifier = Modifier.height(110.dp),
                    contentScale = ContentScale.Fit
                )
            }
            Text(
                text = school.name.ifBlank { "Nigran" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${me.name} • " + if (admin) tr("ایڈمن", "Admin") else tr("استاد", "Teacher"),
                style = MaterialTheme.typography.bodySmall
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${myStudents.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(tr("کل طلبہ", "Total students"), style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$presentToday", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(tr("آج حاضر", "Present today"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (todayHoliday != null || off) {
                Pill(
                    text = if (todayHoliday != null) tr("آج چھٹی: ", "Holiday today: ") + todayHoliday.title
                    else tr("آج ہفتہ وار چھٹی ہے", "Weekly off today"),
                    color = ColOrange
                )
            }

            tiles.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { t ->
                        HomeTile(
                            modifier = Modifier.weight(1f).height(112.dp),
                            label = t.label,
                            icon = t.icon,
                            color = t.color,
                            onClick = { nav.push(t.route) }
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun HomeTile(modifier: Modifier, label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
