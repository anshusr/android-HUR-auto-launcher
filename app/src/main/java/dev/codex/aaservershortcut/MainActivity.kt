package dev.codex.aaservershortcut

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    companion object {
        const val PREFS = "aa_setup_prefs"
        const val KEY_CAR_MAC = "car_bt_mac"
        const val KEY_HOTSPOT_SSID = "hotspot_ssid"
        const val KEY_HOTSPOT_PASSWORD = "hotspot_password"
    }
    private lateinit var status: TextView
    private lateinit var macInput: EditText
    private lateinit var hotspotNameInput: EditText
    private lateinit var hotspotPasswordInput: EditText
    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, result ->
        updateStatus()
        if (result != android.content.pm.PackageManager.PERMISSION_GRANTED) toast("Shizuku permission denied; shortcuts will use manual settings.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 32, 32, 32) }
        layout.addView(TextView(this).apply { text = "AA Setup"; textSize = 28f })
        status = TextView(this)
        layout.addView(status)
        layout.addView(Button(this).apply { text = "Pin AA Setup ON"; setOnClickListener { pin("aa_on", "AA Setup ON", Flow.MODE_ON) } })
        layout.addView(Button(this).apply { text = "Pin AA Setup OFF"; setOnClickListener { pin("aa_off", "AA Setup OFF", Flow.MODE_OFF) } })
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        hotspotNameInput = EditText(this).apply {
            hint = "Hotspot name (SSID)"
            setSingleLine(true)
            setText(prefs.getString(KEY_HOTSPOT_SSID, Config.DEFAULT_HOTSPOT_SSID).orEmpty())
        }
        layout.addView(hotspotNameInput)
        hotspotPasswordInput = EditText(this).apply {
            hint = "Hotspot password (8–63 characters)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            setText(prefs.getString(KEY_HOTSPOT_PASSWORD, Config.DEFAULT_HOTSPOT_PASSWORD).orEmpty())
        }
        layout.addView(hotspotPasswordInput)
        layout.addView(Button(this).apply {
            text = "Save hotspot credentials"
            setOnClickListener {
                val ssid = hotspotNameInput.text.toString().trim()
                val password = hotspotPasswordInput.text.toString()
                if (ssid.isBlank() || ssid.length > 32) {
                    toast("Enter a hotspot name of 1–32 characters")
                } else if (password.length !in 8..63) {
                    toast("Enter a hotspot password of 8–63 characters")
                } else {
                    prefs.edit().putString(KEY_HOTSPOT_SSID, ssid).putString(KEY_HOTSPOT_PASSWORD, password).apply()
                    toast("Hotspot credentials saved")
                }
            }
        })
        layout.addView(TextView(this).apply { text = "AA Setup starts a WPA2 hotspot on 2.4 GHz using these credentials." })
        val currentMac = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_CAR_MAC, Config.CAR_BT_MAC).orEmpty()
        macInput = EditText(this).apply { hint = "Car Bluetooth MAC (optional)"; setSingleLine(true); setText(currentMac) }
        layout.addView(macInput)
        layout.addView(Button(this).apply {
            text = "Save car Bluetooth MAC"
            setOnClickListener {
                val value = macInput.text.toString().trim()
                if (value.isNotBlank() && android.os.Build.VERSION.SDK_INT >= 31 && checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(android.Manifest.permission.BLUETOOTH_CONNECT), 42)
                }
                getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_CAR_MAC, value).apply()
                toast(if (value.isBlank()) "Bluetooth auto-trigger disabled" else "Car Bluetooth MAC saved")
            }
        })
        layout.addView(TextView(this).apply { text = "Blank disables Bluetooth auto-trigger. Android may restrict background shortcut launches." })
        layout.addView(Button(this).apply { text = "Accessibility settings"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } })
        layout.addView(Button(this).apply { text = "Open Shizuku"; setOnClickListener { launchShizuku() } })
        setContentView(ScrollView(this).apply { addView(layout) })
        updateStatus()
        checkShizuku()
    }

    private fun checkShizuku() {
        try {
            if (!Shizuku.pingBinder()) { toast("Shizuku isn't running. Open Shizuku, start it, and retry"); return }
            if (Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) Shizuku.requestPermission(100)
        } catch (_: Throwable) { toast("Shizuku isn't available; shortcuts will use manual settings.") }
    }

    private fun pin(id: String, label: String, mode: String) {
        val intent = Intent(this, ShortcutRouterActivity::class.java).setAction("dev.codex.aasetup.$id").putExtra(Flow.EXTRA_MODE, mode)
        val info = ShortcutInfoCompat.Builder(this, id).setShortLabel(label).setLongLabel(label).setIcon(IconCompat.createWithResource(this, R.drawable.ic_car)).setIntent(intent).build()
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) toast("This launcher cannot pin shortcuts")
        else ShortcutManagerCompat.requestPinShortcut(this, info, null)
    }

    private fun updateStatus() {
        status.text = try { if (!Shizuku.pingBinder()) "Shizuku: not running" else if (Shizuku.checkSelfPermission() == 0) "Shizuku: connected and authorized" else "Shizuku: permission needed" } catch (_: Throwable) { "Shizuku: unavailable" }
        if (::macInput.isInitialized) macInput.setText(getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_CAR_MAC, Config.CAR_BT_MAC).orEmpty())
    }
    private fun launchShizuku() { try { startActivity(packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api") ?: Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(android.net.Uri.parse("package:moe.shizuku.privileged.api"))) } catch (_: Throwable) { toast("Install Shizuku to use privileged setup") } }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    override fun onResume() { super.onResume(); updateStatus() }
    override fun onDestroy() { Shizuku.removeRequestPermissionResultListener(permissionListener); super.onDestroy() }
}
