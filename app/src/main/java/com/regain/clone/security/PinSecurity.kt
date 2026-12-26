package com.regain.clone.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

/**
 * Offline salted SHA-256 secret hashing for Partner PINs and Physical NFC/QR keys.
 * Plaintext secrets are never persisted to SharedPreferences or Room.
 */
object PinSecurity {
    private val random = SecureRandom()

    fun hashSecret(raw: String): String {
        val clean = raw.trim()
        require(clean.isNotEmpty()) { "Secret cannot be empty" }
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val digest = computeSha256(salt, clean)
        return "${salt.toHex()}:${digest.toHex()}"
    }

    fun verifySecret(raw: String, stored: String): Boolean {
        val clean = raw.trim()
        if (clean.isEmpty() || !stored.contains(":")) return false
        val parts = stored.split(":", limit = 2)
        if (parts.size != 2) return false
        val salt = parts[0].hexToBytesOrNull() ?: return false
        val expected = parts[1].hexToBytesOrNull() ?: return false
        val actual = computeSha256(salt, clean)
        return MessageDigest.isEqual(expected, actual)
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
