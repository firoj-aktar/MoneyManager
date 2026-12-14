package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.model.Account
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.Transaction
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.core.security.EncryptionManager
import com.moneymanager.app.core.security.SoftwareAesGcmKeyProvider
import com.moneymanager.app.core.storage.BackupIntegrityException
import com.moneymanager.app.core.storage.BackupManager
import com.moneymanager.app.core.storage.BackupPasswordException
import com.moneymanager.app.core.storage.BackupVersionException
import com.moneymanager.app.core.storage.FileManager
import com.moneymanager.app.core.storage.SecureFileStorage
import com.moneymanager.app.core.storage.StorageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import javax.crypto.KeyGenerator

class BackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val dispatchers = object : AppDispatchers {
        override val io = Dispatchers.IO
        override val default = Dispatchers.Default
        override val main = Dispatchers.Main
    }

    private fun newEnv(name: String): Pair<StorageRepository, BackupManager> {
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val storage = SecureFileStorage(
            FileManager(tempFolder.newFolder(name)),
            EncryptionManager(kp, json),
            json,
            dispatchers
        )
        val repo = StorageRepository(storage)
        val backup = BackupManager(repo, storage, json, dispatchers)
        return repo to backup
    }

    @Test
    fun `encrypted backup exports verifies and restores onto fresh vault`() = runTest {
        val (srcRepo, srcBackup) = newEnv("src")
        val acc = Account("a1", "ICICI", AccountType.BANK, 500_000L, createdAt = "2026-01-01T00:00:00Z", updatedAt = "2026-01-01T00:00:00Z")
        val tx = Transaction(
            transactionId = "t1", transactionType = TransactionType.INCOME, amountMinorUnits = 250_000L,
            categoryId = "inc_salary", accountId = "a1", description = "Bonus",
            transactionDate = "2026-03-10", createdAt = "2026-03-10T09:00:00Z", updatedAt = "2026-03-10T09:00:00Z",
            paymentMethod = PaymentMethod.BANK_TRANSFER
        )
        srcRepo.saveAccounts(listOf(acc))
        srcRepo.upsertTransaction(tx)

        val (backupJson, meta) = srcBackup.createEncryptedBackupJson("StrongPass!99".toCharArray(), kdfIterations = 50_000)
        assertEquals(1, meta.accountCount)
        assertEquals(1, meta.transactionCount)
        assertTrue("Plaintext must not appear in backup file", !backupJson.contains("Bonus"))

        // Restore into a completely separate vault with a different master key
        val (dstRepo, dstBackup) = newEnv("dst")
        val preview = dstBackup.decryptAndVerifyBackup(backupJson, "StrongPass!99".toCharArray())
        assertEquals(1, preview.metadata.transactionCount)
        dstBackup.restoreFromVerifiedPayload(preview.payload)

        assertEquals(1, dstRepo.getAccounts().size)
        assertEquals("ICICI", dstRepo.getAccounts().first().accountName)
        assertEquals(1, dstRepo.getAllTransactions().size)
        assertEquals(250_000L, dstRepo.getAllTransactions().first().amountMinorUnits)
    }

    @Test
    fun `wrong password tampered file and unsupported version are rejected`() = runTest {
        val (repo, backup) = newEnv("sec")
        val (backupJson, _) = backup.createEncryptedBackupJson("CorrectPass123".toCharArray(), kdfIterations = 50_000)

        var badPwd = false
        try {
            backup.decryptAndVerifyBackup(backupJson, "WrongPass123".toCharArray())
        } catch (_: BackupPasswordException) { badPwd = true }
        assertTrue(badPwd)

        val tampered = backupJson.replace("\"sha256Checksum\":\"", "\"sha256Checksum\":\"00")
        var badHash = false
        try {
            backup.decryptAndVerifyBackup(tampered, "CorrectPass123".toCharArray())
        } catch (_: BackupIntegrityException) { badHash = true }
        assertTrue(badHash)

        val badVersion = backupJson.replace("\"formatVersion\":1", "\"formatVersion\":99")
        var badVer = false
        try {
            backup.decryptAndVerifyBackup(badVersion, "CorrectPass123".toCharArray())
        } catch (_: BackupVersionException) { badVer = true }
        assertTrue(badVer)
    }
}
