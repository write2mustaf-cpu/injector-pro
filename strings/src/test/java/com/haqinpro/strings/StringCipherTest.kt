package com.haqinpro.strings

import org.junit.Assert.assertEquals
import org.junit.Test

/** Golden vectors shared with `com.haqinpro.buildtools.StringCipherCodec` on the build side. */
class StringCipherTest {

    private val key = StringCipher.hexToBytes("00112233445566778899aabbccddeeff")

    @Test
    fun `short ascii literal decodes`() {
        assertEquals("DARK", StringCipher.decode("Uw7VlA==", key))
    }

    @Test
    fun `database name decodes`() {
        assertEquals("haqin.db", StringCipher.decode("fy72thkBwx0=", key))
    }

    @Test
    fun `url decodes`() {
        assertEquals(
            "https://example.test/attest",
            StringCipher.decode("fzvzrwQViFCidxby1wNykfO6RBvI3iN7UuyT", key),
        )
    }

    @Test
    fun `arabic text survives the utf8 round trip`() {
        assertEquals(
            "حاقن برو — مرحباً",
            StringCipher.decode("z+JfeK6tfvnn199HFrafn2Vfo08+Oo++7zI/h89YXsQ=", key),
        )
    }

    @Test
    fun `an empty key returns the input untouched`() {
        assertEquals("Uw7VlA==", StringCipher.decode("Uw7VlA==", ByteArray(0)))
    }

    @Test
    fun `text that is not base64 is returned untouched`() {
        assertEquals("not base64!", StringCipher.decode("not base64!", key))
    }

    @Test
    fun `hex decoding tolerates odd input`() {
        assertEquals(0, StringCipher.hexToBytes("abc").size)
        assertEquals(2, StringCipher.hexToBytes("zzzz").size)
    }
}
