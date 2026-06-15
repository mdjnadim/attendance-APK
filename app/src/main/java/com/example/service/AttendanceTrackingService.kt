package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Locale

class AttendanceTrackingService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var locationCallback: LocationCallback? = null

    companion object {
        const val CHANNEL_ID = "attendance_tracking_channel"
        const val NOTIFICATION_ID = 2026

        // Static StateFlows for UI to observe easily
        private val _currentLocation = MutableStateFlow<Location?>(null)
        val currentLocation: StateFlow<Location?> = _currentLocation

        private val _currentAddress = MutableStateFlow("Fetching GPS address...")
        val currentAddress: StateFlow<String> = _currentAddress

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning

        fun startService(context: Context, employeeName: String) {
            val intent = Intent(context, AttendanceTrackingService::class.java).apply {
                putExtra("EMPLOYEE_NAME", employeeName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, AttendanceTrackingService::class.java)
            context.stopService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("TrackingService", "Tracking service created")
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        _isServiceRunning.value = true
    }

    @SuppressLint("MissingPermission")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val employeeName = intent?.getStringExtra("EMPLOYEE_NAME") ?: "Employee"
        Log.d("TrackingService", "Tracking service started for $employeeName")

        createNotificationChannel()
        val notification = createNotification(employeeName, "GPS Location active")

        // Support Android 14 targetSdk requirements for FOREGROUND_SERVICE_TYPE_LOCATION
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e("TrackingService", "Could not run startForeground: ${e.message}")
        }

        startLocationTracking()
        return START_STICKY
    }

    private fun createNotification(employee: String, details: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Aerotive Active: $employee")
            .setContentText(details)
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setTicker("Tracking GPS in background")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun updateNotificationText(employee: String, text: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, createNotification(employee, text))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Aerotive Live Tracking Services",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors current GPS status during business check-in hours."
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startLocationTracking() {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 15000L) // 15s interval
            .setMinUpdateIntervalMillis(5000L) // 5s min interval
            .build()

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    _currentLocation.value = location
                    resolveAddress(location.latitude, location.longitude)
                }
            }
        }

        try {
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback!!,
                mainLooper
            )
        } catch (e: Exception) {
            Log.e("TrackingService", "Location request failed: ${e.message}")
        }
    }

    private fun resolveAddress(latitude: Double, longitude: Double) {
        serviceScope.launch {
            try {
                val geocoder = Geocoder(this@AttendanceTrackingService, Locale.getDefault())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    geocoder.getFromLocation(latitude, longitude, 1) { addresses ->
                        onAddressResolved(latitude, longitude, addresses)
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                    onAddressResolved(latitude, longitude, addresses ?: emptyList())
                }
            } catch (e: Exception) {
                Log.e("TrackingService", "Address geocoding failed: ${e.message}")
                _currentAddress.value = "Lat: %.4f, Lng: %.4f".format(latitude, longitude)
            }
        }
    }

    private fun onAddressResolved(latitude: Double, longitude: Double, addresses: List<Address>) {
        if (addresses.isNotEmpty()) {
            val addr = addresses[0]
            val locality = addr.locality ?: addr.subAdminArea ?: ""
            val thoroughfare = addr.thoroughfare ?: addr.featureName ?: ""
            val state = addr.adminArea ?: ""
            val resolved = listOfNotNull(thoroughfare, locality, state)
                .filter { it.isNotBlank() }
                .joinToString(", ")
            _currentAddress.value = resolved.ifBlank { "Lat: %.4f, Lng: %.4f".format(latitude, longitude) }
        } else {
            _currentAddress.value = "Lat: %.4f, Lng: %.4f".format(latitude, longitude)
        }
    }

    override fun onDestroy() {
        locationCallback?.let {
            fusedLocationClient.removeLocationUpdates(it)
        }
        _isServiceRunning.value = false
        serviceJob.cancel()
        Log.d("TrackingService", "Tracking service stopped")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
         return null
    }
}
