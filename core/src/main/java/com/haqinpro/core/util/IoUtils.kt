package com.haqinpro.core.util

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import java.io.File
import java.io.InputStream
import java.io.OutputStream

object IoUtils {

    private const val BUFFER = 64 * 1024

    fun copy(input: InputStream, output: OutputStream, onProgress: ((Long) -> Unit)? = null): Long {
        val buffer = ByteArray(BUFFER)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
            total += read
            onProgress?.invoke(total)
        }
        output.flush()
        return total
    }

    fun deleteRecursively(file: File?) {
        if (file == null || !file.exists()) return
        runCatching {
            if (file.isDirectory) {
                file.listFiles()?.forEach { deleteRecursively(it) }
            }
            file.delete()
        }
    }

    fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0
    }

    fun requireFreeSpace(directory: File, neededBytes: Long, usable: Long) {
        // A probe that answers 0 means the volume is full, not "unknown": callers that cannot
        // measure pass Long.MAX_VALUE. Treating 0 as unknown would start a copy that cannot finish.
        if (usable < neededBytes) {
            throw EngineException(
                ErrorCode.LOW_STORAGE,
                "المطلوب ${Formatters.bytes(neededBytes)} والمتاح ${Formatters.bytes(usable)}"
            )
        }
    }

    fun writeAtomically(target: File, writer: (OutputStream) -> Unit) {
        val tmp = File(target.parentFile, target.name + ".tmp")
        tmp.parentFile?.mkdirs()
        tmp.outputStream().use(writer)
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }
}
