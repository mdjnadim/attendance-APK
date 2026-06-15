package com.example.ui

import android.Manifest
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Settings
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.Image
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AttendanceRecord
import com.example.ui.theme.AerotiveBlue
import com.example.ui.theme.AerotiveTextMain
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateBorderLight
import com.example.ui.theme.SlateFooterBg
import com.example.ui.theme.GreenSuccessBg
import com.example.ui.theme.GreenSuccess
import com.example.ui.theme.OrangeWarning
import com.example.ui.theme.RedAlert
import com.example.ui.theme.SyncPending
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.rememberPermissionState

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun MainScreen(viewModel: AttendanceViewModel) {
    val context = LocalContext.current
    val session by viewModel.userSession.collectAsState()
    val logs by viewModel.allLogs.collectAsState()
    val address by viewModel.currentTrackingAddress.collectAsState()
    val location by viewModel.currentTrackingLocation.collectAsState()
    val isTracking by viewModel.isTrackingRunning.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val toastMsg by viewModel.postMessage.collectAsState()

    var showSettingsDialog by remember { mutableStateOf(false) }

    if (showSettingsDialog) {
        GoogleSheetsSettingsDialog(onDismissRequest = { showSettingsDialog = false })
    }

    // Handle incoming SDK responses or application status reports as Toast notifications
    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearPostMessage()
        }
    }

    // Modern android systems handles location and background notification permissions
    val locationPermissions = rememberMultiplePermissionsState(
        permissions = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )

    // Trigger post-notification permission on API 33+ (needed for active foreground tracking)
    val postNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        rememberPermissionState(permission = Manifest.permission.POST_NOTIFICATIONS)
    } else {
        null
    }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            val isLoggedIn = session?.isLoggedIn == true
            if (!isLoggedIn) {
                LoginView(
                    onLoginAttempt = { id, name ->
                        if (locationPermissions.allPermissionsGranted) {
                            viewModel.login(id, name)
                        } else {
                            locationPermissions.launchMultiplePermissionRequest()
                            postNotificationPermission?.launchPermissionRequest()
                        }
                    },
                    hasLocationAccess = locationPermissions.allPermissionsGranted,
                    onRequestPermissions = {
                        locationPermissions.launchMultiplePermissionRequest()
                        postNotificationPermission?.launchPermissionRequest()
                    }
                )
            } else {
                HomeView(
                    employeeName = session?.employeeName ?: "Employee",
                    employeeId = session?.userId ?: "N/A",
                    latestAddress = address,
                    latestLat = location?.latitude ?: 0.0,
                    latestLng = location?.longitude ?: 0.0,
                    logs = logs,
                    isTrackingRunning = isTracking,
                    isSyncing = isSyncing,
                    onCheckIn = { viewModel.handleCheckIn() },
                    onCheckOut = { viewModel.handleCheckOut() },
                    onSyncTrigger = { viewModel.trySync() },
                    onLogout = { viewModel.logout() },
                    onOpenSettings = { showSettingsDialog = true }
                )
            }
        }
    }
}

@Composable
fun AerotiveBrandHeader(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth()
    ) {
        Image(
            painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.aerotive_logo),
            contentDescription = "Aerotive Logo",
            modifier = Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(16.dp))
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Clean typography
        Text(
            text = "AEROTIVE",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 5.sp,
                color = AerotiveBlue
            ),
            textAlign = TextAlign.Center
        )

        Text(
            text = "Tours and Travels",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                letterSpacing = 2.sp,
                color = SlateTextMuted
            ),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun LoginView(
    onLoginAttempt: (id: String, name: String) -> Unit,
    hasLocationAccess: Boolean,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("aerotive_prefs", Context.MODE_PRIVATE) }
    
    val savedId = remember { prefs.getString("key_last_user_id", "") ?: "" }
    val savedName = remember { prefs.getString("key_last_employee_name", "") ?: "" }
    val savedRemember = remember { prefs.getBoolean("key_remember_me", true) }

    var userId by remember { mutableStateOf(savedId) }
    var employeeName by remember { mutableStateOf(savedName) }
    var rememberMe by remember { mutableStateOf(savedRemember) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AerotiveBrandHeader()

        Spacer(modifier = Modifier.height(18.dp))

        Card(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, SlateBorderLight),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Sign In To Duty Portal",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = AerotiveTextMain
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Enter your credential registry to initialize real-time location sync.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SlateTextMuted,
                        textAlign = TextAlign.Center
                    )
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Employee ID input
                OutlinedTextField(
                    value = userId,
                    onValueChange = { userId = it },
                    label = { Text("Employee ID Index / আইডি নম্বর", color = SlateTextMuted) },
                    placeholder = { Text("e.g. AERO-99") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = AerotiveBlue) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("username_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AerotiveBlue,
                        unfocusedBorderColor = SlateBorderLight,
                        cursorColor = AerotiveBlue,
                        focusedLabelColor = AerotiveBlue
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Employee Name input
                OutlinedTextField(
                    value = employeeName,
                    onValueChange = { employeeName = it },
                    label = { Text("Employee Full Name / সম্পূর্ণ নাম", color = SlateTextMuted) },
                    placeholder = { Text("e.g. John Doe") },
                    leadingIcon = { Icon(Icons.Default.AccountCircle, contentDescription = null, tint = AerotiveBlue) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AerotiveBlue,
                        unfocusedBorderColor = SlateBorderLight,
                        cursorColor = AerotiveBlue,
                        focusedLabelColor = AerotiveBlue
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Remember Me option / আমাকে মনে রাখুন (তথ্য সেভ করুন)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { rememberMe = !rememberMe }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = rememberMe,
                        onCheckedChange = { rememberMe = it },
                        colors = CheckboxDefaults.colors(checkedColor = AerotiveBlue)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "Remember Me / তথ্য সংরক্ষণ করুন",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AerotiveTextMain
                        )
                        Text(
                            text = "লগইন তথ্য সেভ রাখুন (পরবর্তীতে টাইপ করা লাগবে না)",
                            fontSize = 11.sp,
                            color = SlateTextMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                if (!hasLocationAccess) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(OrangeWarning.copy(alpha = 0.08f))
                            .border(1.dp, OrangeWarning.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                            .clickable { onRequestPermissions() }
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = OrangeWarning)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Permissions Required",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = AerotiveTextMain
                                )
                                Text(
                                    text = "Tap to grant location and tracking permissions before logging in.",
                                    fontSize = 10.sp,
                                    color = SlateTextMuted
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Button(
                    onClick = {
                        prefs.edit()
                            .putBoolean("key_remember_me", rememberMe)
                            .apply()
                        if (rememberMe) {
                            prefs.edit()
                                .putString("key_last_user_id", userId.trim())
                                .putString("key_last_employee_name", employeeName.trim())
                                .apply()
                        } else {
                            prefs.edit()
                                .remove("key_last_user_id")
                                .remove("key_last_employee_name")
                                .apply()
                        }
                        onLoginAttempt(userId, employeeName)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("submit_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AerotiveBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = if (hasLocationAccess) "Access Portal" else "Grant & Access",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun HomeView(
    employeeName: String,
    employeeId: String,
    latestAddress: String,
    latestLat: Double,
    latestLng: Double,
    logs: List<AttendanceRecord>,
    isTrackingRunning: Boolean,
    isSyncing: Boolean,
    onCheckIn: () -> Unit,
    onCheckOut: () -> Unit,
    onSyncTrigger: () -> Unit,
    onLogout: () -> Unit,
    onOpenSettings: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }

    // Determine Status
    val activeUserLogs = logs.filter { it.userId == employeeId }
    val latestLogRecord = activeUserLogs.firstOrNull()
    val isCheckedIn = latestLogRecord != null && latestLogRecord.actionType == "CHECK_IN"

    val statusText = if (isCheckedIn) "Checked In" else "Checked Out"
    val statusColor = if (isCheckedIn) GreenSuccess else SyncPending
    val statusBg = if (isCheckedIn) GreenSuccessBg else SlateFooterBg

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                tonalElevation = 4.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "Duty Area",
                            modifier = Modifier.size(20.dp),
                            tint = if (selectedTab == 0) AerotiveBlue else SlateTextMuted
                        )
                    },
                    label = {
                        Text(
                            "Duty Portal",
                            fontSize = 10.sp,
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == 0) AerotiveBlue else SlateTextMuted
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = AerotiveBlue.copy(alpha = 0.08f)
                    )
                )

                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "Employee View",
                            modifier = Modifier.size(20.dp),
                            tint = if (selectedTab == 1) AerotiveBlue else SlateTextMuted
                        )
                    },
                    label = {
                        Text(
                            "Employee",
                            fontSize = 10.sp,
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal,
                            color = if (selectedTab == 1) AerotiveBlue else SlateTextMuted
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        indicatorColor = AerotiveBlue.copy(alpha = 0.08f)
                    )
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Sticky Header / Profile Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.aerotive_logo),
                        contentDescription = "Aerotive Logo",
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    h1Title()
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Google Sheets Sync Settings",
                            tint = AerotiveBlue,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Initials badge that doubles as a custom logout button
                    val initials = employeeName.split(" ").map { it.take(1) }.take(2).joinToString("").uppercase()
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SlateBorderLight)
                            .clickable { onLogout() },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials.ifEmpty { "AR" },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextMuted
                        )
                    }
                }
            }

            if (selectedTab == 0) {
                // Main Content Container: Single LazyColumn for fully responsive screen fitting
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    item {
                        // Welcome Message Area (Compactly padded to fit on small phone screens)
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "Employee Portal",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateTextMuted
                            )
                            Text(
                                text = employeeName,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = AerotiveTextMain
                            )
                            Text(
                                text = "ID: $employeeId",
                                fontSize = 10.sp,
                                color = SlateTextMuted,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                            )
                        }
                    }

                    item {
                        // Status Card (MD3 Elevated - large rounded corner 20dp compact)
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, SlateBorderLight),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Pulsing core status symbol
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(statusBg, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(statusColor, CircleShape)
                                    )
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = "Current Status",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextMuted,
                                    letterSpacing = 1.sp
                                )

                                Spacer(modifier = Modifier.height(1.dp))

                                Text(
                                    text = statusText,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = AerotiveTextMain
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                // Minimal active tracking pulsar
                                TrackingPulsar(isServiceRunning = isTrackingRunning)
                            }
                        }
                    }

                    item {
                        // Primary Attendance Actions: CHECK IN & CHECK OUT
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Check In Button
                            Button(
                                onClick = onCheckIn,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("check_in_button"),
                                enabled = !isCheckedIn,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AerotiveBlue,
                                    disabledContainerColor = SlateBorderLight.copy(alpha = 0.5f),
                                    contentColor = Color.White,
                                    disabledContentColor = SlateTextMuted.copy(alpha = 0.5f)
                                ),
                                elevation = null
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Check In",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Check Out Button
                            Button(
                                onClick = onCheckOut,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .testTag("check_out_button"),
                                enabled = isCheckedIn,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RedAlert,
                                    disabledContainerColor = SlateBorderLight.copy(alpha = 0.5f),
                                    contentColor = Color.White,
                                    disabledContentColor = SlateTextMuted.copy(alpha = 0.5f)
                                ),
                                elevation = null
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Check Out",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    item {
                        // Real-time Cloud Synced Status card (Google Sheets integration banner)
                        val unsyncedCount = activeUserLogs.count { !it.isSynced }
                        val allSynced = unsyncedCount == 0
                        val syncBg = if (allSynced) GreenSuccessBg else OrangeWarning.copy(alpha = 0.08f)
                        val syncBorder = if (allSynced) GreenSuccess.copy(alpha = 0.2f) else OrangeWarning.copy(alpha = 0.2f)

                        Card(
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSyncTrigger() }
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = syncBg),
                            border = BorderStroke(1.dp, syncBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (allSynced) Icons.Default.CheckCircle else Icons.Default.Warning,
                                        contentDescription = "Sync state",
                                        tint = if (allSynced) GreenSuccess else OrangeWarning,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = if (allSynced) "Synced with Cloud Registry" else "Offline Queue Active",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AerotiveTextMain
                                        )
                                        Text(
                                            text = if (allSynced) "Verified database real-time sync." else "⚠️ $unsyncedCount logs pending sync. Tap to sync.",
                                            fontSize = 9.sp,
                                            color = SlateTextMuted
                                        )
                                    }
                                }

                                if (isSyncing) {
                                    Text(
                                        text = "SYNCING...",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AerotiveBlue
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Force Sync",
                                        tint = SlateTextMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    item {
                        // Live physical details / GPS Card
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, SlateBorderLight),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .background(SlateFooterBg, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = "GPS Location",
                                        tint = AerotiveBlue,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Live GPS Location",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateTextMuted
                                    )
                                    Text(
                                        text = latestAddress,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = AerotiveTextMain,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    item {
                        // Keep App Active 24h Instruction Card
                        val context = LocalContext.current
                        var showActiveTips by remember { mutableStateOf(false) }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = if (showActiveTips) SlateFooterBg else Color.White),
                            border = BorderStroke(1.dp, SlateBorderLight)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showActiveTips = !showActiveTips },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .background(AerotiveBlue.copy(alpha = 0.1f), CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = "Active 24h Info",
                                                tint = AerotiveBlue,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = "Keep App Active 24h",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = AerotiveTextMain
                                            )
                                            Text(
                                                text = "২৪ ঘণ্টা সচল রাখতে ক্লিক করুন (Show/Hide)",
                                                fontSize = 9.sp,
                                                color = SlateTextMuted
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (showActiveTips) Icons.Default.Lock else Icons.Default.Settings,
                                        contentDescription = "Expand Status",
                                        tint = SlateTextMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }

                                if (showActiveTips) {
                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = "To keep live location tracking active 24h / ২৪ ঘণ্টা সচল রাখার বিশেষ নিয়মসমূহ:",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AerotiveTextMain,
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    )

                                    val tips = listOf(
                                        "1. Disable Battery Optimization: Select \"Unrestricted\" or \"Don't Optimize\" in settings.\n(ব্যাটারি অপ্টিমাইজেশন বন্ধ করে 'Unrestricted' সিলেক্ট করুন)।",
                                        "2. Lock the App in Recent Apps: Open recent screen, tap & hold app, click 'Lock'.\n(রিসেন্ট অ্যাপস স্ক্রিন থেকে অ্যাপটিতে লক আইকন অন করুন)।",
                                        "3. Do Not Clear Notification: Keep the top icon running to prevent sleep.\n(নোটিফিকেশন বার থেকে নোটিফিকেশন সরাবেন না)।"
                                    )

                                    tips.forEach { tip ->
                                        Text(
                                            text = tip,
                                            fontSize = 9.sp,
                                            color = SlateTextMuted,
                                            modifier = Modifier.padding(bottom = 4.dp),
                                            lineHeight = 12.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Button(
                                        onClick = {
                                            try {
                                                val intent = android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                                context.startActivity(intent)
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Settings screen cannot be opened. Go manually to Settings > Open App Battery Settings.", Toast.LENGTH_LONG).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AerotiveBlue),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Open Battery Settings / ব্যাটারি সেটিংসে যান", fontSize = 10.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))

                        // History Header and CSV Export Button
                        val context = LocalContext.current
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Your Log History (Today)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AerotiveTextMain
                            )

                            if (activeUserLogs.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(AerotiveBlue.copy(alpha = 0.08f))
                                        .clickable { exportLogsToCsv(context, employeeName, activeUserLogs) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Export Excel Sheet",
                                        tint = AerotiveBlue,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Excel Sheet",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AerotiveBlue
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    if (activeUserLogs.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(0.5f)) {
                                    Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(24.dp), tint = SlateTextMuted)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "No registrations today.",
                                        fontSize = 11.sp,
                                        color = SlateTextMuted
                                    )
                                }
                            }
                        }
                    } else {
                        items(activeUserLogs) { item ->
                            HistoryLogItem(item = item)
                        }
                    }
                }
            } else {
                // TAB 1: 2nd screen "Employee" - shows Employee present and absent status beautifully!
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    item {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(
                                text = "Employee Registry",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateTextMuted
                            )
                            Text(
                                text = "কর্মচারী তথ্য ও উপস্থিতি",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = AerotiveTextMain
                            )
                        }
                    }

                    item {
                        // Present or Absent Status Card
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, SlateBorderLight),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(
                                    painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.aerotive_logo),
                                    contentDescription = "Employee Profile",
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                Text(
                                    text = employeeName,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AerotiveTextMain
                                )

                                Text(
                                    text = "ID: $employeeId",
                                    fontSize = 11.sp,
                                    color = SlateTextMuted,
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                // Presence Status Core Badge
                                val presenceTextEn = if (isCheckedIn) "PRESENT" else "ABSENT"
                                val presenceTextBn = if (isCheckedIn) "উপস্থিত (অনডিউটি)" else "অনুপস্থিত (অফডিউটি)"
                                val presenceBgColor = if (isCheckedIn) GreenSuccess.copy(alpha = 0.12f) else RedAlert.copy(alpha = 0.12f)
                                val presenceBorderColor = if (isCheckedIn) GreenSuccess.copy(alpha = 0.3f) else RedAlert.copy(alpha = 0.3f)
                                val presenceLeadColor = if (isCheckedIn) GreenSuccess else RedAlert

                                Card(
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = presenceBgColor),
                                    border = BorderStroke(1.dp, presenceBorderColor),
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(presenceLeadColor, CircleShape)
                                        )
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = presenceTextEn,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = presenceLeadColor,
                                                letterSpacing = 0.5.sp
                                            )
                                            Text(
                                                text = presenceTextBn,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = presenceLeadColor
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = if (isCheckedIn) "You completed 'Check In'. Location tracker is active on this device." else "You are not logged in for duty. Please perform 'Check In'.",
                                    fontSize = 11.sp,
                                    color = SlateTextMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }

                    item {
                        // Employee Info Details Table List Card
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, SlateBorderLight)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "System Information / সিস্টেম তথ্য",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AerotiveTextMain,
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )

                                ItemDetailRow("Department", "Tours & Travels Tracking")
                                ItemDetailRow("Sync Server", "Google Sheets Cloud")
                                ItemDetailRow("Status Track", if (isCheckedIn) "Active Tracking Running" else "Deactivated")
                                ItemDetailRow("Latest Lat", if (isCheckedIn) String.format("%.6f", latestLat) else "No signal")
                                ItemDetailRow("Latest Lng", if (isCheckedIn) String.format("%.6f", latestLng) else "No signal")
                            }
                        }
                    }
                }
            }

            // Foreground Service Footer matching Clean Minimalism HTML exactly
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateFooterBg)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(AerotiveBlue, CircleShape)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Aerotive Background Service Active",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium,
                        color = SlateTextMuted
                    )
                }
                Text(
                    text = "v2.5.0",
                    fontSize = 9.sp,
                    color = SlateTextMuted
                )
            }
        }
    }
}

@Composable
fun ItemDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = SlateTextMuted
        )
        Text(
            text = value,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = AerotiveTextMain
        )
    }
}

@Composable
private fun h1Title() {
    Text(
        text = "Aerotive",
        style = MaterialTheme.typography.titleLarge.copy(
            fontWeight = FontWeight.Bold,
            color = AerotiveBlue,
            letterSpacing = 0.5.sp
        )
    )
}

@Composable
fun HistoryLogItem(item: AttendanceRecord) {
    val isIn = item.actionType == "CHECK_IN"
    val badgeColor = if (isIn) GreenSuccess else RedAlert

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, SlateBorderLight),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(badgeColor.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isIn) "IN" else "OUT",
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.gpsLocationName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = AerotiveTextMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.formattedTime,
                    fontSize = 11.sp,
                    color = SlateTextMuted
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (item.isSynced) GreenSuccess.copy(alpha = 0.08f) else SlateFooterBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (item.isSynced) "Synced" else "Offline",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isSynced) GreenSuccess else SlateTextMuted
                )
            }
        }
    }
}

@Composable
fun BorderStroke(width: androidx.compose.ui.unit.Dp, color: Color) = androidx.compose.foundation.BorderStroke(width, color)

@Composable
fun TrackingPulsar(isServiceRunning: Boolean) {
    if (!isServiceRunning) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(SlateFooterBg)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text("TRACKER DEACTIVATED", fontSize = 9.sp, color = SlateTextMuted, fontWeight = FontWeight.Bold)
        }
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "pulsar")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_alpha"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(20.dp)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .scale(pulseScale)
                    .alpha(pulseAlpha)
                    .background(GreenSuccess, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(GreenSuccess, CircleShape)
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Tracking Enabled",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = GreenSuccess
        )
    }
}

fun exportLogsToCsv(context: Context, employeeName: String, logs: List<AttendanceRecord>) {
    if (logs.isEmpty()) {
        Toast.makeText(context, "No logs available to export", Toast.LENGTH_SHORT).show()
        return
    }
    
    val csvHeader = "Log ID,Employee ID,Employee Name,Action,Timestamp (ms),Date Time,Latitude,Longitude,Location,Is Synced\n"
    val csvBody = logs.joinToString("\n") { log ->
        val safeName = log.employeeName.replace("\"", "\"\"")
        val safeLoc = log.gpsLocationName.replace("\"", "\"\"")
        "${log.id},\"${log.userId}\",\"$safeName\",\"${log.actionType}\",${log.timestamp},\"${log.formattedTime}\",${log.latitude},${log.longitude},\"$safeLoc\",${log.isSynced}"
    }
    val csvContent = csvHeader + csvBody

    try {
        val fileName = "Aerotive_Attendance_${employeeName.replace(" ", "_")}_History.csv"
        val file = java.io.File(context.cacheDir, fileName)
        file.writeText(csvContent)

        val uri = androidx.core.content.FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(android.content.Intent.EXTRA_SUBJECT, "Aerotive Attendance History")
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        
        context.startActivity(android.content.Intent.createChooser(intent, "Download / Export CSV Sheet"))
    } catch (e: Exception) {
        e.printStackTrace()
        Toast.makeText(context, "Export failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
    }
}

@Composable
fun GoogleSheetsSettingsDialog(
    onDismissRequest: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("aerotive_prefs", Context.MODE_PRIVATE) }
    
    var sheetsUrlInput by remember {
        mutableStateOf(
            prefs.getString("key_sheets_url", "https://script.google.com/macros/s/AKfycbzQi2TyO2QJsaCuyf2ZR1m9TCGqEdnY3aVz79CzbXNTZplYbRdu82taZD1ljVeKllywKw/exec") ?: ""
        )
    }
    
    var spreadsheetIdInput by remember {
        mutableStateOf(
            prefs.getString("key_spreadsheet_id", "1ORFfelrOQcQbdheNXFKK_UZZnYmvlxHD8itu9G6GPn8") ?: ""
        )
    }

    var showInstructions by remember { mutableStateOf(false) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            androidx.compose.material3.Button(
                onClick = {
                    val input = spreadsheetIdInput.trim()
                    // Extract Spreadsheet ID from URL if they pasted the whole URL
                    val cleanedId = if (input.contains("/d/")) {
                        input.substringAfter("/d/").substringBefore("/")
                    } else {
                        input
                    }
                    
                    prefs.edit()
                        .putString("key_sheets_url", sheetsUrlInput.trim())
                        .putString("key_spreadsheet_id", cleanedId)
                        .apply()
                        
                    Toast.makeText(context, "Settings saved! / সেটিংস সেভ হয়েছে!", Toast.LENGTH_SHORT).show()
                    onDismissRequest()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AerotiveBlue)
            ) {
                Text("Save / সেভ", color = Color.White)
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismissRequest) {
                Text("Cancel / বাতিল", color = SlateTextMuted)
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = null,
                    tint = AerotiveBlue,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Google Sheets Sync",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = AerotiveTextMain
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Connect your personalized Google Sheet to log check-in/out data in real-time.",
                    fontSize = 13.sp,
                    color = SlateTextMuted,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Text(
                    text = "Google Spreadsheet URL / ID",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AerotiveTextMain,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                
                OutlinedTextField(
                    value = spreadsheetIdInput,
                    onValueChange = { spreadsheetIdInput = it },
                    placeholder = { Text("e.g. https://docs.google.com/spreadsheets/d/...") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    maxLines = 2,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AerotiveBlue,
                        unfocusedBorderColor = SlateBorderLight
                    )
                )

                Text(
                    text = "Apps Script Web App URL",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = AerotiveTextMain,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                
                OutlinedTextField(
                    value = sheetsUrlInput,
                    onValueChange = { sheetsUrlInput = it },
                    placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    maxLines = 2,
                    textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AerotiveBlue,
                        unfocusedBorderColor = SlateBorderLight
                    )
                )

                androidx.compose.material3.TextButton(
                    onClick = { showInstructions = !showInstructions },
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = AerotiveBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (showInstructions) "Hide Setup Guide" else "Show Setup Guide / কিভাবে সংযোগ করবেন?",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AerotiveBlue
                    )
                }

                if (showInstructions) {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = SlateFooterBg),
                        border = BorderStroke(1.dp, SlateBorderLight)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Setup Guide (সহজ নির্দেশিকা):",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AerotiveTextMain,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            val instructions = listOf(
                                "1. Open your Google Spreadsheet.",
                                "2. Click Extensions > Apps Script.",
                                "3. Paste the deployment helper code.",
                                "4. Click Deploy > New Deployment.",
                                "5. Choose Web App, set access to 'Anyone'.",
                                "6. Authorize permissions, copy URL & paste here."
                            )
                            instructions.forEach { step ->
                                Text(
                                    text = step,
                                    fontSize = 11.sp,
                                    color = SlateTextMuted,
                                    modifier = Modifier.padding(bottom = 3.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            
                            Text(
                                text = "Click below to copy custom Apps Script deployment code.",
                                fontSize = 11.sp,
                                color = AerotiveTextMain,
                                fontWeight = FontWeight.Bold
                            )

                            Spacer(modifier = Modifier.height(6.dp))
                            
                            val clipboardManager = LocalClipboardManager.current
                            val scriptCode = """
                            function doPost(e) {
                              try {
                                var data = JSON.parse(e.postData.contents);
                                appendLog(data.userId, data.employeeName, data.action, data.timestamp, data.location, data.spreadsheetId);
                                return ContentService.createTextOutput("SUCCESS").setMimeType(ContentService.MimeType.TEXT);
                              } catch (err) {
                                return ContentService.createTextOutput("ERROR: " + err.message).setMimeType(ContentService.MimeType.TEXT);
                              }
                            }

                            function doGet(e) {
                              try {
                                var userId = e.parameter.userId;
                                var employeeName = e.parameter.employeeName;
                                var action = e.parameter.action;
                                var timestamp = e.parameter.timestamp;
                                var location = e.parameter.location;
                                var spreadsheetId = e.parameter.spreadsheetId;
                                appendLog(userId, employeeName, action, timestamp, location, spreadsheetId);
                                return ContentService.createTextOutput("SUCCESS").setMimeType(ContentService.MimeType.TEXT);
                              } catch (err) {
                                return ContentService.createTextOutput("ERROR: " + err.message).setMimeType(ContentService.MimeType.TEXT);
                              }
                            }

                            function appendLog(userId, employeeName, action, timestamp, location, spreadsheetId) {
                              var id = spreadsheetId || "1ORFfelrOQcQbdheNXFKK_UZZnYmvlxHD8itu9G6GPn8";
                              var sheet = SpreadsheetApp.openById(id).getActiveSheet();
                              sheet.appendRow([userId, employeeName, action, timestamp, location]);
                            }
                            """.trimIndent()

                            androidx.compose.material3.Button(
                                onClick = {
                                    clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(scriptCode))
                                    Toast.makeText(context, "Script code copied!", Toast.LENGTH_SHORT).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AerotiveBlue.copy(alpha = 0.1f), contentColor = AerotiveBlue),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Copy Script Code", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
        containerColor = Color.White,
        shape = RoundedCornerShape(24.dp)
    )
}

