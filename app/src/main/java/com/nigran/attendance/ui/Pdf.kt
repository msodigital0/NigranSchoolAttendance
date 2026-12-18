package com.nigran.attendance.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.nigran.attendance.R
import java.io.File
import java.io.FileOutputStream

data class QrItem(val id: String, val l1: String, val l2: String, val l3: String)

object PdfKit {
    private const val W = 595
    private const val H = 842
    private const val M = 28f

    private fun face(ctx: Context): Typeface =
        ResourcesCompat.getFont(ctx, R.font.jameel_noori_nastaleeq) ?: Typeface.DEFAULT

    private fun outFile(ctx: Context, name: String): File {
        val dir = File(ctx.cacheDir, "reports")
        dir.mkdirs()
        return File(dir, name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
    }

    private fun paint(tf: Typeface, size: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = size
            color = Color.BLACK
            isFakeBoldText = bold
            textAlign = align
        }

    private fun fit(text: String, p: Paint, width: Float): String =
        TextUtils.ellipsize(text, TextPaint(p), width, TextUtils.TruncateAt.END).toString()

    /** جدول والی PDF (حاضری رپورٹ، ڈیٹ شیٹ، نتیجہ شیٹ وغیرہ) */
    fun table(
        ctx: Context, lang: AppLanguage, school: String, title: String, subtitle: String,
        headers: List<String>, weights: List<Float>, rows: List<List<String>>,
        footer: List<String>, fileName: String
    ): File {
        val rtl = lang == AppLanguage.URDU
        val hs = if (rtl) headers.reversed() else headers
        val ws = if (rtl) weights.reversed() else weights
        val usable = W - 2 * M
        val widths = ws.map { it / ws.sum() * usable }
        val tf = face(ctx)
        val center = paint(tf, 12f, false, Paint.Align.CENTER)
        val centerBold = paint(tf, 12f, true, Paint.Align.CENTER)
        val big = paint(tf, 18f, true, Paint.Align.CENTER)
        val mid = paint(tf, 14f, true, Paint.Align.CENTER)
        val small = paint(tf, 11f, false, Paint.Align.CENTER)
        val line = Paint().apply { color = Color.LTGRAY; strokeWidth = 0.8f }
        val grey = Paint().apply { color = Color.rgb(230, 236, 250) }
        val rowH = 30f

        val doc = PdfDocument()
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun headerRow() {
            val c = canvas!!
            c.drawRect(M, y, W - M, y + rowH, grey)
            var x = M
            hs.forEachIndexed { i, h ->
                c.drawText(fit(h, centerBold, widths[i] - 4f), x + widths[i] / 2, y + rowH * 0.68f, centerBold)
                x += widths[i]
            }
            y += rowH
        }

        fun startPage(first: Boolean) {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            canvas = page!!.canvas
            y = M
            if (first) {
                canvas!!.drawText(fit(school, big, usable), W / 2f, y + 18f, big)
                y += 34f
                canvas!!.drawText(fit(title, mid, usable), W / 2f, y + 14f, mid)
                y += 28f
                if (subtitle.isNotBlank()) {
                    canvas!!.drawText(fit(subtitle, small, usable), W / 2f, y + 10f, small)
                    y += 24f
                }
            }
            headerRow()
        }

        startPage(true)
        rows.forEach { r ->
            if (y + rowH > H - 50f) startPage(false)
            val cells = if (rtl) r.reversed() else r
            var x = M
            cells.forEachIndexed { i, cell ->
                canvas!!.drawText(fit(cell, center, widths[i] - 4f), x + widths[i] / 2, y + rowH * 0.68f, center)
                x += widths[i]
            }
            y += rowH
            canvas!!.drawLine(M, y, W - M, y, line)
        }
        y += 14f
        footer.forEach { f ->
            if (y + 24f > H - 30f) startPage(false)
            canvas!!.drawText(fit(f, small, usable), W / 2f, y + 12f, small)
            y += 24f
        }
        page?.let { doc.finishPage(it) }
        val file = outFile(ctx, fileName)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    /** سطروں والی PDF (رزلٹ کارڈ، رسید، انفرادی رپورٹ) */
    fun lines(
        ctx: Context, lang: AppLanguage, school: String, title: String,
        lines: List<String>, fileName: String
    ): File {
        val rtl = lang == AppLanguage.URDU
        val tf = face(ctx)
        val usable = W - 2 * M
        val big = paint(tf, 18f, true, Paint.Align.CENTER)
        val mid = paint(tf, 14f, true, Paint.Align.CENTER)
        val text = paint(tf, 13f, false, if (rtl) Paint.Align.RIGHT else Paint.Align.LEFT)
        val rule = Paint().apply { color = Color.LTGRAY; strokeWidth = 1f }
        val doc = PdfDocument()
        var pageNo = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var y = 0f

        fun startPage(first: Boolean) {
            page?.let { doc.finishPage(it) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            canvas = page!!.canvas
            y = M
            if (first) {
                canvas!!.drawText(fit(school, big, usable), W / 2f, y + 18f, big)
                y += 36f
                canvas!!.drawText(fit(title, mid, usable), W / 2f, y + 14f, mid)
                y += 30f
                canvas!!.drawLine(M, y, W - M, y, rule)
                y += 12f
            }
        }

        startPage(true)
        lines.forEach { l ->
            if (y + 30f > H - 40f) startPage(false)
            val x = if (rtl) W - M else M
            canvas!!.drawText(fit(l, text, usable), x, y + 20f, text)
            y += 30f
        }
        page?.let { doc.finishPage(it) }
        val file = outFile(ctx, fileName)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun hasArabic(s: String): Boolean =
        s.any { it.code in 0x0600..0x06FF || it.code in 0x0750..0x077F || it.code in 0xFB50..0xFDFF || it.code in 0xFE70..0xFEFF }

    private fun drawQr(c: Canvas, text: String, x: Float, y: Float, size: Float) {
        val hints = mapOf<EncodeHintType, Any>(
            EncodeHintType.MARGIN to 0,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        val bm = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 0, 0, hints)
        val n = bm.width
        val ms = size / n
        val p = Paint().apply { color = Color.BLACK; style = Paint.Style.FILL }
        for (yy in 0 until bm.height) {
            for (xx in 0 until n) {
                if (bm.get(xx, yy)) {
                    c.drawRect(x + xx * ms, y + yy * ms, x + (xx + 1) * ms + 0.4f, y + (yy + 1) * ms + 0.4f, p)
                }
            }
        }
    }

    /** A4 پر 20 QR (4 × 5)، ہر QR کے نیچے نام s/o ولدیت، کلاس اور ID نمبر */
    fun qrSheet(ctx: Context, items: List<QrItem>, fileName: String): File {
        val tfUrdu = face(ctx)
        val tfLatin = Typeface.DEFAULT
        val cols = 4
        val rows = 5
        val per = cols * rows
        val cellW = (W - 2 * M) / cols
        val cellH = (H - 2 * M) / rows
        val qrSize = 90f
        val dash = Paint().apply {
            color = Color.LTGRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
        }
        val doc = PdfDocument()
        val pages = maxOf(1, (items.size + per - 1) / per)
        for (pg in 0 until pages) {
            val page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pg + 1).create())
            val c = page.canvas
            for (k in 0 until per) {
                val idx = pg * per + k
                if (idx >= items.size) break
                val q = items[idx]
                val col = k % cols
                val row = k / cols
                val x0 = M + col * cellW
                val y0 = M + row * cellH
                c.drawRect(x0 + 2f, y0 + 2f, x0 + cellW - 2f, y0 + cellH - 2f, dash)
                drawQr(c, q.id, x0 + (cellW - qrSize) / 2f, y0 + 12f, qrSize)
                listOf(q.l1, q.l2, q.l3).forEachIndexed { i, t ->
                    val tp = paint(if (hasArabic(t)) tfUrdu else tfLatin, 9.5f, i == 0, Paint.Align.CENTER)
                    c.drawText(fit(t, tp, cellW - 10f), x0 + cellW / 2f, y0 + 12f + qrSize + 16f + i * 14f, tp)
                }
            }
            doc.finishPage(page)
        }
        val file = outFile(ctx, fileName)
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun csv(ctx: Context, fileName: String, content: String): File {
        val file = outFile(ctx, fileName)
        file.writeText("\uFEFF" + content, Charsets.UTF_8)
        return file
    }

    fun share(ctx: Context, file: File, mime: String = "application/pdf") {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** ڈاؤن لوڈ فولڈر میں محفوظ کرتا ہے اور پیغام لوٹاتا ہے */
    fun download(ctx: Context, file: File, mime: String = "application/pdf"): String {
        return if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Nigran")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                ctx.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                "Downloads/Nigran/${file.name}"
            } else {
                "Error"
            }
        } else {
            val dir = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir
            val target = File(dir, file.name)
            file.copyTo(target, overwrite = true)
            target.absolutePath
        }
    }
}

/** شیئر اور ڈاؤن لوڈ کے بٹن؛ فائل کلک پر بنتی ہے */
@Composable
fun PdfActions(mime: String = "application/pdf", make: () -> File) {
    val ctx = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            try {
                PdfKit.share(ctx, make(), mime)
            } catch (e: Exception) {
                toast(ctx, e.localizedMessage ?: "Error")
            }
        }) {
            Icon(Icons.Default.Share, contentDescription = null)
            SpaceW(6)
            Text(tr("شیئر", "Share"))
        }
        OutlinedButton(onClick = {
            try {
                toast(ctx, PdfKit.download(ctx, make(), mime))
            } catch (e: Exception) {
                toast(ctx, e.localizedMessage ?: "Error")
            }
        }) {
            Icon(Icons.Default.Download, contentDescription = null)
            SpaceW(6)
            Text(tr("ڈاؤن لوڈ", "Download"))
        }
    }
}
