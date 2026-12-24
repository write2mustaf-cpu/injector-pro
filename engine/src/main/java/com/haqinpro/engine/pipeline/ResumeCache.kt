package com.haqinpro.engine.pipeline

import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.util.JsonCodec
import com.haqinpro.core.util.Hashing
import java.io.File
import kotlinx.serialization.Serializable

@Serializable
data class RepackSnapshot(
    val entryCount: Int = 0,
    val storedEntries: Int = 0,
    val alignedEntries: Int = 0,
    val bytes: Long = 0,
    val removedSignatures: List<String> = emptyList(),
) {
    fun toStats(): RepackStats =
        RepackStats(entryCount, storedEntries, alignedEntries, bytes, removedSignatures)

    companion object {
        fun of(stats: RepackStats): RepackSnapshot = RepackSnapshot(
            entryCount = stats.entryCount,
            storedEntries = stats.storedEntries,
            alignedEntries = stats.alignedEntries,
            bytes = stats.bytes,
            removedSignatures = stats.removedSignatures,
        )
    }
}

@Serializable
data class ResumeRecord(
    val fingerprint: String,
    val analysis: AnalysisReport,
    val repack: RepackSnapshot,
    val payloadPackage: String,
    val hookClass: String,
    val targets: List<String>,
    val injectedTargets: List<String> = emptyList(),
)

/**
 * Keeps the aligned, unsigned package next to the project so a failure in signing or
 * verification can be retried without unpacking, injecting and repacking again.
 *
 * The record is keyed by everything that changes the unsigned bytes — the spec, the input
 * file and the protection level. Signing options are deliberately excluded: changing the key
 * is the most common retry, and it must not force a rebuild.
 */
class ResumeCache(private val workspace: File) {

    private val recordFile = File(workspace, RECORD)
    private val artifact = File(workspace, ARTIFACT)

    val artifactFile: File get() = artifact

    fun fingerprint(request: PipelineRequest): String {
        val input = request.inputApk
        val parts = listOf(
            JsonCodec.json.encodeToString(com.haqinpro.core.model.InjectionSpec.serializer(), request.spec),
            input.length().toString(),
            input.lastModified().toString(),
            request.protection.name,
        )
        return Hashing.sha256Hex(parts.joinToString("\u0000").toByteArray())
    }

    /** Returns the cached record only when it matches the fingerprint and its APK is intact. */
    fun load(fingerprint: String): ResumeRecord? {
        if (!artifact.exists() || artifact.length() == 0L) return null
        val record = runCatching {
            JsonCodec.json.decodeFromString(ResumeRecord.serializer(), recordFile.readText())
        }.getOrNull() ?: return null
        return record.takeIf { it.fingerprint == fingerprint }
    }

    fun save(record: ResumeRecord, unsigned: File) {
        if (!unsigned.exists()) return
        runCatching {
            if (artifact.exists()) artifact.delete()
            unsigned.copyTo(artifact, overwrite = true)
            recordFile.writeText(JsonCodec.json.encodeToString(ResumeRecord.serializer(), record))
        }
    }

    fun clear() {
        artifact.delete()
        recordFile.delete()
    }

    companion object {
        private const val RECORD = "resume.json"
        private const val ARTIFACT = "resume-unsigned.apk"
    }
}
