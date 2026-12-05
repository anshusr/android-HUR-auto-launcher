package dev.codex.aaservershortcut

import android.content.ComponentName
import android.content.ServiceConnection
import android.os.IBinder
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object ShizukuShell {
    @Volatile private var remote: IAaShell? = null
    @Volatile private var binding = false
    private val lock = Any()
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, service: IBinder) { remote = IAaShell.Stub.asInterface(service); binding = false }
        override fun onServiceDisconnected(name: ComponentName) { remote = null; binding = false }
    }

    fun ensureBound(context: android.content.Context): Boolean {
        if (!Shizuku.pingBinder()) return false
        if (remote != null) return true
        synchronized(lock) {
            if (remote != null) return true
            if (!binding) {
                binding = true
                try {
                    val args = Shizuku.UserServiceArgs(ComponentName(context, ShellUserService::class.java))
                        .daemon(false).processNameSuffix("aa_setup").debuggable(false).version(1)
                    Shizuku.bindUserService(args, connection)
                } catch (_: Throwable) { binding = false; return false }
            }
        }
        val deadline = System.currentTimeMillis() + 2500
        while (remote == null && binding && System.currentTimeMillis() < deadline) Thread.sleep(40)
        return remote != null
    }

    fun run(context: android.content.Context, command: String): Array<String> {
        if (!ensureBound(context)) return arrayOf("-1", "Shizuku unavailable")
        return try { remote?.execute(command) ?: arrayOf("-1", "UserService not connected") }
        catch (t: Throwable) { arrayOf("-1", t.message ?: "UserService error") }
    }
}
