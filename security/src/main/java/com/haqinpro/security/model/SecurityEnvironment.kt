package com.haqinpro.security.model

/**
 * Every raw signal the detectors need, collected once per scan.
 *
 * Keeping this a plain data class means the reasoning (and therefore the tests) never touch
 * Android APIs: a test hands in the values a rooted, hooked or repackaged device would produce
 * and asserts on the report.
 */
data class SecurityEnvironment(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val debuggable: Boolean,
    val buildTags: String,
    val buildFingerprint: String,
    val buildModel: String,
    val buildHardware: String,
    val buildProduct: String,
    val emulatorFiles: List<String> = emptyList(),
    val installerPackage: String? = null,
    val installerInitiator: String? = null,
    val installerIsPlay: Boolean? = null,
    val signingSha256: List<String> = emptyList(),
    val expectedSigningSha256: List<String> = emptyList(),
    val apkPath: String? = null,
    val codeSourcePath: String? = null,
    val debuggerConnected: Boolean = false,
    val waitingForDebugger: Boolean = false,
    /** Non-zero when something is tracing this process (`/proc/self/status`). */
    val tracerPid: Int = 0,
    /** Instrumentation frameworks found by class lookup or by their artifacts on disk. */
    val hookFrameworks: List<String> = emptyList(),
    /** Suspicious library names found in `/proc/self/maps`. */
    val mappedHookLibraries: List<String> = emptyList(),
    /** Root indicators found on disk (`su`, Magisk, KernelSU, ...). */
    val rootIndicators: List<String> = emptyList(),
    /** False when `/proc` was unreadable, so a missing tracer is not mistaken for a clean run. */
    val processInspectionAvailable: Boolean = true,
    val playIntegrityConfigured: Boolean = false,
) {
    val isEmulator: Boolean
        get() = buildFingerprint.startsWith("generic") ||
            buildFingerprint.contains("emulator", true) ||
            buildModel.contains("sdk_gphone", true) ||
            buildModel.contains("Emulator", true) ||
            buildHardware.contains("goldfish", true) ||
            buildHardware.contains("ranchu", true) ||
            buildProduct.contains("sdk", true) ||
            emulatorFiles.isNotEmpty()

    val hasTestKeys: Boolean get() = buildTags.contains("test-keys")
}
