# OSAMA TRANSLATE — Windows Build & Run Guide

Follow these steps to open, build, and run **OSAMA TRANSLATE** on **Windows 10 / Windows 11**.

---

## 1. Prerequisites on Windows
1. **Android Studio** (Meerkat / Narwhal or newer) — includes the Android SDK and JDK.
   - Download from: https://developer.android.com/studio
2. **Java Development Kit (JDK) 17 or 21** (Android Studio bundles JetBrains Runtime JDK automatically).
3. **Android SDK Components** (install via Android Studio -> *Tools -> SDK Manager*):
   - **Android SDK Platform 36**
   - **Android SDK Build-Tools 36.x**
   - **Android SDK Platform-Tools** (for `adb`)

---

## 2. Opening in Android Studio (Recommended for Beginners)
1. Extract `OSAMA_TRANSLATE_COMPLETE.zip` to a short path without spaces, e.g.:
   `C:\AndroidProjects\OsamaTranslate`
2. Open **Android Studio** -> **Open** -> select `C:\AndroidProjects\OsamaTranslate`.
3. Wait for **Gradle Sync** to finish (first sync downloads Media3, FFmpegKit-16KB, ML Kit, and Room libraries automatically).
   - Note: `app\libs\sherpa-onnx-2.0.3.aar` and `app\src\main\assets\silero_vad.int8.onnx` are already bundled inside the project!
4. Connect an Android phone (with **USB Debugging** enabled) or launch an Android Virtual Device (x86_64/arm64-v8a).
5. Click the green **Run ▶** button to install and open **OSAMA TRANSLATE**.

---

## 3. Building Debug APK via Windows Command Prompt / PowerShell
Open **PowerShell** inside `C:\AndroidProjects\OsamaTranslate`:

```powershell
# Build Debug APK
.\gradlew.bat :app:assembleDebug

# Run Unit & Robolectric Tests
.\gradlew.bat :app:testDebugUnitTest
```

The compiled Debug APK will be generated at:
`app\build\outputs\apk\debug\app-debug.apk`

To install it on a connected Android phone via `adb`:
```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

---

## 4. Troubleshooting on Windows
- **Path too long error**: Extract the ZIP closer to `C:\` (e.g. `C:\OsamaTranslate`).
- **Low RAM during Gradle build**: `gradle.properties` already sets optimal JVM memory flags; close heavy browser tabs if your PC has 8 GB RAM.
- **No API keys needed**: Do NOT create or configure `GEMINI_API_KEY` or Firebase keys; the app runs 100% locally.
