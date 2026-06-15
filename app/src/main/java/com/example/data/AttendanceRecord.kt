package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "attendance_records")
data class AttendanceRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: String,
    val employeeName: String,
    val actionType: String, // "CHECK_IN" or "CHECK_OUT"
    val timestamp: Long, // Epoch timestamp in milliseconds
    val formattedTime: String, // e.g., "yyyy-MM-dd HH:mm:ss"
    val latitude: Double,
    val longitude: Double,
    val gpsLocationName: String, // City name, street address or "lat, lng" coordinates description
    val isSynced: Boolean = false
)
