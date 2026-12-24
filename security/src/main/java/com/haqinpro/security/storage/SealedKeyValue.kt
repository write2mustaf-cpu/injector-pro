package com.haqinpro.security.storage

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Key/value store whose values are sealed with a Keystore key before they reach disk, so a
 * backup, a root shell or a stolen device file cannot read them as plain text.
 */
class SealedKeyValue(
    context: Context,
    fileName: String = "haqin_security",
    private val sealer: SecretSealer = AesGcmSealer { KeystoreKeys.secretKey(KEY_ALIAS) },
) : SecureKeyValue {

    private val preferences: SharedPreferences =
        context.applicationContext.getSharedPreferences(fileName, Context.MODE_PRIVATE)

    override fun get(key: String): String? {
        val sealed = preferences.getString(key, null) ?: return null
        return sealer.open(sealed)?.toString(Charsets.UTF_8)
    }

    override fun put(key: String, value: String) {
        preferences.edit { putString(key, sealer.seal(value.toByteArray(Charsets.UTF_8))) }
    }

    override fun remove(key: String) {
        preferences.edit { remove(key) }
    }

    private companion object {
        const val KEY_ALIAS = "haqin.security.v1"
    }
}
