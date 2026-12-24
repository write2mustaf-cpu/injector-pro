package com.haqinpro.security

import android.content.Context
import com.haqinpro.security.detect.AndroidEnvironmentReader
import com.haqinpro.security.detect.ApkIntegrityCheck
import com.haqinpro.security.detect.BuildCheck
import com.haqinpro.security.detect.DebuggerCheck
import com.haqinpro.security.detect.EmulatorCheck
import com.haqinpro.security.detect.HookCheck
import com.haqinpro.security.detect.InstallerCheck
import com.haqinpro.security.detect.PlayIntegrityCheck
import com.haqinpro.security.detect.RootCheck
import com.haqinpro.security.detect.SecurityCheck
import com.haqinpro.security.detect.SignatureCheck
import com.haqinpro.security.detect.StorageCheck
import com.haqinpro.security.log.SecurityLog
import com.haqinpro.security.net.AttestationGateway
import com.haqinpro.security.net.HttpsAttestationGateway
import com.haqinpro.security.policy.SecurityPolicyConfig
import com.haqinpro.security.storage.AesGcmSealer
import com.haqinpro.security.storage.ApkBaselineStore
import com.haqinpro.security.storage.InMemoryKeyValue
import com.haqinpro.security.storage.KeystoreKeys
import com.haqinpro.security.storage.SealedKeyValue
import com.haqinpro.security.storage.SecretSealer
import com.haqinpro.security.storage.SecureKeyValue

/**
 * What the app tells the engine about itself. The certificate fingerprints are compiled in by
 * Gradle (computed from the keystore that signs the variant), never typed by hand.
 */
data class SecurityConfig(
    val expectedSigningSha256: List<String> = emptyList(),
    val playIntegrityCloudProject: Long = 0L,
    val attestationEndpoint: String = "",
    val tlsPins: Map<String, Set<String>> = emptyMap(),
    val strict: Boolean = false,
)

/**
 * Wires the layers together. One object per process, created before the first screen so a
 * tampered install never reaches the project list.
 */
class SecuritySuite(
    val engine: SecurityEngine,
    val log: SecurityLog,
    val storage: SecureKeyValue,
    val baselineStore: ApkBaselineStore,
    val sealer: SecretSealer?,
    val keystoreUsable: Boolean,
) {

    fun sealSecret(value: String): String? =
        sealer?.let { sealer -> runCatching { sealer.seal(value.toByteArray(Charsets.UTF_8)) }.getOrNull() }

    fun openSecret(sealed: String): String? =
        sealer?.let { sealer -> runCatching { sealer.open(sealed)?.toString(Charsets.UTF_8) }.getOrNull() }

    companion object {
        const val KEY_ALIAS = "haqin.security.v1"

        fun create(
            context: Context,
            config: SecurityConfig,
            log: SecurityLog,
            gateway: AttestationGateway? = null,
        ): SecuritySuite {
            val keystoreUsable = KeystoreKeys.isUsable(KEY_ALIAS)
            val sealer: SecretSealer? = if (keystoreUsable) {
                AesGcmSealer { KeystoreKeys.secretKey(KEY_ALIAS) }
            } else {
                null
            }
            val storage: SecureKeyValue = sealer?.let { SealedKeyValue(context, sealer = it) }
                ?: InMemoryKeyValue()
            val baselineStore = ApkBaselineStore(storage)

            val resolvedGateway = gateway ?: config.attestationEndpoint
                .takeIf { it.startsWith("https://") }
                ?.let { HttpsAttestationGateway(it, config.tlsPins) }

            val checks: List<SecurityCheck> = buildList {
                add(BuildCheck())
                add(SignatureCheck())
                add(InstallerCheck())
                add(DebuggerCheck())
                add(HookCheck())
                add(RootCheck())
                add(EmulatorCheck())
                add(ApkIntegrityCheck(baselineStore))
                add(StorageCheck { keystoreUsable })
                add(
                    PlayIntegrityCheck(
                        context = context,
                        cloudProjectNumber = config.playIntegrityCloudProject,
                        gateway = resolvedGateway,
                    ),
                )
            }

            val engine = SecurityEngine(
                reader = AndroidEnvironmentReader(
                    context = context,
                    expectedSigningSha256 = config.expectedSigningSha256,
                    playIntegrityConfigured = config.playIntegrityCloudProject > 0L,
                ),
                checks = checks,
                config = SecurityPolicyConfig(strict = config.strict),
                log = log,
                engineVersion = SecurityEngine.ENGINE_VERSION,
            )

            return SecuritySuite(
                engine = engine,
                log = log,
                storage = storage,
                baselineStore = baselineStore,
                sealer = sealer,
                keystoreUsable = keystoreUsable,
            )
        }
    }
}
