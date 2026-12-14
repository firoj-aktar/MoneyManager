package com.moneymanager.app.core.security

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class RawCipherPayload(
    val iv: ByteArray,
    val ciphertextWithTag: ByteArray
)

sealed interface KeyStatus {
    data object Ready : KeyStatus
    data object CreatedNew : KeyStatus
    data object MissingWithExistingData : KeyStatus
    data class Error(val cause: Throwable) : KeyStatus
}

/**
 * Abstracts AES-256-GCM encryption/decryption so EncryptionManager works identically
 * with Android Keystore on device and standard JCE SecretKey in JVM unit tests.
 */
interface CryptoKeyProvider {
    val isHardwareBacked: Boolean
    fun hasKey(): Boolean
    fun ensureKey(hasExistingEncryptedData: Boolean): KeyStatus
    fun encrypt(plaintext: ByteArray, aad: ByteArray): RawCipherPayload
    fun decrypt(iv: ByteArray, ciphertextWithTag: ByteArray, aad: ByteArray): ByteArray
    fun deleteKey()
}

/**
 * JVM-compatible AES-256-GCM key provider used in unit tests and non-Keystore backup keys.
 */
class SoftwareAesGcmKeyProvider(
    private val key: SecretKey,
    private val secureRandom: SecureRandom = SecureRandom()
) : CryptoKeyProvider {

    override val isHardwareBacked: Boolean = false

    override fun hasKey(): Boolean = true

    override fun ensureKey(hasExistingEncryptedData: Boolean): KeyStatus = KeyStatus.Ready

    override fun encrypt(plaintext: ByteArray, aad: ByteArray): RawCipherPayload {
        val iv = ByteArray(GCM_IV_LENGTH_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        val ciphertext = cipher.doFinal(plaintext)
        return RawCipherPayload(iv = iv, ciphertextWithTag = ciphertext)
    }

    override fun decrypt(iv: ByteArray, ciphertextWithTag: ByteArray, aad: ByteArray): ByteArray {
        require(iv.size == GCM_IV_LENGTH_BYTES) {
            "Invalid GCM IV length: expected $GCM_IV_LENGTH_BYTES bytes, got ${iv.size}"
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        return cipher.doFinal(ciphertextWithTag)
    }

    override fun deleteKey() {
        // No-op for caller-managed software key.
    }

    companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH_BYTES = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}
