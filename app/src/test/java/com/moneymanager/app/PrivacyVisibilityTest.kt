package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.NoOpSmsSender
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.FriendLoanType
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.TransactionType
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

class PrivacyVisibilityTest {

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
    fun `independent show hide defaults apply to banks, income, expense history, and friends`() = runTest {
        val repo = createRepo()
        repo.initializeSecurityState()
        repo.registerAccount("PrivacyUser", "9876543211", "pass123".toCharArray()).getOrThrow()

        val bank1 = repo.createAccount("HDFC", AccountType.BANK, 100_000L, 0xFF004C8F, "account_balance").getOrThrow()
        val bank2 = repo.createAccount("SBI", AccountType.BANK, 200_000L, 0xFF1A4E8A, "account_balance").getOrThrow()

        // Toggle ONLY bank1 -> bank2 remains visible
        repo.toggleAccountBalanceVisibility(bank1.accountId).getOrThrow()
        assertTrue(bank1.accountId in repo.snapshot.value.settings.hiddenAccountIds)
        assertFalse(bank2.accountId in repo.snapshot.value.settings.hiddenAccountIds)

        // Default hide banks hides both + new bank created later starts hidden
        repo.updateDefaultBankAmountsHidden(true).getOrThrow()
        assertTrue(repo.visibility.value.banksSubtotalHidden)
        assertTrue(repo.visibility.value.cashSubtotalHidden)
        assertTrue(bank1.accountId in repo.snapshot.value.settings.hiddenAccountIds)
        assertTrue(bank2.accountId in repo.snapshot.value.settings.hiddenAccountIds)
        val bank3 = repo.createAccount("ICICI", AccountType.BANK, 50_000L, 0xFFB02A30, "account_balance").getOrThrow()
        assertTrue(bank3.accountId in repo.snapshot.value.settings.hiddenAccountIds)

        // Section toggles stay independent from each other
        repo.toggleIncomeSummaryVisibility()
        assertTrue(repo.visibility.value.incomeSummaryHidden)
        assertFalse(repo.visibility.value.expenseSummaryHidden)
        assertFalse(repo.visibility.value.totalBalanceHidden)

        // Default Expense History = hidden, Income History = shown
        repo.updateDefaultTransactionHistoryHidden(TransactionType.EXPENSE, true).getOrThrow()
        val today = LocalDate.now().toString()
        val expTx = repo.saveTransaction(
            type = TransactionType.EXPENSE,
            amountMinorUnits = 10_000L,
            categoryId = "exp_food",
            accountId = bank1.accountId,
            description = "Lunch",
            transactionDate = today,
            paymentMethod = PaymentMethod.UPI
        ).getOrThrow()
        val incTx = repo.saveTransaction(
            type = TransactionType.INCOME,
            amountMinorUnits = 50_000L,
            categoryId = "inc_salary",
            accountId = bank1.accountId,
            description = "Bonus",
            transactionDate = today,
            paymentMethod = PaymentMethod.BANK_TRANSFER
        ).getOrThrow()
        assertTrue(expTx.isAmountHidden)
        assertFalse(incTx.isAmountHidden)

        // Per-row eye toggle flips just that expense
        repo.toggleTransactionAmountVisibility(expTx.transactionId).getOrThrow()
        val reloadedExp = repo.snapshot.value.transactions.first { it.transactionId == expTx.transactionId }
        assertFalse(reloadedExp.isAmountHidden)

        // Default hide Friends applies to new loan + per-loan toggle works independently
        repo.updateDefaultFriendsHidden(true).getOrThrow()
        val loan = repo.createFriendLoan(
            loanType = FriendLoanType.LENT,
            friendName = "Kiran",
            rawPhoneNumber = "9876500009",
            isFromContacts = false,
            amountMinorUnits = 25_000L,
            accountId = bank2.accountId,
            loanDate = today,
            notes = null,
            autoSmsEnabled = false,
            reminderAfterDays = 7,
            customSmsMessage = null,
            sendSmsNow = false
        ).getOrThrow()
        assertTrue(loan.isAmountHidden)
        repo.toggleFriendLoanAmountVisibility(loan.loanId).getOrThrow()
        assertFalse(repo.snapshot.value.friendLoans.first().isAmountHidden)
        assertEquals(1, repo.snapshot.value.friendLoans.size)
    }
}
