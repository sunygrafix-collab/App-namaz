package com.example.ui.settings

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.calculator.CalculationMethod
import com.example.calculator.JuristicMethod
import com.example.data.model.UserSettings
import com.example.receiver.PrayerAlarmReceiver
import com.example.ui.lock.LockActivity
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.IslamicEmerald
import com.example.ui.theme.SuccessGreen

@Composable
fun SettingsScreen(
    currentSettings: UserSettings,
    onUpdateSettings: (UserSettings) -> Unit
) {
    val context = LocalContext.current
    var showPinDialog by remember { mutableStateOf(false) }
    var tempPin by remember { mutableStateOf("") }
    var showMethodDialog by remember { mutableStateOf(false) }
    var showJuristicDialog by remember { mutableStateOf(false) }

    // Check system permission statuses
    val hasOverlayPerm = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else true
    }

    val hasExactAlarmPerm = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.canScheduleExactAlarms()
        } else true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        // Title
        item {
            Column {
                Text(
                    text = "Namaz Lock Settings",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Configure prayer lock behavior, calculation, and safety triggers",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Test Lock Screen Button
        item {
            Button(
                onClick = {
                    val testIntent = Intent(context, LockActivity::class.java).apply {
                        putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME, "Fajr")
                    }
                    context.startActivity(testIntent)
                },
                colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("btn_settings_test_lock")
            ) {
                Icon(imageVector = Icons.Default.LockOpen, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Test Lock Screen Now", fontWeight = FontWeight.Bold)
            }
        }

        // Lock Duration Section
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Lock Duration",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Phone locks when Salah begins for selected duration",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    val durations = listOf(10, 15, 20, 30)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        durations.forEach { dur ->
                            val isSelected = currentSettings.lockDurationMinutes == dur
                            FilterChip(
                                selected = isSelected,
                                onClick = { onUpdateSettings(currentSettings.copy(lockDurationMinutes = dur)) },
                                label = { Text("${dur}m") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = IslamicEmerald,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Prayer-Specific Lock Toggles
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Lock Per Prayer",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Enable or disable auto-lock for specific prayers",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    SettingSwitchItem("Fajr Lock", currentSettings.fajrLockEnabled) {
                        onUpdateSettings(currentSettings.copy(fajrLockEnabled = it))
                    }
                    SettingSwitchItem("Dhuhr Lock", currentSettings.dhuhrLockEnabled) {
                        onUpdateSettings(currentSettings.copy(dhuhrLockEnabled = it))
                    }
                    SettingSwitchItem("Asr Lock", currentSettings.asrLockEnabled) {
                        onUpdateSettings(currentSettings.copy(asrLockEnabled = it))
                    }
                    SettingSwitchItem("Maghrib Lock", currentSettings.maghribLockEnabled) {
                        onUpdateSettings(currentSettings.copy(maghribLockEnabled = it))
                    }
                    SettingSwitchItem("Isha Lock", currentSettings.ishaLockEnabled) {
                        onUpdateSettings(currentSettings.copy(ishaLockEnabled = it))
                    }
                }
            }
        }

        // Emergency PIN Setup
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        tempPin = currentSettings.emergencyPin
                        showPinDialog = true
                    }
            ) {
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Emergency Unlock PIN",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Current PIN: ${currentSettings.emergencyPin} (Used with 3-tap emergency bypass)",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(imageVector = Icons.Default.Edit, contentDescription = null, tint = GoldAccent)
                }
            }
        }

        // Calculation Method & Juristic Option
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Calculation Settings",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showMethodDialog = true }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Calculation Method", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(currentSettings.calculationMethod, fontSize = 12.sp, color = GoldAccent)
                        }
                        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null)
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showJuristicDialog = true }
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Asr Juristic Method", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(currentSettings.juristicMethod, fontSize = 12.sp, color = GoldAccent)
                        }
                        Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null)
                    }
                }
            }
        }

        // Advance Warning, Adhan, & Sensor Detection
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Alerts & Detection",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    SettingSwitchItem("2-Minute Lock Warning", currentSettings.advanceWarningEnabled) {
                        onUpdateSettings(currentSettings.copy(advanceWarningEnabled = it))
                    }
                    SettingSwitchItem("Adhan Call Audio Melody", currentSettings.adhanSoundEnabled) {
                        onUpdateSettings(currentSettings.copy(adhanSoundEnabled = it))
                    }
                    SettingSwitchItem("Ruku & Sujud Motion Detection", currentSettings.motionDetectionEnabled) {
                        onUpdateSettings(currentSettings.copy(motionDetectionEnabled = it))
                    }
                }
            }
        }

        // Permissions Status & Manager
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "System Permissions",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Critical for reliable automatic locking across all apps",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    PermissionItem(
                        title = "Display Over Other Apps",
                        isGranted = hasOverlayPerm,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            }
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    PermissionItem(
                        title = "Exact Alarms & Timing",
                        isGranted = hasExactAlarmPerm,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            }
                        }
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    PermissionItem(
                        title = "Battery Optimization Whitelist",
                        isGranted = true,
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                context.startActivity(intent)
                            }
                        }
                    )
                }
            }
        }
    }

    // PIN Change Dialog
    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set Emergency PIN") },
            text = {
                OutlinedTextField(
                    value = tempPin,
                    onValueChange = { if (it.length <= 4) tempPin = it },
                    label = { Text("4-digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (tempPin.isNotEmpty()) {
                            onUpdateSettings(currentSettings.copy(emergencyPin = tempPin))
                            showPinDialog = false
                        }
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Calculation Method Selection Dialog
    if (showMethodDialog) {
        AlertDialog(
            onDismissRequest = { showMethodDialog = false },
            title = { Text("Select Calculation Method") },
            text = {
                Column {
                    CalculationMethod.values().forEach { method ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings(currentSettings.copy(calculationMethod = method.name))
                                    showMethodDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentSettings.calculationMethod == method.name,
                                onClick = {
                                    onUpdateSettings(currentSettings.copy(calculationMethod = method.name))
                                    showMethodDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(method.displayName, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }

    // Juristic Method Selection Dialog
    if (showJuristicDialog) {
        AlertDialog(
            onDismissRequest = { showJuristicDialog = false },
            title = { Text("Asr Juristic Method") },
            text = {
                Column {
                    JuristicMethod.values().forEach { juristic ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSettings(currentSettings.copy(juristicMethod = juristic.name))
                                    showJuristicDialog = false
                                }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentSettings.juristicMethod == juristic.name,
                                onClick = {
                                    onUpdateSettings(currentSettings.copy(juristicMethod = juristic.name))
                                    showJuristicDialog = false
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(juristic.displayName, fontSize = 14.sp)
                        }
                    }
                }
            },
            confirmButton = {}
        )
    }
}

@Composable
private fun SettingSwitchItem(title: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = GoldAccent, checkedTrackColor = IslamicEmerald)
        )
    }
}

@Composable
private fun PermissionItem(title: String, isGranted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                text = if (isGranted) "Active & Granted" else "Tap to configure in system settings",
                fontSize = 11.sp,
                color = if (isGranted) SuccessGreen else MaterialTheme.colorScheme.error
            )
        }
        Icon(
            imageVector = if (isGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (isGranted) SuccessGreen else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(20.dp)
        )
    }
}
