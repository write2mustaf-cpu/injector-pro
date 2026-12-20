package com.haqinpro.engine.pipeline

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.engine.zip.ZipArchive
import com.haqinpro.engine.zip.ZipEntryInfo
import com.haqinpro.engine.zip.ZipWriter
import java.io.File

data class RepackRequest(
    val input: File,
    val output: File,
    val replacements: Map<String, ByteArray> = emptyMap(),
    val additions: Map<String, ByteArray> = emptyMap(),
    val removals: Set<String> = emptySet(),
    val stripSignatures: Boolean = true,
    val pageAlignment: Int = 4096,
    val defaultAlignment: Int = 4,
    /**
     * Alternative strategy: decompress and re-encode every entry instead of copying the raw
     * compressed bytes. Fixes inputs whose entries use an exotic method, a data descriptor or
     * a broken deflate stream, at the cost of a full read of the archive.
     */
    val normalize: Boolean = false,
)

data class RepackStats(
    val entryCount: Int,
    val storedEntries: Int,
    val alignedEntries: Int,
    val bytes: Long,
    val removedSignatures: List<String>,
)

/**
 * Repackages an APK without touching resources: entries keep their order, their
 * compression method and — for native libraries and resources.arsc — their alignment.
 * Only the entries that were explicitly replaced are re-encoded.
 */
open class ApkBuilder {

    open fun build(request: RepackRequest): RepackStats {
        val archive = ZipArchive.open(request.input)
        var stored = 0
        var aligned = 0
        var removedSignatures = emptyList<String>()
        try {
            val writer = ZipWriter(request.output)
            try {
                val handled = HashSet<String>()
                for (entry in archive.entries) {
                    if (entry.name in request.removals) {
                        handled.add(entry.name)
                        continue
                    }
                    if (request.stripSignatures && isSignatureEntry(entry.name)) {
                        continue
                    }
                    handled.add(entry.name)
                    val replacement = request.replacements[entry.name]
                    if (replacement != null) {
                        val forceStore = entry.name == "resources.arsc"
                        val willStore = forceStore || entry.method != 8
                        val alignment = alignmentFor(entry.name, willStore, request)
                        if (forceStore || alignment > 1) stored++
                        writer.addBytes(
                            name = entry.name,
                            data = replacement,
                            compress = entry.method == 8 && !forceStore,
                            alignment = alignment,
                            time = entry.time,
                            date = entry.date,
                        )
                        if (alignment > 1) aligned++
                        continue
                    }
                    if (request.normalize) {
                        val forceStore = entry.name == "resources.arsc" || entry.name.endsWith(".so")
                        val alignment = alignmentFor(entry.name, true, request)
                        writer.addBytes(
                            name = entry.name,
                            data = archive.read(entry),
                            compress = !forceStore,
                            alignment = alignment,
                            time = entry.time,
                            date = entry.date,
                        )
                        if (forceStore) stored++
                        if (alignment > 1) aligned++
                        continue
                    }
                    val forceStore = entry.name == "resources.arsc" && !entry.isStored
                    val willStore = forceStore || entry.isStored
                    val alignment = alignmentFor(entry.name, willStore, request)
                    if (forceStore) {
                        val data = archive.read(entry)
                        writer.addBytes(entry.name, data, compress = false, alignment = alignment, time = entry.time, date = entry.date)
                        stored++
                        if (alignment > 1) aligned++
                        continue
                    }
                    writer.copy(archive, entry, alignment)
                    if (entry.isStored) stored++
                    if (alignment > 1) aligned++
                }

                for ((name, bytes) in request.additions) {
                    if (handled.contains(name)) continue
                    val alignment = alignmentFor(name, true, request)
                    writer.addBytes(name, bytes, compress = true, alignment = alignment)
                }

                val signatures = archive.entries
                    .filter { isSignatureEntry(it.name) }
                    .map { it.name }
                removedSignatures = signatures

                writer.finish()
            } catch (error: Throwable) {
                writer.close()
                if (error is EngineException) throw error
                throw EngineException.wrap(ErrorCode.BUILD_FAILED, error, error.message)
            }
        } finally {
            archive.close()
        }
        if (!request.output.exists() || request.output.length() == 0L) {
            throw EngineException(ErrorCode.BUILD_FAILED, "لم يُنتج ملف الحزمة")
        }
        val count = ZipArchive.open(request.output).use { it.entries.size }
        return RepackStats(
            entryCount = count,
            storedEntries = stored,
            alignedEntries = aligned,
            bytes = request.output.length(),
            removedSignatures = removedSignatures,
        )
    }

    /**
     * Only uncompressed data needs padding: Android reads stored entries by mmap and
     * requires them 4-byte aligned, native libraries 4KB (16KB on newer devices).
     */
    private fun alignmentFor(name: String, willBeStored: Boolean, request: RepackRequest): Int = when {
        !willBeStored -> 1
        name.endsWith(".so") -> request.pageAlignment
        else -> request.defaultAlignment
    }

    private fun isSignatureEntry(name: String): Boolean {
        if (!name.startsWith("META-INF/")) return false
        val upper = name.uppercase()
        return upper.endsWith(".SF") || upper.endsWith(".RSA") || upper.endsWith(".DSA") ||
            upper.endsWith(".EC") || upper == "META-INF/MANIFEST.MF"
    }

    companion object {
        /** Returns entries whose data is not aligned to [alignment]. */
        fun misalignedEntries(file: File, alignment: Int = 4, nativeAlignment: Int = 4096): List<ZipEntryInfo> =
            ZipArchive.open(file).use { archive ->
                archive.entries.filter { entry ->
                    if (entry.isDirectory) return@filter false
                    val required = if (entry.name.endsWith(".so")) nativeAlignment else alignment
                    if (!entry.isStored) return@filter false
                    entry.dataOffset % required != 0L
                }
            }
    }
}
