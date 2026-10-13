package com.example

import com.example.calculator.CalculationMethod
import com.example.calculator.JuristicMethod
import com.example.calculator.PrayerCalculator
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testPrayerCalculationReturnsValidTimes() {
        val times = PrayerCalculator.calculatePrayerTimes(
            year = 2026,
            month = 10,
            day = 12,
            latitude = 24.8607,
            longitude = 67.0011,
            method = CalculationMethod.KARACHI,
            juristic = JuristicMethod.HANAFI
        )

        assertTrue("Fajr must precede sunrise", times.fajrEpochMs < times.sunriseEpochMs)
        assertTrue("Sunrise must precede Dhuhr", times.sunriseEpochMs < times.dhuhrEpochMs)
        assertTrue("Dhuhr must precede Asr", times.dhuhrEpochMs < times.asrEpochMs)
        assertTrue("Asr must precede Maghrib", times.asrEpochMs < times.maghribEpochMs)
        assertTrue("Maghrib must precede Isha", times.maghribEpochMs < times.ishaEpochMs)
    }

    @Test
    fun testQiblaBearingFromKarachi() {
        // Karachi bearing towards Kaaba is approximately 268-270 degrees (West)
        val bearing = PrayerCalculator.calculateQiblaBearing(24.8607, 67.0011)
        assertTrue("Karachi Qibla bearing should be around 268 degrees", bearing in 260.0..275.0)
    }
}
