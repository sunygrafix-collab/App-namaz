package com.example.data.dao

import androidx.room.*
import com.example.data.model.AyahQuote
import com.example.data.model.PrayerRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface PrayerDao {

    @Query("SELECT * FROM prayer_records WHERE dateString = :date ORDER BY scheduledTimeMs ASC")
    fun getPrayersForDateFlow(date: String): Flow<List<PrayerRecord>>

    @Query("SELECT * FROM prayer_records WHERE dateString = :date ORDER BY scheduledTimeMs ASC")
    suspend fun getPrayersForDate(date: String): List<PrayerRecord>

    @Query("SELECT * FROM prayer_records WHERE dateString = :date AND prayerName = :prayerName LIMIT 1")
    suspend fun getPrayer(date: String, prayerName: String): PrayerRecord?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrayers(records: List<PrayerRecord>)

    @Update
    suspend fun updatePrayer(record: PrayerRecord)

    @Query("UPDATE prayer_records SET status = :status, completedAtMs = :completedAt WHERE dateString = :date AND prayerName = :prayerName")
    suspend fun updatePrayerStatus(date: String, prayerName: String, status: String, completedAt: Long?)

    @Query("SELECT * FROM prayer_records ORDER BY scheduledTimeMs DESC LIMIT 100")
    fun getRecentPrayersFlow(): Flow<List<PrayerRecord>>

    @Query("SELECT * FROM prayer_records WHERE status = 'COMPLETED' ORDER BY scheduledTimeMs DESC")
    suspend fun getAllCompletedPrayers(): List<PrayerRecord>

    // Ayah Quotes
    @Query("SELECT * FROM ayah_quotes ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomAyah(): AyahQuote?

    @Query("SELECT COUNT(*) FROM ayah_quotes")
    suspend fun getAyahCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAyahs(ayahs: List<AyahQuote>)
}
