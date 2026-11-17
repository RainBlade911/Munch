package com.example.munch.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Storage format supports future increases to the work factor without data loss. */
data class PasswordDigest(val hash: String, val salt: String, val iterations: Int)

/** Domain-facing seam for deterministic/test hashers; no Room/Android dependency. */
interface PasswordHasher {
    fun hash(password: String): PasswordDigest
    fun verify(password: String, stored: PasswordDigest): Boolean
}

/** OWASP PBKDF2-HMAC-SHA256 with per-user 128-bit salt and constant-time comparison. */
class Pbkdf2PasswordHasher : PasswordHasher {
    override fun hash(password: String): PasswordDigest {
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val digest = derive(password, salt, ITERATIONS)
        return PasswordDigest(
            digest.toHex(),
            salt.toHex(),
            ITERATIONS
        )
    }

    override fun verify(password: String, stored: PasswordDigest): Boolean {
        val salt = stored.salt.hexToBytes()
        val expected = stored.hash.hexToBytes()
        val actual = derive(password, salt, stored.iterations)
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val chars = password.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    private fun ByteArray.toHex(): String = joinToString(separator = "") { byte ->
        "%02x".format(byte.toInt() and 0xff)
    }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0) { "Invalid digest length" }
        return ByteArray(length / 2) { offset ->
            substring(offset * 2, offset * 2 + 2).toInt(16).toByte()
        }
    }

    companion object {
        const val ITERATIONS = 600_000
        private const val SALT_BYTES = 16
        private const val KEY_BITS = 256
    }
}
