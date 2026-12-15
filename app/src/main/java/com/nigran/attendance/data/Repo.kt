package com.nigran.attendance.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

object Repo {
    private val db: FirebaseFirestore get() = FirebaseFirestore.getInstance()
    private val auth: FirebaseAuth get() = FirebaseAuth.getInstance()

    val errors = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val me = MutableStateFlow<UserProfile?>(null)
    val school = MutableStateFlow(School())
    val loading = MutableStateFlow(true)
    private var schoolReg: ListenerRegistration? = null

    val schoolId: String get() = me.value?.schoolId ?: ""
    val isAdmin: Boolean get() = me.value?.role == "admin"

    fun col(name: String): CollectionReference =
        db.collection("schools").document(schoolId).collection(name)

    fun newId(name: String): String = col(name).document().id

    private fun fail(e: Exception) {
        errors.tryEmit(e.localizedMessage ?: "Error")
    }

    // ---------------- listening ----------------

    fun <T : Any> listen(q: Query, c: Class<T>): Flow<List<T>> = callbackFlow {
        val reg = q.addSnapshotListener { snap, e ->
            if (e != null) {
                errors.tryEmit(e.localizedMessage ?: "Error")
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
        val m = me.value
        return if (m != null && m.role == "admin") {
            listen(col("complaints"), Complaint::class.java)
        } else {
            listen(col("complaints").whereEqualTo("createdBy", m?.uid ?: "-"), Complaint::class.java)
        }
    }
    fun notices() = listen(col("notices"), Notice::class.java)
    fun feeStructures() = listen(col("feeStructures"), FeeStructure::class.java)
    fun vouchers() = listen(col("vouchers"), Voucher::class.java)
    fun audit() = listen(col("audit"), AuditEntry::class.java)
    fun staff() = listen(db.collection("users").whereEqualTo("schoolId", schoolId), UserProfile::class.java)
    fun notifications(): Flow<List<Notif>> {
        val m = me.value
        val tokens = listOf("all", "role:${m?.role ?: ""}", "uid:${m?.uid ?: ""}")
        return listen(col("notifications").whereArrayContainsAny("audience", tokens), Notif::class.java)
    }

    // ---------------- writing (آف لائن میں بھی فوراً چلتا ہے) ----------------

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

    fun updateUser(uid: String, fields: Map<String, Any?>) {
        db.collection("users").document(uid).update(fields).addOnFailureListener { fail(it) }
    }

    // ---------------- auth ----------------

    private suspend fun loadProfile(uid: String): String? {
        val ref = db.collection("users").document(uid)
        val cached = try {
            ref.get(Source.CACHE).await()
        } catch (e: Exception) {
            null
        }
        val doc = if (cached != null && cached.exists()) cached else ref.get().await()
        val p = doc.toObject(UserProfile::class.java) ?: return "پروفائل نہیں ملی / Profile not found"
        if (!p.active) {
            auth.signOut()
            return "یہ اکاؤنٹ غیر فعال ہے / This account is disabled"
        }
        me.value = p
        schoolReg?.remove()
        schoolReg = db.collection("schools").document(p.schoolId).addSnapshotListener { s, _ ->
            val sc = s?.toObject(School::class.java)
            if (sc != null) school.value = sc
        }
        return null
    }

    suspend fun restore() {
        val u = auth.currentUser
        if (u != null) {
            try {
                loadProfile(u.uid)
            } catch (e: Exception) {
                // آف لائن اور کوئی کیش نہیں: لاگ ان اسکرین
            }
        }
        loading.value = false
    }

    suspend fun login(email: String, password: String): String? = try {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        loadProfile(auth.currentUser!!.uid)
    } catch (e: Exception) {
        e.localizedMessage ?: "Error"
    }

    suspend fun registerSchool(schoolName: String, adminName: String, email: String, password: String): String? = try {
        val res = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = res.user!!.uid
        val sid = db.collection("schools").document().id
        val sc = School(id = sid, name = schoolName.trim(), ownerUid = uid)
        val prof = UserProfile(uid, sid, "admin", adminName.trim(), email.trim(), "", emptyList(), true)
        val batch = db.batch()
        batch.set(db.collection("schools").document(sid), sc)
        batch.set(db.collection("users").document(uid), prof)
        batch.commit().await()
        loadProfile(uid)
    } catch (e: Exception) {
        e.localizedMessage ?: "Error"
    }

    suspend fun resetPassword(email: String): String? = try {
        auth.sendPasswordResetEmail(email.trim()).await()
        null
    } catch (e: Exception) {
        e.localizedMessage ?: "Error"
    }

    /** ایڈمن نیا استاد بناتا ہے: دوسری Firebase ایپ سے تاکہ ایڈمن لاگ آؤٹ نہ ہو */
    suspend fun createStaff(
        ctx: Context, name: String, email: String, phone: String,
        password: String, role: String, classes: List<String>
    ): String? = try {
        val app = try {
            FirebaseApp.getInstance("staff")
        } catch (e: IllegalStateException) {
            FirebaseApp.initializeApp(ctx.applicationContext, FirebaseApp.getInstance().options, "staff")
        }
        val sa = FirebaseAuth.getInstance(app)
        val res = sa.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = res.user!!.uid
        sa.signOut()
        val prof = UserProfile(uid, schoolId, role, name.trim(), email.trim(), phone.trim(), classes, true)
        db.collection("users").document(uid).set(prof).await()
        audit("staff_add", "$name ($role)")
        null
    } catch (e: Exception) {
        e.localizedMessage ?: "Error"
    }

    fun logout() {
        schoolReg?.remove()
        schoolReg = null
        auth.signOut()
        me.value = null
        school.value = School()
    }
}
