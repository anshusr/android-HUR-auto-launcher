package dev.codex.aaservershortcut

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }
        content.addView(TextView(this).apply {
            text = "AA Setup"
            textSize = 28f
        })
        content.addView(TextView(this).apply {
            text = "Shortcuts for Android Auto and hotspot settings. Turn on the hotspot and start or stop the head unit server in Android Auto manually."
            textSize = 16f
            setPadding(0, 12, 0, 16)
        })

        content.addView(button("Open Android Auto") { openAndroidAuto() })
        content.addView(button("Pin Android Auto shortcut") {
            pin("aa_auto", "Android Auto", Destination.ANDROID_AUTO)
        })
        content.addView(button("Open hotspot settings") { openHotspotSettings() })
        content.addView(button("Pin hotspot settings shortcut") {
            pin("aa_hotspot_settings", "Hotspot settings", Destination.HOTSPOT_SETTINGS)
        })
        content.addView(button("Open Bluetooth settings") {
            startSettings(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        })

        setContentView(ScrollView(this).apply {
            addView(content, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun pin(id: String, label: String, destination: String) {
        val intent = Intent(this, ShortcutRouterActivity::class.java)
            .setAction("dev.codex.aasetup.$id")
            .putExtra(ShortcutRouterActivity.EXTRA_DESTINATION, destination)
        val shortcut = ShortcutInfoCompat.Builder(this, id)
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(IconCompat.createWithResource(this, R.drawable.ic_car))
            .setIntent(intent)
            .build()
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            toast("This launcher cannot pin shortcuts")
        } else {
            ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)
        }
    }

    private fun openAndroidAuto() {
        val intent = packageManager.getLaunchIntentForPackage(ANDROID_AUTO_PACKAGE)
        if (intent == null) toast("Android Auto is not installed") else startSettings(intent)
    }

    private fun openHotspotSettings() = startSettings(Intent(Settings.ACTION_WIRELESS_SETTINGS))

    private fun startSettings(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: Throwable) {
            if (intent.action == Settings.ACTION_WIRELESS_SETTINGS) {
                try {
                    startActivity(Intent(Settings.ACTION_SETTINGS))
                } catch (_: Throwable) {
                    toast("Could not open Settings")
                }
            } else {
                toast("Could not open the requested settings page")
            }
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"
    }
}

object Destination {
    const val ANDROID_AUTO = "android_auto"
    const val HOTSPOT_SETTINGS = "hotspot_settings"
}

class ShortcutRouterActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val destination = intent.getStringExtra(EXTRA_DESTINATION) ?: when (intent.getStringExtra("mode")) {
            "MODE_ON", "MODE_OFF" -> Destination.ANDROID_AUTO
            else -> null
        }
        when (destination) {
            Destination.ANDROID_AUTO -> openAndroidAuto()
            Destination.HOTSPOT_SETTINGS -> openSettings(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            else -> Toast.makeText(this, "Unknown shortcut", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    private fun openAndroidAuto() {
        val launchIntent = packageManager.getLaunchIntentForPackage(MainActivity.ANDROID_AUTO_PACKAGE)
        if (launchIntent == null) {
            Toast.makeText(this, "Android Auto is not installed", Toast.LENGTH_LONG).show()
            return
        }
        try {
            startActivity(launchIntent)
        } catch (_: Throwable) {
            Toast.makeText(this, "Could not open Android Auto", Toast.LENGTH_LONG).show()
        }
    }

    private fun openSettings(intent: Intent) {
        try {
            startActivity(intent)
        } catch (_: Throwable) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (_: Throwable) {
                Toast.makeText(this, "Could not open Settings", Toast.LENGTH_LONG).show()
            }
        }
    }

    companion object {
        const val EXTRA_DESTINATION = "destination"
    }
}
