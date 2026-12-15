package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.NoOpSmsSender
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.IndianBankCatalog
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.time.LocalDate
import javax.crypto.KeyGenerator

class BankAndAutoDepositTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createRepo(): FinanceRepository {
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
        return FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), bootProvider, NoOpSmsSender)
    }

    @Test
    fun `indian bank catalog provides rich suggestions and custom monogram fallback`() {
        assertTrue(IndianBankCatalog.all.size >= 40)
        assertTrue(IndianBankCatalog.search("sbi").any { it.code == "sbi" })
        assertTrue(IndianBankCatalog.search("hdfc").any { it.code == "hdfc" })
        assertTrue(IndianBankCatalog.search("baroda").any { it.code == "bob" })
        assertTrue(IndianBankCatalog.search("phonepe").any { it.code == "phonepe" })
        assertTrue(IndianBankCatalog.search("", onlyCash = true).any { it.code == "cash" })
        assertEquals("MGB", IndianBankCatalog.fallbackMonogram("My Gramin Bank"))
        assertEquals("XYZ", IndianBankCatalog.fallbackMonogram("XYZBank"))
    }

    @Test
    fun `manual add auto monthly deposit visibility toggles and cash-online transfers work`() = runTest {
        val repo = createRepo()
        repo.initializeSecurityState()
        repo.registerAccount("Firoj", "9876543210", "Secure!123".toCharArray()).getOrThrow()

        // Add SBI bank with auto-monthly fixed ₹10,000 on day 5
        val sbi = repo.createAccount(
            name = "State Bank of India",
            type = AccountType.BANK,
            openingBalanceMinorUnits = 500_000L, // ₹5,000
            color = 0xFF1A4E8A,
            icon = "account_balance",
            bankCode = "sbi",
            autoDepositEnabled = true,
            autoMonthlyDepositMinorUnits = 1_000_000L, // ₹10,000
            autoMonthlyDepositDay = 5
        ).getOrThrow()

        // Add Cash in Hand
        val cash = repo.createAccount(
            name = "Cash in Hand",
            type = AccountType.CASH,
            openingBalanceMinorUnits = 100_000L, // ₹1,000
            color = 0xFF16A36A,
            icon = "payments",
            bankCode = "cash"
        ).getOrThrow()

        // Add Custom Typed Bank
        val custom = repo.createAccount(
            name = "Co-op Village Bank",
            type = AccountType.BANK,
            openingBalanceMinorUnits = 0L,
            color = 0xFF3F7FE8,
            icon = "account_balance",
            bankCode = null
        ).getOrThrow()

        // Before day 5: auto deposit must NOT trigger
        val beforeCount = repo.processDueAutoMonthlyDeposits(LocalDate.of(2026, 12, 4)).getOrThrow()
        assertEquals(0, beforeCount)
        assertEquals(500_000L, repo.snapshot.value.accounts.first { it.accountId == sbi.accountId }.currentBalanceMinorUnits)

        // On day 5: auto deposit credits ₹10,000 once and stores date/time
        val appliedCount = repo.processDueAutoMonthlyDeposits(LocalDate.of(2026, 12, 5)).getOrThrow()
        assertEquals(1, appliedCount)
        assertEquals(1_500_000L, repo.snapshot.value.accounts.first { it.accountId == sbi.accountId }.currentBalanceMinorUnits)

        // Idempotency: running again on day 14 must NOT double-credit!
        val repeatCount = repo.processDueAutoMonthlyDeposits(LocalDate.of(2026, 12, 14)).getOrThrow()
        assertEquals(0, repeatCount)
        assertEquals(1_500_000L, repo.snapshot.value.accounts.first { it.accountId == sbi.accountId }.currentBalanceMinorUnits)

        // Manual add to Cash stores exact timestamp & updates balance
        val manualTx = repo.addManualAmountToAccount(cash.accountId, 200_000L, "ATM cash").getOrThrow()
        assertNotNull(manualTx.createdAt)
        assertTrue(manualTx.createdAt.isNotBlank())
        assertEquals(300_000L, repo.snapshot.value.accounts.first { it.accountId == cash.accountId }.currentBalanceMinorUnits)

        // Separate per-account hide/show toggles
        repo.toggleAccountBalanceVisibility(sbi.accountId).getOrThrow()
        assertTrue(sbi.accountId in repo.snapshot.value.settings.hiddenAccountIds)
        assertFalse(cash.accountId in repo.snapshot.value.settings.hiddenAccountIds)
        assertFalse(repo.privacyMasked.value)

        // Toggle Total independently
        repo.togglePrivacyMask()
        assertTrue(repo.privacyMasked.value)
        assertFalse(cash.accountId in repo.snapshot.value.settings.hiddenAccountIds)

        // Transfer Online → Cash (SBI ₹4,000 -> Cash)
        val totalBefore = repo.snapshot.value.accounts.sumOf { it.currentBalanceMinorUnits }
        val tr1 = repo.transferBetweenAccounts(sbi.accountId, cash.accountId, 400_000L, "Withdraw").getOrThrow()
        assertTrue(tr1.tags.contains("Online → Cash"))
        assertEquals(1_100_000L, repo.snapshot.value.accounts.first { it.accountId == sbi.accountId }.currentBalanceMinorUnits)
        assertEquals(700_000L, repo.snapshot.value.accounts.first { it.accountId == cash.accountId }.currentBalanceMinorUnits)

        // Transfer Cash → Online (Cash ₹2,000 -> Custom Bank)
        val tr2 = repo.transferBetweenAccounts(cash.accountId, custom.accountId, 200_000L, "Deposit").getOrThrow()
        assertTrue(tr2.tags.contains("Cash → Online"))
        assertEquals(500_000L, repo.snapshot.value.accounts.first { it.accountId == cash.accountId }.currentBalanceMinorUnits)
        assertEquals(200_000L, repo.snapshot.value.accounts.first { it.accountId == custom.accountId }.currentBalanceMinorUnits)

        // Total wealth unchanged by transfers!
        val totalAfter = repo.snapshot.value.accounts.sumOf { it.currentBalanceMinorUnits }
        assertEquals(totalBefore, totalAfter)
    }
}
