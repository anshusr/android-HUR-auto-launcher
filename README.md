# AA Setup

Kotlin Android app, minSdk 26 and targetSdk 35. It provides pinned ON/OFF shortcuts, runs the configured shell steps through the Shizuku UserService, and uses a package-scoped AccessibilityService to operate Android Auto's head unit server menu.

## Setup

1. Install/start Shizuku and authorize AA Setup.
2. Enable AA Setup in Android Accessibility settings.
3. Pin the ON and OFF shortcuts in AA Setup.
4. Optionally enter the car Bluetooth MAC to enable ACL connect/disconnect auto-triggering. Blank disables it.

Hotspot startup invokes `cmd wifi start-softap` without arguments so it does not replace the user's SSID or security settings. Android builds that require explicit `start-softap` arguments fall back to the device's hotspot settings screen. The app never sets a hotspot password.

Bluetooth auto-triggering uses the Android 14/15 PendingIntent background-activity opt-in for the explicit router activity. The system or device policy can still deny background launches. Accessibility automation also depends on Android Auto's UI labels matching the expected controls.

## Build

Open in Android Studio or run `gradle assembleDebug` with Android SDK Platform 35 and Build Tools 35.0.0 installed. APK path: `app/build/outputs/apk/debug/app-debug.apk`.
