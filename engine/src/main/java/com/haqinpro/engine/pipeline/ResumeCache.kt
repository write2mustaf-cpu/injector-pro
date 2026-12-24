package com.haqinpro.engine.pipeline

import com.haqinpro.core.model.AnalysisReport
import com.haqinpro.core.model.InjectionSpec
import com.haqinpro.core.model.ultimate.ProtectionLevel
import com.haqinpro.core.util.Hashing
import com.haqinpro.core.util.JsonCodec
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.zip.ZipFile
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
    /** Size of the cached package when it was written; 0 for records from older builds. */
    val artifactBytes: Long = 0,
)

/**
 * Keeps the aligned, unsigned package next to the project so a failure in signing or
 * verification can be retried without unpacking, injecting and repacking again.
 *
 * The record is keyed by everything that changes the unsigned bytes — the spec, the input
 * content and the protection level. Signing options are deliberately excluded: changing the key
 * is the most common retry, and it must not force a rebuild.
 *
 * A cached package is only handed back after it proves it is the one the record describes.
 * A crash in the middle of a previous write leaves a truncated file, and trusting it would move
 * the failure from "no cache" to "corrupt package" much later in the pipeline.
 */
class ResumeCache(private val workspace: File) {

    private val recordFile = File(workspace, RECORD)
    private val artifact = File(workspace, ARTIFACT)

    val artifactFile: File get() = artifact

    /** Why the last [load] refused a cached package, when it refused one. */
    var discardReason: String? = null
        private set

    fun fingerprint(request: PipelineRequest): String =
        fingerprint(request.spec, request.inputApk, request.protection)

    fun fingerprint(spec: InjectionSpec, input: File, protection: ProtectionLevel): String {
        val parts = listOf(
            JsonCodec.json.encodeToString(InjectionSpec.serializer(), spec),
            input.length().toString(),
            contentDigest(input),
            protection.name,
        )
        return Hashing.sha256Hex(parts.joinToString("\u0000").toByteArray())
    }

    /** Returns the cached record only when it matches the fingerprint and its package is intact. */
    fun load(fingerprint: String): ResumeRecord? {
        discardReason = null
        if (!artifact.exists() || artifact.length() == 0L) return null
        val record = runCatching {
            JsonCodec.json.decodeFromString(ResumeRecord.serializer(), recordFile.readText())
        }.getOrNull()
        if (record == null) {
            discard("سجل الاستئناف غير قابل للقراءة — سيُعاد البناء كاملاً")
            return null
        }
        if (record.fingerprint != fingerprint) return null
        if (record.artifactBytes > 0 && artifact.length() != record.artifactBytes) {
            discard("الحزمة المحفوظة تالفة (حجمها ${artifact.length()} بدل ${record.artifactBytes})")
            return null
        }
        val entries = runCatching { ZipFile(artifact).use { it.size() } }.getOrNull()
        if (entries == null) {
            discard("الحزمة المحفوظة ليست أرشيفاً صالحاً — سيُعاد البناء كاملاً")
            return null
        }
        if (record.repack.entryCount > 0 && entries != record.repack.entryCount) {
            discard("الحزمة المحفوظة تحتوي $entries مدخلاً بدل ${record.repack.entryCount}")
            return null
        }
        return record
    }

    fun save(record: ResumeRecord, unsigned: File) {
        if (!unsigned.exists() || unsigned.length() == 0L) return
        runCatching {
            val staging = File(workspace, "$ARTIFACT.part")
            staging.delete()
            unsigned.inputStream().use { input ->
                FileOutputStream(staging).use { output ->
                    input.copyTo(output, DEFAULT_BUFFER_SIZE)
                    output.fd.sync()
                }
            }
            artifact.delete()
            if (!staging.renameTo(artifact)) {
                staging.copyTo(artifact, overwrite = true)
                staging.delete()
            }
            recordFile.writeText(
                JsonCodec.json.encodeToString(
                    ResumeRecord.serializer(),
                    record.copy(artifactBytes = artifact.length()),
                ),
            )
        }
    }

    fun clear() {
        artifact.delete()
        recordFile.delete()
        File(workspace, "$ARTIFACT.part").delete()
        discardReason = null
    }

    private fun discard(reason: String) {
        discardReason = reason
        artifact.delete()
        recordFile.delete()
    }

    /**
     * Cheap content fingerprint: length plus the head and tail of the file. An APK's central
     * directory lives at the tail, so any real rebuild changes the digest, while hashing a
     * 500 MB input on every resume attempt is avoided.
     */
    private fun contentDigest(file: File): String {
        val length = file.length()
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(length.toString().toByteArray())
        RandomAccessFile(file, "r").use { handle ->
            val head = ByteArray(minOf(SAMPLE_BYTES.toLong(), length).toInt())
            handle.readFully(head)
            digest.update(head)
            val tailSize = minOf(SAMPLE_BYTES.toLong(), length - head.size).toInt()
            if (tailSize > 0) {
                val tail = ByteArray(tailSize)
                handle.seek(length - tailSize)
                handle.readFully(tail)
                digest.update(tail)
            }
        }
        return Hashing.hex(digest.digest())
    }

    companion object {
        private const val RECORD = "resume.json"
        private const val ARTIFACT = "resume-unsigned.apk"
        private const val SAMPLE_BYTES = 1 shl 20
    }
}
