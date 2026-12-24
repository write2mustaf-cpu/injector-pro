package com.haqinpro.security.storage

/** What the installed archive looked like the first time this version ran. */
data class ApkBaseline(
    val versionCode: Long,
    val digest: String,
    val recordedAt: Long,
)

/**
 * Records the digest of the installed APK so a later change — which on a rooted device can
 * rewrite the file under us without touching the signature — is detected on the next start.
 */
class ApkBaselineStore(private val store: SecureKeyValue) {

    fun read(): ApkBaseline? {
        val raw = store.get(KEY) ?: return null
        val parts = raw.split('|')
        if (parts.size != 3) return null
        val versionCode = parts[0].toLongOrNull() ?: return null
        val recordedAt = parts[2].toLongOrNull() ?: return null
        return ApkBaseline(versionCode = versionCode, digest = parts[1], recordedAt = recordedAt)
    }

    fun write(baseline: ApkBaseline) {
        store.put(KEY, "${baseline.versionCode}|${baseline.digest}|${baseline.recordedAt}")
    }

    private companion object {
        const val KEY = "apk.baseline.v1"
    }
}
