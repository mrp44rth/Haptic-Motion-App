package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ApplicationRepository
import com.example.data.PreferencesRepository
import com.example.model.AppInfo
import com.example.model.GestureSettings
import com.example.model.SensitivityLevel
import com.example.model.SensorReading
import com.example.sensor.DoubleTapGestureDetector
import com.example.service.GestureDetectionService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DoubleTapViewModel(application: Application) : AndroidViewModel(application) {

    private val preferencesRepository = PreferencesRepository(application)
    private val applicationRepository = ApplicationRepository(application)

    val settings: StateFlow<GestureSettings> = preferencesRepository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GestureSettings()
        )

    val isServiceRunning: StateFlow<Boolean> = GestureDetectionService.isServiceRunning

    private val _installedApps = MutableStateFlow<List<AppInfo>>(emptyList())
    val installedApps: StateFlow<List<AppInfo>> = _installedApps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    val filteredApps: StateFlow<List<AppInfo>> = combine(_installedApps, _searchQuery) { apps, query ->
        if (query.isBlank()) {
            apps
        } else {
            val q = query.trim().lowercase()
            apps.filter {
                it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedAppInfo: StateFlow<AppInfo?> = combine(_installedApps, settings) { apps, currentSettings ->
        if (currentSettings.targetPackageName.isBlank()) null
        else apps.firstOrNull { it.packageName == currentSettings.targetPackageName }
            ?: applicationRepository.getAppInfo(currentSettings.targetPackageName)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // In-app test detector for Live Sensor testing when service isn't active
    private var testDetector: DoubleTapGestureDetector? = null
    private val _inAppSensorReading = MutableStateFlow(SensorReading())

    // Combined sensor reading stream: uses shared service detector if running, otherwise test detector
    val liveSensorReading: StateFlow<SensorReading> = _inAppSensorReading.asStateFlow()

    init {
        loadInstalledApps()
        initTestDetector()
    }

    private fun initTestDetector() {
        testDetector = DoubleTapGestureDetector(
            context = getApplication(),
            scope = viewModelScope,
            onDoubleTapDetected = {
                // In-app test feedback
            }
        )
        viewModelScope.launch {
            testDetector?.sensorReading?.collect { reading ->
                val activeReading = GestureDetectionService.sharedDetector?.sensorReading?.value
                _inAppSensorReading.value = activeReading ?: reading
            }
        }
    }

    fun startLiveSensorTesting() {
        testDetector?.updateSettings(settings.value)
        testDetector?.startListening()
    }

    fun stopLiveSensorTesting() {
        if (!isServiceRunning.value) {
            testDetector?.stopListening()
        }
    }

    fun resetTapCounter() {
        testDetector?.resetCounter()
        GestureDetectionService.sharedDetector?.resetCounter()
    }

    fun loadInstalledApps(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _isLoadingApps.value = true
            val apps = applicationRepository.getInstalledApps(forceRefresh)
            _installedApps.value = apps
            _isLoadingApps.value = false
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun toggleService(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setEnabled(enabled)
            if (enabled) {
                GestureDetectionService.startService(getApplication())
            } else {
                GestureDetectionService.stopService(getApplication())
            }
        }
    }

    fun selectTargetApp(app: AppInfo) {
        viewModelScope.launch {
            preferencesRepository.setTargetApp(
                packageName = app.packageName,
                appName = app.appName
            )
        }
    }

    fun setSensitivity(sensitivity: SensitivityLevel) {
        viewModelScope.launch {
            preferencesRepository.setSensitivity(sensitivity)
            testDetector?.updateSettings(settings.value.copy(sensitivity = sensitivity))
        }
    }

    fun setCustomThreshold(threshold: Float) {
        viewModelScope.launch {
            preferencesRepository.setCustomThreshold(threshold)
            testDetector?.updateSettings(settings.value.copy(customThreshold = threshold, sensitivity = SensitivityLevel.CUSTOM))
        }
    }

    fun setInterval(intervalMs: Long) {
        viewModelScope.launch {
            preferencesRepository.setDoubleTapInterval(intervalMs)
            testDetector?.updateSettings(settings.value.copy(doubleTapIntervalMs = intervalMs))
        }
    }

    fun setCooldown(cooldownMs: Long) {
        viewModelScope.launch {
            preferencesRepository.setCooldown(cooldownMs)
            testDetector?.updateSettings(settings.value.copy(cooldownMs = cooldownMs))
        }
    }

    fun setVibration(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setVibrationEnabled(enabled) }
    }

    fun setSound(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSoundFeedbackEnabled(enabled) }
    }

    fun setPauseWhenScreenOff(pause: Boolean) {
        viewModelScope.launch { preferencesRepository.setPauseWhenScreenOff(pause) }
    }

    fun setStartOnBoot(start: Boolean) {
        viewModelScope.launch { preferencesRepository.setStartOnBoot(start) }
    }

    fun resetAllSettings() {
        viewModelScope.launch {
            preferencesRepository.resetAll()
            GestureDetectionService.stopService(getApplication())
        }
    }

    fun testLaunchApp(packageName: String): Boolean {
        return applicationRepository.launchApp(packageName)
    }

    override fun onCleared() {
        super.onCleared()
        testDetector?.stopListening()
    }
}
