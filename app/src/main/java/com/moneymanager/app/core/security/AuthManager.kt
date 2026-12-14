package com.moneymanager.app.core.security

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.model.AuthConfig
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.inject.Inject
import javax.inject.Singleton

sealed interface PinVerifyResult {
    data object Success : PinVerifyResult
    data class InvalidPin(val remainingAttemptsBeforeDelay: Int, val lockoutSeconds: Long) : PinVerifyResult
    data class LockedOut(val remainingSeconds: Long) : PinVerifyResult
    data object PinNotConfigured : PinVerifyResult
}

/**
 * Handles local PIN verifier derivation, verification, and exponential backoff rate limiting.
 *
 * Security invariants:
 * - Never stores plaintext PIN.
 * - Uses PBKDF2WithHmacSHA256 with a 32-byte random salt and configurable high iteration count.
 * - Uses constant-time comparison (`MessageDigest.isEqual`).
 * - Applies escalating cooldown delays persisted in AuthConfig; never wipes financial data.
 */
@Singleton
class AuthManager @Inject constructor() {

    private val secureRandom = SecureRandom()

    fun createPinConfig(
        pin: CharArray,
        iterations: Int = DEFAULT_ITERATIONS,
        nowIso: String = DateTimeUtils.nowUtcIso()
    ): AuthConfig {
        require(isValidPinFormat(pin)) { "PIN must be 4 to 6 digits." }
        val salt = ByteArray(SALT_LENGTH_BYTES)
        secureRandom.nextBytes(salt)
        val derived = derivePinHash(pin, salt, iterations)
        return try {
            AuthConfig(
                isPinEnabled = true,
                pinLength = pin.size,
                saltBase64 = Base64.getEncoder().encodeToString(salt),
                verifierBase64 = Base64.getEncoder().encodeToString(derived),
                kdfAlgorithm = KDF_ALGORITHM,
                iterations = iterations,
                failedAttempts = 0,
                lockoutUntilEpochMs = 0L,
                updatedAt = nowIso
            )
        } finally {
            derived.fill(0)
        }
    }

    fun verifyPin(
        pin: CharArray,
        config: AuthConfig,
        nowEpochMs: Long = System.currentTimeMillis(),
        nowIso: String = DateTimeUtils.nowUtcIso()
    ): Pair<PinVerifyResult, AuthConfig> {
        if (!config.isPinEnabled || config.saltBase64 == null || config.verifierBase64 == null) {
            return PinVerifyResult.PinNotConfigured to config
        }
        if (config.lockoutUntilEpochMs > nowEpochMs) {
            val remaining = ((config.lockoutUntilEpochMs - nowEpochMs) + 999L) / 1000L
            return PinVerifyResult.LockedOut(remaining) to config
        }

        val salt = Base64.getDecoder().decode(config.saltBase64)
        val expected = Base64.getDecoder().decode(config.verifierBase64)
        val candidate = derivePinHash(pin, salt, config.iterations)
        val matched = try {
            MessageDigest.isEqual(expected, candidate)
        } finally {
            candidate.fill(0)
            expected.fill(0)
        }

        return if (matched) {
            val resetConfig = config.copy(
                failedAttempts = 0,
                lockoutUntilEpochMs = 0L,
                updatedAt = nowIso
            )
            PinVerifyResult.Success to resetConfig
        } else {
            val newFailures = config.failedAttempts + 1
            val lockoutSeconds = computeLockoutSeconds(newFailures)
            val lockoutUntil = if (lockoutSeconds > 0L) nowEpochMs + lockoutSeconds * 1000L else 0L
            val updatedConfig = config.copy(
                failedAttempts = newFailures,
                lockoutUntilEpochMs = lockoutUntil,
                updatedAt = nowIso
            )
            val remainingBeforeDelay = (FREE_ATTEMPTS - newFailures).coerceAtLeast(0)
            PinVerifyResult.InvalidPin(remainingBeforeDelay, lockoutSeconds) to updatedConfig
        }
    }

    fun disablePin(nowIso: String = DateTimeUtils.nowUtcIso()): AuthConfig = AuthConfig(
        isPinEnabled = false,
        updatedAt = nowIso
    )

    fun remainingLockoutSeconds(
        config: AuthConfig,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long {
        if (config.lockoutUntilEpochMs <= nowEpochMs) return 0L
        return ((config.lockoutUntilEpochMs - nowEpochMs) + 999L) / 1000L
    }

    fun isValidPinFormat(pin: CharArray): Boolean =
        pin.size in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in '0'..'9' }

    internal fun computeLockoutSeconds(failedAttempts: Int): Long = when {
        failedAttempts < 5 -> 0L
        failedAttempts == 5 -> 30L
        failedAttempts == 6 -> 60L
        failedAttempts == 7 -> 120L
        failedAttempts == 8 -> 300L
        else -> 900L
    }

    internal fun derivePinHash(pin: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        const val DEFAULT_ITERATIONS = 120_000
        const val SALT_LENGTH_BYTES = 32
        const val KEY_LENGTH_BITS = 256
        const val MIN_PIN_LENGTH = 4
        const val MAX_PIN_LENGTH = 6
        const val FREE_ATTEMPTS = 4
    }
}
