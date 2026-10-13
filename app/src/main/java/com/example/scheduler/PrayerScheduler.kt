package com.example.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.data.PrayerRepository
import com.example.data.model.PrayerRecord
import com.example.receiver.PrayerAlarmReceiver

class PrayerScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    suspend fun scheduleAllPrayers() {
        val repo = PrayerRepository(context)
        val settings = repo.getSettings()
        val todayStr = repo.getTodayDateString()
        val tomorrowStr = repo.getFormattedDate(1)

        val todayPrayers = repo.getPrayersForDate(todayStr)
        val tomorrowPrayers = repo.getPrayersForDate(tomorrowStr)

        val allPrayers = todayPrayers + tomorrowPrayers
        val now = System.currentTimeMillis()

        for (prayer in allPrayers) {
            val isEnabled = when (prayer.prayerName) {
                "FAJR" -> settings.fajrLockEnabled
                "DHUHR" -> settings.dhuhrLockEnabled
                "ASR" -> settings.asrLockEnabled
                "MAGHRIB" -> settings.maghribLockEnabled
                "ISHA" -> settings.ishaLockEnabled
                else -> true
            }

            if (!isEnabled) continue

            // 1. Advance warning 2 minutes before
            if (settings.advanceWarningEnabled && prayer.scheduledTimeMs - 120_000L > now) {
                scheduleAlarm(
                    triggerMs = prayer.scheduledTimeMs - 120_000L,
                    action = PrayerAlarmReceiver.ACTION_WARNING_PRAYER,
                    requestCode = (prayer.scheduledTimeMs % 100000).toInt() + 1000,
                    prayerName = prayer.prayerName
                )
            }

            // 2. Lock alarm at scheduled time
            if (prayer.scheduledTimeMs > now) {
                scheduleAlarm(
                    triggerMs = prayer.scheduledTimeMs,
                    action = PrayerAlarmReceiver.ACTION_LOCK_PRAYER,
                    requestCode = (prayer.scheduledTimeMs % 100000).toInt() + 2000,
                    prayerName = prayer.prayerName
                )
            }
        }
    }

    fun scheduleSnooze(prayerName: String, minutes: Int = 5) {
        val triggerMs = System.currentTimeMillis() + (minutes * 60 * 1000L)
        scheduleAlarm(
            triggerMs = triggerMs,
            action = PrayerAlarmReceiver.ACTION_LOCK_PRAYER,
            requestCode = 99991,
            prayerName = prayerName
        )
    }

    fun scheduleAutoUnlock(durationMinutes: Int) {
        val triggerMs = System.currentTimeMillis() + (durationMinutes * 60 * 1000L)
        scheduleAlarm(
            triggerMs = triggerMs,
            action = PrayerAlarmReceiver.ACTION_UNLOCK_PRAYER,
            requestCode = 99992,
            prayerName = "AUTO_UNLOCK"
        )
    }

    private fun scheduleAlarm(
        triggerMs: Long,
        action: String,
        requestCode: Int,
        prayerName: String
    ) {
        val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
            this.action = action
            putExtra(PrayerAlarmReceiver.EXTRA_PRAYER_NAME, prayerName)
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
        } else {
            alarmManager.setExact(AlarmManager.RTC_WAKEUP, triggerMs, pendingIntent)
        }
    }
}
