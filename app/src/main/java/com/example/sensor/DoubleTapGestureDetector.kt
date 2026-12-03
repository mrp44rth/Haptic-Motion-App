package com.example.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import com.example.model.GestureSettings
import com.example.model.SensorReading
import com.example.model.TapDetectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * High-performance, low-latency double-tap gesture detector.
 * Analyzes high-frequency rear Z-axis impulse spikes and rejects rotational false positives.
 */
class DoubleTapGestureDetector(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Default),
    private val onDoubleTapDetected: () -> Unit
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroscope: Sensor? = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private var settings: GestureSettings = GestureSettings()

    // State tracking
    private val _sensorReading = MutableStateFlow(SensorReading())
    val sensorReading: StateFlow<SensorReading> = _sensorReading.asStateFlow()

    private var isListening = false
    private var doubleTapCounter = 0

    // Filter variables
    private var gravityX = 0f
    private var gravityY = 0f
    private var gravityZ = 9.8f
    private var prevRawZ = 9.8f
    private var lastSampleTimeNs = 0L

    // Gyroscope tracking for false-positive motion suppression
    private var currentGyroMagnitude = 0f

    // Double tap state machine
    private var currentState = TapDetectionState.IDLE
    private var firstTapTimeMs = 0L
    private var lastTapTimeMs = 0L
    private var lastDoubleTapTimeMs = 0L
    private var currentPeakImpulse = 0f
    private var peakResetTimeMs = 0L

    // Constants
    private val alpha = 0.82f // Low-pass filter smoothing factor
    private val intraTapDebounceMs = 130L // Lockout right after single tap to ignore rebound oscillation
    private val maxAngularVelocityThreshold = 3.2f // Rad/sec threshold for motion rejection

    fun updateSettings(newSettings: GestureSettings) {
        this.settings = newSettings
    }

    fun startListening(): Boolean {
        if (isListening || sensorManager == null || accelerometer == null) return false

        // Register accelerometer with SENSOR_DELAY_GAME (~50Hz - 60Hz) for balanced precision and battery
        val accelSuccess = sensorManager.registerListener(
            this,
            accelerometer,
            SensorManager.SENSOR_DELAY_GAME
        )

        // Register gyroscope if available to eliminate false positives from phone swinging
        gyroscope?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }

        isListening = accelSuccess
        currentState = TapDetectionState.IDLE
        firstTapTimeMs = 0L
        return accelSuccess
    }

    fun stopListening() {
        if (!isListening) return
        sensorManager?.unregisterListener(this)
        isListening = false
        currentState = TapDetectionState.IDLE
        _sensorReading.value = _sensorReading.value.copy(
            tapState = TapDetectionState.IDLE,
            impulseMagnitude = 0f
        )
    }

    fun resetCounter() {
        doubleTapCounter = 0
        _sensorReading.value = _sensorReading.value.copy(doubleTapCount = 0)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val nowMs = SystemClock.elapsedRealtime()

        if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
            val gx = event.values[0]
            val gy = event.values[1]
            val gz = event.values[2]
            currentGyroMagnitude = sqrt(gx * gx + gy * gy + gz * gz)
            return
        }

        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            val rawX = event.values[0]
            val rawY = event.values[1]
            val rawZ = event.values[2]

            // Low-pass filter to isolate gravity
            gravityX = alpha * gravityX + (1 - alpha) * rawX
            gravityY = alpha * gravityY + (1 - alpha) * rawY
            gravityZ = alpha * gravityZ + (1 - alpha) * rawZ

            // High-pass dynamic linear acceleration
            val linearX = rawX - gravityX
            val linearY = rawY - gravityY
            val linearZ = rawZ - gravityZ

            // Instantaneous jerk on Z-axis (rate of change)
            val deltaZ = abs(rawZ - prevRawZ)
            prevRawZ = rawZ

            // Total Z-directed impulse: combination of linear deviation and sharp delta
            val impulse = abs(linearZ) * 0.7f + deltaZ * 0.6f

            // Maintain peak impulse decaying over 1.2s for UI calibration
            if (nowMs - peakResetTimeMs > 1200L) {
                currentPeakImpulse = impulse
                peakResetTimeMs = nowMs
            } else if (impulse > currentPeakImpulse) {
                currentPeakImpulse = impulse
            }

            // Check if active cooldown period is active
            if (currentState == TapDetectionState.COOLDOWN) {
                if (nowMs - lastDoubleTapTimeMs > settings.cooldownMs) {
                    currentState = TapDetectionState.IDLE
                }
            }

            // Check if waiting for second tap has timed out
            if (currentState == TapDetectionState.FIRST_TAP_DETECTED) {
                if (nowMs - firstTapTimeMs > settings.doubleTapIntervalMs) {
                    currentState = TapDetectionState.IDLE
                }
            }

            val threshold = settings.effectiveThreshold
            val isThresholdCrossed = impulse >= threshold

            // Back-tap qualification criteria:
            // 1. Impulse exceeds threshold
            // 2. Angular motion isn't violently high (not swinging phone or running)
            // 3. Z-axis impulse is dominant or significant compared to lateral X/Y movement
            // 4. Intra-tap debounce is satisfied
            val isLowRotation = currentGyroMagnitude < maxAngularVelocityThreshold
            val isZDominant = abs(linearZ) > (0.6f * (abs(linearX) + abs(linearY))) || impulse > (threshold * 1.3f)
            val isDebounced = (nowMs - lastTapTimeMs) >= intraTapDebounceMs

            if (isThresholdCrossed && isLowRotation && isZDominant && isDebounced && currentState != TapDetectionState.COOLDOWN) {
                lastTapTimeMs = nowMs

                if (currentState == TapDetectionState.IDLE) {
                    // Tap 1 recorded!
                    currentState = TapDetectionState.FIRST_TAP_DETECTED
                    firstTapTimeMs = nowMs
                } else if (currentState == TapDetectionState.FIRST_TAP_DETECTED) {
                    val interval = nowMs - firstTapTimeMs
                    // Must be between 140ms and configured max interval (e.g. 450ms)
                    if (interval in 140..settings.doubleTapIntervalMs) {
                        // Double tap confirmed!
                        currentState = TapDetectionState.DOUBLE_TAP_TRIGGERED
                        doubleTapCounter++
                        lastDoubleTapTimeMs = nowMs

                        scope.launch(Dispatchers.Main) {
                            onDoubleTapDetected()
                        }

                        currentState = TapDetectionState.COOLDOWN
                    } else {
                        // Too fast or too slow -> reset as new first tap
                        firstTapTimeMs = nowMs
                    }
                }
            }

            // Broadcast reading for UI gauges and debugging
            _sensorReading.value = SensorReading(
                x = rawX,
                y = rawY,
                z = rawZ,
                filteredZ = linearZ,
                impulseMagnitude = impulse,
                peakImpulse = currentPeakImpulse,
                isThresholdCrossed = isThresholdCrossed,
                tapState = currentState,
                doubleTapCount = doubleTapCounter,
                lastDetectedTimeMs = lastDoubleTapTimeMs,
                timestamp = nowMs
            )
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
