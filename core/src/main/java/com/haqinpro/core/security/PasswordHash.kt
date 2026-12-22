package com.haqinpro.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PBKDF2 verifier shared by the editor and the injected runtime.
 *
 * The payload carries a Java twin of this file (`LockCrypto.java`) because it must stay
 * dependency free; `StudioPayloadTest.lock_gate_accepts_the_right_password_only` derives a
 * verifier here and checks it with the payload twin, so both stay byte identical.
 */
object PasswordHash {

    const val DEFAULT_ITERATIONS = 120_000
    const val SALT_BYTES = 16
    const val KEY_BITS = 256

    fun newSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return Base64.getEncoder().encodeToString(bytes)
    }

    fun derive(secret: String, saltBase64: String, iterations: Int = DEFAULT_ITERATIONS): String {
        val salt = Base64.getDecoder().decode(saltBase64)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_BITS)
        val hash = factory.generateSecret(spec).encoded
        return Base64.getEncoder().encodeToString(hash)
    }

    fun verify(secret: String, saltBase64: String, expectedBase64: String, iterations: Int): Boolean {
        if (saltBase64.isBlank() || expectedBase64.isBlank()) return false
        val actual = runCatching { derive(secret, saltBase64, iterations) }.getOrNull() ?: return false
        return constantTimeEquals(actual, expectedBase64)
    }

    /** Wipes obvious timing differences between wrong and almost-right guesses. */
    fun constantTimeEquals(a: String, b: String): Boolean {
        val left = a.toByteArray(Charsets.UTF_8)
        val right = b.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(left, right)
    }
}
