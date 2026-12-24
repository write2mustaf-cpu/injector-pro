package com.haqinpro.security.model

/** Where a signal comes from. Each layer is reported separately so the UI can explain itself. */
enum class SecurityLayer {
    BUILD,
    SIGNATURE,
    INSTALLER,
    APK_INTEGRITY,
    DEBUGGER,
    HOOK,
    ROOT,
    EMULATOR,
    PLAY_INTEGRITY,
    STORAGE,
}

enum class Severity {
    INFO,
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL,
    ;

    fun atLeast(other: Severity): Boolean = ordinal >= other.ordinal
}

/**
 * Every signal the engine can raise. The severity here is the default; a detector may raise
 * or lower it when the evidence is stronger or weaker than usual.
 */
enum class ThreatId(val layer: SecurityLayer, val severity: Severity) {
    // Build-time properties of the running binary.
    DEBUGGABLE_BUILD(SecurityLayer.BUILD, Severity.HIGH),
    TEST_KEYS_BUILD(SecurityLayer.BUILD, Severity.MEDIUM),

    // Developer certificate.
    SIGNATURE_MISMATCH(SecurityLayer.SIGNATURE, Severity.CRITICAL),
    SIGNATURE_UNKNOWN(SecurityLayer.SIGNATURE, Severity.HIGH),
    SIGNATURE_UNREADABLE(SecurityLayer.SIGNATURE, Severity.MEDIUM),

    // How the package got onto the device.
    INSTALLER_SIDELOADED(SecurityLayer.INSTALLER, Severity.INFO),
    INSTALLER_UNKNOWN(SecurityLayer.INSTALLER, Severity.LOW),
    INSTALLER_SPOOFED(SecurityLayer.INSTALLER, Severity.HIGH),

    // The installed archive itself.
    APK_MODIFIED_ON_DISK(SecurityLayer.APK_INTEGRITY, Severity.CRITICAL),
    APK_CODE_SOURCE_MISMATCH(SecurityLayer.APK_INTEGRITY, Severity.HIGH),
    APK_BASELINE_RECORDED(SecurityLayer.APK_INTEGRITY, Severity.INFO),
    APK_UNREADABLE(SecurityLayer.APK_INTEGRITY, Severity.LOW),

    // Active debugging.
    DEBUGGER_ATTACHED(SecurityLayer.DEBUGGER, Severity.HIGH),
    DEBUGGER_WAITING(SecurityLayer.DEBUGGER, Severity.MEDIUM),
    TRACER_ATTACHED(SecurityLayer.DEBUGGER, Severity.CRITICAL),

    // Instrumentation / hooking frameworks.
    HOOK_FRAMEWORK_CLASS(SecurityLayer.HOOK, Severity.HIGH),
    HOOK_LIBRARY_MAPPED(SecurityLayer.HOOK, Severity.HIGH),
    HOOK_PATCHER_ARTIFACT(SecurityLayer.HOOK, Severity.MEDIUM),

    // Root.
    ROOT_BINARY_PRESENT(SecurityLayer.ROOT, Severity.MEDIUM),
    ROOT_MANAGER_PRESENT(SecurityLayer.ROOT, Severity.MEDIUM),

    // Emulator.
    EMULATOR_SIGNALS(SecurityLayer.EMULATOR, Severity.INFO),

    // Play Integrity.
    PLAY_INTEGRITY_PASSED(SecurityLayer.PLAY_INTEGRITY, Severity.INFO),
    PLAY_INTEGRITY_TOKEN(SecurityLayer.PLAY_INTEGRITY, Severity.INFO),
    PLAY_INTEGRITY_UNAVAILABLE(SecurityLayer.PLAY_INTEGRITY, Severity.INFO),
    PLAY_INTEGRITY_FAILED(SecurityLayer.PLAY_INTEGRITY, Severity.HIGH),

    // Local storage of secrets.
    SECURE_STORAGE_UNAVAILABLE(SecurityLayer.STORAGE, Severity.MEDIUM),

    // A layer could not answer at all. Reported instead of pretending it passed.
    INSPECTION_UNAVAILABLE(SecurityLayer.BUILD, Severity.LOW),
}

/**
 * One observed signal. [evidence] is short, machine-readable and free of personal data:
 * it holds tokens such as `frida` or a certificate fingerprint prefix, never file contents,
 * account names or device identifiers.
 */
data class Finding(
    val id: ThreatId,
    val severity: Severity = id.severity,
    val evidence: String? = null,
    /** Informational findings never contribute to the risk score. */
    val informational: Boolean = severity == Severity.INFO,
) {
    val layer: SecurityLayer get() = id.layer
}

enum class Verdict {
    /** Every layer answered and nothing was raised. */
    SECURE,

    /** The app is intact but the environment is unusual; features keep working. */
    GUARDED,

    /** Something actively tried to observe or alter the process. Sensitive work is paused. */
    TAMPERED,

    /** The running binary is not the one we signed. The app refuses to continue. */
    BLOCKED,
}

data class SecurityReport(
    val findings: List<Finding>,
    val verdict: Verdict,
    val score: Int,
    val scannedAt: Long,
    val durationMs: Long,
    val layers: List<SecurityLayer>,
    val engineVersion: String,
    val sensitiveWorkAllowed: Boolean = true,
) {
    val threats: List<Finding> get() = findings.filterNot { it.informational }
    val highest: Severity get() = findings.maxOfOrNull { it.severity } ?: Severity.INFO

    fun findingsFor(layer: SecurityLayer): List<Finding> = findings.filter { it.layer == layer }

    fun has(id: ThreatId): Boolean = findings.any { it.id == id }

    companion object {
        fun empty(engineVersion: String, now: Long) = SecurityReport(
            findings = emptyList(),
            verdict = Verdict.SECURE,
            score = 100,
            scannedAt = now,
            durationMs = 0,
            layers = SecurityLayer.entries,
            engineVersion = engineVersion,
            sensitiveWorkAllowed = true,
        )
    }
}
