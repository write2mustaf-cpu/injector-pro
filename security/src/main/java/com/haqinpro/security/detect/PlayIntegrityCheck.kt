package com.haqinpro.security.detect

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.IntegrityTokenRequest
import com.haqinpro.security.model.Finding
import com.haqinpro.security.model.SecurityEnvironment
import com.haqinpro.security.model.SecurityLayer
import com.haqinpro.security.model.ThreatId
import com.haqinpro.security.net.AttestationGateway
import com.haqinpro.security.net.AttestationReason
import com.haqinpro.security.net.AttestationRequest
import com.haqinpro.security.net.AttestationResult
import com.haqinpro.security.net.AttestationVerdict
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Google Play Integrity. Two outcomes are possible and they are reported differently:
 *
 * - with a cloud project number, a token is requested; without a configured backend the token
 *   itself is proof that Google Play services answered, and it is reported as such;
 * - without a project number, or on a device without Play services, the layer reports
 *   "unavailable" — never a pass.
 */
class PlayIntegrityCheck(
    private val context: Context,
    private val cloudProjectNumber: Long,
    private val gateway: AttestationGateway? = null,
    private val now: () -> Long = System::currentTimeMillis,
    private val nonceFactory: () -> String = { newNonce() },
) : SecurityCheck {
    override val layer = SecurityLayer.PLAY_INTEGRITY

    override suspend fun inspect(environment: SecurityEnvironment): List<Finding> =
        withContext(Dispatchers.IO) {
            if (cloudProjectNumber <= 0L) {
                return@withContext listOf(
                    Finding(ThreatId.PLAY_INTEGRITY_UNAVAILABLE, evidence = "no-project-number"),
                )
            }
            // A server-issued nonce makes a token single-use; without a backend that issues one the
            // local nonce still binds the token to this attempt.
            val nonce = gateway?.challenge() ?: nonceFactory()
            val request = IntegrityTokenRequest.builder()
                .setNonce(nonce)
                .setCloudProjectNumber(cloudProjectNumber)
                .build()
            val token = runCatching {
                IntegrityManagerFactory.create(context).requestIntegrityToken(request).await().token()
            }.getOrElse { error ->
                val reason = error.message?.take(48) ?: error.javaClass.simpleName
                return@withContext listOf(
                    Finding(ThreatId.PLAY_INTEGRITY_UNAVAILABLE, evidence = reason),
                )
            }
            val result = gateway?.verify(
                AttestationRequest(
                    token = token,
                    nonce = nonce,
                    packageName = environment.packageName,
                    versionCode = environment.versionCode,
                    requestedAt = now(),
                ),
            ) ?: AttestationResult.unknown("no-gateway")
            when (result.verdict) {
                AttestationVerdict.PASS -> listOf(Finding(ThreatId.PLAY_INTEGRITY_PASSED, evidence = "server-verdict"))
                AttestationVerdict.FAIL -> listOf(
                    Finding(ThreatId.PLAY_INTEGRITY_FAILED, evidence = AttestationReason.describe(result.reason)),
                )
                AttestationVerdict.UNKNOWN -> listOf(
                    Finding(ThreatId.PLAY_INTEGRITY_TOKEN, evidence = result.reason ?: "token-only"),
                )
            }
        }

    private companion object {
        fun newNonce(): String {
            val bytes = ByteArray(24)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}

/** Bridges the Play services Task into a coroutine without blocking a thread. */
internal suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { value -> if (continuation.isActive) continuation.resume(value) }
    addOnFailureListener { error -> if (continuation.isActive) continuation.resumeWithException(error) }
    addOnCanceledListener { continuation.cancel() }
}
