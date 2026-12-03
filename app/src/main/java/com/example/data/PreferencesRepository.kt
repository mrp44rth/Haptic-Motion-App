package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.GestureSettings
import com.example.model.SensitivityLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "double_tap_settings")

class PreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val IS_ENABLED = booleanPreferencesKey("is_gesture_enabled")
        val TARGET_PACKAGE = stringPreferencesKey("target_package_name")
        val TARGET_APP_NAME = stringPreferencesKey("target_app_name")
        val SENSITIVITY = stringPreferencesKey("sensitivity_level")
        val CUSTOM_THRESHOLD = floatPreferencesKey("custom_threshold")
        val DOUBLE_TAP_INTERVAL = longPreferencesKey("double_tap_interval_ms")
        val COOLDOWN_MS = longPreferencesKey("cooldown_ms")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
        val SOUND_FEEDBACK = booleanPreferencesKey("sound_feedback_enabled")
        val PAUSE_SCREEN_OFF = booleanPreferencesKey("pause_when_screen_off")
        val START_ON_BOOT = booleanPreferencesKey("start_on_boot")
    }

    val settingsFlow: Flow<GestureSettings> = context.dataStore.data.map { preferences ->
        val isEnabled = preferences[PreferencesKeys.IS_ENABLED] ?: false
        val targetPkg = preferences[PreferencesKeys.TARGET_PACKAGE] ?: ""
        val targetName = preferences[PreferencesKeys.TARGET_APP_NAME] ?: ""
        val sensitivityStr = preferences[PreferencesKeys.SENSITIVITY] ?: SensitivityLevel.MEDIUM.name
        val customThresh = preferences[PreferencesKeys.CUSTOM_THRESHOLD] ?: 5.0f
        val intervalMs = preferences[PreferencesKeys.DOUBLE_TAP_INTERVAL] ?: 450L
        val cooldown = preferences[PreferencesKeys.COOLDOWN_MS] ?: 1500L
        val vibration = preferences[PreferencesKeys.VIBRATION] ?: true
        val sound = preferences[PreferencesKeys.SOUND_FEEDBACK] ?: false
        val pauseOff = preferences[PreferencesKeys.PAUSE_SCREEN_OFF] ?: true
        val boot = preferences[PreferencesKeys.START_ON_BOOT] ?: false

        GestureSettings(
            isEnabled = isEnabled,
            targetPackageName = targetPkg,
            targetAppName = targetName,
            sensitivity = SensitivityLevel.fromName(sensitivityStr),
            customThreshold = customThresh,
            doubleTapIntervalMs = intervalMs,
            cooldownMs = cooldown,
            isVibrationEnabled = vibration,
            isSoundFeedbackEnabled = sound,
            pauseWhenScreenOff = pauseOff,
            startOnBoot = boot
        )
    }

    suspend fun setEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.IS_ENABLED] = enabled }
    }

    suspend fun setTargetApp(packageName: String, appName: String) {
        context.dataStore.edit {
            it[PreferencesKeys.TARGET_PACKAGE] = packageName
            it[PreferencesKeys.TARGET_APP_NAME] = appName
        }
    }

    suspend fun setSensitivity(sensitivity: SensitivityLevel) {
        context.dataStore.edit { it[PreferencesKeys.SENSITIVITY] = sensitivity.name }
    }

    suspend fun setCustomThreshold(threshold: Float) {
        context.dataStore.edit {
            it[PreferencesKeys.CUSTOM_THRESHOLD] = threshold
            it[PreferencesKeys.SENSITIVITY] = SensitivityLevel.CUSTOM.name
        }
    }

    suspend fun setDoubleTapInterval(intervalMs: Long) {
        context.dataStore.edit { it[PreferencesKeys.DOUBLE_TAP_INTERVAL] = intervalMs }
    }

    suspend fun setCooldown(cooldownMs: Long) {
        context.dataStore.edit { it[PreferencesKeys.COOLDOWN_MS] = cooldownMs }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.VIBRATION] = enabled }
    }

    suspend fun setSoundFeedbackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.SOUND_FEEDBACK] = enabled }
    }

    suspend fun setPauseWhenScreenOff(pause: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.PAUSE_SCREEN_OFF] = pause }
    }

    suspend fun setStartOnBoot(startOnBoot: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.START_ON_BOOT] = startOnBoot }
    }

    suspend fun resetAll() {
        context.dataStore.edit {
            it.clear()
        }
    }
}
