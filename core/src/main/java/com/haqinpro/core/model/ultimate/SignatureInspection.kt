package com.haqinpro.core.model.ultimate

/** Result of reading the signing block of one package. */
data class SignatureInspection(
    val path: String,
    val signed: Boolean,
    val v1: Boolean,
    val v2: Boolean,
    val v3: Boolean,
    val certificates: List<CertificateInfo>,
    val problems: List<String>,
) {
    val primary: CertificateInfo? get() = certificates.firstOrNull()

    fun sameSignerAs(other: SignatureInspection): Boolean {
        val a = primary?.sha256 ?: return false
        val b = other.primary?.sha256 ?: return false
        return a.equals(b, ignoreCase = true)
    }
}
