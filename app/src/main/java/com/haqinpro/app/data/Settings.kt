package com.haqinpro.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val consentAccepted: Boolean = false,
    val theme: ThemeMode = ThemeMode.LIGHT,
    val language: String = "ar",
    val defaultKeyPath: String? = null,
    val defaultKeyAlias: String? = null,
    val keepWorkspace: Boolean = false,
    val pageAlignment16k: Boolean = true,
    val quickTest: Boolean = false,
    val autoBackup: Boolean = true,
    val verifyCrc: Boolean = true,
    val silentInstall: Boolean = false,
    val signV1: Boolean = true,
    val signV2: Boolean = true,
    val signV3: Boolean = true,
    val protectionLevel: Int = 0,
)

class SettingsRepository(private val store: DataStore<Preferences>) {

    val settings: Flow<AppSettings> = store.data.map { prefs ->
        AppSettings(
            consentAccepted = prefs[KEY_CONSENT] ?: false,
            theme = runCatching { ThemeMode.valueOf(prefs[KEY_THEME] ?: "LIGHT") }.getOrDefault(ThemeMode.LIGHT),
            language = prefs[KEY_LANGUAGE] ?: "ar",
            defaultKeyPath = prefs[KEY_KEY_PATH],
            defaultKeyAlias = prefs[KEY_KEY_ALIAS],
            keepWorkspace = prefs[KEY_KEEP_WORKSPACE] ?: false,
            pageAlignment16k = prefs[KEY_ALIGN_16K] ?: true,
            quickTest = prefs[KEY_QUICK_TEST] ?: false,
            autoBackup = prefs[KEY_AUTO_BACKUP] ?: true,
            verifyCrc = prefs[KEY_VERIFY_CRC] ?: true,
            silentInstall = prefs[KEY_SILENT_INSTALL] ?: false,
            protectionLevel = prefs[KEY_PROTECTION] ?: 0,
            signV1 = prefs[KEY_SIGN_V1] ?: true,
            signV2 = prefs[KEY_SIGN_V2] ?: true,
            signV3 = prefs[KEY_SIGN_V3] ?: true,
        )
    }

    suspend fun acceptConsent() = store.edit { it[KEY_CONSENT] = true }

    suspend fun setTheme(mode: ThemeMode) = store.edit { it[KEY_THEME] = mode.name }

    suspend fun setLanguage(language: String) = store.edit { it[KEY_LANGUAGE] = language }

    suspend fun setDefaultKey(path: String?, alias: String?) = store.edit {
        if (path == null) it.remove(KEY_KEY_PATH) else it[KEY_KEY_PATH] = path
        if (alias == null) it.remove(KEY_KEY_ALIAS) else it[KEY_KEY_ALIAS] = alias
    }

    suspend fun setKeepWorkspace(value: Boolean) = store.edit { it[KEY_KEEP_WORKSPACE] = value }

    suspend fun setPageAlignment16k(value: Boolean) = store.edit { it[KEY_ALIGN_16K] = value }

    suspend fun setQuickTest(value: Boolean) = store.edit { it[KEY_QUICK_TEST] = value }

    suspend fun setSilentInstall(value: Boolean) = store.edit { it[KEY_SILENT_INSTALL] = value }

    suspend fun setAutoBackup(value: Boolean) = store.edit { it[KEY_AUTO_BACKUP] = value }

    suspend fun setVerifyCrc(value: Boolean) = store.edit { it[KEY_VERIFY_CRC] = value }

    suspend fun setSignSchemes(v1: Boolean, v2: Boolean, v3: Boolean) = store.edit {
        it[KEY_SIGN_V1] = v1 && (v2 || v3)
        it[KEY_SIGN_V2] = v2
        it[KEY_SIGN_V3] = v3
        if (!v1 && !v2 && !v3) it[KEY_SIGN_V2] = true
    }

    /** Protection level applied to the next build (0..3, see ProtectionLevel). */
    suspend fun setProtectionLevel(level: Int) = store.edit {
        it[KEY_PROTECTION] = level.coerceIn(0, 3)
    }

    /** Serialises the user's choices as a portable JSON document. */
    suspend fun exportBackup(): String = SettingsBackupCodec.encode(settings.first())

    /**
     * Applies a backup and reports exactly how many fields changed. Unknown fields are ignored,
     * the signing key path is never touched, and v2 is kept when a file disables everything.
     */
    suspend fun importBackup(raw: String): SettingsRestore {
        val restored = SettingsBackupCodec.decode(raw)
        if (restored !is SettingsRestore.Applied) return restored
        val backup = restored.settings
        store.edit { prefs ->
            backup.theme?.let { prefs[KEY_THEME] = it }
            backup.language?.let { prefs[KEY_LANGUAGE] = it }
            backup.keepWorkspace?.let { prefs[KEY_KEEP_WORKSPACE] = it }
            backup.pageAlignment16k?.let { prefs[KEY_ALIGN_16K] = it }
            backup.quickTest?.let { prefs[KEY_QUICK_TEST] = it }
            backup.autoBackup?.let { prefs[KEY_AUTO_BACKUP] = it }
            backup.verifyCrc?.let { prefs[KEY_VERIFY_CRC] = it }
            backup.silentInstall?.let { prefs[KEY_SILENT_INSTALL] = it }
            val v1 = backup.signV1
            val v2 = backup.signV2
            val v3 = backup.signV3
            if (v1 != null) prefs[KEY_SIGN_V1] = v1
            if (v2 != null) prefs[KEY_SIGN_V2] = v2
            if (v3 != null) prefs[KEY_SIGN_V3] = v3
            if (prefs[KEY_SIGN_V1] == false && prefs[KEY_SIGN_V2] == false && prefs[KEY_SIGN_V3] == false) {
                prefs[KEY_SIGN_V2] = true
            }
            backup.keyAlias?.let { prefs[KEY_KEY_ALIAS] = it }
        }
        return restored
    }

    companion object {
        private val KEY_CONSENT = booleanPreferencesKey("consent_accepted")
        private val KEY_THEME = stringPreferencesKey("theme")
        private val KEY_LANGUAGE = stringPreferencesKey("language")
        private val KEY_KEY_PATH = stringPreferencesKey("default_key_path")
        private val KEY_KEY_ALIAS = stringPreferencesKey("default_key_alias")
        private val KEY_KEEP_WORKSPACE = booleanPreferencesKey("keep_workspace")
        private val KEY_ALIGN_16K = booleanPreferencesKey("align_16k")
        private val KEY_QUICK_TEST = booleanPreferencesKey("quick_test")
        private val KEY_SILENT_INSTALL = booleanPreferencesKey("silent_install")
        private val KEY_AUTO_BACKUP = booleanPreferencesKey("auto_backup")
        private val KEY_VERIFY_CRC = booleanPreferencesKey("verify_crc")
        private val KEY_PROTECTION = androidx.datastore.preferences.core.intPreferencesKey("protection_level")
        private val KEY_SIGN_V1 = booleanPreferencesKey("sign_v1")
        private val KEY_SIGN_V2 = booleanPreferencesKey("sign_v2")
        private val KEY_SIGN_V3 = booleanPreferencesKey("sign_v3")
    }
}

/** Lists the launchable applications installed on the device for the picker screen. */
class AppCatalog(private val context: Context) {

    data class InstalledApp(
        val label: String,
        val packageName: String,
        val versionName: String,
        val versionCode: Long,
        val isSystem: Boolean,
    )

    fun load(includeSystem: Boolean = false): List<InstalledApp> {
        val manager = context.packageManager
        val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
            .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        val resolved = manager.queryIntentActivities(intent, 0)
        val seen = HashSet<String>()
        return resolved.mapNotNull { info ->
            val applicationInfo = info.activityInfo?.applicationInfo ?: return@mapNotNull null
            val packageName = applicationInfo.packageName
            if (packageName == context.packageName) return@mapNotNull null
            if (!seen.add(packageName)) return@mapNotNull null
            val isSystem = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
            if (isSystem && !includeSystem) return@mapNotNull null
            val versionName = try {
                manager.getPackageInfo(packageName, 0).versionName ?: "?"
            } catch (_: Throwable) {
                "?"
            }
            val versionCode = try {
                val info = manager.getPackageInfo(packageName, 0)
                if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
            } catch (_: Throwable) {
                0L
            }
            InstalledApp(
                label = info.loadLabel(manager).toString(),
                packageName = packageName,
                versionName = versionName,
                versionCode = versionCode,
                isSystem = isSystem,
            )
        }.sortedBy { it.label }
    }

    fun icon(packageName: String): android.graphics.drawable.Drawable? = try {
        context.packageManager.getApplicationIcon(packageName)
    } catch (_: Throwable) {
        null
    }

    /** Copies an installed APK to the app's private workspace so it can be modified. */
    fun extractApk(packageName: String, target: java.io.File): java.io.File {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        val source = java.io.File(info.sourceDir)
        if (!source.exists()) throw IllegalStateException("APK غير موجود: ${info.sourceDir}")
        target.parentFile?.mkdirs()
        source.inputStream().use { input ->
            target.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
        }
        return target
    }
}
