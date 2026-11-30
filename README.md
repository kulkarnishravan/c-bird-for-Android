# C-bird

**C-bird** is a native Android file manager built with Kotlin and Jetpack Compose. It features a clean light blue and white interface (with an optional dark mode toggle), USB OTG drive support on launch, fast folder navigation, copy/cut/paste workflows, and touch drag-and-drop.

## Features

- **USB OTG Default Launch**: Automatically checks for USB Host (OTG) hardware support on startup, opens directly into mounted USB drives (or lists detected removable volumes with one-tap Storage Access Framework access), and listens for live USB attach/detach events. On devices without OTG support, it displays a `"Device is not compatible"` error toast while still allowing access to the local workspace.
- **Copy, Cut & Paste**: Single-item overflow menus and multi-select action bar, dimmed cut-item visual state, a persistent floating clipboard dock (`Paste Here`), and conflict resolution (`Replace`, `Keep Both`, or `Cancel`).
- **Drag-and-Drop**: Grab any file or folder by its drag handle (or long-press and drag) to move or copy it onto any visible folder, the `.. Parent folder` row, any ancestor breadcrumb chip, or any quick-access location. Toggle between **Drag: Move** and **Drag: Copy** in the toolbar.
- **Easy Folder Navigation**: Interactive breadcrumb trail, quick-access locations (or adaptive side rail on tablets/foldables), recursive folder search, sorting (Name, Modified, Size, Type), and List/Grid view switching.
- **File Management & Previews**: Create folders and text files, rename, delete, inspect file properties, edit text/code files in an inline monospace editor, preview images, import device files/media with zero broad storage permissions, and mount external folders via Android's Storage Access Framework (SAF).
- **Light Blue & White Theme + Dark Mode**: Crisp sky-blue and white default theme with an instant dark mode toggle persisted via Jetpack DataStore.

## Tech Stack & Requirements

| Component | Version / Requirement |
| --- | --- |
| **Language** | Kotlin (`2.4.21`) |
| **UI Toolkit** | Jetpack Compose + Material 3 |
| **Android Gradle Plugin** | `9.1.1` |
| **Gradle** | `9.3.1` |
| **Android SDK** | `compileSdk = 36` (minor 1), `targetSdk = 36`, `minSdk = 24` |
| **JDK** | JDK 17 or JDK 21 (bytecode target Java 11) |
| **API Keys** | None required (runs 100% locally on-device) |

---

## Prerequisites

Before running the project locally, install:

1. **Android Studio** (latest stable version supporting AGP 9.x and Android SDK 36).
2. **Android SDK Platform 36** and **Android SDK Build-Tools** (install via **Android Studio → Settings/Preferences → Languages & Frameworks → Android SDK**).
3. **JDK 17 or 21** (Android Studio bundles JetBrains Runtime; for CLI builds, ensure `JAVA_HOME` points to JDK 17+).
4. **Android SDK Platform-Tools (`adb`)** (included with Android Studio) if installing from the command line.
5. *(Optional, for CLI builds)* **Gradle 9.3.1** installed locally if you prefer building outside Android Studio.

---

## Local Installation & Setup

### 1. Get the Project Files

Clone the repository (or unzip the exported project archive) and enter the project root directory:

```bash
git clone <your-repository-url>
cd C-bird
```

### 2. Restore the Debug Keystore

The debug build configuration (`app/build.gradle.kts`) signs debug APKs using `debug.keystore` in the project root. The repository includes `debug.keystore.base64` so you can decode it locally before building:

**macOS / Linux:**

```bash
base64 -d debug.keystore.base64 > debug.keystore
```

> Note: On older macOS versions where `-d` is not recognized, use `base64 -D -i debug.keystore.base64 -o debug.keystore`.

**Windows (PowerShell):**

```powershell
[IO.File]::WriteAllBytes("debug.keystore", [Convert]::FromBase64String((Get-Content "debug.keystore.base64" -Raw)))
```

*(Alternative)* If you prefer generating a brand-new local debug keystore instead:

```bash
keytool -genkey -v -keystore debug.keystore \
  -storepass android -alias androiddebugkey -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=Android Debug,O=Android,C=US"
```

### 3. Configure Android SDK Location (CLI builds only)

If you are opening the project in **Android Studio**, the IDE automatically detects your SDK path.

If you are building from the **command line**, make sure `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) is set in your shell:

**macOS / Linux:**

```bash
export ANDROID_HOME="$HOME/Library/Android/sdk" # Linux: "$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
```

**Windows (PowerShell):**

```powershell
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:PATH += ";$env:ANDROID_HOME\platform-tools"
```

---

## Running the App

### Option A: Run with Android Studio (Recommended)

1. Launch **Android Studio** and select **Open**.
2. Choose the root folder of this project (the folder containing `settings.gradle.kts`).
3. Wait for **Gradle Sync** to finish downloading dependencies.
4. Select a target device in the top toolbar:
   - **Physical Android device** (recommended for testing real USB OTG flash drives): Enable **Developer Options → USB Debugging** on your phone and connect it via USB.
   - **Android Emulator**: Create/start an AVD with API 24+ (API 34–36 recommended) via **Device Manager**.
5. Click the **Run (`▶`)** button (or press `Shift + F10` on Windows/Linux, `Control + R` on macOS).

### Option B: Build and Install from the Command Line

1. Build the debug APK:

   ```bash
   gradle :app:assembleDebug
   ```

   The compiled APK will be output to:

   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```

2. Verify a device or emulator is connected:

   ```bash
   adb devices
   ```

3. Install and launch the app on the connected device:

   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   adb shell monkey -p com.example -c android.intent.category.LAUNCHER 1
   ```

---

## Running Unit Tests

Run the local JVM unit tests (file name sanitization, conflict renaming, size formatting, and file categorization):

```bash
gradle :app:testDebugUnitTest --tests com.example.ExampleUnitTest
```

---

## Testing USB OTG Behavior Locally

- **On an OTG-enabled physical Android phone**:
  1. Launch **C-bird**. It opens on **USB Drives** with an **OTG READY** indicator.
  2. Plug in a USB flash drive via a USB-C / Micro-USB OTG adapter.
  3. The drive appears automatically (or tap **Refresh USB drives**). Tap **Grant access** once to authorize read/write access via Android's Storage Access Framework; subsequent launches open straight into the mounted drive.
- **On a non-OTG device or standard emulator without `android.hardware.usb.host`**:
  1. Launch **C-bird**.
  2. You will see the native error toast **`Device is not compatible`** and the USB OTG incompatibility panel.
  3. Tap **Open Local Workspace** (or the **Workspace** chip) to explore, copy, cut, paste, and drag-and-drop files locally.

---

## Project Structure

```text
.
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt                  # Edge-to-edge host & dependency wiring
│       │   │   ├── data/
│       │   │   │   ├── FileModels.kt                # Models, sorting/view enums & formatters
│       │   │   │   ├── FileRepository.kt            # Local & SAF file operations engine
│       │   │   │   ├── PreferencesRepository.kt     # DataStore preferences (theme, view, pins)
│       │   │   │   ├── SafRepositoryHelper.kt       # Native DocumentsContract SAF operations
│       │   │   │   └── UsbOtgManager.kt             # OTG detection, StorageManager & UsbManager
│       │   │   └── ui/
│       │   │       ├── components/                  # Rows, cards, bars, dialogs & USB panel
│       │   │       ├── dragdrop/DragDropState.kt    # Touch drag-and-drop controller & ghost overlay
│       │   │       ├── screens/FileManagerScreen.kt # Adaptive screen & system pickers
│       │   │       ├── theme/                       # Light blue/white & dark palettes + fonts
│       │   │       └── viewmodel/FileManagerViewModel.kt
│       │   └── res/                                 # Bundled fonts, strings, adaptive launcher icon
│       └── test/java/com/example/                   # JVM & Robolectric unit tests
├── build.gradle.kts
├── debug.keystore.base64
├── gradle/libs.versions.toml
├── gradle.properties
└── settings.gradle.kts
```

---

## Troubleshooting

- **`Keystore file 'debug.keystore' not found`**: Run the `base64` decode step in **Section 2** above to create `debug.keystore` in the project root.
- **SDK 36 missing during Gradle sync**: Open **Android Studio → SDK Manager** and install **Android SDK Platform 36** (and ensure Android Studio is updated to a version supporting AGP `9.1.1`).
- **Gradle version mismatch in terminal**: Ensure your local `gradle -v` reports Gradle `9.3.1` or higher, or build directly through Android Studio.
