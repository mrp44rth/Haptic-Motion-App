package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.example.data.PreferencesRepository
import com.example.model.GestureSettings
import com.example.sensor.DoubleTapGestureDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class DoubleTapAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private lateinit var preferencesRepository: PreferencesRepository
    private var currentSettings: GestureSettings = GestureSettings()
    private var gestureDetector: DoubleTapGestureDetector? = null

    companion object {
        private val _isServiceActive = MutableStateFlow(false)
        val isServiceActive: StateFlow<Boolean> = _isServiceActive.asStateFlow()

        fun isAccessibilityEnabled(context: Context): Boolean {
            val expectedServiceName = "${context.packageName}/${DoubleTapAccessibilityService::class.java.canonicalName}"
            val enabledServicesSetting = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabledServicesSetting.contains(expectedServiceName)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        preferencesRepository = PreferencesRepository(applicationContext)

        gestureDetector = DoubleTapGestureDetector(
            context = applicationContext,
            onDoubleTapDetected = { handleDoubleTapDetected() }
        )

        serviceScope.launch {
            preferencesRepository.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                gestureDetector?.updateSettings(settings)
                if (settings.isEnabled) {
                    gestureDetector?.startListening()
                } else {
                    gestureDetector?.stopListening()
                }
            }
        }

        _isServiceActive.value = true
    }

    private fun handleDoubleTapDetected() {
        // Haptic feedback
        if (currentSettings.isVibrationEnabled) {
            triggerVibration()
        }

        // Sound feedback
        if (currentSettings.isSoundFeedbackEnabled) {
            triggerAudioFeedback()
        }

        // Launch target app (Accessibility services have full system privileges to start activities from background)
        val targetPackage = currentSettings.targetPackageName
        if (targetPackage.isNotBlank()) {
            try {
                val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage)
                if (launchIntent != null) {
                    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                    startActivity(launchIntent)
                }
            } catch (e: Exception) {
                // Ignore launch failures
            }
        }
    }

    private fun triggerVibration() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                val vibrator = vibratorManager?.defaultVibrator
                val effect = VibrationEffect.createWaveform(
                    longArrayOf(0, 40, 50, 40),
                    intArrayOf(0, 200, 0, 255),
                    -1
                )
                vibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val effect = VibrationEffect.createWaveform(longArrayOf(0, 40, 50, 40), -1)
                    vibrator?.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(longArrayOf(0, 40, 50, 40), -1)
                }
            }
        } catch (e: Exception) {
            // Safe fallback
        }
    }

    private fun triggerAudioFeedback() {
        try {
            val toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP2, 120)
        } catch (e: Exception) {
            // Safe fallback
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        gestureDetector?.stopListening()
        _isServiceActive.value = false
    }

    override fun onDestroy() {
        super.onDestroy()
        gestureDetector?.stopListening()
        _isServiceActive.value = false
        serviceScope.cancel()
    }
}
