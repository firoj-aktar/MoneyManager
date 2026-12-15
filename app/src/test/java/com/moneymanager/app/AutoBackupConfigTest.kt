package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.security.AccountVaultManager
import com.moneymanager.app.core.security.AuthManager
import com.moneymanager.app.core.security.BootSnapshot
import com.moneymanager.app.core.security.BootStateProvider
import com.moneymanager.app.core.security.EncryptionManager
import com.moneymanager.app.core.security.SoftwareAesGcmKeyProvider
import com.moneymanager.app.core.storage.BackupManager
import com.moneymanager.app.core.storage.FileManager
import com.moneymanager.app.core.storage.SecureFileStorage
import com.moneymanager.app.core.storage.StorageRecoveryManager
import com.moneymanager.app.core.storage.StorageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import javax.crypto.KeyGenerator

class AutoBackupConfigTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSmsSender : SmsSender {
        override fun hasSendSmsPermission(): Boolean = true
        override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult =
            SmsSendResult.Sent(DateTimeUtils.nowUtcIso(), 1)
    }

    private fun createEnv(): FinanceRepository {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val dispatchers = object : AppDispatchers {
            override val io = Dispatchers.IO
            override val default = Dispatchers.Default
            override val main = Dispatchers.Main
        }
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val storage = SecureFileStorage(FileManager(tempFolder.newFolder()), EncryptionManager(kp, json), json, dispatchers)
        val storageRepo = StorageRepository(storage)
        val recovery = StorageRecoveryManager(storage, dispatchers)
        val auth = AuthManager()
        val backup = BackupManager(storageRepo, storage, json, dispatchers)
        val bootProvider = object : BootStateProvider {
            override fun currentBootSnapshot() = BootSnapshot(bootCount = 1, bootEpochApproxMs = 1_000_000L)
        }
        return FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), bootProvider, FakeSmsSender())
    }

    @Test
    fun `auto backup config persists encrypted bumps version on edits and backs up reminders`() = runTest {
        val repo = createEnv()
        repo.initializeSecurityState()
        repo.registerAccount("Firoj", "9876543210", "pass123".toCharArray()).getOrThrow()

        val initialVer = repo.autoBackupVersion.value
        val cfg = repo.enableAutoBackup(
            folderTreeUri = "content://com.android.externalstorage.documents/tree/primary%3ADownload%2FMoneyManagerBackups",
            folderDisplayName = "Download/MoneyManagerBackups",
            backupPassword = "BackupPassword123"
        ).getOrThrow()
        assertTrue(cfg.enabled)
        assertTrue(cfg.dismissedRestorePrompt)
        assertEquals("Download/MoneyManagerBackups", cfg.folderDisplayName)

        repo.createAccount("SBI Bank", AccountType.SAVINGS, 250_000L, 0xFF1A4E8A, "account_balance", bankCode = "sbi").getOrThrow()
        repo.savePaymentReminder(
            title = "Pay Home Rent",
            amountMinorUnits = 800_000L,
            dueDate = LocalDate.now().plusDays(5).toString(),
            notifyTime = "09:00"
        ).getOrThrow()
        assertTrue(repo.autoBackupVersion.value > initialVer)

        // Export & verify paymentReminders are included inside encrypted .mmbak payload
        val (backupJson, _) = repo.exportEncryptedBackup("BackupPassword123".toCharArray(), "1.0.0")
        val preview = repo.previewBackup(backupJson, "BackupPassword123".toCharArray())
        assertEquals(1, preview.payload.accounts.size)
        assertEquals(1, preview.payload.paymentReminders.size)
        assertEquals("Pay Home Rent", preview.payload.paymentReminders.single().title)

        // Disable clears stored password cleanly; logout clears in-memory config
        repo.disableAutoBackup().getOrThrow()
        assertFalse(repo.autoBackupConfig.value.enabled)
        assertEquals("", repo.autoBackupConfig.value.backupPassword)

        // Enable zero-picker MediaStore Downloads auto-backup and verify settings edits bump autoBackupVersion
        val dlCfg = repo.enableDownloadsAutoBackup("BackupPassword123").getOrThrow()
        assertTrue(dlCfg.enabled)
        assertTrue(dlCfg.useDownloadsMediaStore)
        assertTrue(dlCfg.dismissedAutoBackupPrompt)
        repo.updateAutoBackupMediaStoreUri("content://media/external/downloads/42").getOrThrow()
        assertEquals("content://media/external/downloads/42", repo.autoBackupConfig.value.mediaStoreFileUri)

        val beforeSettingsVer = repo.autoBackupVersion.value
        repo.updateSettings { it.copy(hideBalanceOnLaunch = true) }.getOrThrow()
        assertTrue(repo.autoBackupVersion.value > beforeSettingsVer)

        repo.logout()
        assertEquals("", repo.autoBackupConfig.value.folderTreeUri)
    }
}
