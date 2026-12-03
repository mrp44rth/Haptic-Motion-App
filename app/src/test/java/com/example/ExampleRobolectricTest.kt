package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.GestureSettings
import com.example.model.SensitivityLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("DoubleTap Back", appName)
  }

  @Test
  fun `verify sensitivity thresholds`() {
    val high = SensitivityLevel.HIGH
    val med = SensitivityLevel.MEDIUM
    val low = SensitivityLevel.LOW

    assertTrue(high.defaultThreshold < med.defaultThreshold)
    assertTrue(med.defaultThreshold < low.defaultThreshold)
  }

  @Test
  fun `verify gesture settings effective threshold`() {
    val defaultSettings = GestureSettings(sensitivity = SensitivityLevel.MEDIUM)
    assertEquals(SensitivityLevel.MEDIUM.defaultThreshold, defaultSettings.effectiveThreshold, 0.01f)

    val customSettings = GestureSettings(
      sensitivity = SensitivityLevel.CUSTOM,
      customThreshold = 4.2f
    )
    assertEquals(4.2f, customSettings.effectiveThreshold, 0.01f)
  }
}
