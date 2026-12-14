package com.nigran.attendance

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.nigran.attendance.alerts.WhatsAppNotifier
import com.nigran.attendance.data.AttendanceEntity
import com.nigran.attendance.data.AttendanceScheduleEntity
import com.nigran.attendance.data.NigranDatabase
import com.nigran.attendance.data.StudentEntity
import com.nigran.attendance.ui.AddStudentScreen
import com.nigran.attendance.ui.AppLanguage
import com.nigran.attendance.ui.AttendanceScreen
import com.nigran.attendance.ui.ClassListScreen
import com.nigran.attendance.ui.groupStudentsByClass
import com.nigran.attendance.ui.stringsFor
import com.nigran.attendance.voice.VoiceAnnouncer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class NigranRoute {
    HOME,
    ADD_STUDENT,
    CLASS_LIST,
    CLASS_ATTENDANCE
}

private fun currentDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

/**
 * گیلری وغیرہ (content://) سے آئی تصویر کو ایپ کی اپنی اسٹوریج میں کاپی کرتا ہے۔
 * کیمرے سے لی گئی تصویر پہلے ہی ایپ کی اسٹوریج میں ہوتی ہے، اسے دوبارہ کاپی نہیں کرتا۔
 */
private suspend fun keepIdCardInInternalStorage(context: Context, uriString: String): String =
    withContext(Dispatchers.IO) {
        if (uriString.isBlank()) return@withContext ""
        val source = Uri.parse(uriString)
        if (source.scheme != "content") return@withContext uriString
        try {
            val dir = File(context.filesDir, "id_cards").apply { mkdirs() }
            val target = File(dir, "id_${System.currentTimeMillis()}.jpg")
            val copied = context.contentResolver.openInputStream(source)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
                true
            } ?: false
            if (copied) Uri.fromFile(target).toString() else uriString
        } catch (_: Exception) {
            uriString
        }
    }

class MainActivity : ComponentActivity() {

    private lateinit var voiceAnnouncer: VoiceAnnouncer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voiceAnnouncer = VoiceAnnouncer(this)

        setContent {
            NigranAppRoot(voiceAnnouncer = voiceAnnouncer)
        }
    }

    override fun onDestroy() {
        voiceAnnouncer.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun NigranAppRoot(voiceAnnouncer: VoiceAnnouncer) {
    val context = LocalContext.current
    val db = remember { NigranDatabase.getInstance(context) }
    val dao = remember { db.nigranDao() }
    val scope = rememberCoroutineScope()

    var language by remember { mutableStateOf(AppLanguage.URDU) }
    var currentRoute by remember { mutableStateOf(NigranRoute.HOME) }
    var selectedClassKey by remember { mutableStateOf<String?>(null) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val requestCameraPermission = {
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val strings = remember(language) { stringsFor(language) }

    // تاریخ ہر منٹ چیک: ایپ کھلی رہے تو اگلے دن نئی حاضری شروع ہو
    var todayKey by remember { mutableStateOf(currentDateKey()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            val key = currentDateKey()
            if (key != todayKey) todayKey = key
        }
    }

    val students by dao.observeStudents().collectAsState(initial = emptyList())
    val todayFlow = remember(todayKey) { dao.observeAttendanceForDate(todayKey) }
    val todayRecords by todayFlow.collectAsState(initial = emptyList())
    val schedule by dao.observeSchedule().collectAsState(initial = AttendanceScheduleEntity())

    val activeSchedule = schedule ?: AttendanceScheduleEntity()
    val classGroups = remember(students) { groupStudentsByClass(students) }
    val presentTodayIds = remember(todayRecords) {
        todayRecords.filter { it.status == "PRESENT" }.map { it.studentId }.toSet()
    }

    val layoutDirection = if (language == AppLanguage.URDU) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    // سسٹم بیک بٹن: ایک قدم پیچھے
    BackHandler(enabled = currentRoute != NigranRoute.HOME) {
        currentRoute = when (currentRoute) {
            NigranRoute.CLASS_ATTENDANCE -> NigranRoute.CLASS_LIST
            else -> NigranRoute.HOME
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme {
            when (currentRoute) {
                NigranRoute.HOME -> {
                    HomeScreen(
                        language = language,
                        onSelectLanguage = { language = it },
                        strings = strings,
                        studentCount = students.size,
                        presentCount = presentTodayIds.size,
                        onStartAttendance = {
                            if (!hasCameraPermission) {
                                requestCameraPermission()
                            }
                            currentRoute = NigranRoute.CLASS_LIST
                        },
                        onOpenAddStudent = {
                            currentRoute = NigranRoute.ADD_STUDENT
                        }
                    )
                }

                NigranRoute.ADD_STUDENT -> {
                    AddStudentScreen(
                        strings = strings,
                        hasCameraPermission = hasCameraPermission,
                        onRequestCameraPermission = requestCameraPermission,
                        onBack = { currentRoute = NigranRoute.HOME },
                        existingStudents = students,
                        onSaveStudent = { qrCode, idCardUri, name, fatherName, className, idNumber, parentWhatsapp ->
                            scope.launch {
                                val storedUri = keepIdCardInInternalStorage(context, idCardUri)
                                dao.insertStudent(
                                    StudentEntity(
                                        qrCode = qrCode,
                                        idCardImageUri = storedUri,
                                        name = name,
                                        fatherName = fatherName,
                                        className = className,
                                        idNumber = idNumber,
                                        parentWhatsapp = parentWhatsapp
                                    )
                                )
                                currentRoute = NigranRoute.HOME
                            }
                        }
                    )
                }

                NigranRoute.CLASS_LIST -> {
                    ClassListScreen(
                        strings = strings,
                        classGroups = classGroups,
                        presentStudentIds = presentTodayIds,
                        onSelectClass = { key ->
                            selectedClassKey = key
                            currentRoute = NigranRoute.CLASS_ATTENDANCE
                        },
                        onBack = { currentRoute = NigranRoute.HOME }
                    )
                }

                NigranRoute.CLASS_ATTENDANCE -> {
                    val group = classGroups.firstOrNull { it.key == selectedClassKey }
                    if (group == null) {
                        ClassListScreen(
                            strings = strings,
                            classGroups = classGroups,
                            presentStudentIds = presentTodayIds,
                            onSelectClass = { key ->
                                selectedClassKey = key
                                currentRoute = NigranRoute.CLASS_ATTENDANCE
                            },
                            onBack = { currentRoute = NigranRoute.HOME }
                        )
                    } else {
                        val classIds = group.students.map { it.id }.toSet()
                        // اس کلاس کی حاضری آج ختم ہو چکی ہو تو کیمرہ بند
                        val closedToday = todayRecords.any {
                            it.status == "ABSENT" && it.studentId in classIds
                        }

                        AttendanceScreen(
                            language = language,
                            strings = strings,
                            classTitle = group.displayName,
                            hasCameraPermission = hasCameraPermission,
                            students = group.students,
                            todayRecords = todayRecords,
                            schedule = activeSchedule,
                            isClosed = closedToday,
                            onRequestCameraPermission = requestCameraPermission,
                            onUpdateSchedule = { startTime, endTime ->
                                scope.launch {
                                    dao.saveSchedule(
                                        activeSchedule.copy(
                                            startingTimeText = startTime,
                                            endingTimeText = endTime
                                        )
                                    )
                                }
                            },
                            onMarkPresent = { student, isManual ->
                                scope.launch {
                                    val existing = dao.getAttendanceForStudentOnDate(todayKey, student.id)
                                    // پہلے سے حاضر ہو تو دوبارہ آواز/ریکارڈ نہیں
                                    if (existing == null || existing.status != "PRESENT") {
                                        dao.insertAttendance(
                                            AttendanceEntity(
                                                id = existing?.id ?: 0,
                                                dateKey = todayKey,
                                                studentId = student.id,
                                                qrCode = student.qrCode,
                                                timestampMillis = System.currentTimeMillis(),
                                                status = "PRESENT",
                                                isManual = isManual,
                                                whatsappNotified = false
                                            )
                                        )
                                        voiceAnnouncer.announceAttendance(
                                            language = language,
                                            wordToSpeak = strings.spokenPresentWord
                                        )
                                    }
                                }
                            },
                            onEndAttendanceEarly = { absentStudents ->
                                scope.launch {
                                    val now = System.currentTimeMillis()
                                    for (absent in absentStudents) {
                                        val existing = dao.getAttendanceForStudentOnDate(todayKey, absent.id)
                                        if (existing == null) {
                                            dao.insertAttendance(
                                                AttendanceEntity(
                                                    dateKey = todayKey,
                                                    studentId = absent.id,
                                                    qrCode = absent.qrCode,
                                                    timestampMillis = now,
                                                    status = "ABSENT",
                                                    isManual = false,
                                                    whatsappNotified = false
                                                )
                                            )
                                        }
                                    }
                                    // واٹس ایپ ایک وقت میں ایک ہی چیٹ کھولتا ہے؛
                                    // باقی غیر حاضر طلبہ کو فہرست کے بھیجنے والے بٹن سے اطلاع بھیجیں۔
                                    val firstAbsent = absentStudents.firstOrNull()
                                    if (firstAbsent != null) {
                                        val alertText = WhatsAppNotifier.buildAbsentMessage(
                                            language = language,
                                            absentTemplate = strings.absentMessageTemplate,
                                            studentName = firstAbsent.name
                                        )
                                        WhatsAppNotifier.openWhatsAppChat(
                                            context = context,
                                            rawPhone = firstAbsent.parentWhatsapp,
                                            message = alertText
                                        )
                                    }
                                }
                            },
                            onBack = { currentRoute = NigranRoute.CLASS_LIST }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    language: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    strings: com.nigran.attendance.ui.LocalizedStrings,
    studentCount: Int,
    presentCount: Int,
    onStartAttendance: () -> Unit,
    onOpenAddStudent: () -> Unit
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = strings.appName,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold
            )

            // زبان: اردو / English
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.label) }
                    )
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = studentCount.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.totalStudents,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = presentCount.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.presentStatus,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // طالبعلم کا اندراج
            Button(
                onClick = onOpenAddStudent,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PersonAdd,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = strings.addStudent,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            // حاضری شروع کریں
            OutlinedButton(
                onClick = onStartAttendance,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = strings.startAttendance,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
