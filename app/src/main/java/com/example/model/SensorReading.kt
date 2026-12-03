package com.example.model

enum class TapDetectionState {
    IDLE,
    FIRST_TAP_DETECTED,
    DOUBLE_TAP_TRIGGERED,
    COOLDOWN
}

data class SensorReading(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val filteredZ: Float = 0f,
    val impulseMagnitude: Float = 0f,
    val peakImpulse: Float = 0f,
    val isThresholdCrossed: Boolean = false,
    val tapState: TapDetectionState = TapDetectionState.IDLE,
    val doubleTapCount: Int = 0,
    val lastDetectedTimeMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)
