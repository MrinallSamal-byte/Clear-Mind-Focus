package com.regain.clone.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Offline secret hashing using PBKDF2WithHmacSHA256 (120,000 iterations, 16-byte random salt)
 * with constant-time comparison. Backward-compatible with legacy salted SHA-256 hashes.
 * Plaintext secrets are never persisted to SharedPreferences or Room.
 */
object PinSecurity {
    private val random = SecureRandom()
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val DEFAULT_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val PREFIX = "pbkdf2"

    fun hashSecret(raw: String): String {
        val clean = raw.trim()
        require(clean.isNotEmpty()) { "Secret cannot be empty" }
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val derived = computePbkdf2(salt, clean, DEFAULT_ITERATIONS)
        return "$PREFIX:$DEFAULT_ITERATIONS:${salt.toHex()}:${derived.toHex()}"
    }

    fun verifySecret(raw: String, stored: String): Boolean {
        val clean = raw.trim()
        if (clean.isEmpty() || stored.isBlank()) return false
        val parts = stored.split(":")
        return when {
            parts.size == 4 && parts[0] == PREFIX -> {
                val iterations = parts[1].toIntOrNull() ?: return false
                if (iterations !in 10_000..1_000_000) return false
                val salt = parts[2].hexToBytesOrNull() ?: return false
                val expected = parts[3].hexToBytesOrNull() ?: return false
                val actual = computePbkdf2(salt, clean, iterations)
                MessageDigest.isEqual(expected, actual)
            }
            parts.size == 2 -> {
                // Legacy salted SHA-256 format compatibility
                val salt = parts[0].hexToBytesOrNull() ?: return false
                val expected = parts[1].hexToBytesOrNull() ?: return false
                val actual = computeSha256(salt, clean)
                MessageDigest.isEqual(expected, actual)
            }
            else -> false
        }
    }

    private fun computePbkdf2(salt: ByteArray, text: String, iterations: Int): ByteArray {
        val spec = PBEKeySpec(text.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun computeSha256(salt: ByteArray, text: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(text.toByteArray(Charsets.UTF_8))
        return md.digest()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(Locale.ROOT, it) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (isEmpty() || length % 2 != 0) return null
        return runCatching {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}
