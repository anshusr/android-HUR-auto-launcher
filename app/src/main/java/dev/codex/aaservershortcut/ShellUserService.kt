package dev.codex.aaservershortcut

import android.os.ParcelFileDescriptor
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

class ShellUserService : IAaShell.Stub() {
    override fun execute(command: String): Array<String> {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val stdout = ByteArrayOutputStream()
            val stderr = ByteArrayOutputStream()
            val outThread = Thread { process.inputStream.copyTo(stdout) }.apply { start() }
            val errThread = Thread { process.errorStream.copyTo(stderr) }.apply { start() }
            val completed = process.waitFor(8, TimeUnit.SECONDS)
            if (!completed) {
                process.destroyForcibly()
                return arrayOf("-1", "Command timed out")
            }
            outThread.join(); errThread.join()
            arrayOf(process.exitValue().toString(), stdout.toString("UTF-8") + stderr.toString("UTF-8"))
        } catch (t: Throwable) {
            arrayOf("-1", t.message ?: t.javaClass.simpleName)
        }
    }
}
