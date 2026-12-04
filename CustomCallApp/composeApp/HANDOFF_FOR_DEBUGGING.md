# Context Handoff: CustomCallApp (Android Release Build & Runtime Debugging)

## 1. Project & Architecture Overview
- **App:** `CustomCallApp` (`applicationId = "com.customcall.app"`, `namespace = "com.customcall"`) — Kotlin Multiplatform (KMP) + Compose Multiplatform incoming call screen personalization app (intercepts GSM, WhatsApp, WhatsApp Business, Telegram, and VoIP calls to render custom video call screens).
- **Modules:** `:core:model`, `:core:database`, `:core:media`, `:feature:call-screen`, `:feature:customizer`, `:feature:interceptor`, `:composeApp`.
- **Stack:** Kotlin Multiplatform, Compose Multiplatform, Material 3, Koin DI, Room, `kotlinx.serialization`, Java 17 target, Gradle 8.10.2 with configuration cache enabled.

## 2. Host & Test Device Environment
- **Host OS:** Windows (16 CPU threads, ~13.8 GB usable RAM), PowerShell terminal.
- **Android SDK:** `$env:LOCALAPPDATA\Android\Sdk` (not permanently in system `PATH`; add `platform-tools` per session if needed).
- **Test Device:** Physical Xiaomi phone running HyperOS (`QW9PNFB669UOCIFE`).
  - **ADB targeting:** Always pass `-d` (`adb -d ...`) because an offline `emulator-5562` instance sometimes appears in `adb devices`.
  - **HyperOS permissions:** **USB debugging** and **Install via USB** are both enabled in Developer Options.

## 3. Issues Already Resolved
1. **Windows Native OOM / Commit Charge Crash (`arena.cpp:168`):**
   - **Cause:** 16 parallel workers + uncapped 4 GB Gradle/Kotlin daemons exhausted Windows virtual memory during R8 minification.
   - **Fix Applied (`gradle.properties`):**
     - `org.gradle.jvmargs=-Xmx3072m -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8`
     - `kotlin.daemon.jvmargs=-Xmx2048m -XX:MaxMetaspaceSize=512m`
     - `org.gradle.workers.max=6`
2. **Unsigned Release APK Installation Failure:**
   - **Cause:** `release` build type had `isMinifyEnabled = true` and `isShrinkResources = true` without a `signingConfig`.
   - **Fix Applied (`composeApp/build.gradle.kts`):** Temporarily wired `signingConfig = signingConfigs.getByName("debug")` into `getByName("release")` for local device testing *(must be replaced with a dedicated release keystore before Play Store/public distribution)*.
3. **R8 Release Crash (`ArrayIndexOutOfBoundsException: length=18; index=54`):**
   - **Deobfuscated Stack Trace (`mapping.txt`):** `ActiveDefaultThemeCard` in `composeApp/src/commonMain/kotlin/com/customcall/ui/dashboard/HomeDashboardScreen.kt` (line 195) called `Color(it.accentColorHex.toULong())`.
   - **Root Cause:** `Color(ULong)` expects a pre-shifted 64-bit Compose color value and reads the lowest 6 bits (`54`) as an index into `ColorSpacesArray` (length `18`), whereas `Color(Int)` treats a 32-bit `0xAARRGGBB` integer as `sRGB`.
   - **Fix:** Replace `Color(it.accentColorHex.toULong())` with `Color(it.accentColorHex.toInt())`.

## 4. Current Status & Immediate Next Steps
1. **Apply & Audit Color Fix:**
   - Ensure `HomeDashboardScreen.kt` uses `Color(it.accentColorHex.toInt())`.
   - Sweep all modules for any remaining `toULong()` color conversions:
     ```powershell
     Get-ChildItem -Path composeApp,core,feature -Recurse -Include *.kt | Select-String -Pattern "Color\([^)]*toULong\(\)"
     ```
2. **Rebuild & Reinstall Release APK:**
   ```powershell
   ./gradlew :composeApp:assembleRelease
   $env:PATH += ";$env:LOCALAPPDATA\Android\Sdk\platform-tools"
   adb -d install -r composeApp\build\outputs\apk\release\composeApp-release.apk
   ```
3. **Runtime Smoke Tests (Under R8 Minification & Resource Shrinking):**
   - Verify cold launch and dashboard rendering (`HomeDashboardScreen`).
   - Create/save a theme and contact rule, force-close, and reopen to verify Room + `kotlinx.serialization` + Koin survive R8.
   - Test Theme Studio video selection, trimming, and preview playback.
   - Grant **Notification Access**, **Display over other apps**, **Phone/Call logs**, HyperOS **Autostart**, and **Battery saver -> No restrictions**, then test live GSM/WhatsApp/Telegram incoming call interception.

## 5. Quick Reference: Decoding Any Future Release Stack Trace
```powershell
$retrace = Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk" -Recurse -Filter "retrace.bat" | Select-Object -First 1 -ExpandProperty FullName
Get-Clipboard | & \$retrace composeApp\build\outputs\mapping\release\mapping.txt
```