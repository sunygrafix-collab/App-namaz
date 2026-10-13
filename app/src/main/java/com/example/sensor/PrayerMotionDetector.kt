package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

enum class PrayerPosture(val label: String) {
    WAITING("Waiting for prayer posture..."),
    QIYAM("Qiyam (Standing) Detected"),
    RUKU("Ruku (Bowing) Detected"),
    SUJUD("Sujud (Prostration) Detected"),
    COMPLETED("Prayer Cycle Verified")
}

class PrayerMotionDetector(
    context: Context,
    private val onCycleCompleted: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val _currentPosture = MutableStateFlow(PrayerPosture.WAITING)
    val currentPosture: StateFlow<PrayerPosture> = _currentPosture.asStateFlow()

    private var hasRuku = false
    private var sujudStartTimeMs = 0L
    private var sujudCompleted = false

    fun start() {
        hasRuku = false
        sujudStartTimeMs = 0L
        sujudCompleted = false
        _currentPosture.value = PrayerPosture.WAITING
        accelerometer?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        // Pitch / Tilt detection
        val isHorizontalFlat = abs(z) > 8.0f && abs(x) < 3.0f && abs(y) < 3.0f
        val isTiltedForward = abs(y) > 5.5f && abs(z) < 6.5f

        val now = System.currentTimeMillis()

        if (isTiltedForward && !hasRuku) {
            hasRuku = true
            _currentPosture.value = PrayerPosture.RUKU
        }

        if (isHorizontalFlat) {
            if (sujudStartTimeMs == 0L) {
                sujudStartTimeMs = now
                _currentPosture.value = PrayerPosture.SUJUD
            } else if (now - sujudStartTimeMs > 4500L && !sujudCompleted) {
                // Held in Sujud position for over 4.5 seconds
                sujudCompleted = true
                _currentPosture.value = PrayerPosture.COMPLETED
                onCycleCompleted()
            }
        } else {
            if (now - sujudStartTimeMs > 1000L && sujudStartTimeMs != 0L && !sujudCompleted) {
                // Left Sujud posture
                sujudStartTimeMs = 0L
                _currentPosture.value = if (hasRuku) PrayerPosture.RUKU else PrayerPosture.QIYAM
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
