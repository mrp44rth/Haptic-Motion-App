package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SensitivityLevel
import com.example.model.TapDetectionState
import com.example.ui.DoubleTapViewModel
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.AccentRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSensorScreen(
    viewModel: DoubleTapViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    // Start in-app test sensor listening while this screen is open
    DisposableEffect(Unit) {
        viewModel.startLiveSensorTesting()
        onDispose {
            viewModel.stopLiveSensorTesting()
        }
    }

    val sensorReading by viewModel.liveSensorReading.collectAsState()
    val settings by viewModel.settings.collectAsState()

    var sliderThreshold by remember(settings.effectiveThreshold) {
        mutableFloatStateOf(settings.effectiveThreshold)
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("live_sensor_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Live Sensor & Calibration",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.resetTapCounter() },
                        modifier = Modifier.testTag("reset_counter_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Counter"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Live Tap State Banner
            item {
                TapStateBanner(
                    state = sensorReading.tapState,
                    count = sensorReading.doubleTapCount
                )
            }

            // Real-time Impulse Gauge & Waveform
            item {
                ImpulseMeterCard(
                    impulse = sensorReading.impulseMagnitude,
                    peak = sensorReading.peakImpulse,
                    threshold = settings.effectiveThreshold
                )
            }

            // Interactive Calibration Slider
            item {
                CalibrationSliderCard(
                    currentThreshold = sliderThreshold,
                    sensitivityLevel = settings.sensitivity,
                    onThresholdChange = { newThreshold ->
                        sliderThreshold = newThreshold
                        viewModel.setCustomThreshold(newThreshold)
                    },
                    onPresetSelected = { preset ->
                        viewModel.setSensitivity(preset)
                    }
                )
            }

            // Raw Sensor Axes (X, Y, Z, Filtered Z)
            item {
                RawSensorsCard(
                    x = sensorReading.x,
                    y = sensorReading.y,
                    z = sensorReading.z,
                    filteredZ = sensorReading.filteredZ
                )
            }

            // Technical Explanations & Advice
            item {
                SensorGuidanceCard()
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun TapStateBanner(
    state: TapDetectionState,
    count: Int
) {
    val (bgColor, borderColor, textLabel, subLabel) = when (state) {
        TapDetectionState.IDLE -> listOf(
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
            "Ready for Back Tap",
            "Tap the rear of your phone twice with your finger"
        )
        TapDetectionState.FIRST_TAP_DETECTED -> listOf(
            AccentOrange.copy(alpha = 0.15f),
            AccentOrange,
            "⚡ Tap 1 Detected!",
            "Waiting for second tap within window..."
        )
        TapDetectionState.DOUBLE_TAP_TRIGGERED -> listOf(
            AccentGreen.copy(alpha = 0.2f),
            AccentGreen,
            "🎉 DOUBLE TAP SUCCESSFUL!",
            "Application launch intent fired"
        )
        TapDetectionState.COOLDOWN -> listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            MaterialTheme.colorScheme.primary,
            "⏳ Cooldown Active",
            "Preventing accidental repeated double-launches"
        )
    }

    val animatedBorder by animateColorAsState(targetValue = borderColor as Color, label = "border_anim")

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tap_state_banner"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor as Color),
        border = CardDefaults.outlinedCardBorder().copy(
            brush = androidx.compose.ui.graphics.SolidColor(animatedBorder)
        )
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = textLabel as String,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subLabel as String,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$count",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                    Text(
                        text = "TAPS",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ImpulseMeterCard(
    impulse: Float,
    peak: Float,
    threshold: Float
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("impulse_meter_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Z-AXIS IMPULSE MAGNITUDE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Peak: ${String.format("%.1f", peak)} m/s²",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Custom Canvas Meter
            val maxScale = 14f
            val currentProgress = (impulse / maxScale).coerceIn(0f, 1f)
            val thresholdProgress = (threshold / maxScale).coerceIn(0f, 1f)
            val isTriggered = impulse >= threshold

            val primaryColor = MaterialTheme.colorScheme.primary
            val surfaceVariantColor = MaterialTheme.colorScheme.surfaceVariant
            val thresholdColor = AccentOrange
            val triggeredColor = AccentGreen

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                val width = size.width
                val height = size.height

                // Background track
                drawRect(
                    color = surfaceVariantColor,
                    size = size
                )

                // Impulse fill
                val fillWidth = width * currentProgress
                drawRect(
                    color = if (isTriggered) triggeredColor else primaryColor,
                    size = Size(fillWidth, height)
                )

                // Threshold marker line
                val thresholdX = width * thresholdProgress
                drawLine(
                    color = thresholdColor,
                    start = Offset(thresholdX, 0f),
                    end = Offset(thresholdX, height),
                    strokeWidth = 4.dp.toPx()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "0 m/s²",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Threshold (${String.format("%.1f", threshold)})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = AccentOrange
                )
                Text(
                    text = "14 m/s²",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CalibrationSliderCard(
    currentThreshold: Float,
    sensitivityLevel: SensitivityLevel,
    onThresholdChange: (Float) -> Unit,
    onPresetSelected: (SensitivityLevel) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("calibration_slider_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "CALIBRATION & THRESHOLD",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Adjust the slider until your physical double taps reliably cross the orange threshold line, without accidental triggers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tap Threshold",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = "${String.format("%.1f", currentThreshold)} m/s²",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                )
            }

            Slider(
                value = currentThreshold,
                onValueChange = onThresholdChange,
                valueRange = 2.0f..10.0f,
                steps = 15,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("threshold_slider")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onPresetSelected(SensitivityLevel.HIGH) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sensitivityLevel == SensitivityLevel.HIGH) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (sensitivityLevel == SensitivityLevel.HIGH) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("High (3.2)")
                }

                Button(
                    onClick = { onPresetSelected(SensitivityLevel.MEDIUM) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sensitivityLevel == SensitivityLevel.MEDIUM) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (sensitivityLevel == SensitivityLevel.MEDIUM) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Med (5.0)")
                }

                Button(
                    onClick = { onPresetSelected(SensitivityLevel.LOW) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (sensitivityLevel == SensitivityLevel.LOW) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (sensitivityLevel == SensitivityLevel.LOW) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Low (7.5)")
                }
            }
        }
    }
}

@Composable
private fun RawSensorsCard(
    x: Float,
    y: Float,
    z: Float,
    filteredZ: Float
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "RAW ACCELEROMETER TELEMETRY",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TelemetryItem(label = "X-Axis", value = String.format("%.2f", x))
                TelemetryItem(label = "Y-Axis", value = String.format("%.2f", y))
                TelemetryItem(label = "Z-Axis", value = String.format("%.2f", z))
                TelemetryItem(label = "Dynamic Z", value = String.format("%.2f", filteredZ))
            }
        }
    }
}

@Composable
private fun TelemetryItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SensorGuidanceCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Understanding Back-Tap Detection",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }

            Text(
                text = "• Accelerometer Physics: Standard Android devices do not have dedicated rear touch digitizers. Taps are detected by measuring the shockwave traveling through the phone chassis to the accelerometer.\n" +
                        "• Tap Location: Tap firmly with your index finger in the center or upper back panel of the phone.\n" +
                        "• Phone Cases: Heavy silicone or armor cases dampen impulse shockwaves. If you use a case, set Sensitivity to 'High' (threshold ~3.2).\n" +
                        "• Rhythm: Tap twice with a clean, quick double-click rhythm (similar to double-clicking a computer mouse).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 20.sp
            )
        }
    }
}
