package com.haqinpro.app.ui.security

import androidx.annotation.StringRes
import com.haqinpro.app.R
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.Severity
import com.haqinpro.security.model.ThreatId

/** Every signal gets a sentence a user can act on, in the language the app is running in. */
@StringRes
fun ThreatId.titleRes(): Int = when (this) {
    ThreatId.DEBUGGABLE_BUILD -> R.string.security_threat_debuggable
    ThreatId.TEST_KEYS_BUILD -> R.string.security_threat_test_keys
    ThreatId.SIGNATURE_MISMATCH -> R.string.security_threat_signature_mismatch
    ThreatId.SIGNATURE_UNKNOWN -> R.string.security_threat_signature_unknown
    ThreatId.SIGNATURE_UNREADABLE -> R.string.security_threat_signature_unreadable
    ThreatId.INSTALLER_SIDELOADED -> R.string.security_threat_installer_sideload
    ThreatId.INSTALLER_UNKNOWN -> R.string.security_threat_installer_unknown
    ThreatId.INSTALLER_SPOOFED -> R.string.security_threat_installer_spoof
    ThreatId.APK_MODIFIED_ON_DISK -> R.string.security_threat_apk_modified
    ThreatId.APK_CODE_SOURCE_MISMATCH -> R.string.security_threat_code_source
    ThreatId.APK_BASELINE_RECORDED -> R.string.security_threat_baseline
    ThreatId.APK_UNREADABLE -> R.string.security_threat_apk_unreadable
    ThreatId.DEBUGGER_ATTACHED -> R.string.security_threat_debugger
    ThreatId.DEBUGGER_WAITING -> R.string.security_threat_debugger_waiting
    ThreatId.TRACER_ATTACHED -> R.string.security_threat_tracer
    ThreatId.HOOK_FRAMEWORK_CLASS -> R.string.security_threat_hook_class
    ThreatId.HOOK_LIBRARY_MAPPED -> R.string.security_threat_hook_library
    ThreatId.HOOK_PATCHER_ARTIFACT -> R.string.security_threat_hook_patcher
    ThreatId.ROOT_BINARY_PRESENT -> R.string.security_threat_root_binary
    ThreatId.ROOT_MANAGER_PRESENT -> R.string.security_threat_root_manager
    ThreatId.EMULATOR_SIGNALS -> R.string.security_threat_emulator
    ThreatId.PLAY_INTEGRITY_PASSED -> R.string.security_threat_integrity_pass
    ThreatId.PLAY_INTEGRITY_TOKEN -> R.string.security_threat_integrity_token
    ThreatId.PLAY_INTEGRITY_UNAVAILABLE -> R.string.security_threat_integrity_unavailable
    ThreatId.PLAY_INTEGRITY_FAILED -> R.string.security_threat_integrity_failed
    ThreatId.SECURE_STORAGE_UNAVAILABLE -> R.string.security_threat_storage
    ThreatId.INSPECTION_UNAVAILABLE -> R.string.security_threat_inspection
}

@StringRes
fun SecurityLayer.titleRes(): Int = when (this) {
    SecurityLayer.BUILD -> R.string.security_layer_build
    SecurityLayer.SIGNATURE -> R.string.security_layer_signature
    SecurityLayer.INSTALLER -> R.string.security_layer_installer
    SecurityLayer.APK_INTEGRITY -> R.string.security_layer_apk
    SecurityLayer.DEBUGGER -> R.string.security_layer_debugger
    SecurityLayer.HOOK -> R.string.security_layer_hook
    SecurityLayer.ROOT -> R.string.security_layer_root
    SecurityLayer.EMULATOR -> R.string.security_layer_emulator
    SecurityLayer.PLAY_INTEGRITY -> R.string.security_layer_integrity
    SecurityLayer.STORAGE -> R.string.security_layer_storage
}

@StringRes
fun Severity.labelRes(): Int = when (this) {
    Severity.INFO -> R.string.security_severity_info
    Severity.LOW -> R.string.security_severity_low
    Severity.MEDIUM -> R.string.security_severity_medium
    Severity.HIGH -> R.string.security_severity_high
    Severity.CRITICAL -> R.string.security_severity_critical
}
