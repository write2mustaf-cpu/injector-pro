package com.haqinpro.core.security

import java.util.Base64
import java.util.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** The device has no `java.util.Base64` below API 26, so the JDK encoder is the reference here. */
class Base64CodecTest {

    private val vectors = listOf(
        "" to "",
        "f" to "Zg==",
        "fo" to "Zm8=",
        "foo" to "Zm9v",
        "foob" to "Zm9vYg==",
        "fooba" to "Zm9vYmE=",
        "foobar" to "Zm9vYmFy",
    )

    @Test
    fun encodes_the_rfc_vectors() {
        for ((plain, encoded) in vectors) {
            assertEquals(encoded, Base64Codec.encode(plain.toByteArray()))
            assertEquals(plain, String(Base64Codec.decode(encoded)))
        }
    }

    @Test
    fun matches_the_jdk_on_random_input() {
        val random = Random(7)
        repeat(200) { size ->
            val bytes = ByteArray(size * 7 % 401).also(random::nextBytes)
            val expected = Base64.getEncoder().encodeToString(bytes)
            assertEquals(expected, Base64Codec.encode(bytes))
            assertArrayEquals(bytes, Base64Codec.decode(expected))
        }
    }

    @Test
    fun handles_every_byte_value() {
        val bytes = ByteArray(256) { it.toByte() }
        assertArrayEquals(bytes, Base64Codec.decode(Base64Codec.encode(bytes)))
    }

    @Test
    fun tolerates_wrapped_input_and_rejects_junk() {
        val wrapped = "Zm9v\nYmFy\r\n"
        assertEquals("foobar", String(Base64Codec.decode(wrapped)))
        assertThrows(IllegalArgumentException::class.java) { Base64Codec.decode("Zm9v!") }
    }
}
