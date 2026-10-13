package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.data.PrayerRepository
import com.example.data.model.PrayerRecord
import com.example.data.model.PrayerStatus
import com.example.data.model.UserSettings
import com.example.scheduler.PrayerScheduler
import com.example.ui.home.HomeScreen
import com.example.ui.qibla.QiblaScreen
import com.example.ui.schedule.ScheduleScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.IslamicGreenPrimary
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.tracker.TrackerScreen
import kotlinx.coroutines.launch

enum class Screen(val title: String, val icon: ImageVector, val tag: String) {
    HOME("Home", Icons.Default.Home, "nav_item_home"),
    SCHEDULE("Schedule", Icons.Default.CalendarToday, "nav_item_schedule"),
    QIBLA("Qibla", Icons.Default.Explore, "nav_item_qibla"),
    TRACKER("Tracker", Icons.Default.Leaderboard, "nav_item_tracker"),
    SETTINGS("Settings", Icons.Default.Settings, "nav_item_settings")
}

class MainActivity : ComponentActivity() {

    private lateinit var repository: PrayerRepository
    private lateinit var scheduler: PrayerScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = PrayerRepository(this)
        scheduler = PrayerScheduler(this)

        setContent {
            MyApplicationTheme {
                var currentScreen by remember { mutableStateOf(Screen.HOME) }

                // Collect settings and today's prayers
                val settingsFlow = remember { repository.getSettingsFlow() }
                val currentSettings by settingsFlow.collectAsState(initial = UserSettings())
                val settings = currentSettings ?: UserSettings()

                val prayersFlow = remember { repository.getPrayersForTodayFlow() }
                val todayPrayers by prayersFlow.collectAsState(initial = emptyList())

                var streakCount by remember { mutableIntStateOf(1) }

                // Load initial data and update schedule
                LaunchedEffect(Unit) {
                    val todayStr = repository.getTodayDateString()
                    val s = repository.getSettings()
                    repository.generatePrayerTimesForDate(todayStr, s)
                    streakCount = repository.calculateStreak()
                    scheduler.scheduleAllPrayers()
                }

                // Request Permissions on launch if needed
                val permissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    lifecycleScope.launch {
                        scheduler.scheduleAllPrayers()
                    }
                }

                LaunchedEffect(Unit) {
                    val permissions = mutableListOf<String>()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                        permissions.add(Manifest.permission.ACCESS_FINE_LOCATION)
                        permissions.add(Manifest.permission.ACCESS_COARSE_LOCATION)
                    }
                    if (permissions.isNotEmpty()) {
                        permissionLauncher.launch(permissions.toTypedArray())
                    }
                }

                // Handle system back navigation
                if (currentScreen != Screen.HOME) {
                    BackHandler {
                        currentScreen = Screen.HOME
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = {
                        NavigationBar(
                            modifier = Modifier
                                .navigationBarsPadding()
                                .testTag("main_bottom_nav"),
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = NavigationBarDefaults.Elevation
                        ) {
                            Screen.values().forEach { screen ->
                                val selected = currentScreen == screen
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentScreen = screen },
                                    icon = {
                                        Icon(
                                            imageVector = screen.icon,
                                            contentDescription = screen.title
                                        )
                                    },
                                    label = { Text(screen.title) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = GoldAccent,
                                        indicatorColor = IslamicGreenPrimary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(screen.tag)
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentScreen) {
                            Screen.HOME -> {
                                HomeScreen(
                                    prayers = todayPrayers,
                                    settings = settings,
                                    streakCount = streakCount,
                                    onTogglePrayerStatus = { prayer ->
                                        lifecycleScope.launch {
                                            val newStatus = if (prayer.status == PrayerStatus.COMPLETED.name) {
                                                PrayerStatus.PENDING.name
                                            } else {
                                                PrayerStatus.COMPLETED.name
                                            }
                                            if (newStatus == PrayerStatus.COMPLETED.name) {
                                                repository.markPrayerCompleted(prayer.dateString, prayer.prayerName)
                                            } else {
                                                repository.markPrayerSnoozed(prayer.dateString, prayer.prayerName)
                                            }
                                            streakCount = repository.calculateStreak()
                                        }
                                    },
                                    onNavigateToQibla = { currentScreen = Screen.QIBLA },
                                    onNavigateToTracker = { currentScreen = Screen.TRACKER },
                                    onNavigateToSettings = { currentScreen = Screen.SETTINGS }
                                )
                            }

                            Screen.SCHEDULE -> {
                                ScheduleScreen(
                                    currentSettings = settings,
                                    onCitySelected = { city ->
                                        lifecycleScope.launch {
                                            val updated = settings.copy(
                                                manualCityName = city.name,
                                                latitude = city.lat,
                                                longitude = city.lng
                                            )
                                            repository.updateSettings(updated)
                                            scheduler.scheduleAllPrayers()
                                        }
                                    }
                                )
                            }

                            Screen.QIBLA -> {
                                QiblaScreen(settings = settings)
                            }

                            Screen.TRACKER -> {
                                TrackerScreen(
                                    streakCount = streakCount,
                                    todayPrayers = todayPrayers,
                                    recentPrayers = todayPrayers
                                )
                            }

                            Screen.SETTINGS -> {
                                SettingsScreen(
                                    currentSettings = settings,
                                    onUpdateSettings = { newSettings ->
                                        lifecycleScope.launch {
                                            repository.updateSettings(newSettings)
                                            scheduler.scheduleAllPrayers()
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
