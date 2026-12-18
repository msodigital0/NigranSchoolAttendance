package com.nigran.attendance.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.nigran.attendance.data.Repo
import com.nigran.attendance.data.Student

/** ID نمبر سے QR کا نمونہ (اسکرین پر) */
@Composable
fun QrPreview(text: String, dimension: Dp = 140.dp) {
    val matrix = remember(text) {
        try {
            if (text.isBlank()) null
            else QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, mapOf<EncodeHintType, Any>(EncodeHintType.MARGIN to 1))
        } catch (e: Exception) {
            null
        }
    }
    if (matrix != null) {
        Canvas(modifier = Modifier.size(dimension).background(Color.White)) {
            val n = matrix.width
            val ms = this.size.width / n
            for (y in 0 until matrix.height) {
                for (x in 0 until n) {
                    if (matrix.get(x, y)) {
                        drawRect(Color.Black, Offset(x * ms, y * ms), Size(ms + 0.5f, ms + 0.5f))
                    }
                }
            }
        }
    }
}

fun qrItemOf(s: Student): QrItem =
    QrItem(s.idNumber, "${s.name} s/o ${s.fatherName}", "Class ${s.className}", "Id no : ${s.idNumber}")

@Composable
fun QrCardsScreen() {
    val me = LocalMe.current
    val ctx = LocalContext.current
    val students by remember { Repo.students() }.collectAsState(initial = emptyList())
    var scope by remember { mutableStateOf("new") }
    var cls by remember { mutableStateOf("") }

    val visible = students.filter { it.status == "active" }.visibleTo(me)
    val classes = distinctClasses(visible)
    val list = visible
        .filter {
            when (scope) {
                "new" -> !it.qrPrinted
                "class" -> cls.isNotBlank() && classKey(it.className) == classKey(cls)
                else -> true
            }
        }
        .sortedWith(Comparator { a, b ->
            val c = compareClassNames(a.className, b.className)
            if (c != 0) c else a.name.compareTo(b.name, true)
        })
    val pages = (list.size + 19) / 20

    Screen(tr("QR کارڈز بنائیں", "Generate QR cards"), scroll = true) {
        SectionCard(tr("کن طلبہ کے QR بنانے ہیں", "Whose QR codes")) {
            Dd(
                label = tr("انتخاب", "Scope"),
                options = listOf("new", "class", "all"),
                selected = scope,
                onSelect = { scope = it },
                display = {
                    when (it) {
                        "new" -> tr("نئے طلبہ (جن کے QR ابھی نہیں چھپے)", "New students (not printed yet)")
                        "class" -> tr("ایک کلاس", "One class")
                        else -> tr("تمام طلبہ", "All students")
                    }
                }
            )
            if (scope == "class") {
                Dd(tr("کلاس", "Class"), classes, cls, { cls = it })
            }
            Text(
                "${tr("طلبہ", "Students")}: ${list.size}  •  ${tr("A4 صفحے", "A4 pages")}: $pages  (${tr("20 فی صفحہ", "20 per page")})",
                fontWeight = FontWeight.Bold
            )
            Text(
                tr("ہر QR میں طالبعلم کا ID نمبر ہے، اور نیچے نام، کلاس اور ID نمبر لکھا آتا ہے۔",
                    "Each QR contains the student's ID number, with name, class and ID printed below it."),
                style = MaterialTheme.typography.bodySmall
            )
        }

        if (list.isEmpty()) {
            Empty(tr("کوئی طالبعلم منتخب نہیں", "No students selected"))
        } else {
            PdfActions {
                PdfKit.qrSheet(ctx, list.map { qrItemOf(it) }, "qr_cards_${scope}_${System.currentTimeMillis() / 1000}.pdf")
            }
            if (scope != "new") {
                Text(tr("نمونہ:", "Preview:"), fontWeight = FontWeight.SemiBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                QrPreview(list.first().idNumber, 110.dp)
                Text(
                    "${list.first().name} s/o ${list.first().fatherName}\nClass ${list.first().className}\nId no : ${list.first().idNumber}"
                )
            }
            OutlinedButton(
                onClick = {
                    list.forEach { Repo.patch("students", it.id, mapOf("qrPrinted" to true)) }
                    Repo.audit("qr_printed", "${list.size}")
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(tr("ان سب پر 'QR چھپ چکا' کا نشان لگائیں", "Mark all of these as printed")) }
        }
    }
}
