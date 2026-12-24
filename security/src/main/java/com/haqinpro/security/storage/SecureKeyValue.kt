package com.haqinpro.security.storage

/**
 * The tiny surface the security engine needs from secure storage. Implemented with
 * EncryptedSharedPreferences over Android Keystore in production, with a map in tests.
 */
interface SecureKeyValue {
    fun get(key: String): String?
    fun put(key: String, value: String)
    fun remove(key: String)
}

class InMemoryKeyValue(seed: Map<String, String> = emptyMap()) : SecureKeyValue {
    private val values = LinkedHashMap<String, String>(seed)

    override fun get(key: String): String? = values[key]

    override fun put(key: String, value: String) {
        values[key] = value
    }

    override fun remove(key: String) {
        values.remove(key)
    }
}
