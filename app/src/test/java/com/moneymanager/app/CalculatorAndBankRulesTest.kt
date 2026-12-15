package com.moneymanager.app

import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DateTimeUtils
import com.moneymanager.app.core.data.FinanceRepository
import com.moneymanager.app.core.device.SmsSendResult
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.domain.AmountExpressionEvaluator
import com.moneymanager.app.core.model.AccountType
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import javax.crypto.KeyGenerator

class CalculatorAndBankRulesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private class FakeSmsSender : SmsSender {
        override fun hasSendSmsPermission(): Boolean = true
        override suspend fun sendSms(phoneNumber: String, message: String): SmsSendResult =
            SmsSendResult.Sent(DateTimeUtils.nowUtcIso(), 1)
    }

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
        return FinanceRepository(storageRepo, storage, recovery, auth, backup, AccountVaultManager(), bootProvider, FakeSmsSender())
    }

    @Test
    fun `calculator evaluator handles exact BigDecimal add sub mul div and precedence`() {
        assertEquals(750_00L, AmountExpressionEvaluator.toMinorUnits("500+250"))
        assertEquals(350_00L, AmountExpressionEvaluator.toMinorUnits("500−150"))
        assertEquals(1_000_00L, AmountExpressionEvaluator.toMinorUnits("500+250×2"))
        assertEquals(33_33L, AmountExpressionEvaluator.toMinorUnits("100÷3"))
        assertEquals(150_75L, AmountExpressionEvaluator.toMinorUnits("50.25×3"))
        assertEquals(500_00L, AmountExpressionEvaluator.toMinorUnits("500+")) // trailing op safe for live preview

        val divZero = AmountExpressionEvaluator.evaluate("500÷0")
        assertTrue(divZero is AmountExpressionEvaluator.EvalResult.Error)
        assertNull(AmountExpressionEvaluator.toMinorUnits("500÷0"))
        assertNull(AmountExpressionEvaluator.toMinorUnits("10-50")) // negative rejected for tx amount
    }

    @Test
    fun `duplicate bank and cash blocked while same bank credit card allowed and safe delete works`() = runTest {
        val repo = createRepo()
        repo.initializeSecurityState()
        repo.registerAccount("Firoj", "9876543210", "pass123".toCharArray()).getOrThrow()

        // Add SBI Bank Account
        val sbiBank = repo.createAccount("State Bank of India", AccountType.SAVINGS, 500_000L, 0xFF22409A, "account_balance", bankCode = "sbi").getOrThrow()

        // Duplicate name rejected (case-insensitive + trimmed whitespace)
        assertTrue(
            repo.createAccount("  state bank of india ", AccountType.SAVINGS, 100_000L, 0xFF22409A, "account_balance", bankCode = "sbi").isFailure
        )
        // Duplicate same-bank Bank account rejected even with different name
        assertTrue(
            repo.createAccount("SBI Salary Account", AccountType.SALARY, 100_000L, 0xFF22409A, "account_balance", bankCode = "sbi").isFailure
        )

        // Same bank as CREDIT CARD with distinct name IS allowed!
        val sbiCard = repo.createAccount("State Bank of India Credit Card", AccountType.CREDIT_CARD, 0L, 0xFF7C3AED, "account_balance", bankCode = "sbi").getOrThrow()
        assertEquals(AccountType.CREDIT_CARD, sbiCard.accountType)

        // Second SBI Credit Card blocked
        assertTrue(
            repo.createAccount("SBI SimplyCLICK Card", AccountType.CREDIT_CARD, 0L, 0xFF7C3AED, "account_balance", bankCode = "sbi").isFailure
        )

        // Cash duplicate name blocked, distinct cash name allowed
        val cash1 = repo.createAccount("Cash in Hand", AccountType.CASH, 100_000L, 0xFF16A36A, "payments", bankCode = "cash").getOrThrow()
        assertTrue(
            repo.createAccount("cash  in hand", AccountType.CASH, 50_000L, 0xFF16A36A, "payments", bankCode = "cash").isFailure
        )
        val cash2 = repo.createAccount("Home Cash", AccountType.CASH, 200_000L, 0xFF16A36A, "savings", bankCode = "cash").getOrThrow()

        // Unreferenced account deletes cleanly
        assertEquals(0, repo.countLinkedRecordsForAccount(cash2.accountId))
        repo.deleteAccount(cash2.accountId).getOrThrow()
        assertTrue(repo.snapshot.value.accounts.none { it.accountId == cash2.accountId })

        // Referenced account blocks deletion to preserve balances, but allows resetting added money to 0
        repo.saveTransaction(
            existingId = null,
            type = TransactionType.EXPENSE,
            amountMinorUnits = 50_000L,
            categoryId = repo.snapshot.value.categories.first { it.type == TransactionType.EXPENSE }.categoryId,
            accountId = sbiBank.accountId,
            description = "Bill",
            transactionDate = DateTimeUtils.todayIso(),
            paymentMethod = PaymentMethod.UPI
        ).getOrThrow()
        assertEquals(1, repo.countLinkedRecordsForAccount(sbiBank.accountId))
        assertTrue(repo.deleteAccount(sbiBank.accountId).isFailure)
        repo.resetAccountOpeningBalance(sbiBank.accountId).getOrThrow()
        assertEquals(0L, repo.snapshot.value.accounts.first { it.accountId == sbiBank.accountId }.openingBalanceMinorUnits)
        assertTrue(repo.snapshot.value.accounts.any { it.accountId == cash1.accountId })
    }
}
