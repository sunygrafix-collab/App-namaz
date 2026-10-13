package com.example.ui.lock

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import com.example.MainActivity
import com.example.data.PrayerRepository
import com.example.data.model.AyahQuote
import com.example.data.model.UserSettings
import com.example.receiver.PrayerAlarmReceiver
import com.example.scheduler.PrayerScheduler
import com.example.sensor.PrayerMotionDetector
import com.example.sensor.PrayerPosture
import com.example.service.LockOverlayService
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

class LockActivity : ComponentActivity() {

    private lateinit var repository: PrayerRepository
    private lateinit var scheduler: PrayerScheduler
    private var motionDetector: PrayerMotionDetector? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        repository = PrayerRepository(this)
        scheduler = PrayerScheduler(this)

        configureWindowForLockscreen()

        val prayerName = intent.getStringExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME) ?: "Salah"

        setContent {
            MyApplicationTheme {
                // Prevent dismissing with back button
                BackHandler {
                    // Deliberately consumed to enforce prayer focus
                }

                var settings by remember { mutableStateOf(UserSettings()) }
                var ayahQuote by remember { mutableStateOf<AyahQuote?>(null) }
                var currentPosture by remember { mutableStateOf(PrayerPosture.WAITING) }

                LaunchedEffect(Unit) {
                    val s = repository.getSettings()
                    settings = s
                    ayahQuote = repository.getRandomAyah()

                    if (s.motionDetectionEnabled) {
                        motionDetector = PrayerMotionDetector(this@LockActivity) {
                            lifecycleScope.launch {
                                handlePrayerCompleted(prayerName)
                            }
                        }.also {
                            it.start()
                            lifecycleScope.launch {
                                it.currentPosture.collect { posture ->
                                    currentPosture = posture
                                }
                            }
                        }
                    }
                }

                DisposableEffect(Unit) {
                    onDispose {
                        motionDetector?.stop()
                    }
                }

                val duration = settings.lockDurationMinutes
                val snoozeAllowed = settings.snoozeCountToday < 2

                LockScreenContent(
                    prayerName = prayerName,
                    totalDurationMinutes = duration,
                    initialRemainingSeconds = (duration * 60L).coerceAtLeast(60L),
                    ayahQuote = ayahQuote,
                    currentPosture = currentPosture,
                    correctEmergencyPin = settings.emergencyPin,
                    snoozeAvailable = snoozeAllowed,
                    snoozeCount = settings.snoozeCountToday,
                    onCompletePrayer = {
                        lifecycleScope.launch {
                            handlePrayerCompleted(prayerName)
                        }
                    },
                    onSnooze = {
                        lifecycleScope.launch {
                            val updated = settings.copy(snoozeCountToday = settings.snoozeCountToday + 1)
                            repository.updateSettings(updated)
                            repository.markPrayerSnoozed(repository.getTodayDateString(), prayerName)
                            scheduler.scheduleSnooze(prayerName, 5)
                            stopLockService()
                            finish()
                        }
                    },
                    onEmergencyUnlock = {
                        stopLockService()
                        finish()
                    }
                )
            }
        }
    }

    private suspend fun handlePrayerCompleted(prayerName: String) {
        val todayStr = repository.getTodayDateString()
        repository.markPrayerCompleted(todayStr, prayerName)
        stopLockService()
        finish()
    }

    private fun stopLockService() {
        val stopIntent = Intent(this, LockOverlayService::class.java).apply {
            action = LockOverlayService.ACTION_HIDE_OVERLAY
        }
        startService(stopIntent)
    }

    private fun configureWindowForLockscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            keyguardManager.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    override fun onDestroy() {
        super.onDestroy()
        motionDetector?.stop()
    }
}
