package com.haqinpro.engine.install

import android.content.Context
import android.content.pm.PackageManager
import com.haqinpro.core.error.ErrorCode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

/**
 * Installs a built package without the system confirmation dialog, either through Shizuku
 * (shell uid) or a root shell. Every step is verified by re-reading the installed version,
 * and anything unavailable degrades to [ApkInstaller] instead of failing silently.
 */
class SilentInstaller(private val context: Context) {

    enum class Mode { SHIZUKU, ROOT }

    private val shell by lazy { ShellRunner() }

    fun shizukuReady(): Boolean = runCatching {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun shizukuInstalled(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun requestShizukuPermission(requestCode: Int): Boolean = runCatching {
        Shizuku.requestPermission(requestCode)
        true
    }.getOrDefault(false)

    fun rootReady(): Boolean = shell.available()

    /** Modes that can install right now, best first. */
    fun availableModes(): List<Mode> = buildList {
        if (shizukuReady()) add(Mode.SHIZUKU)
        if (rootReady()) add(Mode.ROOT)
    }

    suspend fun install(apk: File, mode: Mode, packageName: String): InstallResult =
        withContext(Dispatchers.IO) {
            if (!apk.exists()) {
                return@withContext InstallResult(false, ErrorCode.INSTALL_CORRUPT, "ملف الحزمة غير موجود")
            }
            val outcome = when (mode) {
                Mode.SHIZUKU -> shell.runAsShizuku(apk)
                Mode.ROOT -> shell.runAsRoot(apk)
            }
            if (!outcome.ok) {
                return@withContext InstallResult(
                    false,
                    classify(outcome.output),
                    outcome.output.takeLast(400).ifBlank { "لم يُرجع الأمر أي رسالة" },
                )
            }
            val installed = installedVersion(packageName)
            if (installed <= 0L) {
                return@withContext InstallResult(
                    false,
                    ErrorCode.INSTALL_UNKNOWN,
                    "أعلن الأمر النجاح لكن الحزمة غير مرئية للنظام",
                )
            }
            InstallResult(true, detail = "الإصدار المثبّت: $installed")
        }

    /** Tries the silent modes in order and reports what actually happened. */
    suspend fun installBestEffort(apk: File, packageName: String): InstallResult {
        val modes = availableModes()
        if (modes.isEmpty()) {
            return InstallResult(false, ErrorCode.INSTALL_BLOCKED, "لا Shizuku ولا جذر متاح")
        }
        var last: InstallResult? = null
        for (mode in modes) {
            val result = install(apk, mode, packageName)
            if (result.success) return result.copy(detail = "${mode.name} · ${result.detail.orEmpty()}")
            last = result
        }
        return last ?: InstallResult(false, ErrorCode.INSTALL_UNKNOWN, null)
    }

    @Suppress("DEPRECATION")
    private fun installedVersion(packageName: String): Long = try {
        val info = context.packageManager.getPackageInfo(packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
    } catch (_: Throwable) {
        -1L
    }

    private fun classify(output: String): ErrorCode = InstallFailureClassifier.classify(output)

    private class Outcome(val ok: Boolean, val output: String)

    /**
     * Shell access for the two silent modes. The APK travels through stdin because a shell
     * process cannot read the app's private storage.
     */
    private class ShellRunner {

        fun available(): Boolean = runCatching {
            val process = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
            val result = ShellProcess.drain(process, timeoutMs = 10_000)
            result.exitCode == 0 && result.output.contains("uid=0")
        }.getOrDefault(false)

        fun runAsRoot(apk: File): Outcome = runCatching {
            val process = ProcessBuilder("su", "-c", "pm install -r -d '${apk.absolutePath}'")
                .redirectErrorStream(true)
                .start()
            val result = ShellProcess.drain(process)
            Outcome(result.ok && result.output.contains("Success"), result.detail)
        }.getOrElse { Outcome(false, it.message ?: it.javaClass.simpleName) }

        fun runAsShizuku(apk: File): Outcome = runCatching {
            val remote = "/data/local/tmp/haqin-${System.currentTimeMillis()}.apk"
            val copy = newProcess(arrayOf("sh", "-c", "cat > $remote"))
                ?: return Outcome(false, "واجهة Shizuku لا تُنفّذ الأوامر في هذه النسخة")
            try {
                apk.inputStream().use { input ->
                    copy.outputStream.use { output -> input.copyTo(output, 256 * 1024) }
                }
                val copied = ShellProcess.drain(copy)
                if (!copied.ok) {
                    return Outcome(false, "فشل نسخ الحزمة إلى $remote: ${copied.detail}")
                }
                val install = newProcess(arrayOf("pm", "install", "-r", "-d", remote))
                    ?: return Outcome(false, "تعذر تنفيذ pm install عبر Shizuku")
                val result = ShellProcess.drain(install)
                Outcome(result.ok && result.output.contains("Success"), result.detail)
            } finally {
                newProcess(arrayOf("rm", "-f", remote))?.let { ShellProcess.drain(it, timeoutMs = 10_000) }
            }
        }.getOrElse { Outcome(false, it.message ?: it.javaClass.simpleName) }

        /**
         * Shizuku keeps its shell factory private; the reflective call is guarded so an API
         * change only disables the Shizuku mode instead of crashing the install screen.
         */
        private fun newProcess(command: Array<String>): Process? = runCatching {
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            )
            method.isAccessible = true
            method.invoke(null, command, null, null) as? Process
        }.getOrNull()
    }

    companion object {
        const val SHIZUKU_REQUEST_CODE = 4213
    }
}
