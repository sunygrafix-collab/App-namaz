package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.NamazLockApp
import com.example.data.PrayerRepository
import com.example.data.model.AyahQuote
import com.example.data.model.UserSettings
import com.example.receiver.PrayerAlarmReceiver
import com.example.scheduler.PrayerScheduler
import com.example.sensor.PrayerPosture
import com.example.ui.lock.LockActivity
import com.example.ui.lock.LockScreenContent
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class LockOverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    companion object {
        const val ACTION_SHOW_OVERLAY = "action_show_overlay"
        const val ACTION_HIDE_OVERLAY = "action_hide_overlay"
        private const val NOTIFICATION_ID = 2001
    }

    private val serviceScope = CoroutineScope(Dispatchers.Main)
    private lateinit var windowManager: WindowManager
    private var overlayComposeView: ComposeView? = null
    private lateinit var repository: PrayerRepository
    private lateinit var scheduler: PrayerScheduler

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        repository = PrayerRepository(this)
        scheduler = PrayerScheduler(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_SHOW_OVERLAY
        val prayerName = intent?.getStringExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME) ?: "Salah"

        if (action == ACTION_HIDE_OVERLAY) {
            removeOverlay()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        // Start foreground notification immediately
        startForeground(NOTIFICATION_ID, buildNotification(prayerName))

        // Show window manager overlay if permitted
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this)) {
            showOverlay(prayerName)
        } else {
            // Overlay permission missing - fallback to launching fullscreen LockActivity
            val lockIntent = Intent(this, LockActivity::class.java).apply {
                putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME, prayerName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(lockIntent)
        }

        return START_NOT_STICKY
    }

    private fun showOverlay(prayerName: String) {
        if (overlayComposeView != null) return

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@LockOverlayService)
            setViewTreeSavedStateRegistryOwner(this@LockOverlayService)
            setContent {
                MyApplicationTheme {
                    val settingsFlow = repository.getSettingsFlow()
                    val settings by settingsFlow.collectAsState(initial = UserSettings())
                    val currentSettings = settings ?: UserSettings()

                    var ayahQuote by remember {
                        mutableStateOf<AyahQuote?>(null)
                    }

                    LaunchedEffect(Unit) {
                        ayahQuote = repository.getRandomAyah()
                    }

                    LockScreenContent(
                        prayerName = prayerName,
                        totalDurationMinutes = currentSettings.lockDurationMinutes,
                        initialRemainingSeconds = (currentSettings.lockDurationMinutes * 60L).coerceAtLeast(60L),
                        ayahQuote = ayahQuote,
                        currentPosture = PrayerPosture.WAITING,
                        correctEmergencyPin = currentSettings.emergencyPin,
                        snoozeAvailable = currentSettings.snoozeCountToday < 2,
                        snoozeCount = currentSettings.snoozeCountToday,
                        onCompletePrayer = {
                            serviceScope.launch {
                                repository.markPrayerCompleted(repository.getTodayDateString(), prayerName)
                                removeOverlay()
                                stopForeground(STOP_FOREGROUND_REMOVE)
                                stopSelf()
                            }
                        },
                        onSnooze = {
                            serviceScope.launch {
                                val updated = currentSettings.copy(snoozeCountToday = currentSettings.snoozeCountToday + 1)
                                repository.updateSettings(updated)
                                repository.markPrayerSnoozed(repository.getTodayDateString(), prayerName)
                                scheduler.scheduleSnooze(prayerName, 5)
                                removeOverlay()
                                stopForeground(STOP_FOREGROUND_REMOVE)
                                stopSelf()
                            }
                        },
                        onEmergencyUnlock = {
                            removeOverlay()
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    )
                }
            }
        }

        try {
            windowManager.addView(composeView, layoutParams)
            overlayComposeView = composeView
        } catch (e: Exception) {
            e.printStackTrace()
            // If window manager addView fails, launch LockActivity
            val lockIntent = Intent(this, LockActivity::class.java).apply {
                putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME, prayerName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(lockIntent)
        }
    }

    private fun removeOverlay() {
        overlayComposeView?.let {
            try {
                windowManager.removeView(it)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            overlayComposeView = null
        }
    }

    private fun buildNotification(prayerName: String): Notification {
        val openIntent = Intent(this, LockActivity::class.java).apply {
            putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME, prayerName)
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            202,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NamazLockApp.CHANNEL_LOCK_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Namaz Lock Active: $prayerName")
            .setContentText("Focusing on Salah prayer. Tap to open lock screen.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        removeOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        serviceScope.cancel()
    }
}
