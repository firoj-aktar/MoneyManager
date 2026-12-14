package com.moneymanager.app.core.security

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import com.moneymanager.app.core.storage.KeyLostException
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages the AES-256-GCM master encryption key inside Android Keystore.
 *
 * Security invariants:
 * - Never exports or logs raw key bytes.
 * - Uses randomized IV generation enforced by Android Keystore (`setRandomizedEncryptionRequired(true)`).
 * - Never silently regenerates a missing key if encrypted user data already exists on disk.
 * - Attempts StrongBox backing on API 28+ with graceful TEE/software fallback.
 */
@Singleton
class KeyStoreManager @Inject constructor(
    @ApplicationContext private val context: Context
) : CryptoKeyProvider {

    private val keyStore: KeyStore by lazy {
        KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    }

    override val isHardwareBacked: Boolean
        get() = try {
            val key = getSecretKeyOrNull() ?: return false
            val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
            val keyInfo = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                keyInfo.securityLevel == KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT ||
                    keyInfo.securityLevel == KeyProperties.SECURITY_LEVEL_STRONGBOX
            } else {
                @Suppress("DEPRECATION")
                keyInfo.isInsideSecureHardware
            }
        } catch (_: Exception) {
            false
        }

    override fun hasKey(): Boolean = try {
        keyStore.containsAlias(KEY_ALIAS) && keyStore.getKey(KEY_ALIAS, null) is SecretKey
    } catch (_: Exception) {
        false
    }

    override fun ensureKey(hasExistingEncryptedData: Boolean): KeyStatus {
        return try {
            if (hasKey()) {
                KeyStatus.Ready
            } else if (hasExistingEncryptedData) {
                // CRITICAL: Do NOT regenerate key over existing encrypted data.
                KeyStatus.MissingWithExistingData
            } else {
                generateMasterKey()
                KeyStatus.CreatedNew
            }
        } catch (t: Throwable) {
            KeyStatus.Error(t)
        }
    }

    override fun encrypt(plaintext: ByteArray, aad: ByteArray): RawCipherPayload {
        val secretKey = getSecretKeyOrNull()
            ?: throw KeyLostException("Android Keystore encryption key is missing.")
        val cipher = Cipher.getInstance(SoftwareAesGcmKeyProvider.TRANSFORMATION)
        // Android Keystore enforces randomized IV when setRandomizedEncryptionRequired(true).
        // Do NOT pass a custom GCMParameterSpec during ENCRYPT_MODE.
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        val iv = cipher.iv
        require(iv != null && iv.size == SoftwareAesGcmKeyProvider.GCM_IV_LENGTH_BYTES) {
            "Keystore cipher did not produce a valid 12-byte GCM IV."
        }
        val ciphertext = cipher.doFinal(plaintext)
        return RawCipherPayload(iv = iv, ciphertextWithTag = ciphertext)
    }

    override fun decrypt(iv: ByteArray, ciphertextWithTag: ByteArray, aad: ByteArray): ByteArray {
        val secretKey = getSecretKeyOrNull()
            ?: throw KeyLostException("Android Keystore encryption key is missing.")
        require(iv.size == SoftwareAesGcmKeyProvider.GCM_IV_LENGTH_BYTES) {
            "Invalid GCM IV length: expected 12 bytes, got ${iv.size}."
        }
        val cipher = Cipher.getInstance(SoftwareAesGcmKeyProvider.TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey,
            GCMParameterSpec(SoftwareAesGcmKeyProvider.GCM_TAG_LENGTH_BITS, iv)
        )
        if (aad.isNotEmpty()) {
            cipher.updateAAD(aad)
        }
        return cipher.doFinal(ciphertextWithTag)
    }

    override fun deleteKey() {
        if (keyStore.containsAlias(KEY_ALIAS)) {
            keyStore.deleteEntry(KEY_ALIAS)
        }
    }

    private fun getSecretKeyOrNull(): SecretKey? {
        return try {
            keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        } catch (_: Exception) {
            null
        }
    }

    private fun generateMasterKey() {
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val hasStrongBox = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_STRONGBOX_KEYSTORE)

        if (hasStrongBox) {
            try {
                keyGenerator.init(buildSpec(useStrongBox = true))
                keyGenerator.generateKey()
                return
            } catch (_: Exception) {
                // Graceful fallback to TEE/standard Keystore if StrongBox rejects key parameters.
            }
        }
        keyGenerator.init(buildSpec(useStrongBox = false))
        keyGenerator.generateKey()
    }

    private fun buildSpec(useStrongBox: Boolean): KeyGenParameterSpec {
        val builder = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setKeySize(256)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)

        if (useStrongBox && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setIsStrongBoxBacked(true)
        }
        return builder.build()
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "money_manager_master_key_v1"
    }
}
