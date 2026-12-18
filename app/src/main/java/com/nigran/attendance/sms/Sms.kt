package com.nigran.attendance.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat
import com.nigran.attendance.alerts.WhatsAppNotifier
import com.nigran.attendance.data.dateKeyOf
import com.nigran.attendance.data.hmOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object SmsSender {
    fun granted(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    private fun manager(ctx: Context): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) {
            ctx.getSystemService(SmsManager::class.java)
        } else {
            @Suppress("DEPRECATION")
            SmsManager.getDefault()
        }

    /** پس منظر میں SMS (ڈیفالٹ SMS والی SIM سے)؛ کامیاب ہو تو true */
    fun sendNow(ctx: Context, phone: String, text: String): Boolean {
        val digits = WhatsAppNotifier.normalizePhone(phone)
        if (digits.isEmpty()) return false
        return try {
            val sm = manager(ctx)
            val parts = sm.divideMessage(text)
            if (parts.size > 1) {
                sm.sendMultipartTextMessage("+$digits", null, parts, null, null)
            } else {
                sm.sendTextMessage("+$digits", null, text, null, null)
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}

data class SmsLog(val time: Long, val name: String, val phone: String, val ok: Boolean)

/** SMS کی قطار: ایک ایک کر کے آہستہ آہستہ بھیجتی ہے تاکہ فون بلاک نہ کرے */
object SmsQueue {
    private data class Item(val ctx: Context, val name: String, val phone: String, val text: String)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val channel = Channel<Item>(Channel.UNLIMITED)
    val log = MutableStateFlow<List<SmsLog>>(emptyList())
    val pending = MutableStateFlow(0)

    init {
        scope.launch {
            for (it in channel) {
                val ok = SmsSender.sendNow(it.ctx, it.phone, it.text)
                log.value = (listOf(SmsLog(System.currentTimeMillis(), it.name, it.phone, ok)) + log.value).take(60)
                pending.value = maxOf(0, pending.value - 1)
                delay(2000L)
            }
        }
    }

    fun enqueue(ctx: Context, name: String, phone: String, text: String) {
        pending.value = pending.value + 1
        channel.trySend(Item(ctx.applicationContext, name, phone, text))
    }

    fun describe(l: SmsLog): String = "${dateKeyOf(l.time)} ${hmOf(l.time)} • ${l.name} • ${if (l.ok) "✓" else "✗"}"
}
