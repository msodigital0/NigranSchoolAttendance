package com.nigran.attendance.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nigran.attendance.R
import com.nigran.attendance.data.Prefs
import com.nigran.attendance.data.Repo
import kotlinx.coroutines.launch

@Composable
fun AuthFlow(lang: AppLanguage, onLang: (AppLanguage) -> Unit) {
    var screen by remember { mutableStateOf("chooser") }     // chooser | admin | teacher

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppLanguage.entries.forEach { l ->
                FilterChip(selected = lang == l, onClick = { onLang(l) }, label = { Text(l.label) })
            }
        }
        Image(
            painter = painterResource(id = R.drawable.nigran_logo),
            contentDescription = "Nigran",
            modifier = Modifier.height(130.dp),
            contentScale = ContentScale.Fit
        )

        when (screen) {
            "admin" -> AdminLogin(onBack = { screen = "chooser" })
            "teacher" -> TeacherLogin(onBack = { screen = "chooser" })
            else -> {
                Text(
                    tr("لاگ ان کی قسم منتخب کریں", "Choose how to log in"),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = { screen = "admin" },
                    modifier = Modifier.fillMaxWidth().height(58.dp)
                ) { Text("Admin log in", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                Button(
                    onClick = { screen = "teacher" },
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ColGreen)
                ) { Text("Teacher log in", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun AdminLogin(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Text("Admin log in", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text(
        tr("اپنے ادارے کی لائسنس کی (License Key) درج کریں", "Enter your school's License Key"),
        textAlign = TextAlign.Center
    )
    Field(key, { key = it.uppercase() }, tr("لائسنس کی", "License key"))
    if (error != null) Text(error ?: "", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
    Button(
        enabled = !busy,
        onClick = {
            error = null
            busy = true
            scope.launch {
                val e = Repo.adminLogin(ctx, key)
                busy = false
                if (e != null) error = e
            }
        },
        modifier = Modifier.fillMaxWidth().height(50.dp)
    ) {
        if (busy) CircularProgressIndicator(modifier = Modifier.size(22.dp)) else Text(tr("ایکٹیویٹ اور لاگ ان", "Activate & log in"))
    }
    TextButton(onClick = onBack) { Text(tr("واپس", "Back")) }
}

@Composable
private fun TeacherLogin(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var linked by remember { mutableStateOf(Prefs.linkedSchool(ctx).isNotEmpty()) }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Text("Teacher log in", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

    if (!linked) {
        Text(
            tr("پہلی بار: ایڈمن سے اسکول کوڈ لے کر درج کریں", "First time: enter the school code given by your admin"),
            textAlign = TextAlign.Center
        )
        Field(code, { code = it.uppercase() }, tr("اسکول کوڈ", "School code"))
        if (error != null) Text(error ?: "", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        Button(
            enabled = !busy,
            onClick = {
                error = null
                busy = true
                scope.launch {
                    val e = Repo.linkTeacherDevice(ctx, code)
                    busy = false
                    if (e != null) error = e else linked = true
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(22.dp)) else Text(tr("فون جوڑیں", "Link this phone"))
        }
    } else {
        Field(name, { name = it }, "Teacher name")
        Field(pass, { pass = it }, "Password", password = true)
        if (error != null) Text(error ?: "", color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
        Button(
            enabled = !busy,
            onClick = {
                error = null
                if (name.isBlank() || pass.isBlank()) {
                    error = trL(Prefs.lang(ctx), "نام اور پاس ورڈ درج کریں", "Enter name and password")
                    return@Button
                }
                busy = true
                scope.launch {
                    val e = Repo.teacherLogin(ctx, name, pass)
                    busy = false
                    if (e != null) error = e
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(22.dp)) else Text(tr("لاگ ان", "Log in"))
        }
        Text(
            tr("پاس ورڈ بھول جائیں تو ایڈمن سے نیا پاس ورڈ لیں۔", "Forgot the password? Ask your admin for a new one."),
            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center
        )
        TextButton(onClick = {
            Prefs.unlinkTeacherDevice(ctx)
            linked = false
            error = null
        }) { Text(tr("اسکول کوڈ بدلیں", "Change school code")) }
    }
    TextButton(onClick = onBack) { Text(tr("واپس", "Back")) }
}

/** لائسنس بلاک/ایکسپائر وغیرہ کی صورت میں مکمل اسکرین */
@Composable
fun LockScreen(reason: String) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(id = R.drawable.nigran_logo),
            contentDescription = "Nigran",
            modifier = Modifier.height(110.dp),
            contentScale = ContentScale.Fit
        )
        Text(
            text = Repo.lockMessage(reason),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            color = ColRed,
            modifier = Modifier.padding(vertical = 20.dp)
        )
        Button(
            enabled = !busy,
            onClick = {
                busy = true
                scope.launch {
                    Repo.recheck(ctx)
                    busy = false
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            if (busy) CircularProgressIndicator(modifier = Modifier.size(22.dp)) else Text(tr("دوبارہ جانچیں", "Check again"))
        }
        OutlinedButton(
            onClick = { Repo.logout(ctx) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        ) { Text(tr("لاگ آؤٹ", "Log out")) }
    }
}
