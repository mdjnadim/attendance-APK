package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || 
            intent.action == "android.intent.action.QUICKBOOT_POWERON" ||
            intent.action == "com.htc.intent.action.QUICKBOOT_POWERON") {
            
            Log.d("BootReceiver", "Boot completed detected, checking session for auto-start tracking")
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = AppDatabase.getDatabase(context)
                    val session = db.attendanceDao().getUserSession()
                    if (session != null && session.isLoggedIn) {
                        Log.d("BootReceiver", "Active session found for ${session.employeeName}, restarting tracking service")
                        AttendanceTrackingService.startService(context, session.employeeName)
                    } else {
                        Log.d("BootReceiver", "No active session logged in. Skipping auto-start service.")
                    }
                } catch (e: Exception) {
                    Log.e("BootReceiver", "Failed to restore tracking service on boot: ${e.message}")
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
