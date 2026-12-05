# android-HUR-auto-launcher

## AA Setup

Kotlin Android app, minSdk 26 and targetSdk 35. It provides pinned ON/OFF shortcuts, runs the configured shell steps through the Shizuku UserService, and uses a package-scoped AccessibilityService to operate Android Auto's head unit server menu.

### Setup

1. Install/start Shizuku and authorize AA Setup.
2. Enable AA Setup in Android Accessibility settings.
3. Pin the ON and OFF shortcuts in AA Setup.
4. Optionally enter the car Bluetooth MAC to enable ACL connect/disconnect auto-triggering. Blank disables it.

The default Shizuku hotspot commands create a 2.4 GHz WPA2 network named `PixelAA` with password `12345678`. Change these in `Config.kt` if required by the device.

Android 14/15 may block an activity launch from a background Bluetooth broadcast. The receiver uses the requested `FLAG_ACTIVITY_NEW_TASK` launch; the system may still prevent zero-tap activation. Accessibility automation also depends on Android Auto's UI labels matching the expected controls.

### Build

Open in Android Studio or run `gradle assembleDebug` with Android SDK Platform 35 and Build Tools 35.0.0 installed. APK path: `release/AA-Setup.apk`.
