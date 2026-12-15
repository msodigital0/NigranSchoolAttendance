package com.nigran.attendance.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.nigran.attendance.data.Notif
import com.nigran.attendance.data.School
import com.nigran.attendance.data.UserProfile
import com.nigran.attendance.voice.VoiceAnnouncer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

// ---------------- رنگ ----------------
val ColNavy = Color(0xFF1A3A8F)
val ColBlue = Color(0xFF2979FF)
val ColGreen = Color(0xFF22A559)
val ColOrange = Color(0xFFFB8C00)
val ColPurple = Color(0xFF7C4DFF)
val ColTeal = Color(0xFF26A8C4)
val ColRed = Color(0xFFD32F2F)
val ColGray = Color(0xFF607D8B)

// ---------------- مشترکہ حالتیں ----------------
data class CameraAccess(val granted: Boolean, val request: () -> Unit)

val LocalCamera = compositionLocalOf { CameraAccess(false) {} }
val LocalMe = compositionLocalOf { UserProfile() }
val LocalSchool = compositionLocalOf { School() }
val LocalNotifs = compositionLocalOf<List<Notif>> { emptyList() }
val LocalSetLang = staticCompositionLocalOf<(AppLanguage) -> Unit> { {} }
val LocalVoice = staticCompositionLocalOf<VoiceAnnouncer?> { null }

fun toast(ctx: Context, msg: String) {
    Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
}

// ---------------- اسکرین ڈھانچہ ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(
    title: String,
    scroll: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val nav = LocalNav.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { nav.pop() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = actions
            )
        }
    ) { pad ->
        val base = Modifier
            .fillMaxSize()
            .padding(pad)
            .padding(12.dp)
        Column(
            modifier = if (scroll) base.verticalScroll(rememberScrollState()) else base,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun SectionCard(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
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
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}

@Composable
fun Empty(text: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    password: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier,
        label = { Text(label) },
        singleLine = singleLine,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None
    )
}

@Composable
fun SearchBar(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text(tr("تلاش کریں", "Search")) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
    )
}

@Composable
fun Dd(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    display: @Composable (String) -> String = { it },
    modifier: Modifier = Modifier.fillMaxWidth()
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "$label: ${display(selected)}",
                modifier = Modifier.weight(1f),
                maxLines = 1
            )
            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(display(opt)) },
                    onClick = {
                        onSelect(opt)
                        open = false
                    }
                )
            }
        }
    }
}

@Composable
fun DateField(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    val ctx = LocalContext.current
    OutlinedButton(
        onClick = {
            val c = Calendar.getInstance()
            val p = value.split("-")
            if (p.size == 3) {
                c.set(p[0].toIntOrNull() ?: c.get(Calendar.YEAR), (p[1].toIntOrNull() ?: 1) - 1, p[2].toIntOrNull() ?: 1)
            }
            DatePickerDialog(
                ctx,
                { _, y, m, d -> onChange(String.format("%04d-%02d-%02d", y, m + 1, d)) },
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
            ).show()
        },
        modifier = modifier
    ) {
        Text("$label: ${value.ifBlank { "—" }}", maxLines = 1)
    }
}

@Composable
fun TimeField(label: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    val ctx = LocalContext.current
    OutlinedButton(
        onClick = {
            val p = value.split(":")
            val h = p.getOrNull(0)?.toIntOrNull() ?: 8
            val m = p.getOrNull(1)?.toIntOrNull() ?: 0
            TimePickerDialog(ctx, { _, hh, mm -> onChange(String.format("%02d:%02d", hh, mm)) }, h, m, true).show()
        },
        modifier = modifier
    ) {
        Text("$label: ${value.ifBlank { "—" }}", maxLines = 1)
    }
}

@Composable
fun ConfirmDialog(title: String, text: String, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = onYes) { Text(tr("جی ہاں", "Yes")) } },
        dismissButton = { TextButton(onClick = onNo) { Text(tr("نہیں", "No")) } }
    )
}

@Composable
fun Pill(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.15f)) {
        Text(
            text = text,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun attLabel(s: String): String = when (s) {
    "P" -> tr("حاضر", "Present")
    "L" -> tr("لیٹ", "Late")
    "A" -> tr("غیر حاضر", "Absent")
    "V" -> tr("رخصت", "Leave")
    else -> "—"
}

fun attColor(s: String): Color = when (s) {
    "P" -> ColGreen
    "L" -> ColOrange
    "A" -> ColRed
    "V" -> ColBlue
    else -> ColGray
}

@Composable
fun SpaceW(w: Int) {
    Spacer(modifier = Modifier.width(w.dp))
}

// ---------------- تصویر (Base64) ----------------

suspend fun uriToBase64(ctx: Context, uri: Uri, maxSide: Int = 800, quality: Int = 65): String =
    withContext(Dispatchers.IO) {
        try {
            val rotation = try {
                ctx.contentResolver.openInputStream(uri)?.use { s ->
                    when (android.media.ExifInterface(s).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) {
                        6 -> 90
                        3 -> 180
                        8 -> 270
                        else -> 0
                    }
                } ?: 0
            } catch (e: Exception) {
                0
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@withContext ""
            val scale = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
            val m = Matrix()
            if (scale < 1f) m.postScale(scale, scale)
            if (rotation != 0) m.postRotate(rotation.toFloat())
            if (!m.isIdentity) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            val out = java.io.ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            ""
        }
    }

@Composable
fun Base64Image(b64: String, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Fit) {
    val bmp = remember(b64) {
        try {
            val bytes = Base64.decode(b64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = null, modifier = modifier, contentScale = scale)
    }
}
