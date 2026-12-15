package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.NoOpSmsSender
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.security.AccountVaultManager
import com.moneymanager.app.core.security.AuthManager
import com.moneymanager.app.core.security.BootSnapshot
import com.moneymanager.app.core.security.BootStateProvider
import com.moneymanager.app.core.security.EncryptionManager
import com.moneymanager.app.core.security.PinVerifyResult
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
import java.io.File
import javax.crypto.KeyGenerator

class LongTermSessionAndPinTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeBootProvider(var bootCount: Int = 10) : BootStateProvider {
        override fun currentBootSnapshot() = BootSnapshot(bootCount = bootCount, bootEpochApproxMs = 1_000_000L * bootCount)
    }

    private fun createRepo(root: File, keyProvider: SoftwareAesGcmKeyProvider, boot: BootStateProvider): FinanceRepository {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val dispatchers = object : AppDispatchers {
            override val io = Dispatchers.IO
            override val default = Dispatchers.Default
            override val main = Dispatchers.Main
        }
        val storage = SecureFileStorage(FileManager(root), EncryptionManager(keyProvider, json), json, dispatchers)
        val storageRepo = StorageRepository(storage)
        val recovery = StorageRecoveryManager(storage, dispatchers)
        val auth = AuthManager()
        val backup = BackupManager(storageRepo, storage, json, dispatchers)
        return FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), boot, NoOpSmsSender)
    }

    @Test
    fun `long-term session survives app restart on same boot and clears on manual logout or phone reboot`() = runTest {
        val root = tempFolder.newFolder("session_vault")
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val boot = FakeBootProvider(bootCount = 42)

        // First launch: register & create bank account
        val repo1 = createRepo(root, kp, boot)
        repo1.initializeSecurityState()
        assertFalse(repo1.isAuthenticated.value)
        repo1.registerAccount("Firoj", "9876543210", "StrongPass1".toCharArray()).getOrThrow()
        repo1.createAccount("HDFC", AccountType.BANK, 250_000L, 0xFF004C8F, "account_balance", bankCode = "hdfc").getOrThrow()

        // Simulate app closed & reopened on SAME phone boot (fresh FinanceRepository instance)
        val repo2 = createRepo(root, kp, boot)
        repo2.initializeSecurityState()
        assertTrue("Session must remain logged in on same boot", repo2.isAuthenticated.value)
        assertFalse("Should not be quick locked when PIN/Biometric are off", repo2.isQuickLocked.value)
        assertEquals(1, repo2.snapshot.value.accounts.size)
        assertEquals("HDFC", repo2.snapshot.value.accounts.first().accountName)

        // Simulate PHONE REBOOT (bootCount increments 42 -> 43)
        boot.bootCount = 43
        val repo3 = createRepo(root, kp, boot)
        repo3.initializeSecurityState()
        assertFalse("Phone reboot must force full mobile-number login", repo3.isAuthenticated.value)
        assertTrue(repo3.snapshot.value.accounts.isEmpty())

        // Sign back in on boot 43, then manually LOG OUT -> next reopen stays logged out
        repo3.loginWithPhone("9876543210", "StrongPass1".toCharArray()).getOrThrow()
        assertTrue(repo3.isAuthenticated.value)
        repo3.logout()
        val repo4 = createRepo(root, kp, boot)
        repo4.initializeSecurityState()
        assertFalse("Manual logout must end long-term session", repo4.isAuthenticated.value)
        assertTrue(repo4.snapshot.value.accounts.isEmpty())
    }

    @Test
    fun `4-digit Quick PIN keeps long-term session alive and hides data until unlocked`() = runTest {
        val root = tempFolder.newFolder("pin_vault")
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val boot = FakeBootProvider(bootCount = 7)

        val repo1 = createRepo(root, kp, boot)
        repo1.initializeSecurityState()
        repo1.registerAccount("Firoj", "9876543210", "StrongPass1".toCharArray()).getOrThrow()
        repo1.createAccount("SBI", AccountType.BANK, 500_000L, 0xFF1A4E8A, "account_balance", bankCode = "sbi").getOrThrow()
        repo1.setupPin("4829".toCharArray()).getOrThrow()
        assertTrue(repo1.quickPinEnabled.value)

        // Simulate app closed & reopened on SAME boot
        val repo2 = createRepo(root, kp, boot)
        repo2.initializeSecurityState()
        assertTrue("Long-term session stays authenticated", repo2.isAuthenticated.value)
        assertTrue("Must open in Quick PIN lock state", repo2.isQuickLocked.value)
        assertTrue("Financial data must NOT be loaded before PIN unlock", repo2.snapshot.value.accounts.isEmpty())

        // Wrong 4-digit PIN fails & keeps data hidden
        val wrong = repo2.verifyPin("1111".toCharArray())
        assertTrue(wrong is PinVerifyResult.InvalidPin)
        assertTrue(repo2.isQuickLocked.value)
        assertTrue(repo2.snapshot.value.accounts.isEmpty())

        // Correct 4-digit PIN unlocks & loads user's data without asking phone/password
        val ok = repo2.verifyPin("4829".toCharArray())
        assertTrue(ok is PinVerifyResult.Success)
        assertFalse(repo2.isQuickLocked.value)
        assertEquals("SBI", repo2.snapshot.value.accounts.first().accountName)

        // Remove Quick PIN -> next reopen opens straight to Dashboard without PIN
        repo2.disablePin().getOrThrow()
        val repo3 = createRepo(root, kp, boot)
        repo3.initializeSecurityState()
        assertTrue(repo3.isAuthenticated.value)
        assertFalse(repo3.isQuickLocked.value)
        assertEquals("SBI", repo3.snapshot.value.accounts.first().accountName)
    }

    @Test
    fun `background timeout does not log out when Quick PIN and Biometric are disabled`() = runTest {
        val root = tempFolder.newFolder("bg_vault")
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val boot = FakeBootProvider(bootCount = 1)

        val repo = createRepo(root, kp, boot)
        repo.initializeSecurityState()
        repo.registerAccount("Firoj", "9876543210", "StrongPass1".toCharArray()).getOrThrow()
        repo.updateSettings { it.copy(autoLockTimeout = com.moneymanager.app.core.model.AutoLockTimeout.IMMEDIATE) }.getOrThrow()

        repo.markAppBackgrounded()
        repo.onAppForegrounded()

        assertTrue("Must remain signed in when PIN/Biometric are off", repo.isAuthenticated.value)
        assertFalse(repo.isQuickLocked.value)

        // Enable Quick PIN -> backgrounding engages Quick Lock (NOT full logout!)
        repo.setupPin("2580".toCharArray()).getOrThrow()
        repo.markAppBackgrounded()
        repo.onAppForegrounded()
        assertTrue("Long-term login remains alive", repo.isAuthenticated.value)
        assertTrue("Quick PIN screen is shown", repo.isQuickLocked.value)
        assertTrue("Financial data cleared from memory while quick locked", repo.snapshot.value.accounts.isEmpty())
    }

    @Test
    fun `repeated initializeSecurityState preserves active session and loaded Dashboard snapshot`() = runTest {
        val root = tempFolder.newFolder("reinit_vault")
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val boot = FakeBootProvider(bootCount = 19)

        val repo = createRepo(root, kp, boot)
        repo.initializeSecurityState()
        repo.registerAccount("Firoj", "9876543210", "StrongPass1".toCharArray()).getOrThrow()
        repo.createAccount("ICICI", AccountType.BANK, 100_000L, 0xFFB02A30, "account_balance", bankCode = "icici").getOrThrow()
        assertTrue(repo.snapshot.value.isLoaded)

        // Simulate duplicate Activity / re-bound ViewModel calling initializeSecurityState() on same singleton.
        repo.initializeSecurityState()
        assertTrue("Active session must stay authenticated", repo.isAuthenticated.value)
        assertFalse("Unlocked session must not be re-locked", repo.isQuickLocked.value)
        assertTrue("Loaded snapshot must NOT be wiped back to loading", repo.snapshot.value.isLoaded)
        assertEquals(1, repo.snapshot.value.accounts.size)
        assertEquals("ICICI", repo.snapshot.value.accounts.first().accountName)

        // Enable Quick PIN and quick-lock, then re-invoke initializeSecurityState()
        repo.setupPin("1357".toCharArray()).getOrThrow()
        repo.lockCurrentSession()
        assertTrue(repo.isQuickLocked.value)
        repo.initializeSecurityState()
        assertTrue(repo.isAuthenticated.value)
        assertTrue(repo.isQuickLocked.value)

        // Unlock with PIN: snapshot MUST already be loaded once unlocked.
        val pinRes = repo.verifyPin("1357".toCharArray())
        assertTrue(pinRes is PinVerifyResult.Success)
        assertFalse(repo.isQuickLocked.value)
        assertTrue("Snapshot must be loaded before exposing Dashboard", repo.snapshot.value.isLoaded)
        assertEquals("ICICI", repo.snapshot.value.accounts.first().accountName)
    }
}
