package dev.codex.aaservershortcut

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast

object Flow {
    const val MODE_ON = "MODE_ON"
    const val MODE_OFF = "MODE_OFF"
    const val EXTRA_MODE = "mode"

    fun run(activity: ShortcutRouterActivity, mode: String) {
        activity.setStatus("Preparing ${if (mode == MODE_ON) "AA Setup ON" else "AA Setup OFF"}…")
        Thread {
            val failures = mutableListOf<String>()
            fun command(label: String, cmd: String, fallback: String? = null): Boolean {
                val result = if (cmd.isBlank()) arrayOf("-1", "Not configured") else ShizukuShell.run(activity, cmd)
                if (result[0] == "0") return true
                if (fallback != null) {
                    val second = ShizukuShell.run(activity, fallback)
                    if (second[0] == "0") return true
                }
                failures.add(label)
                return false
            }
            if (mode == MODE_ON) {
                activity.setStatus("Enabling Bluetooth…")
                command("Bluetooth", "svc bluetooth enable")
                activity.setStatus("Enabling location…")
                command("Location", "cmd location set-location-enabled true", "settings put secure location_mode 3")
                activity.setStatus("Starting hotspot…")
                command("Hotspot", Config.HOTSPOT_ON_CMD)
                Thread.sleep(2000)
                ToggleState.arm(MODE_ON)
            } else {
                ToggleState.arm(MODE_OFF)
                activity.setStatus("Stopping Android Auto server and hotspot…")
                command("Hotspot", Config.HOTSPOT_OFF_CMD)
                activity.setStatus("Disabling Bluetooth and location…")
                command("Bluetooth", "svc bluetooth disable")
                command("Location", "cmd location set-location-enabled false", "settings put secure location_mode 0")
            }
            activity.runOnUiThread {
                if (failures.isNotEmpty()) Toast.makeText(activity, "Manual action needed: " + failures.joinToString(), Toast.LENGTH_LONG).show()
                val fallbackStarted = ManualFallback.open(activity, failures)
                if (!fallbackStarted) openAndroidAuto(activity)
                activity.targetStarted()
            }
        }.start()
    }

    fun openAndroidAuto(activity: Activity): Boolean = try {
        val intent = activity.packageManager.getLaunchIntentForPackage("com.google.android.projection.gearhead")
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent == null) false else { activity.startActivity(intent); true }
    } catch (_: Throwable) { false }
}

object ManualFallback {
    fun open(activity: Activity, failures: List<String>): Boolean {
        if (failures.isEmpty()) return false
        return try {
            when {
                "Bluetooth" in failures -> {
                    if (android.os.Build.VERSION.SDK_INT >= 31 && activity.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                        activity.requestPermissions(arrayOf(android.Manifest.permission.BLUETOOTH_CONNECT), 41)
                        false
                    } else { activity.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)); true }
                }
                "Location" in failures -> { activity.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); true }
                "Hotspot" in failures -> {
                    try { activity.startActivity(Intent("android.settings.TETHER_SETTINGS")) }
                    catch (_: Throwable) { activity.startActivity(Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings")) }
                    true
                }
                else -> false
            }
        } catch (_: Throwable) { false }
    }
}

class ShortcutRouterActivity : Activity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var permissionListener: rikka.shizuku.Shizuku.OnRequestPermissionResultListener? = null
    private val safetyFinish = Runnable { finish() }
    private lateinit var status: TextView
    private var flowStarted = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(28, 24, 28, 24) }
        panel.addView(ProgressBar(this))
        status = TextView(this).apply { textSize = 16f; gravity = Gravity.CENTER; text = "Starting AA Setup…" }
        panel.addView(status)
        setContentView(panel)
        mainHandler.postDelayed(safetyFinish, 5_000)
        val mode = intent.getStringExtra(Flow.EXTRA_MODE)
        if (mode != Flow.MODE_ON && mode != Flow.MODE_OFF) { finish(); return }
        try {
            if (rikka.shizuku.Shizuku.pingBinder() && rikka.shizuku.Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                val listener = rikka.shizuku.Shizuku.OnRequestPermissionResultListener { _, _ ->
                    permissionListener?.let { rikka.shizuku.Shizuku.removeRequestPermissionResultListener(it) }
                    permissionListener = null
                    startFlow(mode)
                }
                permissionListener = listener
                rikka.shizuku.Shizuku.addRequestPermissionResultListener(listener)
                rikka.shizuku.Shizuku.requestPermission(102)
                setStatus("Waiting for Shizuku permission…")
                return
            }
        } catch (_: Throwable) { }
        startFlow(mode)
    }

    private fun startFlow(mode: String) { if (!flowStarted) { flowStarted = true; Flow.run(this, mode) } }
    fun setStatus(value: String) { runOnUiThread { if (::status.isInitialized) status.text = value } }
    fun targetStarted() { mainHandler.removeCallbacks(safetyFinish); finish() }
    override fun onDestroy() { permissionListener?.let { rikka.shizuku.Shizuku.removeRequestPermissionResultListener(it) }; mainHandler.removeCallbacks(safetyFinish); super.onDestroy() }
}
