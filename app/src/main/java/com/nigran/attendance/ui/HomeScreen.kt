package com.nigran.attendance.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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

private val ColorAttendance = Color(0xFF2979FF)
private val ColorExams = Color(0xFF22A559)
private val ColorResults = Color(0xFFFB8C00)
private val ColorReports = Color(0xFF7C4DFF)
private val ColorStudents = Color(0xFF26A8C4)
private val ColorSettings = Color(0xFF1A3A8F)

@Composable
fun HomeScreen(
    strings: LocalizedStrings,
    schoolName: String,
    studentCount: Int,
    presentCount: Int,
    onOpenAttendance: () -> Unit,
    onOpenStudents: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var showComingSoon by remember { mutableStateOf(false) }
    val comingSoon = { showComingSoon = true }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = true,
                    onClick = {},
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text(strings.navHome) }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = comingSoon,
                    icon = { Icon(Icons.Default.Notifications, contentDescription = null) },
                    label = { Text(strings.navNotifications) }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = comingSoon,
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text(strings.navProfile) }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Image(
                painter = painterResource(id = R.drawable.nigran_logo),
                contentDescription = "Nigran",
                modifier = Modifier.height(120.dp),
                contentScale = ContentScale.Fit
            )

            Text(
                text = schoolName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${strings.totalStudents}: $studentCount  •  ${strings.presentStatus}: $presentCount",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TileRow(
                    modifier = Modifier.weight(1f),
                    leftLabel = strings.attendanceTile,
                    leftIcon = Icons.Default.EventAvailable,
                    leftColor = ColorAttendance,
                    onLeft = onOpenAttendance,
                    rightLabel = strings.examsTile,
                    rightIcon = Icons.Default.Quiz,
                    rightColor = ColorExams,
                    onRight = comingSoon
                )
                TileRow(
                    modifier = Modifier.weight(1f),
                    leftLabel = strings.resultsTile,
                    leftIcon = Icons.Default.BarChart,
                    leftColor = ColorResults,
                    onLeft = comingSoon,
                    rightLabel = strings.reportsTile,
                    rightIcon = Icons.Default.Description,
                    rightColor = ColorReports,
                    onRight = comingSoon
                )
                TileRow(
                    modifier = Modifier.weight(1f),
                    leftLabel = strings.addStudent,
                    leftIcon = Icons.Default.People,
                    leftColor = ColorStudents,
                    onLeft = onOpenStudents,
                    rightLabel = strings.settingsTile,
                    rightIcon = Icons.Default.Settings,
                    rightColor = ColorSettings,
                    onRight = onOpenSettings
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showComingSoon) {
        AlertDialog(
            onDismissRequest = { showComingSoon = false },
            text = { Text(strings.comingSoon) },
            confirmButton = {
                TextButton(onClick = { showComingSoon = false }) { Text(strings.ok) }
            }
        )
    }
}

@Composable
private fun TileRow(
    modifier: Modifier,
    leftLabel: String,
    leftIcon: ImageVector,
    leftColor: Color,
    onLeft: () -> Unit,
    rightLabel: String,
    rightIcon: ImageVector,
    rightColor: Color,
    onRight: () -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HomeTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            label = leftLabel,
            icon = leftIcon,
            color = leftColor,
            onClick = onLeft
        )
        HomeTile(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            label = rightLabel,
            icon = rightIcon,
            color = rightColor,
            onClick = onRight
        )
    }
}

@Composable
private fun HomeTile(
    modifier: Modifier,
    label: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(color)
            .clickable(onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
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
