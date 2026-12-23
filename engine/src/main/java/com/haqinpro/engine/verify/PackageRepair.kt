package com.haqinpro.engine.verify

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import com.haqinpro.engine.zip.ZipArchive
import com.haqinpro.engine.zip.ZipWriter
import java.io.File

/**
 * What [PackageRepair] changed, and what it could not fix.
 *
 * [remaining] holds the fatal issues that survived the rebuild; when it is empty the output is
 * structurally sound (it still has to be signed).
 */
data class RepairReport(
    val output: File,
    val repaired: List<String>,
    val remaining: List<StructureIssue>,
) {
    val success: Boolean get() = remaining.isEmpty()
}

/**
 * Rebuilds a package that the delivery gate refused, instead of failing the user.
 *
 * Only defects the writer can actually undo are repaired: a deflated or misaligned
 * `resources.arsc`, and native libraries that are deflated or not page aligned. Everything else
 * (missing manifest, no code, unsafe paths) is reported untouched — silently dropping or moving
 * entries would produce a package that installs but misbehaves.
 */
class PackageRepair(private val verifier: ApkVerifierWrapper = ApkVerifierWrapper()) {

    fun canRepair(issues: List<StructureIssue>): Boolean =
        issues.filter { it.fatal }.all { it.isRepairable() }

    fun repair(input: File, output: File, targetSdk: Int? = null): RepairReport {
        val page = if ((targetSdk ?: 0) >= 35) NATIVE_PAGE_16K else NATIVE_PAGE_4K
        val repaired = mutableListOf<String>()
        ZipArchive.open(input).use { archive ->
            output.parentFile?.mkdirs()
            ZipWriter(output).use { writer ->
                for (entry in archive.entries) {
                    when {
                        entry.name == RESOURCES -> {
                            if (entry.isStored) {
                                writer.copy(archive, entry, alignment = RESOURCES_ALIGN.toInt())
                                continue
                            }
                            writer.addBytes(
                                name = entry.name,
                                data = archive.read(entry),
                                compress = false,
                                alignment = RESOURCES_ALIGN.toInt(),
                                time = entry.time,
                                date = entry.date,
                            )
                            repaired.add("resources.arsc: أُعيد كتابته غير مضغوط ومحاذى على 4 بايت")
                        }
                        entry.name.endsWith(NATIVE_SUFFIX) -> {
                            if (entry.isStored) {
                                // Raw bytes of a stored entry are the entry itself, so padding is free.
                                writer.copy(archive, entry, alignment = page.toInt())
                            } else {
                                writer.addBytes(
                                    name = entry.name,
                                    data = readCapped(archive, entry),
                                    compress = false,
                                    alignment = page.toInt(),
                                    time = entry.time,
                                    date = entry.date,
                                )
                            }
                            repaired.add("${entry.name}: أُعيدت كتابته غير مضغوط ومحاذى على ${page / 1024}KB")
                        }
                        else -> writer.copy(archive, entry)
                    }
                }
                writer.finish()
            }
        }
        val remaining = verifier.inspectStructure(output, targetSdk).filter { it.fatal }
        return RepairReport(output = output, repaired = repaired, remaining = remaining)
    }

    private fun readCapped(archive: ZipArchive, entry: com.haqinpro.engine.zip.ZipEntryInfo): ByteArray {
        if (entry.uncompressedSize > MAX_IN_MEMORY) {
            throw EngineException(
                ErrorCode.BUILD_FAILED,
                "المكتبة ${entry.name} أكبر من ${MAX_IN_MEMORY / (1024 * 1024)}MB ولا يمكن " +
                    "فك ضغطها في الذاكرة؛ أعد بناء الحزمة بأداة خارجية",
            )
        }
        return archive.read(entry)
    }

    private fun StructureIssue.isRepairable(): Boolean =
        message.contains(RESOURCES) || message.contains("محاذاة")

    private companion object {
        const val RESOURCES = "resources.arsc"
        const val RESOURCES_ALIGN = 4L
        const val NATIVE_SUFFIX = ".so"
        const val NATIVE_PAGE_4K = 4096L
        const val NATIVE_PAGE_16K = 16L * 1024
        const val MAX_IN_MEMORY = 256L * 1024 * 1024
    }
}
