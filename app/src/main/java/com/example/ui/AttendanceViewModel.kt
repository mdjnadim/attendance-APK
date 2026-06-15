package com.example.ui

import android.app.Application
import android.content.Context
import android.location.Location
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AttendanceRecord
import com.example.data.AttendanceRepository
import com.example.data.UserSession
import com.example.service.AttendanceTrackingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AttendanceViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: AttendanceRepository

    val userSession: StateFlow<UserSession?>
    val allLogs: StateFlow<List<AttendanceRecord>>
    val currentTrackingAddress: StateFlow<String> = AttendanceTrackingService.currentAddress
    val currentTrackingLocation: StateFlow<Location?> = AttendanceTrackingService.currentLocation
    val isTrackingRunning: StateFlow<Boolean> = AttendanceTrackingService.isServiceRunning

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _postMessage = MutableStateFlow<String?>(null)
    val postMessage: StateFlow<String?> = _postMessage.asStateFlow()

    init {
        val database = AppDatabase.getDatabase(application)
        repository = AttendanceRepository(database.attendanceDao(), application)

        userSession = repository.userSessionFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

        allLogs = repository.allRecordsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

        // On initialization, verify if there is an active session to boot-up location service
        viewModelScope.launch {
            val session = repository.getActiveSession()
            if (session != null && session.isLoggedIn) {
                AttendanceTrackingService.startService(application, session.employeeName)
            }
        }
    }

    fun clearPostMessage() {
        _postMessage.value = null
    }

    fun login(userId: String, employeeName: String) {
        if (userId.isBlank() || employeeName.isBlank()) {
            _postMessage.value = "User ID and Employee Name are required."
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val session = UserSession(id = 1, userId = userId.trim(), employeeName = employeeName.trim(), isLoggedIn = true)
            repository.saveUserSession(session)
            // Launch foreground tracking
            AttendanceTrackingService.startService(getApplication(), session.employeeName)
            _postMessage.value = "Logged in as ${session.employeeName}."
        }
    }

    fun logout() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearSession()
            AttendanceTrackingService.stopService(getApplication())
            _postMessage.value = "Successfully logged out."
        }
    }

    fun handleCheckIn() {
        val session = userSession.value ?: return
        val lastEvent = allLogs.value.firstOrNull { it.userId == session.userId }

        // Rule check: Prevent multiple check-ins without checkout
        if (lastEvent != null && lastEvent.actionType == "CHECK_IN") {
            _postMessage.value = "Error: You are already checked in. Run 'Check Out' first."
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val loc = currentTrackingLocation.value
            val lat = loc?.latitude ?: 0.0
            val lng = loc?.longitude ?: 0.0
            val address = if (loc != null) currentTrackingAddress.value else "GPS address unknown / offline"

            val timestamp = System.currentTimeMillis()
            val formattedTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

            Log.d("AttendanceViewModel", "Performing Check-In logic: $lat, $lng - $address")

            val record = AttendanceRecord(
                userId = session.userId,
                employeeName = session.employeeName,
                actionType = "CHECK_IN",
                timestamp = timestamp,
                formattedTime = formattedTime,
                latitude = lat,
                longitude = lng,
                gpsLocationName = address,
                isSynced = false
            )

            val recordId = repository.insertRecord(record)
            _postMessage.value = "Checked in successfully!"

            // Sync with sheets in background
            trySync()
        }
    }

    fun handleCheckOut() {
        val session = userSession.value ?: return
        val lastEvent = allLogs.value.firstOrNull { it.userId == session.userId }

        // Rule check: Make sure they have a check-in record
        if (lastEvent == null || lastEvent.actionType == "CHECK_OUT") {
            _postMessage.value = "Error: Cannot check out without an active check-in."
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val loc = currentTrackingLocation.value
            val lat = loc?.latitude ?: 0.0
            val lng = loc?.longitude ?: 0.0
            val address = if (loc != null) currentTrackingAddress.value else "GPS address unknown / offline"

            val timestamp = System.currentTimeMillis()
            val formattedTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(timestamp))

            Log.d("AttendanceViewModel", "Performing Check-Out logic: $lat, $lng - $address")

            val record = AttendanceRecord(
                userId = session.userId,
                employeeName = session.employeeName,
                actionType = "CHECK_OUT",
                timestamp = timestamp,
                formattedTime = formattedTime,
                latitude = lat,
                longitude = lng,
                gpsLocationName = address,
                isSynced = false
            )

            val recordId = repository.insertRecord(record)
            _postMessage.value = "Checked out successfully!"

            // Sync with sheets in background
            trySync()
        }
    }

    fun trySync() {
        viewModelScope.launch(Dispatchers.IO) {
            _isSyncing.value = true
            try {
                repository.syncUnsynced()
            } catch (e: Exception) {
                Log.e("AttendanceViewModel", "Sync triggers failed: ${e.message}")
            } finally {
                _isSyncing.value = false
            }
        }
    }
}
