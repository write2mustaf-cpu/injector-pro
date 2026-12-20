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

    private fun classify(output: String): ErrorCode = when {
        output.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE") ||
            output.contains("signatures do not match") -> ErrorCode.INSTALL_SIGNATURE_MISMATCH
        output.contains("INSUFFICIENT_STORAGE") -> ErrorCode.INSTALL_INSUFFICIENT_STORAGE
        output.contains("NO_MATCHING_ABIS") -> ErrorCode.INSTALL_ABI_MISMATCH
        output.contains("OLDER_SDK") || output.contains("SDK_VERSION") -> ErrorCode.INSTALL_SDK_TOO_LOW
        output.contains("INVALID_APK") || output.contains("PARSE_FAILED") -> ErrorCode.INSTALL_CORRUPT
        output.contains("VERIFICATION") || output.contains("BLOCKED") -> ErrorCode.INSTALL_BLOCKED
        else -> ErrorCode.INSTALL_UNKNOWN
    }

    private class Outcome(val ok: Boolean, val output: String)

    /**
     * Shell access for the two silent modes. The APK travels through stdin because a shell
     * process cannot read the app's private storage.
     */
    private class ShellRunner {

        fun available(): Boolean = runCatching {
            val process = ProcessBuilder("su", "-c", "id").redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor() == 0 && output.contains("uid=0")
        }.getOrDefault(false)

        fun runAsRoot(apk: File): Outcome = runCatching {
            val process = ProcessBuilder("su", "-c", "pm install -r -d '${apk.absolutePath}'")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val code = process.waitFor()
            Outcome(code == 0 && output.contains("Success"), output)
        }.getOrElse { Outcome(false, it.message ?: it.javaClass.simpleName) }

        fun runAsShizuku(apk: File): Outcome = runCatching {
            val remote = "/data/local/tmp/haqin-${System.currentTimeMillis()}.apk"
            val copy = newProcess(arrayOf("sh", "-c", "cat > $remote"))
                ?: return Outcome(false, "واجهة Shizuku لا تُنفّذ الأوامر في هذه النسخة")
            apk.inputStream().use { input ->
                copy.outputStream.use { output -> input.copyTo(output, 256 * 1024) }
            }
            val copyOutput = copy.errorStream.bufferedReader().use { it.readText() }
            if (copy.waitFor() != 0) {
                return Outcome(false, "فشل نسخ الحزمة إلى $remote: $copyOutput")
            }
            val install = newProcess(arrayOf("pm", "install", "-r", "-d", remote))
                ?: return Outcome(false, "تعذر تنفيذ pm install عبر Shizuku")
            val output = install.inputStream.bufferedReader().use { it.readText() } +
                install.errorStream.bufferedReader().use { it.readText() }
            val code = install.waitFor()
            newProcess(arrayOf("rm", "-f", remote))?.waitFor()
            Outcome(code == 0 && output.contains("Success"), output)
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
