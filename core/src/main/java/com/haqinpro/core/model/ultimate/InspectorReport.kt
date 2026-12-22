package com.haqinpro.core.model.ultimate

/** Everything the forensic inspector could read from one package, without guessing. */
data class InspectorReport(
    val sourceName: String,
    val sizeBytes: Long,
    val sha256: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val compileSdk: Int?,
    val installLocation: String,
    val applicationClass: String?,
    val debuggable: Boolean,
    val allowBackup: Boolean,
    val usesCleartextTraffic: Boolean?,
    val extractNativeLibs: Boolean,
    val isSplit: Boolean,
    val splitNames: List<String>,
    val permissions: List<String>,
    val declaredPermissions: List<String>,
    val features: List<String>,
    val components: List<ComponentInfo>,
    val dexFiles: List<DexFileInfo>,
    val nativeLibs: List<NativeLibInfo>,
    val abis: List<String>,
    val resourceFiles: Int,
    val resourceBytes: Long,
    val assetFiles: Int,
    val assetBytes: Long,
    val otherEntries: Int,
    val entries: List<ZipEntryRow>,
    val signatures: SignatureReport,
    val compatibility: List<CompatibilityNote>,
    val protections: List<ProtectionSignal>,
    val generatedAt: Long,
) {
    val totalDexMethods: Int get() = dexFiles.sumOf { it.methodCount }
    val totalDexClasses: Int get() = dexFiles.sumOf { it.classCount }
    val componentCount: Int get() = components.size
}

data class ComponentInfo(
    val kind: String,
    val name: String,
    val exported: Boolean,
    val enabled: Boolean,
    val isLauncher: Boolean,
    val intentActions: List<String>,
    val permission: String?,
    val process: String?,
)

data class DexFileInfo(
    val name: String,
    val sizeBytes: Long,
    val classCount: Int,
    val methodCount: Int,
    val fieldCount: Int,
    val stringCount: Int,
    val checksumOk: Boolean,
)

data class NativeLibInfo(
    val path: String,
    val abi: String,
    val sizeBytes: Long,
    val aligned: Boolean,
)

data class ZipEntryRow(
    val name: String,
    val sizeBytes: Long,
    val compressedBytes: Long,
    val method: Int,
    val stored: Boolean,
)

data class SignatureReport(
    val v1Signers: List<String>,
    val v2: Boolean,
    val v3: Boolean,
    val v4: Boolean,
    val schemeSummary: String,
    val certificates: List<CertificateInfo>,
)

data class CertificateInfo(
    val subject: String,
    val issuer: String,
    val algorithm: String,
    val validFrom: Long,
    val validTo: Long,
    val sha256: String,
    val selfSigned: Boolean,
)

data class CompatibilityNote(
    val severity: String,
    val title: String,
    val detail: String,
)

data class ProtectionSignal(
    val name: String,
    val evidence: String,
    val impact: String,
)
