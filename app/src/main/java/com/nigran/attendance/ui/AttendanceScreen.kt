package com.nigran.attendance.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nigran.attendance.alerts.WhatsAppNotifier
import com.nigran.attendance.camera.FrontCameraQrScanner
import com.nigran.attendance.data.AttendanceEntity
import com.nigran.attendance.data.AttendanceScheduleEntity
import com.nigran.attendance.data.StudentEntity
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    language: AppLanguage,
    strings: LocalizedStrings,
    hasCameraPermission: Boolean,
    students: List<StudentEntity>,
    todayRecords: List<AttendanceEntity>,
    schedule: AttendanceScheduleEntity,
    onRequestCameraPermission: () -> Unit,
    onUpdateSchedule: (startingTime: String, endingTime: String) -> Unit,
    onMarkPresent: (student: StudentEntity, isManual: Boolean) -> Unit,
    onEndAttendanceEarly: (absentStudents: List<StudentEntity>) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var startTimeText by remember(schedule.startingTimeText) { mutableStateOf(schedule.startingTimeText) }
    var endTimeText by remember(schedule.endingTimeText) { mutableStateOf(schedule.endingTimeText) }
    var flashedStudent by remember { mutableStateOf<StudentEntity?>(null) }
    var showManualDialog by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val presentStudentIds = remember(todayRecords) {
        todayRecords.filter { it.status == "PRESENT" }.map { it.studentId }.toSet()
    }
    val absentStudents = remember(students, presentStudentIds) {
        students.filter { it.id !in presentStudentIds }
    }

    // Show scanned/marked student ID card on screen for exactly 2 seconds
    LaunchedEffect(flashedStudent) {
        if (flashedStudent != null) {
            delay(2000L)
            flashedStudent = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.startAttendance,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Starting Time & Ending Time Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.attendanceTimeTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = startTimeText,
                            onValueChange = {
                                startTimeText = it
                                onUpdateSchedule(startTimeText, endTimeText)
                            },
                            modifier = Modifier.weight(1f),
                            label = { Text(strings.startingTimeLabel) },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = endTimeText,
                            onValueChange = {
                                endTimeText = it
                                onUpdateSchedule(startTimeText, endTimeText)
                            },
                            modifier = Modifier.weight(1f),
                            label = { Text(strings.endingTimeLabel) },
                            singleLine = true
                        )
                    }
                }
            }

            // 2. Front Camera Live QR Scanner + 2-Second ID Card Flash Overlay
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (hasCameraPermission && !schedule.isClosedEarly) {
                        FrontCameraQrScanner(
                            isScanningEnabled = flashedStudent == null,
                            onQrDetected = { scannedQr ->
                                val matched = students.firstOrNull {
                                    it.qrCode.equals(scannedQr.trim(), ignoreCase = true)
                                }
                                if (matched != null) {
                                    flashedStudent = matched
                                    onMarkPresent(matched, false)
                                    statusBanner = "${matched.qrCode} • ${strings.presentStatus}"
                                } else {
                                    statusBanner = "QR not registered: $scannedQr"
                                }
                            }
                        )
                    } else if (!hasCameraPermission) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Camera permission is required for front QR scanning")
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onRequestCameraPermission) {
                                Text("Allow Camera")
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${strings.endAttendanceButton} (${presentStudentIds.size}/${students.size})",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // 2-Second Student ID Card Overlay
                    val activeCardStudent = flashedStudent
                    if (activeCardStudent != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.85f))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (activeCardStudent.idCardImageUri.isNotBlank()) {
                                    AsyncImage(
                                        model = Uri.parse(activeCardStudent.idCardImageUri),
                                        contentDescription = activeCardStudent.qrCode,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(160.dp),
                                        contentScale = ContentScale.Fit
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF4CAF50)
                                    )
                                    Text(
                                        text = "${activeCardStudent.qrCode} — ${strings.spokenPresentWord}",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (statusBanner != null) {
                Text(
                    text = statusBanner ?: "",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            // 3. Manual Attendance & End Attendance Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showManualDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(imageVector = Icons.Default.HowToReg, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = strings.manualAttendanceButton)
                }

                Button(
                    onClick = {
                        onEndAttendanceEarly(absentStudents)
                        statusBanner = "${strings.absentStatus}: ${absentStudents.size}"
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Icon(imageVector = Icons.Default.StopCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = strings.endAttendanceButton)
                }
            }

            // 4. Present & Absent Summary + WhatsApp Alert Action for Absent Students
            Text(
                text = "${strings.presentStatus}: ${presentStudentIds.size}  |  ${strings.absentStatus}: ${absentStudents.size}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(students, key = { it.id }) { student ->
                    val isPresent = student.id in presentStudentIds
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "QR: ${student.qrCode}",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "WhatsApp: ${student.parentWhatsapp}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }

                            if (isPresent) {
                                Text(
                                    text = strings.presentStatus,
                                    color = Color(0xFF2E7D32),
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                TextButton(
                                    onClick = {
                                        val msg = WhatsAppNotifier.buildAbsentMessage(
                                            language = language,
                                            absentTemplate = strings.absentMessageTemplate,
                                            qrCode = student.qrCode
                                        )
                                        WhatsAppNotifier.openWhatsAppChat(
                                            context = context,
                                            rawPhone = student.parentWhatsapp,
                                            message = msg
                                        )
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Send,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(text = strings.absentStatus)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Manual Attendance Selection Dialog
    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text(text = strings.manualAttendanceButton) },
            text = {
                if (students.isEmpty()) {
                    Text(text = strings.addStudent)
                } else {
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(students, key = { it.id }) { student ->
                            val alreadyPresent = student.id in presentStudentIds
                            OutlinedButton(
                                onClick = {
                                    flashedStudent = student
                                    onMarkPresent(student, true)
                                    statusBanner = "${student.qrCode} • ${strings.presentStatus}"
                                    showManualDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (alreadyPresent) {
                                        "${student.qrCode} (${strings.presentStatus})"
                                    } else {
                                        student.qrCode
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text("OK")
                }
            }
        )
    }
}
