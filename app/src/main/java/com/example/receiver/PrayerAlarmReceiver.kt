package com.example.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.NamazLockApp
import com.example.service.LockOverlayService
import com.example.ui.lock.LockActivity
import com.example.util.AdhanPlayer

class PrayerAlarmReceiver : BroadcastReceiver {

    constructor() : super()

    companion object {
        const val ACTION_LOCK_PRAYER = "com.aistudio.namazlock.ACTION_LOCK_PRAYER"
        const val ACTION_WARNING_PRAYER = "com.aistudio.namazlock.ACTION_WARNING_PRAYER"
        const val ACTION_UNLOCK_PRAYER = "com.aistudio.namazlock.ACTION_UNLOCK_PRAYER"

        const val EXTRA_PRAYER_NAME = "extra_prayer_name"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val prayerName = intent.getStringExtra(EXTRA_PRAYER_NAME) ?: "Salah"

        when (intent.action) {
            ACTION_WARNING_PRAYER -> {
                AdhanPlayer.playWarningAlert(context)
                showWarningNotification(context, prayerName)
            }
            ACTION_LOCK_PRAYER -> {
                AdhanPlayer.playPrayerAlert(context)
                triggerLock(context, prayerName)
            }
            ACTION_UNLOCK_PRAYER -> {
                val serviceIntent = Intent(context, LockOverlayService::class.java).apply {
                    action = LockOverlayService.ACTION_HIDE_OVERLAY
                }
                context.startService(serviceIntent)
            }
        }
    }

    private fun showWarningNotification(context: Context, prayerName: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = NamazLockApp.CHANNEL_WARNING_ID

        val openIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Salah in 2 Minutes: $prayerName")
            .setContentText("Phone will automatically lock for prayer focus in 2 minutes.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(1001, notification)
    }

    private fun triggerLock(context: Context, prayerName: String) {
        // 1. Try launching LockOverlayService if overlay permission granted
        val serviceIntent = Intent(context, LockOverlayService::class.java).apply {
            action = LockOverlayService.ACTION_SHOW_OVERLAY
            putExtra(EXTRA_PRAYER_NAME, prayerName)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }

        // 2. Also start LockActivity directly for immediate full-screen immersion
        val lockActivityIntent = Intent(context, LockActivity::class.java).apply {
            putExtra(EXTRA_PRAYER_NAME, prayerName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        context.startActivity(lockActivityIntent)
    }
}
