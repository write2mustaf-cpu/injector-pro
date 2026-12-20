package com.haqinpro.engine.sign

import java.io.ByteArrayInputStream
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.Date
import java.util.concurrent.TimeUnit

/**
 * Creates a self-signed X.509 v3 certificate for the signing key.
 *
 * The whole chain is JCA + hand written DER: no BouncyCastle, no network, works on
 * every Android version down to API 24.
 */
object SelfSignedCertificate {

    fun generateKeyPair(keySize: Int = 2048): KeyPair {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(keySize)
        return generator.generateKeyPair()
    }

    fun create(
        keyPair: KeyPair,
        commonName: String = "Haqin Pro",
        organization: String = "Haqin Pro",
        validityDays: Int = 10_000,
    ): X509Certificate {
        val publicKey = keyPair.public as RSAPublicKey
        val now = Date()
        val notAfter = Date(now.time + TimeUnit.DAYS.toMillis(validityDays.toLong()))

        val signatureAlgorithm = Der.sequence(
            Der.oid("1.2.840.113549.1.1.11"),
            Der.nullValue(),
        )
        val name = Der.sequence(
            Der.set(
                Der.sequence(
                    Der.oid("2.5.4.3"),
                    Der.utf8String(commonName),
                )
            ),
            Der.set(
                Der.sequence(
                    Der.oid("2.5.4.10"),
                    Der.utf8String(organization),
                )
            ),
        )
        val serial = BigInteger(64, java.security.SecureRandom()).abs().add(BigInteger.ONE)
        val validity = Der.sequence(Der.utcTime(now), Der.utcTime(notAfter))
        val subjectPublicKeyInfo = Der.sequence(
            Der.sequence(Der.oid("1.2.840.113549.1.1.1"), Der.nullValue()),
            Der.bitString(rsaPublicKey(publicKey)),
        )
        val tbs = Der.sequence(
            Der.tagged(0, Der.integer(BigInteger.valueOf(2))),
            Der.integer(serial),
            signatureAlgorithm,
            name,
            validity,
            name,
            subjectPublicKeyInfo,
        )
        val signature = Signature.getInstance("SHA256withRSA")
        signature.initSign(keyPair.private)
        signature.update(tbs)
        val signed = signature.sign()

        val certificate = Der.sequence(
            tbs,
            signatureAlgorithm,
            Der.bitString(signed),
        )
        val factory = CertificateFactory.getInstance("X.509")
        return factory.generateCertificate(ByteArrayInputStream(certificate)) as X509Certificate
    }

    private fun rsaPublicKey(key: RSAPublicKey): ByteArray =
        Der.sequence(Der.integer(key.modulus), Der.integer(key.publicExponent))

    private object Der {

        fun sequence(vararg items: ByteArray): ByteArray = tag(0x30, concat(items))

        fun set(vararg items: ByteArray): ByteArray = tag(0x31, concat(items))

        fun integer(value: BigInteger): ByteArray = tag(0x02, value.toByteArray())

        fun nullValue(): ByteArray = byteArrayOf(0x05, 0x00)

        fun utf8String(value: String): ByteArray = tag(0x0C, value.toByteArray(Charsets.UTF_8))

        fun bitString(value: ByteArray): ByteArray {
            val content = ByteArray(value.size + 1)
            content[0] = 0
            System.arraycopy(value, 0, content, 1, value.size)
            return tag(0x03, content)
        }

        fun utcTime(date: Date): ByteArray {
            val format = java.text.SimpleDateFormat("yyMMddHHmmss'Z'", java.util.Locale.US)
            format.timeZone = java.util.TimeZone.getTimeZone("UTC")
            return tag(0x17, format.format(date).toByteArray(Charsets.US_ASCII))
        }

        fun tagged(tagNumber: Int, content: ByteArray): ByteArray =
            tag(0xA0 or tagNumber, content)

        fun oid(value: String): ByteArray {
            val parts = value.split('.').map { it.toLong() }
            val body = java.io.ByteArrayOutputStream()
            body.write((parts[0] * 40 + parts[1]).toInt())
            for (index in 2 until parts.size) {
                body.write(base128(parts[index]))
            }
            return tag(0x06, body.toByteArray())
        }

        private fun base128(value: Long): ByteArray {
            if (value == 0L) return byteArrayOf(0)
            val stack = ArrayDeque<Int>()
            var remaining = value
            while (remaining > 0) {
                stack.addFirst((remaining and 0x7F).toInt())
                remaining = remaining ushr 7
            }
            val out = ByteArray(stack.size)
            for (i in out.indices) {
                val last = i == out.size - 1
                out[i] = (stack[i] or if (last) 0 else 0x80).toByte()
            }
            return out
        }

        private fun concat(items: Array<out ByteArray>): ByteArray {
            val total = items.sumOf { it.size }
            val out = ByteArray(total)
            var offset = 0
            for (item in items) {
                System.arraycopy(item, 0, out, offset, item.size)
                offset += item.size
            }
            return out
        }

        private fun tag(tag: Int, content: ByteArray): ByteArray {
            val header = java.io.ByteArrayOutputStream()
            header.write(tag)
            val length = content.size
            when {
                length < 0x80 -> header.write(length)
                length < 0x100 -> {
                    header.write(0x81)
                    header.write(length)
                }
                length < 0x10000 -> {
                    header.write(0x82)
                    header.write((length ushr 8) and 0xFF)
                    header.write(length and 0xFF)
                }
                else -> {
                    header.write(0x83)
                    header.write((length ushr 16) and 0xFF)
                    header.write((length ushr 8) and 0xFF)
                    header.write(length and 0xFF)
                }
            }
            return header.toByteArray() + content
        }
    }
}
