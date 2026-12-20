package com.haqinpro.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ActivityKind {
    PLAIN, APPCOMPAT, FRAGMENT_ACTIVITY, COMPONENT_ACTIVITY, COMPOSE, UNKNOWN;

    val labelAr: String
        get() = when (this) {
            PLAIN -> "Activity أساسية"
            APPCOMPAT -> "AppCompatActivity"
            FRAGMENT_ACTIVITY -> "FragmentActivity"
            COMPONENT_ACTIVITY -> "ComponentActivity"
            COMPOSE -> "Compose"
            UNKNOWN -> "غير معروف"
        }
}

@Serializable
enum class Confidence { HIGH, MEDIUM, LOW;

    val labelAr: String
        get() = when (this) {
            HIGH -> "ثقة عالية"
            MEDIUM -> "ثقة متوسطة"
            LOW -> "ثقة منخفضة"
        }
}

@Serializable
data class DexInfo(
    val name: String,
    val classCount: Int,
    val methodCount: Int,
    val sizeBytes: Long,
    val isPayload: Boolean = false,
)

@Serializable
data class ActivityInfo(
    val name: String,
    val label: String? = null,
    val isLauncher: Boolean = false,
    val exported: Boolean = false,
    val kind: ActivityKind = ActivityKind.UNKNOWN,
    val hasOnCreate: Boolean = false,
    val confidence: Confidence = Confidence.MEDIUM,
    val noteAr: String = "",
)

@Serializable
enum class Severity { INFO, WARNING, BLOCKER }

@Serializable
data class Finding(
    val id: String,
    val titleAr: String,
    val detailAr: String,
    val suggestionAr: String,
    val severity: Severity = Severity.WARNING,
)

@Serializable
data class AnalysisReport(
    val packageName: String = "",
    val versionName: String = "",
    val versionCode: Long = 0,
    val appLabel: String = "",
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
    val compileSdkHint: Int = 0,
    val applicationClass: String? = null,
    val applicationHasOnCreate: Boolean = false,
    val dexFiles: List<DexInfo> = emptyList(),
    val abis: List<String> = emptyList(),
    val permissions: List<String> = emptyList(),
    val activities: List<ActivityInfo> = emptyList(),
    val services: Int = 0,
    val receivers: Int = 0,
    val providers: Int = 0,
    val isSplit: Boolean = false,
    val splitNames: List<String> = emptyList(),
    val hasNativeLibs: Boolean = false,
    val extractNativeLibs: Boolean = true,
    val signedSchemes: List<String> = emptyList(),
    val findings: List<Finding> = emptyList(),
    val requiredSpaceBytes: Long = 0,
    val inputSizeBytes: Long = 0,
    val totalMethods: Int = 0,
    val injectionPoints: List<String> = emptyList(),
) {
    val launcherActivity: ActivityInfo? get() = activities.firstOrNull { it.isLauncher }
    val blockers: List<Finding> get() = findings.filter { it.severity == Severity.BLOCKER }
    val warnings: List<Finding> get() = findings.filter { it.severity == Severity.WARNING }
}
