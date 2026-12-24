package com.haqinpro.security

import com.google.common.truth.Truth.assertThat
import com.haqinpro.security.storage.AesGcmSealer
import com.haqinpro.security.storage.Base64Codec
import com.haqinpro.security.storage.KeystoreKeys
import com.haqinpro.security.storage.sha256Hex
import org.junit.Test

class SealingTest {

    // One key for the whole test: generating a new one per call would be a different key.
    private val key = KeystoreKeys.softwareKey()
    private val sealer = AesGcmSealer { key }

    @Test
    fun `sealed text opens again`() {
        val secret = "keystore-password: hunter2".toByteArray()
        val sealed = sealer.seal(secret)
        assertThat(sealed).isNotEmpty()
        assertThat(sealer.open(sealed)).isEqualTo(secret)
        assertThat(sealed).doesNotContain("hunter2")
    }

    @Test
    fun `every seal uses a fresh iv`() {
        val first = sealer.seal("same input".toByteArray())
        val second = sealer.seal("same input".toByteArray())
        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun `a flipped byte does not decrypt`() {
        val sealed = sealer.seal("integrity matters".toByteArray())
        val flipped = sealed.mapIndexed { index, c ->
            if (index == sealed.length / 2) (if (c == 'A') 'B' else 'A') else c
        }.joinToString("")
        assertThat(sealer.open(flipped)).isNull()
    }

    @Test
    fun `garbage input returns null instead of throwing`() {
        assertThat(sealer.open("")).isNull()
        assertThat(sealer.open("not base64 at all ***")).isNull()
    }

    @Test
    fun `base64 round trips every length`() {
        for (size in 0..40) {
            val bytes = ByteArray(size) { (it * 7 + 13).toByte() }
            val encoded = Base64Codec.encode(bytes)
            assertThat(Base64Codec.decode(encoded)).isEqualTo(bytes)
            assertThat(encoded).isEqualTo(java.util.Base64.getEncoder().encodeToString(bytes).trimEnd('='))
        }
    }

    @Test
    fun `hashing is stable`() {
        assertThat("abc".toByteArray().sha256Hex())
            .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    }
}
