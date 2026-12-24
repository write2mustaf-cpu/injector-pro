package com.haqinpro.security.storage

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Encrypts small secrets for storage. Everything is AES-GCM with a fresh IV per value. */
interface SecretSealer {
    fun seal(plaintext: ByteArray): String
    fun open(sealed: String): ByteArray?
}

/**
 * AES-256-GCM. The key comes from the provider — Android Keystore in the app, a plain
 * in-memory key in tests — and never exists inside the APK.
 */
class AesGcmSealer(private val keyProvider: () -> SecretKey) : SecretSealer {

    override fun seal(plaintext: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val iv = cipher.iv
        check(iv.size == IV_BYTES) { "unexpected IV length" }
        val sealed = cipher.doFinal(plaintext)
        return Base64Codec.encode(iv + sealed)
    }

    override fun open(sealed: String): ByteArray? = runCatching {
        val raw = Base64Codec.decode(sealed)
        if (raw.size <= IV_BYTES) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            keyProvider(),
            GCMParameterSpec(TAG_BITS, raw.copyOfRange(0, IV_BYTES)),
        )
        cipher.doFinal(raw.copyOfRange(IV_BYTES, raw.size))
    }.getOrNull()

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128
    }
}

/** Keys live in the Android Keystore; they are generated on first use and never exported. */
object KeystoreKeys {

    fun secretKey(alias: String): SecretKey {
        val keyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }
        val existing = (keyStore.getKey(alias, null) as? SecretKey)
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    fun isUsable(alias: String): Boolean = runCatching {
        val sealer = AesGcmSealer { secretKey(alias) }
        val probe = ByteArray(24).also { SecureRandom().nextBytes(it) }
        sealer.open(sealer.seal(probe))?.contentEquals(probe) == true
    }.getOrDefault(false)

    /** Only for tests: a software key with the same shape as a Keystore key. */
    internal fun softwareKey(): SecretKey =
        SecretKeySpec(ByteArray(32).also { SecureRandom().nextBytes(it) }, "AES")

    const val PROVIDER = "AndroidKeyStore"
}
