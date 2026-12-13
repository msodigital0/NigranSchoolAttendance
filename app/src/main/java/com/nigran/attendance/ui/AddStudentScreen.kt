package com.nigran.attendance.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.nigran.attendance.camera.FrontCameraQrScanner

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStudentScreen(
    strings: LocalizedStrings,
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onBack: () -> Unit,
    onSaveStudent: (qrCode: String, idCardUri: String, parentWhatsapp: String) -> Unit
) {
    var qrCode by remember { mutableStateOf("") }
    var idCardUri by remember { mutableStateOf<Uri?>(null) }
    var parentWhatsapp by remember { mutableStateOf("") }
    var showQrCamera by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            idCardUri = uri
            errorMessage = null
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
            // QR Code Input + Scan Button
            OutlinedTextField(
                value = qrCode,
                onValueChange = {
                    qrCode = it
                    errorMessage = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("QR Code") },
                singleLine = true
            )

            OutlinedButton(
                onClick = {
                    if (!hasCameraPermission) {
                        onRequestCameraPermission()
                    } else {
                        showQrCamera = !showQrCamera
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.QrCodeScanner,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (showQrCamera) "Close QR Camera" else strings.scanQrCodeButton
                )
            }

            if (showQrCamera && hasCameraPermission) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    FrontCameraQrScanner(
                        isScanningEnabled = true,
                        onQrDetected = { scannedValue ->
                            qrCode = scannedValue
                            showQrCamera = false
                            errorMessage = null
                        }
                    )
                }
            }

            // Student ID Card Image Picker + Preview
            OutlinedButton(
                onClick = { imagePickerLauncher.launch("image/*") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Default.Badge,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = strings.scanStudentIdCardButton)
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                )
            ) {
                if (idCardUri != null) {
                    AsyncImage(
                        model = idCardUri,
                        contentDescription = strings.scanStudentIdCardButton,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.scanStudentIdCardButton,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }

            // Parent / Guardian WhatsApp Number
            OutlinedTextField(
                value = parentWhatsapp,
                onValueChange = {
                    parentWhatsapp = it
                    errorMessage = null
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(strings.parentWhatsappLabel) },
                placeholder = { Text("923001234567") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true
            )

            if (errorMessage != null) {
                Text(
                    text = errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Save Student Button
            Button(
                onClick = {
                    val cleanQr = qrCode.trim()
                    val cleanPhone = parentWhatsapp.trim()
                    when {
                        cleanQr.isEmpty() -> {
                            errorMessage = "QR Code / qr code is required"
                        }
                        cleanPhone.filter { it.isDigit() }.length < 7 -> {
                            errorMessage = strings.parentWhatsappLabel
                        }
                        else -> {
                            onSaveStudent(
                                cleanQr,
                                idCardUri?.toString() ?: "",
                                cleanPhone
                            )
                        }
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${strings.appName} • Room Local Storage",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
