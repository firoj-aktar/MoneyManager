package com.moneymanager.app

import com.moneymanager.app.core.security.EncryptedEnvelope
import com.moneymanager.app.core.security.EncryptionManager
import com.moneymanager.app.core.security.SoftwareAesGcmKeyProvider
import com.moneymanager.app.core.storage.CorruptedFileException
import com.moneymanager.app.core.storage.InvalidEncryptionTagException
import com.moneymanager.app.core.storage.InvalidJsonException
import com.moneymanager.app.core.storage.UnsupportedFileVersionException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.Base64
import javax.crypto.KeyGenerator

class EncryptionManagerTest {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun newKeyProvider(): SoftwareAesGcmKeyProvider {
        val keyGen = KeyGenerator.getInstance("AES").apply { init(256) }
        return SoftwareAesGcmKeyProvider(keyGen.generateKey())
    }

    @Test
    fun `encrypt and decrypt round trip succeeds with unique IVs`() {
        val manager = EncryptionManager(newKeyProvider(), json)
        val ivs = mutableSetOf<String>()
        val secret = """{"balance":1000000,"note":"Salary credit"}"""

        repeat(50) {
            val envelopeJson = manager.encryptString(secret, "accounts.enc")
            val env = manager.parseEnvelope(envelopeJson, "accounts.enc")
            assertEquals(1, env.version)
            assertEquals("AES-256-GCM", env.algorithm)
            assertEquals(12, Base64.getDecoder().decode(env.iv).size)
            ivs.add(env.iv)
            assertEquals(secret, manager.decryptString(envelopeJson, "accounts.enc"))
        }
        assertEquals("Every encryption must produce a unique 12-byte IV", 50, ivs.size)
    }

    @Test
    fun `decryption fails with wrong encryption key`() {
        val managerA = EncryptionManager(newKeyProvider(), json)
        val managerB = EncryptionManager(newKeyProvider(), json)
        val encrypted = managerA.encryptString("""{"secret":"data"}""", "accounts.enc")

        assertThrows(InvalidEncryptionTagException::class.java) {
            managerB.decryptString(encrypted, "accounts.enc")
        }
    }

    @Test
    fun `modified ciphertext fails authentication tag verification`() {
        val manager = EncryptionManager(newKeyProvider(), json)
        val env = manager.encryptData("""{"amount":500}""".toByteArray(), "transactions/2026-03.enc")
        val cipherBytes = Base64.getDecoder().decode(env.ciphertext)
        cipherBytes[0] = (cipherBytes[0].toInt() xor 0xFF).toByte()
        val tampered = env.copy(ciphertext = Base64.getEncoder().encodeToString(cipherBytes))

        assertThrows(InvalidEncryptionTagException::class.java) {
            manager.decryptData(tampered, "transactions/2026-03.enc")
        }
    }

    @Test
    fun `swapped logical path fails AAD verification`() {
        val manager = EncryptionManager(newKeyProvider(), json)
        val encrypted = manager.encryptString("""{"accounts":[]}""", "accounts.enc")

        assertNotEquals(encrypted, """{"accounts":[]}""")
        assertThrows(InvalidEncryptionTagException::class.java) {
            manager.decryptString(encrypted, "budgets.enc")
        }
    }

    @Test
    fun `unsupported version and invalid JSON envelope fail explicitly`() {
        val manager = EncryptionManager(newKeyProvider(), json)
        val futureEnv = EncryptedEnvelope(
            version = 99,
            algorithm = "AES-256-GCM",
            iv = Base64.getEncoder().encodeToString(ByteArray(12)),
            ciphertext = Base64.getEncoder().encodeToString(ByteArray(32))
        )
        assertThrows(UnsupportedFileVersionException::class.java) {
            manager.decryptData(futureEnv, "accounts.enc")
        }
        assertThrows(InvalidJsonException::class.java) {
            manager.decryptString("{not valid json", "accounts.enc")
        }
        assertThrows(CorruptedFileException::class.java) {
            manager.decryptString("", "accounts.enc")
        }
    }
}
