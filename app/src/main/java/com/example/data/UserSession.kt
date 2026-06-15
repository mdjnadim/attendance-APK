package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_sessions")
data class UserSession(
    @PrimaryKey val id: Int = 1,
    val userId: String,
    val employeeName: String,
    val isLoggedIn: Boolean = false
)
