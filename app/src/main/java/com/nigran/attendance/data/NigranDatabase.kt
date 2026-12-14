package com.nigran.attendance.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "students")
data class StudentEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val qrCode: String,
    val idCardImageUri: String,
    val name: String,
    val fatherName: String,
    val className: String,
    val idNumber: String,
    val parentWhatsapp: String
)

@Entity(tableName = "attendance_records")
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val dateKey: String,
    val studentId: Int,
    val qrCode: String,
    val timestampMillis: Long,
    val status: String, // "PRESENT" or "ABSENT"
    val isManual: Boolean = false,
    val whatsappNotified: Boolean = false
)

@Entity(tableName = "attendance_schedule")
data class AttendanceScheduleEntity(
    @PrimaryKey val id: Int = 1,
    val startingTimeText: String = "08:00 AM",
    val endingTimeText: String = "02:00 PM",
    val isClosedEarly: Boolean = false
)

@Dao
interface NigranDao {

    @Query("SELECT * FROM students ORDER BY id DESC")
    fun observeStudents(): Flow<List<StudentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStudent(student: StudentEntity): Long

    @Query("SELECT * FROM attendance_records WHERE dateKey = :dateKey ORDER BY timestampMillis DESC")
    fun observeAttendanceForDate(dateKey: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance_records WHERE dateKey = :dateKey AND studentId = :studentId LIMIT 1")
    suspend fun getAttendanceForStudentOnDate(dateKey: String, studentId: Int): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(record: AttendanceEntity): Long

    @Query("SELECT * FROM attendance_schedule WHERE id = 1 LIMIT 1")
    fun observeSchedule(): Flow<AttendanceScheduleEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSchedule(schedule: AttendanceScheduleEntity)
}

@Database(
    entities = [
        StudentEntity::class,
        AttendanceEntity::class,
        AttendanceScheduleEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class NigranDatabase : RoomDatabase() {

    abstract fun nigranDao(): NigranDao

    companion object {
        @Volatile
        private var INSTANCE: NigranDatabase? = null

        fun getInstance(context: Context): NigranDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NigranDatabase::class.java,
                    "nigran_attendance.db"
                )
                    // ریلیز سے پہلے: ڈیٹا بیس کی ساخت بدلنے پر پرانا ٹیسٹ ڈیٹا مٹ جائے گا
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
