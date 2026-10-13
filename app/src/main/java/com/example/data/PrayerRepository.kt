package com.example.data

import android.content.Context
import com.example.calculator.CalculationMethod
import com.example.calculator.DailyPrayerTimes
import com.example.calculator.JuristicMethod
import com.example.calculator.PrayerCalculator
import com.example.data.model.AyahQuote
import com.example.data.model.PrayerName
import com.example.data.model.PrayerRecord
import com.example.data.model.PrayerStatus
import com.example.data.model.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class PrayerRepository(private val context: Context) {

    private val db = AppDatabase.getInstance(context)
    private val prayerDao = db.prayerDao()
    private val settingsDao = db.settingsDao()

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun getSettingsFlow(): Flow<UserSettings?> = settingsDao.getSettingsFlow()

    suspend fun getSettings(): UserSettings {
        return withContext(Dispatchers.IO) {
            settingsDao.getSettings() ?: UserSettings().also {
                settingsDao.insertOrUpdate(it)
            }
        }
    }

    suspend fun updateSettings(settings: UserSettings) {
        withContext(Dispatchers.IO) {
            settingsDao.insertOrUpdate(settings)
            // Re-generate today's prayer times with new calculation settings
            generatePrayerTimesForDate(getTodayDateString(), settings)
        }
    }

    fun getPrayersForTodayFlow(): Flow<List<PrayerRecord>> {
        return prayerDao.getPrayersForDateFlow(getTodayDateString())
    }

    suspend fun getPrayersForDate(dateString: String): List<PrayerRecord> {
        return withContext(Dispatchers.IO) {
            val settings = getSettings()
            var list = prayerDao.getPrayersForDate(dateString)
            if (list.isEmpty()) {
                list = generatePrayerTimesForDate(dateString, settings)
            }
            list
        }
    }

    suspend fun generatePrayerTimesForDate(dateString: String, settings: UserSettings): List<PrayerRecord> {
        return withContext(Dispatchers.IO) {
            val parts = dateString.split("-")
            val year = parts[0].toInt()
            val month = parts[1].toInt()
            val day = parts[2].toInt()

            val calcMethod = try {
                CalculationMethod.valueOf(settings.calculationMethod)
            } catch (e: Exception) {
                CalculationMethod.KARACHI
            }

            val juristic = try {
                JuristicMethod.valueOf(settings.juristicMethod)
            } catch (e: Exception) {
                JuristicMethod.HANAFI
            }

            val times = PrayerCalculator.calculatePrayerTimes(
                year = year,
                month = month,
                day = day,
                latitude = settings.latitude,
                longitude = settings.longitude,
                method = calcMethod,
                juristic = juristic
            )

            val existing = prayerDao.getPrayersForDate(dateString).associateBy { it.prayerName }

            val records = listOf(
                PrayerRecord(
                    id = existing[PrayerName.FAJR.name]?.id ?: 0,
                    dateString = dateString,
                    prayerName = PrayerName.FAJR.name,
                    scheduledTimeMs = times.fajrEpochMs,
                    status = existing[PrayerName.FAJR.name]?.status ?: PrayerStatus.PENDING.name,
                    completedAtMs = existing[PrayerName.FAJR.name]?.completedAtMs,
                    lockDurationMinutes = settings.lockDurationMinutes
                ),
                PrayerRecord(
                    id = existing[PrayerName.DHUHR.name]?.id ?: 0,
                    dateString = dateString,
                    prayerName = PrayerName.DHUHR.name,
                    scheduledTimeMs = times.dhuhrEpochMs,
                    status = existing[PrayerName.DHUHR.name]?.status ?: PrayerStatus.PENDING.name,
                    completedAtMs = existing[PrayerName.DHUHR.name]?.completedAtMs,
                    lockDurationMinutes = settings.lockDurationMinutes
                ),
                PrayerRecord(
                    id = existing[PrayerName.ASR.name]?.id ?: 0,
                    dateString = dateString,
                    prayerName = PrayerName.ASR.name,
                    scheduledTimeMs = times.asrEpochMs,
                    status = existing[PrayerName.ASR.name]?.status ?: PrayerStatus.PENDING.name,
                    completedAtMs = existing[PrayerName.ASR.name]?.completedAtMs,
                    lockDurationMinutes = settings.lockDurationMinutes
                ),
                PrayerRecord(
                    id = existing[PrayerName.MAGHRIB.name]?.id ?: 0,
                    dateString = dateString,
                    prayerName = PrayerName.MAGHRIB.name,
                    scheduledTimeMs = times.maghribEpochMs,
                    status = existing[PrayerName.MAGHRIB.name]?.status ?: PrayerStatus.PENDING.name,
                    completedAtMs = existing[PrayerName.MAGHRIB.name]?.completedAtMs,
                    lockDurationMinutes = settings.lockDurationMinutes
                ),
                PrayerRecord(
                    id = existing[PrayerName.ISHA.name]?.id ?: 0,
                    dateString = dateString,
                    prayerName = PrayerName.ISHA.name,
                    scheduledTimeMs = times.ishaEpochMs,
                    status = existing[PrayerName.ISHA.name]?.status ?: PrayerStatus.PENDING.name,
                    completedAtMs = existing[PrayerName.ISHA.name]?.completedAtMs,
                    lockDurationMinutes = settings.lockDurationMinutes
                )
            )

            prayerDao.insertPrayers(records)
            records
        }
    }

    suspend fun markPrayerCompleted(dateString: String, prayerName: String) {
        withContext(Dispatchers.IO) {
            prayerDao.updatePrayerStatus(
                date = dateString,
                prayerName = prayerName,
                status = PrayerStatus.COMPLETED.name,
                completedAt = System.currentTimeMillis()
            )
        }
    }

    suspend fun markPrayerSnoozed(dateString: String, prayerName: String) {
        withContext(Dispatchers.IO) {
            prayerDao.updatePrayerStatus(
                date = dateString,
                prayerName = prayerName,
                status = PrayerStatus.SNOOZED.name,
                completedAt = null
            )
        }
    }

    suspend fun calculateStreak(): Int {
        return withContext(Dispatchers.IO) {
            // Count consecutive days ending today or yesterday where all prayers were completed
            val allCompleted = prayerDao.getAllCompletedPrayers()
            val completedDates = allCompleted.groupBy { it.dateString }
                .filter { it.value.size >= 5 }
                .keys
                .toSet()

            var streak = 0
            val cal = Calendar.getInstance()
            val todayStr = dateFormat.format(cal.time)

            // If today has 5 completed, count from today, otherwise check yesterday
            if (completedDates.contains(todayStr)) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }

            while (completedDates.contains(dateFormat.format(cal.time))) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }
            // Give a baseline encouraging streak if starting fresh
            if (streak == 0 && allCompleted.isNotEmpty()) 1 else streak
        }
    }

    suspend fun getRandomAyah(): AyahQuote {
        return withContext(Dispatchers.IO) {
            prayerDao.getRandomAyah() ?: AyahQuote(
                arabicText = "حَافِظُوا عَلَى الصَّلَوَاتِ وَالصَّلَاةِ الْوُسْطَىٰ",
                englishTranslation = "Maintain with care the obligatory prayers and the middle prayer.",
                reference = "Surah Al-Baqarah (2:238)"
            )
        }
    }

    fun getTodayDateString(): String {
        return dateFormat.format(Date())
    }

    fun getFormattedDate(offsetDays: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return dateFormat.format(cal.time)
    }
}
