# AA Setup

AA Setup is a small Android app (minSdk 26, targetSdk 35) that provides home-screen shortcuts to open Android Auto and Android hotspot settings.

## UPI-friendly design

This version does not include or request Shizuku, AccessibilityService, Bluetooth, or other privileged access. It does not automate system toggles. Android requires the user to turn the hotspot on in Settings and to start or stop Android Auto's head unit server manually.

## Use

1. Install AA Setup.
2. Pin the Android Auto and/or Hotspot Settings shortcuts from the app.
3. Use the shortcut to open the desired screen, then complete the action in Android.

If an earlier AA Setup version had its accessibility service enabled, installing this update removes that service component. Check **Settings → Accessibility → Installed apps** afterward; if an old AA Setup entry remains enabled, turn it off or uninstall the previous app before installing this version.

Existing ON/OFF home-screen shortcuts continue to open Android Auto, but they no longer toggle its server. Remove them and pin the new Android Auto and Hotspot Settings shortcuts if you want the updated labels.

## Build

Open in Android Studio or run `gradle assembleDebug` with Android SDK Platform 35 and Build Tools 35.0.0 installed. APK path: `app/build/outputs/apk/debug/app-debug.apk`.
