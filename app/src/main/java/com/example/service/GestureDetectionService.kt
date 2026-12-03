package com.example.service

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.PreferencesRepository
import com.example.model.GestureSettings
import com.example.sensor.DoubleTapGestureDetector
import com.example.ui.LaunchTrampolineActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class GestureDetectionService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + Job())
    private lateinit var preferencesRepository: PreferencesRepository
    private var currentSettings: GestureSettings = GestureSettings()
    private var gestureDetector: DoubleTapGestureDetector? = null

    private var screenReceiver: BroadcastReceiver? = null
    private var isScreenOn = true
    private var wakeLock: PowerManager.WakeLock? = null

    companion object {
        const val CHANNEL_ID = "double_tap_back_service_channel"
        const val HEADS_UP_CHANNEL_ID = "double_tap_launch_channel"
        const val NOTIFICATION_ID = 2001
        const val LAUNCH_NOTIFICATION_ID = 2002

        const val ACTION_START = "com.example.service.ACTION_START"
        const val ACTION_STOP = "com.example.service.ACTION_STOP"
        const val ACTION_UPDATE_SETTINGS = "com.example.service.ACTION_UPDATE_SETTINGS"

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        // Reference for live debugging in test screen
        var sharedDetector: DoubleTapGestureDetector? = null
            private set

        fun startService(context: Context) {
            val intent = Intent(context, GestureDetectionService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, GestureDetectionService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(applicationContext)
        createNotificationChannels()

        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        wakeLock = powerManager?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DoubleTapBack::SensorWakeLock")

        gestureDetector = DoubleTapGestureDetector(
            context = applicationContext,
            onDoubleTapDetected = { handleDoubleTapDetected() }
        )
        sharedDetector = gestureDetector

        // Collect persistent settings
        serviceScope.launch {
            preferencesRepository.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                gestureDetector?.updateSettings(settings)
                updateNotification()
            }
        }

        registerScreenStateReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    preferencesRepository.setEnabled(false)
                    stopForegroundService()
                }
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val notification = buildNotification()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    } else {
                        0
                    }
                    startForeground(NOTIFICATION_ID, notification, foregroundServiceType)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }

                try {
                    wakeLock?.acquire(10 * 60 * 1000L) // Safe 10min timeout, auto-renewed
                } catch (e: Exception) {
                    // Safe fallback
                }

                gestureDetector?.startListening()
                _isServiceRunning.value = true
            }
        }
        return START_STICKY
    }

    private fun handleDoubleTapDetected() {
        // 1. Haptic feedback
        if (currentSettings.isVibrationEnabled) {
            triggerVibration()
        }

        // 2. Audio feedback
        if (currentSettings.isSoundFeedbackEnabled) {
            triggerAudioFeedback()
        }

        // 3. Launch application with multiple fallback mechanisms for background reliability
        val targetPackage = currentSettings.targetPackageName
        if (targetPackage.isNotBlank()) {
            executeAppLaunch(targetPackage)
        }
    }

    private fun executeAppLaunch(targetPackage: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(targetPackage) ?: return
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or
            Intent.FLAG_ACTIVITY_CLEAR_TOP
        )

        val pendingIntent = PendingIntent.getActivity(
            this,
            1005,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        var launchSucceeded = false

        // Attempt 1: PendingIntent with background activity start allowed (Android 14+)
        try {
            val options = ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                options.setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            }
            pendingIntent.send(this, 0, null, null, null, null, options.toBundle())
            launchSucceeded = true
        } catch (e: Exception) {
            // Proceed to next fallback
        }

        // Attempt 2: Direct context startActivity (works if SYSTEM_ALERT_WINDOW granted or app active)
        if (!launchSucceeded) {
            try {
                startActivity(launchIntent)
                launchSucceeded = true
            } catch (e: Exception) {
                // Proceed to next fallback
            }
        }

        // Attempt 3: Trampoline Activity
        if (!launchSucceeded) {
            try {
                LaunchTrampolineActivity.launch(applicationContext, targetPackage)
                launchSucceeded = true
            } catch (e: Exception) {
                // Proceed to next fallback
            }
        }

        // Attempt 4: Heads-up Notification Fallback
        // If Android OS strictly blocked all direct background launches (e.g., Xiaomi without pop-up permission),
        // post a high-priority heads-up banner that immediately launches the app on tap or auto-fires.
        if (!launchSucceeded || !Settings.canDrawOverlays(this)) {
            postHeadsUpLaunchNotification(targetPackage, launchIntent, pendingIntent)
        }
    }

    private fun postHeadsUpLaunchNotification(
        targetPackage: String,
        launchIntent: Intent,
        pendingIntent: PendingIntent
    ) {
        val appName = if (currentSettings.targetAppName.isNotBlank()) currentSettings.targetAppName else targetPackage
        val notification = NotificationCompat.Builder(this, HEADS_UP_CHANNEL_ID)
            .setContentTitle("DoubleTap Recognized!")
            .setContentText("Tap to open $appName")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(pendingIntent)
            .setFullScreenIntent(pendingIntent, true)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setTimeoutAfter(4000L)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        manager?.notify(LAUNCH_NOTIFICATION_ID, notification)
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

    private fun registerScreenStateReceiver() {
        screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        isScreenOn = false
                        if (currentSettings.pauseWhenScreenOff) {
                            gestureDetector?.stopListening()
                        }
                    }
                    Intent.ACTION_SCREEN_ON -> {
                        isScreenOn = true
                        if (_isServiceRunning.value) {
                            gestureDetector?.startListening()
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }

        // Android 13/14+ requires RECEIVER_NOT_EXPORTED for internal system receivers
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)

            // Ongoing Background Service Channel
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "DoubleTap Back Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors rear panel double-tap gestures to launch shortcut application"
                setShowBadge(false)
            }
            manager?.createNotificationChannel(serviceChannel)

            // High Priority Heads-up Channel for Instant Launch
            val launchChannel = NotificationChannel(
                HEADS_UP_CHANNEL_ID,
                "DoubleTap Shortcut Trigger",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Instantly pops up shortcut launch intent when double-tap is detected"
                enableVibration(false)
                setShowBadge(true)
            }
            manager?.createNotificationChannel(launchChannel)
        }
    }

    private fun buildNotification(): Notification {
        val appIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            appIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, GestureDetectionService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val targetName = if (currentSettings.targetAppName.isNotBlank()) {
            currentSettings.targetAppName
        } else {
            "Select an app"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("DoubleTap Back Active")
            .setContentText("Tap phone back twice to open: $targetName")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Stop Detection", stopPendingIntent)
            .build()
    }

    private fun updateNotification() {
        if (_isServiceRunning.value) {
            val notification = buildNotification()
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundService() {
        _isServiceRunning.value = false
        gestureDetector?.stopListening()
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (e: Exception) {}
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        super.onDestroy()
        _isServiceRunning.value = false
        sharedDetector = null
        gestureDetector?.stopListening()
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (e: Exception) {}
        screenReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (e: Exception) {
                // Ignore if not registered
            }
        }
        serviceScope.cancel()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
