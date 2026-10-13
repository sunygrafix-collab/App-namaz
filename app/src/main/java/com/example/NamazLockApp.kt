package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.AppDatabase
import com.example.scheduler.PrayerScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NamazLockApp : Application() {

    companion object {
        const val CHANNEL_LOCK_ID = "namaz_lock_active_channel"
        const val CHANNEL_WARNING_ID = "namaz_lock_warning_channel"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()

        // Initialize Database and schedule prayer alarms
        CoroutineScope(Dispatchers.IO).launch {
            AppDatabase.getInstance(this@NamazLockApp)
            PrayerScheduler(this@NamazLockApp).scheduleAllPrayers()
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            val lockChannel = NotificationChannel(
                CHANNEL_LOCK_ID,
                "Namaz Lock Active Service",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifies when phone is locked during Salah prayer times"
                setShowBadge(true)
            }

            val warningChannel = NotificationChannel(
                CHANNEL_WARNING_ID,
                "Prayer 2-Minute Warning",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Advance warning alerts before phone enters prayer lock"
                enableVibration(true)
            }

            notificationManager.createNotificationChannel(lockChannel)
            notificationManager.createNotificationChannel(warningChannel)
        }
    }
}
