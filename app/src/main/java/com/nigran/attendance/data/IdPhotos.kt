package com.nigran.attendance.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** ID کارڈ کی تصویریں صرف فون کی اندرونی اسٹوریج میں (HD) رکھی جاتی ہیں، Firebase پر نہیں جاتیں */
object IdPhotos {
    private fun dir(ctx: Context): File = File(ctx.filesDir, "idphotos").apply { mkdirs() }

    fun file(ctx: Context, studentId: String): File = File(dir(ctx), "${idKey(studentId)}.jpg")

    fun exists(ctx: Context, studentId: String): Boolean = file(ctx, studentId).exists()

    fun delete(ctx: Context, studentId: String) {
        file(ctx, studentId).delete()
    }

    fun count(ctx: Context): Int = dir(ctx).listFiles()?.size ?: 0

    /** تصویر کو HD (لمبی طرف 1600 پکسل، کوالٹی 90) میں محفوظ کرتا ہے */
    suspend fun saveFromUri(ctx: Context, uri: Uri, studentId: String): Boolean = withContext(Dispatchers.IO) {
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
            val maxSide = 1600
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            var bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return@withContext false
            val scale = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
            val m = Matrix()
            if (scale < 1f) m.postScale(scale, scale)
            if (rotation != 0) m.postRotate(rotation.toFloat())
            if (!m.isIdentity) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            FileOutputStream(file(ctx, studentId)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** تمام تصویروں کی بیک اپ زپ (cache/reports میں) */
    fun backupZip(ctx: Context): File {
        val out = File(File(ctx.cacheDir, "reports").apply { mkdirs() }, "nigran_idphotos_backup.zip")
        ZipOutputStream(FileOutputStream(out)).use { z ->
            dir(ctx).listFiles()?.forEach { f ->
                z.putNextEntry(ZipEntry(f.name))
                f.inputStream().use { it.copyTo(z) }
                z.closeEntry()
            }
        }
        return out
    }
}
