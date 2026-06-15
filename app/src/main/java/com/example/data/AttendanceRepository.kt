package com.example.data

import android.util.Log
import com.example.network.AttendancePayload
import com.example.network.GoogleSheetsApi
import kotlinx.coroutines.flow.Flow

class AttendanceRepository(private val attendanceDao: AttendanceDao, private val context: android.content.Context) {

    private val api = GoogleSheetsApi.create()

    private fun getSheetsUrl(): String {
        val prefs = context.getSharedPreferences("aerotive_prefs", android.content.Context.MODE_PRIVATE)
        return prefs.getString("key_sheets_url", "https://script.google.com/macros/s/AKfycbzQi2TyO2QJsaCuyf2ZR1m9TCGqEdnY3aVz79CzbXNTZplYbRdu82taZD1ljVeKllywKw/exec") ?: "https://script.google.com/macros/s/AKfycbzQi2TyO2QJsaCuyf2ZR1m9TCGqEdnY3aVz79CzbXNTZplYbRdu82taZD1ljVeKllywKw/exec"
    }

    private fun getSpreadsheetId(): String {
        val prefs = context.getSharedPreferences("aerotive_prefs", android.content.Context.MODE_PRIVATE)
        return prefs.getString("key_spreadsheet_id", "1ORFfelrOQcQbdheNXFKK_UZZnYmvlxHD8itu9G6GPn8") ?: "1ORFfelrOQcQbdheNXFKK_UZZnYmvlxHD8itu9G6GPn8"
    }

    val allRecordsFlow: Flow<List<AttendanceRecord>> = attendanceDao.getAllRecordsFlow()
    val userSessionFlow: Flow<UserSession?> = attendanceDao.getUserSessionFlow()

    fun getLatestRecordFlow(userId: String): Flow<AttendanceRecord?> {
        return attendanceDao.getLatestRecordFlow(userId)
    }

    suspend fun getLatestRecord(userId: String): AttendanceRecord? {
        return attendanceDao.getLatestRecord(userId)
    }

    suspend fun insertRecord(record: AttendanceRecord): Long {
        val id = attendanceDao.insertRecord(record)
        return id
    }

    suspend fun syncRecord(recordId: Int) {
        // Query the latest record state to sync
        // Note: we can queries by individual record id if needed, but since we have DAO methods,
        // we can sync all unsynced records.
        syncUnsynced()
    }

    suspend fun syncUnsynced() {
        val unsynced = attendanceDao.getUnsyncedRecords()
        Log.d("AttendanceRepository", "Found ${unsynced.size} unsynced records.")
        val currentSheetsUrl = getSheetsUrl()
        val currentSpreadsheetId = getSpreadsheetId()
        
        for (record in unsynced) {
            var success = false

            // 1. Attempt POST with JSON Body
            try {
                val payload = AttendancePayload(
                    userId = record.userId,
                    employeeName = record.employeeName,
                    action = record.actionType,
                    timestamp = record.formattedTime,
                    location = record.gpsLocationName,
                    spreadsheetId = currentSpreadsheetId
                )
                val response = api.sendAttendancePost(currentSheetsUrl, payload)
                Log.d("AttendanceRepository", "POST response code: ${response.code()}")
                if (response.isSuccessful || response.code() == 302 || response.code() == 303) {
                    success = true
                }
            } catch (e: Exception) {
                Log.e("AttendanceRepository", "POST sync failed: ${e.message}")
            }

            // 2. Fallback to GET with Query Map (extremely reliable for simple Google Script Web Apps)
            if (!success) {
                try {
                    val params = mapOf(
                        "userId" to record.userId,
                        "employeeName" to record.employeeName,
                        "action" to record.actionType,
                        "timestamp" to record.formattedTime,
                        "location" to record.gpsLocationName,
                        "spreadsheetId" to currentSpreadsheetId
                    )
                    val response = api.sendAttendanceGet(currentSheetsUrl, params)
                    Log.d("AttendanceRepository", "GET response code: ${response.code()}")
                    if (response.isSuccessful || response.code() == 302 || response.code() == 303) {
                        success = true
                    }
                } catch (e: Exception) {
                    Log.e("AttendanceRepository", "GET fallback sync failed: ${e.message}")
                }
            }

            if (success) {
                attendanceDao.updateSyncStatus(record.id, true)
                Log.d("AttendanceRepository", "Record ID ${record.id} synced successfully!")
            } else {
                Log.e("AttendanceRepository", "Failed to sync Record ID ${record.id} via POST or GET.")
            }
        }
    }

    suspend fun saveUserSession(session: UserSession) {
        attendanceDao.saveUserSession(session)
    }

    suspend fun clearSession() {
        attendanceDao.deleteUserSession()
    }

    suspend fun getActiveSession(): UserSession? {
        return attendanceDao.getUserSession()
    }
}
