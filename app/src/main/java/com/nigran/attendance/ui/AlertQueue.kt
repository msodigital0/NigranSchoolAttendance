package com.nigran.attendance.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nigran.attendance.alerts.WhatsAppNotifier
import com.nigran.attendance.data.School

/** پیغام کے ٹیمپلیٹ؛ {name} {class} {date} {time} {school} جگہ بدلتے ہیں */
object Templates {
    fun default(kind: String, lang: AppLanguage): String = when (kind) {
        "present" -> trL(
            lang,
            "السلام علیکم! آپ کا بچہ {name} ({class}) آج {time} بجے {school} پہنچ گیا ہے۔",
            "Assalam o Alaikum! Your child {name} ({class}) arrived at {school} today at {time}."
        )
        "absent" -> trL(
            lang,
            "السلام علیکم! آپ کا بچہ {name} ({class}) آج {date} کو {school} سے غیر حاضر ہے۔",
            "Assalam o Alaikum! Your child {name} ({class}) is absent from {school} today ({date})."
        )
        "late" -> trL(
            lang,
            "السلام علیکم! آپ کا بچہ {name} ({class}) آج دیر سے ({time} بجے) {school} پہنچا ہے۔",
            "Assalam o Alaikum! Your child {name} ({class}) arrived late at {school} today ({time})."
        )
        else -> trL(
            lang,
            "السلام علیکم! آپ کا بچہ {name} ({class}) آج {date} کو رخصت پر ہے۔",
            "Assalam o Alaikum! Your child {name} ({class}) is on leave today ({date})."
        )
    }

    fun render(
        school: School, kind: String, lang: AppLanguage,
        name: String, cls: String, date: String, time: String
    ): String {
        val custom = when (kind) {
            "present" -> school.tplPresent
            "absent" -> school.tplAbsent
            "late" -> school.tplLate
            else -> school.tplLeave
        }
        val t = if (custom.isBlank()) default(kind, lang) else custom
        return t.replace("{name}", name)
            .replace("{class}", cls)
            .replace("{date}", date)
            .replace("{time}", time)
            .replace("{school}", school.name)
    }
}

data class AlertItem(
    val name: String,
    val phone: String,
    val message: String,
    val onSent: () -> Unit = {}
)

/** والدین کو واٹس ایپ اطلاعات ایک ایک کر کے بھیجنے کی قطار */
@Composable
fun AlertQueueDialog(items: List<AlertItem>, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var idx by remember { mutableIntStateOf(0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("والدین کو اطلاع", "Parent alerts")) },
        text = {
            if (items.isEmpty()) {
                Text(tr("بھیجنے کے لیے کوئی اطلاع نہیں", "Nothing to send"))
            } else if (idx >= items.size) {
                Text(tr("تمام اطلاعات مکمل ہو گئیں", "All alerts are done"))
            } else {
                val cur = items[idx]
                Column {
                    Text("${idx + 1} / ${items.size}", style = MaterialTheme.typography.labelLarge)
                    Text(cur.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text(cur.phone, style = MaterialTheme.typography.bodySmall)
                    Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text(cur.message, modifier = Modifier.padding(10.dp))
                    }
                }
            }
        },
        confirmButton = {
            if (idx < items.size) {
                TextButton(onClick = {
                    val cur = items[idx]
                    WhatsAppNotifier.open(ctx, cur.phone, cur.message)
                    cur.onSent()
                    idx++
                }) { Text(tr("واٹس ایپ کھولیں", "Open WhatsApp")) }
            } else {
                TextButton(onClick = onDismiss) { Text(tr("ٹھیک ہے", "OK")) }
            }
        },
        dismissButton = {
            if (idx < items.size) {
                Row {
                    TextButton(onClick = { idx++ }) { Text(tr("چھوڑیں", "Skip")) }
                    TextButton(onClick = onDismiss) { Text(tr("بند", "Close")) }
                }
            }
        }
    )
}
