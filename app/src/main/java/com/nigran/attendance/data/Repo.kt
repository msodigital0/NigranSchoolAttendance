package com.nigran.attendance.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.nigran.attendance.ui.trL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed class Gate {
    data object Loading : Gate()
    data object LoggedOut : Gate()
    data class Locked(val reason: String) : Gate()   // blocked | expired | device | offline | auth
    data object Ok : Gate()
}

object Repo {
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var appCtx: Context? = null

    val errors = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val me = MutableStateFlow<UserProfile?>(null)
    val school = MutableStateFlow(School())
    val license = MutableStateFlow<License?>(null)
    val gate = MutableStateFlow<Gate>(Gate.Loading)

    private var schoolReg: ListenerRegistration? = null
    private var licReg: ListenerRegistration? = null
    private var gotServer = false
    private var watchdog: Job? = null

    val schoolId: String get() = me.value?.schoolId ?: ""
    val isAdmin: Boolean get() = me.value?.role == "admin"

    fun col(name: String): CollectionReference =
        db.collection("schools").document(schoolId).collection(name)

    fun newId(name: String): String = col(name).document().id

    private fun fail(e: Exception) {
        if (gate.value == Gate.Ok) errors.tryEmit(e.localizedMessage ?: "Error")
    }

    private fun m(ur: String, en: String): String {
        val c = appCtx ?: return ur
        return trL(Prefs.lang(c), ur, en)
    }

    // ---------------- سننا (listeners) ----------------

    fun <T : Any> listen(q: Query, c: Class<T>): Flow<List<T>> = callbackFlow {
        val reg = q.addSnapshotListener { snap, e ->
            if (e != null) {
                if (gate.value == Gate.Ok) errors.tryEmit(e.localizedMessage ?: "Error")
                return@addSnapshotListener
            }
            if (snap != null) {
                trySend(snap.documents.mapNotNull { it.toObject(c) })
            }
        }
        awaitClose { reg.remove() }
    }

    fun students() = listen(col("students"), Student::class.java)
    fun attendanceOn(date: String) = listen(col("attendance").whereEqualTo("date", date), Attendance::class.java)
    fun attendanceBetween(from: String, to: String) = listen(
        col("attendance").whereGreaterThanOrEqualTo("date", from).whereLessThanOrEqualTo("date", to),
        Attendance::class.java
    )
    fun closuresOn(date: String) = listen(col("closures").whereEqualTo("date", date), Closure::class.java)
    fun staffAttOn(date: String) = listen(col("staffAttendance").whereEqualTo("date", date), StaffAtt::class.java)
    fun staffAttBetween(from: String, to: String) = listen(
        col("staffAttendance").whereGreaterThanOrEqualTo("date", from).whereLessThanOrEqualTo("date", to),
        StaffAtt::class.java
    )
    fun holidays() = listen(col("holidays"), Holiday::class.java)
    fun exams() = listen(col("exams"), Exam::class.java)
    fun marksOf(examId: String) = listen(col("marks").whereEqualTo("examId", examId), Mark::class.java)
    fun complaints(): Flow<List<Complaint>> {
        val u = me.value
        return if (u != null && u.role == "admin") {
            listen(col("complaints"), Complaint::class.java)
        } else {
            listen(col("complaints").whereEqualTo("createdBy", u?.uid ?: "-"), Complaint::class.java)
        }
    }
    fun notices() = listen(col("notices"), Notice::class.java)
    fun feeStructures() = listen(col("feeStructures"), FeeStructure::class.java)
    fun vouchers() = listen(col("vouchers"), Voucher::class.java)
    fun audit() = listen(col("audit"), AuditEntry::class.java)
    fun teachers() = listen(col("teachers"), TeacherDoc::class.java)
    fun notifications(): Flow<List<Notif>> {
        val u = me.value
        val tokens = listOf("all", "role:${u?.role ?: ""}", "uid:${u?.uid ?: ""}")
        return listen(col("notifications").whereArrayContainsAny("audience", tokens), Notif::class.java)
    }

    // ---------------- لکھنا (آف لائن میں بھی فوراً چلتا ہے) ----------------

    fun <T : Any> put(collection: String, id: String, obj: T) {
        col(collection).document(id).set(obj).addOnFailureListener { fail(it) }
    }

    fun patch(collection: String, id: String, fields: Map<String, Any?>) {
        col(collection).document(id).update(fields).addOnFailureListener { fail(it) }
    }

    fun remove(collection: String, id: String) {
        col(collection).document(id).delete().addOnFailureListener { fail(it) }
    }

    fun audit(action: String, detail: String) {
        val id = newId("audit")
        put("audit", id, AuditEntry(id, action, detail, me.value?.name ?: "", System.currentTimeMillis()))
    }

    fun notify(title: String, body: String, audience: List<String>, route: String = "") {
        val id = newId("notifications")
        put(
            "notifications", id,
            Notif(id, title, body, audience, route, System.currentTimeMillis(), me.value?.uid ?: "", emptyList())
        )
    }

    fun markRead(id: String) {
        val uid = me.value?.uid ?: return
        col("notifications").document(id).update("readBy", FieldValue.arrayUnion(uid))
            .addOnFailureListener { fail(it) }
    }

    /** ایک مضمون کے نمبر محفوظ کرتا ہے (دوسرے مضامین کے نمبر نہیں چھیڑتا) */
    fun saveMark(examId: String, s: Student, subject: String, value: Double?, absent: Boolean) {
        val id = "${examId}_${s.id}"
        val data = hashMapOf<String, Any?>(
            "id" to id, "examId" to examId, "studentId" to s.id,
            "studentName" to s.name, "className" to s.className
        )
        if (absent) {
            data["marks"] = mapOf(subject to FieldValue.delete())
            data["absentSubjects"] = FieldValue.arrayUnion(subject)
        } else {
            data["absentSubjects"] = FieldValue.arrayRemove(subject)
            data["marks"] = if (value != null) mapOf(subject to value) else mapOf(subject to FieldValue.delete())
        }
        col("marks").document(id).set(data, SetOptions.merge()).addOnFailureListener { fail(it) }
    }

    fun saveSchool(s: School) {
        db.collection("schools").document(schoolId).set(s).addOnFailureListener { fail(it) }
    }

    // ================= اساتذہ (نام + پاس ورڈ) =================

    fun saveTeacher(t: TeacherDoc) {
        put("teachers", t.id, t)
    }

    fun newTeacher(name: String, password: String, phone: String, classes: List<String>): TeacherDoc {
        val salt = Crypto.newSalt()
        return TeacherDoc(nameKey(name), name.trim(), salt, Crypto.hash(password, salt), phone.trim(), classes, true, System.currentTimeMillis())
    }

    // ================= لائسنس اور لاگ ان =================

    private suspend fun ensureAnon(): String {
        var u = auth.currentUser
        if (u == null) u = auth.signInAnonymously().await().user
        return u!!.uid
    }

    private fun errText(e: Exception): String {
        val msg = e.localizedMessage ?: ""
        return if (msg.contains("PERMISSION_DENIED", true)) {
            m("اجازت نہیں ملی: لائسنس فعال نہیں یا کوڈ غلط ہے۔", "Permission denied: license inactive or wrong code.")
        } else if (msg.contains("UNAVAILABLE", true) || msg.contains("network", true) || msg.contains("offline", true)) {
            m("انٹرنیٹ نہیں ہے۔ پہلی بار لاگ ان کے لیے انٹرنیٹ ضروری ہے۔", "No internet. Internet is required for the first login.")
        } else msg.ifBlank { "Error" }
    }

    fun lockMessage(reason: String): String = when (reason) {
        "blocked" -> m("کسی وجہ سے آپ کا لائسنس بلاک کر دیا گیا ہے۔", "Your license has been blocked for some reason.")
        "expired" -> m(
            "آپ کا لائسنس ایکسپائر ہو چکا ہے۔ لائسنس ایکٹیویٹ کرنے کے لیے نگران ایپ کی ٹیم سے رابطہ کریں۔",
            "Your license has expired. Contact the Nigran team to activate it."
        )
        "device" -> m(
            "یہ لائسنس کسی اور ڈیوائس پر استعمال ہو رہا ہے۔ نئے موبائل کے لیے نگران ایپ کی ٹیم سے لائسنس ری سیٹ کرائیں۔",
            "This license is bound to another device. Ask the Nigran team to reset it for a new phone."
        )
        "offline" -> m(
            "لائسنس کی تصدیق نہیں ہو سکی۔ انٹرنیٹ سے جڑ کر دوبارہ کوشش کریں۔",
            "License could not be verified. Connect to the internet and retry."
        )
        else -> m("لاگ ان نہیں ہو سکا۔ انٹرنیٹ سے جڑ کر دوبارہ کوشش کریں۔", "Could not sign in. Connect to the internet and retry.")
    }

    private fun evaluate(ctx: Context, lic: License, fromCache: Boolean, mode: String): Gate {
        val now = System.currentTimeMillis()
        val eff = maxOf(now, Prefs.maxSeen(ctx))        // گھڑی پیچھے کرنے کی چالاکی بے اثر
        Prefs.setMaxSeen(ctx, eff)
        if (lic.status == "blocked") return Gate.Locked("blocked")
        if (lic.status != "active") return Gate.Locked("expired")
        if (lic.type != "permanent") {
            val exp = lic.expiresAt?.time ?: 0L
            if (exp <= eff) return Gate.Locked("expired")
        }
        if (mode == "admin" && lic.deviceId.isNotEmpty() && lic.deviceId != Prefs.deviceId(ctx)) return Gate.Locked("device")
        if (fromCache) {
            val grace = lic.offlineGraceDays.toLong() * 86400000L
            if (eff - Prefs.lastVerified(ctx) > grace) return Gate.Locked("offline")
        } else {
            Prefs.setLastVerified(ctx, eff)
        }
        return Gate.Ok
    }

    private fun applyGate(g: Gate) {
        if (me.value == null) return
        gate.value = g
    }

    private fun startSession(ctx: Context, mode: String) {
        val sid = me.value?.schoolId ?: return
        val key = Prefs.licenseKey(ctx)
        schoolReg?.remove()
        schoolReg = db.collection("schools").document(sid).addSnapshotListener { s, _ ->
            val sc = s?.toObject(School::class.java)
            if (sc != null) {
                school.value = sc
                if (sc.licenseKey.isNotEmpty() && Prefs.licenseKey(ctx) != sc.licenseKey) {
                    Prefs.setLicenseKey(ctx, sc.licenseKey)
                    watchLicense(ctx, sc.licenseKey, mode)
                }
            }
        }
        if (key.isNotEmpty()) watchLicense(ctx, key, mode)
        watchdog?.cancel()
        watchdog = scope.launch {
            delay(7000L)
            if (gate.value == Gate.Loading) applyGate(Gate.Locked("offline"))
        }
    }

    private fun watchLicense(ctx: Context, key: String, mode: String) {
        licReg?.remove()
        gotServer = false
        licReg = db.collection("licenses").document(key)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, e ->
                if (e != null) {
                    if (e.localizedMessage?.contains("PERMISSION_DENIED", true) == true) applyGate(Gate.Locked("blocked"))
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                if (!snap.exists()) {
                    if (!snap.metadata.isFromCache) applyGate(Gate.Locked("blocked"))
                    return@addSnapshotListener
                }
                val lic = snap.toObject(License::class.java) ?: return@addSnapshotListener
                license.value = lic
                val fromCache = snap.metadata.isFromCache
                if (!fromCache) gotServer = true
                val g = evaluate(ctx, lic, fromCache, mode)
                if (fromCache && g != Gate.Ok) {
                    // کیش میں پرانی بندش: سرور کی تصدیق کا چند سیکنڈ انتظار
                    scope.launch {
                        delay(4000L)
                        if (!gotServer) applyGate(g)
                    }
                } else {
                    applyGate(g)
                }
            }
    }

    /** ایپ کھلنے پر پچھلا لاگ ان بحال کرتا ہے */
    suspend fun restore(ctx: Context) {
        appCtx = ctx.applicationContext
        val mode = Prefs.mode(ctx)
        if (mode.isEmpty()) {
            gate.value = Gate.LoggedOut
            return
        }
        try {
            ensureAnon()
        } catch (e: Exception) {
            gate.value = Gate.Locked("auth")
            return
        }
        val sid = Prefs.schoolId(ctx)
        me.value = if (mode == "admin") {
            UserProfile("admin", sid, "admin", trL(Prefs.lang(ctx), "ایڈمن", "Admin"), "", "", emptyList(), true)
        } else {
            UserProfile(Prefs.teacherId(ctx), sid, "teacher", Prefs.teacherName(ctx), "", "", Prefs.teacherClasses(ctx), true)
        }
        startSession(ctx, mode)
        if (mode == "teacher") refreshTeacher(ctx)
    }

    private suspend fun refreshTeacher(ctx: Context) {
        val sid = Prefs.schoolId(ctx)
        val id = Prefs.teacherId(ctx)
        try {
            val snap = db.collection("schools").document(sid).collection("teachers").document(id).get().await()
            val t = snap.toObject(TeacherDoc::class.java)
            if (t != null) {
                if (!t.active) {
                    logout(ctx)
                    return
                }
                Prefs.saveTeacherSession(ctx, sid, t.id, t.name, t.classes)
                me.value = UserProfile(t.id, sid, "teacher", t.name, t.phone, "", t.classes, true)
            }
        } catch (e: Exception) {
            // آف لائن: پچھلی معلومات
        }
    }

    /** ایڈمن لاگ ان: ہر Firebase مرحلے کی اصل ناکامی واضح کرتا ہے۔ */
    suspend fun adminLogin(ctx: Context, keyRaw: String): String? {
        appCtx = ctx.applicationContext
        val key = keyRaw.trim().uppercase()
        if (key.isEmpty()) return m("لائسنس کی درج کریں", "Enter the license key")

        var step = "auth"
        return try {
            val uid = ensureAnon()

            step = "read-license"
            val ref = db.collection("licenses").document(key)
            val snap = ref.get(Source.SERVER).await()
            if (!snap.exists()) return m("لائسنس کی درست نہیں ہے۔", "Invalid license key.")
            val lic = snap.toObject(License::class.java)
                ?: return m("لائسنس کی درست نہیں ہے۔", "Invalid license key.")

            if (lic.status == "blocked") return lockMessage("blocked")
            if (lic.status != "active") return lockMessage("expired")
            if (lic.type != "permanent" && (lic.expiresAt?.time ?: 0L) <= System.currentTimeMillis()) {
                return lockMessage("expired")
            }

            val dev = Prefs.deviceId(ctx)
            if (lic.deviceId.isNotEmpty() && lic.deviceId != dev) return lockMessage("device")

            var sid = lic.schoolId
            val createSchool = sid.isEmpty()
            if (lic.deviceId.isEmpty() || createSchool) {
                val upd = hashMapOf<String, Any>(
                    "deviceId" to dev,
                    "activatedAt" to System.currentTimeMillis()
                )
                if (createSchool) {
                    sid = db.collection("schools").document().id
                    upd["schoolId"] = sid
                }
                step = "update-license"
                ref.update(upd).await()
            }

            // صرف اسی وقت اسکول بنائیں جب لائسنس میں schoolId پہلی بار خالی تھا۔
            // پہلے device write آزمانا غلط تھا: موجودہ اسکول میں device write ناکام ہو
            // تو پرانا کوڈ موجودہ school کو دوبارہ create کرنے لگتا تھا، جس سے اصل
            // device permission error چھپ کر [school] error بن جاتا تھا۔
            if (createSchool) {
                val code = Crypto.schoolCode()
                step = "create-school"
                db.collection("schools").document(sid)
                    .set(School(id = sid, name = lic.schoolName, ownerUid = uid, licenseKey = key, code = code))
                    .await()

                step = "create-school-code"
                db.collection("schoolCodes").document(code)
                    .set(mapOf("schoolId" to sid, "schoolName" to lic.schoolName))
                    .await()
            }

            val devRef = db.collection("schools").document(sid)
                .collection("devices").document(uid)
            val devDoc = DeviceDoc("admin", dev, key, "", System.currentTimeMillis())
            step = "register-device"
            devRef.set(devDoc).await()

            Prefs.saveAdminSession(ctx, sid, key)
            me.value = UserProfile("admin", sid, "admin", trL(Prefs.lang(ctx), "ایڈمن", "Admin"), "", "", emptyList(), true)
            gate.value = Gate.Loading
            startSession(ctx, "admin")
            null
        } catch (e: Exception) {
            val detail = e.localizedMessage?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName
            // اصل Firebase پیغام برقرار رکھیں تاکہ permission failure کو غلط لائسنس نہ سمجھا جائے۔
            "${m("خرابی", "Error")}: $detail [$step]"
        }
    }

    /** استاد کے فون کو اسکول سے جوڑنا (اسکول کوڈ سے، ایک بار) */
    suspend fun linkTeacherDevice(ctx: Context, codeRaw: String): String? {
        appCtx = ctx.applicationContext
        val code = codeRaw.trim().uppercase()
        if (code.isEmpty()) return m("اسکول کوڈ درج کریں", "Enter the school code")
        return try {
            val uid = ensureAnon()
            val c = db.collection("schoolCodes").document(code).get(Source.SERVER).await()
            if (!c.exists()) return m("اسکول کوڈ درست نہیں ہے۔", "Invalid school code.")
            val sid = c.getString("schoolId") ?: return m("اسکول کوڈ درست نہیں ہے۔", "Invalid school code.")
            val devRef = db.collection("schools").document(sid).collection("devices").document(uid)
            val existing = try { devRef.get(Source.SERVER).await() } catch (e: Exception) { null }
            if (existing == null || !existing.exists()) {
                devRef.set(DeviceDoc("teacher", Prefs.deviceId(ctx), "", code, System.currentTimeMillis())).await()
            }
            val school = db.collection("schools").document(sid).get(Source.SERVER).await().toObject(School::class.java)
            Prefs.linkTeacherDevice(ctx, sid, school?.licenseKey ?: "")
            null
        } catch (e: Exception) {
            errText(e)
        }
    }

    suspend fun teacherLogin(ctx: Context, nameRaw: String, password: String): String? {
        appCtx = ctx.applicationContext
        val sid = Prefs.linkedSchool(ctx)
        if (sid.isEmpty()) return m("پہلے اسکول کوڈ سے فون جوڑیں", "Link this phone with the school code first")
        val bad = m("نام یا پاس ورڈ غلط ہے۔", "Wrong name or password.")
        return try {
            ensureAnon()
            val ref = db.collection("schools").document(sid).collection("teachers").document(nameKey(nameRaw))
            val snap = try { ref.get(Source.SERVER).await() } catch (e: Exception) { ref.get(Source.CACHE).await() }
            val t = snap.toObject(TeacherDoc::class.java) ?: return bad
            if (!t.active) return m("یہ اکاؤنٹ بند کر دیا گیا ہے۔", "This account is disabled.")
            if (!Crypto.verify(password, t.salt, t.hash)) return bad
            Prefs.setLicenseKey(ctx, Prefs.linkedKey(ctx))
            Prefs.saveTeacherSession(ctx, sid, t.id, t.name, t.classes)
            me.value = UserProfile(t.id, sid, "teacher", t.name, t.phone, "", t.classes, true)
            gate.value = Gate.Loading
            startSession(ctx, "teacher")
            null
        } catch (e: Exception) {
            errText(e)
        }
    }

    /** "دوبارہ جانچیں": سرور سے لائسنس کی تازہ حالت */
    suspend fun recheck(ctx: Context) {
        val key = Prefs.licenseKey(ctx)
        val mode = Prefs.mode(ctx)
        if (key.isEmpty() || mode.isEmpty()) {
            restore(ctx)
            return
        }
        try {
            ensureAnon()
            val snap = db.collection("licenses").document(key).get(Source.SERVER).await()
            val lic = snap.toObject(License::class.java)
            if (me.value == null) restore(ctx)
            if (lic != null) {
                license.value = lic
                applyGate(evaluate(ctx, lic, false, mode))
            }
        } catch (e: Exception) {
            applyGate(Gate.Locked("offline"))
        }
    }

    fun logout(ctx: Context) {
        schoolReg?.remove()
        licReg?.remove()
        schoolReg = null
        licReg = null
        watchdog?.cancel()
        Prefs.clearLogin(ctx)
        Prefs.setLicenseKey(ctx, "")
        me.value = null
        school.value = School()
        license.value = null
        gate.value = Gate.LoggedOut
    }
}
