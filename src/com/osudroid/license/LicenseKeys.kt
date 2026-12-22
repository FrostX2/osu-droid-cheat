package com.osudroid.license

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

/** Helpers for the permanent device ID and client-generated 30-day license token. */
object LicenseKeys {
    private const val DEVICE_PREFIX = "ARC"
    private const val DEVICE_CHARS = 16
    private const val KEY_CHARS = 24
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private val random = SecureRandom()

    const val LICENSE_DURATION_MILLIS = 30L * 24L * 60L * 60L * 1000L

    data class Result(
        val valid: Boolean,
        val expiryDay: Int,
        val reason: String?
    )

    /** Normalize an ARC device ID or raw 16-character payload. */
    @JvmStatic
    fun normalizeDeviceCode(deviceCode: String): String? {
        var compact = deviceCode.trim().uppercase(Locale.US).replace("-", "").replace(" ", "")
        if (compact.startsWith(DEVICE_PREFIX) && compact.length in setOf(DEVICE_PREFIX.length + 12, DEVICE_PREFIX.length + DEVICE_CHARS)) {
            compact = compact.substring(DEVICE_PREFIX.length)
        }
        // Migrate the previous 12-hex-character device ID deterministically so upgrades keep
        // the same device identity while adopting the new 16-character display format.
        if (compact.length == 12 && compact.all { it in "0123456789ABCDEF" }) {
            val suffix = MessageDigest.getInstance("SHA-256")
                .digest(compact.toByteArray(Charsets.US_ASCII))
                .take(2)
                .joinToString("") { "%02X".format(Locale.US, it.toInt() and 0xFF) }
            compact += suffix
        }
        return compact.takeIf { it.length == DEVICE_CHARS && it.all { character -> character in ALPHABET } }
    }

    /** Format as ARC-XXXX-XXXX-XXXX-XXXX. */
    @JvmStatic
    fun formatDeviceCode(rawDeviceCode: String): String {
        val raw = normalizeDeviceCode(rawDeviceCode)
            ?: throw IllegalArgumentException("Invalid device ID: $rawDeviceCode")
        return "$DEVICE_PREFIX-${raw.chunked(4).joinToString("-")}"
    }

    /** Generate a persistent device ID. The caller stores this value and reuses it. */
    @JvmStatic
    fun generateDeviceCode(): String = formatDeviceCode(randomToken(DEVICE_CHARS))

    /** Generate an opaque 24-character license token as ARC-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX. */
    @JvmStatic
    fun generateKey(): String = "ARC-${randomToken(KEY_CHARS).chunked(4).joinToString("-")}"

    @JvmStatic
    fun isValidKeyFormat(key: String): Boolean {
        var compact = key.trim().uppercase(Locale.US).replace("-", "").replace(" ", "")
        if (compact.startsWith(DEVICE_PREFIX) && compact.length == DEVICE_PREFIX.length + KEY_CHARS) {
            compact = compact.substring(DEVICE_PREFIX.length)
        }
        return compact.length == KEY_CHARS && compact.all { it in ALPHABET }
    }

    /** Check local key syntax and expiration. The key itself is bound by the client-side record. */
    @JvmStatic
    fun verify(key: String, expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): Result {
        if (!isValidKeyFormat(key)) {
            return Result(false, 0, "Invalid license key format.")
        }
        if (expiresAtMillis <= nowMillis) {
            return Result(false, (expiresAtMillis / 86_400_000L).toInt(), "This license key has expired.")
        }
        return Result(true, (expiresAtMillis / 86_400_000L).toInt(), null)
    }

    private fun randomToken(length: Int): String = buildString(length) {
        repeat(length) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }
}
