package com.haqinpro.security.detect

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import android.os.Debug
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.storage.toHex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

interface SecurityEnvironmentReader {
    suspend fun read(): SecurityEnvironment
}

/**
 * Reads every signal once. Each reader is wrapped on its own: a permission change or a missing
 * `/proc` entry must degrade one field, never the whole scan.
 */
class AndroidEnvironmentReader(
    private val context: Context,
    private val expectedSigningSha256: List<String>,
    private val playIntegrityConfigured: Boolean = false,
) : SecurityEnvironmentReader {

    override suspend fun read(): SecurityEnvironment = withContext(Dispatchers.IO) { collect() }

    private fun collect(): SecurityEnvironment {
        val packageManager = context.packageManager
        val packageName = context.packageName
        val appInfo = context.applicationInfo
        val status = readProcessStatus()
        val sourceDir = appInfo?.sourceDir
        val codeSource = runCatching {
            java.io.File(AndroidEnvironmentReader::class.java.protectionDomain?.codeSource?.location?.toURI() ?: return@runCatching null)
                .absolutePath
        }.getOrNull()

        return SecurityEnvironment(
            packageName = packageName,
            versionCode = versionCode(packageManager, packageName),
            versionName = versionName(packageManager, packageName),
            debuggable = (appInfo?.flags ?: 0) and ApplicationInfo.FLAG_DEBUGGABLE != 0,
            buildTags = Build.TAGS ?: "",
            buildFingerprint = Build.FINGERPRINT ?: "",
            buildModel = Build.MODEL ?: "",
            buildHardware = Build.HARDWARE ?: "",
            buildProduct = Build.PRODUCT ?: "",
            emulatorFiles = EMULATOR_FILES.filter { File(it).exists() },
            installerPackage = installerPackage(packageManager, packageName),
            installerInitiator = installerInitiator(packageManager, packageName),
            installerIsPlay = installerPackage(packageManager, packageName) == PLAY_STORE,
            signingSha256 = signerDigests(packageManager, packageName),
            expectedSigningSha256 = expectedSigningSha256,
            apkPath = sourceDir,
            codeSourcePath = codeSource,
            debuggerConnected = runCatching { Debug.isDebuggerConnected() }.getOrDefault(false),
            waitingForDebugger = runCatching { Debug.waitingForDebugger() }.getOrDefault(false),
            tracerPid = status?.tracerPid ?: 0,
            hookFrameworks = hookFrameworks(),
            mappedHookLibraries = mappedHookLibraries(),
            rootIndicators = rootIndicators(),
            processInspectionAvailable = status != null,
            playIntegrityConfigured = playIntegrityConfigured,
        )
    }

    private data class ProcessStatus(val tracerPid: Int)

    private fun readProcessStatus(): ProcessStatus? = runCatching {
        val file = File("/proc/self/status")
        if (!file.canRead()) return@runCatching null
        val tracer = file.useLines { lines ->
            lines.firstOrNull { it.startsWith("TracerPid:") }
                ?.substringAfter(':')?.trim()?.toIntOrNull()
        }
        ProcessStatus(tracerPid = tracer ?: 0)
    }.getOrNull()

    private fun mappedHookLibraries(): List<String> = runCatching {
        val maps = File("/proc/self/maps")
        if (!maps.canRead()) return@runCatching emptyList()
        val found = linkedSetOf<String>()
        maps.useLines { lines ->
            lines.forEach { line ->
                val lower = line.lowercase()
                HookCheck.MAPPED_TOKENS.firstOrNull { token -> token in lower }?.let { found += it }
            }
        }
        found.toList()
    }.getOrDefault(emptyList())

    private fun hookFrameworks(): List<String> = buildList {
        HOOK_CLASSES.forEach { (probe, label) ->
            if (classPresent(probe)) add(label)
        }
        HOOK_FILES.forEach { (path, label) ->
            if (File(path).exists()) add(label)
        }
    }

    private fun classPresent(name: String): Boolean = runCatching {
        Class.forName(name, false, javaClass.classLoader)
        true
    }.getOrDefault(false)

    private fun rootIndicators(): List<String> = buildList {
        ROOT_PATHS.forEach { path ->
            if (File(path).exists()) add("binary:${path.substringAfterLast('/')}")
        }
        ROOT_MANAGER_PATHS.forEach { path ->
            if (File(path).exists()) add("manager:${path.substringAfterLast('/')}")
        }
    }

    private fun signerDigests(packageManager: PackageManager, packageName: String): List<String> = runCatching {
        val signatures: Array<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signing = info?.signingInfo
            when {
                signing == null -> emptyArray()
                signing.hasMultipleSigners() -> signing.apkContentsSigners
                else -> signing.signingCertificateHistory
            }
        } else {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES)?.signatures ?: emptyArray()
        }
        signatures.mapNotNull { signature ->
            runCatching {
                MessageDigest.getInstance("SHA-256").digest(signature.toByteArray()).toHex()
            }.getOrNull()
        }.distinct()
    }.getOrDefault(emptyList())

    private fun installerPackage(packageManager: PackageManager, packageName: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            packageManager.getInstallSourceInfo(packageName)?.installingPackageName
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstallerPackageName(packageName)
        }
    }.getOrNull()

    private fun installerInitiator(packageManager: PackageManager, packageName: String): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            packageManager.getInstallSourceInfo(packageName)?.initiatingPackageName
        } else {
            null
        }
    }.getOrNull()

    private fun packageInfo(packageManager: PackageManager, packageName: String): PackageInfo? = runCatching {
        packageManager.getPackageInfo(packageName, 0)
    }.getOrNull()

    private fun versionCode(packageManager: PackageManager, packageName: String): Long {
        val info = packageInfo(packageManager, packageName) ?: return 0L
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
    }

    private fun versionName(packageManager: PackageManager, packageName: String): String =
        packageInfo(packageManager, packageName)?.versionName ?: ""

    private companion object {
        const val PLAY_STORE = "com.android.vending"

        val EMULATOR_FILES = listOf(
            "/dev/qemu_pipe",
            "/dev/goldfish_pipe",
            "/system/lib/libc_malloc_debug_qemu.so",
            "/system/bin/qemu-props",
        )

        val HOOK_CLASSES = listOf(
            "de.robv.android.xposed.XposedBridge" to "xposed",
            "de.robv.android.xposed.XposedHelpers" to "xposed",
            "top.canyie.pine.Pine" to "pine",
        )

        val HOOK_FILES = listOf(
            "/data/adb/lspatch" to "lspatch",
            "/data/local/tmp/frida-server" to "frida",
            "/data/adb/zygisk" to "zygisk",
            "/data/adb/modules/zygisksu" to "zygisk",
        )

        val ROOT_PATHS = listOf(
            "/system/bin/su",
            "/system/xbin/su",
            "/sbin/su",
            "/su/bin/su",
            "/data/local/bin/su",
            "/data/local/xbin/su",
            "/system/sd/xbin/su",
            "/system/bin/failsafe/su",
            "/debug_ramdisk/su",
        )

        val ROOT_MANAGER_PATHS = listOf(
            "/data/adb/magisk",
            "/data/adb/modules",
            "/data/adb/ksu",
            "/data/adb/ap",
            "/system/app/Superuser.apk",
            "/system/app/Magisk.apk",
        )

        @Suppress("unused")
        fun isLowRam(context: Context): Boolean =
            (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
                ?.isLowRamDevice == true
    }
}
