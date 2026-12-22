package com.haqinpro.core.model.ultimate

/** A single manifest change, applied through [com.haqinpro.engine.manifest.ManifestEditor]. */
data class ManifestEdit(
    val debuggable: Boolean? = null,
    val allowBackup: Boolean? = null,
    val usesCleartextTraffic: Boolean? = null,
    val largeHeap: Boolean? = null,
    val requestLegacyExternalStorage: Boolean? = null,
    val extractNativeLibs: Boolean? = null,
    val disabledComponents: Set<String> = emptySet(),
    val removedPermissions: Set<String> = emptySet(),
    val addedPermissions: Set<String> = emptySet(),
    val exportedOverrides: Map<String, Boolean> = emptyMap(),
    val attributes: List<AttributeEdit> = emptyList(),
) {
    data class AttributeEdit(
        val element: String,
        val androidName: String,
        val value: String,
    )

    val isEmpty: Boolean
        get() = debuggable == null && allowBackup == null && usesCleartextTraffic == null &&
            largeHeap == null && requestLegacyExternalStorage == null && extractNativeLibs == null &&
            disabledComponents.isEmpty() && removedPermissions.isEmpty() && addedPermissions.isEmpty() &&
            exportedOverrides.isEmpty() && attributes.isEmpty()
}

data class ManifestChange(
    val what: String,
    val before: String,
    val after: String,
)
