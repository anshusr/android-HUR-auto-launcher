package dev.codex.aaservershortcut

import android.Manifest
import android.app.ActivityOptions
import android.app.PendingIntent
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

class CarBluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= 31 && context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return
        val configured = context.getSharedPreferences(MainActivity.PREFS, Context.MODE_PRIVATE)
            .getString(MainActivity.KEY_CAR_MAC, Config.CAR_BT_MAC).orEmpty().trim()
        if (configured.isBlank()) return
        val device = try {
            if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            else @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        } catch (_: SecurityException) { null } ?: return
        val address = try { device.address } catch (_: SecurityException) { return }
        if (!address.equals(configured, ignoreCase = true)) return
        val mode = when (intent.action) {
            BluetoothDevice.ACTION_ACL_CONNECTED -> Flow.MODE_ON
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> Flow.MODE_OFF
            else -> return
        }
        try {
            val router = Intent(context, ShortcutRouterActivity::class.java)
                .putExtra(Flow.EXTRA_MODE, mode)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val creatorOptions = ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= 35) {
                creatorOptions.setPendingIntentCreatorBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            }
            val pendingIntent = PendingIntent.getActivity(context, mode.hashCode(), router, flags, creatorOptions.toBundle())
            val senderOptions = ActivityOptions.makeBasic()
            if (Build.VERSION.SDK_INT >= 34) {
                senderOptions.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            }
            pendingIntent.send(context, 0, null, null, null, null, senderOptions.toBundle())
        } catch (_: Throwable) { }
    }
}
