package com.haqinpro.engine.install

/**
 * Drains a child process without trusting it to finish. `readText()` and `waitFor()` both block
 * forever on a stuck `su` or `pm`, which used to leave the install screen spinning with no way out.
 */
internal object ShellProcess {

    data class Result(val exitCode: Int, val output: String, val timedOut: Boolean) {
        val ok: Boolean get() = !timedOut && exitCode == 0

        /** Log text that names a timeout instead of showing an empty output. */
        val detail: String
            get() = if (timedOut) "انتهت المهلة دون رد من الأمر: ${output.takeLast(200)}" else output
    }

    private const val JOIN_SLICE_MS = 50L

    fun drain(process: Process, timeoutMs: Long = 120_000): Result {
        val buffer = StringBuilder()
        val reader = Thread {
            runCatching {
                process.inputStream.bufferedReader().use { buffer.append(it.readText()) }
            }
        }.apply { isDaemon = true; start() }

        val stderr = StringBuilder()
        val errorReader = Thread {
            runCatching {
                process.errorStream.bufferedReader().use { stderr.append(it.readText()) }
            }
        }.apply { isDaemon = true; start() }

        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline && (reader.isAlive || errorReader.isAlive)) {
            Thread.sleep(JOIN_SLICE_MS)
        }
        val timedOut = reader.isAlive || errorReader.isAlive
        if (timedOut) {
            process.destroy()
            reader.join(2_000)
            errorReader.join(2_000)
        }
        val code = try {
            process.exitValue()
        } catch (_: IllegalThreadStateException) {
            -1
        }
        val output = (buffer.toString() + stderr.toString()).trim()
        return Result(code, output, timedOut)
    }
}
