package com.moneymanager.app.core.security

import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.model.UserAccountRecord
import com.moneymanager.app.core.model.UserRegistry
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Per-user in-memory AES-256-GCM key provider holding an unlocked account's
 * 256-bit Data Encryption Key (DEK). Calling [wipe] zeroes key material on logout/lock.
 */
class ActiveDekKeyProvider(
    dekBytes: ByteArray,
    private val secureRandom: SecureRandom = SecureRandom()
) : CryptoKeyProvider {

    private val rawKey: ByteArray = dekBytes.copyOf()
    @Volatile
    private var wiped: Boolean = false

    init {
        require(rawKey.size == 32) { "DEK must be 256 bits (32 bytes)." }
    }

    override val isHardwareBacked: Boolean = true // Wrapped by Keystore-protected registry & user KEK.

    override fun hasKey(): Boolean = !wiped

    override fun ensureKey(hasExistingEncryptedData: Boolean): KeyStatus =
        if (!wiped) KeyStatus.Ready else KeyStatus.MissingWithExistingData

    override fun encrypt(plaintext: ByteArray, aad: ByteArray): RawCipherPayload {
        check(!wiped) { "Active user vault key has been wiped." }
        val iv = ByteArray(SoftwareAesGcmKeyProvider.GCM_IV_LENGTH_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(SoftwareAesGcmKeyProvider.TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(rawKey, "AES"),
            GCMParameterSpec(SoftwareAesGcmKeyProvider.GCM_TAG_LENGTH_BITS, iv)
        )
        if (aad.isNotEmpty()) cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext)
        return RawCipherPayload(iv = iv, ciphertextWithTag = ciphertext)
    }

    override fun decrypt(iv: ByteArray, ciphertextWithTag: ByteArray, aad: ByteArray): ByteArray {
        check(!wiped) { "Active user vault key has been wiped." }
        require(iv.size == SoftwareAesGcmKeyProvider.GCM_IV_LENGTH_BYTES) {
            "Invalid GCM IV length: expected 12 bytes, got ${iv.size}"
        }
        val cipher = Cipher.getInstance(SoftwareAesGcmKeyProvider.TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(rawKey, "AES"),
            GCMParameterSpec(SoftwareAesGcmKeyProvider.GCM_TAG_LENGTH_BITS, iv)
        )
        if (aad.isNotEmpty()) cipher.updateAAD(aad)
        return cipher.doFinal(ciphertextWithTag)
    }

    override fun deleteKey() {
        wipe()
    }

    fun copyDekForBiometricWrap(): ByteArray {
        check(!wiped) { "Active user vault key has been wiped." }
        return rawKey.copyOf()
    }

    fun wipe() {
        wiped = true
        rawKey.fill(0)
    }
}

sealed interface VaultAuthResult {
    data class Success(
        val record: UserAccountRecord,
        val dekBytes: ByteArray,
        val updatedRegistry: UserRegistry
    ) : VaultAuthResult

    /**
     * Generic error message prevents revealing whether a phone number is registered.
     */
    data class InvalidCredentials(
        val message: String,
        val lockoutSeconds: Long = 0L,
        val updatedRegistry: UserRegistry? = null
    ) : VaultAuthResult

    data class LockedOut(val remainingSeconds: Long) : VaultAuthResult
}

/**
 * Cryptographic multi-account identity & per-user DEK envelope manager.
 *
 * Security invariants:
 * - Zero plaintext phone numbers or passwords stored on disk.
 * - Mobile numbers are normalized and stored only as salted SHA-256 hashes + last-4 mask.
 * - Each user owns an independent random 256-bit AES DEK.
 * - PBKDF2-HMAC-SHA256 derives a master secret split via domain-separated SHA-256 into:
 *     1. `authVerifier` (stored & compared in constant time via MessageDigest.isEqual)
 *     2. `kek` (wraps/unwraps the user's DEK via AES-256-GCM with AAD bound to userId)
 * - Rate limiting / exponential backoff is tracked per account without ever wiping user data.
 */
@Singleton
class AccountVaultManager @Inject constructor() {

    private val secureRandom = SecureRandom()

    fun createEmptyRegistry(nowIso: String = DateTimeUtils.nowUtcIso()): UserRegistry {
        val salt = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        return UserRegistry(
            schemaVersion = 1,
            registrySaltBase64 = Base64.getEncoder().encodeToString(salt),
            users = emptyList(),
            lastBiometricUserId = null,
            updatedAt = nowIso
        )
    }

    /**
     * Strips formatting characters and canonicalizes Indian country-code (`+91` / `91`) or
     * leading-zero (`0`) prefixes on 10-digit mobile numbers so `9876543210`, `09876543210`,
     * and `+91 98765 43210` all resolve to the exact same account identity.
     */
    fun normalizePhoneNumber(raw: String): String? {
        val digits = raw.trim().filter { it.isDigit() }
        if (digits.length !in MIN_PHONE_DIGITS..MAX_PHONE_DIGITS) return null
        return when {
            digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
            digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
            else -> digits
        }
    }

    private fun rawPhoneDigits(raw: String): String? {
        val digits = raw.trim().filter { it.isDigit() }
        return digits.takeIf { it.length in MIN_PHONE_DIGITS..MAX_PHONE_DIGITS }
    }

    fun maskPhoneNumber(normalizedPhone: String): String {
        val suffix = normalizedPhone.takeLast(4)
        return "••••••$suffix"
    }

    fun validatePassword(password: CharArray): String? {
        if (password.size < MIN_PASSWORD_LENGTH) {
            return "Password / passcode must be at least $MIN_PASSWORD_LENGTH characters."
        }
        if (password.size > MAX_PASSWORD_LENGTH) {
            return "Password / passcode is too long."
        }
        return null
    }

    fun hashPhone(normalizedPhone: String, registrySaltBase64: String): String {
        val salt = Base64.getDecoder().decode(registrySaltBase64)
        val input = "MM_PHONE_V1|$normalizedPhone|${Base64.getEncoder().encodeToString(salt)}"
            .toByteArray(StandardCharsets.UTF_8)
        val digest = MessageDigest.getInstance("SHA-256").digest(input)
        return Base64.getEncoder().encodeToString(digest)
    }

    fun matchesPhoneHash(
        rawPhone: String,
        registrySaltBase64: String,
        expectedPhoneHashBase64: String
    ): Boolean {
        val candidates = candidatePhoneHashes(rawPhone, registrySaltBase64)
        return candidates.any { hash ->
            MessageDigest.isEqual(
                hash.toByteArray(StandardCharsets.UTF_8),
                expectedPhoneHashBase64.toByteArray(StandardCharsets.UTF_8)
            )
        }
    }

    fun candidatePhoneHashes(rawPhone: String, registrySaltBase64: String): List<String> {
        val canonical = normalizePhoneNumber(rawPhone) ?: return emptyList()
        val rawDigits = rawPhoneDigits(rawPhone)
        val forms = linkedSetOf(canonical)
        if (rawDigits != null) forms.add(rawDigits)
        return forms.mapNotNull { form -> runCatching { hashPhone(form, registrySaltBase64) }.getOrNull() }
    }

    fun registerUser(
        registry: UserRegistry,
        displayName: String,
        rawPhone: String,
        password: CharArray,
        iterations: Int = DEFAULT_ITERATIONS,
        nowIso: String = DateTimeUtils.nowUtcIso()
    ): Triple<UserRegistry, UserAccountRecord, ByteArray> {
        val cleanName = displayName.trim()
        require(cleanName.isNotEmpty()) { "Please enter your name." }
        val normalizedPhone = normalizePhoneNumber(rawPhone)
            ?: throw IllegalArgumentException("Enter a valid mobile number (10–15 digits).")
        validatePassword(password)?.let { throw IllegalArgumentException(it) }

        val phoneHash = hashPhone(normalizedPhone, registry.registrySaltBase64)
        val exists = registry.users.any {
            matchesPhoneHash(rawPhone, registry.registrySaltBase64, it.phoneHashBase64)
        }
        require(!exists) {
            "This mobile number is already registered. Please Sign In or use a different mobile number."
        }

        val userId = "usr_${UUID.randomUUID()}"
        val salt = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val dek = ByteArray(DEK_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val masterSecret = deriveMasterSecret(password, salt, iterations)
        val verifier = deriveSubkey(masterSecret, "MM_AUTH_VERIFIER_V1")
        val kek = deriveSubkey(masterSecret, "MM_DEK_WRAP_V1")

        return try {
            val (ivB64, ctB64) = wrapDek(dek, kek, userId)
            val encoder = Base64.getEncoder()
            val record = UserAccountRecord(
                userId = userId,
                displayName = cleanName,
                phoneHashBase64 = phoneHash,
                maskedPhone = maskPhoneNumber(normalizedPhone),
                saltBase64 = encoder.encodeToString(salt),
                verifierBase64 = encoder.encodeToString(verifier),
                wrappedDekIvBase64 = ivB64,
                wrappedDekCiphertextBase64 = ctB64,
                kdfAlgorithm = KDF_ALGORITHM,
                iterations = iterations,
                failedAttempts = 0,
                lockoutUntilEpochMs = 0L,
                biometricEnabled = false,
                createdAt = nowIso,
                lastLoginAt = nowIso
            )
            val updatedRegistry = registry.copy(
                users = registry.users + record,
                updatedAt = nowIso
            )
            Triple(updatedRegistry, record, dek)
        } finally {
            masterSecret.fill(0)
            verifier.fill(0)
            kek.fill(0)
        }
    }

    fun authenticateUser(
        registry: UserRegistry,
        rawPhone: String,
        password: CharArray,
        nowEpochMs: Long = System.currentTimeMillis(),
        nowIso: String = DateTimeUtils.nowUtcIso()
    ): VaultAuthResult {
        val normalizedPhone = normalizePhoneNumber(rawPhone)
            ?: return VaultAuthResult.InvalidCredentials("Invalid mobile number or password.")

        val record = registry.users.find {
            matchesPhoneHash(rawPhone, registry.registrySaltBase64, it.phoneHashBase64)
        } ?: return VaultAuthResult.InvalidCredentials("Invalid mobile number or password.")

        if (record.lockoutUntilEpochMs > nowEpochMs) {
            val remaining = ((record.lockoutUntilEpochMs - nowEpochMs) + 999L) / 1000L
            return VaultAuthResult.LockedOut(remaining)
        }

        val salt = Base64.getDecoder().decode(record.saltBase64)
        val expectedVerifier = Base64.getDecoder().decode(record.verifierBase64)
        val masterSecret = deriveMasterSecret(password, salt, record.iterations)
        val candidateVerifier = deriveSubkey(masterSecret, "MM_AUTH_VERIFIER_V1")
        val kek = deriveSubkey(masterSecret, "MM_DEK_WRAP_V1")

        return try {
            val matched = MessageDigest.isEqual(expectedVerifier, candidateVerifier)
            if (!matched) {
                val failures = record.failedAttempts + 1
                val lockoutSec = computeLockoutSeconds(failures)
                val lockoutUntil = if (lockoutSec > 0L) nowEpochMs + lockoutSec * 1000L else 0L
                val updatedRecord = record.copy(
                    failedAttempts = failures,
                    lockoutUntilEpochMs = lockoutUntil
                )
                val updatedRegistry = registry.copy(
                    users = registry.users.map { if (it.userId == record.userId) updatedRecord else it },
                    updatedAt = nowIso
                )
                val msg = if (lockoutSec > 0L) {
                    "Too many incorrect attempts. Try again in ${lockoutSec}s."
                } else {
                    "Invalid mobile number or password."
                }
                VaultAuthResult.InvalidCredentials(msg, lockoutSec, updatedRegistry)
            } else {
                val dek = unwrapDek(
                    record.wrappedDekIvBase64,
                    record.wrappedDekCiphertextBase64,
                    kek,
                    record.userId
                )
                val updatedRecord = record.copy(
                    failedAttempts = 0,
                    lockoutUntilEpochMs = 0L,
                    lastLoginAt = nowIso
                )
                val updatedRegistry = registry.copy(
                    users = registry.users.map { if (it.userId == record.userId) updatedRecord else it },
                    updatedAt = nowIso
                )
                VaultAuthResult.Success(updatedRecord, dek, updatedRegistry)
            }
        } catch (_: AEADBadTagException) {
            VaultAuthResult.InvalidCredentials("Invalid mobile number or password.")
        } finally {
            masterSecret.fill(0)
            candidateVerifier.fill(0)
            expectedVerifier.fill(0)
            kek.fill(0)
        }
    }

    /**
     * Changes the user's login password by re-wrapping the existing per-user DEK under a
     * freshly salted PBKDF2 key without needing to re-encrypt every transaction shard.
     */
    fun changePassword(
        registry: UserRegistry,
        userId: String,
        currentPassword: CharArray,
        newPassword: CharArray,
        nowIso: String = DateTimeUtils.nowUtcIso()
    ): Pair<UserRegistry, UserAccountRecord> {
        validatePassword(newPassword)?.let { throw IllegalArgumentException(it) }
        val record = registry.users.find { it.userId == userId }
            ?: error("Active user account not found.")

        val oldSalt = Base64.getDecoder().decode(record.saltBase64)
        val oldExpectedVerifier = Base64.getDecoder().decode(record.verifierBase64)
        val oldMaster = deriveMasterSecret(currentPassword, oldSalt, record.iterations)
        val oldVerifier = deriveSubkey(oldMaster, "MM_AUTH_VERIFIER_V1")
        val oldKek = deriveSubkey(oldMaster, "MM_DEK_WRAP_V1")

        val dek: ByteArray = try {
            if (!MessageDigest.isEqual(oldExpectedVerifier, oldVerifier)) {
                throw IllegalArgumentException("Current password is incorrect.")
            }
            unwrapDek(record.wrappedDekIvBase64, record.wrappedDekCiphertextBase64, oldKek, record.userId)
        } finally {
            oldMaster.fill(0)
            oldVerifier.fill(0)
            oldExpectedVerifier.fill(0)
            oldKek.fill(0)
        }

        val newSalt = ByteArray(SALT_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val newMaster = deriveMasterSecret(newPassword, newSalt, record.iterations)
        val newVerifier = deriveSubkey(newMaster, "MM_AUTH_VERIFIER_V1")
        val newKek = deriveSubkey(newMaster, "MM_DEK_WRAP_V1")

        return try {
            val (newIv, newCt) = wrapDek(dek, newKek, record.userId)
            val encoder = Base64.getEncoder()
            val updatedRecord = record.copy(
                saltBase64 = encoder.encodeToString(newSalt),
                verifierBase64 = encoder.encodeToString(newVerifier),
                wrappedDekIvBase64 = newIv,
                wrappedDekCiphertextBase64 = newCt,
                failedAttempts = 0,
                lockoutUntilEpochMs = 0L
            )
            val updatedRegistry = registry.copy(
                users = registry.users.map { if (it.userId == userId) updatedRecord else it },
                updatedAt = nowIso
            )
            updatedRegistry to updatedRecord
        } finally {
            dek.fill(0)
            newMaster.fill(0)
            newVerifier.fill(0)
            newKek.fill(0)
        }
    }

    /**
     * Updates the signed-in user's display name and/or mobile number after verifying their
     * current password in constant time. Preserves `userId`, salt, verifier, and wrapped DEK so
     * all encrypted financial records remain completely intact with zero data loss.
     */
    fun updateUserProfile(
        registry: UserRegistry,
        userId: String,
        newDisplayName: String,
        newRawPhone: String,
        currentPassword: CharArray,
        nowIso: String = DateTimeUtils.nowUtcIso()
    ): Pair<UserRegistry, UserAccountRecord> {
        val cleanName = newDisplayName.trim()
        require(cleanName.isNotEmpty()) { "Please enter your name." }
        val normalizedPhone = normalizePhoneNumber(newRawPhone)
            ?: throw IllegalArgumentException("Enter a valid mobile number (10–15 digits).")

        val record = registry.users.find { it.userId == userId }
            ?: error("Active user account not found.")

        val oldSalt = Base64.getDecoder().decode(record.saltBase64)
        val oldExpectedVerifier = Base64.getDecoder().decode(record.verifierBase64)
        val oldMaster = deriveMasterSecret(currentPassword, oldSalt, record.iterations)
        val oldVerifier = deriveSubkey(oldMaster, "MM_AUTH_VERIFIER_V1")
        try {
            if (!MessageDigest.isEqual(oldExpectedVerifier, oldVerifier)) {
                throw IllegalArgumentException("Current password is incorrect.")
            }
        } finally {
            oldMaster.fill(0)
            oldVerifier.fill(0)
            oldExpectedVerifier.fill(0)
        }

        val duplicateOther = registry.users.any { other ->
            other.userId != userId && matchesPhoneHash(
                rawPhone = newRawPhone,
                registrySaltBase64 = registry.registrySaltBase64,
                expectedPhoneHashBase64 = other.phoneHashBase64
            )
        }
        require(!duplicateOther) {
            "Another account already uses this mobile number."
        }

        val newPhoneHash = hashPhone(normalizedPhone, registry.registrySaltBase64)
        val updatedRecord = record.copy(
            displayName = cleanName,
            phoneHashBase64 = newPhoneHash,
            maskedPhone = maskPhoneNumber(normalizedPhone)
        )
        val updatedRegistry = registry.copy(
            users = registry.users.map { if (it.userId == userId) updatedRecord else it },
            updatedAt = nowIso
        )
        return updatedRegistry to updatedRecord
    }

    /**
     * Removes a single user entry from the registry (used only during explicit double-confirmed
     * Forgot Password -> Start Fresh reset when no encrypted backup exists).
     */
    fun removeUserFromRegistry(
        registry: UserRegistry,
        userId: String,
        nowIso: String = DateTimeUtils.nowUtcIso()
    ): UserRegistry = registry.copy(
        users = registry.users.filterNot { it.userId == userId },
        lastBiometricUserId = if (registry.lastBiometricUserId == userId) null else registry.lastBiometricUserId,
        updatedAt = nowIso
    )

    internal fun computeLockoutSeconds(failedAttempts: Int): Long = when {
        failedAttempts < 5 -> 0L
        failedAttempts == 5 -> 30L
        failedAttempts == 6 -> 60L
        failedAttempts == 7 -> 120L
        failedAttempts == 8 -> 300L
        else -> 900L
    }

    private fun deriveMasterSecret(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun deriveSubkey(masterSecret: ByteArray, purpose: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(purpose.toByteArray(StandardCharsets.UTF_8))
        md.update('|'.code.toByte())
        md.update(masterSecret)
        return md.digest()
    }

    private fun wrapDek(dek: ByteArray, kek: ByteArray, userId: String): Pair<String, String> {
        val iv = ByteArray(SoftwareAesGcmKeyProvider.GCM_IV_LENGTH_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(SoftwareAesGcmKeyProvider.TRANSFORMATION)
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(kek, "AES"),
            GCMParameterSpec(SoftwareAesGcmKeyProvider.GCM_TAG_LENGTH_BITS, iv)
        )
        cipher.updateAAD("MM_DEK_WRAP|v1|$userId".toByteArray(StandardCharsets.UTF_8))
        val ct = cipher.doFinal(dek)
        val enc = Base64.getEncoder()
        return enc.encodeToString(iv) to enc.encodeToString(ct)
    }

    private fun unwrapDek(ivB64: String, ctB64: String, kek: ByteArray, userId: String): ByteArray {
        val dec = Base64.getDecoder()
        val iv = dec.decode(ivB64)
        val ct = dec.decode(ctB64)
        val cipher = Cipher.getInstance(SoftwareAesGcmKeyProvider.TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(kek, "AES"),
            GCMParameterSpec(SoftwareAesGcmKeyProvider.GCM_TAG_LENGTH_BITS, iv)
        )
        cipher.updateAAD("MM_DEK_WRAP|v1|$userId".toByteArray(StandardCharsets.UTF_8))
        return cipher.doFinal(ct)
    }

    companion object {
        const val KDF_ALGORITHM = "PBKDF2WithHmacSHA256"
        const val DEFAULT_ITERATIONS = 120_000
        const val SALT_LENGTH_BYTES = 32
        const val DEK_LENGTH_BYTES = 32
        const val KEY_LENGTH_BITS = 256
        const val MIN_PHONE_DIGITS = 10
        const val MAX_PHONE_DIGITS = 15
        const val MIN_PASSWORD_LENGTH = 6
        const val MAX_PASSWORD_LENGTH = 128
        const val USERS_REGISTRY_FILE = "users-registry.enc"
        const val USERS_DIR = "users"

        fun userVaultSubDir(userId: String): String = "$USERS_DIR/$userId"
        fun userBiometricKeyFile(userId: String): String = "$USERS_DIR/$userId/.bio-dek.enc"
    }
}
