package dev.codex.aaservershortcut

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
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
            fun command(label: String, cmd: String, fallback: String? = null) {
                val result = if (cmd.isBlank()) arrayOf("-1", "Not configured") else ShizukuShell.run(activity, cmd)
                if (isCommandSuccess(result)) return
                if (fallback != null && isCommandSuccess(ShizukuShell.run(activity, fallback))) return
                failures.add(label)
            }
            if (mode == MODE_ON) {
                activity.setStatus("Enabling Bluetooth…")
                command("Bluetooth", "svc bluetooth enable")
                activity.setStatus("Enabling location…")
                command("Location", "cmd location set-location-enabled true", "settings put secure location_mode 3")
                activity.setStatus("Starting hotspot…")
                val prefs = activity.getSharedPreferences(MainActivity.PREFS, Activity.MODE_PRIVATE)
                val ssid = prefs.getString(MainActivity.KEY_HOTSPOT_SSID, Config.DEFAULT_HOTSPOT_SSID).orEmpty()
                val password = prefs.getString(MainActivity.KEY_HOTSPOT_PASSWORD, Config.DEFAULT_HOTSPOT_PASSWORD).orEmpty()
                command("Hotspot", Config.hotspotOnCommand(ssid, password))
                Thread.sleep(2000)
                ToggleState.arm(MODE_ON)
            } else {
                ToggleState.arm(MODE_OFF)
                activity.setStatus("Stopping Android Auto server and hotspot…")
                command("Hotspot", Config.HOTSPOT_OFF_CMD)
                activity.setStatus("Disabling Bluetooth and location…")
                command("Bluetooth", "svc bluetooth disable")
                command("Location", "cmd location set-location-enabled false", "settings put secure location_mode 0")
                ToggleState.arm(MODE_OFF)
            }
            activity.runOnUiThread { activity.flowFinished(failures, mode) }
        }.start()
    }

    private fun isCommandSuccess(result: Array<String>): Boolean {
        if (result.firstOrNull() != "0") return false
        val output = result.getOrNull(1).orEmpty().lowercase()
        return listOf("failed", "failure", "error", "exception", "unknown command", "unknown option", "required argument", "usage:").none(output::contains)
    }

    fun openAndroidAuto(activity: Activity): Boolean {
        val packageName = "com.google.android.projection.gearhead"
        val setupIntent = Intent("com.google.android.gms.car.ACTION_CAR_SETUP")
            .setPackage(packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            if (setupIntent.resolveActivity(activity.packageManager) != null) {
                activity.startActivity(setupIntent)
                return true
            }
        } catch (_: Throwable) { }
        return try {
            val launchIntent = activity.packageManager.getLaunchIntentForPackage(packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launchIntent == null) false else { activity.startActivity(launchIntent); true }
        } catch (_: Throwable) { false }
    }
}

class ShortcutRouterActivity : Activity() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var permissionListener: rikka.shizuku.Shizuku.OnRequestPermissionResultListener? = null
    private val safetyFinish = Runnable { finish() }
    private lateinit var status: TextView
    private var flowStarted = false
    private var fallbackDialog: AlertDialog? = null
    private val pendingFallbacks = mutableListOf<String>()
    private var currentMode = Flow.MODE_ON
    private var startedFallback = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(28, 24, 28, 24) }
        panel.addView(ProgressBar(this))
        status = TextView(this).apply { textSize = 16f; gravity = Gravity.CENTER; text = "Starting AA Setup…" }
        panel.addView(status)
        setContentView(panel)
        val mode = intent.getStringExtra(Flow.EXTRA_MODE)
        if (mode != Flow.MODE_ON && mode != Flow.MODE_OFF) { finish(); return }
        currentMode = mode
        try {
            if (rikka.shizuku.Shizuku.pingBinder() && rikka.shizuku.Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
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
    fun setStatus(value: String) { runOnUiThread { if (!isFinishing && ::status.isInitialized) status.text = value } }

    fun flowFinished(failures: List<String>, mode: String) {
        if (failures.isNotEmpty()) {
            pendingFallbacks.clear()
            pendingFallbacks.addAll(failures)
            Toast.makeText(this, "Manual action needed: ${failures.joinToString()}", Toast.LENGTH_LONG).show()
            showFallbackChoices()
            return
        }
        launchTargetAndFinish()
    }

    private fun showFallbackChoices() {
        if (isFinishing || fallbackDialog?.isShowing == true) return
        val choices = pendingFallbacks.map { fallbackLabel(it, currentMode) }.toMutableList()
        choices.add("Continue to Android Auto")
        fallbackDialog = AlertDialog.Builder(this)
            .setTitle("Some setup steps need manual action")
            .setItems(choices.toTypedArray()) { _, index ->
                if (index == pendingFallbacks.size) { launchTargetAndFinish(); return@setItems }
                val step = pendingFallbacks.removeAt(index)
                val intent = fallbackIntent(step, currentMode)
                if (intent != null) {
                    try { startActivity(intent); startedFallback = true }
                    catch (_: Throwable) { showFallbackChoices() }
                }
            }.setOnCancelListener { launchTargetAndFinish() }.create()
        fallbackDialog?.show()
    }

    private fun fallbackLabel(step: String, mode: String) = when (step) {
        "Bluetooth" -> if (mode == Flow.MODE_ON) "Enable Bluetooth" else "Bluetooth settings to turn it off"
        "Location" -> "Location settings"
        else -> "Hotspot settings"
    }

    private fun fallbackIntent(step: String, mode: String): Intent? = when (step) {
        "Bluetooth" -> if (mode == Flow.MODE_ON) {
            if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 41)
                null
            } else Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
        } else Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        "Location" -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
        "Hotspot" -> try {
            Intent("android.settings.TETHER_SETTINGS").also { intent ->
                if (intent.resolveActivity(packageManager) == null) {
                    intent.setClassName("com.android.settings", "com.android.settings.TetherSettings")
                }
            }
        } catch (_: Throwable) { Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings") }
        else -> null
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
                try { startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)); startedFallback = true } catch (_: Throwable) { showFallbackChoices() }
            } else showFallbackChoices()
        }
    }

    private fun launchTargetAndFinish() {
        fallbackDialog?.dismiss()
        ToggleState.arm(currentMode)
        val started = Flow.openAndroidAuto(this)
        if (started) {
            finish()
        } else {
            setStatus("Could not open Android Auto")
            mainHandler.postDelayed(safetyFinish, 5_000)
        }
    }

    override fun onResume() {
        super.onResume()
        if (startedFallback) {
            startedFallback = false
            if (pendingFallbacks.isNotEmpty()) showFallbackChoices()
            else launchTargetAndFinish()
        }
    }

    override fun onDestroy() {
        permissionListener?.let { rikka.shizuku.Shizuku.removeRequestPermissionResultListener(it) }
        mainHandler.removeCallbacks(safetyFinish)
        super.onDestroy()
    }
}
