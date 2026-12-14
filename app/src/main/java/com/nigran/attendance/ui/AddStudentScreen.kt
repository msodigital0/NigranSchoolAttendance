package com.nigran.attendance.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nigran.attendance.camera.FrontCameraQrScanner
import com.nigran.attendance.camera.IdCardCamera
import com.nigran.attendance.data.StudentEntity

private enum class ActiveCamera { NONE, QR, ID }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStudentScreen(
    strings: LocalizedStrings,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onBack: () -> Unit,
    existingStudents: List<StudentEntity>,
    onSaveStudent: (
        qrCode: String,
        idCardUri: String,
        name: String,
        fatherName: String,
        className: String,
        idNumber: String,
        parentWhatsapp: String
    ) -> Unit
) {
    var qrCode by remember { mutableStateOf("") }
    var idCardUri by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var fatherName by remember { mutableStateOf("") }
    var className by remember { mutableStateOf("") }
    var idNumber by remember { mutableStateOf("") }
    var parentWhatsapp by remember { mutableStateOf("") }
    var activeCamera by remember { mutableStateOf(ActiveCamera.NONE) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun openCamera(target: ActiveCamera) {
        if (!hasCameraPermission) {
            onRequestCameraPermission()
        } else {
            // ایک وقت میں صرف ایک کیمرہ
            activeCamera = if (activeCamera == target) ActiveCamera.NONE else target
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.addStudent,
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // ---------- 1. QR کوڈ ----------
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.qrSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (qrCode.isNotBlank()) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${strings.qrScanned}: $qrCode",
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { openCamera(ActiveCamera.QR) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (activeCamera == ActiveCamera.QR) {
                                strings.closeCamera
                            } else {
                                strings.scanQrCodeButton
                            }
                        )
                    }

                    if (activeCamera == ActiveCamera.QR && hasCameraPermission) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                        ) {
                            FrontCameraQrScanner(
                                isScanningEnabled = true,
                                onQrDetected = { scannedValue ->
                                    qrCode = scannedValue
                                    activeCamera = ActiveCamera.NONE
                                    errorMessage = null
                                }
                            )
                        }
                    }
                }
            }

            // ---------- 2. ID کارڈ ----------
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.idCardSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    if (activeCamera == ActiveCamera.ID && hasCameraPermission) {
                        IdCardCamera(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(340.dp),
                            captureLabel = strings.captureButton,
                            onCaptured = { uri: Uri ->
                                idCardUri = uri.toString()
                                activeCamera = ActiveCamera.NONE
                                errorMessage = null
                            }
                        )
                        OutlinedButton(
                            onClick = { activeCamera = ActiveCamera.NONE },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(strings.closeCamera)
                        }
                    } else {
                        val savedCard = idCardUri
                        if (savedCard != null) {
                            AsyncImage(
                                model = savedCard,
                                contentDescription = strings.idCardSectionTitle,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(190.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                        OutlinedButton(
                            onClick = { openCamera(ActiveCamera.ID) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Badge,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (savedCard != null) {
                                    strings.retakeButton
                                } else {
                                    strings.scanStudentIdCardButton
                                }
                            )
                        }
                    }
                }
            }

            // ---------- 3. طالبعلم کی تفصیل ----------
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = strings.detailsSectionTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.studentNameLabel) },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = fatherName,
                        onValueChange = {
                            fatherName = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.fatherNameLabel) },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = className,
                        onValueChange = {
                            className = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.classLabel) },
                        singleLine = true
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CLASS_PRESETS) { preset ->
                            FilterChip(
                                selected = classKey(className) == preset,
                                onClick = {
                                    className = preset
                                    errorMessage = null
                                },
                                label = { Text(preset) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = idNumber,
                        onValueChange = {
                            idNumber = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.idNumberLabel) },
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = parentWhatsapp,
                        onValueChange = {
                            parentWhatsapp = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(strings.parentWhatsappLabel) },
                        placeholder = { Text("03001234567") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true
                    )
                }
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            // ---------- محفوظ کریں ----------
            Button(
                onClick = {
                    val cleanQr = qrCode.trim()
                    val cleanName = name.trim()
                    val cleanFather = fatherName.trim()
                    val cleanClass = className.trim()
                    val cleanId = idNumber.trim()
                    val cleanPhone = parentWhatsapp.trim()
                    val card = idCardUri
                    when {
                        cleanQr.isEmpty() -> errorMessage = strings.qrRequired
                        existingStudents.any { it.qrCode.equals(cleanQr, ignoreCase = true) } ->
                            errorMessage = strings.qrDuplicate
                        card == null -> errorMessage = strings.idCardRequired
                        cleanName.isEmpty() -> errorMessage = strings.nameRequired
                        cleanFather.isEmpty() -> errorMessage = strings.fatherRequired
                        cleanClass.isEmpty() -> errorMessage = strings.classRequired
                        cleanId.isEmpty() -> errorMessage = strings.idNumberRequired
                        existingStudents.any { it.idNumber.equals(cleanId, ignoreCase = true) } ->
                            errorMessage = strings.idNumberDuplicate
                        cleanPhone.filter { it.isDigit() }.length < 10 ->
                            errorMessage = strings.phoneInvalid
                        else -> onSaveStudent(
                            cleanQr,
                            card,
                            cleanName,
                            cleanFather,
                            cleanClass,
                            cleanId,
                            cleanPhone
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.saveStudentButton,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
