package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {

    // --- Attendance Record Queries ---
    @Query("SELECT * FROM attendance_records ORDER BY timestamp DESC")
    fun getAllRecordsFlow(): Flow<List<AttendanceRecord>>

    @Query("SELECT * FROM attendance_records WHERE userId = :userId ORDER BY timestamp DESC LIMIT 1")
    fun getLatestRecordFlow(userId: String): Flow<AttendanceRecord?>

    @Query("SELECT * FROM attendance_records WHERE userId = :userId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestRecord(userId: String): AttendanceRecord?

    @Query("SELECT * FROM attendance_records WHERE isSynced = 0")
    suspend fun getUnsyncedRecords(): List<AttendanceRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: AttendanceRecord): Long

    @Query("UPDATE attendance_records SET isSynced = :isSynced WHERE id = :id")
    suspend fun updateSyncStatus(id: Int, isSynced: Boolean)

    // --- User Session Queries ---
    @Query("SELECT * FROM user_sessions WHERE id = 1 LIMIT 1")
    fun getUserSessionFlow(): Flow<UserSession?>

    @Query("SELECT * FROM user_sessions WHERE id = 1 LIMIT 1")
    suspend fun getUserSession(): UserSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUserSession(session: UserSession)

    @Query("DELETE FROM user_sessions")
    suspend fun deleteUserSession()
}
