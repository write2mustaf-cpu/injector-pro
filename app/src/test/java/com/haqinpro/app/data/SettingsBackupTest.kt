package com.haqinpro.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupTest {

    private fun sample() = AppSettings(
        theme = ThemeMode.DARK,
        language = "ar",
        defaultKeyAlias = "my-key",
        keepWorkspace = true,
        quickTest = true,
        verifyCrc = false,
        silentInstall = true,
        signV1 = false,
        signV2 = true,
        signV3 = true,
    )

    @Test
    fun `a backup round-trips every portable field`() {
        val json = SettingsBackupCodec.encode(sample())
        val restored = SettingsBackupCodec.decode(json)
        assertTrue(restored is SettingsRestore.Applied)
        val applied = (restored as SettingsRestore.Applied).settings
        assertEquals("DARK", applied.theme)
        assertEquals("ar", applied.language)
        assertEquals("my-key", applied.keyAlias)
        assertEquals(true, applied.keepWorkspace)
        assertEquals(true, applied.quickTest)
        assertEquals(false, applied.verifyCrc)
        assertEquals(true, applied.silentInstall)
        assertEquals(false, applied.signV1)
    }

    @Test
    fun `the signing key path is never exported`() {
        val json = SettingsBackupCodec.encode(
            sample().copy(defaultKeyPath = "/data/user/0/com.haqinpro.app/files/private.p12"),
        )
        assertFalse(json.contains("private.p12"))
        assertFalse(json.contains("defaultKeyPath"))
    }

    @Test
    fun `consent is not part of a backup`() {
        val json = SettingsBackupCodec.encode(sample().copy(consentAccepted = true))
        assertFalse(json.contains("consent"))
    }

    @Test
    fun `unknown keys from a newer file are ignored but the version is checked`() {
        val unknown = """{"version":1,"theme":"LIGHT","futureFlag":true}"""
        assertTrue(SettingsBackupCodec.decode(unknown) is SettingsRestore.Applied)

        val newer = """{"version":99,"theme":"LIGHT"}"""
        val rejected = SettingsBackupCodec.decode(newer)
        assertTrue(rejected is SettingsRestore.Invalid)
        assertTrue((rejected as SettingsRestore.Invalid).reasonAr.contains("99"))
    }

    @Test
    fun `a broken file is rejected with a reason instead of half applied`() {
        assertTrue(SettingsBackupCodec.decode("") is SettingsRestore.Invalid)
        assertTrue(SettingsBackupCodec.decode("not json") is SettingsRestore.Invalid)
        assertTrue(SettingsBackupCodec.decode("""{"theme":"NEON"}""") is SettingsRestore.Invalid)
        assertTrue(SettingsBackupCodec.decode("""{"language":"fr"}""") is SettingsRestore.Invalid)
        assertTrue(SettingsBackupCodec.decode("""{"version":1}""") is SettingsRestore.Invalid)
    }

    @Test
    fun `a file that disables every signing scheme is rejected`() {
        val json = """{"version":1,"signV1":false,"signV2":false,"signV3":false}"""
        val rejected = SettingsBackupCodec.decode(json)
        assertTrue(rejected is SettingsRestore.Invalid)
        assertTrue((rejected as SettingsRestore.Invalid).reasonAr.contains("التوقيع"))
    }
}
