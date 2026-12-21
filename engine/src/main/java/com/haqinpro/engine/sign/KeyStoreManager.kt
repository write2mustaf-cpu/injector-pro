package com.haqinpro.engine.sign

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import java.io.File
import java.security.KeyStore
import java.security.PrivateKey
import java.security.UnrecoverableKeyException
import java.security.cert.X509Certificate

data class SigningKey(
    val alias: String,
    val privateKey: PrivateKey,
    val certificates: List<X509Certificate>,
)

data class KeyStoreInfo(
    val file: File,
    val aliases: List<String>,
    val isPkcs12: Boolean,
)

/**
 * Owns the signing keys: a default key created on first use, plus import/export of
 * JKS and PKCS12 files chosen by the user through SAF.
 */
class KeyStoreManager(private val directory: File) {

    private val defaultFile: File get() = File(directory, DEFAULT_FILE)

    fun ensureDefaultKeyStore(): File {
        if (defaultFile.exists() && defaultFile.length() > 0) return defaultFile
        directory.mkdirs()
        val keyPair = SelfSignedCertificate.generateKeyPair()
        val certificate = SelfSignedCertificate.create(keyPair)
        val keyStore = KeyStore.getInstance("PKCS12")
        keyStore.load(null, null)
        keyStore.setKeyEntry(
            DEFAULT_ALIAS,
            keyPair.private,
            DEFAULT_PASSWORD.toCharArray(),
            arrayOf(certificate),
        )
        defaultFile.outputStream().use { keyStore.store(it, DEFAULT_PASSWORD.toCharArray()) }
        return defaultFile
    }

    fun load(file: File, password: CharArray): KeyStore {
        if (!file.exists()) {
            throw EngineException(ErrorCode.KEYSTORE_INVALID, "الملف غير موجود: ${file.name}")
        }
        val keyStore = try {
            KeyStore.getInstance("PKCS12")
        } catch (error: Throwable) {
            KeyStore.getInstance(KeyStore.getDefaultType())
        }
        try {
            file.inputStream().use { keyStore.load(it, password) }
        } catch (error: Throwable) {
            // Modern JDKs report a bad PKCS12 password as IOException("keystore password was
            // incorrect") with an UnrecoverableKeyException cause, so the type alone is not enough.
            if (isPasswordFailure(error)) {
                throw EngineException.wrap(ErrorCode.KEYSTORE_WRONG_PASSWORD, error)
            }
            throw EngineException.wrap(ErrorCode.KEYSTORE_INVALID, error, "تعذر فتح المفتاح")
        }
        return keyStore
    }

    private fun isPasswordFailure(error: Throwable): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is UnrecoverableKeyException) return true
            val message = current.message?.lowercase(java.util.Locale.ROOT).orEmpty()
            val mentionsPassword = message.contains("password") || message.contains("passphrase")
            if (mentionsPassword &&
                (message.contains("incorrect") || message.contains("wrong") ||
                    message.contains("verif") || message.contains("integrity"))
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    fun describe(file: File, password: CharArray): KeyStoreInfo {
        val keyStore = load(file, password)
        val aliases = keyStore.aliases().toList().filter { keyStore.isKeyEntry(it) }
        if (aliases.isEmpty()) {
            throw EngineException(ErrorCode.KEYSTORE_INVALID, "لا يوجد مفتاح داخل الملف")
        }
        return KeyStoreInfo(file, aliases, file.extension.equals("p12", true) || file.extension.equals("pfx", true))
    }

    fun readKey(file: File, password: CharArray, alias: String? = null): SigningKey {
        val keyStore = load(file, password)
        val resolvedAlias = alias?.takeIf { keyStore.containsAlias(it) }
            ?: keyStore.aliases().toList().firstOrNull { keyStore.isKeyEntry(it) }
            ?: throw EngineException(ErrorCode.KEYSTORE_INVALID, "لا يوجد مفتاح داخل الملف")
        val key = try {
            keyStore.getKey(resolvedAlias, password) as? PrivateKey
        } catch (error: UnrecoverableKeyException) {
            throw EngineException.wrap(ErrorCode.KEYSTORE_WRONG_PASSWORD, error)
        } ?: throw EngineException(ErrorCode.KEYSTORE_INVALID, "المفتاح غير قابل للقراءة")
        val chain = keyStore.getCertificateChain(resolvedAlias)
            ?.filterIsInstance<X509Certificate>()
            .orEmpty()
        if (chain.isEmpty()) {
            throw EngineException(ErrorCode.KEYSTORE_INVALID, "لا توجد شهادة للمفتاح")
        }
        return SigningKey(resolvedAlias, key, chain)
    }

    fun defaultKey(): SigningKey {
        val file = ensureDefaultKeyStore()
        return readKey(file, DEFAULT_PASSWORD.toCharArray(), DEFAULT_ALIAS)
    }

    /**
     * A free file name for a new key. Two keys must never share a file: overwriting one would
     * silently invalidate every package already signed with it.
     */
    fun uniqueFile(base: String): File {
        directory.mkdirs()
        val clean = base.replace(Regex("[^\\p{L}\\p{N}._-]"), "_").take(48).ifBlank { "key" }
        val stem = clean.removeSuffix(".p12")
        var candidate = File(directory, "$stem.p12")
        var index = 2
        while (candidate.exists()) {
            candidate = File(directory, "$stem-$index.p12")
            index++
        }
        return candidate
    }

    /** Every keystore this app keeps, newest name order, for the settings list. */
    fun keyFiles(): List<File> =
        directory.listFiles { file -> file.isFile && file.name.endsWith(".p12") }
            ?.sortedBy { it.name }
            .orEmpty()

    fun importKey(source: File, password: CharArray, targetName: String? = null): File {
        val keyStore = load(source, password)
        val aliases = keyStore.aliases().toList().filter { keyStore.isKeyEntry(it) }
        if (aliases.isEmpty()) {
            throw EngineException(ErrorCode.KEYSTORE_INVALID, "الملف لا يحتوي مفتاحاً خاصاً")
        }
        val target = uniqueFile(targetName ?: "imported-${aliases.first()}")
        source.copyTo(target, overwrite = true)
        return target
    }

    fun createKey(alias: String, password: CharArray, fileName: String? = null): File {
        directory.mkdirs()
        val keyPair = SelfSignedCertificate.generateKeyPair()
        val certificate = SelfSignedCertificate.create(keyPair, commonName = alias)
        val keyStore = KeyStore.getInstance("PKCS12")
        keyStore.load(null, null)
        keyStore.setKeyEntry(alias, keyPair.private, password, arrayOf(certificate))
        val target = uniqueFile(fileName ?: "key-$alias")
        target.outputStream().use { keyStore.store(it, password) }
        return target
    }

    companion object {
        const val DEFAULT_FILE = "haqin-default.p12"
        const val DEFAULT_ALIAS = "haqin"
        const val DEFAULT_PASSWORD = "haqinpro"
    }
}
