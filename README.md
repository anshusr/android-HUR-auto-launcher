# AA Setup

Kotlin Android app, minSdk 26 and targetSdk 35. It provides pinned ON/OFF shortcuts, runs the configured shell steps through the Shizuku UserService, and uses a package-scoped AccessibilityService to operate Android Auto's head unit server menu.

## Setup

1. Install/start Shizuku and authorize AA Setup.
2. Enable AA Setup in Android Accessibility settings.
3. Pin the ON and OFF shortcuts in AA Setup.
4. Enter the hotspot name (SSID) and password, then save. The ON flow starts a WPA2 2.4 GHz hotspot with those values; password must be 8–63 characters. These credentials are stored in the app's private preferences.
5. Optionally enter the car Bluetooth MAC to enable ACL connect/disconnect auto-triggering. Blank disables it.

Hotspot startup invokes `cmd wifi start-softap <SSID> wpa2 <password> -b 2` through Shizuku. When credentials are empty or the command is unsupported/denied, the app falls back to the device's hotspot settings screen.

Bluetooth auto-triggering uses the Android 14/15 PendingIntent background-activity opt-in for the explicit router activity. The system or device policy can still deny background launches. Accessibility automation targets Android Auto's `More options`, `Start head unit server`, and `Stop head unit server` labels; it polls the menu for up to three seconds and returns Home after clicking a control. It depends on the installed Android Auto version exposing these labels and the service being enabled.

## Build

Open in Android Studio or run `gradle assembleDebug` with Android SDK Platform 35 and Build Tools 35.0.0 installed. APK path: `app/build/outputs/apk/debug/app-debug.apk`.
