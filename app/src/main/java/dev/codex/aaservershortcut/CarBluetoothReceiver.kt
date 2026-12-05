package dev.codex.aaservershortcut

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.bluetooth.BluetoothDevice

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
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(router)
        } catch (_: Throwable) { }
    }
}
