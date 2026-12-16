package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.NoOpSmsSender
import com.moneymanager.app.core.domain.RecurringScheduleEngine
import com.moneymanager.app.core.domain.TransactionFilterEngine
import com.moneymanager.app.core.domain.TransactionQuery
import com.moneymanager.app.core.domain.TransactionValidator
import com.moneymanager.app.core.domain.ValidationResult
import com.moneymanager.app.core.model.AccountType
import com.moneymanager.app.core.model.PaymentMethod
import com.moneymanager.app.core.model.RecurrenceType
import com.moneymanager.app.core.model.RecurringTransaction
import com.moneymanager.app.core.model.TransactionSort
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

class UseCasesAndRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createRepository(): Pair<FinanceRepository, StorageRepository> {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val dispatchers = object : AppDispatchers {
            override val io = Dispatchers.IO
            override val default = Dispatchers.Default
            override val main = Dispatchers.Main
        }
        val kp = SoftwareAesGcmKeyProvider(KeyGenerator.getInstance("AES").apply { init(256) }.generateKey())
        val storage = SecureFileStorage(FileManager(tempFolder.newFolder()), EncryptionManager(kp, json), json, dispatchers)
        val repo = StorageRepository(storage)
        val recovery = StorageRecoveryManager(storage, dispatchers)
        val auth = AuthManager()
        val backup = BackupManager(repo, storage, json, dispatchers)
        val bootProvider = object : BootStateProvider {
            override fun currentBootSnapshot() = BootSnapshot(bootCount = 1, bootEpochApproxMs = 1_000_000L)
        }
        return FinanceRepository(repo, storage, recovery, auth, backup, AccountVaultManager(), bootProvider, NoOpSmsSender) to repo
    }

    @Test
    fun `full CRUD cross-month move category reassign guard and duplicate prevention work`() = runTest {
        val (finRepo, storageRepo) = createRepository()
        finRepo.initializeSecurityState()
        finRepo.registerAccount("Tester", "9876543210", "TestPass123".toCharArray()).getOrThrow()

        val bank = finRepo.createAccount("SBI", AccountType.BANK, 1_000_000L, 0xFF142B4A, "account_balance").getOrThrow()
        val wallet = finRepo.createAccount("Cash", AccountType.CASH, 100_000L, 0xFF16A6A1, "payments").getOrThrow()

        // Same-account transfer rejected
        val invalid = TransactionValidator.validate(
            type = TransactionType.TRANSFER, amountMinorUnits = 50_000L, categoryId = null,
            accountId = bank.accountId, destinationAccountId = bank.accountId,
            transactionDate = "2026-03-01", description = "Self",
            accounts = listOf(bank, wallet), categories = finRepo.snapshot.value.categories
        )
        assertTrue(invalid is ValidationResult.Invalid)

        // Add expense in Jan 2026
        val tx = finRepo.saveTransaction(
            type = TransactionType.EXPENSE,
            amountMinorUnits = 200_000L,
            categoryId = "exp_food",
            accountId = bank.accountId,
            description = "Dinner",
            transactionDate = "2026-01-15",
            paymentMethod = PaymentMethod.UPI
        ).getOrThrow()

        assertEquals(listOf("2026-01"), storageRepo.listTransactionMonths())

        // Rapid duplicate rejected
        val dup = finRepo.saveTransaction(
            type = TransactionType.EXPENSE,
            amountMinorUnits = 200_000L,
            categoryId = "exp_food",
            accountId = bank.accountId,
            description = "Dinner",
            transactionDate = "2026-01-15",
            paymentMethod = PaymentMethod.UPI
        )
        assertTrue(dup.isFailure)

        // Move transaction from Jan 2026 to Feb 2026 during edit
        finRepo.saveTransaction(
            existingId = tx.transactionId,
            type = TransactionType.EXPENSE,
            amountMinorUnits = 250_000L,
            categoryId = "exp_food",
            accountId = bank.accountId,
            description = "Dinner Updated",
            transactionDate = "2026-02-10",
            paymentMethod = PaymentMethod.CREDIT_CARD
        ).getOrThrow()

        assertEquals(listOf("2026-02"), storageRepo.listTransactionMonths())
        assertEquals(750_000L, finRepo.snapshot.value.accounts.first { it.accountId == bank.accountId }.currentBalanceMinorUnits)

        // Deleting referenced category without reassignment fails
        assertTrue(finRepo.deleteCategory("exp_food", null).isFailure)
        // Deleting with reassignment succeeds
        assertTrue(finRepo.deleteCategory("exp_food", "exp_groceries").isSuccess)
        assertEquals("exp_groceries", finRepo.snapshot.value.transactions.first().categoryId)

        // Search & sort
        val queried = TransactionFilterEngine.query(
            transactions = finRepo.snapshot.value.transactions,
            categories = finRepo.snapshot.value.categories,
            accounts = finRepo.snapshot.value.accounts,
            query = TransactionQuery(searchQuery = "updated", sort = TransactionSort.HIGHEST_AMOUNT)
        )
        assertEquals(1, queried.size)

        // Delete restores balance
        finRepo.deleteTransaction(tx.transactionId).getOrThrow()
        assertEquals(1_000_000L, finRepo.snapshot.value.accounts.first { it.accountId == bank.accountId }.currentBalanceMinorUnits)
    }

    @Test
    fun `recurring schedule engine is strictly idempotent`() {
        val rule = RecurringTransaction(
            recurringId = "rec_rent",
            title = "Rent",
            transactionType = TransactionType.EXPENSE,
            amountMinorUnits = 1_500_000L,
            categoryId = "exp_rent",
            accountId = "acc_1",
            recurrenceType = RecurrenceType.MONTHLY,
            startDate = "2026-01-01",
            nextExecutionDate = "2026-01-01",
            createdAt = "2026-01-01T00:00:00Z",
            updatedAt = "2026-01-01T00:00:00Z"
        )
        val firstRun = RecurringScheduleEngine.computeDuePendingOccurrences(
            rules = listOf(rule),
            existingTransactions = emptyList(),
            existingPending = emptyList(),
            asOfDate = LocalDate.of(2026, 3, 5)
        )
        assertEquals(3, firstRun.size)

        // Running again produces zero duplicates
        val secondRun = RecurringScheduleEngine.computeDuePendingOccurrences(
            rules = listOf(rule),
            existingTransactions = emptyList(),
            existingPending = firstRun,
            asOfDate = LocalDate.of(2026, 3, 5)
        )
        assertEquals(3, secondRun.size)
    }

    @Test
    fun `editing transaction allows turning refund or reversal flag back off`() = runTest {
        val (finRepo, _) = createRepository()
        finRepo.initializeSecurityState()
        finRepo.registerAccount("Tester", "9876543211", "TestPass123".toCharArray()).getOrThrow()
        val bank = finRepo.createAccount("HDFC", AccountType.BANK, 500_000L, 0xFF004C8F, "account_balance").getOrThrow()

        val saved = finRepo.saveTransaction(
            type = TransactionType.INCOME,
            amountMinorUnits = 15_000L,
            categoryId = "inc_other",
            accountId = bank.accountId,
            description = "Refund",
            transactionDate = "2026-03-01",
            paymentMethod = PaymentMethod.UPI,
            isRefundOrReversal = true
        ).getOrThrow()
        assertTrue(saved.isRefundOrReversal)

        val edited = finRepo.saveTransaction(
            existingId = saved.transactionId,
            type = TransactionType.INCOME,
            amountMinorUnits = 15_000L,
            categoryId = "inc_other",
            accountId = bank.accountId,
            description = "Refund cleared",
            transactionDate = "2026-03-01",
            paymentMethod = PaymentMethod.UPI,
            isRefundOrReversal = false
        ).getOrThrow()
        assertFalse(edited.isRefundOrReversal)
    }
}
