package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.security.CryptoKeyProvider
import com.moneymanager.app.core.security.EncryptionManager
import com.moneymanager.app.core.security.KeyStatus
import com.moneymanager.app.core.security.SoftwareAesGcmKeyProvider
import com.moneymanager.app.core.storage.FileHealthStatus
import com.moneymanager.app.core.storage.FileManager
import com.moneymanager.app.core.storage.InvalidEncryptionTagException
import com.moneymanager.app.core.storage.KeyLostException
import com.moneymanager.app.core.storage.PathTraversalException
import com.moneymanager.app.core.storage.SecureFileStorage
import com.moneymanager.app.core.storage.StorageRecoveryManager
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator

class SecureFileStorageTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private fun testDispatchers() = object : AppDispatchers {
        private val d = StandardTestDispatcher()
        override val io = d
        override val default = d
        override val main = d
    }

    private fun createStorage(root: File, provider: CryptoKeyProvider? = null): SecureFileStorage {
        val kp = provider ?: SoftwareAesGcmKeyProvider(
            KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        )
        val enc = EncryptionManager(kp, json)
        val fm = FileManager(root)
        val disp = object : AppDispatchers {
            override val io = kotlinx.coroutines.Dispatchers.IO
            override val default = kotlinx.coroutines.Dispatchers.Default
            override val main = kotlinx.coroutines.Dispatchers.Main
        }
        return SecureFileStorage(fm, enc, json, disp)
    }

    @Test
    fun `atomic create read update delete and version inspection work`() = runTest {
        val root = tempFolder.newFolder("vault")
        val storage = createStorage(root)

        storage.createFile("accounts.enc", """[{"id":"a1"}]""")
        assertTrue(storage.exists("accounts.enc"))
        assertEquals(1, storage.getFileVersion("accounts.enc"))
        assertEquals("""[{"id":"a1"}]""", storage.readFile("accounts.enc"))

        // Verify plaintext is NOT present on disk
        val rawDisk = File(root, "accounts.enc").readText()
        assertFalse(rawDisk.contains("a1"))
        assertTrue(rawDisk.contains("AES-256-GCM"))

        storage.updateFile("accounts.enc", """[{"id":"a1"},{"id":"a2"}]""")
        assertTrue(storage.fileManager.backupExists("accounts.enc"))
        assertEquals("""[{"id":"a1"},{"id":"a2"}]""", storage.readFile("accounts.enc"))

        assertTrue(storage.deleteFile("accounts.enc", deleteBackup = true))
        assertFalse(storage.exists("accounts.enc"))
    }

    @Test
    fun `concurrent writes remain uncorrupted under contention`() = runTest {
        val root = tempFolder.newFolder("concurrent")
        val storage = createStorage(root)
        storage.createFile("counter.enc", """{"n":0}""")

        (1..25).map { idx ->
            async {
                storage.updateFile("counter.enc", """{"n":$idx}""")
            }
        }.awaitAll()

        val health = storage.validateFile("counter.enc")
        assertEquals(FileHealthStatus.HEALTHY, health.status)
        assertTrue(storage.readFile("counter.enc").startsWith("""{"n":"""))
    }

    @Test
    fun `corrupted primary file is preserved quarantined and recovered from bak`() = runTest {
        val root = tempFolder.newFolder("recovery")
        val storage = createStorage(root)
        val disp = object : AppDispatchers {
            override val io = kotlinx.coroutines.Dispatchers.IO
            override val default = kotlinx.coroutines.Dispatchers.Default
            override val main = kotlinx.coroutines.Dispatchers.Main
        }
        val recovery = StorageRecoveryManager(storage, disp)

        storage.createFile("budgets.enc", """[{"v":1}]""")
        storage.updateFile("budgets.enc", """[{"v":2}]""") // creates valid .bak containing v:1

        // Leave an orphaned temp file simulating interrupted write
        File(root, "budgets.enc.tmp.orphan").writeText("partial")

        // Corrupt the primary file directly on disk
        val live = File(root, "budgets.enc")
        val corruptedText = live.readText().replace("\"ciphertext\":\"", "\"ciphertext\":\"AA")
        live.writeText(corruptedText)

        // Reading must fail explicitly without silently overwriting
        var threw = false
        try {
            storage.readFile("budgets.enc")
        } catch (_: InvalidEncryptionTagException) {
            threw = true
        } catch (_: com.moneymanager.app.core.storage.CorruptedFileException) {
            threw = true
        }
        assertTrue("Expected decryption failure on corrupted file", threw)

        val report = recovery.runHealthCheck()
        assertEquals(1, report.orphanedTempFilesRemoved)
        assertTrue(report.hasIssues)
        assertTrue(report.corruptedFiles.first().hasValidBackup)

        assertTrue(storage.recoverFile("budgets.enc"))
        assertEquals("""[{"v":1}]""", storage.readFile("budgets.enc"))
        assertTrue(root.listFiles()?.any { it.name.contains(".corrupt.") } == true)
    }

    @Test
    fun `missing key with existing encrypted files reports KEY_LOST without overwriting`() = runTest {
        val root = tempFolder.newFolder("keylost")
        val storage = createStorage(root)
        storage.createFile("accounts.enc", """[{"id":"a1"}]""")

        val missingKeyProvider = object : CryptoKeyProvider {
            override val isHardwareBacked = false
            override fun hasKey() = false
            override fun ensureKey(hasExistingEncryptedData: Boolean) =
                if (hasExistingEncryptedData) KeyStatus.MissingWithExistingData else KeyStatus.CreatedNew
            override fun encrypt(plaintext: ByteArray, aad: ByteArray) = throw KeyLostException("missing")
            override fun decrypt(iv: ByteArray, ciphertextWithTag: ByteArray, aad: ByteArray) = throw KeyLostException("missing")
            override fun deleteKey() = Unit
        }
        val lockedStorage = createStorage(root, missingKeyProvider)
        val disp = object : AppDispatchers {
            override val io = kotlinx.coroutines.Dispatchers.IO
            override val default = kotlinx.coroutines.Dispatchers.Default
            override val main = kotlinx.coroutines.Dispatchers.Main
        }
        val report = StorageRecoveryManager(lockedStorage, disp).runHealthCheck()
        assertTrue(report.keyLostWithExistingData)
        assertTrue(report.hasIssues)
        assertEquals(KeyStatus.MissingWithExistingData, lockedStorage.ensureKeyReady())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `path traversal is blocked`() {
        val root = tempFolder.newFolder("safe")
        val fm = FileManager(root)
        fm.resolveSafe("../escape.enc")
    }
}
