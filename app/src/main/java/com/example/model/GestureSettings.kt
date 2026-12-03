package com.example.model

enum class SensitivityLevel(val displayName: String, val defaultThreshold: Float, val description: String) {
    LOW(
        displayName = "Low",
        defaultThreshold = 7.5f,
        description = "Requires firm, deliberate tap. Lowest false triggers."
    ),
    MEDIUM(
        displayName = "Medium",
        defaultThreshold = 5.0f,
        description = "Balanced sensitivity for everyday use and standard cases."
    ),
    HIGH(
        displayName = "High",
        defaultThreshold = 3.2f,
        description = "Sensitive response for gentle taps or heavy shockproof cases."
    ),
    CUSTOM(
        displayName = "Custom",
        defaultThreshold = 5.0f,
        description = "Fine-tuned manually based on live calibration."
    );

    companion object {
        fun fromName(name: String?): SensitivityLevel {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
        }
    }
}

data class GestureSettings(
    val isEnabled: Boolean = false,
    val targetPackageName: String = "",
    val targetAppName: String = "",
    val sensitivity: SensitivityLevel = SensitivityLevel.MEDIUM,
    val customThreshold: Float = 5.0f,
    val doubleTapIntervalMs: Long = 450L, // 150..700 ms
    val cooldownMs: Long = 1500L, // 800..3000 ms
    val isVibrationEnabled: Boolean = true,
    val isSoundFeedbackEnabled: Boolean = false,
    val pauseWhenScreenOff: Boolean = true,
    val startOnBoot: Boolean = false
) {
    val effectiveThreshold: Float
        get() = when (sensitivity) {
            SensitivityLevel.CUSTOM -> customThreshold
            else -> sensitivity.defaultThreshold
        }
}
