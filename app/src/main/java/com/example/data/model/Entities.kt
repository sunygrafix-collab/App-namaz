package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class PrayerName(val title: String) {
    FAJR("Fajr"),
    DHUHR("Dhuhr"),
    ASR("Asr"),
    MAGHRIB("Maghrib"),
    ISHA("Isha")
}

enum class PrayerStatus {
    PENDING,
    COMPLETED,
    MISSED,
    SNOOZED
}

@Entity(tableName = "prayer_records")
data class PrayerRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val dateString: String, // "YYYY-MM-DD"
    val prayerName: String, // "FAJR", "DHUHR", etc.
    val scheduledTimeMs: Long,
    val status: String = PrayerStatus.PENDING.name,
    val completedAtMs: Long? = null,
    val lockDurationMinutes: Int = 15
)

@Entity(tableName = "user_settings")
data class UserSettings(
    @PrimaryKey
    val id: Int = 1,
    val calculationMethod: String = "KARACHI",
    val juristicMethod: String = "HANAFI",
    val lockDurationMinutes: Int = 15,
    val emergencyPin: String = "1234",
    val fajrLockEnabled: Boolean = true,
    val dhuhrLockEnabled: Boolean = true,
    val asrLockEnabled: Boolean = true,
    val maghribLockEnabled: Boolean = true,
    val ishaLockEnabled: Boolean = true,
    val adhanSoundEnabled: Boolean = true,
    val advanceWarningEnabled: Boolean = true,
    val motionDetectionEnabled: Boolean = true,
    val manualCityName: String = "Karachi, Pakistan",
    val latitude: Double = 24.8607,
    val longitude: Double = 67.0011,
    val snoozeCountToday: Int = 0,
    val lastSnoozeResetDate: String = ""
)

@Entity(tableName = "ayah_quotes")
data class AyahQuote(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val arabicText: String,
    val englishTranslation: String,
    val reference: String
)
