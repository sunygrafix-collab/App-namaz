package com.example.calculator

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.*

enum class CalculationMethod(val displayName: String, val fajrAngle: Double, val ishaAngle: Double, val ishaIntervalMinutes: Int? = null) {
    KARACHI("Univ. of Islamic Sciences, Karachi", 18.0, 18.0),
    MWL("Muslim World League", 18.0, 17.0),
    ISNA("Islamic Society of North America", 15.0, 15.0),
    EGYPT("Egyptian General Authority", 19.5, 17.5),
    MAKKAH("Umm Al-Qura Univ., Makkah", 18.5, 0.0, ishaIntervalMinutes = 90),
    TEHRAN("Institute of Geophysics, Tehran", 17.7, 14.0),
    JAFARI("Shia Ithna-Ashari (Jafari)", 16.0, 14.0)
}

enum class JuristicMethod(val displayName: String, val shadowFactor: Double) {
    SHAFI_STANDARD("Standard (Shafi'i, Maliki, Hanbali)", 1.0),
    HANAFI("Hanafi (Later Asr)", 2.0)
}

data class DailyPrayerTimes(
    val fajrEpochMs: Long,
    val sunriseEpochMs: Long,
    val dhuhrEpochMs: Long,
    val asrEpochMs: Long,
    val maghribEpochMs: Long,
    val ishaEpochMs: Long,
    val qiblaBearingDegrees: Double
)

object PrayerCalculator {

    private const val KAABA_LAT = 21.4225
    private const val KAABA_LNG = 39.8262

    /**
     * Calculates prayer times for a specific calendar day, location, and juristic parameters.
     */
    fun calculatePrayerTimes(
        year: Int,
        month: Int, // 1-12
        day: Int,   // 1-31
        latitude: Double,
        longitude: Double,
        timeZone: TimeZone = TimeZone.getDefault(),
        method: CalculationMethod = CalculationMethod.KARACHI,
        juristic: JuristicMethod = JuristicMethod.HANAFI
    ): DailyPrayerTimes {
        val julianDay = julianDay(year, month, day)
        val d = julianDay - 2451545.0

        // Sun parameters
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sin(Math.toRadians(g)) + 0.020 * sin(Math.toRadians(2 * g)))
        val e = 23.439 - 0.00000036 * d

        val sinDeclination = sin(Math.toRadians(e)) * sin(Math.toRadians(l))
        val declinationRad = asin(sinDeclination)
        val declinationDeg = Math.toDegrees(declinationRad)

        var ra = Math.toDegrees(atan2(cos(Math.toRadians(e)) * sin(Math.toRadians(l)), cos(Math.toRadians(l)))) / 15.0
        ra = fixHour(ra)

        val eqTime = (q / 15.0) - ra
        val tzOffsetHours = timeZone.getOffset(Calendar.getInstance(timeZone).apply {
            set(year, month - 1, day, 12, 0)
        }.timeInMillis) / 3600000.0

        // Solar noon (Dhuhr) in local hours
        val noon = fixHour(12.0 + tzOffsetHours - (longitude / 15.0) - eqTime)

        // Sunrise & Sunset (center of sun -0.833 deg)
        val sunAlt = -0.833
        val sunriseHour = noon - hourAngle(sunAlt, latitude, declinationDeg)
        val sunsetHour = noon + hourAngle(sunAlt, latitude, declinationDeg)

        // Fajr
        val fajrHour = noon - hourAngle(-method.fajrAngle, latitude, declinationDeg)

        // Asr (shadow calculation)
        val asrAltitudeDeg = Math.toDegrees(atan(1.0 / (juristic.shadowFactor + tan(Math.toRadians(abs(latitude - declinationDeg))))))
        val asrHour = noon + hourAngle(asrAltitudeDeg, latitude, declinationDeg)

        // Maghrib
        val maghribHour = sunsetHour + (2.0 / 60.0) // 2 min buffer past sunset

        // Isha
        val ishaHour = if (method.ishaIntervalMinutes != null) {
            maghribHour + (method.ishaIntervalMinutes / 60.0)
        } else {
            noon + hourAngle(-method.ishaAngle, latitude, declinationDeg)
        }

        val qibla = calculateQiblaBearing(latitude, longitude)

        return DailyPrayerTimes(
            fajrEpochMs = toEpochMillis(year, month, day, fajrHour, timeZone),
            sunriseEpochMs = toEpochMillis(year, month, day, sunriseHour, timeZone),
            dhuhrEpochMs = toEpochMillis(year, month, day, noon, timeZone),
            asrEpochMs = toEpochMillis(year, month, day, asrHour, timeZone),
            maghribEpochMs = toEpochMillis(year, month, day, maghribHour, timeZone),
            ishaEpochMs = toEpochMillis(year, month, day, ishaHour, timeZone),
            qiblaBearingDegrees = qibla
        )
    }

    /**
     * Calculates the true bearing towards the Kaaba in Makkah.
     */
    fun calculateQiblaBearing(latitude: Double, longitude: Double): Double {
        val latRad = Math.toRadians(latitude)
        val lngRad = Math.toRadians(longitude)
        val kLatRad = Math.toRadians(KAABA_LAT)
        val kLngRad = Math.toRadians(KAABA_LNG)

        val deltaLng = kLngRad - lngRad
        val y = sin(deltaLng)
        val x = cos(latRad) * tan(kLatRad) - sin(latRad) * cos(deltaLng)
        val bearing = Math.toDegrees(atan2(y, x))
        return (bearing + 360.0) % 360.0
    }

    private fun hourAngle(altitudeDeg: Double, latitudeDeg: Double, declinationDeg: Double): Double {
        val latRad = Math.toRadians(latitudeDeg)
        val decRad = Math.toRadians(declinationDeg)
        val altRad = Math.toRadians(altitudeDeg)

        val cosHA = (sin(altRad) - sin(latRad) * sin(decRad)) / (cos(latRad) * cos(decRad))
        val clampedCos = cosHA.coerceIn(-1.0, 1.0)
        return Math.toDegrees(acos(clampedCos)) / 15.0
    }

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun fixAngle(angle: Double): Double {
        var a = angle % 360.0
        if (a < 0) a += 360.0
        return a
    }

    private fun fixHour(hour: Double): Double {
        var h = hour % 24.0
        if (h < 0) h += 24.0
        return h
    }

    private fun toEpochMillis(year: Int, month: Int, day: Int, hourDecimal: Double, timeZone: TimeZone): Long {
        val totalMinutes = (hourDecimal * 60).roundToInt()
        val hour = totalMinutes / 60
        val minute = totalMinutes % 60
        val cal = Calendar.getInstance(timeZone).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
