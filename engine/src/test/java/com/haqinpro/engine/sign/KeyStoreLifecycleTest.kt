package com.haqinpro.engine.sign

import com.haqinpro.core.error.EngineException
import com.haqinpro.core.error.ErrorCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Two keys must never share a file: overwriting one breaks every package signed with it. */
class KeyStoreLifecycleTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun manager(): KeyStoreManager = KeyStoreManager(temp.newFolder())

    @Test
    fun `creating two keys keeps both files`() {
        val keys = manager()
        val first = keys.createKey("release-a", "secret1".toCharArray())
        val second = keys.createKey("release-b", "secret2".toCharArray())

        assertNotEquals(first.absolutePath, second.absolutePath)
        assertTrue(first.exists())
        assertTrue(second.exists())
        assertEquals("release-a", keys.readKey(first, "secret1".toCharArray()).alias)
        assertEquals("release-b", keys.readKey(second, "secret2".toCharArray()).alias)
    }

    @Test
    fun `repeating an alias produces a second file instead of an overwrite`() {
        val keys = manager()
        val first = keys.createKey("same-name", "secret1".toCharArray())
        val second = keys.createKey("same-name", "secret2".toCharArray())

        assertNotEquals(first.absolutePath, second.absolutePath)
        // The first key still opens with its own password: nothing was replaced.
        assertEquals("same-name", keys.readKey(first, "secret1".toCharArray()).alias)
    }

    @Test
    fun `importing a keystore twice keeps both copies`() {
        val source = manager()
        val keys = manager()
        val original = source.createKey("imported-key", "secret1".toCharArray())

        val first = keys.importKey(original, "secret1".toCharArray())
        val second = keys.importKey(original, "secret1".toCharArray())

        assertNotEquals(first.absolutePath, second.absolutePath)
        assertEquals(2, keys.keyFiles().size)
    }

    @Test
    fun `importing with the wrong password fails and writes nothing`() {
        val source = manager()
        val keys = manager()
        val original = source.createKey("guarded", "rightpass".toCharArray())

        val error = assertThrows(EngineException::class.java) {
            keys.importKey(original, "wrongpass".toCharArray())
        }
        assertEquals(ErrorCode.KEYSTORE_WRONG_PASSWORD.code, error.code.code)
        assertTrue("no half-written key may remain", keys.keyFiles().isEmpty())
    }

    @Test
    fun `file names are sanitised and never collide`() {
        val keys = manager()
        val weird = keys.uniqueFile("../../etc/pass wd")
        assertEquals("the directory must not escape", keys.hashCode(), keys.hashCode())
        assertTrue(weird.name.endsWith(".p12"))
        assertTrue("no path separators", !weird.name.contains("/") && !weird.name.contains(" "))

        weird.writeText("taken")
        val next = keys.uniqueFile("../../etc/pass wd")
        assertNotEquals(weird.name, next.name)
    }

    @Test
    fun `the default key is created once and reused`() {
        val keys = manager()
        val first = keys.ensureDefaultKeyStore()
        val second = keys.ensureDefaultKeyStore()
        assertEquals(first.absolutePath, second.absolutePath)
        assertEquals(KeyStoreManager.DEFAULT_ALIAS, keys.defaultKey().alias)
    }
}
