package com.momento.app.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Stores and checks the app-lock PIN with PBKDF2-HMAC-SHA256 and a random salt.
 * The stored form is `pbkdf2_sha256$<iterations>$<salt>$<hash>`, all base64 except
 * the iteration count, so the cost can be raised later without breaking old PINs.
 */
object PinHasher {

    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 8
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private const val PREFIX = "pbkdf2_sha256"
    private const val MAX_ITERATIONS = 2_000_000

    fun isValidPin(pin: String): Boolean =
        pin.length in MIN_LENGTH..MAX_LENGTH && pin.all { it in '0'..'9' }

    fun hash(pin: String, salt: ByteArray = randomSalt()): String {
        val digest = derive(pin, salt, ITERATIONS)
        val encoder = Base64.getEncoder()
        return listOf(PREFIX, ITERATIONS.toString(), encoder.encodeToString(salt), encoder.encodeToString(digest))
            .joinToString("$")
    }

    /** True only when [pin] matches [stored]. Unknown or malformed stored values never match. */
    fun verify(pin: String, stored: String?): Boolean {
        if (stored.isNullOrEmpty()) return false
        val parts = stored.split("$")
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        if (iterations !in 1..MAX_ITERATIONS) return false
        return try {
            val decoder = Base64.getDecoder()
            val salt = decoder.decode(parts[2])
            val expected = decoder.decode(parts[3])
            val actual = derive(pin, salt, iterations)
            MessageDigest.isEqual(expected, actual)
        } catch (e: IllegalArgumentException) {
            false
        }
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun randomSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
}
