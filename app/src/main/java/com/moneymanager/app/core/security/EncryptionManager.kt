package com.moneymanager.app.core.security

import com.moneymanager.app.core.storage.CorruptedFileException
import com.moneymanager.app.core.storage.InvalidEncryptionTagException
import com.moneymanager.app.core.storage.InvalidJsonException
import com.moneymanager.app.core.storage.KeyLostException
import com.moneymanager.app.core.storage.UnsupportedFileVersionException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class EncryptedEnvelope(
    val version: Int = EncryptionManager.CURRENT_FORMAT_VERSION,
    val algorithm: String = EncryptionManager.ALGORITHM_NAME,
    val iv: String,
    val ciphertext: String
)

/**
 * Authenticated AES-256-GCM encryption manager producing versioned JSON envelopes.
 *
 * Security invariants:
 * - Unique random 12-byte IV per encryption operation.
 * - AAD binds envelope version, algorithm, and logical file path to prevent file swapping
 *   or metadata tampering.
 * - Temporary plaintext buffers are zeroed in finally blocks where practical.
 * - Never logs plaintext financial data or encryption keys.
 */
@Singleton
class EncryptionManager @Inject constructor(
    private val keyProvider: CryptoKeyProvider,
    private val json: Json
) {

    fun isHardwareBacked(): Boolean = keyProvider.isHardwareBacked

    fun hasKey(): Boolean = keyProvider.hasKey()

    fun ensureKey(hasExistingEncryptedData: Boolean): KeyStatus =
        keyProvider.ensureKey(hasExistingEncryptedData)

    fun deleteKey() = keyProvider.deleteKey()

    fun encryptData(plaintext: ByteArray, logicalPath: String): EncryptedEnvelope {
        val aad = buildAad(CURRENT_FORMAT_VERSION, ALGORITHM_NAME, logicalPath)
        val payload = keyProvider.encrypt(plaintext, aad)
        val encoder = Base64.getEncoder()
        return EncryptedEnvelope(
            version = CURRENT_FORMAT_VERSION,
            algorithm = ALGORITHM_NAME,
            iv = encoder.encodeToString(payload.iv),
            ciphertext = encoder.encodeToString(payload.ciphertextWithTag)
        )
    }

    fun encryptString(plaintext: String, logicalPath: String): String {
        val bytes = plaintext.toByteArray(StandardCharsets.UTF_8)
        return try {
            val envelope = encryptData(bytes, logicalPath)
            json.encodeToString(EncryptedEnvelope.serializer(), envelope)
        } finally {
            bytes.fill(0)
        }
    }

    fun decryptData(envelope: EncryptedEnvelope, logicalPath: String): ByteArray {
        validateEnvelopeHeader(envelope)
        val decoder = Base64.getDecoder()
        val iv = try {
            decoder.decode(envelope.iv)
        } catch (e: IllegalArgumentException) {
            throw CorruptedFileException("Corrupted Base64 IV in '$logicalPath'.", e)
        }
        val ciphertext = try {
            decoder.decode(envelope.ciphertext)
        } catch (e: IllegalArgumentException) {
            throw CorruptedFileException("Corrupted Base64 ciphertext in '$logicalPath'.", e)
        }
        if (iv.size != SoftwareAesGcmKeyProvider.GCM_IV_LENGTH_BYTES) {
            throw CorruptedFileException("Invalid IV length in '$logicalPath'.")
        }
        if (ciphertext.size < SoftwareAesGcmKeyProvider.GCM_TAG_LENGTH_BITS / 8) {
            throw CorruptedFileException("Ciphertext too short to contain GCM tag in '$logicalPath'.")
        }
        val aad = buildAad(envelope.version, envelope.algorithm, logicalPath)
        return try {
            keyProvider.decrypt(iv, ciphertext, aad)
        } catch (e: KeyLostException) {
            throw e
        } catch (e: AEADBadTagException) {
            throw InvalidEncryptionTagException(
                "Authentication tag verification failed for '$logicalPath'. File may be tampered or key does not match.",
                e
            )
        } catch (e: Throwable) {
            if (e.cause is AEADBadTagException) {
                throw InvalidEncryptionTagException(
                    "Authentication tag verification failed for '$logicalPath'.",
                    e
                )
            }
            throw CorruptedFileException("Failed to decrypt '$logicalPath'.", e)
        }
    }

    fun decryptString(envelopeJson: String, logicalPath: String): String {
        val envelope = parseEnvelope(envelopeJson, logicalPath)
        val decrypted = decryptData(envelope, logicalPath)
        return try {
            String(decrypted, StandardCharsets.UTF_8)
        } finally {
            decrypted.fill(0)
        }
    }

    fun parseEnvelope(envelopeJson: String, logicalPath: String): EncryptedEnvelope {
        if (envelopeJson.isBlank()) {
            throw CorruptedFileException("Encrypted file '$logicalPath' is empty.")
        }
        return try {
            json.decodeFromString(EncryptedEnvelope.serializer(), envelopeJson)
        } catch (e: Exception) {
            throw InvalidJsonException("Invalid encrypted envelope JSON in '$logicalPath'.", e)
        }
    }

    fun getFileVersion(envelopeJson: String, logicalPath: String): Int {
        return parseEnvelope(envelopeJson, logicalPath).version
    }

    fun validateEnvelopeHeader(envelope: EncryptedEnvelope) {
        if (envelope.version != CURRENT_FORMAT_VERSION) {
            throw UnsupportedFileVersionException(
                "Unsupported encrypted file version: ${envelope.version} (supported: $CURRENT_FORMAT_VERSION)."
            )
        }
        if (envelope.algorithm != ALGORITHM_NAME) {
            throw CorruptedFileException("Unsupported encryption algorithm: ${envelope.algorithm}.")
        }
        if (envelope.iv.isBlank() || envelope.ciphertext.isBlank()) {
            throw CorruptedFileException("Encrypted envelope missing IV or ciphertext.")
        }
    }

    private fun buildAad(version: Int, algorithm: String, logicalPath: String): ByteArray {
        val normalizedPath = logicalPath.replace('\\', '/').trimStart('/')
        return "v$version|$algorithm|$normalizedPath".toByteArray(StandardCharsets.UTF_8)
    }

    companion object {
        const val CURRENT_FORMAT_VERSION = 1
        const val ALGORITHM_NAME = "AES-256-GCM"
    }
}
