package com.nigran.attendance.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.firestore.FirebaseFirestore
import com.nigran.attendance.MainActivity
import com.nigran.attendance.data.Notif
import com.nigran.attendance.data.Prefs
import kotlinx.coroutines.tasks.await

object Notifier {
    const val CHANNEL = "nigran_alerts"

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Nigran", NotificationManager.IMPORTANCE_DEFAULT)
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    fun post(ctx: Context, id: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(ctx)
        val intent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(ctx, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        try {
            NotificationManagerCompat.from(ctx).notify(id, n)
        } catch (e: SecurityException) {
        }
    }

    /** نئی اطلاعات (آخری دیکھنے کے وقت کے بعد، جو اس صارف نے نہیں بھیجیں اور نہ پڑھیں) */
    fun fresh(list: List<Notif>, uid: String, since: Long): List<Notif> =
        list.filter { it.createdAt > since && it.by != uid && uid !in it.readBy }
            .sortedBy { it.createdAt }
}

/** ہر 15 منٹ میں Firestore سے نئی اطلاعات دیکھ کر فون پر دکھاتا ہے */
class NotificationWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val uid = Prefs.uid(ctx)
        val sid = Prefs.schoolId(ctx)
        val role = Prefs.role(ctx)
        if (uid.isEmpty() || sid.isEmpty()) return Result.success()
        return try {
            val tokens = listOf("all", "role:$role", "uid:$uid")
            val snap = FirebaseFirestore.getInstance()
                .collection("schools").document(sid).collection("notifications")
                .whereArrayContainsAny("audience", tokens)
                .get().await()
            val list = snap.documents.mapNotNull { it.toObject(Notif::class.java) }
            val since = Prefs.lastNotif(ctx)
            val fresh = Notifier.fresh(list, uid, since)
            fresh.forEach { Notifier.post(ctx, it.createdAt.toInt(), it.title, it.body) }
            val newest = list.maxOfOrNull { it.createdAt } ?: since
            if (newest > since) Prefs.setLastNotif(ctx, newest)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
