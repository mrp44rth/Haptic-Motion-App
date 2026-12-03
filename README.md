<div align="center">

<img src="app/src/main/res/drawable/app_icon_1794036751992.jpg" alt="DoubleTap Back App Icon" width="128" height="128" style="border-radius: 28px;" />

# ⚡ DoubleTap Back

### *Tap the back of your phone twice. Launch any app instantly.*

[![Platform](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Min SDK](https://img.shields.io/badge/Min%20SDK-24%20(Android%207.0)-00E5FF?style=for-the-badge&logoColor=black)](https://developer.android.com/tools/releases/platforms)
[![Target SDK](https://img.shields.io/badge/Target%20SDK-36-0284C7?style=for-the-badge)](https://developer.android.com/tools/releases/platforms)
[![Privacy](https://img.shields.io/badge/Internet%20Permission-NONE-10B981?style=for-the-badge&logo=shield&logoColor=white)](#-privacy--security-first)

**DoubleTap Back** is a privacy-first, native Android utility built with **Kotlin** and **Jetpack Compose (Material 3)**. It analyzes real-time accelerometer & gyroscope impulse signatures to detect intentional rear-panel double taps—launching your favorite app from anywhere on your phone, even in the background.

[✨ Features](#-features) • [🧠 How It Works](#-signal-processing--architecture) • [📱 Xiaomi / HyperOS Setup](#-xiaomi--redmi-hyperos--miui-setup) • [🛠️ Build & Install](#-build--installation) • [🔒 Privacy](#-privacy--security-first)

</div>

---

## ✨ Features

| Category | Capability |
| :--- | :--- |
| 🎯 **Physical Back-Tap Detection** | Real-time 50–60 Hz accelerometer Z-axis impulse & jerk detection paired with gyroscope motion rejection—no fake buttons, no root required. |
| 🚀 **True Background Launching** | 4-tier background launch pipeline (`PendingIntent` Android 14+ flag, `SYSTEM_ALERT_WINDOW`, transparent `LaunchTrampolineActivity`, and heads-up fallback) plus an optional **Accessibility Service** engine. |
| 📱 **Universal App Picker** | Lists every launchable app installed on your device with instant search and smart filters (**All**, **Suggested**, **User**, **System**). |
| 📊 **Live Sensor & Calibration Lab** | Real-time X/Y/Z telemetry, custom Compose Canvas impulse meter, peak shockwave tracker, live tap counter, and manual sensitivity slider (`2.0–10.0 m/s²`). |
| 🎛️ **Deep Customization** | Configurable sensitivity presets (**Low**, **Medium**, **High**, **Custom**), double-tap window (`150–700 ms`), re-trigger cooldown (`800–3000 ms`), dual-pulse haptics, and audio beep feedback. |
| 🔋 **Battery-Conscious Design** | Automatically unregisters hardware sensors when the screen turns off (`ACTION_SCREEN_OFF`) and seamlessly resumes when unlocked. |
| 🔄 **Boot Persistence** | Optional `BOOT_COMPLETED` receiver to automatically resume gesture monitoring after device reboot. |
| 🎨 **Modern Material 3 UI** | Cohesive Deep Cyber Navy & Electric Cyan dark theme with crisp high-contrast light mode and full edge-to-edge support. |

---

## 🧠 Signal Processing & Architecture

> **Important Technical Note:** Standard Android does **not** expose a universal hardware back-tap API to third-party apps. DoubleTap Back solves this honestly using on-device **sensor fusion** (Accelerometer + Gyroscope) to isolate sharp perpendicular Z-axis chassis shockwaves from everyday handling.

```mermaid
flowchart TD
    A["📱 Hardware Accelerometer + Gyroscope<br/>SENSOR_DELAY_GAME ~50–60Hz"] --> B["Low-Pass Gravity Filter<br/>α = 0.82"]
    B --> C["High-Pass Dynamic Z-Axis + Jerk<br/>Impulse = 0.7·abs(linearZ) + 0.6·abs(ΔZ)"]
    C --> D{"Qualification Checks"}
    D -->|"Gyro &lt; 3.2 rad/s<br/>Z-Axis Dominant<br/>Debounce ≥ 130ms"| E["Finite State Machine"]
    D -->|"Walking / Swinging / Noise"| X["❌ Rejected"]
    E -->|"Tap 1 → Tap 2<br/>140ms – 700ms window"| F["⚡ Double-Tap Confirmed!"]
    F --> G["Cooldown Lock<br/>800ms – 3000ms"]
    F --> H["GestureDetectionService / AccessibilityService"]
    H --> I["📳 Haptic + 🔊 Sound Feedback"]
    H --> J["🚀 4-Tier Background App Launcher"]
```

### Sensitivity Calibration Presets

| Preset | Threshold | Best For |
| :--- | :---: | :--- |
| 🟢 **High** | `3.2 m/s²` | Gentle taps, thick silicone/armor cases |
| 🔵 **Medium** *(Default)* | `5.0 m/s²` | Everyday use & standard slim cases |
| 🟠 **Low** | `7.5 m/s²` | Firm deliberate taps, maximum false-positive resistance |
| 🟣 **Custom** | `2.0 – 10.0 m/s²` | Fine-tuned in the **Live Sensor & Calibration** screen |

---

## 🚀 Background Execution Pipeline

Android 10–15 strictly restricts background services from starting activities while other apps are open. DoubleTap Back handles this transparently without workarounds or hidden APIs:

1. **Tier 1 — Android 14+ PendingIntent Exemption**: Sends a `PendingIntent` configured with `ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED`.
2. **Tier 2 — Overlay Exemption**: Uses direct `startActivity()` with `FLAG_ACTIVITY_NEW_TASK` when **"Display over other apps"** is granted.
3. **Tier 3 — Trampoline Handoff**: Routes through a translucent, no-history `LaunchTrampolineActivity` excluded from Recents.
4. **Tier 4 — Heads-Up Launch Fallback**: Posts an immediate high-priority notification banner if an aggressive OEM blocks direct launches.
5. **Optional Accessibility Engine (`DoubleTapAccessibilityService`)**: For devices with strict OEM task killers (like HyperOS/MIUI), enabling the optional Accessibility Service grants system-level persistence and unrestricted background launching.

---

## 📱 Xiaomi / Redmi (HyperOS & MIUI) Setup

<details>
<summary><b>Click to expand recommended 4-step HyperOS / MIUI reliability checklist</b></summary>

Xiaomi's HyperOS and MIUI aggressively restrict background services and background pop-ups. For 100% reliable operation:

1. **Enable Autostart**: `Settings → Apps → Permissions → Autostart` → Turn **ON** for **DoubleTap Back**.
2. **Disable Battery Restrictions**: `App Info → Battery saver` → Select **No restrictions**.
3. **Allow Background Pop-ups**: `App Info → Other permissions` → Enable **Display pop-up windows while running in the background**.
4. **Lock in Recents**: Open the Recent Apps switcher, long-press **DoubleTap Back**, and tap the **Lock** icon.

*(All four steps are also accessible directly inside the app's built-in **HyperOS / MIUI Guide** dialog.)*

</details>

---

## 🔐 Permissions Explained

DoubleTap Back follows strict least-privilege principles—every permission has a clear, functional reason:

| Permission | Purpose |
| :--- | :--- |
| `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE` | Keeps real-time sensor detection alive with a transparent persistent notification and one-tap **Stop Detection** button. |
| `POST_NOTIFICATIONS` | Displays the ongoing service status notification on Android 13+. |
| `SYSTEM_ALERT_WINDOW` | Allows launching your chosen app from the background while on the home screen or inside another app. |
| `VIBRATE` | Delivers crisp dual-pulse haptic feedback when a double tap is recognized. |
| `HIGH_SAMPLING_RATE_SENSORS` | Enables responsive accelerometer sampling for accurate short-interval tap detection. |
| `RECEIVE_BOOT_COMPLETED` | Automatically restarts detection after a phone reboot (only when enabled in Settings). |
| `WAKE_LOCK` & `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Prevents sensor sampling stalls during background operation. |
| `<queries>` (`ACTION_MAIN` / `CATEGORY_LAUNCHER`) | Populates the App Selection screen with installed launchable apps on Android 11+. |

---

## 🔒 Privacy & Security First

- ❌ **No `INTERNET` permission** — The app cannot send or receive any data over the network.
- ❌ **No analytics, telemetry, or ads** — Zero tracking SDKs.
- ❌ **No access to contacts, camera, microphone, storage, or location**.
- ✅ **100% On-Device** — All motion analysis, settings (`DataStore Preferences`), and app lookups stay strictly local on your phone.

---

## 🗂️ Project Structure

```text
Haptic-Motion-App/
├── app/src/main/
│   ├── AndroidManifest.xml                      # Permissions, FGS specialUse, Accessibility & BootReceiver
│   ├── java/com/example/
│   │   ├── MainActivity.kt                      # Edge-to-edge navigation, lifecycle permission sync
│   │   ├── data/
│   │   │   ├── ApplicationRepository.kt         # PackageManager app discovery, icon loading & launching
│   │   │   └── PreferencesRepository.kt         # Jetpack DataStore Preferences persistence
│   │   ├── model/
│   │   │   ├── AppInfo.kt                       # Launchable app metadata model
│   │   │   ├── GestureSettings.kt               # Sensitivity presets, thresholds & timing settings
│   │   │   └── SensorReading.kt                 # Live telemetry & tap state machine model
│   │   ├── receiver/
│   │   │   └── BootReceiver.kt                  # Auto-start service after reboot / app update
│   │   ├── sensor/
│   │   │   └── DoubleTapGestureDetector.kt      # Accelerometer + Gyroscope impulse detection engine
│   │   ├── service/
│   │   │   ├── GestureDetectionService.kt       # Persistent foreground service & 4-tier app launcher
│   │   │   └── DoubleTapAccessibilityService.kt # Optional unbreakable background execution engine
│   │   └── ui/
│   │       ├── DoubleTapViewModel.kt            # MVVM StateFlow coordinator
│   │       ├── LaunchTrampolineActivity.kt      # Translucent background launch handoff activity
│   │       ├── components/
│   │       │   └── AppIconImage.kt              # Adaptive Drawable-to-Compose bitmap renderer
│   │       ├── screens/
│   │       │   ├── DashboardScreen.kt           # Master toggle, target app, monitor & HyperOS guide
│   │       │   ├── AppSelectionScreen.kt        # Searchable, filterable installed app picker
│   │       │   ├── LiveSensorScreen.kt          # Real-time impulse canvas meter & threshold slider
│   │       │   └── SettingsScreen.kt            # Timing sliders, feedback switches & system shortcuts
│   │       └── theme/                           # Material 3 ColorScheme, Typography & Theme
│   └── res/
│       ├── drawable/                            # Custom adaptive launcher icon assets
│       ├── values/strings.xml                   # App name & accessibility service description
│       └── xml/accessibility_service_config.xml # Accessibility service declaration
└── app/src/test/java/com/example/
    └── ExampleRobolectricTest.kt                # Local JVM Robolectric & threshold unit tests
```

---

## 🛠️ Build & Installation

### Prerequisites
- **Android Studio** (Ladybug or newer recommended)
- **JDK 11+**
- **Android Device** (Physical device strongly recommended for testing real accelerometer impulses; Android 7.0 / API 24+)

### Build from Source

```bash
# 1. Clone the repository
git clone https://github.com/mrp44rth/Haptic-Motion-App
cd Haptic-Motion-App

# 2. Run unit & Robolectric tests
./gradlew :app:testDebugUnitTest

# 3. Build a debug APK
./gradlew :app:assembleDebug
```

The debug APK will be generated at:
```text
app/build/outputs/apk/debug/app-debug.apk
```

### Generate a Release APK / AAB
In Android Studio:
1. Go to **Build → Generate Signed App Bundle / APK...**
2. Choose **APK** or **Android App Bundle (AAB)** and sign with your keystore.
3. Install on your device via USB (`adb install app-release.apk`) or transfer directly to your phone.

---

## ⚠️ Known Hardware Limitations

- **Case Dampening**: Thick rubber or rugged cases absorb shockwaves. Use the **Live Sensor & Calibration** screen to lower the threshold (`~2.8–3.5 m/s²`) if needed.
- **Sensor Variations**: Accelerometer sensitivity and polling jitter vary across OEM hardware. Calibration ensures optimal accuracy on your specific device.
- **Emulators**: Standard Android Emulators do not generate realistic chassis tap impulses; test physical double taps on a real smartphone.

---

## 📄 License

Distributed under the **MIT License**. Feel free to fork, customize, and contribute!

---

<div align="center">
  <b>Built with ❤️ using Kotlin & Jetpack Compose</b><br/>
  <sub>If you found this project useful, consider giving it a ⭐ on GitHub!</sub>
</div>
