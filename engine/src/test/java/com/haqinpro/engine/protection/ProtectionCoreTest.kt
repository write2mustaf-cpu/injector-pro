package com.haqinpro.engine.protection

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.model.ultimate.ProtectionLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Protection levels must produce artifacts that the audit accepts, and only those. */
class ProtectionCoreTest {

    private val core = ProtectionCore()
    private val payload = "x.h0123456789abcdef.inj"
    private val json = """{"dialog":{"title":"مرحباً","message":"نص"},"fab":{"enabled":true}}"""
    private val digest = "a".repeat(64)

    @Test
    fun `none level stores plain json and no signature digest`() {
        val stored = core.encodeConfig(json, ProtectionLevel.NONE, payload)

        assertEquals(json, stored)
        assertNull(core.signatureDigest(ProtectionLevel.NONE, digest))
        assertTrue(
            core.audit(
                ProtectionLevel.NONE,
                payload,
                mapOf(core.configKey(payload) to stored),
                digest,
            ).isEmpty(),
        )
    }

    @Test
    fun `light level keeps the config readable but still audits clean`() {
        val stored = core.encodeConfig(json, ProtectionLevel.LIGHT, payload)

        assertEquals(json, stored)
        assertNull(core.signatureDigest(ProtectionLevel.LIGHT, digest))
        assertTrue(
            core.audit(
                ProtectionLevel.LIGHT,
                payload,
                mapOf(core.configKey(payload) to stored),
                digest,
            ).isEmpty(),
        )
    }

    @Test
    fun `standard level hides the dialog text and round trips`() {
        val stored = core.encodeConfig(json, ProtectionLevel.STANDARD, payload)

        assertTrue("must be marked", stored.startsWith("~"))
        assertFalse("must not contain plain text", stored.contains("مرحباً"))
        assertFalse(stored.contains("\"dialog\""))
        assertEquals(json, core.decodeConfig(stored, payload))
        assertNull(core.signatureDigest(ProtectionLevel.STANDARD, digest))
    }

    @Test
    fun `hardened level embeds the signer digest and audit verifies it`() {
        val stored = core.encodeConfig(json, ProtectionLevel.HARDENED, payload)
        val signature = core.signatureDigest(ProtectionLevel.HARDENED, digest.uppercase())

        assertEquals(digest, signature)
        val meta = mapOf(
            core.configKey(payload) to stored,
            core.signatureKey(payload) to signature!!,
        )
        assertTrue(core.audit(ProtectionLevel.HARDENED, payload, meta, digest).isEmpty())
    }

    @Test
    fun `audit catches a downgraded protection`() {
        val plain = core.encodeConfig(json, ProtectionLevel.NONE, payload)
        val problems = core.audit(
            ProtectionLevel.STANDARD,
            payload,
            mapOf(core.configKey(payload) to plain),
            digest,
        )

        assertTrue(problems.any { it.contains("مشفّرة") })
    }

    @Test
    fun `audit catches a missing signature digest and a wrong one`() {
        val encrypted = core.encodeConfig(json, ProtectionLevel.HARDENED, payload)
        val missing = core.audit(
            ProtectionLevel.HARDENED,
            payload,
            mapOf(core.configKey(payload) to encrypted),
            digest,
        )
        assertTrue(missing.any { it.contains("بصمة") })

        val wrong = core.audit(
            ProtectionLevel.HARDENED,
            payload,
            mapOf(
                core.configKey(payload) to encrypted,
                core.signatureKey(payload) to "b".repeat(64),
            ),
            digest,
        )
        assertTrue(wrong.any { it.contains("لا تطابق") })
    }

    @Test
    fun `audit reports a missing config`() {
        val problems = core.audit(ProtectionLevel.LIGHT, payload, emptyMap(), null)
        assertTrue(problems.any { it.contains("لا توجد إعدادات") })
    }

    @Test
    fun `a corrupted encrypted payload is refused`() {
        val error = runCatching { core.decodeConfig("~!!!not-base64!!!", payload) }.exceptionOrNull()
        assertTrue(error is EngineException)
    }

    @Test
    fun `each encryption uses a fresh nonce yet decodes to the same text`() {
        val first = core.encodeConfig(json, ProtectionLevel.STANDARD, payload)
        val second = core.encodeConfig(json, ProtectionLevel.STANDARD, payload)
        assertTrue(first.startsWith(ProtectionCore.STREAM_PREFIX))
        assertTrue("النص المشفّر يجب ألا يتكرر بين بناءين", first != second)
        assertEquals(json, core.decodeConfig(first, payload))
        assertEquals(json, core.decodeConfig(second, payload))
    }

    @Test
    fun `a package name sharing the prefix cannot recover the plaintext`() {
        val stored = core.encodeConfig(json, ProtectionLevel.STANDARD, "x.h0123456789abcdef.inj")
        val wrong = core.decodeConfig(stored, "x.h0123456789abcdee.inj")
        assertFalse("تسريب نص: $wrong", wrong.contains("مرحباً"))
    }

    @Test
    fun `legacy xor configs still decode for packages built before the stream format`() {
        val legacy = "~" + java.util.Base64.getEncoder().encodeToString(
            json.toByteArray(Charsets.UTF_8).mapIndexed { index, byte ->
                val key = payload.toByteArray(Charsets.UTF_8)
                (byte.toInt() xor key[index % key.size].toInt()).toByte()
            }.toByteArray(),
        )
        assertEquals(json, core.decodeConfig(legacy, payload))
    }

    @Test
    fun `summary mentions the level title`() {
        ProtectionLevel.entries.forEach { level ->
            assertTrue(core.summary(level).contains(level.titleAr))
        }
    }
}
