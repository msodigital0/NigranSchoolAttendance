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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nigran.attendance.R
import com.nigran.attendance.data.Repo
import kotlinx.coroutines.launch

@Composable
fun AuthFlow(lang: AppLanguage, onLang: (AppLanguage) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var register by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var pass2 by remember { mutableStateOf("") }
    var schoolName by remember { mutableStateOf("") }
    var adminName by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
        Text(
            text = if (register) tr("نئے اسکول کی رجسٹریشن", "Register a new school") else tr("لاگ ان", "Login"),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        if (register) {
            Field(schoolName, { schoolName = it }, tr("اسکول/مدرسے کا نام", "School / Madrasa name"))
            Field(adminName, { adminName = it }, tr("ایڈمن کا نام", "Admin name"))
        }
        Field(email, { email = it }, tr("ای میل", "Email"), keyboard = KeyboardType.Email)
        Field(pass, { pass = it }, tr("پاس ورڈ", "Password"), password = true)
        if (register) {
            Field(pass2, { pass2 = it }, tr("پاس ورڈ دوبارہ", "Confirm password"), password = true)
        }

        if (error != null) {
            Text(error ?: "", color = MaterialTheme.colorScheme.error)
        }
        if (info != null) {
            Text(info ?: "", color = MaterialTheme.colorScheme.primary)
        }

        Button(
            enabled = !busy,
            onClick = {
                error = null
                info = null
                if (email.isBlank() || pass.isBlank()) {
                    error = trL(lang, "ای میل اور پاس ورڈ درج کریں", "Enter email and password")
                    return@Button
                }
                if (register) {
                    if (schoolName.isBlank() || adminName.isBlank()) {
                        error = trL(lang, "اسکول اور ایڈمن کا نام درج کریں", "Enter school and admin name")
                        return@Button
                    }
                    if (pass.length < 6) {
                        error = trL(lang, "پاس ورڈ کم از کم 6 حرف", "Password must be at least 6 characters")
                        return@Button
                    }
                    if (pass != pass2) {
                        error = trL(lang, "پاس ورڈ میل نہیں کھاتے", "Passwords do not match")
                        return@Button
                    }
                }
                scope.launch {
                    busy = true
                    val err = if (register) {
                        Repo.registerSchool(schoolName, adminName, email, pass)
                    } else {
                        Repo.login(email, pass)
                    }
                    busy = false
                    if (err != null) error = err
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            if (busy) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp))
            } else {
                Text(if (register) tr("اسکول رجسٹر کریں", "Register school") else tr("لاگ ان", "Login"))
            }
        }

        if (!register) {
            TextButton(onClick = {
                error = null
                info = null
                if (email.isBlank()) {
                    error = trL(lang, "پہلے ای میل درج کریں", "Enter your email first")
                } else {
                    scope.launch {
                        val err = Repo.resetPassword(email)
                        if (err != null) error = err
                        else info = trL(lang, "پاس ورڈ ری سیٹ کا ای میل بھیج دیا گیا", "Password reset email sent")
                    }
                }
            }) { Text(tr("پاس ورڈ بھول گئے؟", "Forgot password?")) }
        }

        TextButton(onClick = {
            register = !register
            error = null
            info = null
        }) {
            Text(
                if (register) tr("پہلے سے اکاؤنٹ ہے؟ لاگ ان", "Already have an account? Login")
                else tr("نیا اسکول رجسٹر کریں (ایڈمن)", "Register a new school (admin)")
            )
        }
    }
}
