# DPT Protector Android GUI

This is an Android GUI host for the **original DPT-Shell engine** in this repository.
It calls the original `com.luoye.dpt.Dpt.run(...)` entry point and packages the original shell DEX and native libraries generated from `:shell`.

## Requirements

- Android Studio with Android SDK Platform 36
- Android NDK installed from SDK Manager
- CMake 3.31.1
- JDK 17 for Gradle / Android Gradle Plugin
- Internet access on the first Gradle sync to fetch dependencies

## Build

1. Open the extracted repository root (the folder containing `settings.gradle`) in Android Studio.
2. Wait for Gradle sync.
3. Select the `manager` module and run `assembleDebug`, or run:

   ```bash
   ./gradlew :manager:assembleDebug
   ```

4. Find the APK at:

   `manager/build/outputs/apk/debug/manager-debug.apk`

The manager build triggers `:shell:assembleRelease`, then copies the generated proxy DEX and ABI-specific native libraries into the manager app assets. This means the first build can take longer and requires a working Android NDK/CMake installation.

## Use

- Open DPT Protector.
- Choose an APK using Android's file picker.
- Tap **بدء الحماية**.
- When complete, tap **حفظ الملف المحمي** and choose a destination.

The app runs the engine on a background thread. It uses the upstream default protection options and the upstream default signing keystore. The manager UI currently exposes APK input only; AAB is not offered because the upstream AAB implementation launches external command-line tooling and is not a reliable in-app Android workflow.

## Important

- This wrapper does not implement a substitute protector; it embeds the DPT Java engine and the shell payload produced by the original native shell module.
- Test every protected output on target devices before distribution. The upstream project states that it has limited tests and should be used cautiously in production.
- Keep the upstream license and notices when redistributing.
