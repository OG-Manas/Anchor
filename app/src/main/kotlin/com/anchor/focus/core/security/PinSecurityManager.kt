package com.anchor.focus.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic PIN hashing and verification for Strict Mode.
 * Never stores plaintext PINs; uses PBKDF2WithHmacSHA256 with a per-PIN random 16-byte salt
 * and constant-time comparison to prevent timing attacks.
 */
object PinSecurityManager {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    data class HashedPin(
        val hashBase64: String,
        val saltBase64: String
    )

    fun hashPin(pin: String): HashedPin {
        require(pin.length in 4..8 && pin.all { it.isDigit() }) {
            "PIN must be 4 to 8 digits"
        }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = deriveKey(pin.toCharArray(), salt)
        return HashedPin(
            hashBase64 = Base64.getEncoder().encodeToString(hash),
            saltBase64 = Base64.getEncoder().encodeToString(salt)
        )
    }

    fun verifyPin(pin: String, storedHashBase64: String, storedSaltBase64: String): Boolean {
        if (storedHashBase64.isBlank() || storedSaltBase64.isBlank()) return false
        return try {
            val salt = Base64.getDecoder().decode(storedSaltBase64)
            val expectedHash = Base64.getDecoder().decode(storedHashBase64)
            val actualHash = deriveKey(pin.toCharArray(), salt)
            MessageDigest.isEqual(expectedHash, actualHash)
        } catch (_: Exception) {
            false
        }
    }

    private fun deriveKey(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
