package com.nigran.attendance.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nigran.attendance.alerts.WhatsAppNotifier
import com.nigran.attendance.camera.FrontCameraQrScanner
import com.nigran.attendance.data.AttendanceEntity
import com.nigran.attendance.data.AttendanceScheduleEntity
import com.nigran.attendance.data.StudentEntity
import kotlinx.coroutines.delay

/** ایک کلاس کی حاضری۔ students میں صرف اسی کلاس کے طلبہ آتے ہیں۔ */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    language: AppLanguage,
    strings: LocalizedStrings,
    classTitle: String,
    hasCameraPermission: Boolean,
    students: List<StudentEntity>,
    todayRecords: List<AttendanceEntity>,
    schedule: AttendanceScheduleEntity,
    isClosed: Boolean,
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
    var showEndConfirm by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val classIds = remember(students) { students.map { it.id }.toSet() }
    val presentStudentIds = remember(todayRecords, classIds) {
        todayRecords
            .filter { it.status == "PRESENT" && it.studentId in classIds }
            .map { it.studentId }
            .toSet()
    }
    val absentStudents = remember(students, presentStudentIds) {
        students.filter { it.id !in presentStudentIds }
    }

    // وقت کے خانے: ٹائپنگ رکنے کے 0.7 سیکنڈ بعد محفوظ
    LaunchedEffect(startTimeText, endTimeText) {
        if (startTimeText != schedule.startingTimeText || endTimeText != schedule.endingTimeText) {
            delay(700L)
            onUpdateSchedule(startTimeText, endTimeText)
        }
    }

    // ID کارڈ ٹھیک 2 سیکنڈ اسکرین پر
    LaunchedEffect(flashedStudent) {
        if (flashedStudent != null) {
            delay(2000L)
            flashedStudent = null
        }
    }

    // وقت ہمیشہ بائیں سے دائیں (09:00 AM) دکھے، چاہے اسکرین اردو ہو
    val timeTextStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = displayClassName(classTitle, strings.classWord),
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
            // 1. حاضری کا وقت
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
                            onValueChange = { startTimeText = it },
                            modifier = Modifier.weight(1f),
                            label = { Text(strings.startingTimeLabel) },
                            textStyle = timeTextStyle,
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = endTimeText,
                            onValueChange = { endTimeText = it },
                            modifier = Modifier.weight(1f),
                            label = { Text(strings.endingTimeLabel) },
                            textStyle = timeTextStyle,
                            singleLine = true
                        )
                    }
                }
            }

            // 2. فرنٹ کیمرہ QR اسکینر + 2 سیکنڈ ID کارڈ
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp),
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (hasCameraPermission && !isClosed) {
                        FrontCameraQrScanner(
                            isScanningEnabled = flashedStudent == null,
                            onQrDetected = { scannedQr ->
                                val matched = students.firstOrNull {
                                    it.qrCode.equals(scannedQr.trim(), ignoreCase = true)
                                }
                                if (matched != null) {
                                    flashedStudent = matched
                                    onMarkPresent(matched, false)
                                    statusBanner = "${matched.name} • ${strings.presentStatus}"
                                } else {
                                    statusBanner = "${strings.qrNotInClass}: $scannedQr"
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
                            Text(strings.cameraNeeded)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = onRequestCameraPermission) {
                                Text(strings.allowCamera)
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
                                        contentDescription = activeCardStudent.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(150.dp),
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
                                        text = "${activeCardStudent.name} — ${strings.spokenPresentWord}",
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

            // 3. مینول حاضری اور حاضری ختم
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { showManualDialog = true },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Icon(imageVector = Icons.Default.HowToReg, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.manualAttendanceButton,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = { showEndConfirm = true },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text(
                        text = strings.endAttendanceButton,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4. خلاصہ اور طلبہ کی فہرست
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
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = student.name,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = student.fatherName,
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = strings.absentStatus,
                                        color = MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold
                                    )
                                    IconButton(
                                        onClick = {
                                            val msg = WhatsAppNotifier.buildAbsentMessage(
                                                language = language,
                                                absentTemplate = strings.absentMessageTemplate,
                                                studentName = student.name
                                            )
                                            WhatsAppNotifier.openWhatsAppChat(
                                                context = context,
                                                rawPhone = student.parentWhatsapp,
                                                message = msg
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = strings.sendWhatsappButton,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // حاضری ختم کرنے کی تصدیق
    if (showEndConfirm) {
        AlertDialog(
            onDismissRequest = { showEndConfirm = false },
            title = { Text(strings.confirmEndTitle) },
            text = { Text("${strings.confirmEndBody} (${strings.absentStatus}: ${absentStudents.size})") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEndConfirm = false
                        onEndAttendanceEarly(absentStudents)
                        statusBanner = "${strings.absentStatus}: ${absentStudents.size}"
                    }
                ) { Text(strings.yes) }
            },
            dismissButton = {
                TextButton(onClick = { showEndConfirm = false }) { Text(strings.no) }
            }
        )
    }

    // مینول حاضری ڈائیلاگ
    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text(text = strings.manualAttendanceButton) },
            text = {
                if (students.isEmpty()) {
                    Text(text = strings.noStudents)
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
                                    statusBanner = "${student.name} • ${strings.presentStatus}"
                                    showManualDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (alreadyPresent) {
                                        "${student.name} (${strings.presentStatus})"
                                    } else {
                                        student.name
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text(strings.ok)
                }
            }
        )
    }
}
