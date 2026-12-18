package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.NoOpSmsSender
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.TransactionType
import com.moneymanager.app.core.security.AccountVaultManager
import com.moneymanager.app.core.security.AuthManager
import com.moneymanager.app.core.security.BootSnapshot
import com.moneymanager.app.core.security.BootStateProvider
import com.moneymanager.app.core.security.EncryptionManager
import com.moneymanager.app.core.security.SoftwareAesGcmKeyProvider
import com.moneymanager.app.core.security.VaultAuthResult
import com.moneymanager.app.core.storage.BackupManager
import com.moneymanager.app.core.storage.FileManager
import com.moneymanager.app.core.storage.InvalidEncryptionTagException
import com.moneymanager.app.core.storage.SecureFileStorage
import com.moneymanager.app.core.storage.StorageRecoveryManager
import com.moneymanager.app.core.storage.StorageRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import javax.crypto.KeyGenerator

class MultiAccountIsolationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val dispatchers = object : AppDispatchers {
        override val io = Dispatchers.IO
        override val default = Dispatchers.Default
        override val main = Dispatchers.Main
    }

    private fun createEnv(): Triple<FinanceRepository, StorageRepository, File> {
        val root = tempFolder.newFolder("multi_vault")
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val rootStorage = SecureFileStorage(FileManager(root), EncryptionManager(kp, json), json, dispatchers)
        val storageRepo = StorageRepository(rootStorage)
        val recovery = StorageRecoveryManager(rootStorage, dispatchers)
        val auth = AuthManager()
        val backup = BackupManager(storageRepo, rootStorage, json, dispatchers)
        val vaultMgr = AccountVaultManager()
        val bootProvider = object : BootStateProvider {
            override fun currentBootSnapshot() = BootSnapshot(bootCount = 1, bootEpochApproxMs = 1_000_000L)
        }
        val finRepo = FinanceRepository(storageRepo, rootStorage, recovery, auth, backup, vaultMgr, bootProvider, NoOpSmsSender)
        return Triple(finRepo, storageRepo, root)
    }

    @Test
    fun `cold start shows zero data and isolates two mobile-number accounts completely`() = runTest {
        val (finRepo, storageRepo, root) = createEnv()
        finRepo.initializeSecurityState()

        // Before login: strictly unauthenticated & zero data in memory
        assertFalse(finRepo.isAuthenticated.value)
        assertNull(finRepo.activeUser.value)
        assertTrue(finRepo.snapshot.value.accounts.isEmpty())
        assertTrue(finRepo.snapshot.value.transactions.isEmpty())
        assertFalse(storageRepo.isVaultAttached())

        // Register User A & add financial records
        val sessionA = finRepo.registerAccount("Firoj", "9876543210", "PassA!123".toCharArray()).getOrThrow()
        assertEquals("Firoj", sessionA.displayName)
        assertEquals("••••••3210", sessionA.maskedPhone)

        val bankA = finRepo.createAccount("HDFC Salary", AccountType.BANK, 5_000_000L, 0xFF142B4A, "account_balance").getOrThrow()
        finRepo.saveTransaction(
            type = TransactionType.INCOME,
            amountMinorUnits = 2_000_000L,
            categoryId = "inc_salary",
            accountId = bankA.accountId,
            description = "Monthly Salary A",
            transactionDate = "2026-12-01",
            paymentMethod = PaymentMethod.BANK_TRANSFER
        ).getOrThrow()
        assertEquals(1, finRepo.snapshot.value.accounts.size)
        assertEquals(1, finRepo.snapshot.value.transactions.size)

        // Verify plaintext phone number & salary are NOT present in registry or encrypted disk files
        val registryRaw = File(root, AccountVaultManager.USERS_REGISTRY_FILE).readText()
        assertFalse(registryRaw.contains("9876543210"))
        assertFalse(registryRaw.contains("Firoj"))
        val userADir = File(root, AccountVaultManager.userVaultSubDir(sessionA.userId))
        val userATxRaw = File(userADir, "transactions/2026-12.enc").readText()
        assertFalse(userATxRaw.contains("Monthly Salary A"))

        // Duplicate phone number registration rejected (even with formatting differences)
        assertTrue(finRepo.registerAccount("Clone", "98765-43210", "Other!123".toCharArray()).isFailure)
        assertTrue(finRepo.registerAccount("Clone", "9876543210", "Other!123".toCharArray()).isFailure)

        // Logout User A -> zero data visible in memory & vault detached
        finRepo.logout()
        assertFalse(finRepo.isAuthenticated.value)
        assertNull(finRepo.activeUser.value)
        assertTrue(finRepo.snapshot.value.accounts.isEmpty())
        assertTrue(finRepo.snapshot.value.transactions.isEmpty())
        assertFalse(storageRepo.isVaultAttached())

        // Register User B -> sees ZERO of User A's data!
        val sessionB = finRepo.registerAccount("Ayesha", "9123456789", "PassB!456".toCharArray()).getOrThrow()
        assertTrue(finRepo.snapshot.value.accounts.isEmpty())
        assertTrue(finRepo.snapshot.value.transactions.isEmpty())

        // User B creates their own account
        val bankB = finRepo.createAccount("SBI Savings", AccountType.SAVINGS, 100_000L, 0xFF16A6A1, "savings").getOrThrow()
        assertEquals("SBI Savings", bankB.accountName)

        // Cross-vault cryptographic isolation: User B's DEK CANNOT decrypt User A's files!
        assertThrows(InvalidEncryptionTagException::class.java) {
            storageRepo.currentVaultStorage().encryptionManager.decryptString(userATxRaw, "transactions/2026-12.enc")
        }

        // Wrong password for User A fails with generic message & zero data exposed
        finRepo.logout()
        val wrongLogin = finRepo.loginWithPhone("9876543210", "WrongPass!".toCharArray())
        assertTrue(wrongLogin.isFailure)
        assertEquals("Invalid mobile number or password.", wrongLogin.exceptionOrNull()?.message)
        assertFalse(finRepo.isAuthenticated.value)
        assertTrue(finRepo.snapshot.value.accounts.isEmpty())

        // Unregistered number produces identical generic error (no enumeration leak)
        val missingLogin = finRepo.loginWithPhone("9000000000", "AnyPass123".toCharArray())
        assertTrue(missingLogin.isFailure)
        assertEquals("Invalid mobile number or password.", missingLogin.exceptionOrNull()?.message)

        // User A logs back in -> sees ONLY User A's data
        finRepo.loginWithPhone("9876543210", "PassA!123".toCharArray()).getOrThrow()
        assertEquals(1, finRepo.snapshot.value.accounts.size)
        assertEquals("HDFC Salary", finRepo.snapshot.value.accounts.first().accountName)
        assertEquals(1, finRepo.snapshot.value.transactions.size)

        // Password change re-wraps DEK cleanly without losing data
        finRepo.changeAccountPassword("PassA!123".toCharArray(), "NewStrong!789".toCharArray()).getOrThrow()
        finRepo.logout()
        assertTrue(finRepo.loginWithPhone("9876543210", "PassA!123".toCharArray()).isFailure)
        finRepo.loginWithPhone("9876543210", "NewStrong!789".toCharArray()).getOrThrow()
        assertEquals("HDFC Salary", finRepo.snapshot.value.accounts.first().accountName)

        // Clearing User A's data does NOT affect User B's data
        finRepo.clearAllDataAuthenticated().getOrThrow()
        assertTrue(finRepo.snapshot.value.accounts.isEmpty())
        finRepo.logout()
        finRepo.loginWithPhone("9123456789", "PassB!456".toCharArray()).getOrThrow()
        assertEquals(1, finRepo.snapshot.value.accounts.size)
        assertEquals("SBI Savings", finRepo.snapshot.value.accounts.first().accountName)
    }

    @Test
    fun `per-account brute force lockout does not lock out other users`() {
        val mgr = AccountVaultManager()
        var registry = mgr.createEmptyRegistry()
        registry = mgr.registerUser(registry, "UserA", "9876543210", "SecretA1".toCharArray(), iterations = 10_000).first
        registry = mgr.registerUser(registry, "UserB", "9123456789", "SecretB1".toCharArray(), iterations = 10_000).first

        val t0 = 1_000_000L
        repeat(5) {
            val res = mgr.authenticateUser(registry, "9876543210", "WrongPwd".toCharArray(), nowEpochMs = t0)
            assertTrue(res is VaultAuthResult.InvalidCredentials)
            registry = (res as VaultAuthResult.InvalidCredentials).updatedRegistry!!
        }

        // User A is now locked out even with correct password
        val lockedA = mgr.authenticateUser(registry, "9876543210", "SecretA1".toCharArray(), nowEpochMs = t0 + 5_000L)
        assertTrue(lockedA is VaultAuthResult.LockedOut)

        // User B logs in normally with zero impact
        val okB = mgr.authenticateUser(registry, "9123456789", "SecretB1".toCharArray(), nowEpochMs = t0 + 5_000L)
        assertTrue(okB is VaultAuthResult.Success)
    }

    @Test
    fun `legacy single-vault data can be migrated cleanly into first account`() = runTest {
        val (finRepo, storageRepo, _) = createEnv()
        // Seed legacy data directly in root vault before multi-account mode
        storageRepo.saveAccounts(
            listOf(
                com.moneymanager.app.core.model.Account(
                    accountId = "legacy_1",
                    accountName = "Legacy Cash",
                    accountType = AccountType.CASH,
                    openingBalanceMinorUnits = 50_000L,
                    createdAt = "2026-01-01T00:00:00Z",
                    updatedAt = "2026-01-01T00:00:00Z"
                )
            )
        )
        finRepo.initializeSecurityState()
        assertTrue(finRepo.hasLegacyData.value)

        // User registers with migrateLegacyDataIfPresent = true
        finRepo.registerAccount("Owner", "9998887776", "OwnerPass1".toCharArray(), migrateLegacyDataIfPresent = true).getOrThrow()
        assertEquals(1, finRepo.snapshot.value.accounts.size)
        assertEquals("Legacy Cash", finRepo.snapshot.value.accounts.first().accountName)
        assertFalse(finRepo.hasLegacyData.value)
        assertFalse(storageRepo.hasLegacySingleVaultData())
    }

    @Test
    fun `updateUserProfile updates name and phone without losing data and rejects wrong password or duplicates`() {
        val mgr = AccountVaultManager()
        var registry = mgr.createEmptyRegistry()
        val regA = mgr.registerUser(registry, "Alice", "9876543210", "PassA123".toCharArray(), iterations = 10_000)
        registry = regA.first
        val userAId = regA.second.userId
        val regB = mgr.registerUser(registry, "Bob", "9123456789", "PassB123".toCharArray(), iterations = 10_000)
        registry = regB.first

        // Wrong password rejected
        assertThrows(IllegalArgumentException::class.java) {
            mgr.updateUserProfile(registry, userAId, "Alice New", "9000011111", "WrongPass".toCharArray())
        }
        // Duplicate phone belonging to Bob rejected
        assertThrows(IllegalArgumentException::class.java) {
            mgr.updateUserProfile(registry, userAId, "Alice New", "+91 9123456789", "PassA123".toCharArray())
        }
        // Valid update preserves userId and allows sign-in with NEW phone & SAME password
        val (updatedReg, updatedRec) = mgr.updateUserProfile(registry, userAId, "Alice Sharma", "+91 90000 11111", "PassA123".toCharArray())
        assertEquals(userAId, updatedRec.userId)
        assertEquals("Alice Sharma", updatedRec.displayName)
        assertTrue(updatedRec.maskedPhone.endsWith("1111"))

        assertTrue(mgr.authenticateUser(updatedReg, "9876543210", "PassA123".toCharArray()) is VaultAuthResult.InvalidCredentials)
        val ok = mgr.authenticateUser(updatedReg, "9000011111", "PassA123".toCharArray())
        assertTrue(ok is VaultAuthResult.Success)
        assertEquals(userAId, (ok as VaultAuthResult.Success).record.userId)
    }
}
